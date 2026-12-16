<?php
header('Content-Type: application/json; charset=utf-8');
date_default_timezone_set('UTC');

$DATA_DIR   = dirname(__FILE__) . '/../data';
$USERS_FILE = $DATA_DIR . '/log_base.txt';
$BASE_FILE  = $DATA_DIR . '/main.txt';

$PL_DIR     = $DATA_DIR . '/playlists';
$TOKENS_FILE= $PL_DIR . '/tokens.txt';
$PL_INDEX   = $PL_DIR . '/index.txt';
$PL_ITEMS   = $PL_DIR . '/items.txt';

ensure_dirs(array($DATA_DIR, $PL_DIR, $PL_DIR . '/snapshots'));

$route  = isset($_GET['r']) ? $_GET['r'] : '';
$method = isset($_SERVER['REQUEST_METHOD']) ? $_SERVER['REQUEST_METHOD'] : 'GET';
$body   = read_json();

try {
  if ($route === 'auth/login' && $method === 'POST') {
    auth_login($USERS_FILE, $TOKENS_FILE, $body);
  }

  $user = require_user($TOKENS_FILE);

  if ($route === 'catalog/version' && $method === 'GET') {
    catalog_version($BASE_FILE);
  }

  if ($route === 'playlists' && $method === 'GET') {
    playlists_list($PL_INDEX, $user);
  }

  if ($route === 'playlists/create' && $method === 'POST') {
    playlists_create($PL_INDEX, $user, $body);
  }

  if ($route === 'playlists/rename' && $method === 'PUT') {
    playlists_rename($PL_INDEX, $user, $_GET, $body);
  }

  if ($route === 'playlists/delete' && $method === 'DELETE') {
    playlists_delete($PL_INDEX, $PL_ITEMS, $user, $_GET);
  }

  if ($route === 'playlists/get' && $method === 'GET') {
    playlists_get($PL_INDEX, $PL_ITEMS, $BASE_FILE, $user, $_GET);
  }

  if ($route === 'playlists/add_track' && $method === 'POST') {
    playlists_add_track($PL_INDEX, $PL_ITEMS, $BASE_FILE, $user, $_GET, $body);
  }

  if ($route === 'playlists/remove_track' && $method === 'DELETE') {
    playlists_remove_track($PL_INDEX, $PL_ITEMS, $user, $_GET);
  }

  if ($route === 'playlists/reorder' && $method === 'PUT') {
    playlists_reorder($PL_INDEX, $PL_ITEMS, $user, $_GET, $body);
  }

  respond(404, array('error' => 'not_found'));
} catch (Exception $e) {
  respond(500, array('error' => 'server_error', 'message' => $e->getMessage()));
}

function ensure_dirs($dirs) {
  foreach ($dirs as $d) if (!is_dir($d)) @mkdir($d, 0755, true);
}

function read_json() {
  $raw = file_get_contents('php://input');
  $data = json_decode($raw, true);
  return is_array($data) ? $data : array();
}

function respond($code, $data) {
  header('X-PHP-Response-Code: '.$code, true, $code);
  echo json_encode($data, JSON_UNESCAPED_UNICODE);
  exit;
}

function get_bearer_token() {
  $h = '';
  if (isset($_SERVER['HTTP_AUTHORIZATION'])) $h = $_SERVER['HTTP_AUTHORIZATION'];
  if (!$h && isset($_SERVER['REDIRECT_HTTP_AUTHORIZATION'])) $h = $_SERVER['REDIRECT_HTTP_AUTHORIZATION'];
  if (!$h && isset($_GET['token'])) $h = 'Bearer '.$_GET['token'];
  if (preg_match('/Bearer\s+(.+)/i', $h, $m)) return trim($m[1]);
  return null;
}

function parse_pipe_line($line){ return explode('|',$line); }

function file_read_lines($p){ return file_exists($p)?file($p,FILE_IGNORE_NEW_LINES):array(); }

function file_write_lines_atomic($path,$lines){
  $tmp=$path.'.tmp_'.uniqid('',true);
  $fp=fopen($tmp,'wb');
  foreach($lines as $l) fwrite($fp,$l."\n");
  fclose($fp);
  rename($tmp,$path);
}

function with_lock($path,$mode,$fn){
  $fp=fopen($path,$mode);
  if(!$fp) $fp=fopen($path,'c+');
  if(!flock($fp,LOCK_EX)) throw new Exception('lock_fail');
  $res=$fn($fp);
  flock($fp,LOCK_UN); fclose($fp);
  return $res;
}

function make_external_id($name){
  $n=mb_strtolower(trim($name),'UTF-8');
  $n=preg_replace('/\s+/u',' ',$n);
  return sha1($n);
}

/* -------- AUTH -------- */

