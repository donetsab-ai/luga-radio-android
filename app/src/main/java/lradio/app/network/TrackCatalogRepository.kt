package lradio.app.network

import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets

/**
 * Track catalog from data/base.txt: name|likes|added_ts|genre|flag (flag "inactive" = mp3 missing).
 * Used by search and the track page (site 7.9 / TRACK_BASE.md).
 */
data class CatalogTrack(
    val rawTitle: String,
    val likes: Int,
    val addedAtUnix: Long?,
    val genre: String,
    val inactive: Boolean
) {
    val key: String get() = TrackCatalogRepository.normalize(rawTitle)
    val displayTitle: String get() = TrackCatalogRepository.stripMp3(rawTitle)
    val artist: String get() = TrackCatalogRepository.artistOf(rawTitle)
    val trackTitle: String get() = TrackCatalogRepository.titleOf(rawTitle)
}

object TrackCatalogRepository {
    private const val URL_HTTPS = "https://lradio.in/data/base.txt"
    private const val URL_HTTP = "http://lradio.in/data/base.txt"
    private const val CACHE_TTL_MS = 5 * 60 * 1000L

    @Volatile private var cached: List<CatalogTrack> = emptyList()
    @Volatile private var cacheAtMs: Long = 0L

    // Precompiled: normalize() runs for every row of every track list on each recomposition.
    private val MP3_TAIL_REGEX = Regex("(?i)\\.mp3\\s*$")
    private val MP3_EXT_REGEX = Regex("(?i)\\.mp3$")
    private val DASH_SPACES_REGEX = Regex("\\s*-\\s*")
    private val SPACES_REGEX = Regex("\\s+")
    private val APOSTROPHES_REGEX = Regex("[’'`´’]")
    private val NON_ALNUM_REGEX = Regex("[^\\p{L}\\p{N}]+")

    fun normalize(s: String): String =
        s.trim()
            .lowercase()
            .replace('–', '-')
            .replace('—', '-')
            .replace('_', ' ')
            .replace(MP3_TAIL_REGEX, "")
            .replace(DASH_SPACES_REGEX, "-")
            .replace(SPACES_REGEX, " ")
            .trim()

    fun stripMp3(s: String): String = s.trim().replace(MP3_EXT_REGEX, "").trim()

    fun artistOf(raw: String): String {
        val s = stripMp3(raw)
        val parts = s.split(" - ", limit = 2)
        return if (parts.size == 2) parts[0].trim() else ""
    }

    fun titleOf(raw: String): String {
        val s = stripMp3(raw)
        val parts = s.split(" - ", limit = 2)
        return if (parts.size == 2) parts[1].trim() else s
    }

    suspend fun load(force: Boolean = false): List<CatalogTrack> {
        val now = System.currentTimeMillis()
        if (!force && cached.isNotEmpty() && now - cacheAtMs < CACHE_TTL_MS) return cached
        val text = runCatching { fetchText(URL_HTTPS) }.getOrNull().takeUnless { it.isNullOrBlank() }
            ?: runCatching { fetchText(URL_HTTP) }.getOrNull().orEmpty()
        if (text.isBlank()) return cached
        val parsed = parse(text)
        if (parsed.isNotEmpty()) {
            cached = parsed
            cacheAtMs = now
        }
        return cached
    }

