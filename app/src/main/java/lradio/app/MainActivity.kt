@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)

package lradio.app

import lradio.app.screens.*
import lradio.app.playlists.PlaylistApi
import lradio.app.playlists.PlaylistStore

import android.os.Bundle
import android.content.Intent
import android.content.Context
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.*
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border

import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.offset
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.text.style.TextAlign
import androidx.media3.common.MediaItem
import androidx.media3.common.Metadata
import androidx.media3.common.Player
import androidx.media3.extractor.metadata.icy.IcyInfo
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.MoreExecutors
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.FutureCallback
import androidx.media3.session.SessionResult
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import java.net.HttpURLConnection
import java.net.URL
import java.time.Year
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import lradio.app.ui.LRadioTheme
import lradio.app.ui.AppFooterBar
import lradio.app.ui.AmbientBackdrop
import lradio.app.ui.AmbientOverlay
import lradio.app.ui.LocalWeatherInfo
import lradio.app.ui.rememberWeatherInfo
import lradio.app.ui.HeaderWeatherChip
import lradio.app.ui.WeatherHeaderBackground
import lradio.app.ui.SplashHost
import lradio.app.ui.CompactVolumeSlider
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.WindowCompat
import androidx.core.content.ContextCompat
import lradio.app.R
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.material3.IconButton
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.mapSaver
import lradio.app.network.AirBaseScheduleRepository
import lradio.app.network.PodcastMainRepository
import lradio.app.auth.AuthStore
import lradio.app.auth.AuthRepository
import lradio.app.auth.UserSession
import lradio.app.analytics.AnalyticsLogger
import lradio.app.network.AirBaseShowRepository
import coil.compose.AsyncImage
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.unit.sp
import androidx.media3.session.SessionCommand
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt
import android.Manifest
import android.content.pm.PackageManager
import android.media.audiofx.Visualizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.util.lerp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.ui.window.PopupProperties
import androidx.compose.ui.unit.DpOffset
import lradio.app.ui.LRadioPopupMenu
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.IntOffset
import lradio.app.ui.LRadioOverlayMenu
import androidx.compose.ui.layout.positionInRoot
import android.os.Handler
import android.os.Looper

// Sanitize live stream ICY titles that sometimes come prefixed with station name, e.g.:
// "LUGA RADIO\\ Artist - Title" or "LUGARADIO\\ Artist - Title".
private fun sanitizeLiveStreamTitle(raw: String): String {
    val s = raw.trim()
    if (s.isBlank()) return s

    val headNorm = s.take(32).uppercase().replace(" ", "")
    // We only try to sanitize when the title starts with LUGA...RADIO
    if (!headNorm.startsWith("LUGA") || !headNorm.contains("RADIO")) return s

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

data class StationStream(val label: String, val url: String)


enum class PlaybackKind { Stream, Playlist }

data class UserPlaylistEntry(val id: String, val name: String)

data class NowPlayingResult(val title: String, val etag: String?, val lastModified: Long?)
// 🔧 Настройки фильтра названий треков (можно вынести в DataStore позже)
private val BLOCKED_TRACK_KEYWORDS: Set<String> = setOf(
    "perebivka",
    "short",
    "chas"
)

private fun shouldShowTrackTitle(title: String): Boolean {
    val t = title.lowercase()
    return BLOCKED_TRACK_KEYWORDS.none { t.contains(it) }
}


enum class Screen(val title: String) {
    Main("Main"),
    MixShows("MixShows"),
    MixShowDetails("MixShow"),
    EpisodePlayer("Episode"),
    Podcast("Podcast"),
    Top40("Top 40"),
    MyPlaylist("My Playlist"),
    Chat("Chat"),
    About("About"),
    Registration("Sign In"),
    RegisterUser("Register User"),
    EditUser("Edit User"),
    Stats("Stats"),
    Listeners("Listeners"),
    Admin("Admin"),
    PrivacyPolicy("Privacy Policy"),
    Battle("Battle"),
    TrackSearch("Tracks"),
    TrackPage("Track"),
    GuestDj("Guest DJ"),
    Orders("Orders"),
}

private val mixShowDetailsModelSaver: Saver<MixShowDetailsModel?, Any> = mapSaver(
    save = { m ->
        if (m == null) emptyMap<String, Any>() else mapOf(
            "day" to m.entry.day,
            "time" to m.entry.time,
            "title" to m.entry.title,
            "author" to m.entry.author,
            "week1" to m.entry.week1,
            "week2" to m.entry.week2,
            "week3" to m.entry.week3,
            "week4" to m.entry.week4,
            "description" to m.entry.description,
            "localDay" to m.localDay,
            "localTime" to m.localTime,
        )
    },
    restore = { map ->
        if (map.isEmpty()) null else {
            val entry = AirBaseScheduleRepository.MixShowEntry(
                day = map["day"] as String,
                time = map["time"] as String,
                title = map["title"] as String,
                author = map["author"] as String,
                week1 = map["week1"] as String,
                week2 = map["week2"] as String,
                week3 = map["week3"] as String,
                week4 = map["week4"] as String,
                description = map["description"] as String,
            )
            MixShowDetailsModel(
                entry = entry,
                localDay = map["localDay"] as String,
                localTime = map["localTime"] as String,
            )
        }
    }
)

private val episodePlayerModelSaver: Saver<EpisodePlayerModel?, Any> = mapSaver(
    save = { m ->
        if (m == null) emptyMap<String, Any>() else mapOf(
            "cover" to m.showCoverUrl,
            "file" to m.episode.fileName,
            "likes" to m.episode.likes,
            "dateRaw" to m.episode.dateRaw,
            "epochMs" to (m.episode.epochMs ?: -1L),
        )
    },
    restore = { map ->
        if (map.isEmpty()) null else {
            val epoch = (map["epochMs"] as Long).let { if (it < 0) null else it }
            val ep = PodcastMainRepository.Episode(
                fileName = map["file"] as String,
                likes = (map["likes"] as? Int) ?: 0,
                dateRaw = map["dateRaw"] as String,
                epochMs = epoch,
            )
            EpisodePlayerModel(
                showCoverUrl = map["cover"] as String,
                episode = ep,
            )
        }
    }
)


class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // targetSdk 35 (Android 15) enables edge-to-edge by default for activities.
        // This project currently does not apply WindowInsets padding in Compose, so we
        // opt-out to keep content inside the safe/usable area.
        WindowCompat.setDecorFitsSystemWindows(window, true)

        // System bar colors from res/values/colours.xml (editable palette)
        @Suppress("DEPRECATION")
        run {
            window.statusBarColor = ContextCompat.getColor(this, R.color.status_bar)
            window.navigationBarColor = ContextCompat.getColor(this, R.color.navigation_bar)
        }
        WindowInsetsControllerCompat(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }

        // Enable animated GIF decoding for Coil (chat GIFs / smileys / previews).
        runCatching {
            coil.Coil.setImageLoader(
                coil.ImageLoader.Builder(applicationContext)
                    .components {
                        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                            add(coil.decode.ImageDecoderDecoder.Factory())
                        } else {
                            add(coil.decode.GifDecoder.Factory())
                        }
                    }
                    .build()
            )
        }

        setContent { LRadioTheme { App() } }
    }
}

/** Создаём MediaController как Compose-state, чтобы UI реагировал на изменения. */
@Composable
private fun rememberRadioController(): MediaController? {
    val context = LocalContext.current
    val token = remember {
        SessionToken(context, android.content.ComponentName(context, RadioService::class.java))
    }
    var controller by remember { mutableStateOf<MediaController?>(null) }

    LaunchedEffect(token) {
        val future = MediaController.Builder(context, token).buildAsync()
        future.addListener({ controller = future.get() }, MoreExecutors.directExecutor())
    }

    // Release захваченного объекта
    DisposableEffect(controller) {
        val c = controller
        onDispose { c?.release() }
    }

    return controller
}

