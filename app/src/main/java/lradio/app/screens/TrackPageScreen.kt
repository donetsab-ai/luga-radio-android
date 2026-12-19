package lradio.app.screens

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ThumbDown
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.session.MediaController
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import lradio.app.R
import lradio.app.network.*
import lradio.app.playlists.PlaylistActions
import lradio.app.playlists.PlaylistStore
import lradio.app.ui.SiteActionButton
import lradio.app.ui.SharePreviewDialog
import lradio.app.ui.siteCoverFrame
import lradio.app.util.ShareRequest
import lradio.app.util.ShareUtils
import lradio.app.ui.AppFooterBar
import lradio.app.ui.LazyFooterGap

private const val TRACK_PAGE_PREFS = "main_screen_cache"

private fun tpGetLastLikeTs(context: Context, key: String): Long =
    if (key.isBlank()) 0L
    else context.getSharedPreferences(TRACK_PAGE_PREFS, Context.MODE_PRIVATE).getLong("like_ts_$key", 0L)

private fun tpSetLastLikeTs(context: Context, key: String, ts: Long) {
    if (key.isNotBlank()) {
        context.getSharedPreferences(TRACK_PAGE_PREFS, Context.MODE_PRIVATE).edit()
            .putLong("like_ts_$key", ts).apply()
    }
}

