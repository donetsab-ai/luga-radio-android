@file:OptIn(androidx.compose.material.ExperimentalMaterialApi::class)

package lradio.app.screens

import android.content.res.Configuration
import android.content.Intent
import androidx.compose.foundation.border
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ThumbDown
import lradio.app.network.CoverRepository
import lradio.app.network.TrackCatalogRepository
import lradio.app.network.sendTrackDislike
import lradio.app.playlists.PlaylistActions
import lradio.app.ui.NowPlayingActionButtons
import lradio.app.ui.SiteCard
import lradio.app.ui.SharePreviewDialog
import lradio.app.ui.SiteCoverBadge
import lradio.app.ui.SiteHeroEyebrow
import lradio.app.ui.SiteHeroPanel
import lradio.app.ui.SiteLiveChip
import lradio.app.ui.SiteLiveStatsRow
import lradio.app.ui.SiteSectionHeading
import lradio.app.ui.siteCoverFrame
import lradio.app.util.CalendarIcs
import lradio.app.util.ShareCard
import lradio.app.util.ShareRequest
import lradio.app.util.ShareUtils
import java.time.temporal.TemporalAdjusters
import java.time.LocalTime
import java.time.DayOfWeek
import lradio.app.network.sendTrackLike
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import coil.compose.AsyncImage
import coil.request.ImageRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import lradio.app.R
import lradio.app.network.AirBaseShowRepository
import lradio.app.network.BattleRepository
import lradio.app.network.Top40Repository
import lradio.app.network.ArtworkRepository
import lradio.app.network.TrackBaseRepository
import lradio.app.network.PodcastMainRepository
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import androidx.compose.foundation.layout.size
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.text.style.TextOverflow
import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.net.URLDecoder
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.ExperimentalMaterialApi
import androidx.compose.material.pullrefresh.PullRefreshIndicator
import androidx.compose.material.pullrefresh.pullRefresh
import androidx.compose.material.pullrefresh.rememberPullRefreshState
import androidx.compose.runtime.rememberCoroutineScope
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import org.json.JSONArray
import android.app.DownloadManager
import android.net.Uri
import android.os.Environment
import android.widget.Toast
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.ArrowForwardIos
import androidx.compose.animation.AnimatedVisibility
import java.time.ZonedDateTime
import java.time.ZoneOffset
import lradio.app.network.AirBaseScheduleRepository
import lradio.app.ui.GeoListenersBlock
import java.time.LocalDate
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.unit.Dp

private fun sanitizeRadioNowPlayingTitle(raw: String): String {
    val s = raw.trim()
    if (s.isBlank()) return s

    // Бывает как "LUGA RADIO\\ ..." так и "LUGARADIO\\ ..." (без пробела).
    val head = s.take(32)
    val normalizedHead = head.uppercase().replace(" ", "")
    if (!normalizedHead.startsWith("LUGARADIO")) return s

    val up = s.uppercase()
    val radioIdx = up.indexOf("RADIO")
    val scanFrom = if (radioIdx >= 0) radioIdx + "RADIO".length else 0

    var i = scanFrom
    while (i < s.length) {
        val c = s[i]
        if (c.isWhitespace() || c == '\\' || c == '/' || c == ':' || c == ';' || c == '|' || c == '-') i++
        else break
    }
    return s.substring(i).trim()
}



/**
 * Main: показывает фон/обложку.
 *
 * Приоритет источников:
 * 1) air_base.txt -> https://lradio.in/img/shows/<Author>.jpg (для миксшоу)
 * 2) iTunes Search API (для обычных треков)
 * 3) локальный логотип (если ничего не нашли)
 *
 * Важно: сетевые запросы выполняем только если реально изменилось название трека.
 */

data class PlayedTrack(val time: String, val artist: String, val title: String, val picture: String? = null)

private fun historySignature(list: List<PlayedTrack>): String {
    // Stable signature to detect whether the server history actually changed.
    // Include picture URL too, because it affects artwork.
    return list.joinToString(separator = "\n") { "${it.time}|${it.artist}|${it.title}|${it.picture.orEmpty()}" }
}

// Tracks that should not be shown in history / "Tracks played".
// Server sometimes returns service items (jingles, announcements, etc.).
private val HISTORY_BLOCKLIST = listOf("perebivka", "short", "chas", "anons")

private fun isAllowedHistoryTrack(artist: String, title: String): Boolean {
    val t = (artist + " " + title).lowercase()
    return HISTORY_BLOCKLIST.none { t.contains(it) }
}

private fun decodeHtmlEntities(s: String): String {
    // Minimal decode for most common entities we may see
    return s
        .replace("&amp;", "&")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&nbsp;", " ")
        .trim()
}

private suspend fun fetchLastPlayedTracks(): List<PlayedTrack> = withContext(Dispatchers.IO) {
    val url = URL("http://91.200.41.23:8002/admin.cgi?pass=rushcrew&sid=1&mode=viewxml&page=4")
    val conn = (url.openConnection() as HttpURLConnection).apply {
        connectTimeout = 5000
        readTimeout = 5000
        requestMethod = "GET"
        setRequestProperty("Accept", "application/xml,text/xml,*/*")
        setRequestProperty("User-Agent", "Mozilla/5.0")
    }

    val deviceZone = ZoneId.systemDefault()
    val timeFmt = DateTimeFormatter.ofPattern("HH:mm")

    fun parseQueryParams(s: String): Map<String, String> {
        val raw = s.trim().trimStart('?')
        if (raw.isBlank()) return emptyMap()
        val parts = raw.split("&").filter { it.isNotBlank() }
        val map = mutableMapOf<String, String>()
        for (p in parts) {
            val idx = p.indexOf('=')
            if (idx <= 0) continue
            val k = p.substring(0, idx)
            val v = p.substring(idx + 1)
            map[k] = URLDecoder.decode(v, StandardCharsets.UTF_8.name())
        }
        return map
    }

    fun normalizeTitle(s: String): String {
        return decodeHtmlEntities(s)
            .replace('–', '-') // en dash
            .replace('—', '-') // em dash
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    conn.inputStream.use { input ->
        val parser: XmlPullParser = Xml.newPullParser().apply {
            setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            setInput(input, "UTF-8")
        }

        val acc = mutableListOf<Pair<Long, PlayedTrack>>()

        var inSongHistory = false
        var inSong = false

        var playedAtEpoch: Long? = null
        var titleLine = ""
        var urlQuery = ""

        fun flushSong() {
            val epoch = playedAtEpoch
            val titleText = normalizeTitle(titleLine)

            val params = parseQueryParams(urlQuery)
            val qpArtist = params["artist"]?.trim().orEmpty()
            val qpTitle = params["title"]?.trim().orEmpty()
            val picture = params["picture"]?.trim()

            val merged = normalizeTitle(
                if (qpArtist.isNotBlank() && qpTitle.isNotBlank()) "$qpArtist - $qpTitle" else titleText
            )

            val split = merged.split(" - ", limit = 2)
            val finalArtist: String
            val finalTitle: String

            if (split.size == 2) {
                finalArtist = split[0].trim()
                finalTitle = split[1].trim()
            } else {
                finalArtist = ""
                finalTitle = merged.trim()
            }

            if (epoch != null && finalTitle.isNotBlank() && isAllowedHistoryTrack(finalArtist, finalTitle)) {
                val time = Instant.ofEpochSecond(epoch).atZone(deviceZone).format(timeFmt)
                acc.add(epoch to PlayedTrack(time = time, artist = finalArtist, title = finalTitle, picture = picture))
            }

            playedAtEpoch = null
            titleLine = ""
            urlQuery = ""
        }

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    when (parser.name) {
                        "SONGHISTORY" -> inSongHistory = true

                        "SONG" -> if (inSongHistory) {
                            inSong = true
                            playedAtEpoch = null
                            titleLine = ""
                            urlQuery = ""
                        }

                        "PLAYEDAT" -> if (inSong) {
                            playedAtEpoch = parser.nextText().trim().toLongOrNull()
                        }

                        "TITLE" -> if (inSong) {
                            titleLine = parser.nextText()
                        }

                        "URL" -> if (inSong) {
                            urlQuery = parser.nextText()


                        }
                    }
                }

                XmlPullParser.END_TAG -> {
                    when (parser.name) {
                        "SONG" -> if (inSong) {
                            flushSong()
                            inSong = false
                        }
                        "SONGHISTORY" -> inSongHistory = false
                    }
                }
            }
            event = parser.next()
        }

        acc.sortedByDescending { it.first }
            .take(6)
            .map { it.second }
    }
}

// NOTE: artwork lookup for lists and TOP40 moved to lradio.app.network.ArtworkRepository


private const val MAIN_CACHE_PREFS = "main_screen_cache"
private const val KEY_HISTORY_JSON = "history_json"
private const val KEY_HISTORY_SIG = "history_sig"
private const val KEY_NOW_KEY = "now_key"
private const val KEY_NOW_ART_URL = "now_art_url"
private const val KEY_ART_CACHE_JSON = "art_cache_json"

private const val KEY_PLAYLIST_SET = "playlist_set"

private fun mainPrefs(context: Context) =
    context.getSharedPreferences(MAIN_CACHE_PREFS, Context.MODE_PRIVATE)

private fun getLastLikeTsMs(context: Context, trackKey: String): Long {
    if (trackKey.isBlank()) return 0L
    return mainPrefs(context).getLong("like_ts_$trackKey", 0L)
}

private fun setLastLikeTsMs(context: Context, trackKey: String, tsMs: Long) {
    if (trackKey.isBlank()) return
    mainPrefs(context).edit().putLong("like_ts_$trackKey", tsMs).apply()
}

private fun mapLikeErrorToEnglish(raw: String?): String {
    val s = raw?.trim().orEmpty()
    if (s.isBlank()) return "Like failed"

    val lower = s.lowercase()
    return when {
        ("трек" in lower && "не найден" in lower) -> "Track not found"
        ("track" in lower && "not found" in lower) -> "Track not found"
        ("timeout" in lower) -> "Network timeout"
        (lower.startsWith("http")) -> "Request failed"
        else -> s
    }
}

