package lradio.app.screens

import android.annotation.SuppressLint

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.ThumbDown
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import coil.compose.AsyncImage
import coil.request.ImageRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import lradio.app.R
import java.util.Locale
import lradio.app.network.Top40Repository
import lradio.app.network.ArtworkRepository
import lradio.app.network.TrackBaseRepository
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.content.SharedPreferences
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import android.content.Context
import android.net.Uri
import android.widget.Toast
import org.json.JSONArray
import lradio.app.network.sendTrackLike
import lradio.app.network.sendTrackDislike
import lradio.app.ui.SharePreviewDialog
import lradio.app.util.ShareRequest
import lradio.app.util.ShareUtils
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.DisposableEffect
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults


@Composable
fun Top40Screen(
    controller: MediaController?
) {
    val repo = remember { Top40Repository() }
    val listState = rememberLazyListState()

    var top40 by remember { mutableStateOf(Top40Repository.Top40Index.EMPTY) }

    // artwork cache: key -> url
    var artworkCache by remember { mutableStateOf<Map<String, String?>>(emptyMap()) }
    val onArtworkCached: (String, String?) -> Unit = { key, url ->
        artworkCache = artworkCache.toMutableMap().apply { put(key, url) }
    }

    val context = LocalContext.current
    LaunchedEffect(Unit) {
        val cached = loadTop40Cache(context)
        // Try network first; fall back to cache (offline).
        top40 = runCatching { repo.loadTop40Keys() }.getOrNull()
            ?.takeIf { it.entries.isNotEmpty() }
            ?.also { saveTop40Cache(context, it) }
            ?: (cached ?: Top40Repository.Top40Index.EMPTY)
    }

    var expandedRowId by remember { mutableStateOf<String?>(null) }
    var shareRequest by remember { mutableStateOf<ShareRequest?>(null) }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF5A1200))
        ) {
            item {
                // Header like Tracks played
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFFB03232).copy(alpha = 0.25f))
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = "TOP 40:",
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.titleSmall
                    )
                }
            }

            itemsIndexed(top40.entries) { idx, entry ->
                val (artist, title) = splitArtistTitle(entry.rawTitle)
                val row = PlayedTrack(
                    time = String.format(Locale.US, "%02d", idx + 1),
                    artist = artist,
                    title = title,
                    picture = null
                )
                val rowId = "top40_$idx"
                Top40PlayedTrackRow(
                    controller = controller,
                    item = row,
                    rawTitle = entry.rawTitle,
                    baseStyle = entry.style,
                    position = idx + 1,
                    isEven = idx % 2 == 0,
                    artworkCache = artworkCache,
                    onArtworkCached = onArtworkCached,
                    rowId = rowId,
                    expandedRowId = expandedRowId,
                    onExpandedRowChange = { expandedRowId = it },
                    onShare = { req -> shareRequest = req }
                )
            }
        
            item {
                Spacer(modifier = Modifier.height(12.dp))
                // Footer вынесен в общий Scaffold.bottomBar
            }
}

        // Scrollbar on the right
        LazyColumnScrollbar(
            state = listState,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 2.dp)
        )
    }

    // Share preview (landscape / story) — same dialog as on the main screen, with the chart rank.
    SharePreviewDialog(
        request = shareRequest,
        onDismiss = { shareRequest = null }
    )
}

