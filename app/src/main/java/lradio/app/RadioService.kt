@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package lradio.app
import android.util.Log

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Metadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.extractor.metadata.icy.IcyInfo
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaSession.ConnectionResult
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.cancel
import lradio.app.network.AirBaseShowRepository
import lradio.app.network.CoverRepository
import lradio.app.network.PodcastMainRepository
import lradio.app.network.Top40Repository
import lradio.app.network.TrackBaseRepository
import lradio.app.network.sendTrackLike
import lradio.app.playlists.PlaylistApi
import lradio.app.playlists.PlaylistStore
import lradio.app.playlists.PlaylistIds
import lradio.app.util.hideLauncherOnAutomotive
import android.os.Bundle
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import androidx.media3.session.SessionError
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import android.os.SystemClock
import android.widget.Toast
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.CommandButton
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaNotification
import com.google.common.collect.ImmutableList

/**
 * Android Auto (media) support requires a browseable media library.
 * We therefore expose a [MediaLibraryService] (Media3) so Auto can discover the app
 * and request a root + children, while still using the same ExoPlayer playback core.
 */
class RadioService : MediaLibraryService() {
    private val TAG = "RadioService"


    @UnstableApi
    private class ThrottledMediaNotificationProvider(
        context: Context,
        private val minIntervalMs: Long = 750L
    ) : MediaNotification.Provider {
        private val delegate = DefaultMediaNotificationProvider(context)
        private var lastNotification: MediaNotification? = null
        private var lastUpdateMs: Long = 0L

        override fun createNotification(
            mediaSession: MediaSession,
            customLayout: ImmutableList<CommandButton>,
            actionFactory: MediaNotification.ActionFactory,
            onNotificationChangedCallback: MediaNotification.Provider.Callback
        ): MediaNotification {
            val now = SystemClock.elapsedRealtime()
            val cached = lastNotification
            if (cached != null && now - lastUpdateMs < minIntervalMs) {
                return cached
            }

            val created = delegate.createNotification(
                mediaSession,
                customLayout,
                actionFactory,
                onNotificationChangedCallback
            )
            lastNotification = created
            lastUpdateMs = now
            return created
        }

        override fun handleCustomCommand(session: MediaSession, action: String, extras: Bundle): Boolean {
            return delegate.handleCustomCommand(session, action, extras)
        }
    }


    private val TAG_EQ = "RadioService/EQ"


    companion object {
        private const val EQ_PREFS = "eq_prefs"
        private const val EQ_LEVELS = "eq_levels_mb"
        private const val EQ_ENABLED = "eq_enabled"
        private const val ACTION_SET_EQ = "lradio.eq.SET"
        private const val ACTION_SET_EQ_ENABLED = "lradio.eq.ENABLED"
        private const val ACTION_GET_AUDIO_SESSION = "lradio.eq.GET_AUDIO_SESSION"
        private const val ACTION_LIKE_CURRENT = "lradio.app.action.LIKE_CURRENT"
        private const val ACTION_ADD_CURRENT_TO_DEFAULT_PLAYLIST = "lradio.app.action.ADD_CURRENT_TO_DEFAULT_PLAYLIST"
        private const val ACTION_TOGGLE_PLAYLIST_REPEAT = "lradio.app.action.TOGGLE_PLAYLIST_REPEAT"
        private const val ACTION_TOGGLE_PLAYLIST_SHUFFLE = "lradio.app.action.TOGGLE_PLAYLIST_SHUFFLE"
        private const val ACTION_PLAYLIST_NEXT_MIX = "lradio.app.action.PLAYLIST_NEXT_MIX"
        private const val EXTRA_EQ_LEVELS = "levels"
        private const val EXTRA_AUDIO_SESSION_ID = "audio_session_id"
        private const val EXTRA_EQ_ENABLED = "enabled"
        // Requirement: refresh every 15 seconds while streaming (independent of current screen)
        private const val SONG_POLL_INTERVAL_SECONDS = 15L

        private const val CURRENT_SONG_URL = "http://91.200.41.23:8002/currentsong?sid=1"

        const val ACTION_UPDATE_TRACK = "lradio.app.action.UPDATE_TRACK"
        const val EXTRA_TRACK_TITLE = "extra_track_title"
        const val EXTRA_ARTWORK_URL = "extra_artwork_url"

        // Shared cache with MainScreen (so app open/offline shows last known track/artwork)
        private const val MAIN_CACHE_PREFS = "main_screen_cache"
        private const val KEY_NOW_KEY = "now_key"
        private const val KEY_NOW_ART_URL = "now_art_url"
        // Last played media id: restored by onPlaybackResumption (media resumption / Auto reconnect).
        private const val KEY_LAST_MEDIA_ID = "last_media_id"

        // How many episodes the car browse list shows (each row is cheap, but the list must load in <10 s).
        private const val MIXSHOWS_LIST_LIMIT = 40
        private const val SEARCH_RESULT_LIMIT = 30

        // Live streams. The plain-HTTP Shoutcast ports are the primary source (they also work on old
        // devices whose trust store does not validate the Let's Encrypt chain of the HTTPS endpoint);
        // the HTTPS 8443 endpoint is what the site's own player uses and is the fallback when the
        // Shoutcast ports are blocked by the network (see onPlayerError -> fall back to the next URL).
        val STREAM_HQ_URLS = listOf(
            "http://91.200.41.23:8000/192.mp3",
            "https://91.200.41.23:8443/192/stream"
        )
        val STREAM_LQ_URLS = listOf(
            "http://91.200.41.23:8002/128.mp3",
            "https://91.200.41.23:8443/128/stream"
        )

        private const val MEDIA_ID_STATIONS_ROOT = "stations_root"
        private const val MEDIA_ID_MIXSHOWS_ROOT = "mixshows_root"
        private const val MEDIA_ID_MIXSHOW_EPISODE_PREFIX = "mixshow_ep::"

        /**
         * Media id of a mix (Mix Shows episode) for a MediaItem set by the app UI. The session
         * resolves it into the Mix Shows queue starting from that episode
         * (resolveRequestedMediaItems); an item without it is treated as an unknown request and
         * the session falls back to the live stream.
         */
        fun mixShowEpisodeMediaId(fileName: String): String =
            MEDIA_ID_MIXSHOW_EPISODE_PREFIX + fileName.trim()
        private const val MEDIA_ID_TOP40_ROOT = "top40_root"
        private const val MEDIA_ID_TOP40_TRACK_PREFIX = "top40_track::"
        private const val MEDIA_ID_PLAYLISTS_ROOT = "playlists_root"
        private const val MEDIA_ID_PLAYLIST_PREFIX = "playlist::"
        private const val MEDIA_ID_PLAYLIST_PLAY_PREFIX = "playlist_play::"
        private const val MEDIA_ID_PLAYLIST_TRACK_PREFIX = "playlist_track::"
        private const val MEDIA_ID_PLAYLIST_ADD_CURRENT_PREFIX = "playlist_add_current::"
        private const val OFFLINE_PREF = "lradio_offline_tracks"
        private const val EXTRA_DOWNLOAD_STATUS = "android.media.extra.DOWNLOAD_STATUS"
        private const val DOWNLOAD_STATUS_NOT_DOWNLOADED = 0L
        private const val DOWNLOAD_STATUS_DOWNLOADED = 2L

        // Artwork kept in memory (notification / lock screen / Android Auto) never needs more than
        // this: the 1200x1200 iTunes cover was 5.7 MB as a Bitmap and 1.5-2.5 MB as PNG bytes.
        private const val ARTWORK_MAX_PX = 512
        // 512 px JPEG covers are ~50-90 KB, so a dozen of them is well under 1 MB.
        private const val ARTWORK_CACHE_ENTRIES = 12

        // Precompiled: the track-name normalization runs on every 15 s poll and metadata update.
        val MP3_EXT_ICASE_REGEX = Regex("""\.mp3$""", RegexOption.IGNORE_CASE)
        val BRACKETS_REGEX = Regex("""[\[\]()]""")
        val NON_ALNUM_REGEX = Regex("""[^\p{L}\p{N}]+""")
        val SPACES_REGEX = Regex("""\s+""")
    }

    private lateinit var player: ExoPlayer
    private lateinit var session: MediaLibraryService.MediaLibrarySession