private fun addToPlaylist(context: Context, trackTitle: String) {
    val t = trackTitle.trim()
    if (t.isBlank()) return
    val prefs = mainPrefs(context)
    val cur = prefs.getStringSet(KEY_PLAYLIST_SET, emptySet())?.toMutableSet() ?: mutableSetOf()
    cur.add(t)
    prefs.edit().putStringSet(KEY_PLAYLIST_SET, cur).apply()
}

private fun loadCachedHistory(context: Context): Pair<List<PlayedTrack>, String> {
    val prefs = mainPrefs(context)
    val sig = prefs.getString(KEY_HISTORY_SIG, "") ?: ""
    val json = prefs.getString(KEY_HISTORY_JSON, null) ?: return emptyList<PlayedTrack>() to sig
    return try {
        val arr = JSONArray(json)
        val list = buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val time = o.optString("time", "")
                val artist = o.optString("artist", "")
                val title = o.optString("title", "")
                val picture = o.optString("picture", "").takeIf { it.isNotBlank() }
                if (time.isNotBlank() || artist.isNotBlank() || title.isNotBlank()) {
                    add(PlayedTrack(time = time, artist = artist, title = title, picture = picture))
                }
            }
        }
        list to sig
    } catch (_: Throwable) {
        emptyList<PlayedTrack>() to sig
    }
}

private fun saveHistory(context: Context, list: List<PlayedTrack>, sig: String) {
    val arr = JSONArray()
    list.forEach { t ->
        val o = JSONObject()
        o.put("time", t.time)
        o.put("artist", t.artist)
        o.put("title", t.title)
        o.put("picture", t.picture ?: "")
        arr.put(o)
    }
    mainPrefs(context).edit()
        .putString(KEY_HISTORY_JSON, arr.toString())
        .putString(KEY_HISTORY_SIG, sig)
        .apply()
}

private fun loadArtworkCache(context: Context): Map<String, String?> {
    val prefs = mainPrefs(context)
    val json = prefs.getString(KEY_ART_CACHE_JSON, null) ?: return emptyMap()
    return try {
        val obj = JSONObject(json)
        val map = mutableMapOf<String, String?>()
        val it = obj.keys()
        while (it.hasNext()) {
            val k = it.next()
            // Upgrade old low-res iTunes thumbnails (100x100 / 60x60) stored by earlier versions to 1200 px.
            val v = obj.optString(k, "")
                .takeIf { it.isNotBlank() }
                ?.replace(Regex("/(?:\\d+)x(?:\\d+)bb\\."), "/1200x1200bb.")
            map[k] = v
        }
        map
    } catch (_: Throwable) {
        emptyMap()
    }
}

private fun saveArtworkCache(context: Context, map: Map<String, String?>) {
    val obj = JSONObject()
    map.forEach { (k, v) -> obj.put(k, v ?: "") }
    mainPrefs(context).edit().putString(KEY_ART_CACHE_JSON, obj.toString()).apply()
}

private fun loadNowArtwork(context: Context, requestKey: String): String? {
    val prefs = mainPrefs(context)
    val cachedKey = prefs.getString(KEY_NOW_KEY, "") ?: ""
    if (cachedKey != requestKey) return null
    return prefs.getString(KEY_NOW_ART_URL, null)?.takeIf { !it.isNullOrBlank() }
}

private fun saveNowArtwork(context: Context, requestKey: String, url: String?) {
    mainPrefs(context).edit()
        .putString(KEY_NOW_KEY, requestKey)
        .putString(KEY_NOW_ART_URL, url ?: "")
        .apply()
}

private fun styleToIcon(style: String?): androidx.compose.ui.graphics.vector.ImageVector {
    return when (style?.trim()?.lowercase()) {
        "trance" -> Icons.Filled.GraphicEq
        "house" -> Icons.Filled.Home
        "chill" -> Icons.Filled.AcUnit
        "re" -> Icons.Filled.MusicNote
        else -> Icons.Filled.MusicNote
    }
}

@OptIn(ExperimentalMaterialApi::class)

private fun mainHasInternet(context: Context): Boolean {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
    val network = cm.activeNetwork ?: return false
    val caps = cm.getNetworkCapabilities(network) ?: return false
    return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
}

