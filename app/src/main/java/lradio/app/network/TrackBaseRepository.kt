package lradio.app.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets

/**
 * Track DB:
 *   http://lradio.in/data/base.txt
 * Columns separated by '|':
 *   0 track title
 *   1 likes (weight)
 *   2 addedAt (unix seconds)
 *   3 style (trance/house/...)
 */
class TrackBaseRepository(
    private val baseUrl: String = "http://lradio.in/data/base.txt"
) {

    data class TrackMeta(
        val rawTitle: String,
        val likes: Int,
        val addedAtUnix: Long?,
        val style: String
    )

    private val cacheTtlMs: Long = 5 * 60 * 1000

    private companion object {
        // Precompiled once: normalizeKey() runs for every track row on each recomposition.
        val MP3_TAIL_REGEX = Regex("(?i)\\.mp3\\s*$")
        val DASH_SPACES_REGEX = Regex("\\s*-\\s*")
        val SPACES_REGEX = Regex("\\s+")
    }

    @Volatile private var cacheAtMs: Long = 0
    @Volatile private var cached: Map<String, TrackMeta> = emptyMap()

    /**
     * Load and cache the whole DB.
     *
     * Useful when we need aggregate metrics (e.g., sum of likes across a MixShow episodes list).
     * If network fetch fails, returns whatever is already cached.
     */
    suspend fun loadAllMetas(force: Boolean = false): Map<String, TrackMeta> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val map = cached
        if (!force && map.isNotEmpty() && (now - cacheAtMs) < cacheTtlMs) {
            return@withContext map
        }

        val text = runCatching { fetchText(baseUrl) }.getOrNull().orEmpty()
        if (text.isBlank()) return@withContext map

        val parsed = parse(text)
        cached = parsed
        cacheAtMs = now
        parsed
    }

    suspend fun getMetaFor(trackTitle: String, force: Boolean = false): TrackMeta? = withContext(Dispatchers.IO) {
        val key = normalizeKey(trackTitle)
        if (key.isBlank()) return@withContext null

        val now = System.currentTimeMillis()
        val map = cached
        if (!force && map.isNotEmpty() && (now - cacheAtMs) < cacheTtlMs) {
            return@withContext map[key] ?: findFuzzy(map, key)
        }

        val parsed = loadAllMetas(force = true)

        parsed[key] ?: findFuzzy(parsed, key)
    }

    private fun findFuzzy(map: Map<String, TrackMeta>, key: String): TrackMeta? {
        if (key.isBlank() || map.isEmpty()) return null

        // Sometimes base.txt contains an extra prefix/suffix (e.g., file naming),
        // so exact normalized key doesn't match. Try a cheap fuzzy match:
        // - if a DB key contains our key OR our key contains a DB key.
        // Pick the longest overlap.
        var best: TrackMeta? = null
        var bestScore = 0
        for ((k, meta) in map) {
            val score = when {
                k == key -> Int.MAX_VALUE
                k.contains(key) -> key.length
                key.contains(k) -> k.length
                else -> 0
            }
            if (score > bestScore) {
                bestScore = score
                best = meta
            }
        }
        return best
    }

    private fun parse(text: String): Map<String, TrackMeta> {
        val out = HashMap<String, TrackMeta>(2048)
        text.lineSequence()
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .forEach { line ->
                val parts = line.split('|')
                val rawTitle = parts.getOrNull(0)?.trim().orEmpty()
                if (rawTitle.isBlank()) return@forEach

                val likes = parts.getOrNull(1)
                    ?.trim()
                    ?.replace(',', '.')
                    ?.toDoubleOrNull()
                    ?.toInt() ?: 0

                val addedAtUnix = parts.getOrNull(2)?.trim()?.toLongOrNull()
                val style = parts.getOrNull(3)?.trim().orEmpty()

                val key = normalizeKey(rawTitle)
                if (key.isBlank()) return@forEach

                out[key] = TrackMeta(
                    rawTitle = rawTitle,
                    likes = likes,
                    addedAtUnix = addedAtUnix,
                    style = style
                )
            }
        return out
    }

    private fun fetchText(urlStr: String): String {
        val url = URL(urlStr)
        val conn = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 7000
            readTimeout = 7000
            requestMethod = "GET"
            setRequestProperty("Accept", "text/plain,*/*")
            setRequestProperty("User-Agent", "Mozilla/5.0")
        }
        return conn.inputStream.use { it.readBytes().toString(StandardCharsets.UTF_8) }
    }

    private fun normalizeKey(s: String): String {
        // Base.txt titles are not always formatted the same way as the "Now Playing" title.
        // Common differences we normalize here:
        //  - underscores instead of spaces
        //  - optional ".mp3" suffix
        //  - different dash characters and spacing around '-'
        //  - HTML entities
        return decodeHtmlEntities(s)
            .lowercase()
            .replace('–', '-')
            .replace('—', '-')
            .replace('_', ' ')
            .replace(MP3_TAIL_REGEX, "")
            .replace(DASH_SPACES_REGEX, "-")
            .replace(SPACES_REGEX, " ")
            .trim()
    }

    private fun decodeHtmlEntities(s: String): String {
        return s
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&nbsp;", " ")
            .trim()
    }
}