    // Android Auto (and some OEM media UIs) can ignore artworkUri. For reliable covers we also
    // embed artworkData (PNG bytes) into MediaMetadata when possible.
    private val onDemandArtworkCache: LinkedHashMap<String, ByteArray> =
        object : LinkedHashMap<String, ByteArray>(32, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ByteArray>?): Boolean {
                return size > ARTWORK_CACHE_ENTRIES
            }
        }

    private fun getCachedArtworkBytes(url: String): ByteArray? = synchronized(onDemandArtworkCache) {
        onDemandArtworkCache[url]
    }

    private fun putCachedArtworkBytes(url: String, bytes: ByteArray) = synchronized(onDemandArtworkCache) {
        onDemandArtworkCache[url] = bytes
    }

    private suspend fun ensureArtworkDataForCurrentItem() {
        val idx = player.currentMediaItemIndex
        val item = player.currentMediaItem ?: return
        ensureArtworkDataForMediaItem(idx, item)
    }

    private suspend fun ensureArtworkDataForMediaItem(index: Int, item: MediaItem) {
        // Live stream artwork is handled by polling + updateNowPlayingMetadata()
        val uriStr = item.localConfiguration?.uri?.toString().orEmpty()
        if (isLiveStreamUri(uriStr)) return

        val md = item.mediaMetadata
        val alreadyHasData = try { md.artworkData != null } catch (_: Throwable) { false }
        if (alreadyHasData) return

        var artUrl = md.artworkUri?.toString().orEmpty().trim()
        if (artUrl.isBlank()) {
            // Mix Shows / Top 40 rows come from the car browse list without an artwork URI (the
            // lookup is done here, lazily, so the browse list itself stays fast).
            val isMix = isPodcastOrMixshowUri(uriStr)
            val artist = md.artist?.toString().orEmpty().trim()
            val title = md.title?.toString().orEmpty().trim()
            artUrl = runCatching {
                resolveAutoArtworkUri(
                    isMixShows = isMix,
                    rawName = title,
                    artist = artist,
                    title = title
                )
            }.getOrNull().orEmpty().trim()
            if (artUrl.isBlank()) return
        }

        val cached = getCachedArtworkBytes(artUrl)
        val bytes = cached ?: withContext(Dispatchers.IO) {
            val bmp = downloadBitmap(artUrl) ?: return@withContext null
            try {
                bitmapToArtworkBytes(bmp)
            } finally {
                bmp.recycle()
            }
        } ?: return

        if (cached == null) putCachedArtworkBytes(artUrl, bytes)

        // Re-check current item at this index (playlist might have changed while downloading)
        val cur = runCatching { player.getMediaItemAt(index) }.getOrNull() ?: return
        val curUri = cur.localConfiguration?.uri?.toString().orEmpty()
        if (curUri != uriStr) return

        val updatedMd = MediaMetadata.Builder()
            .setArtist(md.artist)
            .setTitle(md.title)
            .setAlbumTitle(md.albumTitle)
            .setArtworkUri(md.artworkUri ?: runCatching { Uri.parse(artUrl) }.getOrNull())
            .apply {
                try { setIsBrowsable(md.isBrowsable) } catch (_: Throwable) {}
                try { setIsPlayable(md.isPlayable) } catch (_: Throwable) {}
            }
            .setArtworkData(bytes, MediaMetadata.PICTURE_TYPE_FRONT_COVER)
            .build()

        val updated = MediaItem.Builder()
            .setMediaId(cur.mediaId)
            .setUri(cur.localConfiguration?.uri)
            .setMediaMetadata(updatedMd)
            .build()

        runCatching {
            player.replaceMediaItem(index, updated)
        }
    }


    private val playlistApi by lazy { PlaylistApi() }
    private val autoBaseRepo by lazy { TrackBaseRepository("http://lradio.in/data/base.txt") }
    private val autoMixShowsRepo by lazy { TrackBaseRepository("http://lradio.in/data/main.txt") }

    private val streamLibraryItems: List<MediaItem> by lazy {
        listOf(
            MediaItem.Builder()
                .setMediaId("stream_hq")
                .setUri(STREAM_HQ_URLS.first())
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle("Luga Radio — HQ")
                        .setArtist("Luga Radio")
                        .setIsBrowsable(false)
                        .setIsPlayable(true)
                        .build()
                )
                .build(),
            MediaItem.Builder()
                .setMediaId("stream_lq")
                .setUri(STREAM_LQ_URLS.first())
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle("Luga Radio — LQ")
                        .setArtist("Luga Radio")
                        .setIsBrowsable(false)
                        .setIsPlayable(true)
                        .build()
                )
                .build()
        )
    }

    private val libraryRootItem: MediaItem by lazy {
        MediaItem.Builder()
            .setMediaId("root")
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle("Luga Radio")
                    .setIsBrowsable(true)
                    .setIsPlayable(false)
                    .build()
            )
            .build()
    }

    private val playlistRootItem: MediaItem by lazy {
        MediaItem.Builder()
            .setMediaId(MEDIA_ID_PLAYLISTS_ROOT)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle("Playlists")
                    .setArtist("Luga Radio")
                    .setIsBrowsable(true)
                    .setIsPlayable(false)
                    .build()
            )
            .build()
    }

    /**
     * Folder that holds the live streams. The root children must be BROWSABLE nodes: the Android
     * Automotive OS media app builds its tabs from browsable children only and shows
     * "Media isn't available for this list" when the root has just playable leaves.
     */
    private val stationsRootItem: MediaItem by lazy { folderItem(MEDIA_ID_STATIONS_ROOT, "Live Radio") }

    /**
     * Public Mix Shows / podcasts (the same main.txt episodes the phone app's MixShows/Podcast
     * screens show). Title kept short: the car tab bar truncates anything longer than ~11 chars.
     */
    private val mixShowsRootItem: MediaItem by lazy { folderItem(MEDIA_ID_MIXSHOWS_ROOT, "Mix Shows") }

    /** Public Top 40 chart (same data as the Top 40 screen of the phone app). */
    private val top40RootItem: MediaItem by lazy { folderItem(MEDIA_ID_TOP40_ROOT, "Top 40") }

    private fun folderItem(mediaId: String, title: String): MediaItem {
        return MediaItem.Builder()
            .setMediaId(mediaId)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(title)
                    .setArtist("Luga Radio")
                    .setIsBrowsable(true)
                    .setIsPlayable(false)
                    .build()
            )
            .build()
    }

    // Used to distinguish a real item switch (URI changed) from a metadata-only update
    // where we replace the current MediaItem with the same URI.
    private var lastTransitionUri: String = ""

    private var currentTrackTitle: String = ""
    // Live stream now-playing artwork cache
    private var liveArtworkUrl: String? = null
    private var liveArtworkBitmap: Bitmap? = null
    private var liveNowKey: String = ""
    private var liveArtworkRefreshInFlightKey: String? = null
    private var currentLiveTrackLikesCount: Int = 0
    private var currentTrackLikedInSession: Boolean = false
    private var currentTrackInAnyPlaylist: Boolean = false

    // Podcast/Mixshow artwork cache (current media item)
    private var podcastArtworkUrl: String? = null
    private var podcastArtworkBitmap: Bitmap? = null


    // Fallback artwork when we can't find/โหลด cover for a track
    private val fallbackArtworkBitmap: Bitmap by lazy {
        // Station logo as default (must be non-null and visible in notification).
        val bmp = BitmapFactory.decodeResource(resources, R.drawable.lugaradio_artwork)
            ?: loadDrawableAsBitmap(R.drawable.lugaradio_artwork)
            ?: Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888)
        scaleArtwork(bmp, ARTWORK_MAX_PX)
    }

    // The logo bytes are needed on every "no cover" metadata update - encode them once.
    private val fallbackArtworkBytes: ByteArray? by lazy { bitmapToArtworkBytes(fallbackArtworkBitmap) }

    private fun loadDrawableAsBitmap(drawableRes: Int): Bitmap? {
        return try {
            val d = androidx.appcompat.content.res.AppCompatResources.getDrawable(this, drawableRes) ?: return null
            if (d is android.graphics.drawable.BitmapDrawable) {
                d.bitmap
            } else {
                val w = if (d.intrinsicWidth > 0) d.intrinsicWidth else 512
                val h = if (d.intrinsicHeight > 0) d.intrinsicHeight else 512
                val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bmp)
                d.setBounds(0, 0, canvas.width, canvas.height)
                d.draw(canvas)
                bmp
            }
        } catch (_: Throwable) {
            null
        }
    }


    private val mainHandler = Handler(Looper.getMainLooper())
    private val songPollExecutor = Executors.newSingleThreadScheduledExecutor()
    private val bitmapExecutor = Executors.newSingleThreadExecutor()
    private var songPollFuture: ScheduledFuture<*>? = null
    private var trackReceiver: BroadcastReceiver? = null
    private var eqEnabled: Boolean = true
    // 6 virtual bands stored in millibels [-1500..1500] (mapped to device band range)
    private var eqLevelsMb: IntArray = IntArray(10)

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    /** Music stream attributes (USAGE_MEDIA / CONTENT_TYPE_MUSIC) used for audio focus in the car. */
    private val playerAudioAttributes: AudioAttributes by lazy {
        AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()
    }

    // --- audio focus -------------------------------------------------------------------------
    // Android Auto routes / keeps the media audio of an app based on audio focus, so the service
    // must hold focus. ExoPlayer's own focus manager is disabled (handleAudioFocus = false) on
    // purpose: when a car image denies the request ("audio hardening", Android 12+ background
    // restrictions) ExoPlayer stays suppressed in BUFFERING and the car is silent. Requesting the
    // focus ourselves makes it best-effort - playback starts either way.
    private val audioManager: AudioManager? by lazy {
        runCatching { getSystemService(Context.AUDIO_SERVICE) as? AudioManager }.getOrNull()
    }
    private var focusRequest: AudioFocusRequest? = null
    private var legacyFocusListener: AudioManager.OnAudioFocusChangeListener? = null
    private var resumeOnFocusGain = false

    private val onAudioFocusChange = AudioManager.OnAudioFocusChangeListener { change ->
        mainHandler.post {
            if (!::player.isInitialized) return@post
            when (change) {
                AudioManager.AUDIOFOCUS_LOSS -> {
                    resumeOnFocusGain = false
                    if (player.playWhenReady) runCatching { player.pause() }
                }
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                    resumeOnFocusGain = player.playWhenReady
                    if (player.playWhenReady) runCatching { player.pause() }
                }
                AudioManager.AUDIOFOCUS_GAIN, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT -> {
                    if (resumeOnFocusGain) {
                        resumeOnFocusGain = false
                        runCatching { player.play() }
                    }
                }
            }
        }
    }

    private fun requestAudioFocusBestEffort() {
        val am = audioManager ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val attrs = android.media.AudioAttributes.Builder()
                    .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                    .setContentType(android.media.AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
                val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                    .setAudioAttributes(attrs)
                    .setAcceptsDelayedFocusGain(false)
                    .setWillPauseWhenDucked(false)
                    .setOnAudioFocusChangeListener(onAudioFocusChange, mainHandler)
                    .build()
                focusRequest = request
                val result = am.requestAudioFocus(request)
                Log.i(TAG, "requestAudioFocus -> $result")
            } else {
                legacyFocusListener = onAudioFocusChange
                @Suppress("DEPRECATION")
                val result = am.requestAudioFocus(onAudioFocusChange, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN)
                Log.i(TAG, "requestAudioFocus (legacy) -> $result")
            }
        }
    }

    private fun abandonAudioFocusBestEffort() {
        val am = audioManager ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                focusRequest?.let { am.abandonAudioFocusRequest(it) }
                focusRequest = null
            } else {
                legacyFocusListener?.let { am.abandonAudioFocus(it) }
                legacyFocusListener = null
            }
        }
        resumeOnFocusGain = false
    }

    override fun onCreate() {
        super.onCreate()
        Log.d(TAG, "onCreate")
        // Android Automotive OS: the app is driven by the car media UI (PE-1) - no launcher icon.
        hideLauncherOnAutomotive()
        setMediaNotificationProvider(ThrottledMediaNotificationProvider(this))

        // Audio focus + wake mode matter a lot in the car: Android Auto drives its media audio
        // routing / arbitration by audio focus (ExoPlayer does NOT request focus unless asked), and
        // while the phone screen is off the player must hold a partial wake lock + Wi-Fi lock or the
        // stream stalls. Without both, playback "plays" but the car stays silent.
        player = ExoPlayer.Builder(this)
            // handleAudioFocus = false: the focus is requested by requestAudioFocusBestEffort()
            // (see above) so that a denied request never leaves ExoPlayer suppressed/silent.
            .setAudioAttributes(playerAudioAttributes, /* handleAudioFocus= */ false)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()

        val activityIntent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            activityIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        // Media3 defines this as an interface (no constructor). Use `object : …Callback {}`.
        val callback = object : MediaLibraryService.MediaLibrarySession.Callback {

            override fun onGetLibraryRoot(
                session: MediaLibraryService.MediaLibrarySession,
                browser: MediaSession.ControllerInfo,
                params: MediaLibraryService.LibraryParams?
            ): ListenableFuture<LibraryResult<MediaItem>> {
                Log.d(TAG, "onGetLibraryRoot from ${browser.packageName} (uid=${browser.uid}) params=$params")
                return Futures.immediateFuture(LibraryResult.ofItem(libraryRootItem, params))
            }

            override fun onGetChildren(
                session: MediaLibraryService.MediaLibrarySession,
                browser: MediaSession.ControllerInfo,
                parentId: String,
                page: Int,
                pageSize: Int,
                params: MediaLibraryService.LibraryParams?
            ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
                return futureLibraryResultList(params) {
                    val all = when {
                        parentId == "root" -> buildRootChildren()
                        parentId == MEDIA_ID_STATIONS_ROOT -> streamLibraryItems
                        parentId == MEDIA_ID_MIXSHOWS_ROOT -> buildMixShowEpisodeItems()
                        parentId == MEDIA_ID_TOP40_ROOT -> buildTop40Items()
                        parentId == MEDIA_ID_PLAYLISTS_ROOT -> buildPlaylistBrowseItems()
                        parentId.startsWith(MEDIA_ID_PLAYLIST_PREFIX) -> buildPlaylistChildItems(parentId.removePrefix(MEDIA_ID_PLAYLIST_PREFIX))
                        else -> emptyList()
                    }
                    // Android Auto asks for one page at a time (page 0 when everything fits).
                    val pageItems = pageOf(all, page, pageSize)
                    Log.d(TAG, "onGetChildren from ${browser.packageName} parent='$parentId' page=$page pageSize=$pageSize -> ${pageItems.size}/${all.size} items")
                    pageItems
                }
            }

            override fun onSearch(
                session: MediaLibraryService.MediaLibrarySession,
                browser: MediaSession.ControllerInfo,
                query: String,
                params: MediaLibraryService.LibraryParams?
            ): ListenableFuture<LibraryResult<Void>> {
                // Car UI search box / assistant: run the search and notify the number of results,
                // the browsable items are then requested through onGetSearchResult().
                val future = SettableFuture.create<LibraryResult<Void>>()
                serviceScope.launch {
                    try {
                        val results = searchLibrary(query)
                        session.notifySearchResultChanged(browser, query, results.size, params)
                        future.set(LibraryResult.ofVoid(params))
                    } catch (_: Throwable) {
                        future.set(LibraryResult.ofVoid(params))
                    }
                }
                return future
            }

            override fun onGetSearchResult(
                session: MediaLibraryService.MediaLibrarySession,
                browser: MediaSession.ControllerInfo,
                query: String,
                page: Int,
                pageSize: Int,
                params: MediaLibraryService.LibraryParams?
            ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
                return futureLibraryResultList(params) { pageOf(searchLibrary(query), page, pageSize) }
            }

            override fun onPlaybackResumption(
                mediaSession: MediaSession,
                controller: MediaSession.ControllerInfo
            ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
                // Android media resumption (and Android Auto after a reconnect / reboot) asks for the
                // queue to restore; without this the playback stays empty and Play reports
                // "App doesn't perform as expected".
                val future = SettableFuture.create<MediaSession.MediaItemsWithStartPosition>()
                serviceScope.launch {
                    val items = try { resolveResumptionQueue() } catch (_: Throwable) { emptyList() }
                    val queue = items.ifEmpty { streamLibraryItems.take(1) }
                    future.set(MediaSession.MediaItemsWithStartPosition(queue, 0, C.TIME_UNSET))
                }
                return future
            }

            override fun onGetItem(
                session: MediaLibraryService.MediaLibrarySession,
                browser: MediaSession.ControllerInfo,
                mediaId: String
            ): ListenableFuture<LibraryResult<MediaItem>> {
                Log.d(TAG, "onGetItem from ${browser.packageName} id='$mediaId'")
                return futureLibraryResultItem { resolveLibraryItem(mediaId) }
            }

            override fun onAddMediaItems(
                mediaSession: MediaSession,
                controller: MediaSession.ControllerInfo,
                mediaItems: MutableList<MediaItem>
            ): ListenableFuture<MutableList<MediaItem>> {
                val future = SettableFuture.create<MutableList<MediaItem>>()
                serviceScope.launch {
                    try {
                        val resolved = mutableListOf<MediaItem>()
                        for (requested in mediaItems) {
                            val mapped = resolveRequestedMediaItems(requested)
                            val isActionOnly = requested.mediaId.startsWith(MEDIA_ID_PLAYLIST_ADD_CURRENT_PREFIX)
                            if (mapped.isNotEmpty()) {
                                resolved += mapped
                            } else if (!isActionOnly && requested.localConfiguration?.uri != null) {
                                // A client (app UI) set its own MediaItem (track page, Top 40 ...):
                                // keep it as it is. Only a request WITHOUT a URI needs the live
                                // stream fallback below - otherwise every custom item would be
                                // replaced by the radio stream.
                                resolved += requested
                            } else if (!isActionOnly) {
                                // Unknown id, or a voice "play <query>" request: Media3 delivers
                                // playFromSearch() as a MediaItem with an empty mediaId and only a
                                // search query (no URI). An item without a URI plays nothing, so fall
                                // back to the matching live stream.
                                resolved += resolveFallbackMediaItems(requested)
                            }
                        }
                        future.set(resolved)
                    } catch (t: Throwable) {
                        future.setException(t)
                    }
                }
                return future
            }

            override fun onConnect(
                session: MediaSession,
                controller: MediaSession.ControllerInfo
            ): ConnectionResult {
                Log.d(TAG, "onConnect from ${controller.packageName} (uid=${controller.uid}, trusted=${controller.isTrusted})")
                val base = super.onConnect(session, controller)
                val commandsBuilder = base.availableSessionCommands.buildUpon()
                try {
                    commandsBuilder.add(SessionCommand(ACTION_SET_EQ, Bundle.EMPTY))
                    commandsBuilder.add(SessionCommand(ACTION_SET_EQ_ENABLED, Bundle.EMPTY))
                    commandsBuilder.add(SessionCommand(ACTION_GET_AUDIO_SESSION, Bundle.EMPTY))
                    commandsBuilder.add(SessionCommand(ACTION_LIKE_CURRENT, Bundle.EMPTY))
                    commandsBuilder.add(SessionCommand(ACTION_ADD_CURRENT_TO_DEFAULT_PLAYLIST, Bundle.EMPTY))
                    commandsBuilder.add(SessionCommand(ACTION_TOGGLE_PLAYLIST_REPEAT, Bundle.EMPTY))
                    commandsBuilder.add(SessionCommand(ACTION_TOGGLE_PLAYLIST_SHUFFLE, Bundle.EMPTY))
                    commandsBuilder.add(SessionCommand(ACTION_PLAYLIST_NEXT_MIX, Bundle.EMPTY))
                } catch (_: Throwable) {
                    // ignore
                }
                return ConnectionResult.accept(commandsBuilder.build(), base.availablePlayerCommands)
            }

                override fun onCustomCommand(
                    session: MediaSession,
                    controller: MediaSession.ControllerInfo,
                    customCommand: SessionCommand,
                    args: Bundle
                ): ListenableFuture<SessionResult> {
                    return when (customCommand.customAction) {
                        ACTION_SET_EQ -> {
                            val levels = args.getIntArray(EXTRA_EQ_LEVELS)
                            if (levels != null && levels.size >= 10) {
                                eqLevelsMb = levels.copyOf(10)
                                Log.d(TAG_EQ, "ACTION_SET_EQ -> ${levels.joinToString()}")
                                saveEqPrefs()
                                if (eqEnabled) {
                                    if (dynamicsProcessing == null) {
                                        initDynamicsIfPossible(lastAudioSessionId)
                                    }
                                    applyEqToDynamicsProcessing()
                                }
                            }
                            Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                        }

                        ACTION_SET_EQ_ENABLED -> {
                            eqEnabled = args.getBoolean(EXTRA_EQ_ENABLED, true)
                            Log.d(TAG_EQ, "ACTION_SET_EQ_ENABLED -> $eqEnabled")
                            saveEqPrefs()

                            if (!eqEnabled) {
                                releaseDynamicsProcessing()
                            } else {
                                if (dynamicsProcessing == null) {
                                    initDynamicsIfPossible(lastAudioSessionId)
                                }
                                applyEqToDynamicsProcessing()
                            }
                            Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                        }

                        ACTION_GET_AUDIO_SESSION -> {
                            val sid = try {
                                (player as? ExoPlayer)?.audioSessionId ?: lastAudioSessionId
                            } catch (_: Throwable) {
                                lastAudioSessionId
                            }
                            val b = Bundle().apply { putInt(EXTRA_AUDIO_SESSION_ID, sid) }
                            Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS, b))
                        }

                        ACTION_LIKE_CURRENT -> {
                            val future = SettableFuture.create<SessionResult>()
                            serviceScope.launch {
                                val ok = likeCurrentPlayingTrack()
                                if (ok) {
                                    currentLiveTrackLikesCount += 1
                                    currentTrackLikedInSession = true
                                    mainHandler.post { Toast.makeText(this@RadioService, "Track liked", Toast.LENGTH_SHORT).show() }
                                }
                                refreshNowPlayingCommandButtons()
                                future.set(SessionResult(if (ok) SessionResult.RESULT_SUCCESS else SessionError.ERROR_BAD_VALUE))
                            }
                            future
                        }

                        ACTION_ADD_CURRENT_TO_DEFAULT_PLAYLIST -> {
                            val future = SettableFuture.create<SessionResult>()
                            serviceScope.launch {
                                val ok = addCurrentPlayingTrackToDefaultPlaylist()
                                if (ok) {
                                    currentTrackInAnyPlaylist = true
                                    mainHandler.post { Toast.makeText(this@RadioService, "Added to playlist", Toast.LENGTH_SHORT).show() }
                                }
                                refreshNowPlayingCommandButtons()
                                future.set(SessionResult(if (ok) SessionResult.RESULT_SUCCESS else SessionError.ERROR_BAD_VALUE))
                            }
                            future
                        }

                        ACTION_TOGGLE_PLAYLIST_REPEAT -> {
                            val repeatOn = player.repeatMode != Player.REPEAT_MODE_ALL
                            player.repeatMode = if (repeatOn) Player.REPEAT_MODE_ALL else Player.REPEAT_MODE_OFF
                            refreshNowPlayingCommandButtons()
                            Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                        }

                        ACTION_TOGGLE_PLAYLIST_SHUFFLE -> {
                            player.shuffleModeEnabled = !player.shuffleModeEnabled
                            refreshNowPlayingCommandButtons()
                            Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                        }

                        ACTION_PLAYLIST_NEXT_MIX -> {
                            if (player.hasNextMediaItem()) {
                                player.seekToNextMediaItem()
                                Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                            } else {
                                Futures.immediateFuture(SessionResult(SessionError.ERROR_BAD_VALUE))
                            }
                        }

                        else -> Futures.immediateFuture(SessionResult(SessionError.ERROR_NOT_SUPPORTED))
                    }
                }
        }

        session = MediaLibraryService.MediaLibrarySession.Builder(this, player, callback)
            .setSessionActivity(pendingIntent)
            .build()
        refreshNowPlayingCommandButtons()

        // Load last saved "now playing" so notification isn't empty right after service start
        loadCachedNowPlaying()
        // Equalizer prefs + init when audio session becomes available
        loadEqPrefs()

        // Reset artwork cache when switching between Live stream and Podcast/Mixshows
        player.addListener(object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                // Remember what is playing so media resumption / Android Auto reconnect can restore it.
                mediaItem?.mediaId?.takeIf { it.isNotBlank() }?.let { saveLastPlayedMediaId(it) }
                // Clear cached artwork when switching items to avoid "sticking" covers between Live and Podcast/Mixshows.
                val uri = mediaItem?.localConfiguration?.uri?.toString().orEmpty()

                // Media3 updates the notification/lockscreen metadata by replacing the current MediaItem
                // with the SAME URI but updated MediaMetadata (see updateNowPlayingMetadata()).
                // On some devices this triggers onMediaItemTransition with REASON_PLAYLIST_CHANGED.
                // If we clear caches (and currentTrackTitle) in that case, we can create a feedback loop:
                // metadata update -> transition -> clear title -> broadcast update -> metadata update...
                if (uri.isNotBlank() && uri == lastTransitionUri &&
                    reason == Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED
                ) {
                    return
                }
                lastTransitionUri = uri

                if (isLiveStreamUri(uri)) {
                    liveArtworkBitmap = null
                    currentLiveTrackLikesCount = 0
                    currentTrackLikedInSession = false
                    currentTrackInAnyPlaylist = false
                    // Don't inherit podcast artworkUri into live cache.
                    // Keep the last known liveArtworkUrl (it will be refreshed by polling) or clear if you prefer:
                    // liveArtworkUrl = liveArtworkUrl
                    currentTrackTitle = ""
                } else {
                    podcastArtworkBitmap = null
                    podcastArtworkUrl = mediaItem?.mediaMetadata?.artworkUri?.toString()?.takeIf { it.isNotBlank() }
                }

                // For on-demand items, fetch artwork bytes and attach to MediaMetadata so Android Auto reliably shows covers.
                serviceScope.launch {
                    ensureArtworkDataForCurrentItem()
                }
                refreshNowPlayingCommandButtons()

                /* no-op: MediaSessionService notification */
            }

            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                lastAudioSessionId = audioSessionId
                initDynamicsIfPossible(audioSessionId)
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (isPlaying) {
                    val sid = try { (player as? ExoPlayer)?.audioSessionId ?: 0 } catch (_: Throwable) { 0 }
                    initDynamicsIfPossible(sid)
                    applyEqToDynamicsProcessing()
                }
                refreshNowPlayingCommandButtons()
            }

            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                // Hold audio focus while the stream should play (Android Auto routes media audio by
                // focus); release it otherwise. Best-effort: a denial does not stop playback.
                if (playWhenReady) requestAudioFocusBestEffort() else abandonAudioFocusBestEffort()
            }

            override fun onMetadata(metadata: Metadata) {
                val currentUri = player.currentMediaItem?.localConfiguration?.uri?.toString().orEmpty()
                if (!isLiveStreamUri(currentUri)) return

                for (i in 0 until metadata.length()) {
                    val entry = metadata[i]
                    if (entry is IcyInfo) {
                        val title = entry.title?.trim().orEmpty()
                        if (title.isNotBlank()) {
                            handleLiveTrackUpdate(title)
                        }
                    }
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                // A blocked Shoutcast port / broken HTTPS chain must not leave the car with silence:
                // retry the live stream on its next URL (see STREAM_*_URLS).
                if (tryFallbackStreamUrl(error)) return
            }
        })


        registerTrackReceiver()
        startSongPolling()
    }

    @UnstableApi
    private suspend fun buildNowPlayingCommandButtons(): ImmutableList<CommandButton> {
        val current = player.currentMediaItem ?: return ImmutableList.of()
        val uri = current.localConfiguration?.uri?.toString().orEmpty()
        val mediaId = current.mediaId.orEmpty()
        val isPlaylistTrack = mediaId.startsWith(MEDIA_ID_PLAYLIST_TRACK_PREFIX)
        if (isLiveStreamUri(uri) && !isPlaylistTrack) {
            currentLiveTrackLikesCount = maxOf(currentLiveTrackLikesCount, resolveCurrentTrackLikesCount())
            currentTrackInAnyPlaylist = isCurrentTrackInAnyPlaylist()

            val likeButton = CommandButton.Builder(CommandButton.ICON_UNDEFINED)
                // VD-2: white icon set (the car UI colorizes it); the state is shown by the shape.
                .setCustomIconResId(if (currentTrackLikedInSession) R.drawable.ic_auto_heart_filled_white else R.drawable.ic_auto_heart_outline_white)
                // The car UI shows the display name next to the icon: a bare "0" looked broken.
                .setDisplayName(if (currentLiveTrackLikesCount > 0) "Like $currentLiveTrackLikesCount" else "Like")
                .setSessionCommand(SessionCommand(ACTION_LIKE_CURRENT, Bundle.EMPTY))
                .build()

            val addButton = CommandButton.Builder(CommandButton.ICON_UNDEFINED)
                // VD-2: white icon set; "added" is a check mark instead of the orange accent.
                .setCustomIconResId(if (currentTrackInAnyPlaylist) R.drawable.ic_auto_playlist_added_white else R.drawable.ic_auto_playlist_add_white)
                .setDisplayName("Add to playlist")
                .setSessionCommand(SessionCommand(ACTION_ADD_CURRENT_TO_DEFAULT_PLAYLIST, Bundle.EMPTY))
                .build()

            return ImmutableList.of(likeButton, addButton)
        }

        if (!isPlaylistTrack) return ImmutableList.of()

        val shuffleButton = CommandButton.Builder(CommandButton.ICON_UNDEFINED)
            .setCustomIconResId(if (player.shuffleModeEnabled) R.drawable.ic_auto_shuffle_orange else R.drawable.ic_auto_shuffle_white)
            .setDisplayName("Shuffle")
            .setSessionCommand(SessionCommand(ACTION_TOGGLE_PLAYLIST_SHUFFLE, Bundle.EMPTY))
            .build()

        val repeatButton = CommandButton.Builder(CommandButton.ICON_UNDEFINED)
            .setCustomIconResId(if (player.repeatMode == Player.REPEAT_MODE_ALL) R.drawable.ic_auto_repeat_orange else R.drawable.ic_auto_repeat_white)
            .setDisplayName("Repeat playlist")
            .setSessionCommand(SessionCommand(ACTION_TOGGLE_PLAYLIST_REPEAT, Bundle.EMPTY))
            .build()

        return ImmutableList.of(shuffleButton, repeatButton)
    }

    @UnstableApi
    private fun refreshNowPlayingCommandButtons() {
        if (!::session.isInitialized) return
        serviceScope.launch {
            val buttons = buildNowPlayingCommandButtons()
            runCatching { session.setCustomLayout(buttons) }
        }
    }

    /**
     * Root children are folders (browsable), not the streams themselves: Android Automotive OS
     * builds the tabs of its media app from browsable children only (with a flat list of playable
     * leaves the app shows "Media isn't available for this list"). Android Auto browses the same
     * tree, one tap deeper.
     *
     * The public sections of the phone app (Mix Shows, Top 40) are exposed here as well, so the car
     * experience matches what the app / its Play listing offers (Criteria EP-1).
     */
    private fun buildRootChildren(): List<MediaItem> {
        val out = mutableListOf<MediaItem>()
        out += stationsRootItem
        out += mixShowsRootItem
        out += top40RootItem
        if (PlaylistStore.getToken(this)?.isNotBlank() == true) out += playlistRootItem
        return out
    }

    private suspend fun buildPlaylistBrowseItems(): List<MediaItem> {
        val (playlists, defaultId) = fetchPlaylistsForAuto()
        return playlists.map { playlist ->
            val title = if (playlist.id == defaultId || playlist.isDefault || playlist.name.trim().equals("default", ignoreCase = true)) "Main" else playlist.name
            MediaItem.Builder()
                .setMediaId(MEDIA_ID_PLAYLIST_PREFIX + playlist.id)
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(title)
                        .setArtist("Luga Radio")
                        .setIsBrowsable(true)
                        .setIsPlayable(false)
                        .build()
                )
                .build()
        }
    }

    private suspend fun buildPlaylistChildItems(playlistId: String): List<MediaItem> {
        val (playlists, _) = fetchPlaylistsForAuto()
        val playlistNameRaw = playlists.firstOrNull { it.id == playlistId }?.name ?: return emptyList()
        val playlistName = normalizePlaylistDisplayName(playlistNameRaw)
        val tracks = fetchPlaylistTracksForAuto(playlistId)
        if (tracks.isEmpty()) return emptyList()

        val out = mutableListOf<MediaItem>()
        out += MediaItem.Builder()
            .setMediaId(MEDIA_ID_PLAYLIST_PLAY_PREFIX + playlistId)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle("Play ${playlistName}")
                    .setArtist("Playlist")
                    .setIsBrowsable(false)
                    .setIsPlayable(true)
                    .build()
            )
            .build()

        if (!playlistNameRaw.trim().equals("MixShows", ignoreCase = true)) {
            val currentArt = player.currentMediaItem?.mediaMetadata?.artworkUri
            val addCurrentMd = MediaMetadata.Builder()
                .setTitle("Add current track to ${playlistName}")
                .setArtist("Playlist")
                .setIsBrowsable(false)
                .setIsPlayable(true)
            if (currentArt != null) addCurrentMd.setArtworkUri(currentArt)
            out += MediaItem.Builder()
                .setMediaId(MEDIA_ID_PLAYLIST_ADD_CURRENT_PREFIX + playlistId)
                .setMediaMetadata(addCurrentMd.build())
                .build()
        }

        tracks.forEachIndexed { index, track ->
            buildPlaylistTrackMediaItem(playlistId, playlistName, track, index, offlineOnly = !isOnlineForAuto())?.let { out += it }
        }
        return out
    }

    /**
     * Mix Shows / podcasts (main.txt, public - the same list the phone app's MixShows/Podcast
     * screens show), newest first. No artwork lookups here: 40+ network calls would push the car
     * browse list over the 10 s content-load limit; the cover is resolved when an episode starts.
     */
    private suspend fun buildMixShowEpisodeItems(limit: Int = MIXSHOWS_LIST_LIMIT): List<MediaItem> {
        // Site parity: only mixes whose mp3 still exists on the server (col4 != "removed"); archived
        // rows stay in main.txt for the likes total but are not offered for playback.
        val episodes = runCatching { PodcastMainRepository.loadVisibleCached() }.getOrDefault(emptyList())
            .sortedWith(
                compareByDescending<PodcastMainRepository.Episode> { it.epochMs ?: Long.MIN_VALUE }
                    .thenByDescending { it.dateRaw }
            )
        return episodes.take(limit).mapNotNull { buildMixShowEpisodeItem(it) }
    }

    private fun buildMixShowEpisodeItem(episode: PodcastMainRepository.Episode): MediaItem? {
        val title = episode.title.trim()
        if (title.isBlank()) return null
        val uri = buildAutoPlaylistTrackUri(isMixShows = true, style = "mixshow", rawTitle = title) ?: return null
        return MediaItem.Builder()
            .setMediaId(MEDIA_ID_MIXSHOW_EPISODE_PREFIX + episode.fileName.trim())
            .setUri(uri)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(title)
                    .setArtist("Mix Shows")
                    .setAlbumTitle("Luga Radio")
                    .setIsBrowsable(false)
                    .setIsPlayable(true)
                    .build()
            )
            .build()
    }

    /** Top 40 chart (base.txt / top40 feed, public), in chart order. */
    private suspend fun buildTop40Items(): List<MediaItem> {
        val index = runCatching { Top40Repository().loadTop40Keys() }.getOrNull() ?: Top40Repository.Top40Index.EMPTY
        return index.entries.mapIndexedNotNull { position, entry -> buildTop40Item(entry, position) }
    }

    private fun buildTop40Item(entry: Top40Repository.Top40Entry, position: Int): MediaItem? {
        val raw = entry.rawTitle.trim()
        if (raw.isBlank()) return null
        val uri = buildAutoPlaylistTrackUri(isMixShows = false, style = entry.style, rawTitle = raw) ?: return null
        val (artist, title) = splitArtistTitle(raw)
        return MediaItem.Builder()
            .setMediaId(MEDIA_ID_TOP40_TRACK_PREFIX + raw)
            .setUri(uri)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(title.ifBlank { raw })
                    .setArtist(artist.ifBlank { "Top 40" })
                    .setAlbumTitle("Top 40")
                    .setTrackNumber(position + 1)
                    .setIsBrowsable(false)
                    .setIsPlayable(true)
                    .build()
            )
            .build()
    }

    /** Queue that starts at [mediaId] and wraps around, so Next/Prev work in the car. */
    private fun queueStartingFrom(items: List<MediaItem>, mediaId: String): List<MediaItem> {
        if (items.isEmpty()) return emptyList()
        val index = items.indexOfFirst { it.mediaId == mediaId }
        if (index <= 0) return items
        return items.subList(index, items.size) + items.subList(0, index)
    }

    private suspend fun resolveLibraryItem(mediaId: String): MediaItem? {
        if (mediaId == "root") return libraryRootItem
        if (mediaId == MEDIA_ID_STATIONS_ROOT) return stationsRootItem
        if (mediaId == MEDIA_ID_MIXSHOWS_ROOT) return mixShowsRootItem
        if (mediaId == MEDIA_ID_TOP40_ROOT) return top40RootItem
        if (mediaId == MEDIA_ID_PLAYLISTS_ROOT) return playlistRootItem
        if (mediaId.startsWith(MEDIA_ID_MIXSHOW_EPISODE_PREFIX)) {
            val fileName = mediaId.removePrefix(MEDIA_ID_MIXSHOW_EPISODE_PREFIX)
            val episode = runCatching { PodcastMainRepository.loadAllCached() }.getOrDefault(emptyList())
                .firstOrNull { it.fileName.trim() == fileName }
            return episode?.let { buildMixShowEpisodeItem(it) }
        }
        if (mediaId.startsWith(MEDIA_ID_TOP40_TRACK_PREFIX)) {
            val raw = mediaId.removePrefix(MEDIA_ID_TOP40_TRACK_PREFIX)
            val index = runCatching { Top40Repository().loadTop40Keys() }.getOrNull() ?: Top40Repository.Top40Index.EMPTY
            val position = index.entries.indexOfFirst { it.rawTitle.trim() == raw }
            if (position < 0) return null
            return buildTop40Item(index.entries[position], position)
        }
        streamLibraryItems.firstOrNull { it.mediaId == mediaId }?.let { return it }
        if (mediaId.startsWith(MEDIA_ID_PLAYLIST_PREFIX)) {
            return buildPlaylistBrowseItems().firstOrNull { it.mediaId == mediaId }
        }
        if (mediaId.startsWith(MEDIA_ID_PLAYLIST_PLAY_PREFIX)) {
            val playlistId = mediaId.removePrefix(MEDIA_ID_PLAYLIST_PLAY_PREFIX)
            return buildPlaylistChildItems(playlistId).firstOrNull { it.mediaId == mediaId }
        }
        if (mediaId.startsWith(MEDIA_ID_PLAYLIST_ADD_CURRENT_PREFIX)) {
            val playlistId = mediaId.removePrefix(MEDIA_ID_PLAYLIST_ADD_CURRENT_PREFIX)
            return buildPlaylistChildItems(playlistId).firstOrNull { it.mediaId == mediaId }
        }
        if (mediaId.startsWith(MEDIA_ID_PLAYLIST_TRACK_PREFIX)) {
            val parts = mediaId.removePrefix(MEDIA_ID_PLAYLIST_TRACK_PREFIX).split("::", limit = 2)
            if (parts.size != 2) return null
            val playlistId = parts[0]
            val externalId = parts[1]
            val (playlists, _) = fetchPlaylistsForAuto()
            val playlistNameRaw = playlists.firstOrNull { it.id == playlistId }?.name ?: return null
            val playlistName = normalizePlaylistDisplayName(playlistNameRaw)
            val tracks = fetchPlaylistTracksForAuto(playlistId)
            val index = tracks.indexOfFirst { it.externalId == externalId }
            if (index < 0) return null
            return buildPlaylistTrackMediaItem(playlistId, playlistName, tracks[index], index)
        }
        return null
    }

    private fun futureLibraryResultItem(block: suspend () -> MediaItem?): ListenableFuture<LibraryResult<MediaItem>> {
        val future = SettableFuture.create<LibraryResult<MediaItem>>()
        serviceScope.launch {
            try {
                val item = block()
                if (item != null) future.set(LibraryResult.ofItem(item, null))
                else future.set(LibraryResult.ofError(SessionError.ERROR_BAD_VALUE))
            } catch (t: Throwable) {
                future.setException(t)
            }
        }
        return future
    }

    private fun futureLibraryResultList(
        params: MediaLibraryService.LibraryParams?,
        block: suspend () -> List<MediaItem>
    ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
        val future = SettableFuture.create<LibraryResult<ImmutableList<MediaItem>>>()
        serviceScope.launch {
            try {
                future.set(LibraryResult.ofItemList(ImmutableList.copyOf(block()), params))
            } catch (t: Throwable) {
                future.setException(t)
            }
        }
        return future
    }

    private suspend fun resolveRequestedMediaItems(requested: MediaItem): List<MediaItem> {
        val mediaId = requested.mediaId
        streamLibraryItems.firstOrNull { it.mediaId == mediaId }?.let { return listOf(it) }
        if (mediaId.startsWith(MEDIA_ID_MIXSHOW_EPISODE_PREFIX)) {
            return queueStartingFrom(buildMixShowEpisodeItems(), mediaId)
        }
        if (mediaId.startsWith(MEDIA_ID_TOP40_TRACK_PREFIX)) {
            return queueStartingFrom(buildTop40Items(), mediaId)
        }
        if (mediaId.startsWith(MEDIA_ID_PLAYLIST_PLAY_PREFIX)) {
            return buildPlaylistPlayableQueue(mediaId.removePrefix(MEDIA_ID_PLAYLIST_PLAY_PREFIX))
        }
        if (mediaId.startsWith(MEDIA_ID_PLAYLIST_ADD_CURRENT_PREFIX)) {
            val playlistId = mediaId.removePrefix(MEDIA_ID_PLAYLIST_ADD_CURRENT_PREFIX)
            addCurrentPlayingTrackToPlaylist(playlistId)
            return emptyList()
        }
        if (mediaId.startsWith(MEDIA_ID_PLAYLIST_TRACK_PREFIX)) {
            val parts = mediaId.removePrefix(MEDIA_ID_PLAYLIST_TRACK_PREFIX).split("::", limit = 2)
            if (parts.size == 2) {
                return buildPlaylistQueueStartingFromTrack(parts[0], parts[1])
            }
            return resolveLibraryItem(mediaId)?.let { listOf(it) } ?: emptyList()
        }
        return resolveLibraryItem(mediaId)?.takeIf { it.localConfiguration?.uri != null }?.let { listOf(it) } ?: emptyList()
    }

    /** Media3 / Android Auto request the browse tree page by page (page 0 when all items fit). */
    private fun <T> pageOf(items: List<T>, page: Int, pageSize: Int): List<T> {
        if (pageSize <= 0) return items
        val from = page.coerceAtLeast(0) * pageSize
        if (from >= items.size) return emptyList()
        return items.subList(from, minOf(items.size, from + pageSize))
    }

    /**
     * Fallback for a [MediaItem] request that did not resolve to a library id: the assistant's
     * `playFromSearch()` ("play <query> on Luga Radio") arrives as a MediaItem with an empty
     * mediaId, no URI and only `requestMetadata.searchQuery`.
     */
    private fun resolveFallbackMediaItems(requested: MediaItem): List<MediaItem> {
        val query = listOfNotNull(
            requested.requestMetadata?.searchQuery,
            requested.mediaId,
            requested.mediaMetadata.title?.toString()
        ).firstOrNull { it.isNotBlank() }.orEmpty()
        return listOf(pickStreamForQuery(query))
    }

    /** Best live stream for a free-text query: "lq"/"low"/"128" -> LQ, everything else -> HQ. */
    private fun pickStreamForQuery(query: String): MediaItem {
        val q = query.trim().lowercase()
        val wantsLq = q.contains("lq") || q.contains("low") || q.contains("128") || q.contains("light")
        return if (wantsLq) streamLibraryItems.first { it.mediaId == "stream_lq" }
        else streamLibraryItems.first { it.mediaId == "stream_hq" }
    }

    /**
     * Search used by the car UI search box and the assistant: the live streams plus, when the user
     * is signed in, the playlists whose name matches (their tracks are browsable from there).
     */
    private suspend fun searchLibrary(query: String): List<MediaItem> {
        val q = normalizeKey(query)
        if (q.isBlank()) return streamLibraryItems
        val tokens = q.split(" ").filter { it.isNotBlank() }
        val out = mutableListOf<MediaItem>()

        for (item in streamLibraryItems) {
            val haystack = normalizeKey(
                listOfNotNull(
                    item.mediaMetadata.title?.toString(),
                    item.mediaMetadata.artist?.toString(),
                    item.mediaId
                ).joinToString(" ")
            )
            if (haystack.contains(q) || tokens.all { haystack.contains(it) }) out += item
        }

        // Mix Shows / Top 40: both lists are cached, so the search stays fast (DR-3: <= 10 s).
        if (out.size < SEARCH_RESULT_LIMIT) {
            val episodes = runCatching { PodcastMainRepository.loadVisibleCached() }.getOrDefault(emptyList())
            for (episode in episodes) {
                if (out.size >= SEARCH_RESULT_LIMIT) break
                val haystack = normalizeKey(episode.title)
                if (haystack.isBlank()) continue
                if (!haystack.contains(q) && !tokens.all { haystack.contains(it) }) continue
                buildMixShowEpisodeItem(episode)?.let { out += it }
            }
        }
        if (out.size < SEARCH_RESULT_LIMIT) {
            val index = runCatching { Top40Repository().loadTop40Keys() }.getOrNull()
                ?: Top40Repository.Top40Index.EMPTY
            index.entries.forEachIndexed { position, entry ->
                if (out.size >= SEARCH_RESULT_LIMIT) return@forEachIndexed
                val haystack = normalizeKey(entry.rawTitle)
                if (haystack.isBlank()) return@forEachIndexed
                if (!haystack.contains(q) && !tokens.all { haystack.contains(it) }) return@forEachIndexed
                buildTop40Item(entry, position)?.let { out += it }
            }
        }

        if (PlaylistStore.getToken(this)?.isNotBlank() == true) {
            val (playlists, _) = fetchPlaylistsForAuto()
            for (playlist in playlists) {
                val title = normalizePlaylistDisplayName(playlist.name)
                if (!normalizeKey(title).contains(q)) continue
                out += MediaItem.Builder()
                    .setMediaId(MEDIA_ID_PLAYLIST_PREFIX + playlist.id)
                    .setMediaMetadata(
                        MediaMetadata.Builder()
                            .setTitle(title)
                            .setArtist("Luga Radio")
                            .setIsBrowsable(true)
                            .setIsPlayable(false)
                            .build()
                    )
                    .build()
            }
        }
        return out
    }

    /** Queue restored by [onPlaybackResumption] (media resumption / Auto reconnect). */
    private suspend fun resolveResumptionQueue(): List<MediaItem> {
        val last = prefs().getString(KEY_LAST_MEDIA_ID, null)?.trim().orEmpty()
        if (last.isBlank()) return emptyList()
        if (last.startsWith(MEDIA_ID_MIXSHOW_EPISODE_PREFIX)) {
            val queue = queueStartingFrom(buildMixShowEpisodeItems(), last)
            if (queue.isNotEmpty()) return queue
        }
        if (last.startsWith(MEDIA_ID_TOP40_TRACK_PREFIX)) {
            val queue = queueStartingFrom(buildTop40Items(), last)
            if (queue.isNotEmpty()) return queue
        }
        if (last.startsWith(MEDIA_ID_PLAYLIST_TRACK_PREFIX)) {
            val parts = last.removePrefix(MEDIA_ID_PLAYLIST_TRACK_PREFIX).split("::", limit = 2)
            if (parts.size == 2) {
                val queue = buildPlaylistQueueStartingFromTrack(parts[0], parts[1])
                if (queue.isNotEmpty()) return queue
            }
        }
        return resolveLibraryItem(last)
            ?.takeIf { it.localConfiguration?.uri != null }
            ?.let { listOf(it) }
            ?: emptyList()
    }

    private fun saveLastPlayedMediaId(mediaId: String) {
        if (mediaId.isBlank()) return
        val p = prefs()
        if (p.getString(KEY_LAST_MEDIA_ID, null) == mediaId) return
        p.edit().putString(KEY_LAST_MEDIA_ID, mediaId).apply()
    }

    private suspend fun buildPlaylistPlayableQueue(playlistId: String): List<MediaItem> {
        val (playlists, _) = fetchPlaylistsForAuto()
        val playlistNameRaw = playlists.firstOrNull { it.id == playlistId }?.name ?: return emptyList()
        val playlistName = normalizePlaylistDisplayName(playlistNameRaw)
        val tracks = fetchPlaylistTracksForAuto(playlistId)
        val offlineOnly = !isOnlineForAuto()
        return tracks.mapIndexedNotNull { index, track ->
            buildPlaylistTrackMediaItem(playlistId, playlistName, track, index, offlineOnly = offlineOnly)
        }
    }

    private suspend fun buildPlaylistQueueStartingFromTrack(
        playlistId: String,
        externalId: String
    ): List<MediaItem> {
        val fullQueue = buildPlaylistPlayableQueue(playlistId)
        if (fullQueue.isEmpty()) return emptyList()
        val selectedIndex = fullQueue.indexOfFirst { it.mediaId.endsWith("::" + externalId) }
        if (selectedIndex <= 0) return fullQueue
        val head = fullQueue.subList(selectedIndex, fullQueue.size)
        val tail = fullQueue.subList(0, selectedIndex)
        return head + tail
    }

    private fun isOnlineForAuto(): Boolean {
        return try {
            val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } catch (_: Throwable) {
            true
        }
    }

    private fun loadOfflineTrackUriFromCache(externalId: String): Uri? {
        if (externalId.isBlank()) return null
        val raw = getSharedPreferences(OFFLINE_PREF, Context.MODE_PRIVATE)
            .getString(externalId, null)
            ?.trim()
            .orEmpty()
        if (raw.isBlank()) return null
        val uri = runCatching { Uri.parse(raw) }.getOrNull() ?: return null
        return try {
            when (uri.scheme) {
                "file" -> if (File(uri.path ?: "").exists()) uri else null
                else -> uri
            }
        } catch (_: Throwable) {
            null
        }
    }

    private suspend fun buildPlaylistTrackMediaItem(
        playlistId: String,
        playlistName: String,
        track: PlaylistApi.PlaylistTrack,
        index: Int,
        offlineOnly: Boolean = false
    ): MediaItem? {
        val name = track.name?.trim().orEmpty()
        if (name.isBlank()) return null
        val isMixShows = playlistName.trim().equals("MixShows", ignoreCase = true)
        val repo = if (isMixShows) autoMixShowsRepo else autoBaseRepo
        val meta = runCatching { repo.getMetaFor(name) }.getOrNull()
        val raw0 = meta?.rawTitle?.trim().takeIf { !it.isNullOrBlank() } ?: name
        val raw = raw0.replace(MP3_EXT_ICASE_REGEX, "")
        val style = if (isMixShows) "mixshow" else meta?.style?.trim().orEmpty().ifBlank { track.style?.trim().orEmpty().ifBlank { "trance" } }
        val remotePlayUri = buildAutoPlaylistTrackUri(isMixShows, style, raw) ?: return null
        val offlineUri = loadOfflineTrackUriFromCache(track.externalId.trim())
        if (offlineOnly && offlineUri == null) return null
        val playUri = offlineUri?.takeIf { offlineOnly } ?: Uri.parse(remotePlayUri)
        val (artist, title) = splitArtistTitle(raw)
        val artworkUri = resolveAutoArtworkUri(isMixShows, name, artist, title)

        val extras = Bundle().apply {
            putLong(
                EXTRA_DOWNLOAD_STATUS,
                if (offlineUri != null) DOWNLOAD_STATUS_DOWNLOADED else DOWNLOAD_STATUS_NOT_DOWNLOADED
            )
            if (offlineUri != null) putBoolean("lradio.offline_available", true)
        }

        val mdBuilder = MediaMetadata.Builder()
            .setTitle(title.ifBlank { raw })
            .setArtist(artist.ifBlank { if (isMixShows) "MixShow" else "Playlist" })
            .setAlbumTitle(playlistName)
            .setTrackNumber(index + 1)
            .setIsBrowsable(false)
            .setIsPlayable(true)
            .setExtras(extras)
        if (!artworkUri.isNullOrBlank()) {
            runCatching { Uri.parse(artworkUri) }.getOrNull()?.let { mdBuilder.setArtworkUri(it) }
        }

        return MediaItem.Builder()
            .setMediaId(MEDIA_ID_PLAYLIST_TRACK_PREFIX + playlistId + "::" + track.externalId.trim())
            .setUri(playUri)
            .setMediaMetadata(mdBuilder.build())
            .build()
    }

    private suspend fun resolveAutoArtworkUri(
        isMixShows: Boolean,
        rawName: String,
        artist: String,
        title: String
    ): String? {
        // 1) MixShows: the site show cover (img/shows/<author>.jpg) first.
        if (isMixShows) {
            runCatching { AirBaseShowRepository.findShowArtworkUrlByTrackTitle(rawName) }
                .getOrNull()?.takeIf { it.isNotBlank() }?.let { return it }
        }
        // 2) Site cover database, 3) internet (show artwork + iTunes), 4) null -> station logo.
        val trackName = rawName.ifBlank { listOf(artist, title).filter { it.isNotBlank() }.joinToString(" - ") }
        return runCatching {
            CoverRepository.resolveCached(this, trackName, artist, title)
        }.getOrNull()
    }

    private fun normalizePlaylistDisplayName(name: String): String {
        val trimmed = name.trim()
        return if (trimmed.equals("default", ignoreCase = true)) "Main" else trimmed
    }

    private fun PlaylistStore.PlaylistTrackCacheEntry.toApiTrack(): PlaylistApi.PlaylistTrack {
        return PlaylistApi.PlaylistTrack(
            externalId = externalId,
            position = 0,
            name = name,
            likes = null,
            style = style
        )
    }

    private suspend fun fetchPlaylistsForAuto(): Pair<List<PlaylistStore.PlaylistCacheEntry>, String?> {
        val token = PlaylistStore.getToken(this)
        if (token.isNullOrBlank()) return PlaylistStore.loadCachedPlaylists(this)

        if (!isOnlineForAuto()) {
            return PlaylistStore.loadCachedPlaylists(this)
        }

        val remote = runCatching { playlistApi.listPlaylists(token) }.getOrNull()
        if (remote != null) {
            PlaylistStore.saveCachedPlaylists(this, remote.first, remote.second)
            return remote.first.map {
                PlaylistStore.PlaylistCacheEntry(
                    id = it.id,
                    name = it.name,
                    isDefault = it.isDefault
                )
            } to remote.second
        }

        return PlaylistStore.loadCachedPlaylists(this)
    }

    private suspend fun fetchPlaylistTracksForAuto(playlistId: String): List<PlaylistApi.PlaylistTrack> {
        val token = PlaylistStore.getToken(this)
        if (token.isNullOrBlank()) {
            return PlaylistStore.loadCachedPlaylistTracks(this, playlistId).map { it.toApiTrack() }
        }

        if (!isOnlineForAuto()) {
            return PlaylistStore.loadCachedPlaylistTracks(this, playlistId).map { it.toApiTrack() }
        }

        val remote = runCatching { playlistApi.getPlaylistTracks(token, playlistId) }.getOrNull()
        if (remote != null) {
            PlaylistStore.saveCachedPlaylistTracks(this, playlistId, remote)
            return remote
        }

        return PlaylistStore.loadCachedPlaylistTracks(this, playlistId).map { it.toApiTrack() }
    }

    private fun buildAutoPlaylistTrackUri(isMixShows: Boolean, style: String, rawTitle: String): String? {
        var filename = rawTitle.trim()
        if (filename.isBlank()) return null
        if (!filename.lowercase().endsWith(".mp3")) filename += ".mp3"
        val encoded = Uri.encode(filename)
        return if (isMixShows) {
            "http://lradio.in/mp3_lradio/main/podcast/$encoded"
        } else {
            val safeStyle = style.trim().ifBlank { "trance" }
            "http://lradio.in/mp3_lradio/main/base/$safeStyle/$encoded"
        }
    }

    private data class CurrentTrackActionInfo(
        val catalogName: String,
        val externalId: String
    )

    private suspend fun resolveCurrentTrackActionInfo(): CurrentTrackActionInfo? {
        val current = player.currentMediaItem ?: return null
        val uri = current.localConfiguration?.uri?.toString().orEmpty()

        val catalogName = when {
            isLiveStreamUri(uri) -> {
                val title = currentTrackTitle.ifBlank { current.mediaMetadata.title?.toString().orEmpty() }.trim()
                if (title.isBlank()) return null
                val meta = runCatching { autoBaseRepo.getMetaFor(title) }.getOrNull()
                meta?.rawTitle?.trim().takeIf { !it.isNullOrBlank() } ?: title
            }
            else -> {
                val artist = current.mediaMetadata.artist?.toString().orEmpty().trim()
                val title = current.mediaMetadata.title?.toString().orEmpty().trim()
                val combined = listOf(artist, title).filter { it.isNotBlank() }.joinToString(" - ").trim()
                    .ifBlank { current.mediaMetadata.title?.toString().orEmpty().trim() }
                if (combined.isBlank()) return null
                val repo = if (isPodcastOrMixshowUri(uri)) autoMixShowsRepo else autoBaseRepo
                val meta = runCatching { repo.getMetaFor(combined) }.getOrNull()
                meta?.rawTitle?.trim().takeIf { !it.isNullOrBlank() } ?: combined
            }
        }

        val externalId = current.mediaId.takeIf { it.startsWith(MEDIA_ID_PLAYLIST_TRACK_PREFIX) }
            ?.substringAfterLast("::")
            ?.takeIf { it.isNotBlank() }
            ?: PlaylistIds.externalIdFromName(catalogName)

        return CurrentTrackActionInfo(catalogName = catalogName, externalId = externalId)
    }

    private suspend fun likeCurrentPlayingTrack(): Boolean {
        val info = resolveCurrentTrackActionInfo() ?: return false
        return runCatching { sendTrackLike(info.catalogName, delta = 1).ok }.getOrDefault(false)
    }

    private suspend fun resolveCurrentTrackLikesCount(): Int {
        val current = player.currentMediaItem ?: return 0
        val uri = current.localConfiguration?.uri?.toString().orEmpty()
        if (!isLiveStreamUri(uri)) return 0

        val info = resolveCurrentTrackActionInfo() ?: return 0
        return runCatching { autoBaseRepo.getMetaFor(info.catalogName)?.likes ?: 0 }.getOrDefault(0)
    }

    private fun normalizePlaylistTrackNameForCompare(name: String): String {
        return name.trim()
            .replace(MP3_EXT_ICASE_REGEX, "")
            .replace("–", "-")
            .replace("—", "-")
            .replace(BRACKETS_REGEX, " ")
            .replace(NON_ALNUM_REGEX, " ")
            .replace(SPACES_REGEX, " ")
            .lowercase()
            .trim()
    }

    private fun playlistTrackMatchesCurrent(track: PlaylistApi.PlaylistTrack, info: CurrentTrackActionInfo): Boolean {
        val ext = track.externalId.trim()
        if (ext.isNotBlank() && ext == info.externalId) return true
        val currentName = normalizePlaylistTrackNameForCompare(info.catalogName)
        if (currentName.isBlank()) return false
        val trackName = normalizePlaylistTrackNameForCompare(track.name.orEmpty())
        if (trackName.isBlank()) return false
        return trackName == currentName || trackName.contains(currentName) || currentName.contains(trackName)
    }

    private suspend fun isCurrentTrackInAnyPlaylist(): Boolean {
        val token = PlaylistStore.getToken(this) ?: return false
        val info = resolveCurrentTrackActionInfo() ?: return false
        val pair = runCatching { playlistApi.listPlaylists(token) }.getOrNull() ?: return false
        val playlists = pair.first
        pair.second?.let { PlaylistStore.setDefaultPlaylistId(this, it) }
        for (playlist in playlists) {
            val tracks = runCatching { playlistApi.getPlaylistTracks(token, playlist.id) }.getOrDefault(emptyList())
            if (tracks.any { playlistTrackMatchesCurrent(it, info) }) return true
        }
        return false
    }

    private suspend fun addCurrentPlayingTrackToDefaultPlaylist(): Boolean {
        val token = PlaylistStore.getToken(this) ?: return false
        val pair = runCatching { playlistApi.listPlaylists(token) }.getOrNull() ?: return false
        val playlistId = pair.second ?: PlaylistStore.getDefaultPlaylistId(this)
        if (playlistId.isNullOrBlank()) return false
        PlaylistStore.setDefaultPlaylistId(this, playlistId)
        return addResolvedTrackToPlaylist(playlistId)
    }

    private suspend fun addCurrentPlayingTrackToPlaylist(playlistId: String): Boolean {
        return addResolvedTrackToPlaylist(playlistId)
    }

    private suspend fun addResolvedTrackToPlaylist(playlistId: String): Boolean {
        val token = PlaylistStore.getToken(this) ?: return false
        val info = resolveCurrentTrackActionInfo() ?: return false

        val ok = runCatching {
            playlistApi.addTrack(token, playlistId, externalId = info.externalId, name = info.catalogName)
        }.getOrDefault(false)
        if (!ok) return false

        val tracks = runCatching { playlistApi.getPlaylistTracks(token, playlistId) }.getOrDefault(emptyList())
        val order = buildList {
            add(info.externalId)
            tracks.forEach { if (it.externalId != info.externalId) add(it.externalId) }
        }
        runCatching { playlistApi.reorder(token, playlistId, order) }
        return true
    }

    private fun prefs() = getSharedPreferences(MAIN_CACHE_PREFS, Context.MODE_PRIVATE)

    private fun loadEqPrefs() {
        val p = getSharedPreferences(EQ_PREFS, Context.MODE_PRIVATE)
        eqEnabled = p.getBoolean(EQ_ENABLED, true)
        val raw = p.getString(EQ_LEVELS, null)
        eqLevelsMb = parseIntArray(raw, 10) ?: IntArray(10)
    }

    private fun saveEqPrefs() {
        val p = getSharedPreferences(EQ_PREFS, Context.MODE_PRIVATE)
        p.edit()
            .putBoolean(EQ_ENABLED, eqEnabled)
            .putString(EQ_LEVELS, eqLevelsMb.joinToString(","))
            .apply()
    }

    private fun parseIntArray(raw: String?, size: Int): IntArray? {
        if (raw.isNullOrBlank()) return null
        val parts = raw.split(",")
        if (parts.isEmpty()) return null
        val arr = IntArray(size)
        for (i in 0 until minOf(size, parts.size)) {
            arr[i] = parts[i].toIntOrNull() ?: 0
        }
        return arr
    }