@Composable
private fun Top40PlayedTrackRow(
    controller: MediaController?,
    item: PlayedTrack,
    rawTitle: String,
    baseStyle: String,
    position: Int,
    isEven: Boolean,
    artworkCache: Map<String, String?>,
    onArtworkCached: (String, String?) -> Unit,
    rowId: String,
    expandedRowId: String?,
    onExpandedRowChange: (String?) -> Unit,
    onShare: (ShareRequest) -> Unit = {}
) {
    // Same layout + dropdown actions as "Tracks played"
    val baseRowBg = if (isEven) Color(0xFFB03232) else Color(0xFFA22A2A)
    // Visual gradation by rank:
    //  - 1..5  : brighter/lighter (semi-transparent)
    //  - 6..20 : slightly lighter
    //  - 21..40: unchanged
    val rowBg = when {
        position in 1..5 -> androidx.compose.ui.graphics.lerp(baseRowBg, Color.White, 0.25f).copy(alpha = 0.55f)
        position in 6..20 -> androidx.compose.ui.graphics.lerp(baseRowBg, Color.White, 0.14f).copy(alpha = 0.75f)
        else -> baseRowBg
    }
    val accentYellow = Color(0xFFFFC107)

    val key = remember(item.artist, item.title) { "${item.artist}|||${item.title}" }
    var searchedArtUrl by remember(key) { mutableStateOf(artworkCache[key]) }
    var expandedArtUrl by remember(key) { mutableStateOf<String?>(null) }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val baseRepo = remember { TrackBaseRepository() }
    val coverCacheId = remember(key) { "top40|$key|cover600" }
    val coverLargeCacheId = remember(key) { "top40|$key|coverLarge" }
    var cachedCoverUri by remember(key) { mutableStateOf(loadCachedArtworkUri(context, coverCacheId)) }
    var cachedLargeCoverUri by remember(key) { mutableStateOf(loadCachedArtworkUri(context, coverLargeCacheId)) }

    val waveCacheId = remember(key) { "top40|$key|wave" }
    var cachedWaveUri by remember(key) { mutableStateOf(loadCachedWaveUri(context, waveCacheId)) }

    var meta by remember(key) { mutableStateOf<TrackBaseRepository.TrackMeta?>(null) }
    val menuExpanded = expandedRowId == rowId

    LaunchedEffect(key) {
        meta = runCatching { baseRepo.getMetaFor("${item.artist} - ${item.title}") }.getOrNull()
    }

    LaunchedEffect(key) {
        if (searchedArtUrl == null) {
            val found = ArtworkRepository.findArtworkUrl(item.artist, item.title)
            onArtworkCached(key, found)
            searchedArtUrl = found
        }
        // Warm disk cache for offline artwork usage.
        val url = searchedArtUrl?.trim().orEmpty()
        if (url.isNotBlank() && isOnline(context)) {
            if (cachedCoverUri == null) {
                ensureArtworkCached(context, coverCacheId, url)?.let { cachedCoverUri = it }
            }
        }
    }

    // When the row is expanded, try to load a higher-resolution cover.
    LaunchedEffect(menuExpanded, key) {
        if (menuExpanded && expandedArtUrl == null) {
            expandedArtUrl = ArtworkRepository.findArtworkUrlHighRes(item.artist, item.title)
        }
        val hi = expandedArtUrl?.trim().orEmpty()
        if (menuExpanded && hi.isNotBlank()) {
            ensureArtworkCached(context, coverCacheId, hi)?.let { cachedCoverUri = it }
            // also cache for the large cover (prefer a larger variant when possible)
            val largeHi = deriveLargeArtworkUrl(hi)
            ensureArtworkCached(context, coverLargeCacheId, largeHi)?.let { cachedLargeCoverUri = it }
        }
    }

    val imageUrl = searchedArtUrl

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        // Prefer style from TOP40 base; fallback to meta (if any).
        val style = baseStyle.trim().ifBlank { meta?.style?.trim().orEmpty() }
        val shownLikes = meta?.likes ?: 0
        val displayName = remember(item.artist, item.title) {
            listOf(item.artist.trim(), item.title.trim())
                .filter { it.isNotBlank() }
                .joinToString(" - ")
                .ifBlank { "Unknown track" }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(rowBg.copy(alpha = 0.45f), shape = RoundedCornerShape(16.dp))
                // Tap toggles the action "dropdown" under the full row (like My Playlists).
                .clickable { onExpandedRowChange(if (menuExpanded) null else rowId) }
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Thumbnail (same size/look as in My Playlists list)
            val thumbShape = RoundedCornerShape(12.dp)
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(thumbShape)
                    .background(Color(0x22000000), thumbShape)
            ) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(cachedCoverUri ?: expandedArtUrl ?: imageUrl)
                        .crossfade(true)
                        .build(),
                    contentDescription = null,
                    modifier = Modifier
                        .matchParentSize(),
                    contentScale = ContentScale.Crop,
                    placeholder = painterResource(id = R.drawable.lugaradio_white),
                    error = painterResource(id = R.drawable.lugaradio_white)
                )

                // Rank badge (Top40)
                Text(
                    text = item.time,
                    color = accentYellow,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(2.dp)
                        .background(Color(0x66000000), RoundedCornerShape(4.dp))
                        .padding(horizontal = 4.dp, vertical = 1.dp),
                    maxLines = 1,
                    overflow = TextOverflow.Clip
                )
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = displayName,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = Color.White
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        styleToIcon(style),
                        contentDescription = "Style",
                        tint = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = style.ifBlank { "" },
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xCCFFFFFF),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Icon(
                        Icons.Filled.Favorite,
                        contentDescription = "Likes",
                        tint = Color(0xCCFFFFFF),
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "$shownLikes",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xCCFFFFFF)
                    )
                }
            }

            // Small hint icon (menu is opened by tapping the whole row)
            Icon(
                imageVector = Icons.Filled.MoreVert,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.85f),
                modifier = Modifier.size(20.dp)
            )
        }
    }

    AnimatedVisibility(visible = menuExpanded) {
        val accent = Color(0xFFFFC107)

        // Prefer style from TOP40 base; fallback to meta (if any).
        val style = baseStyle.trim().ifBlank { meta?.style?.trim().orEmpty() }
        val shownLikes = meta?.likes ?: 0

        val titleForFile = rawTitle.trim().ifBlank {
            listOf(item.artist.trim(), item.title.trim()).filter { it.isNotBlank() }.joinToString(" - ")
        }
        val titleForUrl = remember(titleForFile) { stripMp3Ext(titleForFile) }

        val trackUrl = remember(style, titleForUrl) { buildTop40TrackUrl(style, titleForUrl) }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF8E2424))
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            // Cover (same size as on main screen player bar)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center
            ) {
                
                val coverShape = RoundedCornerShape(16.dp)
                Box(
                    modifier = Modifier
                        .size(264.dp)
                        .clip(coverShape)
                ) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            // Use a high-res cover if available, to avoid a blurry enlarged image.
                            .data(cachedLargeCoverUri ?: expandedArtUrl ?: imageUrl?.let { deriveLargeArtworkUrl(it) } ?: cachedCoverUri ?: imageUrl)
                            .crossfade(true)
                            // Force Coil to fetch a properly-sized image for the large cover.
                            .size(coil.size.Size.ORIGINAL)
                            .build(),
                        contentDescription = null,
                        modifier = Modifier
                            .matchParentSize()
                            .background(Color(0xFF2A2A2A), coverShape),
                        contentScale = ContentScale.Crop,
                        placeholder = painterResource(id = R.drawable.lugaradio_white),
                        error = painterResource(id = R.drawable.lugaradio_white)
                    )

                    TrackStyleBadge(
                        style = baseStyle,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                    )
                }
}

            Spacer(modifier = Modifier.height(10.dp))

            // Waveform ("signature") under seekbar (cached on disk for offline use)
            LaunchedEffect(menuExpanded, trackUrl) {
                if (!menuExpanded || trackUrl == null) return@LaunchedEffect
                // 1) load from disk cache
                cachedWaveUri = loadCachedWaveUri(context, waveCacheId)
                // 2) if online -> fetch waveform png (if exists) and cache it
                if (true) {
                    // Top40 signature URL format:
                    // https://lradio.in/mp3_lradio/main/base/<style>/Waves/<track name without .mp3>.png
                    val waveUrl = buildTop40WaveUrl(style, titleForUrl)
                    if (!waveUrl.isNullOrBlank()) {
                        ensureWaveCachedIfExists(context, waveCacheId, waveUrl)?.let { cachedWaveUri = it }
                    }
                }
            }

            // Mini player (under cover)
            if (trackUrl != null) {
                MiniControllerTrackPlayer(
                    controller = controller,
                    trackUrl = trackUrl,
                    artworkUrl = cachedCoverUri ?: expandedArtUrl ?: imageUrl,
                    waveformUri = cachedWaveUri,
                    artist = item.artist,
                    title = item.title
                )
                Spacer(modifier = Modifier.height(10.dp))
            } else {
                Text(
                    text = "No playback link available",
                    color = Color.White.copy(alpha = 0.85f),
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
            }

            // Action icons row (under player)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = styleToIcon(style),
                    contentDescription = "Style",
                    tint = accent
                )
                if (style.isNotBlank()) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = style.uppercase(),
                        color = accent,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Spacer(modifier = Modifier.width(14.dp))

                // Like + count
                IconButton(
                    onClick = {
                        val fullTitle = "${item.artist} - ${item.title}".trim()
                        val trackKey = normalizeKey(fullTitle)
                        val nowMs = System.currentTimeMillis()
                        val canLike = trackKey.isNotBlank() && (nowMs - getLastLikeTsMs(context, trackKey)) >= 3 * 60 * 1000
                        if (!canLike) {
                            Toast.makeText(context, "You can like this track once every 3 minutes", Toast.LENGTH_SHORT).show()
                            return@IconButton
                        }

                        scope.launch {
                            // Server expects the original catalog title (as in base.txt), not a normalized key.
                            val trackForServer = meta?.rawTitle?.trim().takeIf { !it.isNullOrBlank() }
                                ?: rawTitle.trim().takeIf { it.isNotBlank() }
                                ?: fullTitle

                            val result = sendTrackLike(trackForServer, delta = 1)
                            if (result.ok) {
                                setLastLikeTsMs(context, trackKey, nowMs)
                                // Optimistic UI update (use server-provided count when available).
                                val newCount = result.newLikes
                                    ?: (meta?.likes?.plus(1) ?: (shownLikes + 1).coerceAtLeast(1))
                                meta = meta?.copy(likes = newCount)
                                    ?: runCatching { baseRepo.getMetaFor(trackForServer, force = true) }.getOrNull()
                                Toast.makeText(context, "Liked", Toast.LENGTH_SHORT).show()
                            } else {
                                val msg = mapLikeErrorToEnglish(result.errorDesc)
                                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                ) {
                    Icon(
                        imageVector = Icons.Filled.Favorite,
                        contentDescription = "Like",
                        tint = accent
                    )
                }

                Text(
                    text = shownLikes.toString(),
                    color = accent,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(start = 2.dp)
                )
                Spacer(modifier = Modifier.width(14.dp))
                // Dislike (site track_dislike.php; requires the signed-in API token)
                IconButton(
                    onClick = {
                        val tk = lradio.app.playlists.PlaylistStore.getToken(context)
                        if (tk.isNullOrBlank()) {
                            Toast.makeText(context, "Sign in to dislike tracks", Toast.LENGTH_SHORT).show()
                            return@IconButton
                        }
                        scope.launch {
                            val trackForServer = meta?.rawTitle?.trim().takeIf { !it.isNullOrBlank() }
                                ?: rawTitle.trim().takeIf { it.isNotBlank() }
                                ?: "${item.artist} - ${item.title}".trim()
                            val res = sendTrackDislike(context, trackForServer, tk)
                            if (res.ok) {
                                res.likes?.let { n ->
                                    meta = (meta ?: runCatching { baseRepo.getMetaFor(trackForServer, force = true) }.getOrNull())
                                        ?.copy(likes = n)
                                }
                                Toast.makeText(context, "Disliked", Toast.LENGTH_SHORT).show()
                            } else {
                                Toast.makeText(context, res.errorDesc ?: "Dislike failed", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                ) {
                    Icon(
                        imageVector = Icons.Filled.ThumbDown,
                        contentDescription = "Dislike",
                        tint = accent
                    )
                }

                Spacer(modifier = Modifier.width(14.dp))

                // Share (same preview dialog as the main page, + Top 40 rank badge on the cover)
                IconButton(
                    onClick = {
                        val fullTitle = "${item.artist} - ${item.title}".trim()
                        val catalogName = meta?.rawTitle?.trim().takeIf { !it.isNullOrBlank() } ?: fullTitle
                        val url = ShareUtils.trackUrl(catalogName)
                        val shareTitle = item.title.ifBlank { catalogName }
                        val shareArtist = item.artist.ifBlank { "LUGA RADIO" }
                        onShare(
                            ShareRequest(
                                title = shareTitle,
                                artist = shareArtist,
                                shareUrl = url,
                                coverUrl = expandedArtUrl ?: imageUrl ?: cachedCoverUri?.toString(),
                                subtitle = null,
                                shareText = "Listen to $shareArtist - $shareTitle on Luga Radio: $url",
                                rank = position
                            )
                        )
                    }
                ) {
                    Icon(
                        imageVector = Icons.Filled.Share,
                        contentDescription = "Share",
                        tint = accent
                    )
                }

                Spacer(modifier = Modifier.width(14.dp))



                // Add to playlist
                IconButton(
                    onClick = {
                        val fullTitle = "${item.artist} - ${item.title}".trim()
                        scope.launch {
                            val ok = runCatching { addToPlaylist(context, fullTitle) }.getOrDefault(false)
                            Toast.makeText(
                                context,
                                if (ok) "Added to playlist" else "Failed to add to playlist",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                ) {
                    Icon(
						imageVector = Icons.AutoMirrored.Filled.PlaylistAdd,
                        contentDescription = "Add to playlist",
                        tint = accent
                    )
                }

                Spacer(modifier = Modifier.width(14.dp))
            }
        }
    }
}

@SuppressLint("FrequentlyChangedStateReadInComposition")
@Composable
private fun LazyColumnScrollbar(
    state: LazyListState,
    modifier: Modifier = Modifier
) {
    val layoutInfo = state.layoutInfo
    val visibleItems = layoutInfo.visibleItemsInfo
    if (layoutInfo.totalItemsCount == 0 || visibleItems.isEmpty()) return

    val viewportHeightPx = (layoutInfo.viewportEndOffset - layoutInfo.viewportStartOffset).toFloat()
    if (viewportHeightPx <= 0f) return

    val avgItemSizePx = (visibleItems.sumOf { it.size }.toFloat() / visibleItems.size.coerceAtLeast(1))
    val totalContentHeightPx = avgItemSizePx * layoutInfo.totalItemsCount
    if (totalContentHeightPx <= viewportHeightPx + 1f) return

    val scrollY = state.firstVisibleItemIndex * avgItemSizePx + state.firstVisibleItemScrollOffset
    val thumbHeight = (viewportHeightPx * viewportHeightPx / totalContentHeightPx)
        .coerceIn(24f, viewportHeightPx)

    val maxThumbTop = (viewportHeightPx - thumbHeight).coerceAtLeast(0f)
    val thumbTop = ((scrollY / (totalContentHeightPx - viewportHeightPx)) * maxThumbTop)
        .coerceIn(0f, maxThumbTop)

    val trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
    val thumbColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)

    Canvas(
        modifier = modifier
            .fillMaxHeight()
            .width(4.dp)
    ) {
        drawRoundRect(
            color = trackColor,
            topLeft = Offset(0f, 0f),
            size = Size(size.width, size.height),
            cornerRadius = CornerRadius(x = size.width, y = size.width)
        )
        drawRoundRect(
            color = thumbColor,
            topLeft = Offset(0f, thumbTop),
            size = Size(size.width, thumbHeight),
            cornerRadius = CornerRadius(x = size.width, y = size.width)
        )
    }
}

@Composable
private fun BookmarkStripes(
    modifier: Modifier = Modifier,
    color: Color
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(3.dp),
        horizontalAlignment = Alignment.End
    ) {
        Box(
            modifier = Modifier
                .width(16.dp)
                .height(3.dp)
                .background(color, RoundedCornerShape(2.dp))
        )
        Box(
            modifier = Modifier
                .width(16.dp)
                .height(3.dp)
                .background(color, RoundedCornerShape(2.dp))
        )
    }
}

// --- Track actions (copied from MainScreen to keep TOP40 standalone) ---

private const val TOP40_PREFS = "main_screen_cache"
private const val KEY_PLAYLIST_SET = "playlist_set"

private fun top40Prefs(context: Context) =
    context.getSharedPreferences(TOP40_PREFS, Context.MODE_PRIVATE)

private fun getLastLikeTsMs(context: Context, trackKey: String): Long {
    if (trackKey.isBlank()) return 0L
    return top40Prefs(context).getLong("like_ts_$trackKey", 0L)
}

private fun setLastLikeTsMs(context: Context, trackKey: String, tsMs: Long) {
    if (trackKey.isBlank()) return
    top40Prefs(context).edit().putLong("like_ts_$trackKey", tsMs).apply()
}

private suspend fun addToPlaylist(context: Context, trackTitle: String): Boolean {
    val t = trackTitle.trim()
    if (t.isBlank()) return false

    val token = lradio.app.playlists.PlaylistStore.getToken(context)
    if (token.isNullOrBlank()) return false

    val baseRepo = lradio.app.network.TrackBaseRepository()
    val meta = runCatching { baseRepo.getMetaFor(t) }.getOrNull()
    val catalogName = meta?.rawTitle?.trim().takeIf { !it.isNullOrBlank() } ?: t
    val extId = lradio.app.playlists.PlaylistIds.externalIdFromName(catalogName)

    val api = lradio.app.playlists.PlaylistApi()
    return runCatching {
    val ok = api.addTrackToDefault(token, externalId = extId, name = catalogName)
    if (ok) {
        val defId = lradio.app.playlists.PlaylistStore.getDefaultPlaylistId(context)
            ?: api.listPlaylists(token).second.also { if (it != null) lradio.app.playlists.PlaylistStore.setDefaultPlaylistId(context, it) }
        if (defId != null) {
            val tracks = api.getPlaylistTracks(token, defId)
            val order = buildList {
                add(extId)
                tracks.forEach { if (it.externalId != extId) add(it.externalId) }
            }
            api.reorder(token, defId, order)
        }
    }
    ok
}.getOrDefault(false)
}


private fun styleToIcon(style: String?): ImageVector {
    return when (style?.trim()?.lowercase()) {
        "trance" -> Icons.Filled.GraphicEq
        "house" -> Icons.Filled.Home
        "chill" -> Icons.Filled.AcUnit
        "re" -> Icons.Filled.MusicNote
        else -> Icons.Filled.MusicNote
    }
}


private fun normalizeKey(raw: String): String {
    return raw
        .lowercase()
        .replace('–', '-')
        .replace('—', '-')
        .replace('_', ' ')
        .replace(Regex("(?i)\\.mp3\\s*$"), "")
        .replace(Regex("\\s*-\\s*"), "-")
        .replace(Regex("\\s+"), " ")
        .trim()
}

private fun splitArtistTitle(full: String): Pair<String, String> {
    val s0 = full.trim()
    val s = if (s0.lowercase().endsWith(".mp3")) s0.dropLast(4) else s0
    if (s.isBlank()) return "" to ""
    val parts = s.split(" - ", limit = 2)
    return if (parts.size == 2) parts[0].trim() to parts[1].trim() else "" to s
}

private fun mapLikeErrorToEnglish(raw: String?): String {
    val s = raw?.trim().orEmpty()
    if (s.isBlank()) return "Like failed"

    val lower = s.lowercase()
    return when {
        // Server often returns Russian error_desc. Normalize the most common ones.
        "трек" in lower && "не найден" in lower -> "Track not found"
        "track" in lower && "not found" in lower -> "Track not found"
        "timeout" in lower -> "Network timeout"
        "http" in lower && lower.contains("4") -> "Request failed"
        else -> s
    }
}


private fun buildTop40TrackUrl(styleRaw: String, titleRaw: String): String? {
    val style = styleRaw.trim().lowercase()
    if (style.isBlank()) return null

    var filename = titleRaw.trim()
    if (filename.isBlank()) return null
    if (!filename.lowercase().endsWith(".mp3")) {
        filename += ".mp3"
    }

    // Encode filename for URL path (spaces, etc.)
    val encoded = Uri.encode(filename)
    return "http://lradio.in/mp3_lradio/main/base/$style/$encoded"
}

/**
 * Top40 signature URL format:
 * https://lradio.in/mp3_lradio/main/base/<style>/Waves/<track name without .mp3>.png
 */
private fun buildTop40WaveUrl(styleRaw: String, titleNoExtRaw: String): String? {
    val style = styleRaw.trim().lowercase()
    if (style.isBlank()) return null

    val title = stripMp3Ext(titleNoExtRaw.trim())
    if (title.isBlank()) return null

    val filename = "$title.png"
    val encoded = encodePathSegment(filename)
    return "http://lradio.in/mp3_lradio/main/base/$style/Waves/$encoded"
}

private fun encodePathSegment(raw: String): String {
    // URLEncoder encodes spaces as '+', but we need '%20' for URL paths.
    return URLEncoder.encode(raw, StandardCharsets.UTF_8.toString()).replace("+", "%20")
}

/**
 * Best-effort attempt to derive a larger artwork URL.
 * If we can't confidently transform it, we fall back to the original URL.
 */
private fun deriveLargeArtworkUrl(url: String): String {
    val u = url.trim()
    if (u.isBlank()) return u

    val candidates = listOf(
        u.replace("600x600", "1200x1200"),
        u.replace("/600/", "/1200/"),
        u.replace("=600", "=1200"),
        u.replace("w=600", "w=1200").replace("h=600", "h=1200")
    )
    return candidates.firstOrNull { it != u } ?: u
}

@Composable
private fun MiniControllerTrackPlayer(
    controller: MediaController?,
    trackUrl: String,
    artworkUrl: Any?,
    waveformUri: Uri?,
    artist: String,
    title: String
) {
    val context = LocalContext.current

    val currentUri = controller
        ?.currentMediaItem
        ?.localConfiguration
        ?.uri
        ?.toString()

    val isActiveTrack = currentUri == trackUrl
    val isPlaying = (controller?.isPlaying == true) && isActiveTrack

    var durationMs by remember { mutableLongStateOf(0L) }
    var positionMs by remember { mutableLongStateOf(0L) }

    DisposableEffect(controller) {
        if (controller == null) return@DisposableEffect onDispose { }
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                durationMs = controller.duration.coerceAtLeast(0L)
            }
        }
        controller.addListener(listener)
        onDispose { controller.removeListener(listener) }
    }

    LaunchedEffect(controller, isActiveTrack) {
        while (true) {
            if (controller != null && isActiveTrack) {
                positionMs = controller.currentPosition.coerceAtLeast(0L)
                val d = controller.duration
                if (d > 0) durationMs = d
            } else {
                positionMs = 0L
                durationMs = 0L
            }
            kotlinx.coroutines.delay(300)
        }
    }

    fun ensureLoadedAndPlayToggle() {
        val c = controller
        if (c == null) {
            Toast.makeText(context, "Player is unavailable", Toast.LENGTH_SHORT).show()
            return
        }

        // If radio stream was playing, this will stop it and switch the session to the track.
        if (!isActiveTrack) {
            val mdBuilder = MediaMetadata.Builder()
                .setArtist(artist)
                .setTitle(title)
                        .setIsBrowsable(false)
                        .setIsPlayable(true)

            val artAny = artworkUrl
            when (artAny) {
                is Uri -> mdBuilder.setArtworkUri(artAny)
                is String -> {
                    val art = artAny.trim()
                    if (art.isNotBlank()) {
                        runCatching { Uri.parse(art) }.getOrNull()?.let { mdBuilder.setArtworkUri(it) }
                    }
                }
                else -> {
                    val art = artAny?.toString()?.trim().orEmpty()
                    if (art.isNotBlank()) {
                        runCatching { Uri.parse(art) }.getOrNull()?.let { mdBuilder.setArtworkUri(it) }
                    }
                }
            }

            val md = mdBuilder.build()
            val item = MediaItem.Builder()
                .setUri(Uri.parse(trackUrl))
                .setMediaMetadata(md)
                .build()

            c.stop()
            c.clearMediaItems()
            c.setMediaItem(item)
            c.prepare()
        }

        if (c.isPlaying) c.pause() else c.play()
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "${artist.trim()} - ${title.trim()}".trim(' ', '-'),
            color = Color.White,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            IconButton(onClick = { ensureLoadedAndPlayToggle() }) {
                Icon(
                    imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = if (isPlaying) "Pause" else "Play",
                    tint = Color.White
                )
            }

            val dur = durationMs.coerceAtLeast(1L)

            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 8.dp)
                    .height(32.dp)
            ) {
                waveformUri?.let { wave ->
                    AsyncImage(
                        model = wave,
                        contentDescription = "Waveform",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.FillWidth,
                        alpha = 0.85f
                    )
                }

                Slider(
                    value = if (isActiveTrack) (positionMs.toFloat() / dur.toFloat()).coerceIn(0f, 1f) else 0f,
                    onValueChange = { frac ->
                        val c = controller
                        if (c != null && isActiveTrack) {
                            val seekTo = (dur * frac).toLong()
                            c.seekTo(seekTo)
                        }
                    },
                    enabled = isActiveTrack,
                    colors = if (waveformUri != null) {
                        SliderDefaults.colors(
                            activeTrackColor = Color.Transparent,
                            inactiveTrackColor = Color.Transparent
                        )
                    } else {
                        SliderDefaults.colors()
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }


            Text(
                text = if (isActiveTrack) formatMs(positionMs) + " / " + formatMs(durationMs) else "0:00 / 0:00",
                color = Color.White.copy(alpha = 0.9f),
                style = MaterialTheme.typography.labelSmall
            )
        }
    }
}



@Composable
private fun TrackStyleBadgeCompact(
    style: String,
    modifier: Modifier = Modifier
) {
    val s = style.trim()
    if (s.isBlank()) return

    Surface(
        modifier = modifier,
        color = Color.Black.copy(alpha = 0.55f),
        shape = RectangleShape
    ) {
        Text(
            text = s,
            color = Color.White.copy(alpha = 0.95f),
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.sp),
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
        )
    }
}

