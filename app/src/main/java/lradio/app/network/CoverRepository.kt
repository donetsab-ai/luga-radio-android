package lradio.app.network

import android.content.Context

/**
 * Track cover priority (site 7.20):
 *   1) admin-uploaded / approved local cover (data/covers manifest via track_covers.php)
 *   2) online artwork lookup (iTunes / show artwork) through ArtworkRepository
 */
object CoverRepository {
    @Volatile private var manifest: Map<String, String> = emptyMap()
    @Volatile private var manifestAtMs: Long = 0L
    private const val MANIFEST_TTL_MS = 30 * 60 * 1000L

    // In-memory cover buffer for the session: key = normalized track name ("" = no cover, negative cache).
    // Bounded LRU: the session can see thousands of different tracks, the strings are tiny but the
    // map used to grow without any limit.
    private val memoryCache = java.util.Collections.synchronizedMap(
        object : java.util.LinkedHashMap<String, String>(256, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?): Boolean =
                size > 500
        }
    )
    private const val NONE = "-"

    private val MP3_EXT_REGEX = Regex("(?i)\\.mp3$")
    private val SPACES_REGEX = Regex("\\s+")

    fun normalizeKey(name: String): String =
        name.trim()
            .replace(MP3_EXT_REGEX, "")
            .replace(SPACES_REGEX, " ")
            .lowercase()
            .trim()

    suspend fun loadManifest(context: Context, force: Boolean = false): Map<String, String> {
        val now = System.currentTimeMillis()
        if (!force && manifest.isNotEmpty() && now - manifestAtMs < MANIFEST_TTL_MS) return manifest
        val j = SiteApi.getJson(context, "track_covers.php").json ?: return manifest
        val obj = j.optJSONObject("covers") ?: return manifest
        val map = HashMap<String, String>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val v = obj.optString(k).trim()
            if (k.isNotBlank() && v.isNotBlank()) {
                map[normalizeKey(k)] = SiteApi.siteAbsoluteUrl(v)
            }
        }
        if (map.isNotEmpty()) {
            manifest = map
            manifestAtMs = now
        }
        return manifest
    }

    fun coverForTrackName(name: String): String? = manifest[normalizeKey(name)]

    /**
     * Resolve a cover URL: standard sources first (show artwork + iTunes through ArtworkRepository),
     * then the server cover database (track_covers.php manifest) as a fallback, then null so the UI
     * shows the default picture.
     */
    suspend fun resolve(context: Context, trackName: String, artist: String = "", title: String = ""): String? {
        if (artist.isNotBlank() || title.isNotBlank()) {
            // High-resolution lookup (iTunes URL upgraded to 1200 px) — the result is buffered in the
            // session cover cache and reused by the main cover, Track page and the Tracks played list.
            val url = runCatching { ArtworkRepository.findArtworkUrlHighRes(artist, title) }.getOrNull()
                ?: runCatching { ArtworkRepository.findArtworkUrl(artist, title) }.getOrNull()
            if (!url.isNullOrBlank()) return url
            // (findArtworkUrl is a no-op duplicate only when HighRes failed before iTunes; kept as a safety net.)
        }
        loadManifest(context)
        coverForTrackName(trackName)?.let { return it }
        if (artist.isNotBlank() || title.isNotBlank()) {
            coverForTrackName("$artist - $title")?.let { return it }
        }
        return null
    }

    /**
     * Buffered cover lookup for the main page: the result (including "no cover") is stored in an
     * in-memory map for the whole session, so the list never re-queries the internet for the same
     * track again. Order: standard sources → server cover database → null (default picture).
     */
    suspend fun resolveCached(context: Context, trackName: String, artist: String = "", title: String = ""): String? {
        val key = normalizeKey(trackName).ifBlank { normalizeKey("$artist - $title") }
        if (key.isBlank()) return null
        memoryCache[key]?.let { return if (it == NONE) null else it }
        val url = resolve(context, trackName, artist, title)
        memoryCache[key] = url?.takeIf { it.isNotBlank() } ?: NONE
        return url?.takeIf { it.isNotBlank() }
    }
}