// ----------------------------------------------------------------------
// DynamicsProcessing (reflection-based, tolerant to SDK/OEM API differences)
// ----------------------------------------------------------------------
private var dynamicsProcessing: Any? = null
    private var lastAudioSessionId: Int = 0

private fun releaseDynamicsProcessing() {
    val dp = dynamicsProcessing ?: return
    try {
        dp.javaClass.getMethod("release").invoke(dp)
    } catch (_: Throwable) {}
    dynamicsProcessing = null
}

private fun initDynamicsIfPossible(audioSessionId: Int) {
        Log.d(TAG_EQ, "initDynamicsIfPossible(audioSessionId=$audioSessionId, eqEnabled=$eqEnabled)")
        if (!eqEnabled) {
            // EQ is disabled -> keep audio chain untouched
            releaseDynamicsProcessing()
            return
        }
    releaseDynamicsProcessing()
    try {
        val dpCls = Class.forName("android.media.audiofx.DynamicsProcessing")
        val cfg = buildDynamicsConfigOrNull(preEqInUse = true, preEqBandCount = 10, channelCount = 2) ?: return
        val cfgCls = Class.forName("android.media.audiofx.DynamicsProcessing\$Config")

        // Prefer constructor (int priority, int audioSession, Config)
        val ctor = dpCls.constructors.firstOrNull { c ->
            val p = c.parameterTypes
            p.size == 3 &&
                (p[0] == Int::class.javaPrimitiveType || p[0] == Int::class.java) &&
                (p[1] == Int::class.javaPrimitiveType || p[1] == Int::class.java) &&
                p[2].name == cfgCls.name
        } ?: return

        val dp = ctor.newInstance(0, audioSessionId, cfg)
        dynamicsProcessing = dp

        try {
            dpCls.getMethod("setEnabled", Boolean::class.javaPrimitiveType).invoke(dp, true)
        } catch (_: Throwable) {
            try {
                dpCls.methods.firstOrNull { it.name == "setEnabled" && it.parameterTypes.size == 1 }?.invoke(dp, true)
            } catch (_: Throwable) {}
        }

        applyEqToDynamicsProcessing()
    } catch (_: Throwable) {
        dynamicsProcessing = null
    }
}