/** Track page (site 7.9): cover, likes/dislikes, player, playlist, share, comments, cover proposal, similar. */
@Composable
fun TrackPageScreen(
    trackName: String,
    controller: MediaController?,
    onBack: () -> Unit,
    onOpenTrack: (String) -> Unit = {}
) {
    val listState = rememberLazyListState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var track by remember(trackName) { mutableStateOf<CatalogTrack?>(null) }
    var loading by remember(trackName) { mutableStateOf(true) }
    var error by remember(trackName) { mutableStateOf<String?>(null) }
    var likes by remember(trackName) { mutableStateOf(0) }
    var coverUrl by remember(trackName) { mutableStateOf<String?>(null) }
    var top40Position by remember(trackName) { mutableStateOf<Int?>(null) }
    var similar by remember(trackName) { mutableStateOf<List<CatalogTrack>>(emptyList()) }

    var comments by remember(trackName) { mutableStateOf<List<TrackComment>>(emptyList()) }
    var commentsError by remember(trackName) { mutableStateOf<String?>(null) }
    var commentsLoading by remember(trackName) { mutableStateOf(false) }
    var commentText by remember(trackName) { mutableStateOf("") }
    var sendingComment by remember(trackName) { mutableStateOf(false) }
    var actionBusy by remember(trackName) { mutableStateOf(false) }
    var resolvedAudioUrl by remember(trackName) { mutableStateOf<String?>(null) }
    var shareRequest by remember(trackName) { mutableStateOf<ShareRequest?>(null) }

    LaunchedEffect(trackName) {
        loading = true
        error = null
        resolvedAudioUrl = null
        var found = runCatching { TrackCatalogRepository.findByName(trackName) }.getOrNull()
            ?: findEpisodeAsTrack(trackName)

        // Site track page data (data-url / data-cover) — the same source the web page uses.
        val pageMedia = runCatching { BattleRepository.trackMedia(trackName) }.getOrNull()
        if (found == null) {
            // Fallback 1: track DB meta (base.txt via TrackBaseRepository, fuzzy matching).
            val meta = runCatching { TrackBaseRepository().getMetaFor(trackName) }.getOrNull()
            if (meta != null) {
                found = CatalogTrack(
                    rawTitle = meta.rawTitle.trim().ifBlank { "${TrackCatalogRepository.stripMp3(trackName)}.mp3" },
                    likes = meta.likes,
                    addedAtUnix = meta.addedAtUnix,
                    genre = meta.style.trim().ifBlank { "trance" },
                    inactive = false
                )
            } else if (!pageMedia?.audioUrl.isNullOrBlank()) {
                // Fallback 2: synthesize from the site track page audio URL (genre = URL folder).
                val audio = pageMedia!!.audioUrl!!
                val genre = Regex("/base/([^/]+)/").find(audio)?.groupValues?.getOrNull(1)
                    ?: if (audio.contains("/podcast/")) "mixshow" else "trance"
                found = CatalogTrack(
                    rawTitle = "${TrackCatalogRepository.stripMp3(trackName)}.mp3",
                    likes = 0,
                    addedAtUnix = null,
                    genre = genre,
                    inactive = false
                )
            }
        }
        track = found
        if (found == null) {
            error = "Track not found in catalog"
            loading = false
            return@LaunchedEffect
        }
        likes = found.likes
        loading = false
        val artist = found.artist
        val title = found.trackTitle
        // If the first page lookup missed the name variant, retry with the resolved catalog name.
        val media2 = if (pageMedia?.audioUrl.isNullOrBlank() || pageMedia?.coverUrl.isNullOrBlank()) {
            runCatching { BattleRepository.trackMedia(found.rawTitle) }.getOrNull()
        } else null
        resolvedAudioUrl = (pageMedia?.audioUrl ?: media2?.audioUrl)?.takeIf { it.isNotBlank() }
        coverUrl = (pageMedia?.coverUrl ?: media2?.coverUrl)?.takeIf { it.isNotBlank() }
            ?: runCatching { CoverRepository.resolveCached(context, found.rawTitle, artist, title) }.getOrNull()
        top40Position = runCatching {
            val idx = Top40Repository().loadTop40Keys()
            val pos = idx.entries.indexOfFirst { TrackCatalogRepository.normalize(it.rawTitle) == found.key }
            if (pos >= 0) pos + 1 else null
        }.getOrNull()
        similar = runCatching { TrackCatalogRepository.similar(found) }.getOrDefault(emptyList())
    }

    LaunchedEffect(trackName) {
        commentsLoading = true
        commentsError = null
        val tk = PlaylistStore.getToken(context)
        val list = runCatching { CommentsRepository.list(context, trackName, tk) }.getOrNull()
        if (list == null) commentsError = "Failed to load comments" else comments = list
        commentsLoading = false
    }

    fun doLike() {
        val t = track ?: return
        val now = System.currentTimeMillis()
        if (now - tpGetLastLikeTs(context, t.key) < 3 * 60 * 1000L) {
            Toast.makeText(context, "You can like this track once every 3 minutes", Toast.LENGTH_SHORT).show()
            return
        }
        scope.launch {
            val res = sendTrackLike(t.rawTitle, delta = 1)
            if (res.ok) {
                tpSetLastLikeTs(context, t.key, now)
                likes = res.newLikes ?: (likes + 1)
                Toast.makeText(context, "Liked", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, res.errorDesc ?: "Like failed", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun doDislike() {
        val t = track ?: return
        val tk = PlaylistStore.getToken(context)
        if (tk.isNullOrBlank()) {
            Toast.makeText(context, "Sign in to dislike tracks", Toast.LENGTH_SHORT).show()
            return
        }
        if (actionBusy) return
        actionBusy = true
        scope.launch {
            val res = sendTrackDislike(context, t.rawTitle, tk)
            actionBusy = false
            if (res.ok) {
                res.likes?.let { likes = it }
                Toast.makeText(context, "Disliked", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, res.errorDesc ?: "Dislike failed", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun doSendComment() {
        val t = track ?: return
        val tk = PlaylistStore.getToken(context) ?: return
        val text = commentText.trim()
        if (text.isBlank() || sendingComment) return
        sendingComment = true
        commentsError = null
        scope.launch {
            val res = CommentsRepository.add(context, t.rawTitle, text, tk)
            sendingComment = false
            if (res.ok) {
                commentText = ""
                comments = res.comments
            } else {
                commentsError = res.error
            }
        }
    }


    val currentTrack = track
    val trackUrl = resolvedAudioUrl?.takeIf { it.isNotBlank() }
        ?: remember(currentTrack?.key) {
            currentTrack?.let { TrackCatalogRepository.buildTrackUrl(it) }
        }
    val waveUrl = remember(currentTrack?.key) {
        currentTrack?.let { TrackCatalogRepository.buildWaveUrl(it) }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onBack() }
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back",
                tint = Color.White
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "Track",
                color = Color.White,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
        }

        when {
            loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Loading\u2026", color = Color.White)
            }
            currentTrack == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(error ?: "Track not found", color = Color.White)
            }
            else -> LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp)
            ) {
                item {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Box(
                            modifier = Modifier
                                .size(264.dp)
                                .siteCoverFrame()
                        ) {
                            AsyncImage(
                                model = coverUrl,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                placeholder = painterResource(id = R.drawable.lugaradio_white),
                                error = painterResource(id = R.drawable.lugaradio_white),
                                modifier = Modifier.matchParentSize()
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }

                item {
                    Text(
                        text = currentTrack.displayTitle,
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.GraphicEq,
                            contentDescription = null,
                            tint = Color(0xFFFFC107),
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = currentTrack.genre.uppercase().ifBlank { "\u2014" },
                            color = Color(0xFFFFC107),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Icon(
                            imageVector = Icons.Filled.Favorite,
                            contentDescription = null,
                            tint = Color(0xFFE53935),
                            modifier = Modifier.size(14.dp)
                        )
                        Text(text = likes.toString(), color = Color.White, fontSize = 12.sp)
                        top40Position?.let { pos ->
                            Text(
                                text = "TOP 40 #$pos",
                                color = Color(0xFFFFC107),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                }

                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SiteActionButton(
                            icon = Icons.Filled.Favorite,
                            onClick = { doLike() },
                            contentDescription = "Like",
                            count = likes,
                            iconTint = Color(0xFFF97519)
                        )
                        SiteActionButton(
                            icon = Icons.Filled.ThumbDown,
                            onClick = { doDislike() },
                            contentDescription = "Dislike"
                        )
                        SiteActionButton(
                            icon = Icons.AutoMirrored.Filled.PlaylistAdd,
                            onClick = {
                                scope.launch {
                                    val ok = runCatching {
                                        PlaylistActions.addToDefaultPlaylist(context, currentTrack.rawTitle)
                                    }.getOrDefault(false)
                                    Toast.makeText(
                                        context,
                                        if (ok) "Added to playlist" else "Failed to add to playlist",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            },
                            contentDescription = "Add to playlist"
                        )
                        SiteActionButton(
                            icon = Icons.Filled.Share,
                            onClick = {
                                val url = if (currentTrack.genre.equals("mixshow", ignoreCase = true)) {
                                    ShareUtils.episodeUrl(TrackCatalogRepository.stripMp3(currentTrack.rawTitle))
                                } else {
                                    ShareUtils.trackUrl(currentTrack.rawTitle)
                                }
                                shareRequest = ShareRequest(
                                    title = currentTrack.trackTitle,
                                    artist = currentTrack.artist.ifBlank { "LUGA RADIO" },
                                    shareUrl = url,
                                    coverUrl = coverUrl,
                                    subtitle = if (currentTrack.genre.equals("mixshow", ignoreCase = true))
                                        "MIXSHOW \u00B7 Trance \u00B7 Progressive" else null,
                                    shareText = "Listen to ${currentTrack.displayTitle} on Luga Radio: $url"
                                )
                            },
                            contentDescription = "Share"
                        )
                    }
                }

                if (trackUrl != null) {
                    item {
                        TrackMiniPlayer(
                            controller = controller,
                            trackUrl = trackUrl,
                            artworkUrl = coverUrl,
                            waveformUrl = waveUrl,
                            artist = currentTrack.artist.ifBlank { currentTrack.displayTitle },
                            title = currentTrack.trackTitle
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                }

                item {
                    TrackCommentsSection(
                        comments = comments,
                        loading = commentsLoading,
                        error = commentsError,
                        input = commentText,
                        onInputChange = { commentText = it },
                        canPost = !PlaylistStore.getToken(context).isNullOrBlank(),
                        sending = sendingComment,
                        onSend = { doSendComment() },
                        onDelete = { c ->
                            scope.launch {
                                val tk = PlaylistStore.getToken(context)
                                if (!tk.isNullOrBlank()) {
                                    val ok = CommentsRepository.delete(context, currentTrack.rawTitle, c.id, tk)
                                    if (ok) {
                                        val fresh = runCatching {
                                            CommentsRepository.list(context, currentTrack.rawTitle, tk)
                                        }.getOrNull()
                                        if (fresh != null) comments = fresh
                                    } else {
                                        commentsError = "Failed to delete comment"
                                    }
                                }
                            }
                        }
                    )
                    Spacer(Modifier.height(10.dp))
                }

                if (similar.isNotEmpty()) {
                    item {
                        Text(
                            text = "Similar tracks",
                            color = Color.White,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(vertical = 6.dp)
                        )
                    }
                    items(similar) { s ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenTrack(s.rawTitle) }
                                .padding(vertical = 6.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = s.displayTitle,
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.GraphicEq,
                                        contentDescription = null,
                                        tint = Color.White.copy(alpha = 0.8f),
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = s.genre,
                                        color = Color.White.copy(alpha = 0.8f),
                                        fontSize = 11.sp
                                    )
                                    Icon(
                                        imageVector = Icons.Filled.Favorite,
                                        contentDescription = null,
                                        tint = Color(0xFFFFC107),
                                        modifier = Modifier.size(11.dp)
                                    )
                                    Text(
                                        text = s.likes.toString(),
                                        color = Color.White.copy(alpha = 0.85f),
                                        fontSize = 11.sp
                                    )
                                }
                            }
                            Text(
                                text = "\u203A",
                                color = Color.White.copy(alpha = 0.7f),
                                fontSize = 18.sp
                            )
                        }
                    }
                }

                // Copyright strip at the bottom of the page (visible only when scrolled to the end).
                item { LazyFooterGap(listState) }
                item { AppFooterBar() }
            }
        }
    SharePreviewDialog(request = shareRequest, onDismiss = { shareRequest = null })
    }
}

/** Fallback for MixShow episodes (data/main.txt): allows opening history rows for mixes. */
private suspend fun findEpisodeAsTrack(name: String): CatalogTrack? {
    val key = TrackCatalogRepository.normalize(name)
    if (key.isBlank()) return null
    val episodes = runCatching { PodcastMainRepository.loadAllCached() }.getOrDefault(emptyList())
    val ep = episodes.firstOrNull { TrackCatalogRepository.normalize(it.fileName) == key }
        ?: episodes.firstOrNull { TrackCatalogRepository.normalize(it.title) == key }
        ?: episodes.firstOrNull {
            val k = TrackCatalogRepository.normalize(it.fileName)
            k.isNotBlank() && (k.contains(key) || key.contains(k))
        }
        ?: return null
    val fileName = ep.fileName.trim().let { if (it.lowercase().endsWith(".mp3")) it else "$it.mp3" }
    return CatalogTrack(
        rawTitle = fileName,
        likes = ep.likes,
        addedAtUnix = ep.epochMs?.let { it / 1000L },
        genre = "mixshow",
        inactive = false
    )
}