@Composable
private fun TrackStyleBadge(
    style: String,
    modifier: Modifier = Modifier
) {
    val s = style.trim()
    if (s.isBlank()) return

    Surface(
        modifier = modifier,
        color = Color.Black.copy(alpha = 0.6f),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = when (s.lowercase()) {
                    "trance" -> Icons.Filled.GraphicEq
                    "house" -> Icons.Filled.Home
                    "chill" -> Icons.Filled.AcUnit
                    else -> Icons.Filled.MusicNote
                },
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.95f),
                modifier = Modifier.size(14.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = s,
                color = Color.White.copy(alpha = 0.95f),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
private fun formatMs(ms: Long): String {
    val totalSec = (ms / 1000).coerceAtLeast(0)
    val m = totalSec / 60
    val s = totalSec % 60
    return String.format(Locale.US, "%d:%02d", m, s)
}

// NOTE: artwork lookup moved to lradio.app.network.ArtworkRepository


// ---- TOP40 offline + media caches (artwork + waveform) ----

private fun stripMp3Ext(raw: String?): String {
    val s0 = raw?.trim().orEmpty()
    return if (s0.lowercase().endsWith(".mp3")) s0.dropLast(4) else s0
}

private fun isOnline(context: Context): Boolean {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        // Some devices/networks don't report VALIDATED even though Internet works.
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    } else {
        @Suppress("DEPRECATION")
        cm.activeNetworkInfo?.isConnectedOrConnecting == true
    }
}

// ---- Artwork disk cache (download to filesDir; works offline) ----
private const val TOP40_ART_CACHE_DIR = "artwork_cache"

private fun artKey(externalId: String): String {
    return runCatching {
        val md = MessageDigest.getInstance("MD5")
        val bytes = md.digest(externalId.toByteArray(Charsets.UTF_8))
        bytes.joinToString("") { b -> "%02x".format(b) }
    }.getOrElse { externalId.hashCode().toString() }
}

private fun artFileFor(context: Context, externalId: String): File {
    val dir = File(context.filesDir, TOP40_ART_CACHE_DIR)
    if (!dir.exists()) dir.mkdirs()
    return File(dir, "${artKey(externalId)}.img")
}

private fun loadCachedArtworkUri(context: Context, externalId: String): Uri? {
    if (externalId.isBlank()) return null
    val f = artFileFor(context, externalId)
    return if (f.exists() && f.length() > 0) Uri.fromFile(f) else null
}

private suspend fun ensureArtworkCached(context: Context, externalId: String, artUrl: String): Uri? {
    if (externalId.isBlank() || artUrl.isBlank()) return null
    val f = artFileFor(context, externalId)
    if (f.exists() && f.length() > 0) return Uri.fromFile(f)
    return withContext(Dispatchers.IO) {
        runCatching {
            val url = URL(artUrl)
            val conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 8000
                readTimeout = 8000
                instanceFollowRedirects = true
            }
            conn.inputStream.use { input ->
                f.outputStream().use { out -> input.copyTo(out) }
            }
            if (f.length() <= 0) {
                runCatching { f.delete() }
                return@runCatching null
            }
            Uri.fromFile(f)
        }.getOrNull()
    }
}