@Composable
fun MainScreen(
    trackTitle: String,
    refreshToken: Int,
    onPullToRefreshMain: suspend () -> Unit = {},
    onSelectMixShow: (MixShowDetailsModel) -> Unit = {},
    onOpenTrack: (String) -> Unit = {},
    onOpenBattle: () -> Unit = {}
) {

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val listState = rememberLazyListState()

    val configuration = LocalConfiguration.current
val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    // UI state
    var isRefreshingInternal by remember { mutableStateOf(false) }
    var isUserRefreshing by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    // Cached/persisted state
    var artworkUrl by remember { mutableStateOf<String?>(null) }
    var manualArtworkRefreshToken by remember { mutableStateOf(0) }
    var lastPlayed by remember { mutableStateOf<List<PlayedTrack>>(emptyList()) }
    var lastHistorySig by remember { mutableStateOf("") }

    val artworkCacheState = remember { mutableStateOf<Map<String, String?>>(emptyMap()) }

    // MixShows (schedule) from air_base.txt
    var allMixShowEntries by remember { mutableStateOf<List<AirBaseScheduleRepository.MixShowEntry>>(emptyList()) }

    // MixShows (On Air Today) under the played tracks list
    var todayMixShowModels by remember { mutableStateOf<List<MixShowDetailsModel>>(emptyList()) }
    var isMixShowsLoading by remember { mutableStateOf(false) }
LaunchedEffect(Unit) {
        if (todayMixShowModels.isEmpty()) {
            isMixShowsLoading = true
            val all = runCatching {
                AirBaseScheduleRepository.loadAllCached(context.applicationContext, force = false)
            }.getOrNull().orEmpty()
            allMixShowEntries = all

            val cyprusTodayDow = ZonedDateTime.now(MAIN_CYPRUS_ZONE).dayOfWeek

todayMixShowModels = all.mapNotNull { e ->
    val baseDow = mainDayOfWeekFromRaw(e.day) ?: return@mapNotNull null
    // Filter by "today" in Cyprus (schedule timezone), like MixShowsScreen
    if (baseDow != cyprusTodayDow) return@mapNotNull null

    val baseTime = mainParseTimeOrNull(e.time) ?: return@mapNotNull null
    val (localDay, localTime) = mainConvertFromCyprusToLocal(baseDow, baseTime)
    MixShowDetailsModel(entry = e, localDay = localDay, localTime = localTime)
}.sortedBy { it.localTime }

            isMixShowsLoading = false
        }
    }

    // Load cached DB once when entering the screen, so the UI is never empty offline.
    LaunchedEffect(Unit) {
        if (lastPlayed.isEmpty()) {
            val (cached, sig) = loadCachedHistory(context)
            if (cached.isNotEmpty()) {
                lastPlayed = cached
                lastHistorySig = sig
            }
        }

        if (artworkCacheState.value.isEmpty()) {
            artworkCacheState.value = loadArtworkCache(context)
        }
    }

    // Prefer the most recent entry from "Tracks played" as the real "Now Playing" label.
    // This keeps the header in sync with the server history list.
    val nowFromHistory = remember(lastPlayed) { lastPlayed.firstOrNull() }
    val effectiveTrackTitle = remember(trackTitle, nowFromHistory) {
        val raw = if (nowFromHistory != null) {
            val a = nowFromHistory.artist.trim()
            val t = nowFromHistory.title.trim()
            if (a.isNotBlank() && t.isNotBlank()) "$a - $t" else trackTitle
        } else trackTitle
        sanitizeRadioNowPlayingTitle(raw)
    }

    // Artwork/meta must react to the freshest live metadata immediately.
    // History can lag behind the real stream title for a few seconds, so using it as the
    // only request key makes stream covers look "stuck" in the player.
    val liveRequestTrackTitle = remember(trackTitle, effectiveTrackTitle) {
        val live = sanitizeRadioNowPlayingTitle(trackTitle)
        if (live.isNotBlank()) live else effectiveTrackTitle
    }

    // TOP 40 index (loaded from http://lradio.in/data/base.txt)
    val top40Repo = remember { Top40Repository() }
    var top40Index by remember { mutableStateOf(Top40Repository.Top40Index.EMPTY) }
    LaunchedEffect(Unit) {
        top40Index = runCatching { top40Repo.loadTop40Keys() }.getOrElse { Top40Repository.Top40Index.EMPTY }
    }

    val (nowArtist, nowTitle) = remember(liveRequestTrackTitle) { splitArtistTitle(liveRequestTrackTitle) }
    val isNowTop40 = remember(top40Index, nowArtist, nowTitle) {
        top40Repo.isTop40(top40Index, nowArtist, nowTitle)
    }

    // Key: defines when we are allowed to re-request artwork (only when the title really changed)
    // We still keep the header in sync with the history list, but meta (likes/style)
    // must be able to resolve as soon as the current track updates.
    val requestKey = remember(liveRequestTrackTitle) { normalizeKey(liveRequestTrackTitle) }
    var nowMixShowEntry by remember(requestKey) { mutableStateOf<AirBaseScheduleRepository.MixShowEntry?>(null) }

    // Track meta (likes + style) from base.txt + server-like throttle (1 like / 5 minutes per track)
    val baseRepo = remember { TrackBaseRepository() }
    // MixShows DB (main.txt) used to enable like + playlist actions for episodes that exist in catalog
    var mixShowEpisodes by remember { mutableStateOf<List<PodcastMainRepository.Episode>>(emptyList()) }
    LaunchedEffect(Unit) {
        mixShowEpisodes = runCatching { PodcastMainRepository.loadAllCached() }.getOrDefault(emptyList())
    }
    var nowMixEpisode by remember(requestKey, mixShowEpisodes) { mutableStateOf<PodcastMainRepository.Episode?>(null) }
    var nowMeta by remember { mutableStateOf<TrackBaseRepository.TrackMeta?>(null) }
    var isNowMixShow by remember(requestKey) { mutableStateOf(false) }
    var likesCount by remember(requestKey) { mutableStateOf(0) }
    var isInAnyPlaylist by remember(requestKey) { mutableStateOf(false) }
    var lastLikeAtMs by remember(requestKey) { mutableStateOf(0L) }

    // Load likes/style whenever the *current* track changes.
    // Some server endpoints update "now playing" before it appears in the history list,
    // so we try a few candidate titles to match the base.txt key and MixShow catalog.
    LaunchedEffect(requestKey, trackTitle, effectiveTrackTitle, liveRequestTrackTitle, mixShowEpisodes, allMixShowEntries) {
        if (requestKey.isBlank() && trackTitle.isBlank()) {
            nowMeta = null
            nowMixEpisode = null
            nowMixShowEntry = null
            isNowMixShow = false
            likesCount = 0
            lastLikeAtMs = 0L
            return@LaunchedEffect
        }

        val candidates = buildList {
            listOf(liveRequestTrackTitle, effectiveTrackTitle, trackTitle).forEach { t ->
                val s = t.trim()
                if (s.isNotBlank()) add(s)
            }
            val onlyTitle = nowTitle.trim()
            if (onlyTitle.isNotBlank()) add(onlyTitle)
        }.distinct()

        var matchedEntry: AirBaseScheduleRepository.MixShowEntry? = null
        for (c in candidates) {
            val (a, t) = splitArtistTitle(c)
            val artist = if (a.isNotBlank()) a else nowArtist
            val title = if (t.isNotBlank()) t else nowTitle
            matchedEntry = findMatchingMixShowEntry(
                artist = artist,
                title = title,
                fullTitle = c,
                entries = allMixShowEntries
            )
            if (matchedEntry != null) break
        }
        nowMixShowEntry = matchedEntry

        val resolvedMixEpisode = findMixShowEpisode(
            fullTitle = effectiveTrackTitle,
            artist = nowArtist,
            title = nowTitle,
            episodes = mixShowEpisodes,
            preferredShowTitle = matchedEntry?.title
        )
        nowMixEpisode = resolvedMixEpisode
        isNowMixShow = matchedEntry != null || resolvedMixEpisode != null

        if (resolvedMixEpisode != null) {
            nowMeta = null
            val mixLikeKey = resolvedMixEpisode.title.trim()
            likesCount = maxOf(
                fetchTrackLikesSnapshot(mixLikeKey) ?: 0,
                getStoredMixShowLikes(context, mixLikeKey)
            )
        } else {
            var found: TrackBaseRepository.TrackMeta? = null
            for (c in candidates) {
                found = runCatching { baseRepo.getMetaFor(c) }.getOrNull()
                if (found != null) break
            }
            nowMeta = found
            likesCount = found?.likes ?: 0
        }

        val throttleSource = resolvedMixEpisode?.title ?: if (requestKey.isNotBlank()) requestKey else trackTitle
        lastLikeAtMs = getLastLikeTsMs(context, normalizeKey(throttleSource))
    }


    LaunchedEffect(requestKey, nowMixEpisode, nowMeta, effectiveTrackTitle) {
        val token = lradio.app.playlists.PlaylistStore.getToken(context)
        if (token.isNullOrBlank()) {
            isInAnyPlaylist = false
            return@LaunchedEffect
        }

        val mixEp = nowMixEpisode
        val catalogName = if (mixEp != null) {
            mixEp.fileName.trim().ifBlank { mixEp.title.trim() }
        } else {
            nowMeta?.rawTitle?.trim().takeIf { !it.isNullOrBlank() } ?: effectiveTrackTitle
        }

        if (catalogName.isBlank()) {
            isInAnyPlaylist = false
            return@LaunchedEffect
        }

        val extId = lradio.app.playlists.PlaylistIds.externalIdFromName(catalogName)
        isInAnyPlaylist = runCatching { isTrackAlreadyInAnyPlaylist(context, token, extId) }.getOrDefault(false)
    }

    // Show cached artwork instantly on app open, so offline start still has artwork.
    // When Main is visible we also push the current title/cover into the player metadata cache.
    LaunchedEffect(requestKey, liveRequestTrackTitle) {
        if (requestKey.isBlank()) return@LaunchedEffect
        val cached = loadNowArtwork(context, requestKey)
        if (!cached.isNullOrBlank()) {
            artworkUrl = cached
            context.sendBroadcast(Intent(lradio.app.RadioService.ACTION_UPDATE_TRACK).setPackage(context.packageName).apply {
                putExtra(lradio.app.RadioService.EXTRA_TRACK_TITLE, liveRequestTrackTitle)
                putExtra(lradio.app.RadioService.EXTRA_ARTWORK_URL, cached)
            })
        }
    }

    // Fetch artwork only when the track title actually changed.
    LaunchedEffect(requestKey, liveRequestTrackTitle, manualArtworkRefreshToken) {
        // anti-bounce: sometimes the title updates too frequently
        delay(450)

        if (requestKey.isBlank()) {
            artworkUrl = null
            saveNowArtwork(context, requestKey, null)
            return@LaunchedEffect
        }

        // 1) standard sources (show artwork + iTunes), 2) our server cover database, 3) default picture.
        // Results are buffered in memory (CoverRepository.resolveCached) — one request per track/session.
        val found = runCatching {
            CoverRepository.resolveCached(context, effectiveTrackTitle, nowArtist, nowTitle)
                ?: CoverRepository.resolveCached(context, liveRequestTrackTitle, nowArtist, nowTitle)
        }.getOrNull()

        artworkUrl = found
        saveNowArtwork(context, requestKey, found)
        context.sendBroadcast(Intent(lradio.app.RadioService.ACTION_UPDATE_TRACK).setPackage(context.packageName).apply {
            putExtra(lradio.app.RadioService.EXTRA_TRACK_TITLE, liveRequestTrackTitle)
            putExtra(lradio.app.RadioService.EXTRA_ARTWORK_URL, found)
        })
    }

    suspend fun refreshHistoryOnce(showIndicator: Boolean) {
        if (isRefreshingInternal) return
        isRefreshingInternal = true
        errorText = null
        if (showIndicator) isUserRefreshing = true

        try {
            val newList = runCatching { fetchLastPlayedTracks() }.getOrElse { emptyList() }
            val sig = historySignature(newList)

            // Update UI and cached DB only if the server history changed.
            if (newList.isNotEmpty() && sig != lastHistorySig) {
                lastPlayed = newList
                lastHistorySig = sig
                saveHistory(context, newList, sig)
            }
        } catch (t: Throwable) {
            // Keep cached UI; just show an error
            errorText = t.message ?: "Failed to refresh"
        } finally {
            isRefreshingInternal = false
            if (showIndicator) isUserRefreshing = false
        }
    }

    suspend fun syncMainPage(forceArtworkWhenTitleSame: Boolean, showIndicator: Boolean) {
        val hadInternet = mainHasInternet(context)
        val titleBeforeRefresh = sanitizeRadioNowPlayingTitle(liveRequestTrackTitle)

        if (hadInternet) {
            runCatching { onPullToRefreshMain() }
        }

        refreshHistoryOnce(showIndicator)

        if (hadInternet && forceArtworkWhenTitleSame) {
            val titleAfterRefresh = sanitizeRadioNowPlayingTitle(trackTitle)
            if (titleAfterRefresh == titleBeforeRefresh) {
                manualArtworkRefreshToken++
            }
        }
    }

    LaunchedEffect(refreshToken) {
        syncMainPage(forceArtworkWhenTitleSame = true, showIndicator = false)
    }

    // Auto-sync every 15 seconds while Main is visible (in addition to manual refresh).
    LaunchedEffect(Unit) {
        while (true) {
            delay(15_000)
            refreshHistoryOnce(false)
        }
    }

    // Persist artwork cache when it changes (only new tracks produce new cache entries)
    LaunchedEffect(artworkCacheState.value) {
        // small debounce to avoid too frequent disk writes
        delay(300)
        saveArtworkCache(context, artworkCacheState.value)
    }

    val model: Any = when {
        artworkUrl.isNullOrBlank() -> R.drawable.lugaradio_white
        else -> ImageRequest.Builder(context)
            .data(artworkUrl)
            .crossfade(true)
            .build()
    }

    // Style label is rendered as an overlay on the artwork
    val style = nowMeta?.style?.trim().orEmpty()

    var miniChatRefreshKey by remember { mutableStateOf(0) }
    // Non-null -> the Share preview dialog (landscape / Story) is shown.
    var shareRequest by remember { mutableStateOf<ShareRequest?>(null) }

    val pullRefreshState = rememberPullRefreshState(
        refreshing = isUserRefreshing,
        onRefresh = {
            miniChatRefreshKey++
            scope.launch {
                syncMainPage(forceArtworkWhenTitleSame = true, showIndicator = true)
            }
        }
    )

    val nowPlaylistCatalogName: String = nowMixEpisode?.title?.trim().takeIf { !it.isNullOrBlank() }
        ?: nowMeta?.rawTitle?.trim().takeIf { !it.isNullOrBlank() }
        ?: effectiveTrackTitle.trim()

    fun likeNowPlaying() {
        val now = System.currentTimeMillis()
        val mixEp = nowMixEpisode
        if (mixEp != null) {
            val key = normalizeKey(mixEp.title)
            if (key.isBlank() || now - getLastLikeTsMs(context, key) < 3 * 60 * 1000L) {
                Toast.makeText(context, "You can like this track once every 3 minutes", Toast.LENGTH_SHORT).show()
                return
            }
            scope.launch {
                val res = sendTrackLike(mixEp.title, delta = 1)
                if (res.ok) {
                    likesCount = res.newLikes ?: (likesCount + 1)
                    storeMixShowLikes(context, mixEp.title.trim(), likesCount)
                    lastLikeAtMs = now
                    setLastLikeTsMs(context, key, now)
                    Toast.makeText(context, "Liked", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, mapLikeErrorToEnglish(res.errorDesc), Toast.LENGTH_SHORT).show()
                }
            }
            return
        }
        val key = if (requestKey.isNotBlank()) requestKey else normalizeKey(trackTitle)
        if (key.isBlank() || now - getLastLikeTsMs(context, key) < 3 * 60 * 1000L) {
            Toast.makeText(context, "You can like this track once every 3 minutes", Toast.LENGTH_SHORT).show()
            return
        }
        val trackForServer = nowMeta?.rawTitle?.takeIf { it.isNotBlank() }
            ?: effectiveTrackTitle.takeIf { it.isNotBlank() }
            ?: trackTitle
        scope.launch {
            val res = sendTrackLike(trackForServer, delta = 1)
            if (res.ok) {
                likesCount = res.newLikes ?: (likesCount + 1)
                storeMixShowLikes(context, key, likesCount)
                lastLikeAtMs = now
                setLastLikeTsMs(context, key, now)
                Toast.makeText(context, "Liked", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, mapLikeErrorToEnglish(res.errorDesc), Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun dislikeNowPlaying() {
        val tk = lradio.app.playlists.PlaylistStore.getToken(context)
        if (tk.isNullOrBlank()) {
            Toast.makeText(context, "Sign in to dislike tracks", Toast.LENGTH_SHORT).show()
            return
        }
        val name = nowMixEpisode?.title?.trim()?.takeIf { it.isNotBlank() }
            ?: nowMeta?.rawTitle?.trim()?.takeIf { it.isNotBlank() }
            ?: effectiveTrackTitle.trim()
        if (name.isBlank()) return
        scope.launch {
            val res = sendTrackDislike(context, name, tk)
            if (res.ok) {
                res.likes?.let { likesCount = it }
                Toast.makeText(context, "Disliked", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, res.errorDesc ?: "Dislike failed", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun addNowPlayingToPlaylist() {
        scope.launch {
            if (isInAnyPlaylist) {
                Toast.makeText(context, "Already in playlist", Toast.LENGTH_SHORT).show()
                return@launch
            }
            val mixEp = nowMixEpisode
            if (mixEp != null) {
                addMixShowEpisodeToPlaylist(context, mixEp)
                isInAnyPlaylist = true
                Toast.makeText(context, "Added to playlist", Toast.LENGTH_SHORT).show()
                return@launch
            }
            val tk = lradio.app.playlists.PlaylistStore.getToken(context)
            if (tk.isNullOrBlank()) {
                Toast.makeText(context, "Sign in to use playlists", Toast.LENGTH_SHORT).show()
                return@launch
            }
            val ok = PlaylistActions.addToDefaultPlaylist(context, nowPlaylistCatalogName)
            if (ok) isInAnyPlaylist = true
            Toast.makeText(context, if (ok) "Added to playlist" else "Failed to add", Toast.LENGTH_SHORT).show()
        }
    }

    fun shareNowPlaying() {
        val mixEp = nowMixEpisode
        val url = if (mixEp != null) ShareUtils.episodeUrl(mixEp.title)
        else ShareUtils.trackUrl(nowPlaylistCatalogName)
        val (liveArtist, liveTitle) = splitArtistTitle(liveRequestTrackTitle)
        val shareTitle = liveTitle.trim().ifBlank { effectiveTrackTitle.ifBlank { "LUGA RADIO" } }
        val shareArtist = if (mixEp != null) "MIXSHOW" else liveArtist.trim().ifBlank { "LUGA RADIO" }
        val subtitle = if (mixEp != null) "MIXSHOW \u00B7 Trance \u00B7 Progressive" else null
        val cover = artworkUrl
        val text = "Listen to ${effectiveTrackTitle.ifBlank { "LUGA RADIO" }} on Luga Radio: $url"
        shareRequest = ShareRequest(
            title = shareTitle,
            artist = shareArtist,
            shareUrl = url,
            coverUrl = cover,
            subtitle = subtitle,
            shareText = text
        )
    }

    // ---- Site hero panel (".hero-panel"): title / artist subtitle / note ----
    val heroTitle = remember(nowTitle, effectiveTrackTitle) {
        val t = nowTitle.trim()
        if (t.isNotBlank()) t else effectiveTrackTitle.ifBlank { "LUGA RADIO" }
    }
    val heroSubtitle = remember(nowArtist) {
        val a = nowArtist.trim()
        if (a.isNotBlank()) a else "Live from Cyprus \u00B7 Dance Radio Station"
    }
    val heroTitleSize = remember(configuration.screenWidthDp, configuration.screenHeightDp) {
        (minOf(configuration.screenWidthDp, configuration.screenHeightDp) * 0.08f).coerceIn(26f, 44f)
    }
    val isNowNewTrack = nowMeta?.addedAtUnix?.let { added ->
        val threshold = ZonedDateTime.now(ZoneOffset.UTC).minusMonths(4).toEpochSecond()
        added >= threshold
    } ?: false
    val heroMetaNote: String? = errorText

    fun openNowPlayingComments() {
        if (nowPlaylistCatalogName.isNotBlank()) onOpenTrack(nowPlaylistCatalogName)
    }


    var todayShowLikes by remember(mixShowEpisodes, todayMixShowModels) {
        mutableStateOf(
            todayMixShowModels.associate { m ->
                val showName = m.entry.title.trim()
                showName to mixShowEpisodes
                    .filter { it.title.contains(showName, ignoreCase = true) }
                    .sumOf { it.likes }
            }
        )
    }
    val onAirShowTitle = remember(todayMixShowModels) { mainFindOnAirShowTitle(todayMixShowModels) }

    // "On Air Today": tapping the heart likes the MixShow (likes its latest episode in main.txt,
    // like the site's episode likes, so the show's total counter grows) instead of opening the page.
    fun likeTodayShow(model: MixShowDetailsModel) {
        val showName = model.entry.title.trim()
        val ep = mixShowEpisodes
            .filter { it.title.contains(showName, ignoreCase = true) }
            .maxByOrNull { it.likes }
        if (ep == null) {
            Toast.makeText(context, "Likes are not available for this MixShow yet", Toast.LENGTH_SHORT).show()
            return
        }
        scope.launch {
            val res = runCatching { sendTrackLike(ep.title, delta = 1) }.getOrNull()
            if (res?.ok == true) {
                val newTotal = res.newLikes ?: ((todayShowLikes[showName] ?: 0) + 1)
                todayShowLikes = todayShowLikes + (showName to newTotal)
                storeMixShowLikes(context, ep.title.trim(), newTotal)
                Toast.makeText(context, "Liked", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, mapLikeErrorToEnglish(res?.errorDesc), Toast.LENGTH_SHORT).show()
            }
        }
    }

    // Today's battle tracks: clicking them in "Tracks played" opens the Track Battle page instead.
    var battleTrackNames by remember { mutableStateOf<List<String>>(emptyList()) }
    LaunchedEffect(Unit) {
        val bt = runCatching {
            BattleRepository.current(context, lradio.app.playlists.PlaylistStore.getToken(context))
        }.getOrNull()?.battle
        battleTrackNames = listOfNotNull(
            bt?.trackA?.displayName?.takeIf { it.isNotBlank() },
            bt?.trackB?.displayName?.takeIf { it.isNotBlank() }
        )
    }
    val openTrackOrBattle: (String) -> Unit = { name ->
        val nk = TrackCatalogRepository.normalize(name)
        val isBattleTrack = nk.isNotBlank() && battleTrackNames.any { bname ->
            val bk = TrackCatalogRepository.normalize(bname)
            bk.isNotBlank() && (bk == nk || bk.contains(nk) || nk.contains(bk))
        }
        if (isBattleTrack) onOpenBattle() else onOpenTrack(name)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pullRefresh(pullRefreshState)
    ) {
        if (isLandscape) {
            val pageScroll = rememberScrollState()
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(pageScroll)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Site desktop hero-panel: cover on the left, title / actions / live stats on the right.
                NowPlayingHeroPanel(
                    modifier = Modifier.fillMaxWidth(),
                    wide = true,
                    coverModel = model,
                    isNowMixShow = isNowMixShow,
                    style = style,
                    isNewTrack = isNowNewTrack,
                    heroTitle = heroTitle,
                    heroSubtitle = heroSubtitle,
                    heroTitleSize = heroTitleSize,
                    isNowTop40 = isNowTop40,
                    likesCount = likesCount,
                    isInAnyPlaylist = isInAnyPlaylist,
                    onLike = { likeNowPlaying() },
                    onDislike = { dislikeNowPlaying() },
                    onAddToPlaylist = { addNowPlayingToPlaylist() },
                    onShare = { shareNowPlaying() },
                    onOpenComments = { openNowPlayingComments() },
                    metaNote = heroMetaNote
                )

                EqualHeightTwoColumnRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalGap = 14.dp,
                    left = {
                        SiteCard {
                            SiteSectionHeading(
                                eyebrow = "THE SOUND OF LUGARADIO",
                                title = "Tracks played",
                                trailing = { SiteLiveChip() }
                            )
                            if (lastPlayed.size <= 1) {
                                Text(
                                    text = "No recent tracks were returned by the stream server.",
                                    color = Color.White.copy(alpha = 0.72f),
                                    fontSize = 13.sp,
                                    lineHeight = 16.sp,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp)
                                )
                            }
                            lastPlayed.drop(1).forEachIndexed { index, item ->
                                val isTop40 = top40Repo.isTop40(top40Index, item.artist, item.title)
                                PlayedTrackRow(
                                    item = item,
                                    mixShowEpisodes = mixShowEpisodes,
                                    isEven = (index % 2 == 0),
                                    isTop40 = isTop40,
                                    artworkCache = artworkCacheState.value,
                                    onArtworkCached = { k, v ->
                                        artworkCacheState.value =
                                            artworkCacheState.value.toMutableMap().apply { this[k] = v }
                                    },
                                    onOpenTrack = { name -> openTrackOrBattle(name) },
                                    onShare = { req -> shareRequest = req }
                                )
                            }
                        }
                    },
                    right = {
                        SiteCard {
                            SiteSectionHeading(
                                eyebrow = "YOUR NEXT MIXSHOW",
                                title = "On Air Today"
                            )
                            TodayMixShowList(
                                loading = isMixShowsLoading,
                                models = todayMixShowModels,
                                likesByShow = todayShowLikes,
                                onAirShowTitle = onAirShowTitle,
                                onSelectMixShow = onSelectMixShow,
                                onLikeShow = { m -> likeTodayShow(m) },
                                compact = false
                            )
                        }
                    }
                )

                // Track Battle of the Day — full-width card under Tracks played / On Air Today.
                MainBattleWidget(
                    modifier = Modifier.fillMaxWidth(),
                    onOpenBattle = onOpenBattle
                )

                // Live Chat — full width.
                SiteCard(modifier = Modifier.fillMaxWidth()) {
                    MiniChatBlock(
                        modifier = Modifier.fillMaxWidth(),
                        maxMessages = 5,
                        externalRefreshKey = miniChatRefreshKey
                    )
                }

                // "Listening from N countries" — full width, all flags, scrolls horizontally.
                GeoListenersBlock(modifier = Modifier.fillMaxWidth())

                Spacer(modifier = Modifier.height(2.dp))
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                contentPadding = PaddingValues(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    NowPlayingHeroPanel(
                        modifier = Modifier.fillMaxWidth(),
                        wide = false,
                        coverModel = model,
                        isNowMixShow = isNowMixShow,
                        style = style,
                        isNewTrack = isNowNewTrack,
                        heroTitle = heroTitle,
                        heroSubtitle = heroSubtitle,
                        heroTitleSize = heroTitleSize,
                        isNowTop40 = isNowTop40,
                        likesCount = likesCount,
                        isInAnyPlaylist = isInAnyPlaylist,
                        onLike = { likeNowPlaying() },
                        onDislike = { dislikeNowPlaying() },
                        onAddToPlaylist = { addNowPlayingToPlaylist() },
                        onShare = { shareNowPlaying() },
                        onOpenComments = { openNowPlayingComments() },
                        metaNote = heroMetaNote
                    )
                }

                item {
                    SiteCard {
                        SiteSectionHeading(
                            eyebrow = "THE SOUND OF LUGARADIO",
                            title = "Tracks played",
                            trailing = { SiteLiveChip() }
                        )
                        if (lastPlayed.size <= 1) {
                            Text(
                                text = "No recent tracks were returned by the stream server.",
                                color = Color.White.copy(alpha = 0.72f),
                                fontSize = 13.sp,
                                lineHeight = 16.sp,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp)
                            )
                        }
                        lastPlayed.drop(1).forEachIndexed { index, item ->
                            val isTop40 = top40Repo.isTop40(top40Index, item.artist, item.title)
                            PlayedTrackRow(
                                item = item,
                                mixShowEpisodes = mixShowEpisodes,
                                isEven = (index % 2 == 0),
                                isTop40 = isTop40,
                                artworkCache = artworkCacheState.value,
                                onArtworkCached = { k, v ->
                                    artworkCacheState.value =
                                        artworkCacheState.value.toMutableMap().apply { this[k] = v }
                                },
                                onOpenTrack = { name -> openTrackOrBattle(name) },
                                onShare = { req -> shareRequest = req }
                            )
                        }
                    }
                }

                item {
                    SiteCard {
                        SiteSectionHeading(
                            eyebrow = "YOUR NEXT MIXSHOW",
                            title = "On Air Today"
                        )
                        TodayMixShowList(
                            loading = isMixShowsLoading,
                            models = todayMixShowModels,
                            likesByShow = todayShowLikes,
                            onAirShowTitle = onAirShowTitle,
                            onSelectMixShow = onSelectMixShow,
                            onLikeShow = { m -> likeTodayShow(m) },
                            compact = true
                        )
                    }
                }

                item {
                    MainBattleWidget(
                        modifier = Modifier.fillMaxWidth(),
                        onOpenBattle = onOpenBattle
                    )
                }

                item {
                    SiteCard {
                        MiniChatBlock(
                            modifier = Modifier.fillMaxWidth(),
                            maxMessages = 5,
                            externalRefreshKey = miniChatRefreshKey
                        )
                    }
                }

                item {
                    GeoListenersBlock(modifier = Modifier.fillMaxWidth())
                }
            }
        }

        PullRefreshIndicator(
            refreshing = isUserRefreshing,
            state = pullRefreshState,
            modifier = Modifier.align(Alignment.TopCenter)
        )

        if (!isLandscape) {
            LazyColumnScrollbar(
                state = listState,
                modifier = Modifier
                    .padding(end = 2.dp)
                    .align(Alignment.CenterEnd)
            )
        }
    }
    SharePreviewDialog(request = shareRequest, onDismiss = { shareRequest = null })
}

/**
 * Site-like "Now Playing" hero panel (.hero-panel):
 * narrow: cover -> eyebrow/title/artist -> actions -> live stats -> metadata note;
 * wide (landscape, site desktop layout): cover on the left, details/actions on the right.
 */
@Composable
private fun NowPlayingHeroPanel(
    modifier: Modifier = Modifier,
    wide: Boolean = false,
    coverModel: Any,
    isNowMixShow: Boolean,
    style: String,
    isNewTrack: Boolean,
    heroTitle: String,
    heroSubtitle: String,
    heroTitleSize: Float,
    isNowTop40: Boolean,
    likesCount: Int,
    isInAnyPlaylist: Boolean,
    onLike: () -> Unit,
    onDislike: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onShare: () -> Unit,
    onOpenComments: () -> Unit,
    metaNote: String?
) {
    SiteHeroPanel(
        modifier = modifier,
        contentPadding = if (wide) 24.dp else 18.dp
    ) {
        if (wide) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(28.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(0.82f)
                        .aspectRatio(1f)
                        .siteCoverFrame()
                ) {
                    HeroCoverContent(
                        coverModel = coverModel,
                        isNowMixShow = isNowMixShow,
                        style = style,
                        isNewTrack = isNewTrack
                    )
                }
                HeroDetails(
                    modifier = Modifier.weight(1.18f),
                    heroTitle = heroTitle,
                    heroSubtitle = heroSubtitle,
                    heroTitleSize = heroTitleSize,
                    isNowTop40 = isNowTop40,
                    likesCount = likesCount,
                    isInAnyPlaylist = isInAnyPlaylist,
                    onLike = onLike,
                    onDislike = onDislike,
                    onAddToPlaylist = onAddToPlaylist,
                    onShare = onShare,
                    onOpenComments = onOpenComments,
                    metaNote = metaNote
                )
            }
        } else {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 320.dp)
                        .aspectRatio(1f)
                        .siteCoverFrame()
                ) {
                    HeroCoverContent(
                        coverModel = coverModel,
                        isNowMixShow = isNowMixShow,
                        style = style,
                        isNewTrack = isNewTrack
                    )
                }
            }
            HeroDetails(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 18.dp),
                heroTitle = heroTitle,
                heroSubtitle = heroSubtitle,
                heroTitleSize = heroTitleSize,
                isNowTop40 = isNowTop40,
                likesCount = likesCount,
                isInAnyPlaylist = isInAnyPlaylist,
                onLike = onLike,
                onDislike = onDislike,
                onAddToPlaylist = onAddToPlaylist,
                onShare = onShare,
                onOpenComments = onOpenComments,
                metaNote = metaNote
            )
        }
    }
}