function auth_login($usersFile,$tokensFile,$body){
  $u=trim($body['username']);
  $p=$body['password'];
  if($u==''||$p=='') respond(400,array('error'=>'bad_request'));

  $lines=file_read_lines($usersFile);
  $ok=false; $level=0;
  foreach($lines as $ln){
    $pp=parse_pipe_line(trim($ln));
    if(count($pp)<3) continue;
    if(trim($pp[0])==$u && trim($pp[1])==$p){
      $ok=true; $level=(int)trim($pp[2]); break;
    }
  }
  if(!$ok) respond(401,array('error'=>'invalid_credentials'));

  $token=bin2hex(openssl_random_pseudo_bytes(32));
  $exp=time()+30*24*3600;

  with_lock($tokensFile,'c+',function($fp)use($token,$u,$exp){
    fseek($fp,0,SEEK_END);
    fwrite($fp,$token.'|'.$u.'|'.$exp."\n");
  });

  respond(200,array('token'=>$token,'expires_at'=>$exp,'level'=>$level));
}

function require_user($tokensFile){
  $t=get_bearer_token();
  if(!$t) respond(401,array('error'=>'missing_token'));
  $now=time();
  foreach(file_read_lines($tokensFile) as $ln){
    $p=parse_pipe_line(trim($ln));
    if(count($p)<3) continue;
    if(trim($p[0])==$t){
      if((int)$p[2]<$now) respond(401,array('error'=>'token_expired'));
      return array('username'=>trim($p[1]));
    }
  }
  respond(401,array('error'=>'invalid_token'));
}

/* -------- CATALOG -------- */

function catalog_version($baseFile){
  if(!file_exists($baseFile)) respond(404,array('error'=>'base_not_found'));
  respond(200,array(
    'version'=>filemtime($baseFile).'_'.filesize($baseFile)
  ));
}

function load_base_map($baseFile){
  $map=array();
  foreach(file_read_lines($baseFile) as $ln){
    $p=parse_pipe_line(trim($ln));
    if(count($p)<1) continue;
    $name=trim($p[0]);
    if($name=='') continue;
    $eid=make_external_id($name);
    $map[$eid]=array(
      'external_id'=>$eid,
      'name'=>$name,
      'likes'=>isset($p[1])?(int)$p[1]:0,
      'added_at'=>isset($p[2])?(int)$p[2]:0,
      'style'=>isset($p[3])?trim($p[3]):''
    );
  }
  return $map;
}

/* -------- PLAYLISTS -------- */

function ensure_default($plIndex,$user){
  foreach(file_read_lines($plIndex) as $ln){
    $p=parse_pipe_line(trim($ln));
    if(count($p)>=5 && $p[1]==$user && $p[3]=='1') return $p[0];
  }
  $id='pl_'.uniqid(); $now=time();
  with_lock($plIndex,'c+',function($fp)use($id,$user,$now){
    fwrite($fp,$id.'|'.$user.'|default|1|'.$now."\n");
  });
  return $id;
}


function touch_playlist($plIndex,$user,$id,$newName=null){
  $now=time();
  $out=array();
  foreach(file_read_lines($plIndex) as $ln){
    $p=parse_pipe_line(trim($ln));
    if(count($p)<5){ $out[]=$ln; continue; }
    if($p[0]==$id && $p[1]==$user){
      $name = $newName!==null ? $newName : $p[2];
      $out[]=$p[0].'|'.$p[1].'|'.$name.'|'.$p[3].'|'.$now;
    } else {
      $out[]=$ln;
    }
  }
  file_write_lines_atomic($plIndex,$out);
}

function playlists_list($plIndex,$user){
  $def=ensure_default($plIndex,$user['username']);
  $out=array();
  foreach(file_read_lines($plIndex) as $ln){
    $p=parse_pipe_line(trim($ln));
    if(count($p)<5||$p[1]!=$user['username']) continue;
    $out[]=array(
      'id'=>$p[0],
      'name'=>$p[2],
      'is_default'=>$p[3]=='1',
      'updated_at'=>(int)$p[4]
    );
  }
  respond(200,array('playlists'=>$out,'default_id'=>$def));
}

function get_playlist($plIndex,$user,$id){
  ensure_default($plIndex,$user);
  foreach(file_read_lines($plIndex) as $ln){
    $p=parse_pipe_line(trim($ln));
    if(count($p)>=5 && $p[0]==$id && $p[1]==$user) return true;
  }
  return false;
}

function playlists_create($plIndex,$user,$body){
  $name=trim($body['name']);
  if($name=='') respond(400,array('error'=>'bad_name'));
  $id='pl_'.uniqid(); $now=time();
  with_lock($plIndex,'c+',function($fp)use($id,$user,$name,$now){
    fwrite($fp,$id.'|'.$user['username'].'|'.$name.'|0|'.$now."\n");
  });
  respond(200,array('id'=>$id,'name'=>$name));
}