@Composable
private fun App() {
    val context = LocalContext.current
    val analytics = remember { AnalyticsLogger.get(context) }
    val analyticsScope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    var current by rememberSaveable { mutableStateOf(Screen.Main) }

    // If user chooses a playlist from the top dropdown, we open it here.
    var requestedPlaylistId by remember { mutableStateOf<String?>(null) }
    var requestedPlaylistAutoPlay by remember { mutableStateOf(false) }

    // Admin-level back target (e.g., Stats/Listeners should return to Users/Registration screen)
    var adminBackTarget by rememberSaveable { mutableStateOf(Screen.Registration) }
    var selectedMixShow by rememberSaveable(stateSaver = mixShowDetailsModelSaver) { mutableStateOf<MixShowDetailsModel?>(null) }
    var selectedEpisode by rememberSaveable(stateSaver = episodePlayerModelSaver) { mutableStateOf<EpisodePlayerModel?>(null) }
    var episodeBackTarget by rememberSaveable { mutableStateOf(Screen.Main) }

    var selectedTrackName by rememberSaveable { mutableStateOf<String?>(null) }
    var trackBackTarget by rememberSaveable { mutableStateOf(Screen.Main) }

    var userSession by rememberSaveable(stateSaver = userSessionSaver) { mutableStateOf(AuthStore.load(context)) }

    // Used to prefill username after successful registration.
    var lastRegisteredUsername by rememberSaveable { mutableStateOf<String?>(null) }

    // Deep links (site 7.3 / 11): index.php?page=...&show/t/id/...
    fun openDeepLink(uri: android.net.Uri?) {
        val u = uri ?: return
        val page = u.getQueryParameter("page")?.trim()?.lowercase().orEmpty()
        when (page) {
            "", "main" -> current = Screen.Main
            "battle" -> current = Screen.Battle
            "schedule" -> current = Screen.MixShows
            "podcasts" -> current = Screen.MixShows
            "top40" -> current = Screen.Top40
            "chat" -> current = Screen.Chat
            "orders" -> current = Screen.Orders
            "submit" -> current = Screen.GuestDj
            "about" -> current = Screen.About
            "track" -> {
                val t = u.getQueryParameter("t")?.trim()
                if (!t.isNullOrBlank()) {
                    selectedTrackName = t
                    trackBackTarget = Screen.Main
                    current = Screen.TrackPage
                } else {
                    current = Screen.TrackSearch
                }
            }
            "episode" -> {
                val title = u.getQueryParameter("title")?.trim()
                if (!title.isNullOrBlank()) {
                    val fileName = if (title.lowercase().endsWith(".mp3")) title else "$title.mp3"
                    selectedEpisode = EpisodePlayerModel(
                        showCoverUrl = "",
                        episode = PodcastMainRepository.Episode(
                            fileName = fileName,
                            likes = 0,
                            dateRaw = "",
                            epochMs = null
                        )
                    )
                    episodeBackTarget = Screen.Main
                    current = Screen.EpisodePlayer
                }
            }
            "account" -> current = Screen.Registration
            "playlists", "playlist" -> {
                if (userSession != null) {
                    val plId = u.getQueryParameter("id")?.trim()
                    if (!plId.isNullOrBlank()) requestedPlaylistId = plId
                    current = Screen.MyPlaylist
                } else {
                    current = Screen.Registration
                }
            }
            "listeners" -> current = Screen.Listeners
            "dj", "gmix" -> {
                // Public Guest DJ / Guest Mix pages are server-rendered HTML: open in the browser.
                val open = Intent(Intent.ACTION_VIEW, u).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                runCatching { context.startActivity(open) }
                current = Screen.Main
            }
            "search" -> current = Screen.TrackSearch
            else -> current = Screen.Main
        }
    }

    LaunchedEffect(Unit) {
        val activity = context as? android.app.Activity
        openDeepLink(activity?.intent?.data)
    }

    DisposableEffect(context) {
        val activity = context as? androidx.activity.ComponentActivity
        val listener = androidx.core.util.Consumer<android.content.Intent> { intent ->
            openDeepLink(intent.data)
        }
        activity?.addOnNewIntentListener(listener)
        onDispose { activity?.removeOnNewIntentListener(listener) }
    }


    // Update last-login on app start if we already have a stored session
    LaunchedEffect(userSession?.username) {
        val u = userSession?.username
        if (!u.isNullOrBlank()) {
            AuthRepository.updateLastLogin(u)
            // Link anonymous install_id -> username for analytics (best-effort)
            analytics.linkUserIfNeeded(u)
        }
    }

    // App session analytics (foreground/background)
    DisposableEffect(lifecycleOwner, userSession?.username) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> {
                    analyticsScope.launch {
                        analytics.onForeground(userSession?.username)
                    }
                }
                Lifecycle.Event.ON_STOP -> {
                    analyticsScope.launch {
                        analytics.onBackground(userSession?.username)
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }



    // Hardware back button behavior:
    // - From any screen except Main -> go to Main
    // - From EpisodePlayer -> MixShowDetails
    // - From MixShowDetails -> MixShows
    BackHandler(enabled = current != Screen.Main) {
        when (current) {
            Screen.EpisodePlayer -> {
                selectedEpisode = null
                current = episodeBackTarget
            }
            Screen.MixShowDetails -> {
                current = Screen.MixShows
            }
            Screen.Stats, Screen.Listeners, Screen.Admin -> {
                // Return to the Users/Registration level instead of Main
                current = adminBackTarget
            }
            Screen.TrackPage -> {
                current = trackBackTarget
            }
            Screen.TrackSearch, Screen.Battle, Screen.GuestDj, Screen.Orders -> {
                current = Screen.Main
            }
            else -> {
                current = Screen.Main
            }
        }
    }

var mainRefreshToken by remember { mutableStateOf(0) }

    val controller = rememberRadioController()

    // Debounce volume updates to avoid Media3 notification spam (OneUI rate limiter)
    val volumeUpdateHandler = remember { Handler(Looper.getMainLooper()) }
    var volumeUpdateRunnable by remember { mutableStateOf<Runnable?>(null) }
    DisposableEffect(Unit) {
        onDispose {
            volumeUpdateRunnable?.let { volumeUpdateHandler.removeCallbacks(it) }
        }
    }

    val streams = remember {
        listOf(
            StationStream("Lradio HQ stream", "http://91.200.41.23:8000/192.mp3"),
            StationStream("Lradio LQ Stream", "http://91.200.41.23:8002/128.mp3"),
        )
    }
    var selectedUrl by rememberSaveable { mutableStateOf(streams.first().url) }

    val selected = remember(selectedUrl) {
        streams.firstOrNull { it.url == selectedUrl } ?: streams.first()
    }

    // Playback source for the top player bar: live stream or user playlist.
    var playbackKindName by rememberSaveable { mutableStateOf(PlaybackKind.Stream.name) }
    val playbackKind = remember(playbackKindName) { runCatching { PlaybackKind.valueOf(playbackKindName) }.getOrDefault(PlaybackKind.Stream) }
    var selectedPlaylistId by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedPlaylistName by rememberSaveable { mutableStateOf("") }

    val playlistToken = PlaylistStore.getToken(context)
    val playlistApi = remember { PlaylistApi() }
    var userPlaylists by remember { mutableStateOf<List<UserPlaylistEntry>>(emptyList()) }
    LaunchedEffect(playlistToken) {
        if (playlistToken.isNullOrBlank()) {
            userPlaylists = emptyList()
        } else {
            val (list, defId) = runCatching { playlistApi.listPlaylists(playlistToken) }.getOrNull()
                ?: (emptyList<PlaylistApi.Playlist>() to null)

            // Ensure default playlist id is persisted for other screens.
            if (!defId.isNullOrBlank()) {
                PlaylistStore.setDefaultPlaylistId(context, defId)
            }

            val resolvedDefaultId = defId
                ?: list.firstOrNull { it.isDefault }?.id
                ?: PlaylistStore.getDefaultPlaylistId(context)
                ?: list.firstOrNull()?.id

            // Ensure "MixShows" playlist exists (used across the app).
            val mixShowsName = "MixShows"
            val existingMixShows = list.firstOrNull { it.name.trim().equals(mixShowsName, ignoreCase = true) }
            val mixShowsId = existingMixShows?.id
                ?: runCatching { playlistApi.createPlaylist(playlistToken, mixShowsName)?.id }.getOrNull()

            // Build the player dropdown playlist section: show ALL user playlists.
            // Keep "Main" (default) and "MixShows" at the top, then the rest alphabetically.
            val normalized = list.map { it.copy(name = it.name.trim()) }

            val entries = mutableListOf<UserPlaylistEntry>()

            // Main (default)
            if (!resolvedDefaultId.isNullOrBlank()) {
                entries += UserPlaylistEntry(resolvedDefaultId, "Main Playlist")
            }

            // MixShows
            if (!mixShowsId.isNullOrBlank()) {
                entries += UserPlaylistEntry(mixShowsId, "MixShows Playlist")
            }

            // Other user playlists
            val skip = setOfNotNull(resolvedDefaultId, mixShowsId)
            normalized
                .filter { it.id !in skip }
                .sortedBy { it.name.lowercase() }
                .forEach { pl ->
                    val display = pl.name.ifBlank { "Playlist" }
                    entries += UserPlaylistEntry(pl.id, display)
                }

            if (entries.isEmpty()) {
                normalized.sortedBy { it.name.lowercase() }.forEach { pl ->
                    entries += UserPlaylistEntry(pl.id, pl.name.ifBlank { "Playlist" })
                }
            }

            userPlaylists = entries
        }
    }

    var volume by rememberSaveable { mutableStateOf(1f) }
    var isPlaying by rememberSaveable { mutableStateOf(false) }

    var showVolume by rememberSaveable { mutableStateOf(false) }
    // Equalizer state (6-band) stored in SharedPreferences; service applies via custom commands
    var eqEnabled by rememberSaveable { mutableStateOf(loadEqEnabled(context)) }
    var eqLevelsMb by rememberSaveable { mutableStateOf(loadEqLevelsMb(context)) }

    // EQ spectrum visualization (uses Visualizer; some devices require RECORD_AUDIO permission)
    var eqVizEnabled by rememberSaveable { mutableStateOf(loadEqVisEnabled(context)) }
    // Remember that user has previously granted permission (still verify actual permission each run)
    var eqVizPermissionRemembered by rememberSaveable { mutableStateOf(loadEqVisPermissionGranted(context)) }
    var keepScreenOnDuringPlayback by rememberSaveable { mutableStateOf(loadKeepScreenOnDuringPlayback(context)) }

    // Do not cache this with remember{} — permission can change outside the app.
    val hasRecordAudioPermission =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    var recordAudioGranted by rememberSaveable { mutableStateOf(hasRecordAudioPermission) }

    val recordAudioPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        recordAudioGranted = granted
        saveEqVisPermissionGranted(context, granted)
        eqVizPermissionRemembered = granted
        if (granted) {
            eqVizEnabled = true
            saveEqVisEnabled(context, true)
        } else {
            eqVizEnabled = false
            saveEqVisEnabled(context, false)
        }
    }

    var showVizPermissionDialog by rememberSaveable { mutableStateOf(false) }

    DisposableEffect(keepScreenOnDuringPlayback, isPlaying, context) {
        val activity = context as? ComponentActivity
        val shouldKeepScreenOn = keepScreenOnDuringPlayback && isPlaying
        if (activity != null) {
            if (shouldKeepScreenOn) {
                activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            } else {
                activity.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
        onDispose {
            if (activity != null && !shouldKeepScreenOn) {
                activity.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
    }

    // Hardware back on Main screen:
    // 1) if EQ panel is open -> close EQ
    // 2) else if Volume panel is open -> close Volume
    // 3) else -> normal back (exit app)
    
    if (showVizPermissionDialog) {
        AlertDialog(
            onDismissRequest = {
                showVizPermissionDialog = false
                eqVizEnabled = false
                saveEqVisEnabled(context, false)
            },
            title = { Text("Enable visualization") },
            text = {
                Text("Spectrum visualization uses the device audio visualizer. Some devices require microphone permission to access audio data.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showVizPermissionDialog = false
                        recordAudioPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                ) { Text("Allow") }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showVizPermissionDialog = false
                        eqVizEnabled = false
                        saveEqVisEnabled(context, false)
                    }
                ) { Text("Cancel") }
            }
        )
    }

    BackHandler(enabled = showVolume) {
        showVolume = false
    }


    var trackTitle by rememberSaveable { mutableStateOf("") }
    var lockTitle by rememberSaveable { mutableStateOf(false) }

    fun normalizeTitle(raw: String): String {
        // Avoid title "flapping" between ICY metadata and /7.html polling.
        // Sources may differ in dashes, NBSP, repeated spaces, or include control chars.
        return raw
            .replace("\u0000", "")
            .replace(Regex("[\\u0000-\\u001F]"), "")
            .replace('\u00A0', ' ')
            .trim()
            .replace("—", "-")
            .replace("–", "-")
            .replace(Regex("\\s+"), " ")
    }

    fun isLiveStreamUri(uri: String): Boolean {
        // Live stream endpoints (HQ/LQ)
        return uri.contains("91.200.41.23:8000") || uri.contains("91.200.41.23:8002")
    }

    fun buildDisplayTitle(item: MediaItem?): String {
        if (item == null) return ""
        val md = item.mediaMetadata
        val artist = md.artist?.toString().orEmpty().trim()
        val titleRaw = md.title?.toString().orEmpty().trim()
        val title = titleRaw.replace(Regex("\\.mp3$", RegexOption.IGNORE_CASE), "")
        return when {
            artist.isNotBlank() && title.isNotBlank() -> "$artist - $title"
            title.isNotBlank() -> title
            artist.isNotBlank() -> artist
            else -> ""
        }
    }

    fun isPodcastItem(mediaItem: MediaItem?): Boolean {
        val uri = mediaItem?.localConfiguration?.uri?.toString().orEmpty()
        return uri.contains("/mp3_lradio/main/podcast/", ignoreCase = true)
    }

    var nowPlayingEtag by remember { mutableStateOf<String?>(null) }
    var nowPlayingLastModified by remember { mutableStateOf<Long?>(null) }

    var lastIcyTitle by remember { mutableStateOf<String?>(null) }
    var lastIcyUpdateMs by remember { mutableStateOf(0L) }
    var lastIcyReceivedMs by remember { mutableStateOf(0L) }


    LaunchedEffect(isPlaying, selected.url, controller, current) {
        val shouldTrackLiveMeta = isPlaying || current == Screen.Main
        if (!shouldTrackLiveMeta) return@LaunchedEffect
        // Обновляем название/обложку live-трека во время проигрывания,
        // а также когда пользователь находится на главной странице даже без активного playback.
        while (isActive && (isPlaying || current == Screen.Main)) {
            // When a non-live track (TOP40/podcast) is playing, we lock the title.
            // In that mode, DO NOT poll radio metadata and do not overwrite UI marquee.
            if (lockTitle) {
                delay(1_000)
                continue
            }

            val currentUri = controller
                ?.currentMediaItem
                ?.localConfiguration
                ?.uri
                ?.toString()
                .orEmpty()

            // Если сейчас играет не live stream (например, трек/подкаст), не перетираем его заголовок.
            // Но когда playback вообще не активен и пользователь просто находится на Main,
            // currentUri может быть пустым — в этом режиме polling нужно сохранить.
            if (currentUri.isNotBlank() && !isLiveStreamUri(currentUri)) {
                delay(1_000)
                continue
            }

            // If ICY metadata is active, prefer it and avoid fighting updates from /7.html
            // (it can slightly differ in formatting and cause UI jitter).
            val nowMs = System.currentTimeMillis()
            if (lastIcyReceivedMs != 0L && (nowMs - lastIcyReceivedMs) < 20_000L) {
                delay(15_000)
                continue
            }

            val res = fetchNowPlayingShoutcast(nowPlayingEtag, nowPlayingLastModified, selected.url)
            if (res != null && res.title.isNotBlank()) {
                val normalized = normalizeTitle(res.title)
                val currentNorm = normalizeTitle(trackTitle)
                // Сохраняем заголовки для условных запросов (даже если трек отфильтрован)
                nowPlayingEtag = res.etag
                nowPlayingLastModified = res.lastModified

                // Обновляем UI только если сервер реально прислал другое название и оно прошло фильтр
                if (normalized != currentNorm && shouldShowTrackTitle(normalized)) {
                    trackTitle = sanitizeLiveStreamTitle(normalized)
                    // Обновляем текст в уведомлении/статус-баре (только для live stream)
                    context.sendBroadcast(Intent(RadioService.ACTION_UPDATE_TRACK).setPackage(context.packageName).apply {
                        putExtra(RadioService.EXTRA_TRACK_TITLE, trackTitle)
                    })
                }
            }
            // Сверяем текущий трек раз в 15 секунд (в унисон с обновлением "Last played").
            delay(15_000)
        }
    }

    fun playSelected() {
        val c = controller ?: return
        c.setMediaItem(MediaItem.fromUri(selected.url))
        c.prepare()
        c.playWhenReady = true
        c.play()
    }

    fun togglePlayPause() {
        val c = controller ?: return
        if (c.isPlaying) c.pause() else playSelected()
    }

    fun applyVolume(v: Float) {
        volume = v

        // Volume slider can fire dozens of updates per second while dragging.
        // ExoPlayer/Media3 forwards these as session updates, which may trigger frequent
        // media-notification updates on some OEM ROMs (e.g., Samsung OneUI), causing
        // 'Media noti enqueue rate ... Shedding' in system_server.
        volumeUpdateRunnable?.let { volumeUpdateHandler.removeCallbacks(it) }
        val run = Runnable {
            val c = controller ?: return@Runnable
            // Avoid redundant sets (still triggers events internally)
            if (abs(c.volume - v) > 0.001f) {
                c.volume = v
            }
        }
        volumeUpdateRunnable = run
        volumeUpdateHandler.postDelayed(run, 250L)
    }

    // Реактивно слушаем изменения isPlaying/volume (для иконки и эквалайзера)
    DisposableEffect(controller) {
        val c = controller ?: return@DisposableEffect onDispose { }
        isPlaying = c.isPlaying
        volume = c.volume

        // Used to ignore metadata-only MediaItem replacements (same URI) that Media3 can emit
        // when we update MediaMetadata for the live stream (lockscreen/notification artwork).
        var lastTransitionUri: String = ""

        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlayingNow: Boolean) {
                isPlaying = isPlayingNow
                // IMPORTANT:
                // isPlaying can briefly flip to false during buffering / seeking.
                // Do NOT clear the title here, otherwise UI will fall back to the default "Play HQ".
                // We clear the title only when playback becomes IDLE (see onPlaybackStateChanged).
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                // IMPORTANT:
                // Player can briefly enter STATE_IDLE during item switches (e.g., TOP40 -> live stream)
                // while we're about to prepare/play the next media item.
                // If we clear the title here, the marquee will blink to the default station label
                // and look like "Play HQ" jitter.
                //
                // We only fully reset the title/cache when playback is truly stopped AND there's no media item.
                if (playbackState == Player.STATE_IDLE) {
                    val hasItem = c.currentMediaItem != null
                    val willPlay = c.playWhenReady
                    if (!hasItem && !willPlay) {
                        trackTitle = ""
                        context.sendBroadcast(Intent(RadioService.ACTION_UPDATE_TRACK).setPackage(context.packageName).apply {
                            putExtra(RadioService.EXTRA_TRACK_TITLE, "")
                        })
                        nowPlayingEtag = null
                        nowPlayingLastModified = null
                        lockTitle = false
                    }
                }
            }

            
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                val title = mediaItem?.mediaMetadata?.title?.toString().orEmpty()
                val isPodcast = isPodcastItem(mediaItem)

                val uri = mediaItem?.localConfiguration?.uri?.toString().orEmpty()
                val isLive = isLiveStreamUri(uri)

                // If Media3 replaces the current MediaItem with the SAME URI (to update metadata),
                // some OEM ROMs dispatch onMediaItemTransition(REASON_PLAYLIST_CHANGED).
                // Ignoring this prevents a feedback loop (transition -> broadcast -> service metadata update -> transition...).
                if (uri.isNotBlank() && uri == lastTransitionUri &&
                    reason == Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED
                ) {
                    return
                }
                lastTransitionUri = uri

                val display = buildDisplayTitle(mediaItem)

                // Lock title while podcast episode is selected, so stream ICY metadata won't override it.
                // Also lock while any non-live track is playing (e.g., TOP40 mp3), so radio polling won't override.
                lockTitle = (isPodcast && title.isNotBlank()) || (!isLive && display.isNotBlank())

                // For non-live items (TOP40/podcast) we "lock" the title and broadcast it.
                // For live streams the title should come from ICY or /currentsong polling instead.
                if (!isLive && display.isNotBlank()) {
                    trackTitle = display
                    context.sendBroadcast(Intent(RadioService.ACTION_UPDATE_TRACK).setPackage(context.packageName).apply {
                        putExtra(RadioService.EXTRA_TRACK_TITLE, trackTitle)
                    })
                }
            }

override fun onMetadata(metadata: Metadata) {
                if (lockTitle) return

                // ICY metadata (Icecast/Shoutcast): берём название трека
                for (i in 0 until metadata.length()) {
                    val entry = metadata[i]
                    if (entry is IcyInfo) {
                        val title = normalizeTitle(entry.title ?: "")
                        if (title.isBlank()) continue

                        // Update UI from ICY only for live streams; avoid spamming recomposition with identical titles.
                        val currentUri = c.currentMediaItem?.localConfiguration?.uri?.toString().orEmpty()
                        if (!isLiveStreamUri(currentUri)) continue

                        val nowMs = System.currentTimeMillis()
                        lastIcyReceivedMs = nowMs
                        val shouldUpdate =
                            normalizeTitle(trackTitle) != title &&
                            shouldShowTrackTitle(title) &&
                            (title != lastIcyTitle || (nowMs - lastIcyUpdateMs) > 3_000)

                        if (shouldUpdate) {
                            lastIcyTitle = title
                            lastIcyUpdateMs = nowMs
                            trackTitle = sanitizeLiveStreamTitle(title)
                            // Keep notification / status bar in sync for live-stream titles
                            context.sendBroadcast(Intent(RadioService.ACTION_UPDATE_TRACK).setPackage(context.packageName).apply {
                                putExtra(RadioService.EXTRA_TRACK_TITLE, trackTitle)
                            })
                        }
                    }
                }
            }
        }
        c.addListener(listener)
        onDispose { c.removeListener(listener) }
    }

    val weatherInfo = rememberWeatherInfo()
    CompositionLocalProvider(LocalWeatherInfo provides weatherInfo) {
    Box(Modifier.fillMaxSize()) {
    AppScaffold(current = current, userSession = userSession, onNavigate = {
        if (it == Screen.Main) mainRefreshToken++
        if (it == Screen.Admin) adminBackTarget = Screen.Main
        current = it
    }) {
        // ✅ Плеер всегда видим сверху на всех экранах
        Column(
            Modifier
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
            TopPlayerBar(
                isPlaying = isPlaying,
                trackTitle = trackTitle,
                streams = streams,
                playlists = userPlaylists,
                selectedStream = selected,
                selectedPlaylistName = selectedPlaylistName,
                onSelectStream = {
                    playbackKindName = PlaybackKind.Stream.name
                    // Avoid showing stale playlist titles in the dropdown label
                    trackTitle = ""
                    selectedUrl = it.url
                    // Requirement: selecting a stream should start playing immediately.
                    playSelected()
                    // If user is not on the Main screen, go there while continuing playback.
                    if (current != Screen.Main) current = Screen.Main
                },
                onSelectPlaylist = { pl ->
                    playbackKindName = PlaybackKind.Playlist.name
                    // Avoid showing stale live stream track title when user switches to playlists
                    trackTitle = ""
                    // Stop current playback ASAP so we don't keep hearing the previous playlist/stream
                    // while the new playlist screen loads and rebuilds the queue.
                    controller?.pause()
                    selectedPlaylistId = pl.id
                    selectedPlaylistName = pl.name
                    // Requirement: selecting a playlist navigates directly into that playlist screen
                    // (not the root list). Autoplay on selection.
                    requestedPlaylistId = pl.id
                    requestedPlaylistAutoPlay = true
                    current = Screen.MyPlaylist
                },
                onPlayPause = {
                    val c = controller
                    if (c != null) {
                        if (c.isPlaying) {
                            c.pause()
                            return@TopPlayerBar
                        }
                        // Not playing: for playlists we resume current queue if present.
                        if (playbackKind == PlaybackKind.Playlist && c.mediaItemCount > 0) {
                            c.playWhenReady = true
                            c.play()
                            return@TopPlayerBar
                        }
                    }
                    // Nothing is playing (or queue is empty): start the selected source.
                    if (playbackKind == PlaybackKind.Stream) {
                        togglePlayPause()
                    } else {
                        requestedPlaylistId = selectedPlaylistId
                        requestedPlaylistAutoPlay = true
                        current = Screen.MyPlaylist
                    }
                },
                onToggleVolume = { showVolume = !showVolume },
                modifier = Modifier.height(if (LocalConfiguration.current.screenWidthDp >= 600) 46.dp else 54.dp),
                panelVisible = showVolume,
                volume = volume,
                onVolumeChange = { applyVolume(it) }
            )
            VolumePanel(
                visible = showVolume,
                volume = volume,
                onVolumeChange = { applyVolume(it) },
                controller = controller,
eqEnabled = eqEnabled,
                eqVizEnabled = eqVizEnabled,
                recordAudioGranted = recordAudioGranted,
                onEqVizToggle = { enabled ->
                    if (enabled) {
                        if (recordAudioGranted) {
                            eqVizEnabled = true
                            saveEqVisEnabled(context, true)
                        } else {
                            // Ask only when user explicitly enables visualization
                            showVizPermissionDialog = true
                        }
                    } else {
                        eqVizEnabled = false
                        saveEqVisEnabled(context, false)
                    }
                },
                onEqEnabledChange = { enabled ->
                    eqEnabled = enabled
                    saveEqEnabled(context, enabled)
                    sendEqEnabledToService(controller, enabled)
                },
                eqLevelsMb = eqLevelsMb,
                onEqReset = {
                    val reset = IntArray(eqLevelsMb.size) { 0 }
                    eqLevelsMb = reset
                    saveEqLevelsMb(context, reset)
                    sendEqToService(controller, reset)
                },
                onEqLevelChange = { bandIndex, levelMb ->
                    val updated = eqLevelsMb.copyOf()
                    if (bandIndex in 0 until updated.size) updated[bandIndex] = levelMb.coerceIn(-1500, 1500)
                    eqLevelsMb = updated
                    saveEqLevelsMb(context, updated)
                    sendEqToService(controller, updated)
                }
            )

            Spacer(Modifier.height(if (LocalConfiguration.current.screenWidthDp >= 600) 8.dp else 12.dp))

            Box(Modifier.fillMaxSize()) {
                // Site-like page backdrop (soft gradient blobs + seasonal particles): drawn BEHIND
                // the screen content, so it never covers cards/text/artwork.
                AmbientBackdrop(Modifier.matchParentSize())
                when (current) {
                    Screen.Main -> MainScreen(
                        trackTitle = trackTitle,
                        refreshToken = mainRefreshToken,
                        onPullToRefreshMain = {
                            val res = fetchNowPlayingShoutcast(nowPlayingEtag, nowPlayingLastModified, selected.url)
                            if (res != null) {
                                nowPlayingEtag = res.etag
                                nowPlayingLastModified = res.lastModified

                                val normalized = sanitizeLiveStreamTitle(res.title)
                                if (normalized.isNotBlank()) {
                                    trackTitle = normalized
                                    context.sendBroadcast(Intent(RadioService.ACTION_UPDATE_TRACK).setPackage(context.packageName).apply {
                                        putExtra(RadioService.EXTRA_TRACK_TITLE, trackTitle)
                                    })
                                }
                            }
                        },
                        onSelectMixShow = { model ->
                        selectedMixShow = model
                        current = Screen.MixShowDetails
                    },
                        onOpenTrack = { name ->
                            trackBackTarget = Screen.Main
                            selectedTrackName = name
                            current = Screen.TrackPage
                        },
                        onOpenBattle = { current = Screen.Battle }
                    )
                    Screen.MixShows -> MixShowsScreen(onSelect = { model ->
                        selectedMixShow = model
                        current = Screen.MixShowDetails
                    })
                    Screen.MixShowDetails -> {
                        val model = selectedMixShow
                        if (model == null) {
                            // if opened directly without selection
                            MixShowsScreen(onSelect = { m -> selectedMixShow = m; current = Screen.MixShowDetails })
                        } else {
                            MixShowDetailsScreen(
                                model = model,
                                controller = controller,
                                onBack = { current = Screen.MixShows },
                            )
                        }
                    }
                    Screen.EpisodePlayer -> {
                        val m = selectedEpisode
                        if (m == null) {
                            current = Screen.MixShowDetails
                        } else {
                            EpisodePlayerScreen(model = m, controller = controller, onBack = { current = episodeBackTarget })
                        }
                    }
                    Screen.Podcast -> PodcastScreen(
                        onEpisodeSelected = { epModel ->
                            episodeBackTarget = Screen.Podcast
                            selectedEpisode = epModel
                            current = Screen.EpisodePlayer
                        }
                    )
                    Screen.Registration -> RegistrationScreen(
                        onPrivacyPolicy = { current = Screen.PrivacyPolicy },
                        session = userSession,
                        onSessionChanged = {
                            userSession = it
                            if (it != null) lastRegisteredUsername = null
                        },
                        prefillUsername = lastRegisteredUsername,
                        onRegisterUser = { current = Screen.RegisterUser },
                        onEditUser = { current = Screen.EditUser },
                        onStats = { adminBackTarget = current; current = Screen.Stats },
                        onListeners = { adminBackTarget = current; current = Screen.Listeners },
                        onAdmin = { adminBackTarget = current; current = Screen.Admin },
                        keepScreenOnDuringPlayback = keepScreenOnDuringPlayback,
                        onKeepScreenOnDuringPlaybackChange = { enabled ->
                            keepScreenOnDuringPlayback = enabled
                            saveKeepScreenOnDuringPlayback(context, enabled)
                        },
                    )
                    Screen.RegisterUser -> RegisterUserScreen(
                        initialUsername = lastRegisteredUsername,
                        onBackToSignIn = { registeredUsername ->
                            if (!registeredUsername.isNullOrBlank()) {
                                lastRegisteredUsername = registeredUsername
                            }
                            current = Screen.Registration
                        }
                    )

Screen.EditUser -> {
    val s = userSession
    if (s == null) {
        current = Screen.Registration
    } else {
        EditUserScreen(
            session = s,
            onDone = { updated ->
                userSession = updated
                current = Screen.Registration
            },
            onCancel = { current = Screen.Registration },
            onSignedOut = {
                userSession = null
                lastRegisteredUsername = null
                current = Screen.Main
            }
        )
    }
}
Screen.Stats -> {
    val s = userSession
    if (s == null) {
        current = Screen.Registration
    } else if (s.accountType != 1) {
        current = Screen.Main
    } else {
        StatsScreen(onBack = { current = adminBackTarget })
    }
}

Screen.Listeners -> {
    val s = userSession
    if (s == null) {
        current = Screen.Registration
    } else if (s.accountType != 1) {
        current = Screen.Main
    } else {
        ListenersScreen(onBack = { current = adminBackTarget })
    }
}
Screen.Admin -> {
    val s = userSession
    if (s == null) {
        current = Screen.Registration
    } else if (s.accountType != 1) {
        current = Screen.Main
    } else {
        AdminScreen(
            onBack = { current = adminBackTarget },
            onOpenStats = { adminBackTarget = Screen.Admin; current = Screen.Stats },
            onOpenListeners = { adminBackTarget = Screen.Admin; current = Screen.Listeners },
            currentUsername = userSession?.username
        )
    }
}
Screen.Top40 -> Top40Screen(controller)

Screen.MyPlaylist ->
 {
                        val s = userSession
                        if (s == null) {
                            current = Screen.Registration
                        } else {
                            MyPlaylistScreen(
                                controller = controller,
                                initialPlaylistId = requestedPlaylistId,
                                autoPlayOnOpen = requestedPlaylistAutoPlay,
                                onRequestConsumed = {
                                    requestedPlaylistId = null
                                    requestedPlaylistAutoPlay = false
                                }
                            )
                        }
                    }
                    Screen.Battle -> BattleScreen(
                        controller = controller,
                        onBack = { current = Screen.Main }
                    )
                    Screen.TrackSearch -> TrackSearchScreen(
                        onOpenTrack = { name ->
                            trackBackTarget = Screen.TrackSearch
                            selectedTrackName = name
                            current = Screen.TrackPage
                        },
                        onBack = { current = Screen.Main }
                    )
                    Screen.TrackPage -> {
                        val tn = selectedTrackName
                        if (tn.isNullOrBlank()) {
                            current = Screen.TrackSearch
                        } else {
                            TrackPageScreen(
                                trackName = tn,
                                controller = controller,
                                onBack = { current = trackBackTarget },
                                onOpenTrack = { name ->
                                    trackBackTarget = Screen.TrackPage
                                    selectedTrackName = name
                                    current = Screen.TrackPage
                                }
                            )
                        }
                    }
                    Screen.GuestDj -> GuestDjScreen(onBack = { current = Screen.Main })
                    Screen.Orders -> OrdersScreen()
                    Screen.Chat -> ChatScreen(onGoToSignIn = { current = Screen.Registration })
					Screen.About -> AboutScreen(
    onPrivacyPolicy = { current = Screen.PrivacyPolicy },
    session = userSession
)
                    Screen.PrivacyPolicy -> PrivacyPolicyScreen(onBack = { current = Screen.Registration })
                }
            }
        }
    }
        SplashHost()
    }
    }
}