private fun buildDynamicsConfigOrNull(preEqInUse: Boolean, preEqBandCount: Int, channelCount: Int): Any? {
    // Build a Config that uses ONLY PreEq (no MBC/PostEQ/Limiter) to avoid "sound changes by default".
    return try {
        val builderCls = Class.forName("android.media.audiofx.DynamicsProcessing\$Config\$Builder")

        fun tryCtorSignature(): Any? {
            for (c in builderCls.constructors.sortedByDescending { it.parameterTypes.size }) {
                val p = c.parameterTypes
                try {
                    // Look for the official 9-arg signature:
                    // (int variant, int channelCount, boolean preEqInUse, int preEqBands,
                    //  boolean mbcInUse, int mbcBands, boolean postEqInUse, int postEqBands,
                    //  boolean limiterInUse)
                    if (p.size == 9 &&
                        (p[0] == Int::class.javaPrimitiveType || p[0] == Int::class.java) &&
                        (p[1] == Int::class.javaPrimitiveType || p[1] == Int::class.java) &&
                        (p[2] == Boolean::class.javaPrimitiveType || p[2] == Boolean::class.java) &&
                        (p[3] == Int::class.javaPrimitiveType || p[3] == Int::class.java) &&
                        (p[4] == Boolean::class.javaPrimitiveType || p[4] == Boolean::class.java) &&
                        (p[5] == Int::class.javaPrimitiveType || p[5] == Int::class.java) &&
                        (p[6] == Boolean::class.javaPrimitiveType || p[6] == Boolean::class.java) &&
                        (p[7] == Int::class.javaPrimitiveType || p[7] == Int::class.java) &&
                        (p[8] == Boolean::class.javaPrimitiveType || p[8] == Boolean::class.java)
                    ) {
                        return c.newInstance(
                            0, // variant
                            channelCount,
                            preEqInUse,
                            preEqBandCount,
                            false, // mbcInUse
                            0,     // mbcBands
                            false, // postEqInUse
                            0,     // postEqBands
                            false  // limiterInUse
                        )
                    }
                } catch (_: Throwable) {}
            }
            return null
        }

        fun tryBestEffortCtor(): Any? {
            // Fallback: try "best effort" by filling args by type order.
            val ctors = builderCls.constructors.sortedByDescending { it.parameterTypes.size }
            for (c in ctors) {
                val p = c.parameterTypes
                try {
                    val args = ArrayList<Any?>()
                    for (t in p) {
                        args.add(
                            when {
                                t == Int::class.javaPrimitiveType || t == Int::class.java -> 0
                                t == Boolean::class.javaPrimitiveType || t == Boolean::class.java -> false
                                t == Float::class.javaPrimitiveType || t == Float::class.java -> 0f
                                t == Double::class.javaPrimitiveType || t == Double::class.java -> 0.0
                                t == Long::class.javaPrimitiveType || t == Long::class.java -> 0L
                                else -> null
                            }
                        )
                    }
                    // try to map: variant + channelCount (if 2+ ints at start)
                    val intIdx = p.indices.filter { p[it] == Int::class.javaPrimitiveType || p[it] == Int::class.java }
                    if (intIdx.isNotEmpty()) {
                        // assume first int is variant if we have many params, else channelCount
                        if (p.size >= 2) {
                            args[intIdx[0]] = 0
                            if (intIdx.size >= 2) args[intIdx[1]] = channelCount
                        } else {
                            args[intIdx[0]] = channelCount
                        }
                    }
                    // set first boolean we see to preEqInUse, next ones to false
                    val boolIdx = p.indices.filter { p[it] == Boolean::class.javaPrimitiveType || p[it] == Boolean::class.java }
                    if (boolIdx.isNotEmpty()) args[boolIdx[0]] = preEqInUse
                    // set the first int after that boolean to preEqBandCount if possible
                    if (boolIdx.isNotEmpty()) {
                        val after = boolIdx[0] + 1
                        val nextInt = (after until p.size).firstOrNull { p[it] == Int::class.javaPrimitiveType || p[it] == Int::class.java }
                        if (nextInt != null) args[nextInt] = preEqBandCount
                    }
                    return c.newInstance(*args.toTypedArray())
                } catch (_: Throwable) {}
            }
            return null
        }

        val builder = tryCtorSignature() ?: tryBestEffortCtor() ?: return null

        // Optional setter-style APIs
        try { builderCls.methods.firstOrNull { it.name == "setPreferredFrameDuration" && it.parameterTypes.size == 1 }?.invoke(builder, 10.0f) } catch (_: Throwable) {}
        try { builderCls.methods.firstOrNull { it.name == "setPreEqInUse" && it.parameterTypes.size == 1 }?.invoke(builder, preEqInUse) } catch (_: Throwable) {}
        try { builderCls.methods.firstOrNull { (it.name == "setPreEqBandCount" || it.name == "setPreEqBandNumber") && it.parameterTypes.size == 1 }?.invoke(builder, preEqBandCount) } catch (_: Throwable) {}
        // Ensure other stages disabled if setters exist
        try { builderCls.methods.firstOrNull { it.name == "setMbcInUse" && it.parameterTypes.size == 1 }?.invoke(builder, false) } catch (_: Throwable) {}
        try { builderCls.methods.firstOrNull { it.name == "setPostEqInUse" && it.parameterTypes.size == 1 }?.invoke(builder, false) } catch (_: Throwable) {}
        try { builderCls.methods.firstOrNull { it.name == "setLimiterInUse" && it.parameterTypes.size == 1 }?.invoke(builder, false) } catch (_: Throwable) {}

        builderCls.getMethod("build").invoke(builder)
    } catch (_: Throwable) {
        null
    }
}

