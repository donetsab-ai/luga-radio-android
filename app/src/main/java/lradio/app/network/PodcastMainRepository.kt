package lradio.app.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Episodes database:
 * https://lradio.in/data/main.txt
 *
 * Columns separated by '|':
 * 0 full filename (with .mp3 usually)
 * 1 likes (weight) (best-effort; can be missing)
 * 2 date/time of upload (can be unix seconds or a date-time string)
 *
 * MP3 URL pattern (spaces => %20):
 * http://lradio.in/mp3_lradio/main/podcast/<encoded filename>
 */
object PodcastMainRepository {
    private const val BASE_URL_HTTPS = "https://lradio.in/data/main.txt"
    private const val BASE_URL_HTTP = "http://lradio.in/data/main.txt"
    private const val MP3_BASE = "http://lradio.in/mp3_lradio/main/podcast/"

    private const val CACHE_TTL_MS: Long = 15 * 60 * 1000

    @Volatile private var cacheAtMs: Long = 0
    @Volatile private var cached: List<Episode> = emptyList()

    data class Episode(
        val fileName: String,  // as in db col0
        val likes: Int,        // col1 likes/weight
        val dateRaw: String,   // col2 as-is
        val epochMs: Long?,    // parsed best-effort
        // col4 == "removed": the mp3 was deleted on the server (only the last ~5 mixes per show are
        // kept as files). The row stays in main.txt so its likes still count towards the show total,
        // but the site does not list it any more (podcasts / mixshow pages).
        val removed: Boolean = false,
    ) {
        val title: String get() = fileName.removeSuffix(".mp3").trim()

        fun url(): String {
            val enc = fileName.trim().replace(" ", "%20")
            return MP3_BASE + enc
        }
    }

    suspend fun loadAllCached(force: Boolean = false): List<Episode> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val c = cached
        if (!force && c.isNotEmpty() && (now - cacheAtMs) < CACHE_TTL_MS) return@withContext c

        val text = downloadText() ?: return@withContext c
        val parsed = parse(text)
        cached = parsed
        cacheAtMs = now
        parsed
    }

    /**
     * Episodes that still have a physical file on the server - the same list the site shows on the
     * Podcast page and inside a mixshow (the archived rows stay in main.txt only to keep their likes).
     */
    suspend fun loadVisibleCached(force: Boolean = false): List<Episode> =
        loadAllCached(force).filter { !it.removed }

    /** Drops the in-memory cache (admin "Update podcast" rescan, like the site clears podcastCache). */
    fun invalidateCache() {
        cached = emptyList()
        cacheAtMs = 0
    }

    private fun downloadText(): String? {
        fun fetch(urlString: String): String? = try {
            val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                connectTimeout = 7000
                readTimeout = 7000
                requestMethod = "GET"
                setRequestProperty("Accept", "text/plain")
            }
            if (conn.responseCode != 200) null else conn.inputStream.use { it.bufferedReader().readText() }
        } catch (_: Exception) {
            null
        }

        return fetch(BASE_URL_HTTPS) ?: fetch(BASE_URL_HTTP)
    }

    private fun parse(text: String): List<Episode> {
        return text.lineSequence()
            .map { it.trim() }
            .filter { it.isNotBlank() && !it.startsWith("#") }
            .mapNotNull { line ->
                val cols = line.split('|')
                val file = cols.getOrNull(0)?.trim().orEmpty()
                if (file.isBlank()) return@mapNotNull null
                val likes = cols.getOrNull(1)
                    ?.trim()
                    ?.replace(',', '.')
                    ?.toDoubleOrNull()
                    ?.toInt() ?: 0
                val date = cols.getOrNull(2)?.trim().orEmpty()
                val removedFlag = cols.getOrNull(4)?.trim().equals("removed", ignoreCase = true)
                Episode(
                    fileName = file,
                    likes = likes,
                    dateRaw = date,
                    epochMs = parseDateToEpoch(date),
                    removed = removedFlag
                )
            }
            .toList()
    }

    private fun parseDateToEpoch(raw: String): Long? {
        val s = raw.trim()
        if (s.isBlank()) return null

        // Unix time in seconds (e.g. 1767551321)
        if (s.all { it.isDigit() }) {
            return try {
                s.toLong() * 1000L
            } catch (_: Exception) {
                null
            }
        }

        // Date-time strings (fallbacks). If it's a string timestamp, we interpret it in Cyprus time (Nicosia).
        val patterns = listOf(
            "yyyy-MM-dd HH:mm:ss",
            "yyyy-MM-dd HH:mm",
            "dd.MM.yyyy HH:mm:ss",
            "dd.MM.yyyy HH:mm",
            "dd/MM/yyyy HH:mm:ss",
            "dd/MM/yyyy HH:mm",
        )

        for (p in patterns) {
            try {
                val dt = LocalDateTime.parse(s, DateTimeFormatter.ofPattern(p))
                return dt.atZone(ZoneId.of("Europe/Nicosia")).toInstant().toEpochMilli()
            } catch (_: Exception) {
                // try next
            }
        }

        return null
    }
}