/** Cover image + category badge + NEW banner (site .artwork-frame + .track-category-badge). */
@Composable
private fun BoxScope.HeroCoverContent(
    coverModel: Any,
    isNowMixShow: Boolean,
    style: String,
    isNewTrack: Boolean
) {
    AsyncImage(
        model = coverModel,
        contentDescription = null,
        modifier = Modifier.matchParentSize(),
        contentScale = ContentScale.Crop,
        alignment = Alignment.Center
    )

    if (isNowMixShow || style.isNotBlank()) {
        val badgeText = if (isNowMixShow) "MIXSHOW" else style.uppercase()
        SiteCoverBadge(
            text = badgeText,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(14.dp)
        )
    }

    if (isNewTrack) {
        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(22.dp),
            color = Color.Red.copy(alpha = 0.25f)
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "NEW",
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

/** Eyebrow + title + artist + actions + live stats + metadata note (site .hero-details). */
@Composable
private fun HeroDetails(
    modifier: Modifier = Modifier,
    heroTitle: String,
    heroSubtitle: String,
    heroTitleSize: Float,
    isNowTop40: Boolean,
    likesCount: Int,
    isInAnyPlaylist: Boolean,
    onLike: () -> Unit,
    onDislike: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onShare: () -> Unit,
    onOpenComments: () -> Unit,
    metaNote: String?
) {
    Column(modifier = modifier) {
        SiteHeroEyebrow()
        Spacer(Modifier.height(14.dp))
        Text(
            text = heroTitle,
            color = Color.White,
            fontSize = heroTitleSize.sp,
            fontWeight = FontWeight.Bold,
            lineHeight = (heroTitleSize * 1.04f).sp,
            letterSpacing = (-0.03f * heroTitleSize).sp,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = heroSubtitle,
            color = Color(0xFFD0C4C1),
            fontSize = 15.sp,
            lineHeight = 20.sp,
            modifier = Modifier.fillMaxWidth()
        )
        if (isNowTop40) {
            Spacer(Modifier.height(8.dp))
            Top40Badge(modifier = Modifier)
        }

        NowPlayingActionButtons(
            likes = likesCount,
            inPlaylist = isInAnyPlaylist,
            likeEnabled = true,
            onLike = onLike,
            onDislike = onDislike,
            onAddToPlaylist = onAddToPlaylist,
            onShare = onShare,
            onOpenComments = onOpenComments,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 18.dp)
        )

        SiteLiveStatsRow(modifier = Modifier.fillMaxWidth())
    }
}

@Suppress("UNUSED_PARAMETER")
@Composable
private fun PlayedTrackRow(
    item: PlayedTrack,
    mixShowEpisodes: List<PodcastMainRepository.Episode>,
    isEven: Boolean,
    isTop40: Boolean,
    artworkCache: Map<String, String?>,
    onArtworkCached: (String, String?) -> Unit,
    onOpenTrack: (String) -> Unit = {},
    onShare: (ShareRequest) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val baseRepo = remember { TrackBaseRepository() }
    val key = remember(item.artist, item.title) { "${item.artist}|||${item.title}" }
    var coverUrl by remember(key) { mutableStateOf(artworkCache[key]?.takeIf { it.isNotBlank() }) }
    // true when the cover for this track is already known (incl. cached "no cover") — avoids re-querying.
    var coverChecked by remember(key) { mutableStateOf(artworkCache.containsKey(key)) }
    var meta by remember(key) { mutableStateOf<TrackBaseRepository.TrackMeta?>(null) }
    var isInAnyPlaylist by remember(key) { mutableStateOf(false) }
    var likesCount by remember(key) { mutableStateOf(0) }
    var liked by remember(key) { mutableStateOf(false) }

    val mixEpisode = remember(key, mixShowEpisodes) {
        findMixShowEpisode(
            fullTitle = "${item.artist} - ${item.title}".trim(),
            artist = item.artist,
            title = item.title,
            episodes = mixShowEpisodes
        )
    }
    val isMixShow = mixEpisode != null
    val catalogName = remember(meta, mixEpisode, item) {
        if (mixEpisode != null) mixEpisode.fileName.trim().ifBlank { mixEpisode.title.trim() }
        else meta?.rawTitle?.trim().takeIf { !it.isNullOrBlank() } ?: "${item.artist} - ${item.title}".trim()
    }
    val serverName = if (mixEpisode != null) mixEpisode.title.trim() else catalogName
    val displayTitle = item.title.ifBlank { TrackCatalogRepository.stripMp3(serverName) }
    val displayArtist = item.artist.ifBlank { "LUGA RADIO playlist" }

    LaunchedEffect(key, mixEpisode) {
        meta = if (mixEpisode == null) {
            runCatching { baseRepo.getMetaFor("${item.artist} - ${item.title}") }.getOrNull()
        } else null
        likesCount = mixEpisode?.likes ?: meta?.likes ?: 0
    }

    LaunchedEffect(key, mixEpisode, meta) {
        val token = lradio.app.playlists.PlaylistStore.getToken(context)
        if (token.isNullOrBlank() || catalogName.isBlank()) {
            isInAnyPlaylist = false
            return@LaunchedEffect
        }
        val extId = lradio.app.playlists.PlaylistIds.externalIdFromName(catalogName)
        isInAnyPlaylist = runCatching { isTrackAlreadyInAnyPlaylist(context, token, extId) }.getOrDefault(false)
    }

    val httpsPicture = item.picture?.trim()?.takeIf { it.isNotBlank() }
        ?.takeIf { it.startsWith("https://", ignoreCase = true) }
    LaunchedEffect(key, httpsPicture, catalogName) {
        if (httpsPicture != null) {
            coverUrl = httpsPicture
            coverChecked = true
            return@LaunchedEffect
        }
        if (!coverChecked) {
            // 1) standard sources (show artwork + iTunes) → 2) server cover DB → 3) default picture.
            // Everything is buffered in memory (incl. "no cover") so the list never spams the network.
            val found = runCatching {
                CoverRepository.resolveCached(context, catalogName, item.artist, item.title)
            }.getOrNull() ?: runCatching {
                if (serverName.isNotBlank() && serverName != catalogName) {
                    CoverRepository.resolveCached(context, serverName, item.artist, item.title)
                } else null
            }.getOrNull()
            onArtworkCached(key, found)
            coverUrl = found?.takeIf { it.isNotBlank() }
            coverChecked = true
        }
    }
    val imageUrl = httpsPicture ?: coverUrl


    fun likeRow() {
        val now = System.currentTimeMillis()
        val throttleKey = normalizeKey(serverName)
        if (throttleKey.isNotBlank() && now - getLastLikeTsMs(context, throttleKey) < 3 * 60 * 1000L) {
            Toast.makeText(context, "You can like this track once every 3 minutes", Toast.LENGTH_SHORT).show()
            return
        }
        scope.launch {
            val res = sendTrackLike(serverName, delta = 1)
            if (res.ok) {
                if (throttleKey.isNotBlank()) setLastLikeTsMs(context, throttleKey, now)
                liked = true
                val newCount = res.newLikes ?: (likesCount + 1)
                likesCount = newCount
                if (mixEpisode != null) {
                    storeMixShowLikes(context, mixEpisode.title.trim(), newCount)
                } else {
                    meta = meta?.copy(likes = newCount)
                }
                Toast.makeText(context, "Liked", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, mapLikeErrorToEnglish(res.errorDesc), Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun dislikeRow() {
        val tk = lradio.app.playlists.PlaylistStore.getToken(context)
        if (tk.isNullOrBlank()) {
            Toast.makeText(context, "Sign in to dislike tracks", Toast.LENGTH_SHORT).show()
            return
        }
        scope.launch {
            val res = sendTrackDislike(context, serverName, tk)
            if (res.ok) {
                res.likes?.let { likesCount = it }
                Toast.makeText(context, "Disliked", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, res.errorDesc ?: "Dislike failed", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun addToPlaylistRow() {
        scope.launch {
            if (isInAnyPlaylist) {
                Toast.makeText(context, "Already in playlist", Toast.LENGTH_SHORT).show()
                return@launch
            }
            val mixEp = mixEpisode
            if (mixEp != null) {
                addMixShowEpisodeToPlaylist(context, mixEp)
                isInAnyPlaylist = true
                Toast.makeText(context, "Added to playlist", Toast.LENGTH_SHORT).show()
                return@launch
            }
            val ok = PlaylistActions.addToDefaultPlaylist(context, catalogName)
            if (ok) isInAnyPlaylist = true
            Toast.makeText(context, if (ok) "Added to playlist" else "Failed to add", Toast.LENGTH_SHORT).show()
        }
    }

    fun shareRow() {
        val url = if (isMixShow) {
            ShareUtils.episodeUrl(TrackCatalogRepository.stripMp3(serverName))
        } else {
            ShareUtils.trackUrl(catalogName)
        }
        val text = "Listen to $displayTitle on Luga Radio: $url"
        val cover = httpsPicture ?: coverUrl
        onShare(
            ShareRequest(
                title = displayTitle,
                artist = displayArtist,
                shareUrl = url,
                coverUrl = cover,
                subtitle = if (isMixShow) "MIXSHOW \u00B7 Trance \u00B7 Progressive" else null,
                shareText = text
            )
        )
    }

    var actionsOpen by remember(key) { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onOpenTrack(serverName) }
                .heightIn(min = 60.dp)
                .padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(15, 15, 15, 140))
                    .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(8.dp))
            ) {
                AsyncImage(
                    model = ImageRequest.Builder(context).data(imageUrl).crossfade(true).build(),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                    placeholder = painterResource(id = R.drawable.lugaradio_white),
                    error = painterResource(id = R.drawable.lugaradio_white)
                )
            }
            Spacer(Modifier.width(13.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.time,
                    color = Color(0xFFF97519),
                    fontSize = 10.sp,
                    lineHeight = 12.sp,
                    maxLines = 1
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = displayTitle,
                    color = Color(0xFFFFF6F1),
                    fontSize = 13.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = displayArtist,
                    color = Color(0xFFC0B4B1),
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (isMixShow || isTop40) {
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        if (isMixShow) HistoryBadge("MIXSHOW", outline = true)
                        if (isTop40) HistoryBadge("TOP 40", outline = false)
                    }
                }
            }
            Spacer(Modifier.width(4.dp))
            Box {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { actionsOpen = true },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.MoreHoriz,
                        contentDescription = "Track actions",
                        tint = Color(0xFF9DA2A4),
                        modifier = Modifier.size(20.dp)
                    )
                }
                DropdownMenu(
                    expanded = actionsOpen,
                    onDismissRequest = { actionsOpen = false }
                ) {
                    TrackActionItem(
                        icon = Icons.Filled.Favorite,
                        title = "Like",
                        active = liked
                    ) {
                        actionsOpen = false
                        likeRow()
                    }
                    TrackActionItem(
                        icon = Icons.Filled.ThumbDown,
                        title = "Dislike"
                    ) {
                        actionsOpen = false
                        dislikeRow()
                    }
                    TrackActionItem(
                        icon = Icons.Filled.Add,
                        title = "Add to playlist",
                        active = isInAnyPlaylist
                    ) {
                        actionsOpen = false
                        addToPlaylistRow()
                    }
                    TrackActionItem(
                        icon = Icons.Filled.Share,
                        title = "Share"
                    ) {
                        actionsOpen = false
                        shareRow()
                    }
                }
            }
        }
        HorizontalDivider(color = Color.White.copy(alpha = 0.055f), thickness = 1.dp)
    }
}

/** One item of the site-like "..." track actions menu (icon + title). */
@Composable
private fun TrackActionItem(
    icon: ImageVector,
    title: String,
    active: Boolean = false,
    onClick: () -> Unit
) {
    DropdownMenuItem(
        text = {
            Text(
                text = title,
                color = Color(0xFFFFF6F1),
                fontSize = 13.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        },
        leadingIcon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (active) Color(0xFFF97519) else Color(0xFF9DA2A4),
                modifier = Modifier.size(18.dp)
            )
        },
        onClick = onClick
    )
}

@Composable
private fun Top40Badge(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(Color(0xFFFFC107))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = "TOP 40",
            color = Color(0xFF5A1200),
            fontSize = 10.sp,
            lineHeight = 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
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

@Composable
private fun MiniActionButton(
    symbol: String,
    tint: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(CircleShape)
            .background(Color(0xFF6B0F0F))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = symbol,
            color = tint,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Bold
        )
    }
}


