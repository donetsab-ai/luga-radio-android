package lradio.app.network

import android.content.Context

/**
 * Track cover priority:
 *   1) the site's cover database - admin-uploaded / approved covers (data/covers manifest via
 *      track_covers.php),
 *   2) online artwork lookup (show artwork + iTunes) through ArtworkRepository,
 *   3) nothing -> null, the UI / notification shows its placeholder (station logo).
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
     * Resolve a cover URL: the site's cover database first (an approved cover always wins), then the
     * online lookup (show artwork + iTunes through ArtworkRepository), then null so the UI shows the
     * default picture.
     */
    suspend fun resolve(context: Context, trackName: String, artist: String = "", title: String = ""): String? {
        // 1) Site cover database (track_covers.php manifest). loadManifest() is cached for
        //    MANIFEST_TTL_MS and keeps the last good manifest when the request fails.
        runCatching { loadManifest(context) }
        coverForTrackName(trackName)?.let { return it }
        if (artist.isNotBlank() || title.isNotBlank()) {
            coverForTrackName("$artist - $title")?.let { return it }
        }

        // 2) Internet lookup (high resolution: iTunes URLs are upgraded to 1200 px).
        if (artist.isNotBlank() || title.isNotBlank()) {
            runCatching { ArtworkRepository.findArtworkUrlHighRes(artist, title) }
                .getOrNull()?.takeIf { it.isNotBlank() }?.let { return it }
            runCatching { ArtworkRepository.findArtworkUrl(artist, title) }
                .getOrNull()?.takeIf { it.isNotBlank() }?.let { return it }
        }

        // 3) Nothing found -> null: callers show the placeholder (station logo).
        return null
    }

    /**
     * Buffered cover lookup for the main page: the result (including "no cover") is stored in an
     * in-memory map for the whole session, so the list never re-queries the internet for the same
     * track again. Order: site cover database → internet (show artwork + iTunes) → null (placeholder).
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