private const val EQ_PREFS = "eq_prefs"
private const val EQ_LEVELS = "eq_levels_mb"
private const val EQ_ENABLED = "eq_enabled"
private const val EQ_VIS_ENABLED = "eq_vis_enabled"
private const val EQ_VIS_PERM_GRANTED = "eq_vis_perm_granted"
private const val KEEP_SCREEN_ON_DURING_PLAYBACK = "keep_screen_on_during_playback"
private const val ACTION_SET_EQ = "lradio.eq.SET"
private const val ACTION_SET_EQ_ENABLED = "lradio.eq.ENABLED"
private const val EXTRA_EQ_LEVELS = "levels"
private const val EXTRA_EQ_ENABLED = "enabled"

private fun loadEqLevelsMb(context: Context): IntArray {
    val p = context.getSharedPreferences(EQ_PREFS, Context.MODE_PRIVATE)
    val raw = p.getString(EQ_LEVELS, null)
    val arr = IntArray(10) { 0 }
    if (!raw.isNullOrBlank()) {
        val parts = raw.split(",")
        for (i in 0 until minOf(10, parts.size)) {
            arr[i] = parts[i].toIntOrNull() ?: 0
        }
    }
    return arr
}

private fun saveEqLevelsMb(context: Context, levels: IntArray) {
    val p = context.getSharedPreferences(EQ_PREFS, Context.MODE_PRIVATE)
    p.edit().putString(EQ_LEVELS, levels.take(10).joinToString(",")).apply()
}