@Composable
private fun MiniIconActionButton(
    imageVector: ImageVector,
    tint: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(CircleShape)
            .background(Color(0xFF6B0F0F))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = imageVector,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(16.dp)
        )
    }
}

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

    // Если всё вмещается — индикатор не нужен
    if (totalContentHeightPx <= viewportHeightPx + 1f) return

    val scrollY = state.firstVisibleItemIndex * avgItemSizePx + state.firstVisibleItemScrollOffset
    val minThumb = kotlin.math.min(24f, viewportHeightPx)
    val thumbHeight = (viewportHeightPx * viewportHeightPx / totalContentHeightPx)
        .coerceIn(minThumb, viewportHeightPx)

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
        // фон-трек (чуть заметный)
        drawRoundRect(
            color = trackColor,
            topLeft = Offset(0f, 0f),
            size = Size(size.width, size.height),
            cornerRadius = CornerRadius(x = size.width, y = size.width)
        )

        // ползунок
        drawRoundRect(
            color = thumbColor,
            topLeft = Offset(0f, thumbTop),
            size = Size(size.width, thumbHeight),
            cornerRadius = CornerRadius(x = size.width, y = size.width)
        )
    }
}


private fun normalizeKey(raw: String): String {
    // нормализуем для сравнения и устойчивого ключа (схлопываем пробелы, подчёркивания, суффикс .mp3)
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

/**
 * Returns true if the given track looks like a MixShow episode.
 *
 * IMPORTANT: we require BOTH author AND title to match the MixShow entry.
 * Matching only the author produced false positives like:
 *   "DJ Grom - No Way Out"  (artist matches show author, but title is not the show title).
 */
private fun isMixShowEpisode(
    artist: String,
    title: String,
    fullTitle: String,
    entries: List<AirBaseScheduleRepository.MixShowEntry>
): Boolean {
    val nowKey = normalizeKey(fullTitle)
    val artistKey = normalizeKey(artist)
    val titleKey = normalizeKey(title)

    return entries.any { e ->
        val showAuthorKey = normalizeKey(e.author)
        val showTitleKey = normalizeKey(e.title)
        if (showAuthorKey.isBlank() || showTitleKey.isBlank()) return@any false

        val authorMatch = nowKey.contains(showAuthorKey) || artistKey.contains(showAuthorKey)
        val titleMatch = nowKey.contains(showTitleKey) || titleKey.contains(showTitleKey)
        authorMatch && titleMatch
    }
}

private fun splitArtistTitle(full: String): Pair<String, String> {
    val s = full.trim()
    if (s.isBlank()) return "" to ""
    val parts = s.split(" - ", limit = 2)
    return if (parts.size == 2) parts[0].trim() to parts[1].trim() else "" to s
}

private suspend fun fetchArtworkFromITunes(queryRaw: String): String? = withContext(Dispatchers.IO) {
    try {
        val query = queryRaw.trim()
        if (query.isBlank()) return@withContext null

        val term = URLEncoder.encode(query, StandardCharsets.UTF_8.toString())
        val url = URL("https://itunes.apple.com/search?term=$term&media=music&limit=1")

        val conn = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 5000
            readTimeout = 5000
            requestMethod = "GET"
            setRequestProperty("Accept", "application/json")
        }

        if (conn.responseCode != 200) return@withContext null

        val body = conn.inputStream.use { it.bufferedReader().readText() }
        val json = JSONObject(body)
        val results = json.optJSONArray("results") ?: return@withContext null
        if (results.length() == 0) return@withContext null

        val item = results.getJSONObject(0)
        val art = item.optString("artworkUrl100", "")
        if (art.isBlank()) return@withContext null

        // улучшим качество: заменим 100x100 на 600x600 (iTunes обычно поддерживает)
        art.replace("100x100", "600x600")
    } catch (_: Exception) {
        null
    }
}


