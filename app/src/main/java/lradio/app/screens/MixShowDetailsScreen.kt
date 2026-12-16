package lradio.app.screens

import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import coil.compose.AsyncImage
import lradio.app.network.PodcastMainRepository
import lradio.app.network.AirBaseScheduleRepository
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.layout.ContentScale
import kotlinx.coroutines.launch
import android.widget.Toast
import lradio.app.playlists.PlaylistApi
import lradio.app.playlists.PlaylistStore
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Slider
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.FavoriteBorder
import lradio.app.util.ShareUtils
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import lradio.app.network.sendTrackLike
import androidx.compose.foundation.layout.width
import androidx.media3.session.MediaController
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import android.net.Uri
import androidx.compose.material3.SliderDefaults
import androidx.compose.ui.text.style.TextAlign
import lradio.app.playlists.PlaylistIds
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.ExperimentalComposeUiApi
import android.view.MotionEvent
import kotlin.math.abs
import androidx.compose.foundation.Canvas
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun MixShowDetailsScreen(
    model: MixShowDetailsModel,
    controller: MediaController?,
    onBack: () -> Unit,
) {

    val context = LocalContext.current

    var noInternet by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var episodes by remember { mutableStateOf<List<PodcastMainRepository.Episode>>(emptyList()) }
    var episodeLikes by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var showLikesTotal by remember { mutableStateOf(0) }

    var expandedEpisodeId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(model.entry.title, model.entry.author) {
        loading = true
        noInternet = !isOnlineDetails(context)

        val allEpisodes = if (noInternet) {
            // Offline: use cached episodes only (no forced refresh)
            PodcastMainRepository.loadAllCached(force = false)
        } else {
            PodcastMainRepository.loadAllCached(force = true)
        }
        val showName = model.entry.title.trim()
        val filteredEpisodes = allEpisodes
            .filter { it.title.contains(showName, ignoreCase = true) }
            .sortedWith(
                compareByDescending<PodcastMainRepository.Episode> { it.epochMs ?: Long.MIN_VALUE }
                    .thenByDescending { it.dateRaw }
            )

        episodes = filteredEpisodes
        episodeLikes = filteredEpisodes.associate { it.fileName to it.likes }
        showLikesTotal = filteredEpisodes.sumOf { it.likes }
        loading = false
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.background,
                        Color(0xFF0B0B0B)
                    )
                )
            )
    ) {

        if (noInternet) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFFB00020))
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text(
                    text = "No Internet connection.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White
                )
            }
            Spacer(Modifier.height(6.dp))
        }

        LazyColumn(
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
        ) {

            item {
                val ctx = LocalContext.current
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "← Back",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        modifier = Modifier
                            .weight(1f)
                            .padding(vertical = 4.dp)
                            .clickable { onBack() }
                    )
                    IconButton(onClick = {
                        ShareUtils.share(
                            ctx,
                            "Listen to ${model.entry.title} on Luga Radio: " +
                                ShareUtils.mixShowUrl(model.entry.author, model.entry.title)
                        )
                    }) {
                        Icon(
                            imageVector = Icons.Filled.Share,
                            contentDescription = "Share MixShow",
                            tint = Color.White
                        )
                    }
                }
            }

            item {
                Card(
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF161616)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {

                        // Spotify-like blurred backdrop under cover
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(240.dp)
                                .clip(RoundedCornerShape(18.dp))
                        ) {
                            AsyncImage(
                                model = model.entry.imageUrl(),
                                contentDescription = null,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .blur(18.dp),
                            )
                            // Dark overlay so text/cover pops (very light, Spotify-ish)
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color(0xAA111111))
                            )
                            AsyncImage(
                                model = model.entry.imageUrl(),
                                contentDescription = model.entry.title,
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .fillMaxWidth()
                                    .height(220.dp)
                                    .clip(RoundedCornerShape(18.dp))
                            )
                        }

                        Spacer(Modifier.height(14.dp))

                        Text(
                            text = model.entry.title,
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth()
                        )

                        // Author
                        if (model.entry.author.isNotBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = model.entry.author,
                                style = MaterialTheme.typography.titleMedium,
                                color = Color(0xFFCCCCCC),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // Day + Time
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "${model.localDay} · ${model.localTime}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFFFF8C00)
                        )

                        Spacer(Modifier.height(10.dp))
                        MixShowLikesBadge(
                            count = showLikesTotal,
                            label = "MixShow likes"
                        )

                        // Description (9th column from air_base)
                        if (model.entry.description.isNotBlank()) {
                            Spacer(Modifier.height(12.dp))
                            ExpandableDescription(
                                text = model.entry.description,
                                collapsedMaxLines = 4
                            )
                        }
                    }
                }
            }

            item {
                val headerBg = Color(0xFF8E1A1A)
                Text(
                    text = "Available mixes:",
                    color = Color.White,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(headerBg, shape = RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                )
            }

            when {
                loading -> item {
                    Text(
                        text = "Loading…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFCCCCCC)
                    )
                }

                episodes.isEmpty() -> item {
                    Text(
                        text = "No mixes found for this show yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFCCCCCC)
                    )
                }

                else -> itemsIndexed(
                    items = episodes,
                    key = { _, it -> it.fileName }
                ) { index, ep ->
                    val rowId = ep.fileName
                    EpisodeRow(
                        episode = ep,
                        likesCount = episodeLikes[ep.fileName] ?: ep.likes,
                        isEven = (index % 2 == 0),
                        onClick = {
                            expandedEpisodeId = if (expandedEpisodeId == rowId) null else rowId
                        }
                    )
                    androidx.compose.animation.AnimatedVisibility(visible = expandedEpisodeId == rowId) {
                        EpisodeDropdownMenu(
                            episode = ep,
                            currentLikes = episodeLikes[ep.fileName] ?: ep.likes,
                            coverUrl = model.entry.imageUrl(),
                            controller = controller,
                            onLikeApplied = { newLikes ->
                                val previousLikes = episodeLikes[ep.fileName] ?: ep.likes
                                episodeLikes = episodeLikes.toMutableMap().apply {
                                    put(ep.fileName, newLikes)
                                }
                                val delta = newLikes - previousLikes
                                if (delta != 0) {
                                    showLikesTotal += delta
                                }
                            },
                            onClose = { expandedEpisodeId = null }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EpisodeRow(
    episode: PodcastMainRepository.Episode,
    likesCount: Int,
    isEven: Boolean,
    onClick: () -> Unit,
) {
    // Styled like Playlist track rows: rounded, dark alternating background. No separate date column.
    val rowBg = if (isEven) Color(0x22000000) else Color(0x33000000)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(rowBg, shape = RoundedCornerShape(16.dp))
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 12.dp)
    ) {
        Text(
            text = episode.title,
            color = Color.White,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(end = 72.dp)
        )
        MixShowLikesBadge(
            count = likesCount,
            modifier = Modifier.align(Alignment.CenterEnd)
        )
    }
}

@Composable
private fun MixShowLikesBadge(
    count: Int,
    label: String? = null,
    modifier: Modifier = Modifier
) {
    val accent = Color(0xFFFFC107)
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.End
    ) {
        label?.takeIf { it.isNotBlank() }?.let {
            Text(
                text = it,
                color = Color(0xFFBDBDBD),
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.width(6.dp))
        }
        Icon(
            imageVector = Icons.Filled.Favorite,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = count.toString(),
            color = accent,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

private fun isOnlineDetails(context: android.content.Context): Boolean {
    val cm = context.getSystemService(android.content.Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    } else {
        @Suppress("DEPRECATION")
        cm.activeNetworkInfo?.isConnected == true
    }
}


@Composable
private fun EpisodeDropdownMenu(
    episode: PodcastMainRepository.Episode,
    currentLikes: Int,
    coverUrl: String,
    controller: MediaController?,
    onLikeApplied: (Int) -> Unit,
    @Suppress("UNUSED_PARAMETER") onClose: () -> Unit,
) {

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val token = remember { PlaylistStore.getToken(context) }
    val api = remember { PlaylistApi() }

    val signatureUrl = remember(episode.title) { buildMixShowSignatureUrl(episode.title) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0x22000000), shape = RoundedCornerShape(16.dp))
            .padding(horizontal = 12.dp, vertical = 12.dp)
    ) {
        // Cover + Title (like Top40 dropdown)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center
        ) {
            val coverShape = RoundedCornerShape(16.dp)
            Box(
                modifier = Modifier
                    .size(220.dp)
                    .clip(coverShape)
            ) {
                AsyncImage(
                    model = coverUrl,
                    contentDescription = null,
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF2A2A2A), coverShape),
                    contentScale = ContentScale.Crop
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        Text(
            text = episode.title,
            color = Color.White,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(Modifier.height(10.dp))

        // Player row: play/pause + slider with optional signature background + time (Top40 style)
val positionMsState = remember { androidx.compose.runtime.mutableLongStateOf(0L) }

androidx.compose.runtime.DisposableEffect(controller) {
    val c = controller
    if (c == null) {
        onDispose { }
    } else {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                // trigger recomposition via state reads; simple no-op here
            }
        }
        c.addListener(listener)
        onDispose { c.removeListener(listener) }
    }
}

LaunchedEffect(controller) {
    while (true) {
        val c = controller
        if (c != null) positionMsState.longValue = c.currentPosition
        kotlinx.coroutines.delay(500)
    }
}

fun ensureLoadedAndPlayToggle() {
    val c = controller ?: return
    val url = episode.url()
    val mdBuilder = MediaMetadata.Builder()
        .setTitle(episode.title)
        .setArtist("MixShow")
        .setIsBrowsable(false)
        .setIsPlayable(true)
    runCatching { Uri.parse(coverUrl) }.getOrNull()?.let { mdBuilder.setArtworkUri(it) }

    val item = MediaItem.Builder()
        .setUri(Uri.parse(url))
        .setMediaMetadata(mdBuilder.build())
        .build()

    // if it's a different media item, load it
    val currentUri = c.currentMediaItem?.localConfiguration?.uri?.toString()
    if (currentUri != url) {
        c.stop()
        c.clearMediaItems()
        c.setMediaItem(item)
        c.prepare()
    }
    if (c.isPlaying) c.pause() else c.play()
}

Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.Start
) {
    IconButton(
        onClick = {
            ensureLoadedAndPlayToggle()
        }
    ) {
        Icon(
            imageVector = if (controller?.isPlaying == true) Icons.Filled.Pause else Icons.Filled.PlayArrow,
            contentDescription = "Play/Pause",
            tint = Color.White
        )
    }

    Spacer(Modifier.width(8.dp))

    Text(
        text = if (controller?.currentMediaItem?.localConfiguration?.uri?.toString() == episode.url())
            formatMsLocal(positionMsState.longValue) + " / " + formatMsLocal(controller.duration)
        else "0:00 / 0:00",
        style = MaterialTheme.typography.labelSmall,
        color = Color.White.copy(alpha = 0.9f),
        textAlign = TextAlign.Center
    )
}

val dur = (controller?.duration ?: 0L).coerceAtLeast(1L)

val isCurrentEpisode = controller?.currentMediaItem?.localConfiguration?.uri?.toString() == episode.url()
val currentFraction = if (isCurrentEpisode && dur > 0) {
    (positionMsState.longValue.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
} else 0f

ZoomableMixSignatureSeekBar(
    signatureUrl = signatureUrl,
    progress = currentFraction,
    durationMs = dur,
    enabled = isCurrentEpisode,
    onSeek = { frac ->
        val c = controller
        if (c != null && c.currentMediaItem?.localConfiguration?.uri?.toString() == episode.url()) {
            c.seekTo((dur * frac.coerceIn(0f, 1f)).toLong())
        }
    },
    modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 8.dp)
)

Spacer(Modifier.height(8.dp))


// Bottom row: centered group (MIXSHOW + like + add-to-playlist)
val accent = Color(0xFFFFC107)
Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.Center,
    verticalAlignment = Alignment.CenterVertically
) {
    Row(
        modifier = Modifier.wrapContentWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Text(
            text = "MIXSHOW",
            color = accent,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold
        )

        Spacer(Modifier.width(14.dp))

        IconButton(
            modifier = Modifier.size(40.dp),
            onClick = {
                scope.launch {
                    val result = runCatching { sendTrackLike(episode.title, delta = 1) }.getOrNull()
                    if (result?.ok == true) {
                        onLikeApplied(result.newLikes ?: (currentLikes + 1))
                        Toast.makeText(context, "Liked", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(context, "Failed to like", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        ) {
            Icon(
                imageVector = Icons.Outlined.FavoriteBorder,
                contentDescription = "Like",
                tint = accent,
                modifier = Modifier.size(22.dp)
            )
        }

        Spacer(Modifier.width(14.dp))

        IconButton(
            modifier = Modifier.size(40.dp),
            onClick = {
                val tok = token
                if (tok.isNullOrBlank()) {
                    Toast.makeText(context, "Sign in to use playlists", Toast.LENGTH_SHORT).show()
                    return@IconButton
                }
                scope.launch {
                    // Add to playlist "MixShows" (create if missing)
val name = episode.fileName.trim().ifBlank { episode.title.trim() }
val extId = PlaylistIds.externalIdFromName(name)
val playlistName = "MixShows"

val playlists = runCatching { api.listPlaylists(tok).first }.getOrDefault(emptyList())
val existing = playlists.firstOrNull { it.name.trim().equals(playlistName, ignoreCase = true) }
val pid = existing?.id ?: runCatching { api.createPlaylist(tok, playlistName)?.id }.getOrNull()

val ok = if (!pid.isNullOrBlank()) {
    runCatching { api.addTrack(tok, pid, externalId = extId, name = name) }.getOrDefault(false)
} else false

// Optional: move to top (like Top40 does for default)
if (ok && !pid.isNullOrBlank()) {
    val tracks = runCatching { api.getPlaylistTracks(tok, pid) }.getOrDefault(emptyList())
    val order = buildList {
        add(extId)
        tracks.forEach { if (it.externalId != extId) add(it.externalId) }
    }
    runCatching { api.reorder(tok, pid, order) }
}

Toast.makeText(
    context,
    if (ok) "Added to MixShows playlist" else "Failed to add to MixShows playlist",
    Toast.LENGTH_SHORT
).show()}
            }
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.PlaylistAdd,
                contentDescription = "Add to playlist",
                tint = accent,
                modifier = Modifier.size(22.dp)
            )

}
}
}
}
}
private fun enqueueDownloadMixDetails(context: android.content.Context, url: String, fileName: String) {
    try {
        val req = android.app.DownloadManager.Request(android.net.Uri.parse(url)).apply {
            setTitle(fileName)
            setDescription("LR radio mix download")
            setNotificationVisibility(android.app.DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            setDestinationInExternalPublicDir(android.os.Environment.DIRECTORY_DOWNLOADS, fileName)
            setAllowedOverRoaming(true)
            setAllowedOverMetered(true)
        }
        val dm = context.getSystemService(android.content.Context.DOWNLOAD_SERVICE) as android.app.DownloadManager
        dm.enqueue(req)
    } catch (_: Exception) {
        // ignore
    }
}
private fun buildMixShowSignatureUrl(mixName: String): String {
    // Server convention: http://lradio.in/mp3_lradio/main/podcast/Waves/<mix name>.png
    val encoded = URLEncoder.encode(mixName, "UTF-8").replace("+", "%20")
    return "http://lradio.in/mp3_lradio/main/podcast/Waves/$encoded.png"
}

private fun formatMsLocal(ms: Long): String {
    val t = (ms.coerceAtLeast(0L) / 1000L).toInt()
    val m = t / 60
    val s = t % 60
    return "%d:%02d".format(m, s)

}

@Composable
private fun ExpandableDescription(
    text: String,
    collapsedMaxLines: Int = 4
) {
    var expanded by remember { mutableStateOf(false) }
    var showMore by remember(text) { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = Color(0xFF9A9A9A),
            maxLines = if (expanded) Int.MAX_VALUE else collapsedMaxLines,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { result ->
                // Only show "..more" when the text actually overflows the collapsed state
                showMore = !expanded && (result.lineCount > collapsedMaxLines || result.hasVisualOverflow)
            }
        )

        if (showMore) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = "..more",
                color = Color(0xFFFF8C00),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier
                    .align(Alignment.End)
                    .clickable { expanded = true }
            )
        }
    }
}


@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun ZoomableMixSignatureSeekBar(
    signatureUrl: String?,
    progress: Float,
    durationMs: Long,
    enabled: Boolean,
    onSeek: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    var zoom by remember { mutableStateOf(1f) }
    var widthPx by remember { mutableStateOf(1f) }
    var dragProgress by remember { mutableStateOf(progress.coerceIn(0f, 1f)) }
    var lastSingleX by remember { mutableStateOf(0f) }
    var lastSpan by remember { mutableStateOf(0f) }

    LaunchedEffect(progress) {
        dragProgress = progress.coerceIn(0f, 1f)
    }

    fun viewportStartFraction(currentZoom: Float, centerFraction: Float): Float {
        if (currentZoom <= 1f) return 0f
        val visibleFraction = 1f / currentZoom
        return (centerFraction - visibleFraction / 2f).coerceIn(0f, 1f - visibleFraction)
    }

    fun offsetForProgress(currentZoom: Float, centerFraction: Float): Float {
        if (currentZoom <= 1f) return 0f
        val startFraction = viewportStartFraction(currentZoom, centerFraction)
        return -(startFraction * currentZoom * widthPx)
    }

    val effectiveProgress = dragProgress.coerceIn(0f, 1f)
    val safeZoom = zoom.coerceAtLeast(1f)
    val offsetX = offsetForProgress(safeZoom, effectiveProgress)
    val viewportFractionStart = viewportStartFraction(safeZoom, effectiveProgress)
    val viewportFractionEnd = if (safeZoom > 1f) {
        (viewportFractionStart + 1f / safeZoom).coerceIn(0f, 1f)
    } else {
        1f
    }
    val blockStartMs = (durationMs.coerceAtLeast(0L) * viewportFractionStart).toLong()
    val blockEndMs = (durationMs.coerceAtLeast(0L) * viewportFractionEnd).toLong()

    Column(modifier = modifier) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0x22000000))
                .onSizeChanged { widthPx = it.width.toFloat().coerceAtLeast(1f) }
                .pointerInteropFilter { event ->
                    if (!enabled) return@pointerInteropFilter false
                    when (event.actionMasked) {
                        MotionEvent.ACTION_DOWN -> {
                            lastSingleX = event.x
                            lastSpan = 0f
                            if (zoom <= 1f) {
                                dragProgress = (event.x / widthPx).coerceIn(0f, 1f)
                                onSeek(dragProgress)
                            }
                            true
                        }
                        MotionEvent.ACTION_POINTER_DOWN -> {
                            if (event.pointerCount >= 2) {
                                lastSpan = abs(event.getX(1) - event.getX(0))
                            }
                            true
                        }
                        MotionEvent.ACTION_MOVE -> {
                            if (event.pointerCount >= 2) {
                                val span = abs(event.getX(1) - event.getX(0))
                                if (lastSpan > 0f && span > 0f) {
                                    val factor = span / lastSpan
                                    if (factor.isFinite() && factor > 0f) {
                                        zoom = (zoom * factor).coerceIn(1f, 5f)
                                    }
                                }
                                lastSpan = span
                            } else if (event.pointerCount == 1) {
                                val x = event.x
                                if (zoom <= 1f) {
                                    dragProgress = (x / widthPx).coerceIn(0f, 1f)
                                } else {
                                    val deltaFraction = (x - lastSingleX) / (widthPx * zoom.coerceAtLeast(1f))
                                    dragProgress = (dragProgress - deltaFraction).coerceIn(0f, 1f)
                                }
                                lastSingleX = x
                                onSeek(dragProgress)
                            }
                            true
                        }
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                            lastSpan = 0f
                            true
                        }
                        MotionEvent.ACTION_POINTER_UP -> {
                            if (event.pointerCount - 1 < 2) {
                                lastSpan = 0f
                                val remainingIndex = if (event.actionIndex == 0) 1 else 0
                                if (remainingIndex in 0 until event.pointerCount) {
                                    lastSingleX = event.getX(remainingIndex)
                                }
                            }
                            true
                        }
                        else -> false
                    }
                }
        ) {
            AsyncImage(
                model = signatureUrl,
                contentDescription = null,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = zoom
                        scaleY = 1.9f
                        transformOrigin = TransformOrigin(0f, 0.5f)
                        translationX = offsetX
                    },
                contentScale = ContentScale.FillBounds,
                alpha = if (enabled) 0.95f else 0.7f
            )

            Canvas(modifier = Modifier.fillMaxSize()) {
                val progressX = if (zoom > 1f) {
                    size.width / 2f
                } else {
                    size.width * effectiveProgress
                }
                drawRect(
                    color = Color.Black.copy(alpha = 0.22f),
                    topLeft = Offset(progressX, 0f),
                    size = androidx.compose.ui.geometry.Size((size.width - progressX).coerceAtLeast(0f), size.height)
                )
                drawRect(
                    color = Color.White.copy(alpha = 0.22f),
                    size = androidx.compose.ui.geometry.Size(progressX.coerceIn(0f, size.width), size.height)
                )
                drawLine(
                    color = Color.White,
                    start = Offset(progressX, 0f),
                    end = Offset(progressX, size.height),
                    strokeWidth = 3.dp.toPx()
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = formatMsLocal(blockStartMs),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.75f)
            )
            Text(
                text = formatMsLocal(blockEndMs),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.75f)
            )
        }
    }
}