private fun loadEqEnabled(context: Context): Boolean {
    val p = context.getSharedPreferences(EQ_PREFS, Context.MODE_PRIVATE)
    return p.getBoolean(EQ_ENABLED, true)
}

private fun saveEqEnabled(context: Context, enabled: Boolean) {
    val p = context.getSharedPreferences(EQ_PREFS, Context.MODE_PRIVATE)
    p.edit().putBoolean(EQ_ENABLED, enabled).apply()

}

private fun loadEqVisEnabled(context: Context): Boolean {
    val p = context.getSharedPreferences(EQ_PREFS, Context.MODE_PRIVATE)
    return p.getBoolean(EQ_VIS_ENABLED, false)
}

private fun saveEqVisEnabled(context: Context, enabled: Boolean) {
    val p = context.getSharedPreferences(EQ_PREFS, Context.MODE_PRIVATE)
    p.edit().putBoolean(EQ_VIS_ENABLED, enabled).apply()
}

private fun loadEqVisPermissionGranted(context: Context): Boolean {
    val p = context.getSharedPreferences(EQ_PREFS, Context.MODE_PRIVATE)
    return p.getBoolean(EQ_VIS_PERM_GRANTED, false)
}

private fun saveEqVisPermissionGranted(context: Context, granted: Boolean) {
    val p = context.getSharedPreferences(EQ_PREFS, Context.MODE_PRIVATE)
    p.edit().putBoolean(EQ_VIS_PERM_GRANTED, granted).apply()
}


private fun loadKeepScreenOnDuringPlayback(context: Context): Boolean {
    val p = context.getSharedPreferences(EQ_PREFS, Context.MODE_PRIVATE)
    return p.getBoolean(KEEP_SCREEN_ON_DURING_PLAYBACK, false)
}

private fun saveKeepScreenOnDuringPlayback(context: Context, enabled: Boolean) {
    val p = context.getSharedPreferences(EQ_PREFS, Context.MODE_PRIVATE)
    p.edit().putBoolean(KEEP_SCREEN_ON_DURING_PLAYBACK, enabled).apply()
}