/**
 * Best-effort EQ apply:
 * - If DynamicsProcessing supports PreEq, try to set per-band gain (dB) using reflection.
 * - If not supported, quietly no-op.
 */


private fun applyEqToDynamicsProcessing() {
    if (!eqEnabled) {
        releaseDynamicsProcessing()
        return
    }

    // Ensure DP exists (even if session=0 on some devices)
    if (dynamicsProcessing == null) {
        initDynamicsIfPossible(lastAudioSessionId)
    }

    val dp = dynamicsProcessing ?: return
    val gainsDb = FloatArray(minOf(10, eqLevelsMb.size)) { i -> eqLevelsMb[i] / 100f }

    try {
        val dpCls = dp.javaClass
        try { dpCls.getMethod("setEnabled", Boolean::class.javaPrimitiveType).invoke(dp, true) } catch (_: Throwable) {}

        // Track whether we successfully applied EQ in the reflection paths below.
        // Used to avoid redundant attempts.
        var applied = false



        // ------------------------------------------------------------
        // Path A (AOSP): getConfig -> edit per-channel bands -> setConfig
        // ------------------------------------------------------------
        try {
            val getConfig = dpCls.methods.firstOrNull { it.name == "getConfig" && it.parameterTypes.isEmpty() }
            val setConfig = dpCls.methods.firstOrNull { it.name == "setConfig" && it.parameterTypes.size == 1 }
            if (getConfig != null && setConfig != null) {
                val cfg = getConfig.invoke(dp) ?: throw IllegalStateException("getConfig returned null")
                val cfgCls = cfg.javaClass

                val getChannel = cfgCls.methods.firstOrNull {
                    (it.name == "getChannelByChannelIndex" || it.name == "getChannelByIndex") && it.parameterTypes.size == 1
                }
                val setChannel = cfgCls.methods.firstOrNull {
                    (it.name == "setChannelTo" || it.name == "setChannel") && it.parameterTypes.size >= 2
                }

                if (getChannel != null) {
                    var anyChannel = false
                    for (ch in 0..7) { // probe up to 8 channels, stop when null/exception
                        val channel = try { getChannel.invoke(cfg, ch) } catch (_: Throwable) { null }
                        if (channel == null) {
                            if (ch >= 1) break
                            else continue
                        }
                        anyChannel = true
                        val chCls = channel.javaClass

                        val getBand = chCls.methods.firstOrNull { it.name == "getPreEqBandByBandIndex" && it.parameterTypes.size == 1 }
                            ?: chCls.methods.firstOrNull { it.name == "getPreEqBand" && it.parameterTypes.size == 1 }
                        val setBand = chCls.methods.firstOrNull { it.name == "setPreEqBandByBandIndex" && it.parameterTypes.size >= 2 }
                            ?: chCls.methods.firstOrNull { it.name == "setPreEqBand" && it.parameterTypes.size >= 2 }

                        if (getBand != null) {
                            for (i in gainsDb.indices) {
                                val band = try { getBand.invoke(channel, i) } catch (_: Throwable) { null } ?: continue
                                val bandCls = band.javaClass
                                val setGain = bandCls.methods.firstOrNull { it.name == "setGain" && it.parameterTypes.size == 1 }
                                if (setGain != null) {
                                    try { setGain.invoke(band, gainsDb[i]) } catch (_: Throwable) {}
                                }
                                if (setBand != null) {
                                    try {
                                        when (setBand.parameterTypes.size) {
                                            3 -> setBand.invoke(channel, i, band, true)
                                            2 -> setBand.invoke(channel, i, band)
                                            else -> setBand.invoke(channel, band)
                                        }
                                    } catch (_: Throwable) {}
                                }
                            }
                            if (setChannel != null) {
                                try {
                                    when (setChannel.parameterTypes.size) {
                                        3 -> setChannel.invoke(cfg, ch, channel, true)
                                        2 -> setChannel.invoke(cfg, ch, channel)
                                        else -> setChannel.invoke(cfg, channel)
                                    }
                                } catch (_: Throwable) {}
                            }
                        }
                    }

                    if (anyChannel) {
                        setConfig.invoke(dp, cfg)
                        applied = true
                    }
                }
            }
        } catch (_: Throwable) {}

        // ------------------------------------------------------------
        // Path B (OEM): getPreEqByChannelIndex -> modify -> setPreEq*
        // ------------------------------------------------------------
        if (!applied) {
            try {
                val getterByCh = dpCls.methods.firstOrNull { it.name == "getPreEqByChannelIndex" && it.parameterTypes.size == 1 }
                val getterNoCh = dpCls.methods.firstOrNull { it.name == "getPreEq" && it.parameterTypes.isEmpty() }
                val setterCandidates = dpCls.methods.filter { it.name == "setPreEqByChannelIndex" || it.name == "setPreEq" }

                if (getterByCh != null) {
                    for (ch in 0..7) {
                        val preEq = try { getterByCh.invoke(dp, ch) } catch (_: Throwable) { null }
                        if (preEq == null) {
                            if (ch >= 1) break
                            else continue
                        }
                        val preEqCls = preEq.javaClass
                        val setBandGainDirect = preEqCls.methods.firstOrNull {
                            (it.name == "setBandGain" || it.name == "setBandLevel") && it.parameterTypes.size == 2
                        }

                        for (i in gainsDb.indices) {
                            if (setBandGainDirect != null) {
                                try { setBandGainDirect.invoke(preEq, i, gainsDb[i]) } catch (_: Throwable) {}
                            } else {
                                val band = preEqCls.methods.firstOrNull { it.name == "getBand" && it.parameterTypes.size == 1 }?.invoke(preEq, i)
                                if (band != null) {
                                    val bandCls = band.javaClass
                                    val setGain = bandCls.methods.firstOrNull { it.name == "setGain" && it.parameterTypes.size == 1 }
                                    if (setGain != null) {
                                        try { setGain.invoke(band, gainsDb[i]) } catch (_: Throwable) {}
                                    }
                                }
                            }
                        }

                        // push back per channel if possible
                        for (m in setterCandidates) {
                            try {
                                when (m.parameterTypes.size) {
                                    3 -> { m.invoke(dp, ch, preEq, true); break }
                                    2 -> {
                                        if (m.parameterTypes[0] == Int::class.javaPrimitiveType || m.parameterTypes[0] == Int::class.java) {
                                            m.invoke(dp, ch, preEq); break
                                        } else {
                                            m.invoke(dp, preEq, true); break
                                        }
                                    }
                                    1 -> { m.invoke(dp, preEq); break }
                                }
                            } catch (_: Throwable) {}
                        }
                    }
                } else if (getterNoCh != null) {
                    val preEq = getterNoCh.invoke(dp)
                    if (preEq != null) {
                        val preEqCls = preEq.javaClass
                        val setBandGainDirect = preEqCls.methods.firstOrNull {
                            (it.name == "setBandGain" || it.name == "setBandLevel") && it.parameterTypes.size == 2
                        }
                        for (i in gainsDb.indices) {
                            if (setBandGainDirect != null) {
                                try { setBandGainDirect.invoke(preEq, i, gainsDb[i]) } catch (_: Throwable) {}
                            }
                        }
                        for (m in setterCandidates) {
                            try {
                                when (m.parameterTypes.size) {
                                    2 -> { m.invoke(dp, preEq, true); break }
                                    1 -> { m.invoke(dp, preEq); break }
                                }
                            } catch (_: Throwable) {}
                        }
                    }
                }

                // no-op: best-effort EQ application
            } catch (_: Throwable) {}
        }

        // If nothing applied, leave DP enabled (some OEM paths still affect sound), but no crash.
    } catch (_: Throwable) {}
}

    private fun splitArtistTitle(full: String): Pair<String, String> {
        val s = full.trim()
        if (s.isBlank()) return "" to ""
        val parts = s.split(" - ", limit = 2)
        return if (parts.size == 2) parts[0].trim() to parts[1].trim() else "" to s
    }



    private fun normalizeKey(s: String): String =
        s.trim()
            .replace("\u00A0", " ")
            .replace(SPACES_REGEX, " ")
            .lowercase()

    private fun loadCachedNowPlaying() {
        val p = prefs()
        liveNowKey = p.getString(KEY_NOW_KEY, "") ?: ""
        liveArtworkUrl = p.getString(KEY_NOW_ART_URL, null)?.takeIf { it.isNotBlank() }
    }

    private fun saveCachedNowPlaying(nowKey: String, artworkUrl: String?) {
        prefs().edit()
            .putString(KEY_NOW_KEY, nowKey)
            .putString(KEY_NOW_ART_URL, artworkUrl ?: "")
            .apply()
    }


    private fun handleLiveTrackUpdate(
        rawTitle: String,
        triggerArtworkRefresh: Boolean = true,
        preferredArtworkUrl: String? = null,
        allowWhenIdleFromMain: Boolean = false
    ) {
        val title = sanitizeIcyTitle(rawTitle)
        if (title.isBlank() || !shouldDisplayTrack(title)) return

        val currentUri = player.currentMediaItem?.localConfiguration?.uri?.toString().orEmpty()
        val canAcceptFromMainWhileIdle = allowWhenIdleFromMain && currentUri.isBlank()
        if (!isLiveStreamUri(currentUri) && !canAcceptFromMainWhileIdle) return

        val nowKey = normalizeKey(title)
        if (preferredArtworkUrl != null) {
            val normalizedArtworkUrl = preferredArtworkUrl.trim().takeIf { it.isNotBlank() }
            if (nowKey.isNotBlank()) {
                liveNowKey = nowKey
                liveArtworkUrl = normalizedArtworkUrl
                saveCachedNowPlaying(nowKey, normalizedArtworkUrl)
            }
            if (!normalizedArtworkUrl.isNullOrBlank()) {
                liveArtworkBitmap = null
            }
        }

        if (title != currentTrackTitle) {
            currentTrackTitle = title
            // IMPORTANT: do not switch to the fallback radio logo immediately.
            // Keep the previous artwork visible while we resolve the next cover,
            // then apply/broadcast the new artwork once it is actually found.
            updateNowPlayingMetadata(title, liveArtworkBitmap)
            refreshNowPlayingCommandButtons()
        } else if (!preferredArtworkUrl.isNullOrBlank()) {
            updateNowPlayingMetadata(title, liveArtworkBitmap)
            refreshNowPlayingCommandButtons()
        }

        if (triggerArtworkRefresh && preferredArtworkUrl.isNullOrBlank()) {
            serviceScope.launch {
                refreshNowPlayingArtworkIfNeeded(title)
            }
        }
    }

    private fun registerTrackReceiver() {
        trackReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                if (intent?.action != ACTION_UPDATE_TRACK) return
                handleLiveTrackUpdate(
                    rawTitle = intent.getStringExtra(EXTRA_TRACK_TITLE).orEmpty(),
                    preferredArtworkUrl = intent.getStringExtra(EXTRA_ARTWORK_URL),
                    allowWhenIdleFromMain = true
                )
            }
        }

        androidx.core.content.ContextCompat.registerReceiver(
            this,
            trackReceiver,
            IntentFilter(ACTION_UPDATE_TRACK),
            androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED
        )
    }

    

