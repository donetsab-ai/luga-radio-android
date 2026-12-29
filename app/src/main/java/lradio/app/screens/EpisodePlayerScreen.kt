package lradio.app.screens

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import lradio.app.R
import lradio.app.RadioService
import lradio.app.network.CommentsRepository
import lradio.app.network.TrackComment
import lradio.app.network.sendTrackLike
import lradio.app.playlists.PlaylistActions
import lradio.app.playlists.PlaylistStore
import lradio.app.ui.AppFooterBar
import lradio.app.ui.SharePreviewDialog
import lradio.app.ui.SiteActionButton
import lradio.app.ui.rememberScrollMemory
import lradio.app.ui.rememberRememberedScrollState
import lradio.app.util.ShareRequest
import lradio.app.util.ShareUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max

/**
 * Mix player, styled like the site's episode page + "Now playing" card
 * (`renderPodcastPlayerMarkup` / `.episode-detail`):
 *  - cover, title and the DJ / show name;
 *  - action icons: play/pause, like (with count), add to the MixShows playlist, share, download;
 *  - the mix signature (Waves PNG) with progress, pinch-zoom and seeking;
 *  - "Track comments" of the mix (comments_api.php?t=<mix file name>, the same key as the site).
 */
@Composable
fun EpisodePlayerScreen(
    model: EpisodePlayerModel,
    controller: MediaController?,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val episode = model.episode
    // Site key of a mix = its mp3 file name (data-track on the episode page / comments box).
    val trackKey = remember(episode.fileName) { episode.fileName.trim() }
    // Session media id of the mix: the service resolves it into the Mix Shows queue; an item
    // without a media id is treated as an unknown request and the session falls back to the stream.
    val mediaId = remember(episode.fileName) { RadioService.mixShowEpisodeMediaId(episode.fileName) }
    val episodeUrl = remember(episode.fileName) { episode.url() }
    val signatureUrl = remember(episode.fileName) { buildMixShowSignatureUrl(episode.title) }
    val artist = remember(episode.title) { mixShowArtist(episode.title) }
    val coverModel: Any = if (model.showCoverUrl.isNotBlank()) model.showCoverUrl else R.drawable.lugaradio_white

    var durationMs by remember { mutableLongStateOf(0L) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var isPlaying by remember { mutableStateOf(false) }
    var isPreparing by remember { mutableStateOf(false) }
    var isCurrentEpisode by remember { mutableStateOf(false) }

    var likes by remember(episode.fileName) { mutableStateOf(episode.likes) }
    var likeBusy by remember { mutableStateOf(false) }

    // Mix length is read from the mp3 itself, so "0:00 / 59:07" is correct before pressing Play.
    var probedDurationMs by remember(episode.fileName) { mutableLongStateOf(0L) }
    var shareRequest by remember { mutableStateOf<ShareRequest?>(null) }

    var comments by remember(episode.fileName) { mutableStateOf<List<TrackComment>>(emptyList()) }
    var commentsError by remember(episode.fileName) { mutableStateOf<String?>(null) }
    var commentsLoading by remember(episode.fileName) { mutableStateOf(false) }
    var commentText by remember(episode.fileName) { mutableStateOf("") }
    var sendingComment by remember(episode.fileName) { mutableStateOf(false) }

    // Poll the player: position/duration only matter while this mix is the loaded media item.
    LaunchedEffect(controller, episodeUrl) {
        while (true) {
            val c = controller
            if (c != null) {
                val currentItem = c.currentMediaItem
                val currentUri = currentItem?.localConfiguration?.uri?.toString()
                val active = currentItem?.mediaId == mediaId || currentUri == episodeUrl
                isCurrentEpisode = active
                if (active) {
                    val d = c.duration
                    durationMs = if (d == C.TIME_UNSET) 0L else max(d, 0L)
                    positionMs = max(c.currentPosition, 0L)
                    isPlaying = c.isPlaying
                    isPreparing = c.playbackState == Player.STATE_BUFFERING ||
                        c.playbackState == Player.STATE_IDLE
                } else {
                    durationMs = 0L
                    positionMs = 0L
                    isPlaying = false
                    isPreparing = false
                }
            } else {
                isCurrentEpisode = false
                durationMs = 0L
                positionMs = 0L
                isPlaying = false
                isPreparing = false
            }
            delay(300)
        }
    }

    // Duration of the mix straight from the mp3 (works before Play, also offline-cached length).
    LaunchedEffect(episode.fileName) {
        if (probedDurationMs <= 0L) {
            val d = withContext(Dispatchers.IO) { probeMixDurationMs(episodeUrl) }
            if (d > 0L) probedDurationMs = d
        }
    }

    LaunchedEffect(episode.fileName) {
        commentsLoading = true
        commentsError = null
        val tk = PlaylistStore.getToken(context)
        val list = runCatching { CommentsRepository.list(context, trackKey, tk) }.getOrNull()
        if (list == null) commentsError = "Failed to load comments" else comments = list
        commentsLoading = false
    }

    fun togglePlay() {
        val c = controller ?: return
        if (isCurrentEpisode) {
            if (c.isPlaying) c.pause() else c.play()
            return
        }
        val md = MediaMetadata.Builder()
            // Player / notification show "artist - title": keep the DJ as the artist and only the
            // show name as the title (episode.title already contains "DJ - Show").
            .setTitle(mixShowName(episode.title))
            .setArtist(artist.ifBlank { "LUGA RADIO" })
            .setIsBrowsable(false)
            .setIsPlayable(true)
        if (model.showCoverUrl.isNotBlank()) {
            runCatching { Uri.parse(model.showCoverUrl) }.getOrNull()?.let { md.setArtworkUri(it) }
        }
        val item = MediaItem.Builder()
            .setMediaId(mediaId)
            .setUri(Uri.parse(episodeUrl))
            .setMediaMetadata(md.build())
            .build()
        // NOTE: no stop()/clearMediaItems() here: emptying the queue makes Media3 ask the session
        // for media resumption (onPlaybackResumption) and it immediately restores the live stream,
        // replacing the mix. setMediaItem() alone swaps the item.
        c.setMediaItem(item)
        c.prepare()
        c.play()
    }

    fun doLike() {
        if (likeBusy) return
        likeBusy = true
        scope.launch {
            val res = runCatching { sendTrackLike(trackKey, delta = 1) }.getOrNull()
            likeBusy = false
            if (res?.ok == true) {
                likes = res.newLikes ?: (likes + 1)
                Toast.makeText(context, "Liked", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, "Failed to like", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun doSendComment() {
        val tk = PlaylistStore.getToken(context)
        val text = commentText.trim()
        if (tk.isNullOrBlank() || text.isBlank() || sendingComment) return
        sendingComment = true
        commentsError = null
        scope.launch {
            val res = CommentsRepository.add(
                context = context,
                track = trackKey,
                text = text,
                token = tk,
                posSec = (positionMs / 1000L).toInt(),
                durSec = (durationMs / 1000L).toInt()
            )
            sendingComment = false
            if (res.ok) {
                commentText = ""
                comments = res.comments
            } else {
                commentsError = res.error
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberRememberedScrollState(rememberScrollMemory("page.episodeplayer")))
            .padding(start = 16.dp, end = 16.dp, top = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Back (icon) + share (opens the site-like share preview card)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = Color.White
                )
            }
            Spacer(Modifier.weight(1f))
            IconButton(onClick = {
                shareRequest = ShareRequest(
                    title = mixShowName(episode.title),
                    artist = artist.ifBlank { "LUGA RADIO" },
                    shareUrl = ShareUtils.episodeUrl(episode.title),
                    coverUrl = model.showCoverUrl.takeIf { it.isNotBlank() },
                    subtitle = listOf("MIXSHOW", mixDateLabel(episode).orEmpty())
                        .filter { it.isNotBlank() }
                        .joinToString(" \u00B7 "),
                    shareText = "Listen to ${episode.title} on LUGA RADIO: " + ShareUtils.episodeUrl(episode.title)
                )
            }) {
                Icon(
                    imageVector = Icons.Filled.Share,
                    contentDescription = "Share mix",
                    tint = Color.White
                )
            }
        }

        // "Now playing" card - the site's episode page + podcast inline player
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF161616))
                .padding(14.dp)
        ) {
            // Full square show cover (site .mixshow-detail-cover: 220x220, object-fit cover) - the
            // covers are 204x204, so nothing is cropped any more (was a wide 210dp banner).
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(220.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF2A2A2A))
                ) {
                    AsyncImage(
                        model = coverModel,
                        contentDescription = episode.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    if (isPreparing) {
                        CircularProgressIndicator(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .size(44.dp),
                            color = Color(0xFFF97519)
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            Text(
                text = if (isCurrentEpisode) "NOW PLAYING" else "LUGA RADIO MIX",
                color = Color(0xFFF97519),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = episode.title,
                style = MaterialTheme.typography.headlineSmall,
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth()
            )
            if (artist.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = artist,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color(0xFFCCCCCC),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            mixDateLabel(episode)?.let { date ->
                Spacer(Modifier.height(4.dp))
                Text(
                    text = date,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF9E9E9E)
                )
            }

            Spacer(Modifier.height(12.dp))

            // Action icons (site: play/pause, ♡ like + count, ＋ add to MixShows, share, download)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SiteActionButton(
                    icon = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    onClick = { togglePlay() },
                    contentDescription = if (isPlaying) "Pause mix" else "Play mix",
                    iconTint = Color(0xFFF97519),
                    enabled = controller != null
                )
                SiteActionButton(
                    icon = Icons.Outlined.FavoriteBorder,
                    onClick = { doLike() },
                    contentDescription = "Like mix",
                    count = likes,
                    iconTint = Color(0xFFF97519),
                    enabled = !likeBusy
                )
                SiteActionButton(
                    icon = Icons.AutoMirrored.Filled.PlaylistAdd,
                    onClick = {
                        scope.launch {
                            val ok = runCatching {
                                PlaylistActions.addToNamedPlaylist(context, "MixShows", trackKey)
                            }.getOrDefault(false)
                            Toast.makeText(
                                context,
                                if (ok) "Added to MixShows playlist" else "Failed to add to MixShows playlist",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    },
                    contentDescription = "Add mix to MixShows playlist"
                )
                SiteActionButton(
                    icon = Icons.Filled.Share,
                    onClick = {
                        shareRequest = ShareRequest(
                            title = mixShowName(episode.title),
                            artist = artist.ifBlank { "LUGA RADIO" },
                            shareUrl = ShareUtils.episodeUrl(episode.title),
                            coverUrl = model.showCoverUrl.takeIf { it.isNotBlank() },
                            subtitle = listOf("MIXSHOW", mixDateLabel(episode).orEmpty())
                                .filter { it.isNotBlank() }
                                .joinToString(" \u00B7 "),
                            shareText = "Listen to ${episode.title} on LUGA RADIO: " +
                                ShareUtils.episodeUrl(episode.title)
                        )
                    },
                    contentDescription = "Share mix"
                )
                SiteActionButton(
                    icon = Icons.Filled.Download,
                    onClick = { enqueueDownload(context, episodeUrl, episode.fileName) },
                    contentDescription = "Download mix"
                )
            }

            Spacer(Modifier.height(12.dp))

            // Times (site: .podcast-player-times - current time + duration). The length comes from
            // the controller while the mix plays, otherwise from the mp3 probe of this screen.
            val totalMs = when {
                durationMs > 0L -> durationMs
                probedDurationMs > 0L -> probedDurationMs
                else -> 0L
            }
            Text(
                text = if (isCurrentEpisode) {
                    "${formatMixMs(positionMs)} / ${if (totalMs > 0L) formatMixMs(totalMs) else "--:--"}"
                } else {
                    "0:00 / ${if (totalMs > 0L) formatMixMs(totalMs) else "--:--"}"
                },
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.85f),
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(6.dp))

            // Mix signature (Waves PNG) - pinch to zoom, tap/drag to seek (site: .podcast-waveform)
            val dur = totalMs.coerceAtLeast(1L)
            val progress = if (isCurrentEpisode && totalMs > 0L) {
                (positionMs.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
            } else {
                0f
            }
            MixSignatureSeekBar(
                signatureUrl = signatureUrl,
                progress = progress,
                durationMs = totalMs,
                enabled = isCurrentEpisode && totalMs > 0L,
                onSeek = { frac ->
                    val c = controller
                    if (c != null && isCurrentEpisode) {
                        c.seekTo((totalMs * frac.coerceIn(0f, 1f)).toLong())
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Mix comments (site: "Track comments" card on the episode page, same key as the site)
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
                        val ok = CommentsRepository.delete(context, trackKey, c.id, tk)
                        if (ok) {
                            val fresh = runCatching {
                                CommentsRepository.list(context, trackKey, tk)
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
        AppFooterBar()
    }

    // Site-like share card (landscape / story preview image before publishing)
    SharePreviewDialog(request = shareRequest, onDismiss = { shareRequest = null })
}

/** Length of the mix in ms, read from the mp3 headers (works without starting playback). */
private fun probeMixDurationMs(url: String): Long {
    if (url.isBlank()) return 0L
    val retriever = android.media.MediaMetadataRetriever()
    return try {
        retriever.setDataSource(url, emptyMap<String, String>())
        retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)
            ?.trim()
            ?.toLongOrNull()
            ?: 0L
    } catch (_: Throwable) {
        0L
    } finally {
        runCatching { retriever.release() }
    }
}

/** DJ / show name of a mix: the part of its title before " - " (site: data-artist). */
fun mixShowArtist(title: String): String {
    val t = title.trim()
    val idx = t.indexOf(" - ")
    return if (idx > 0) t.substring(0, idx).trim() else ""
}

/** Show name of a mix without the DJ prefix (what the player shows next to [mixShowArtist]). */
fun mixShowName(title: String): String {
    val t = title.trim()
    val idx = t.indexOf(" - ")
    return if (idx > 0) t.substring(idx + 3).trim() else t
}

private val MIX_DATE_FORMATTER: java.time.format.DateTimeFormatter =
    java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy")

private fun mixDateLabel(episode: lradio.app.network.PodcastMainRepository.Episode): String? {
    val ms = episode.epochMs ?: return episode.dateRaw.trim().takeIf { it.isNotBlank() }
    return runCatching {
        java.time.Instant.ofEpochMilli(ms)
            .atZone(java.time.ZoneId.systemDefault())
            .toLocalDate()
            .format(MIX_DATE_FORMATTER)
    }.getOrNull()
}

private fun enqueueDownload(context: Context, url: String, fileName: String) {
    try {
        val req = DownloadManager.Request(Uri.parse(url)).apply {
            setTitle(fileName)
            setDescription("LRadio mix download")
            setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
            setAllowedOverRoaming(true)
            setAllowedOverMetered(true)
        }
        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        dm.enqueue(req)
    } catch (_: Exception) {
        // ignore
    }
}