private fun sendEqToService(controller: MediaController?, levels: IntArray) {
    if (controller == null) return
    val b = Bundle().apply { putIntArray(EXTRA_EQ_LEVELS, levels.take(10).toIntArray()) }
    controller.sendCustomCommand(SessionCommand(ACTION_SET_EQ, Bundle.EMPTY), b)
}

private fun sendEqEnabledToService(controller: MediaController?, enabled: Boolean) {
    if (controller == null) return
    val b = Bundle().apply { putBoolean(EXTRA_EQ_ENABLED, enabled) }
    controller.sendCustomCommand(SessionCommand(ACTION_SET_EQ_ENABLED, Bundle.EMPTY), b)
}
@Composable
private fun VolumePanel(
    visible: Boolean,
    volume: Float,
    onVolumeChange: (Float) -> Unit,
    controller: MediaController?,
    eqEnabled: Boolean,
    eqVizEnabled: Boolean,
    recordAudioGranted: Boolean,
    onEqVizToggle: (Boolean) -> Unit,
    onEqEnabledChange: (Boolean) -> Unit,
    eqLevelsMb: IntArray,
    onEqReset: () -> Unit,
    onEqLevelChange: (bandIndex: Int, levelMb: Int) -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut()
    ) {
        val conf = LocalConfiguration.current
        val isLandscape = conf.screenWidthDp > conf.screenHeightDp
        val maxPanelHeight = ((conf.screenHeightDp * if (isLandscape) 0.92f else 0.78f)).dp

        Surface(
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.10f),
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .heightIn(max = maxPanelHeight)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 8.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                // Volume
                Box(Modifier.fillMaxWidth()) {
                    Slider(
                        value = volume.coerceIn(0f, 1f),
                        onValueChange = onVolumeChange,
                        valueRange = 0f..1f,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp)
                    )
                    Text(
                        text = "Volume",
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = MaterialTheme.typography.labelSmall.fontSize * 0.7f
                        ),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .offset(x = 6.dp, y = (-2).dp)
                    )
                }
                Spacer(Modifier.height(6.dp))

                // Equalizer section (shown immediately when the volume dropdown opens)
                run {

                    // Spectrum and EQ overlay (sliders above visualization)
                    val labels = listOf("31", "62", "125", "250", "500", "1k", "2k", "4k", "8k", "16k")
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = if (isLandscape) 0.dp else 6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(if (isLandscape) 96.dp else 170.dp)
                        ) {
                            if (eqVizEnabled && recordAudioGranted) {
                                EqSpectrumView(
                                modifier = Modifier.matchParentSize(),
                                controller = controller,
                                bandFrequenciesHz = listOf(31, 62, 125, 250, 500, 1000, 2000, 4000, 8000, 16000),
                                eqLevelsMb = eqLevelsMb.toList(),
                                eqEnabled = eqEnabled,
                                visualizationEnabled = eqVizEnabled,
                                permissionGranted = recordAudioGranted
                            )
                            }
                            
EqualizerGraph(
                                modifier = Modifier.matchParentSize(),
                                enabled = eqEnabled,
                                levelsMb = eqLevelsMb,
                                labels = labels,
                                onLevelChange = onEqLevelChange
                            ,
                                showLabels = false
                            )
                        }


                        // Frequency labels (separate from the slider/visualization box so spectrum aligns to sliders)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            labels.forEach { t ->
                                Text(
                                    text = t,
                                    color = Color.White.copy(alpha = 0.92f),
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.weight(1f),
                                    textAlign = TextAlign.Center
                                )
                            }
                        }

                        Spacer(Modifier.height(if (isLandscape) 4.dp else 6.dp))

                        // Bottom controls: EQ label + Reset + On/Off switch
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "EQ",
                                color = Color.White,
                                style = MaterialTheme.typography.labelMedium
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Viz",
                                color = Color.White,
                                style = MaterialTheme.typography.labelSmall
                            )
                            Switch(
                                checked = eqVizEnabled,
                                onCheckedChange = { enabled ->
                                    // Permission request / persistence is handled by the parent.
                                    onEqVizToggle(enabled)
                                },
                                modifier = Modifier.graphicsLayer(scaleX = 0.65f, scaleY = 0.65f)
                            )
                            Spacer(Modifier.weight(1f))
                            TextButton(
                                onClick = onEqReset,
                                modifier = Modifier.height(28.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
                            ) {
                                Text(
                                    text = "Reset",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White
                                )
                            }
                            Switch(
                                checked = eqEnabled,
                                onCheckedChange = { onEqEnabledChange(it) },
                                modifier = Modifier.graphicsLayer(scaleX = 0.75f, scaleY = 0.75f)
                            )
                        }
                    }
                }
            }
        }
    }
}


