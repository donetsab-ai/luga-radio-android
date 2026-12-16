<?php
@ob_start();
ini_set('display_errors', 0);
error_reporting(0);

// IMPORTANT:
// Many shared-hosting setups inject HTML error pages for HTTP 4xx/5xx responses.
// To guarantee the Android app always receives clean JSON, this endpoint ALWAYS responds with HTTP 200
// and communicates the logical status via JSON field "http_code".

header('Content-Type: application/json; charset=UTF-8');
header('Cache-Control: no-store, no-cache, must-revalidate, max-age=0');

function respond_json($ok, $http_code, $code, $message, $extra = array()) {
    while (ob_get_level() > 0) { @ob_end_clean(); }

    // Always 200 to avoid ErrorDocument HTML injection
    http_response_code(200);
    header('Content-Type: application/json; charset=UTF-8');
    header('Cache-Control: no-store, no-cache, must-revalidate, max-age=0');
    header('Pragma: no-cache');

    $base = array(
        'ok' => (bool)$ok,
        'http_code' => (int)$http_code,
        'code' => (string)$code,
        'message' => (string)$message,

        // Backward compatibility fields (older clients may read these)
        'error' => (string)$code,
        'error_message' => (string)$message,
    );

    echo json_encode(array_merge($base, $extra), JSON_UNESCAPED_UNICODE);
    exit;
}

/* ===== POST ONLY ===== */
if ($_SERVER['REQUEST_METHOD'] !== 'POST') {
    respond_json(false, 405, 'method_not_allowed', 'Only POST method is allowed');
}

/* ===== API KEY ===== */
define('ADD_USER_KEY', 'YOUR_SECURE_KEY'); // <-- set your key on server

$key = trim($_POST['key'] ?? '');
if ($key === '' || $key !== ADD_USER_KEY) {
    respond_json(false, 401, 'unauthorized', 'Invalid API key');
}

/* ===== INPUT ===== */
$user    = trim($_POST['user']    ?? '');
$pass    = trim($_POST['pass']    ?? '');
$type    = trim($_POST['type']    ?? '');
$email   = trim($_POST['email']   ?? '');
$reg_ts  = trim($_POST['reg_ts']  ?? '');
$last_ts = trim($_POST['last_ts'] ?? '');
$country = trim($_POST['country'] ?? '');

if ($user==='' || $pass==='' || $type==='' || $email==='' || $reg_ts==='' || $last_ts==='' || $country==='') {
    respond_json(false, 400, 'missing_params', 'Required parameters are missing');
}

/* ===== VALIDATION ===== */
if (!filter_var($email, FILTER_VALIDATE_EMAIL)) {
    respond_json(false, 400, 'bad_email', 'Invalid email format');
}

/* ===== DATABASE (flat file) ===== */
$db = $_SERVER['DOCUMENT_ROOT'].'/data/log_base.txt';

$fp = @fopen($db, 'c+');
if (!$fp) {
    respond_json(false, 500, 'db_open_failed', 'Unable to open database');
}

@flock($fp, LOCK_EX);
@rewind($fp);

$raw = stream_get_contents($fp);
$lines = preg_split("/\r\n|\n|\r/", $raw ?? '');
$email_lc = strtolower($email);

/* ===== DUPLICATE CHECK ===== */
foreach ($lines as $line) {
    if ($line === '') continue;
    $p = explode('|', $line);

    // username
    if (isset($p[0]) && trim($p[0]) === $user) {
        @flock($fp, LOCK_UN);
        @fclose($fp);
        respond_json(false, 409, 'user_exists', 'User with this username already exists');
    }

    // email
    if (isset($p[3]) && strtolower(trim($p[3])) === $email_lc) {
        @flock($fp, LOCK_UN);
        @fclose($fp);
        respond_json(false, 409, 'email_exists', 'User with this email already exists');
    }
}

/* ===== ADD USER ===== */
$new =
    $user.'|'.
    $pass.'|'.
    $type.'|'.
    $email.'|'.
    $reg_ts.'|'.
    $last_ts.'|'.
    strtoupper($country).'|';

@fwrite($fp, $new."\n");
@flock($fp, LOCK_UN);
@fclose($fp);

respond_json(true, 200, 'ok', 'User successfully created', array(
    'user'  => $user,
    'email' => $email,
));