private fun isPodcastOrMixshowUri(uri: String): Boolean {
    val u = uri.lowercase()
    return u.contains("/mp3_lradio/main/podcast/")
}

private fun isLiveStreamUri(uri: String): Boolean {
    // Live stream endpoints (HQ/LQ): Shoutcast ports and the HTTPS fallback of the web player.
    return uri.contains("91.200.41.23:8000") || uri.contains("91.200.41.23:8002") ||
        uri.contains("91.200.41.23:8443/192/") || uri.contains("91.200.41.23:8443/128/")
}

private fun shouldDisplayTrack(title: String): Boolean {
        val t = title.lowercase()
        return !(
            t.contains("perebivka") ||
                t.contains("short") ||
                t.contains("chas")
            )
    }

    private fun startSongPolling() {
        if (songPollFuture != null) return

        songPollFuture = songPollExecutor.scheduleWithFixedDelay(
            {
                // Only do background comparison/updates when actually streaming (playing)
                if (!player.isPlaying) return@scheduleWithFixedDelay

                val currentUri = player.currentMediaItem?.localConfiguration?.uri?.toString().orEmpty()
                if (!isLiveStreamUri(currentUri)) return@scheduleWithFixedDelay

                val titleRaw = fetchCurrentSongTitle() ?: return@scheduleWithFixedDelay
                mainHandler.post {
                    handleLiveTrackUpdate(titleRaw)
                }
            },
            0L,
            SONG_POLL_INTERVAL_SECONDS,
            TimeUnit.SECONDS
        )
    }

    private suspend fun refreshNowPlayingArtworkIfNeeded(trackTitle: String) {
        // If we're playing a podcast episode, do NOT override its metadata with radio polling.
        val currentUri = player.currentMediaItem?.localConfiguration?.uri?.toString().orEmpty()
        // If we are not playing the live radio stream (e.g., podcast/mixshow), do NOT override its metadata with radio polling.
        if (!isLiveStreamUri(currentUri)) return

        val nowKey = normalizeKey(trackTitle)
        if (nowKey.isBlank()) return

        // Only re-fetch artwork when title changed compared to our cached base
        if (nowKey == liveNowKey && liveArtworkBitmap != null) {
            // Still ensure session metadata is up to date
            updateNowPlayingMetadata(trackTitle, liveArtworkBitmap)
            refreshNowPlayingCommandButtons()
            return
        }

        if (liveArtworkRefreshInFlightKey == nowKey) return
        liveArtworkRefreshInFlightKey = nowKey

        try {
            val (artist, title) = splitArtistTitle(trackTitle)

            val artworkUrl = runCatching {
                // Site cover database → internet (show artwork + iTunes) → null (station logo).
                CoverRepository.resolveCached(this, trackTitle, artist, title)
            }.getOrNull()
            liveNowKey = nowKey
            liveArtworkUrl = artworkUrl
            liveArtworkBitmap = null // will be reloaded

            // Persist so Main screen can show it instantly even offline
            saveCachedNowPlaying(nowKey, artworkUrl)

            // Download bitmap for lock screen / notification large icon
            val bmp = withContext(Dispatchers.IO) {
                if (artworkUrl.isNullOrBlank()) null else downloadBitmap(artworkUrl)
            }
            // Guard: title may have changed while artwork was downloading. Don't apply stale cover.
            if (normalizeKey(currentTrackTitle) != nowKey) return
            liveArtworkBitmap = bmp

            // Update lock screen (MediaSession metadata) + refresh notification icon
            updateNowPlayingMetadata(trackTitle, bmp)
            refreshNowPlayingCommandButtons()
            /* no-op: MediaSessionService notification */
        } finally {
            if (liveArtworkRefreshInFlightKey == nowKey) {
                liveArtworkRefreshInFlightKey = null
            }
        }
    }

    /**
     * Retries the current live stream on its next URL when playback fails (e.g. a network that
     * blocks the Shoutcast ports 8000/8002, or a TLS problem on the HTTPS mirror). Keeps the car
     * from sitting in silence: Android Auto review requires the app to be able to play the radio.
     */
    private fun tryFallbackStreamUrl(error: PlaybackException): Boolean {
        val current = player.currentMediaItem ?: return false
        val currentUrl = current.localConfiguration?.uri?.toString().orEmpty()
        if (!isLiveStreamUri(currentUrl)) return false
        val isLq = currentUrl.contains(":8002") || currentUrl.contains("/128/")
        val urls = if (isLq) STREAM_LQ_URLS else STREAM_HQ_URLS
        val position = urls.indexOfFirst { it == currentUrl }
        if (position < 0 || position + 1 >= urls.size) return false
        val nextUrl = urls[position + 1]
        Log.w(TAG, "stream error (${error.errorCodeName}), retrying on $nextUrl")
        return runCatching {
            val wasPlaying = player.playWhenReady
            val updated = current.buildUpon().setUri(nextUrl).build()
            player.replaceMediaItem(player.currentMediaItemIndex, updated)
            player.prepare()
            if (wasPlaying) player.play()
            true
        }.getOrDefault(false)
    }

    private fun updateNowPlayingMetadata(trackTitle: String, artwork: Bitmap?) {
        val current = player.currentMediaItem ?: return
        val uri = current.localConfiguration?.uri ?: return

        // Avoid replacing the media item if the metadata hasn't changed.
        // Replacing the MediaItem can fire onMediaItemTransition() which, on some OEM ROMs,
        // leads to a rapid notification update loop ("Media noti enqueue rate ... Shedding").
        val currentMd = current.mediaMetadata
        val currentArtist = currentMd.artist?.toString().orEmpty()
        val currentTitle = currentMd.title?.toString().orEmpty()
        val currentArtUri = currentMd.artworkUri?.toString().orEmpty()
        val hasArtData = try { currentMd.artworkData != null } catch (_: Throwable) { false }

        val targetArtUri = liveArtworkUrl?.takeIf { it.isNotBlank() }.orEmpty()
        val cleanedTitle = sanitizeIcyTitle(trackTitle)
        val sameCore = (currentTitle == cleanedTitle) && (currentArtist == "Lugaradio")
        val sameArtwork = when {
            artwork != null -> hasArtData // bitmap path uses artworkData
            targetArtUri.isNotBlank() -> currentArtUri == targetArtUri
            else -> hasArtData // fallback logo uses artworkData
        }
        if (sameCore && sameArtwork) return

        val builder = MediaMetadata.Builder()
            .setTitle(cleanedTitle)
            .setArtist("Lugaradio")
            // The live stream is a playable, non-browsable leaf: keep the flags, the car UI reads
            // them from the current item's metadata.
            .setIsPlayable(true)
            .setIsBrowsable(false)

        // For live stream we attach artwork to MediaMetadata so OneUI can render it.
        // IMPORTANT: do NOT force the fallback logo into artworkData if we have a real artwork URL but the bitmap
        // hasn't been downloaded yet — otherwise the card may stay on the logo forever.
        when {
            artwork != null && !artwork.isRecycled -> {
                val bytes = bitmapToArtworkBytes(artwork)
                if (bytes != null) {
                    builder.setArtworkData(bytes, MediaMetadata.PICTURE_TYPE_FRONT_COVER)
                }
            }
            !liveArtworkUrl.isNullOrBlank() -> {
                builder.setArtworkUri(Uri.parse(liveArtworkUrl))
            }
            else -> {
                val fbBytes = fallbackArtworkBytes
                if (fbBytes != null) {
                    builder.setArtworkData(fbBytes, MediaMetadata.PICTURE_TYPE_FRONT_COVER)
                }
            }
        }

        val updated = MediaItem.Builder()
            // Keep the media id: Android Auto / media resumption identify the playing item by it
            // (rebuilding the item with a null id made the car lose track of the current stream).
            .setMediaId(current.mediaId)
            .setUri(uri)
            .setMediaMetadata(builder.build())
            .build()

        try {
            player.replaceMediaItem(player.currentMediaItemIndex, updated)
        } catch (_: Exception) {
            // Fallback: do nothing
        }
    }

    /**
     * Artwork payload for `MediaMetadata.artworkData` (notification / lock screen / Android Auto).
     * Covers are photos: JPEG at quality 88 is 20-40x smaller than the PNG used before
     * (1.5-2.5 MB per 1200 px cover), while the station logo keeps PNG for its transparency.
     */
    private fun bitmapToArtworkBytes(bitmap: Bitmap): ByteArray? {
        return try {
            val asPng = bitmap.hasAlpha()
            val out = ByteArrayOutputStream(64 * 1024)
            bitmap.compress(
                if (asPng) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG,
                if (asPng) 100 else 88,
                out
            )
            out.toByteArray()
        } catch (_: Throwable) {
            null
        }
    }

    /** Downscales a decoded cover to at most [maxPx] on its longest side and frees the source. */
    private fun scaleArtwork(src: Bitmap, maxPx: Int): Bitmap {
        val maxSide = maxOf(src.width, src.height)
        if (maxSide <= maxPx) return src
        val scale = maxPx.toFloat() / maxSide
        val w = (src.width * scale).toInt().coerceAtLeast(1)
        val h = (src.height * scale).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(src, w, h, true)
        if (scaled !== src) src.recycle()
        return scaled
    }

    private fun downloadBitmap(urlStr: String): Bitmap? {
        return try {
            val url = URL(urlStr)
            val conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 6000
                readTimeout = 6000
                doInput = true
            }
            val raw = conn.inputStream.use { BitmapFactory.decodeStream(it) } ?: return null
            scaleArtwork(raw, ARTWORK_MAX_PX)
        } catch (_: Throwable) {
            null
        }
    }

    private fun stopSongPolling() {
        songPollFuture?.cancel(true)
        songPollFuture = null
    }

    private fun fetchCurrentSongTitle(): String? {
        return try {
            val url = URL(CURRENT_SONG_URL)
            val conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 4000
                readTimeout = 4000
                requestMethod = "GET"
                setRequestProperty("Accept", "text/plain")
            }
            conn.inputStream.bufferedReader().use { it.readText().trim() }
        } catch (_: Exception) {
            null
        }
    }

    private fun unregisterTrackReceiver() {
        trackReceiver?.let {
            try {
                unregisterReceiver(it)
            } catch (_: Exception) {
            }
        }
        trackReceiver = null
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibraryService.MediaLibrarySession? = session

    override fun onDestroy() {
        unregisterTrackReceiver()
        stopSongPolling()
        abandonAudioFocusBestEffort()
        bitmapExecutor.shutdownNow()
        songPollExecutor.shutdownNow()
        serviceScope.coroutineContext.cancel()
        session.release()
        player.release()
        super.onDestroy()
    }
    /**
     * Убираем префикс станции из ICY title.
     *
     * Встречаются варианты:
     * - "LUGA RADIO\\ Artist - Title"
     * - "LUGARADIO\\ Artist - Title"
     * - "LUGA  RADIO - Artist - Title"
     */
    private fun sanitizeIcyTitle(raw: String): String {
        val s = raw.trim()
        if (s.isBlank()) return s

        // Fast check: starts with LUGA RADIO (with/without spaces)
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


}

/**
 * Media id of a mix (Mix Shows episode) for a client-set MediaItem. The session resolves this id
 * into the Mix Shows queue starting from that episode (resolveRequestedMediaItems); without it
 * the session cannot recognise the item and falls back to the live stream.
 */