@Composable
private fun TodayMixShowList(
    loading: Boolean,
    models: List<MixShowDetailsModel>,
    likesByShow: Map<String, Int>,
    onAirShowTitle: String?,
    onSelectMixShow: (MixShowDetailsModel) -> Unit,
    onLikeShow: (MixShowDetailsModel) -> Unit = {},
    compact: Boolean = false
) {
    if (loading && models.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(text = "Loading\u2026", color = Color.White.copy(alpha = 0.8f), fontSize = 13.sp, lineHeight = 16.sp)
        }
        return
    }
    if (models.isEmpty()) {
        Text(
            text = "No MixShows for today",
            color = Color.White.copy(alpha = 0.8f),
            fontSize = 13.sp,
            lineHeight = 16.sp,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp)
        )
        return
    }
    models.forEachIndexed { index, m ->
        val name = m.entry.title.trim()
        TodayMixShowCard(
            model = m,
            likesCount = likesByShow[name] ?: 0,
            isOnAir = onAirShowTitle != null && name.equals(onAirShowTitle, ignoreCase = true),
            isLast = index == models.lastIndex,
            compact = compact,
            onLike = { onLikeShow(m) },
            onClick = { onSelectMixShow(m) }
        )
    }
}

/** Site show-row ("On Air Today"): cover 84 dp, time, title/author, likes, ON AIR badge, arrow, .ics button. */
@Composable
private fun TodayMixShowCard(
    model: MixShowDetailsModel,
    likesCount: Int,
    isOnAir: Boolean,
    isLast: Boolean,
    compact: Boolean = false,
    onLike: () -> Unit = {},
    onClick: () -> Unit,
) {
    val e = model.entry
    val context = LocalContext.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 2.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(if (isOnAir) Color(249, 117, 25, 26) else Color.Transparent)
                .clickable { onClick() }
                .heightIn(min = 66.dp)
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AsyncImage(
                model = e.imageUrl(),
                contentDescription = e.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(84.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF514443))
            )
            Spacer(Modifier.width(13.dp))
            Text(
                text = model.localTime,
                color = Color(0xFFB7BBBC),
                fontSize = 11.sp,
                lineHeight = 14.sp,
                maxLines = 1,
                modifier = Modifier.width(42.dp)
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = e.title,
                    color = Color(0xFFFFF6F1),
                    fontSize = 13.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = e.author,
                    color = Color(0xFFC0B4B1),
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (isOnAir) {
                    Spacer(Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(Color(249, 117, 25, 26))
                            .border(1.dp, Color(249, 117, 25, 77), RoundedCornerShape(20.dp))
                            .padding(horizontal = 7.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = "ON AIR",
                            color = Color(0xFFFFAD68),
                            fontSize = 8.sp,
                            lineHeight = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                            maxLines = 1
                        )
                    }
                }
            }
            if (compact) {
                // Narrow (portrait, site mobile) layout: likes pill in a calendar-style frame
                // directly ABOVE the calendar button.
                Spacer(Modifier.width(6.dp))
                val frameShape = RoundedCornerShape(8.dp)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .height(30.dp)
                            .clip(frameShape)
                            .background(Color.White.copy(alpha = 0.04f))
                            .border(1.dp, Color.White.copy(alpha = 0.14f), frameShape)
                            .clickable { onLike() }
                            .padding(horizontal = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.FavoriteBorder,
                            contentDescription = "Likes",
                            tint = Color(0xFFC0B4B1),
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = likesCount.toString(),
                            color = Color(0xFFC0B4B1),
                            fontSize = 11.sp,
                            lineHeight = 13.sp,
                            maxLines = 1
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(frameShape)
                            .background(Color.White.copy(alpha = 0.04f))
                            .border(1.dp, Color.White.copy(alpha = 0.14f), frameShape)
                            .clickable { CalendarIcs.addShowToCalendar(context, e) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DateRange,
                            contentDescription = "Add to calendar",
                            tint = Color(0xFFC8CDCE),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            } else {
                Spacer(Modifier.width(4.dp))
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onLike() }
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.FavoriteBorder,
                        contentDescription = "Likes",
                        tint = Color(0xFFC0B4B1),
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(text = likesCount.toString(), color = Color(0xFFC0B4B1), fontSize = 12.sp, lineHeight = 14.sp, maxLines = 1)
                }
                Spacer(Modifier.width(10.dp))
                Text(text = "\u2197", color = Color(0xFF777E80), fontSize = 15.sp, lineHeight = 18.sp, maxLines = 1)
                Spacer(Modifier.width(10.dp))
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.White.copy(alpha = 0.04f))
                        .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(8.dp))
                        .clickable { CalendarIcs.addShowToCalendar(context, e) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.DateRange,
                        contentDescription = "Add to calendar",
                        tint = Color(0xFFC8CDCE),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
        if (!isLast) {
            HorizontalDivider(color = Color.White.copy(alpha = 0.055f), thickness = 1.dp)
        }
    }
}