@Composable
private fun EqualizerGraph(
    modifier: Modifier = Modifier,
    enabled: Boolean,
    levelsMb: IntArray,
    labels: List<String>,
    onLevelChange: (bandIndex: Int, levelMb: Int) -> Unit
,
    showLabels: Boolean = true
) {
    // Range matches service expectations (-1500..1500 mB)
    val minMb = -1500
    val maxMb = 1500
    val rangeMb = (maxMb - minMb).toFloat()

    var sizePx by remember { mutableStateOf(IntSize(1, 1)) }
    var activeBand by remember { mutableStateOf<Int?>(null) }

    // UI-levels as Float for smooth dragging (we still send Int mB to the service)
    var isDragging by remember { mutableStateOf(false) }
    val nBands = labels.size

    var uiLevels by remember(levelsMb.contentHashCode(), nBands) {
        mutableStateOf(FloatArray(nBands) { i -> (levelsMb.getOrNull(i) ?: 0).toFloat() })
    }
    LaunchedEffect(levelsMb.contentHashCode(), enabled) {
        // When not interacting, keep UI in sync with external state
        if (!isDragging) {
            uiLevels = FloatArray(nBands) { i -> (levelsMb.getOrNull(i) ?: 0).toFloat() }
        }
    }

    val alpha = if (enabled) 1f else 0.45f

    val hitRadiusPx = with(LocalDensity.current) { 34.dp.toPx() }
    val smoothFactor = 0.35f

    Column(modifier = modifier) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (LocalConfiguration.current.screenWidthDp > LocalConfiguration.current.screenHeightDp) 96.dp else 170.dp)
                .clipToBounds()
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.12f))
                .onSizeChanged { sizePx = it }
                .pointerInput(enabled, sizePx) {
                    if (!enabled) return@pointerInput

                    fun xToBand(x: Float): Int {
                        val w = sizePx.width.toFloat().coerceAtLeast(1f)
                        val n = nBands
                        val step = w / (n - 1)
                        return (x / step).roundToInt().coerceIn(0, n - 1)
                    }

                    fun yToLevelMbFloat(y: Float): Float {
                        val h = sizePx.height.toFloat().coerceAtLeast(1f)
                        val t = 1f - (y / h).coerceIn(0f, 1f)
                        return (minMb + t * rangeMb).coerceIn(minMb.toFloat(), maxMb.toFloat())
                    }

                    fun levelToY(levelMb: Float): Float {
                        val h = sizePx.height.toFloat().coerceAtLeast(1f)
                        val t = ((levelMb - minMb).toFloat() / rangeMb).coerceIn(0f, 1f)
                        return h * (1f - t)
                    }

                    fun pointForBand(band: Int): Offset {
                        val w = sizePx.width.toFloat().coerceAtLeast(1f)
                        val n = nBands
                        val step = w / (n - 1)
                        val lvl = (uiLevels.getOrNull(band) ?: 0f).coerceIn(minMb.toFloat(), maxMb.toFloat())
                        return Offset(x = step * band, y = levelToY(lvl))
                    }

                    fun nearestBand(x: Float, y: Float): Int? {
                        var best: Int? = null
                        var bestD2 = Float.MAX_VALUE
                        for (i in 0 until nBands) {
                            val p = pointForBand(i)
                            val dx = p.x - x
                            val dy = p.y - y
                            val d2 = dx * dx + dy * dy
                            if (d2 < bestD2) {
                                bestD2 = d2
                                best = i
                            }
                        }
                        return if (best != null && bestD2 <= hitRadiusPx * hitRadiusPx) best else null
                    }

                    detectDragGestures(
                        onDragStart = { start ->
                            isDragging = true

                            // Prefer grabbing the nearest point (large hit area),
                            // otherwise fall back to the nearest band by X.
                            activeBand = nearestBand(start.x, start.y) ?: xToBand(start.x)

                            activeBand?.let { band ->
                                val target = yToLevelMbFloat(start.y)
                                val current = uiLevels[band]
                                val smoothed = current + (target - current) * smoothFactor
                                uiLevels[band] = smoothed
                                onLevelChange(band, smoothed.roundToInt())
                            }
                        },
                        onDragEnd = {
                            activeBand = null
                            isDragging = false
                        },
                        onDragCancel = {
                            activeBand = null
                            isDragging = false
                        }
                    ) { change, _ ->
                        change.consume()

                        val band = activeBand ?: (nearestBand(change.position.x, change.position.y) ?: xToBand(change.position.x))
                        activeBand = band

                        val target = yToLevelMbFloat(change.position.y)
                        val current = uiLevels[band]
                        val smoothed = current + (target - current) * smoothFactor
                        uiLevels[band] = smoothed

                        onLevelChange(band, smoothed.roundToInt())
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val n = nBands
                val stepX = w / (n - 1)

                fun levelToY(levelMb: Float): Float {
                    val t = ((levelMb - minMb).toFloat() / rangeMb).coerceIn(0f, 1f)
                    return h * (1f - t)
                }

                // Subtle grid
                val gridColor = Color.White.copy(alpha = 0.10f * alpha)
                val zeroColor = Color.White.copy(alpha = 0.22f * alpha)
                val zeroY = levelToY(0f)

                // Horizontal grid lines
                for (k in 1..3) {
                    val y = h * (k / 4f)
                    drawLine(gridColor, start = Offset(0f, y), end = Offset(w, y), strokeWidth = 1f)
                }
                // Zero line
                drawLine(zeroColor, start = Offset(0f, zeroY), end = Offset(w, zeroY), strokeWidth = 2f)

                // Build points (use float UI levels for smooth dragging)
                val points = (0 until n).map { i ->
                    val lvl = (uiLevels.getOrNull(i) ?: 0f).coerceIn(minMb.toFloat(), maxMb.toFloat())
                    Offset(x = stepX * i, y = levelToY(lvl))
                }

                // Vertical band lines from bottom
                points.forEach { p ->
                    drawLine(
                        color = Color.White.copy(alpha = 0.18f * alpha),
                        start = Offset(p.x, h),
                        end = p,
                        strokeWidth = 3f
                    )
                }

                // Polyline
                val path = Path().apply {
                    if (points.isNotEmpty()) {
                        moveTo(points[0].x, points[0].y)
                        for (i in 1 until points.size) {
                            lineTo(points[i].x, points[i].y)
                        }
                    }
                }
                drawPath(
                    path = path,
                    color = Color.White.copy(alpha = 0.75f * alpha),
                    style = Stroke(width = 3.5f)
                )

                // Points (white dots only — no black rings, they looked like dark blobs on some GPUs)
                val r = 8f
                points.forEachIndexed { i, p ->
                    val isActive = activeBand == i
                    val a = if (isActive) 1f else 0.9f
                    if (isActive) {
                        drawCircle(
                            color = Color(0xFFF97519).copy(alpha = 0.35f * alpha),
                            radius = r + 6f,
                            center = p
                        )
                    }
                    drawCircle(
                        color = Color.White.copy(alpha = a * alpha),
                        radius = r,
                        center = p
                    )
                }
            }
        }
        if (showLabels) {

        Spacer(Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            for (i in 0 until nBands) {
                Text(
                    text = labels.getOrNull(i) ?: "",
                    color = Color.White.copy(alpha = 0.90f * alpha),
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
        }
}




@Composable
fun EqSpectrumView(
    modifier: Modifier = Modifier,
    controller: MediaController?,
    bandFrequenciesHz: List<Int>,
    eqLevelsMb: List<Int>,
    eqEnabled: Boolean,
    visualizationEnabled: Boolean,
    permissionGranted: Boolean
) {

    if (!visualizationEnabled || !permissionGranted) {
        // Visualization is disabled or permission is not granted: render nothing and avoid using Visualizer.
        return
    }


    // Ask service for the real audio session id so Visualizer reflects the post-EQ signal.
    // Falls back to 0 (global mix) if unavailable.
    val ACTION_GET_AUDIO_SESSION = "lradio.eq.GET_AUDIO_SESSION"
    val EXTRA_AUDIO_SESSION_ID = "audio_session_id"

    var sessionId by remember { mutableStateOf(0) }

    fun requestSessionId() {
        val c = controller ?: return
        try {
            val future = c.sendCustomCommand(SessionCommand(ACTION_GET_AUDIO_SESSION, Bundle.EMPTY), Bundle.EMPTY)
            Futures.addCallback(
                future,
                object : FutureCallback<SessionResult> {
                    override fun onSuccess(result: SessionResult?) {
                        val sid = result?.extras?.getInt(EXTRA_AUDIO_SESSION_ID, 0) ?: 0
                        if (sid != 0) sessionId = sid
                    }

                    override fun onFailure(t: Throwable) = Unit
                },
                MoreExecutors.directExecutor()
            )
        } catch (_: Throwable) { }
    }

    LaunchedEffect(controller) { requestSessionId() }

    // Keep smoothed spectrum samples [0..1]
    val samplesCount = 64
    var spectrum by remember { mutableStateOf(FloatArray(samplesCount) { 0f }) }
    // Precompute EQ gain curve (in dB) to apply to spectrum so it reflects post-EQ output
    val bandLogHz = remember(bandFrequenciesHz) {
        bandFrequenciesHz.map { kotlin.math.ln(it.toFloat().coerceAtLeast(1f)) }.toFloatArray()
    }
    val bandGainDb = remember(eqLevelsMb) {
        // levels are stored as millibels (mB). Convert to dB.
        eqLevelsMb.map { it.toFloat() / 100f }.toFloatArray()
    }
    
    fun normalizeSpectrumValue(raw: Float, freqHz: Float): Float {
        // 1) log-frequency weighting (reduce bass dominance)
        val logFreq = kotlin.math.ln(freqHz.coerceAtLeast(20f))
        val normFreq = (logFreq - kotlin.math.ln(20f)) / (kotlin.math.ln(20000f) - kotlin.math.ln(20f))
        val freqWeight = 0.6f + 0.4f * normFreq   // lows ~0.6, highs ~1.0

        // 2) dynamic compression (sqrt) to lift highs visually
        val compressed = kotlin.math.sqrt(raw.coerceIn(0f, 1f))

        // 3) final normalized value
        return (compressed * freqWeight).coerceIn(0f, 1f)
    }
fun gainDbFor(freqHz: Float): Float {
        if (!eqEnabled) return 0f
        if (bandLogHz.isEmpty() || bandGainDb.isEmpty()) return 0f
        val lf = kotlin.math.ln(freqHz.coerceAtLeast(1f))
        // Clamp to band edges
        if (lf <= bandLogHz.first()) return bandGainDb.first()
        if (lf >= bandLogHz.last()) return bandGainDb.last()
        // Find segment
        var i = 0
        while (i < bandLogHz.size - 1 && lf > bandLogHz[i + 1]) i++
        val l0 = bandLogHz[i]
        val l1 = bandLogHz[i + 1]
        val t = ((lf - l0) / (l1 - l0)).coerceIn(0f, 1f)
        val g0 = bandGainDb.getOrNull(i) ?: 0f
        val g1 = bandGainDb.getOrNull(i + 1) ?: g0
        return g0 + (g1 - g0) * t
    }


    // Track playback so we can re-request session id when playback (re)starts.
    DisposableEffect(controller) {
        if (controller == null) {
            onDispose { }
        } else {
            val listener = object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    if (isPlaying && sessionId == 0) requestSessionId()
                }

                override fun onAudioSessionIdChanged(audioSessionId: Int) {
                    // Some controllers do forward it; if so, prefer it.
                    if (audioSessionId != 0) sessionId = audioSessionId
                }
            }
            controller.addListener(listener)
            onDispose {
                try { controller.removeListener(listener) } catch (_: Throwable) {}
            }
        }
    }

    // Create/refresh Visualizer when sessionId changes
    DisposableEffect(sessionId, visualizationEnabled, permissionGranted) {
        var visualizer: Visualizer? = null
        if (permissionGranted) {
            visualizer = try {
                val sid = if (sessionId != 0) sessionId else 0
                Visualizer(sid).apply {
                    val range = Visualizer.getCaptureSizeRange()
                    captureSize = range[1]
                    // Normalized scaling reduces device-dependent bass dominance
                    try { scalingMode = Visualizer.SCALING_MODE_NORMALIZED } catch (_: Throwable) {}
                    try {
                        if (android.os.Build.VERSION.SDK_INT >= 31) {
                            measurementMode = Visualizer.MEASUREMENT_MODE_PEAK_RMS
                        }
                    } catch (_: Throwable) {}
                    setDataCaptureListener(
                        object : Visualizer.OnDataCaptureListener {
                            override fun onWaveFormDataCapture(
                                visualizer: Visualizer?,
                                waveform: ByteArray?,
                                samplingRate: Int
                            ) = Unit

                            override fun onFftDataCapture(
                                visualizer: Visualizer?,
                                fft: ByteArray?,
                                samplingRate: Int
                            ) {
                                try {
                                                                if (fft == null || fft.isEmpty()) return
                                                                val n = fft.size
                                                                val bins = n / 2

                                                                val assumedSampleRate = 44100f
                                                                val nyquist = assumedSampleRate / 2f

                                                                // Sample a log-frequency spectrum (20Hz..20kHz) for a smooth curve
                                                                val fMin = 20f
                                                                val fMax = 20000f
                                                                val out = FloatArray(samplesCount)

                                                                for (i in 0 until samplesCount) {
                                                                    val t = if (samplesCount == 1) 0f else i.toFloat() / (samplesCount - 1).toFloat()
                                                                    val freq = (fMin * ((fMax / fMin).toDouble().pow(t.toDouble())).toFloat()).coerceAtMost(nyquist)
                                                                    val targetBin = ((freq / nyquist) * (bins - 1)).toInt().coerceIn(1, bins - 1)

                                                                    var magSum = 0f
                                                                    var count = 0
                                                                    val window = 1
                                                                    for (b in (targetBin - window)..(targetBin + window)) {
                                                                        val bin = b.coerceIn(1, bins - 1)
                                                                        val idx = 2 * bin
                                                                        val re = fft[idx].toInt().toFloat()
                                                                        val im = fft[idx + 1].toInt().toFloat()
                                                                        val mag = kotlin.math.sqrt(re * re + im * im)
                                                                        magSum += mag
                                                                        count++
                                                                    }
                                                                    val mag = if (count > 0) magSum / count else 0f

                                                                    // Apply EQ as a linear gain so slider changes are visible in the spectrum
                                                                    val lin = (mag / 128f).coerceAtLeast(1e-5f)
                                                                    val gainDb = gainDbFor(freq).coerceIn(-15f, 15f)
                                                                    val gainLin = 10.0.pow((gainDb / 20f).toDouble()).toFloat()
                                                                    val linAdj = (lin * gainLin).coerceAtLeast(1e-5f)
                                                                    val db = 20f * kotlin.math.log10(linAdj)

                                                                    // Visual normalization:
                                                                    // - apply a gentle tilt so lows don't pin and highs aren't visually too low
                                                                    // - then map to 0..1 with a stable dynamic range
                                                                    val freqT = ((kotlin.math.ln(freq / fMin) / kotlin.math.ln(fMax / fMin))).coerceIn(0f, 1f)
                                                                    val tiltDb = lerp(-12f, +6f, freqT) // de-emphasize lows, emphasize highs
                                                                    val dbVis = (db + tiltDb).coerceIn(-120f, 0f)

                                                                    val floorDb = -72f
                                                                    val ceilDb = -8f
                                                                    val norm = ((dbVis - floorDb) / (ceilDb - floorDb)).coerceIn(0f, 1f)

                                                                    // Gamma to lift quiet highs a bit without letting bass dominate
                                                                    out[i] = norm.toDouble().pow(0.72).toFloat()
                                                                }

                                                                // Smooth in frequency domain (soften sharp spikes)
                                                                for (i in 1 until out.lastIndex) {
                                                                    out[i] = (out[i - 1] + out[i] * 2f + out[i + 1]) / 4f
                                                                }

                                                                // Smooth over time (fluid animation)
                                                                val s = 0.18f
                                                                val cur = spectrum
                                                                val next = FloatArray(samplesCount)
                                                                for (i in 0 until samplesCount) {
                                                                    val c = cur.getOrNull(i) ?: 0f
                                                                    next[i] = c + (out[i] - c) * s
                                                                }
                                                                spectrum = next
                                } catch (_: Throwable) {
                                    // ignore bad FFT frames
                                }

                            }
                        },
                        Visualizer.getMaxCaptureRate() / 2,
                        false,
                        true
                    )
                    enabled = true
                }
            } catch (_: Throwable) {
                null
            }
        }

        onDispose {
            try { visualizer?.release() } catch (_: Throwable) {}
        }
    }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w < 2f || h < 2f) return@Canvas
        val n = spectrum.size.coerceAtLeast(1)
        val step = if (n == 1) 0f else w / (n - 1)

        val pts = ArrayList<Offset>(n)
        for (i in 0 until n) {
            val x = step * i
            val y = h - (spectrum.getOrNull(i) ?: 0f).coerceIn(0f, 1f) * h
            pts.add(Offset(x, y))
        }

        if (pts.isEmpty()) return@Canvas

        // Build a smooth curve using Catmull-Rom -> Bezier conversion
        fun catmullRomToBezier(points: List<Offset>): Path {
            if (points.size < 2) return Path().apply { moveTo(points[0].x, points[0].y) }

            val p = points
            val path = Path().apply { moveTo(p[0].x, p[0].y) }

            for (i in 0 until p.size - 1) {
                val p0 = p.getOrNull(i - 1) ?: p[i]
                val p1 = p[i]
                val p2 = p[i + 1]
                val p3 = p.getOrNull(i + 2) ?: p2

                val c1 = Offset(
                    p1.x + (p2.x - p0.x) / 6f,
                    p1.y + (p2.y - p0.y) / 6f
                )
                val c2 = Offset(
                    p2.x - (p3.x - p1.x) / 6f,
                    p2.y - (p3.y - p1.y) / 6f
                )
                path.cubicTo(c1.x, c1.y, c2.x, c2.y, p2.x, p2.y)
            }
            return path
        }

        val curvePath = catmullRomToBezier(pts)

        // Fill area from bottom to curve
        val fillPath = Path().apply {
            addPath(curvePath)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        drawPath(
            path = fillPath,
            color = Color.White.copy(alpha = 0.08f)
        )

        // Stroke on top (rounded and smooth)
        drawPath(
            path = curvePath,
            color = Color.White.copy(alpha = 0.95f),
            style = Stroke(
                width = 2.8f,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )
    }
}