// ---- Waveform ("signature") disk cache (png download to filesDir; works offline) ----
private const val TOP40_WAVE_CACHE_DIR = "wave_cache"

private fun waveFileFor(context: Context, cacheId: String): File {
    val dir = File(context.filesDir, TOP40_WAVE_CACHE_DIR)
    if (!dir.exists()) dir.mkdirs()
    return File(dir, "${artKey(cacheId)}.png")
}

private fun loadCachedWaveUri(context: Context, cacheId: String): Uri? {
    if (cacheId.isBlank()) return null
    val f = waveFileFor(context, cacheId)
    return if (f.exists() && f.length() > 0) Uri.fromFile(f) else null
}

private fun buildWaveUrlFromMp3Url(mp3Url: String?): String? {
    val u = mp3Url?.trim().orEmpty()
    if (u.isBlank()) return null
    val last = runCatching { Uri.parse(u).lastPathSegment }.getOrNull()?.trim().orEmpty()
    if (last.isBlank()) return null
    val pngName = last.replace(Regex("\\.mp3$", RegexOption.IGNORE_CASE), ".png")
    val base = u.substringBeforeLast("/", missingDelimiterValue = "")
    if (base.isBlank()) return null
    return "$base/$pngName"
}

private suspend fun ensureWaveCachedIfExists(context: Context, cacheId: String, waveUrl: String): Uri? {
    if (cacheId.isBlank() || waveUrl.isBlank()) return null
    val f = waveFileFor(context, cacheId)
    if (f.exists() && f.length() > 0) return Uri.fromFile(f)
    return withContext(Dispatchers.IO) {
        runCatching {
            val url = URL(waveUrl)
            val conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 8000
                readTimeout = 8000
                instanceFollowRedirects = true
                requestMethod = "GET"
            }
            val code = runCatching { conn.responseCode }.getOrDefault(-1)
            if (code != HttpURLConnection.HTTP_OK) return@runCatching null
            conn.inputStream.use { input ->
                f.outputStream().use { out -> input.copyTo(out) }
            }
            if (f.length() <= 0) {
                runCatching { f.delete() }
                return@runCatching null
            }
            Uri.fromFile(f)
        }.getOrNull()
    }
}