/** Title of the MixShow that is on air right now (same "current slot" logic as the site schedule). */
private fun mainFindOnAirShowTitle(models: List<MixShowDetailsModel>): String? {
    if (models.isEmpty()) return null
    val nowCyprus = ZonedDateTime.now(MAIN_CYPRUS_ZONE)
    val nowMin = nowCyprus.hour * 60 + nowCyprus.minute
    val sorted = models
        .mapNotNull { m ->
            val t = mainParseTimeOrNull(m.entry.time) ?: return@mapNotNull null
            (t.hour * 60 + t.minute) to m
        }
        .sortedBy { it.first }
    for (i in sorted.indices) {
        val start = sorted[i].first
        val end = sorted.getOrNull(i + 1)?.first ?: (start + 60)
        if (nowMin >= start && nowMin < end) return sorted[i].second.entry.title.trim()
    }
    return null
}




private fun mainBuildOnAirLabel(entry: AirBaseScheduleRepository.MixShowEntry): String {
    val flags = listOf(entry.week1, entry.week2, entry.week3, entry.week4).map { it.trim() }
    val weeks = flags.mapIndexedNotNull { idx, v -> if (v == "1") (idx + 1) else null }

    return if (weeks.size == 4) {
        "On Air weekly"
    } else if (weeks.isNotEmpty()) {
        "On Air " + weeks.joinToString(",") + " week of the month"
    } else {
        "On Air"
    }
}


// --- MixShow episode helpers (main.txt) ---
private fun findMatchingMixShowEntry(
    artist: String,
    title: String,
    fullTitle: String,
    entries: List<AirBaseScheduleRepository.MixShowEntry>
): AirBaseScheduleRepository.MixShowEntry? {
    if (entries.isEmpty()) return null
    return entries.firstOrNull { e ->
        isMixShowEpisode(
            artist = artist,
            title = title,
            fullTitle = fullTitle,
            entries = listOf(e)
        )
    }
}

private fun findMixShowEpisode(
    fullTitle: String,
    artist: String,
    title: String,
    episodes: List<PodcastMainRepository.Episode>,
    preferredShowTitle: String? = null
): PodcastMainRepository.Episode? {
    if (episodes.isEmpty()) return null

    val keys = buildList {
        val f = fullTitle.trim()
        if (f.isNotBlank()) add(normalizeKey(f))
        val a = artist.trim()
        val t = title.trim()
        if (a.isNotBlank() && t.isNotBlank()) add(normalizeKey("$a - $t"))
        if (t.isNotBlank()) add(normalizeKey(t))
        val showTitle = preferredShowTitle?.trim().orEmpty()
        if (showTitle.isNotBlank()) add(normalizeKey(showTitle))
    }.distinct()

    return episodes.firstOrNull { ep ->
        val epKey = normalizeKey(ep.title)
        epKey.isNotBlank() && keys.any { k -> k == epKey || k.contains(epKey) || epKey.contains(k) }
    }
}