private val userSessionSaver: Saver<UserSession?, Any> = mapSaver(
    save = { s ->
        if (s == null) emptyMap<String, Any>() else mapOf(
            "u" to s.username,
            "t" to s.accountType,
            "e" to s.email,
            "c" to s.countryCode,
            "r" to (s.registeredAtSec ?: 0L)
        )
    },
    restore = { map ->
        if (map.isEmpty()) null else UserSession(
            username = map["u"] as String,
            accountType = map["t"] as Int,
            email = map["e"] as String,
            countryCode = (map["c"] as? String) ?: "",
            registeredAtSec = (map["r"] as? Long)?.takeIf { it > 0L }
        )
    }
)
@Composable
fun AppScaffold(
    current: Screen,
    userSession: UserSession?,
    onNavigate: (Screen) -> Unit,
    content: @Composable () -> Unit
) {
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    var menuExpanded by remember { mutableStateOf(false) }
    var menuX by remember { mutableStateOf(0.dp) }
    var menuY by remember { mutableStateOf(0.dp) }
    val density = LocalDensity.current


    // Close drawer on system back (stay on current screen)
    BackHandler(enabled = drawerState.isOpen) {
        scope.launch { drawerState.close() }
    }


    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = false,
        scrimColor = Color.Transparent,
        drawerContent = {
            Surface(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(0.55f),
                color = colorResource(R.color.drawer_background),
                contentColor = colorResource(R.color.drawer_item_unselected_text)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                ) {
                Spacer(Modifier.height(12.dp))
val mainItems = listOf(
                    Screen.Main, Screen.MixShows, Screen.Podcast, Screen.Top40,
                    Screen.Battle, Screen.TrackSearch, Screen.Chat, Screen.GuestDj,
                    Screen.Orders, Screen.About
                )
                mainItems.forEach { s ->
                    val isSelected = current == s
                    NavigationDrawerItem(
                        label = {
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Text(
                                    text = s.title,
                                    fontSize = 11.sp,
                                    modifier = Modifier.fillMaxWidth(),
                                    textAlign = TextAlign.Start
                                )
                            }
                        },
                        selected = isSelected,
                        onClick = {
                            onNavigate(s)
                            scope.launch { drawerState.close() }
                        },
                        shape = RoundedCornerShape(0.dp),
                        colors = NavigationDrawerItemDefaults.colors(
                        selectedContainerColor = colorResource(R.color.drawer_item_selected_bg).copy(alpha = 1f),
                        unselectedContainerColor = colorResource(R.color.drawer_item_unselected_bg).copy(alpha = 1f),
                        selectedTextColor = colorResource(R.color.drawer_item_selected_text),
                        unselectedTextColor = colorResource(R.color.drawer_item_unselected_text),
                        selectedIconColor = colorResource(R.color.drawer_item_selected_icon),
                        unselectedIconColor = colorResource(R.color.drawer_item_unselected_icon),
                    ),
                    modifier = Modifier
                        .padding(horizontal = 14.dp, vertical = 7.dp)
                        .height(36.dp)
                    )
                }

                HorizontalDivider(Modifier.padding(vertical = 4.dp), color = colorResource(R.color.drawer_divider))

                NavigationDrawerItem(
                    label = {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            if (userSession != null) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    val v = lradio.app.auth.AuthStore.getAvatarUpdatedAt(LocalContext.current)
                                    val url = "http://lradio.in/img/users/" + userSession.username.replace(" ", "%20") + ".jpg?v=" + v
                                    AsyncImage(
                                        model = url,
                                        contentDescription = userSession.username,
                                        modifier = Modifier.size(26.dp)
                                    )
                                    Spacer(Modifier.padding(6.dp))
                                    Text(
                                        text = userSession.username,
                                        modifier = Modifier.fillMaxWidth(),
                                        textAlign = TextAlign.Start
                                    )
                                }
                            } else {
                                Text(
                                    text = "Sign In",
                                    fontSize = 11.sp,
                                    modifier = Modifier.fillMaxWidth(),
                                    textAlign = TextAlign.Start
                                )
                            }
                        }
                    },
                    selected = current == Screen.Registration,
                    onClick = {
                        onNavigate(Screen.Registration)
                        scope.launch { drawerState.close() }
                    },
                    shape = RoundedCornerShape(0.dp),
                        colors = NavigationDrawerItemDefaults.colors(
                        selectedContainerColor = colorResource(R.color.drawer_item_selected_bg).copy(alpha = 1f),
                        unselectedContainerColor = colorResource(R.color.drawer_item_unselected_bg).copy(alpha = 1f),
                        selectedTextColor = colorResource(R.color.drawer_item_selected_text),
                        unselectedTextColor = colorResource(R.color.drawer_item_unselected_text),
                        selectedIconColor = colorResource(R.color.drawer_item_selected_icon),
                        unselectedIconColor = colorResource(R.color.drawer_item_unselected_icon),
                    ),
                    modifier = Modifier
                        .padding(horizontal = 14.dp, vertical = 7.dp)
                        .height(36.dp)
                )

                if (userSession != null) {
                    NavigationDrawerItem(
                        label = {
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Text(
                                    text = "My Playlists",
                                    fontSize = 11.sp,
                                    modifier = Modifier.fillMaxWidth(),
                                    textAlign = TextAlign.Start
                                )
                            }
                        },
                        selected = current == Screen.MyPlaylist,
                        onClick = {
                            onNavigate(Screen.MyPlaylist)
                            scope.launch { drawerState.close() }
                        },
                        shape = RoundedCornerShape(0.dp),
                        colors = NavigationDrawerItemDefaults.colors(
                            selectedContainerColor = colorResource(R.color.drawer_item_selected_bg).copy(alpha = 1f),
                            unselectedContainerColor = colorResource(R.color.drawer_item_unselected_bg).copy(alpha = 1f),
                            selectedTextColor = colorResource(R.color.drawer_item_selected_text),
                            unselectedTextColor = colorResource(R.color.drawer_item_unselected_text),
                            selectedIconColor = colorResource(R.color.drawer_item_selected_icon),
                            unselectedIconColor = colorResource(R.color.drawer_item_unselected_icon),
                        ),
                        modifier = Modifier
                            .padding(horizontal = 14.dp, vertical = 7.dp)
                            .height(36.dp)
                    )
                }
                }
            }
        }
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                AppFooterBar()
            },
            topBar = {
                // Custom top bar: keep a normal app-bar height (so it doesn't "spread"),
                // but allow the 2x logo to overflow visually without being clipped.
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .background(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    colorResource(R.color.topbar_gradient_start),
                                    colorResource(R.color.topbar_gradient_end)
                                )
                            )
                        )
                ) {
                    val headerWeather = LocalWeatherInfo.current
                    if (headerWeather != null) {
                        WeatherHeaderBackground(
                            weather = headerWeather,
                            modifier = Modifier.matchParentSize()
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.lugaradio_header_low),
                            contentDescription = "Luga Radio",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .height(34.dp)
                                .clickable { onNavigate(Screen.Main) }
                        )

                        if (headerWeather != null) {
                            HeaderWeatherChip(
                                weather = headerWeather,
                                modifier = Modifier
                                    .padding(start = 8.dp)
                                    .widthIn(
                                        max = if (LocalConfiguration.current.screenWidthDp >= 600) 230.dp else 120.dp
                                    )
                            )
                        }

                        Spacer(Modifier.weight(1f))

                        if (userSession != null) {
                            val u = userSession
                            val v = lradio.app.auth.AuthStore.getAvatarUpdatedAt(LocalContext.current)
                            val avatarUrl = "http://lradio.in/img/users/" + u.username.replace(" ", "%20") + ".jpg?v=" + v
                            AsyncImage(
                                model = avatarUrl,
                                contentDescription = u.username,
                                modifier = Modifier.size(26.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                        }

                        Box(
                            modifier = Modifier.onGloballyPositioned { coords ->
                                val pos = coords.positionInRoot()
                                val xDp = with(density) { pos.x.toDp() }
                                val iconWDp = with(density) { coords.size.width.toDp() }
                                val desired = xDp + iconWDp - 170.dp
                                menuX = if (desired < 0.dp) 0.dp else desired
                                menuY = with(density) { (pos.y + coords.size.height).toDp() } + 6.dp
                            }
                        ) {
                            IconButton(onClick = { menuExpanded = true }) {
                                Icon(
                                    Icons.Filled.Menu,
                                    contentDescription = "Menu",
                                    tint = colorResource(R.color.topbar_icon)
                                )
                            }
                        }
                    }
                }
            },
        ) { paddings ->
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        colorResource(
                            when (current) {
                                Screen.Main -> R.color.screen_main_background
                                Screen.MixShows -> R.color.screen_schedule_background
                                Screen.MixShowDetails -> R.color.screen_schedule_background
                                Screen.EpisodePlayer -> R.color.screen_schedule_background
                                Screen.Podcast -> R.color.screen_podcast_background
                                Screen.Top40 -> R.color.screen_top40_background
                                Screen.MyPlaylist -> R.color.screen_registration_background
                                Screen.Chat -> R.color.screen_chat_background
                                Screen.About -> R.color.screen_about_background
                                Screen.Registration -> R.color.screen_registration_background
                                Screen.RegisterUser -> R.color.screen_registration_background
                                Screen.EditUser -> R.color.screen_registration_background
                                Screen.Stats -> R.color.screen_registration_background
                                Screen.Listeners -> R.color.screen_registration_background
                                Screen.Admin -> R.color.screen_registration_background
                                Screen.PrivacyPolicy -> R.color.screen_registration_background
                                Screen.Battle -> R.color.screen_top40_background
                                Screen.TrackSearch -> R.color.screen_top40_background
                                Screen.TrackPage -> R.color.screen_top40_background
                                Screen.GuestDj -> R.color.screen_about_background
                                Screen.Orders -> R.color.screen_orders_background
                            }
                        )
                    )
                    .padding(paddings)
            ) {
                // Night/twilight scrim (site --night / --twilight): darkens only the screen
                // background; text, images and cards above it stay bright.
                AmbientOverlay(Modifier.matchParentSize())
                content()
            }
        
                val avatarUrlForMenu = userSession?.let { u ->
                    val v = lradio.app.auth.AuthStore.getAvatarUpdatedAt(LocalContext.current)
                    "http://lradio.in/img/users/" + u.username.replace(" ", "%20") + ".jpg?v=" + v
                }

                LRadioOverlayMenu(
                    expanded = menuExpanded,
                    x = menuX,
                    y = menuY,
                    current = current,
                    username = userSession?.username,
                    isAdmin = userSession?.accountType == 1,
                    avatarUrl = avatarUrlForMenu,
                    onNavigate = {
                        menuExpanded = false
                        onNavigate(it)
                    },
                    onDismiss = { menuExpanded = false }
                )

	        }
	    }
	}
	}
}