function playlists_get($plIndex,$plItems,$baseFile,$user,$q){
  $id=$q['id'];
  if(!get_playlist($plIndex,$user['username'],$id))
    respond(404,array('error'=>'not_found'));

  $map=load_base_map($baseFile);
  $tracks=array();
  foreach(file_read_lines($plItems) as $ln){
    $p=parse_pipe_line(trim($ln));
    if(count($p)<4||$p[0]!=$id) continue;
    $eid=$p[1];
    $meta=isset($map[$eid])?$map[$eid]:null;
    $tracks[]=array(
      'external_id'=>$eid,
      'position'=>(int)$p[2],
      'name'=>$meta?$meta['name']:null,
      'likes'=>$meta?$meta['likes']:null,
      'style'=>$meta?$meta['style']:null
    );
  }
  usort($tracks,function($a,$b){return $a['position']-$b['position'];});
  respond(200,array('tracks'=>$tracks));
}

function playlists_add_track($plIndex,$plItems,$baseFile,$user,$q,$body){
  $id=$q['id'];
  if(!get_playlist($plIndex,$user['username'],$id))
    respond(404,array('error'=>'not_found'));

  $name=$body['name'];
  $eid=make_external_id($name);
  $map=load_base_map($baseFile);
  if(!isset($map[$eid])) respond(404,array('error'=>'track_not_found'));

  with_lock($plItems,'c+',function($fp)use($id,$eid){
    $lines=file($fp,FILE_IGNORE_NEW_LINES);
    $max=0;
    foreach($lines as $ln){
      $p=parse_pipe_line(trim($ln));
      if(count($p)<4||$p[0]!=$id) continue;
      if($p[1]==$eid) respond(409,array('error'=>'already_exists'));
      $max=max($max,(int)$p[2]);
    }
    fwrite($fp,$id.'|'.$eid.'|'.($max+1).'|'.time()."\n");
  });
  touch_playlist($plIndex,$user['username'],$id);
  respond(200,array('ok'=>true));
}

function playlists_remove_track($plIndex,$plItems,$user,$q){
  $id=$q['id']; $eid=$q['external_id'];
  if(!get_playlist($plIndex,$user['username'],$id))
    respond(404,array('error'=>'not_found'));

  $new=array();
  foreach(file_read_lines($plItems) as $ln){
    $p=parse_pipe_line(trim($ln));
    if(count($p)<4||!($p[0]==$id&&$p[1]==$eid)) $new[]=$ln;
  }
  file_write_lines_atomic($plItems,$new);
  touch_playlist($plIndex,$user['username'],$id);
  respond(200,array('ok'=>true));
}

function playlists_rename($plIndex,$user,$q,$body){
  $id=$q['id'];
  $name=trim($body['name']);
  if($name=='') respond(400,array('error'=>'bad_name'));
  if(!get_playlist($plIndex,$user['username'],$id)) respond(404,array('error'=>'not_found'));
  // can't rename default
  foreach(file_read_lines($plIndex) as $ln){
    $p=parse_pipe_line(trim($ln));
    if(count($p)>=5 && $p[0]==$id && $p[1]==$user['username'] && $p[3]=='1') respond(409,array('error'=>'is_default'));
  }
  touch_playlist($plIndex,$user['username'],$id,$name);
  respond(200,array('ok'=>true));
}

function playlists_delete($plIndex,$plItems,$user,$q){
  $id=$q['id'];
  if(!get_playlist($plIndex,$user['username'],$id)) respond(404,array('error'=>'not_found'));
  // can't delete default
  foreach(file_read_lines($plIndex) as $ln){
    $p=parse_pipe_line(trim($ln));
    if(count($p)>=5 && $p[0]==$id && $p[1]==$user['username'] && $p[3]=='1') respond(409,array('error'=>'is_default'));
  }
  // remove from index
  $new=array();
  foreach(file_read_lines($plIndex) as $ln){
    $p=parse_pipe_line(trim($ln));
    if(count($p)>=2 && $p[0]==$id && $p[1]==$user['username']) continue;
    $new[]=$ln;
  }
  file_write_lines_atomic($plIndex,$new);
  // remove items
  $items=array();
  foreach(file_read_lines($plItems) as $ln){
    $p=parse_pipe_line(trim($ln));
    if(count($p)>=1 && $p[0]==$id) continue;
    $items[]=$ln;
  }
  file_write_lines_atomic($plItems,$items);
  respond(200,array('ok'=>true));
}

function playlists_reorder($plIndex,$plItems,$user,$q,$body){
  $id=$q['id']; $order=$body['order'];
  if(!get_playlist($plIndex,$user['username'],$id))
    respond(404,array('error'=>'not_found'));
  $lines=file_read_lines($plItems);
  $kept=array();
  foreach($lines as $ln){
    $p=parse_pipe_line(trim($ln));
    if(count($p)<4||$p[0]!=$id) $kept[]=$ln;
  }
  $pos=1;
  foreach($order as $eid){
    $kept[]=$id.'|'.$eid.'|'.$pos.'|'.time();
    $pos++;
  }
  file_write_lines_atomic($plItems,$kept);
  touch_playlist($plIndex,$user['username'],$id);
  respond(200,array('ok'=>true));
}
?>