    private fun fetchText(urlStr: String): String {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            connectTimeout = 8000
            readTimeout = 12000
            requestMethod = "GET"
            setRequestProperty("Accept", "text/plain,*/*")
            setRequestProperty("User-Agent", "Mozilla/5.0 (Android) LRadio")
        }
        val code = conn.responseCode
        val stream = if (code >= 400) conn.errorStream else conn.inputStream
        return stream.use { it.readBytes().toString(StandardCharsets.UTF_8) }
    }

    private fun parse(text: String): List<CatalogTrack> {
        val out = ArrayList<CatalogTrack>(2048)
        text.lineSequence().map { it.trim() }.filter { it.isNotBlank() }.forEach { line ->
            val parts = line.split('|')
            val rawTitle = parts.getOrNull(0)?.trim().orEmpty()
            if (rawTitle.isBlank()) return@forEach
            val likes = parts.getOrNull(1)?.trim()?.replace(',', '.')?.toDoubleOrNull()?.toInt() ?: 0
            val added = parts.getOrNull(2)?.trim()?.toLongOrNull()
            val genre = parts.getOrNull(3)?.trim().orEmpty()
            val flag = parts.getOrNull(4)?.trim().orEmpty()
            out += CatalogTrack(
                rawTitle = rawTitle,
                likes = likes,
                addedAtUnix = added,
                genre = genre,
                inactive = flag.equals("inactive", ignoreCase = true)
            )
        }
        return out
    }

    suspend fun search(query: String, limit: Int = 30): List<CatalogTrack> {
        val all = load()
        val q = normalize(query)
        val active = all.asSequence().filter { !it.inactive }
        if (q.isBlank()) {
            return active.sortedWith(
                compareByDescending<CatalogTrack> { it.likes }.thenByDescending { it.addedAtUnix ?: 0L }
            ).take(limit).toList()
        }
        return active.filter { it.key.contains(q) }
            .sortedWith(
                compareByDescending<CatalogTrack> { it.key.startsWith(q) }
                    .thenByDescending { it.likes }
                    .thenBy { it.displayTitle.lowercase() }
            )
            .take(limit)
            .toList()
    }

    /** Punctuation-insensitive key used for smarter matching (dashes/underscores/quotes dropped). */
    private fun looseKey(s: String): String =
        s.trim()
            .lowercase()
            .replace(MP3_TAIL_REGEX, "")
            .replace(APOSTROPHES_REGEX, "")
            .replace(NON_ALNUM_REGEX, " ")
            .replace(SPACES_REGEX, " ")
            .trim()

    /**
     * Smarter track lookup:
     *  1) exact normalized key
     *  2) punctuation-insensitive exact key
     *  3) containment (normalized, then loose)
     *  4) exact title part (after " - ")
     *  5) best token overlap (>= 60 %) when at least 2 words match
     */
    suspend fun findByName(name: String): CatalogTrack? {
        val key = normalize(name)
        if (key.isBlank()) return null
        val all = load()
        all.firstOrNull { it.key == key }?.let { return it }

        val loose = looseKey(name)
        if (loose.isNotBlank()) {
            all.firstOrNull { looseKey(it.rawTitle) == loose }?.let { return it }
        }
        all.firstOrNull { it.key.contains(key) || key.contains(it.key) }?.let { return it }
        if (loose.isNotBlank()) {
            all.firstOrNull {
                val k = looseKey(it.rawTitle)
                k.isNotBlank() && (k.contains(loose) || loose.contains(k))
            }?.let { return it }
            val titlePart = looseKey(titleOf(name))
            if (titlePart.isNotBlank()) {
                all.firstOrNull { looseKey(titleOf(it.rawTitle)) == titlePart }?.let { return it }
            }
            val words = loose.split(" ").filter { it.length > 1 }.toSet()
            if (words.isNotEmpty()) {
                var best: CatalogTrack? = null
                var bestScore = 0f
                for (t in all) {
                    val tw = looseKey(t.rawTitle).split(" ").filter { it.length > 1 }.toSet()
                    if (tw.isEmpty()) continue
                    val common = words.intersect(tw).size
                    if (common < 2) continue
                    val score = common.toFloat() / maxOf(words.size, tw.size)
                    if (score > bestScore) {
                        bestScore = score
                        best = t
                    }
                }
                if (best != null && bestScore >= 0.6f) return best
            }
        }
        return null
    }

    suspend fun similar(track: CatalogTrack, limit: Int = 10): List<CatalogTrack> {
        if (track.genre.isBlank()) return emptyList()
        return load().asSequence()
            .filter { !it.inactive && it.key != track.key && it.genre.equals(track.genre, ignoreCase = true) }
            .sortedByDescending { it.likes }
            .take(limit)
            .toList()
    }

    /** mp3 URL for a catalog track (site: mp3_lradio/main/base/<genre>/<file>). */
    fun buildTrackUrl(track: CatalogTrack): String {
        if (track.genre.equals("mixshow", ignoreCase = true)) {
            var filename = track.rawTitle.trim()
            if (!filename.lowercase().endsWith(".mp3")) filename += ".mp3"
            return "http://lradio.in/mp3_lradio/main/podcast/${SiteApi.enc(filename)}"
        }
        return buildUrl(track.rawTitle, track.genre)
    }

    fun buildUrl(titleOrFileName: String, genreRaw: String): String {
        val g = genreRaw.trim().lowercase().ifBlank { "trance" }
        var filename = titleOrFileName.trim()
        if (!filename.lowercase().endsWith(".mp3")) filename += ".mp3"
        return "http://lradio.in/mp3_lradio/main/base/$g/${SiteApi.enc(filename)}"
    }

    /** Waveform URL: mp3_lradio/main/base/<genre>/Waves/<name without .mp3>.png */
    fun buildWaveUrl(track: CatalogTrack): String? {
        val name = stripMp3(track.rawTitle)
        if (name.isBlank()) return null
        if (track.genre.equals("mixshow", ignoreCase = true)) {
            return "http://lradio.in/mp3_lradio/main/podcast/Waves/${SiteApi.enc("$name.png")}"
        }
        val g = track.genre.trim().lowercase()
        if (g.isBlank()) return null
        return "http://lradio.in/mp3_lradio/main/base/$g/Waves/${SiteApi.enc("$name.png")}"
    }
}