/** Эквалайзер: двигается только когда isPlaying=true */
@Composable
fun PlayingIndicator(isPlaying: Boolean, modifier: Modifier = Modifier) {

    val transition = rememberInfiniteTransition(label = "eq")
    val phases = listOf(0, 140, 280, 420, 560)

    Row(
        modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        phases.forEachIndexed { idx, delay ->
            val anim by transition.animateFloat(
                initialValue = 0.15f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 420, delayMillis = delay, easing = LinearEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "bar$idx"
            )
            val height = if (isPlaying) (8.dp + (14.dp * anim)) else 8.dp
            Box(
                Modifier
                    .width(4.dp)
                    .height(height)
                    .background(MaterialTheme.colorScheme.primary)
            )
        }
    }
}

/**
 * Site-like top player bar (site .player-panel): round orange play/pause button with glow,
 * stream/playlist dropdown with an orange border, animated equalizer bars, EQ toggle,
 * volume control + LIVE/PAUSED status pill on wide screens.
 */
@Composable
fun TopPlayerBar(
    isPlaying: Boolean,
    trackTitle: String,
    streams: List<StationStream>,
    playlists: List<UserPlaylistEntry>,
    selectedStream: StationStream,
    selectedPlaylistName: String,
    onSelectStream: (StationStream) -> Unit,
    onSelectPlaylist: (UserPlaylistEntry) -> Unit,
    onPlayPause: () -> Unit,
    onToggleVolume: () -> Unit,
    modifier: Modifier = Modifier,
    panelVisible: Boolean = false,
    volume: Float = 1f,
    onVolumeChange: ((Float) -> Unit)? = null
) {
    val configuration = LocalConfiguration.current
    val wide = configuration.screenWidthDp >= 600

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                brush = Brush.horizontalGradient(
                    listOf(Color(0xFF8E1414), Color(0xFF7A0D0D))
                )
            )
            .drawBehind {
                // Warm orange glow in the middle of the bar (site .player-panel radial lights).
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(249, 117, 25, 46), Color.Transparent),
                        center = Offset(size.width * 0.54f, size.height * 0.42f),
                        radius = size.width * 0.45f
                    )
                )
            }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (wide) 46.dp else 54.dp)
                .padding(horizontal = if (wide) 8.dp else 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Round orange play/pause button with glow (site .play-button).
            Box(
                modifier = Modifier
                    .size(if (wide) 36.dp else 40.dp)
                    .shadow(
                        elevation = 14.dp,
                        shape = CircleShape,
                        clip = false,
                        ambientColor = Color(0xFFF97519),
                        spotColor = Color(0xFFF97519)
                    )
                    .clip(CircleShape)
                    .background(Color(0xFFF97519).copy(alpha = 0.94f))
                    .clickable { onPlayPause() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = if (isPlaying) "Pause" else "Play",
                    tint = Color.White,
                    modifier = Modifier.size(if (wide) 20.dp else 22.dp)
                )
            }

            Spacer(Modifier.width(if (wide) 8.dp else 10.dp))

            // IMPORTANT:
            // During buffering/seek ExoPlayer can report isPlaying=false for a moment.
            // If we hide the title in that moment, the marquee blinks to the station label.
            // So we show trackTitle whenever it is non-blank.
            StreamDropdown(
                streams = streams,
                playlists = playlists,
                displayLabel = if (trackTitle.isNotBlank()) {
                    trackTitle
                } else if (selectedPlaylistName.isNotBlank()) {
                    selectedPlaylistName
                } else {
                    selectedStream.label
                },
                onSelectStream = onSelectStream,
                onSelectPlaylist = onSelectPlaylist,
                modifier = Modifier.weight(1f),
                minHeight = if (wide) 25.dp else 27.dp,
                labelSize = if (wide) 12.5.sp else 13.5.sp
            )

            Spacer(Modifier.width(if (wide) 6.dp else 8.dp))

            Box(
                modifier = Modifier
                    .height(if (wide) 20.dp else 24.dp)
                    .wrapContentWidth()
                    .clickable { onToggleVolume() }
            ) {
                PlayingIndicator(isPlaying = isPlaying)
            }

            Spacer(Modifier.width(if (wide) 6.dp else 8.dp))

            // EQ toggle (site .eq-toggle) — opens the volume/EQ panel.
            val eqShape = RoundedCornerShape(8.dp)
            Box(
                modifier = Modifier
                    .heightIn(min = if (wide) 30.dp else 36.dp)
                    .clip(eqShape)
                    .background(if (panelVisible) Color(249, 117, 25, 77) else Color(41, 34, 35, 153))
                    .border(
                        1.dp,
                        if (panelVisible) Color(0xFFF97519) else Color.White.copy(alpha = 0.22f),
                        eqShape
                    )
                    .clickable { onToggleVolume() }
                    .padding(horizontal = if (wide) 9.dp else 11.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "EQ",
                    color = if (panelVisible) Color.White else Color(0xFFFFD0AE),
                    fontSize = if (wide) 10.sp else 11.sp,
                    lineHeight = 13.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.7.sp,
                    maxLines = 1
                )
            }

            if (wide) {
                Spacer(Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                    contentDescription = "Volume",
                    tint = Color(0xFFFFD0AE),
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(4.dp))
                // Slim custom slider (the default Material slider looked too bulky in the bar).
                CompactVolumeSlider(
                    value = volume.coerceIn(0f, 1f),
                    onValueChange = { v -> onVolumeChange?.invoke(v) },
                    modifier = Modifier.width(82.dp)
                )
                Spacer(Modifier.width(8.dp))
                // Status pill (site .player-status).
                val live = isPlaying
                val statusShape = RoundedCornerShape(999.dp)
                Row(
                    modifier = Modifier
                        .clip(statusShape)
                        .background(if (live) Color(249, 117, 25, 46) else Color(20, 12, 12, 107))
                        .border(
                            1.dp,
                            if (live) Color(249, 117, 25, 153) else Color.White.copy(alpha = 0.16f),
                            statusShape
                        )
                        .padding(horizontal = 9.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(if (live) Color(0xFFF97519) else Color(0xFF9DA2A4))
                    )
                    Text(
                        text = if (live) "LIVE" else "PAUSED",
                        color = if (live) Color.White else Color(0xFFCFD3D4),
                        fontSize = 10.sp,
                        lineHeight = 12.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.6.sp,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
@Composable
private fun StreamDropdown(
    streams: List<StationStream>,
    playlists: List<UserPlaylistEntry>,
    displayLabel: String,
    onSelectStream: (StationStream) -> Unit,
    onSelectPlaylist: (UserPlaylistEntry) -> Unit,
    modifier: Modifier = Modifier,
    minHeight: Dp = 30.dp,
    labelSize: TextUnit = 13.sp
) {
    var expanded by remember { mutableStateOf(false) }

    val translucentField = MaterialTheme.colorScheme.surface.copy(alpha = 0.10f)
    val menuWidth = 170.dp
    val menuShape = RoundedCornerShape(3.dp)

    var anchorWidthDp by remember { mutableStateOf(0.dp) }
    val density = LocalDensity.current

    val configuration = LocalConfiguration.current
    // Keep some breathing room from system bars; menu becomes scrollable if needed (e.g., landscape)
    val maxMenuHeight = (configuration.screenHeightDp.dp - 24.dp).coerceAtLeast(120.dp)
    
    val menuScrollState = rememberScrollState()

    Box(modifier = modifier) {
        Surface(
            color = translucentField,
            shape = MaterialTheme.shapes.small,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = minHeight)
                .onGloballyPositioned { coords ->
                    with(density) { anchorWidthDp = coords.size.width.toDp() }
                }
                .clickable { expanded = true }
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = minHeight)
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // NOTE:
                // AnimatedContent here caused noticeable "blinking" on some devices when the title updated
                // frequently (e.g., ICY metadata bursts). A plain Text + marquee is much more stable.
                Text(
                    text = displayLabel,
                    color = Color.White,
                    fontSize = labelSize,
                    lineHeight = (labelSize.value + 2f).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Clip,
                    modifier = Modifier
                        .weight(1f)
                        .basicMarquee()
                )

                // Simple chevron; avoids ExposedDropdownMenu APIs (compat across Material versions)
                Icon(
                    imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(if (minHeight < 28.dp) 18.dp else 20.dp)
                )
            }
        }

        // Align menu so its RIGHT edge matches the field's RIGHT edge.
        val xShift = (anchorWidthDp - menuWidth).coerceAtLeast(0.dp)

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            offset = DpOffset(x = xShift, y = 0.dp),
            modifier = Modifier
                .width(menuWidth)
                .heightIn(max = maxMenuHeight)
                .background(
                    color = Color.Transparent, // 100% transparency
                    shape = menuShape
                )
        ) {
            Column(
                modifier = Modifier
                    .heightIn(max = maxMenuHeight)
                    .verticalScroll(menuScrollState)
            ) {
                streams.forEach { s ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                s.label,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = Color.White
                            )
                        },
                        onClick = {
                            onSelectStream(s)
                            expanded = false
                        }
                    )
                }

                // After the two streams show a divider + the two playlist entries.
                if (playlists.isNotEmpty()) {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    playlists.forEach { p ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    p.name,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = Color.White
                                )
                            },
                            onClick = {
                                onSelectPlaylist(p)
                                expanded = false
                            }
                        )
                    }
                }
            }
        }
	    }
}










private fun buildCurrentSongUrl(streamUrl: String): String {
    return try {
        val u = java.net.URL(streamUrl)
        val host = u.host
        val port = if (u.port > 0) u.port else 80
        "http://$host:$port/currentsong?sid=1"
    } catch (_: Exception) {
        // Fallback to the known metadata endpoint
        "http://91.200.41.23:8002/currentsong?sid=1"
    }
}

suspend fun fetchNowPlayingShoutcast(
    prevEtag: String?,
    prevLastModified: Long?,
    streamUrl: String
): NowPlayingResult? = withContext(Dispatchers.IO) {
    fun requestOnce(urlStr: String): NowPlayingResult? {
        val url = URL(urlStr)
        val conn = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 3000
            readTimeout = 3000
            requestMethod = "GET"
            setRequestProperty("Accept", "text/plain")
            if (!prevEtag.isNullOrBlank()) setRequestProperty("If-None-Match", prevEtag)
            if (prevLastModified != null && prevLastModified > 0) {
                ifModifiedSince = prevLastModified
            }
        }

        if (conn.responseCode == HttpURLConnection.HTTP_NOT_MODIFIED) return null

        val body = conn.inputStream.use { it.bufferedReader().readText().trim() }
        if (body.isBlank()) return null

        val etag = conn.getHeaderField("ETag")
        val lastMod = conn.getHeaderFieldDate("Last-Modified", -1L).let { if (it > 0) it else null }

        return NowPlayingResult(title = body, etag = etag, lastModified = lastMod)
    }

    try {
        val primary = buildCurrentSongUrl(streamUrl)
        val first = requestOnce(primary)
        if (first != null) return@withContext first

        // Fallback: some servers expose currentsong on the admin/metadata port (8002)
        val fallback = "http://91.200.41.23:8002/currentsong?sid=1"
        if (primary != fallback) return@withContext requestOnce(fallback)

        null
    } catch (_: Exception) {
        null
    }
}