private suspend fun fetchTrackLikesSnapshot(trackTitle: String): Int? {
    val normalized = trackTitle.trim()
    if (normalized.isBlank()) return null
    return runCatching { sendTrackLike(normalized, delta = 0) }
        .getOrNull()
        ?.takeIf { it.ok }
        ?.newLikes
}

private suspend fun addMixShowEpisodeToPlaylist(
    context: android.content.Context,
    episode: PodcastMainRepository.Episode
) {
    val tok = lradio.app.playlists.PlaylistStore.getToken(context)
    if (tok.isNullOrBlank()) {
        android.widget.Toast.makeText(context, "Sign in to use playlists", android.widget.Toast.LENGTH_SHORT).show()
        return
    }

    val api = lradio.app.playlists.PlaylistApi()
    val playlistName = "MixShows"

    val playlists = runCatching { api.listPlaylists(tok).first }.getOrDefault(emptyList())
    val existing = playlists.firstOrNull { it.name.trim().equals(playlistName, ignoreCase = true) }
    val pid = existing?.id ?: runCatching { api.createPlaylist(tok, playlistName)?.id }.getOrNull()

    val name = episode.fileName.trim().ifBlank { episode.title.trim() }
    val extId = lradio.app.playlists.PlaylistIds.externalIdFromName(name)

    val ok = if (!pid.isNullOrBlank()) {
        runCatching { api.addTrack(tok, pid, externalId = extId, name = name) }.getOrDefault(false)
    } else false

    if (ok && !pid.isNullOrBlank()) {
        val tracks = runCatching { api.getPlaylistTracks(tok, pid) }.getOrDefault(emptyList())
        val order = buildList {
            add(extId)
            tracks.forEach { if (it.externalId != extId) add(it.externalId) }
        }
        runCatching { api.reorder(tok, pid, order) }
    }

    android.widget.Toast.makeText(
        context,
        if (ok) "Added to MixShows playlist" else "Failed to add to MixShows playlist",
        android.widget.Toast.LENGTH_SHORT
    ).show()
}

private suspend fun isTrackAlreadyInAnyPlaylist(
    context: android.content.Context,
    token: String,
    externalId: String
): Boolean {
    if (externalId.isBlank()) return false
    val api = lradio.app.playlists.PlaylistApi()
    val playlists = runCatching { api.listPlaylists(token).first }.getOrDefault(emptyList())
    playlists.forEach { playlist ->
        val tracks = runCatching { api.getPlaylistTracks(token, playlist.id) }.getOrDefault(emptyList())
        if (tracks.any { it.externalId.equals(externalId, ignoreCase = true) }) return true
        lradio.app.playlists.PlaylistStore.saveCachedPlaylistTracks(context, playlist.id, tracks)
    }
    return false
}

private fun mixShowLikesPrefs(context: android.content.Context) =
    context.getSharedPreferences("main_mixshow_likes", android.content.Context.MODE_PRIVATE)

private fun getStoredMixShowLikes(context: android.content.Context, key: String): Int {
    val normalized = normalizeKey(key)
    if (normalized.isBlank()) return 0
    return mixShowLikesPrefs(context).getInt(normalized, 0)
}

private fun storeMixShowLikes(context: android.content.Context, key: String, likes: Int) {
    val normalized = normalizeKey(key)
    if (normalized.isBlank()) return
    mixShowLikesPrefs(context).edit().putInt(normalized, likes).apply()
}

// --- MixShows helpers for MainScreen (same logic as MixShowsScreen) ---
private val MAIN_CYPRUS_ZONE: ZoneId = ZoneId.of("Asia/Nicosia")

private fun mainDayOfWeekFromRaw(raw: String): DayOfWeek? {
    val t = raw.trim()
    // Sometimes day is encoded as a number in air_base.txt (1..7)
    when (t) {
        "1" -> return DayOfWeek.MONDAY
        "2" -> return DayOfWeek.TUESDAY
        "3" -> return DayOfWeek.WEDNESDAY
        "4" -> return DayOfWeek.THURSDAY
        "5" -> return DayOfWeek.FRIDAY
        "6" -> return DayOfWeek.SATURDAY
        "7" -> return DayOfWeek.SUNDAY
    }

    return when (t.lowercase()) {
        "monday" -> DayOfWeek.MONDAY
        "tuesday", "thuesday", "tusday", "tues" -> DayOfWeek.TUESDAY
        "wednesday", "wendsday", "wednsday", "wed" -> DayOfWeek.WEDNESDAY
        "thursday", "thusday", "thurday", "thu" -> DayOfWeek.THURSDAY
        "friday" -> DayOfWeek.FRIDAY
        "saturday", "sat" -> DayOfWeek.SATURDAY
        "sunday", "sun" -> DayOfWeek.SUNDAY
        else -> null
    }
}


private fun mainParseTimeOrNull(raw: String): LocalTime? = try {
    LocalTime.parse(raw.trim(), DateTimeFormatter.ofPattern("HH:mm"))
} catch (_: Exception) {
    null
}

/**
 * air_base.txt times are Cyprus time. Convert to device local timezone and return
 * Pair(localDayName, localTimeString[HH:mm]).
 */
private fun mainConvertFromCyprusToLocal(baseDay: DayOfWeek, baseTime: LocalTime): Pair<String, String> {
    val nowCyprus = ZonedDateTime.now(MAIN_CYPRUS_ZONE)

    var dateCyprus = nowCyprus.toLocalDate().with(TemporalAdjusters.nextOrSame(baseDay))
    val candidate = dateCyprus.atTime(baseTime).atZone(MAIN_CYPRUS_ZONE)
    if (candidate.isBefore(nowCyprus.minusMinutes(1))) {
        dateCyprus = dateCyprus.plusWeeks(1)
    }

    val local = dateCyprus.atTime(baseTime).atZone(MAIN_CYPRUS_ZONE).withZoneSameInstant(ZoneId.systemDefault())
    val localDay = local.dayOfWeek.name.lowercase().replaceFirstChar { it.uppercase() }
    val localTime = local.toLocalTime().format(DateTimeFormatter.ofPattern("HH:mm"))
    return localDay to localTime
}
// --- end helpers ---

// --- v413: Equal-height two-column row without intrinsic measurements ---
@Composable
private fun EqualHeightTwoColumnRow(
    modifier: Modifier = Modifier,
    horizontalGap: Dp = 0.dp,
    left: @Composable () -> Unit,
    right: @Composable () -> Unit
) {
    SubcomposeLayout(modifier = modifier) { constraints ->
        val gapPx = horizontalGap.roundToPx()
        val availableWidth = (constraints.maxWidth - gapPx).coerceAtLeast(0)
        val childWidth = availableWidth / 2

        fun childConstraints(fixedHeight: Int? = null): Constraints {
            return if (fixedHeight == null) {
                Constraints(
                    minWidth = childWidth,
                    maxWidth = childWidth,
                    minHeight = 0,
                    maxHeight = constraints.maxHeight
                )
            } else {
                Constraints(
                    minWidth = childWidth,
                    maxWidth = childWidth,
                    minHeight = fixedHeight,
                    maxHeight = fixedHeight
                )
            }
        }

        // Pass 1: measure "natural" heights (no forced height)
        val leftNatural = subcompose(slotId = "left_natural", content = left)
        val rightNatural = subcompose(slotId = "right_natural", content = right)

        val leftNaturalPlaceables = leftNatural.map { it.measure(childConstraints()) }
        val rightNaturalPlaceables = rightNatural.map { it.measure(childConstraints()) }

        val leftNaturalH = leftNaturalPlaceables.maxOfOrNull { it.height } ?: 0
        val rightNaturalH = rightNaturalPlaceables.maxOfOrNull { it.height } ?: 0

        val naturalHeight = maxOf(leftNaturalH, rightNaturalH)
            .coerceAtLeast(constraints.minHeight)

        // Pass 2: re-subcompose with a fixed height so both cells visually fill the same row height
        val leftFixed = subcompose(slotId = "left_fixed", content = left)
        val rightFixed = subcompose(slotId = "right_fixed", content = right)

        val leftFixedPlaceables = leftFixed.map { it.measure(childConstraints(naturalHeight)) }
        val rightFixedPlaceables = rightFixed.map { it.measure(childConstraints(naturalHeight)) }

        val leftFixedH = leftFixedPlaceables.maxOfOrNull { it.height } ?: naturalHeight
        val rightFixedH = rightFixedPlaceables.maxOfOrNull { it.height } ?: naturalHeight

        val rowHeight = maxOf(leftFixedH, rightFixedH, naturalHeight)

        val finalWidth = constraints.maxWidth
        layout(finalWidth, rowHeight) {
            leftFixedPlaceables.forEach { it.placeRelative(0, 0) }
            rightFixedPlaceables.forEach { it.placeRelative(childWidth + gapPx, 0) }
        }
    }
}

@Composable
private fun HistoryBadge(text: String, outline: Boolean) {
    val bg = if (outline) Color(0xFFF97519).copy(alpha = 0.12f) else Color(0xFFFFC107).copy(alpha = 0.18f)
    val fg = if (outline) Color(0xFFFFD2AD) else Color(0xFFFFC107)
    val border = if (outline) Color(0xFFF97519).copy(alpha = 0.38f) else Color(0xFFFFC107).copy(alpha = 0.5f)
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(4.dp))
            .padding(horizontal = 6.dp, vertical = 3.dp)
    ) {
        Text(
            text = text,
            color = fg,
            fontSize = 9.sp,
            lineHeight = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp,
            maxLines = 1
        )
    }
}

@Composable
private fun HistoryIconButton(
    imageVector: ImageVector,
    description: String,
    tintOverride: Color? = null,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = imageVector,
            contentDescription = description,
            tint = tintOverride ?: Color(0xFF9DA2A4),
            modifier = Modifier.size(17.dp)
        )
    }
}