// ---- Top40 list offline cache (SharedPreferences JSON) ----
private const val TOP40_CACHE_PREF = "lradio_top40_cache"
private const val TOP40_CACHE_KEY = "top40_index_v1"

private fun saveTop40Cache(context: Context, index: Top40Repository.Top40Index) {
    runCatching {
        val arr = JSONArray()
        index.entries.forEach { e ->
            val o = JSONObject()
            o.put("rawTitle", e.rawTitle)
            o.put("votes", e.votes)
            o.put("dateAddedUnix", e.dateAddedUnix ?: 0L)
            o.put("style", e.style)
            o.put("score", e.score)
            arr.put(o)
        }
        context.getSharedPreferences(TOP40_CACHE_PREF, Context.MODE_PRIVATE)
            .edit()
            .putString(TOP40_CACHE_KEY, arr.toString())
            .apply()
    }
}

private fun loadTop40Cache(context: Context): Top40Repository.Top40Index? {
    return runCatching {
        val prefs = context.getSharedPreferences(TOP40_CACHE_PREF, Context.MODE_PRIVATE)
        val raw = prefs.getString(TOP40_CACHE_KEY, null)?.trim().orEmpty()
        if (raw.isBlank()) return@runCatching null
        val arr = JSONArray(raw)
        val entries = mutableListOf<Top40Repository.Top40Entry>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val title = o.optString("rawTitle", "").trim()
            if (title.isBlank()) continue
            val votes = o.optInt("votes", 0)
            val dateAddedUnix = o.optLong("dateAddedUnix", 0L).takeIf { it > 0L }
            val style = o.optString("style", "").trim()
            val score = o.optInt("score", 0)
            entries.add(
                Top40Repository.Top40Entry(
                    rawTitle = title,
                    votes = votes,
                    dateAddedUnix = dateAddedUnix,
                    style = style,
                    score = score
                )
            )
        }
        val keys = entries.map { normalizeKey(it.rawTitle) }.filter { it.isNotBlank() }.toSet()
        Top40Repository.Top40Index(entries = entries, keySet = keys)
    }.getOrNull()
}
