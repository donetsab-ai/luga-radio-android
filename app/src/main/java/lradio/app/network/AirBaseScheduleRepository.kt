package lradio.app.network

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Schedule (MixShows) based on:
 * http://lradio.in/data/air_base.txt
 *
 * Columns separated by '|':
 * 0 day of week (Monday, Tuesday, ...)
 * 1 time (HH:mm)
 * 2 show title
 * 3 author
 * 4 week1 flag
 * 5 week2 flag
 * 6 week3 flag
 * 7 week4 flag
 * 8 description
 */
object AirBaseScheduleRepository {

        private const val BASE_URL_HTTP = "http://lradio.in/data/air_base.txt"
    private const val SHOW_IMAGE_BASE = "http://lradio.in/img/shows/"

    private const val CACHE_FILE_NAME = "air_base.txt"

    private const val CACHE_TTL_MS: Long = 15 * 60 * 1000 // 15 минут

    @Volatile private var cacheAtMs: Long = 0
    @Volatile private var cachedEntries: List<MixShowEntry> = emptyList()

    data class MixShowEntry(
        val day: String,
        val time: String,
        val title: String,
        val author: String,
        val week1: String,
        val week2: String,
        val week3: String,
        val week4: String,
        val description: String,
    ) {
        fun imageUrl(): String {
            // Example: "DJ Grom" -> "DJ%20Grom"
            // Encode spaces explicitly to match server file naming.
            val encodedAuthor = author.trim().replace(" ", "%20")
            return SHOW_IMAGE_BASE + encodedAuthor + ".jpg"
        }
    }

    /**
     * Loads schedule data.
     * - If online and download succeeds: updates disk cache and in-memory cache.
     * - If download fails: falls back to in-memory cache, then disk cache.
     */
    suspend fun loadAllCached(context: Context, force: Boolean = false): List<MixShowEntry> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val cached = cachedEntries
        if (!force && cached.isNotEmpty() && (now - cacheAtMs) < CACHE_TTL_MS) return@withContext cached

        val text = downloadText()
        if (text != null) {
            val parsed = parse(text)
            cachedEntries = parsed
            cacheAtMs = now
            writeCacheText(context, text)
            return@withContext parsed
        }

        // Fallback to disk cache
        val disk = readCacheText(context)
        if (!disk.isNullOrBlank()) {
            val parsed = parse(disk)
            if (parsed.isNotEmpty()) {
                cachedEntries = parsed
                cacheAtMs = now
                return@withContext parsed
            }
        }

        // Last resort: in-memory cache (might be empty)
        return@withContext cached
    }

    /**
     * Loads ONLY from disk cache (no network).
     * Useful when offline.
     */
    suspend fun loadCached(context: Context): List<MixShowEntry> = withContext(Dispatchers.IO) {
        val disk = readCacheText(context) ?: return@withContext emptyList()
        val parsed = parse(disk)
        if (parsed.isNotEmpty()) {
            cachedEntries = parsed
            cacheAtMs = System.currentTimeMillis()
        }
        parsed
    }

    private fun downloadText(): String? {
        fun fetch(urlString: String): String? = try {
            val url = URL(urlString)
            val conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 7000
                readTimeout = 7000
                requestMethod = "GET"
                setRequestProperty("Accept", "text/plain")
            }
            if (conn.responseCode != 200) null else conn.inputStream.use { it.bufferedReader().readText() }
        } catch (_: Exception) {
            null
        }

        return fetch(BASE_URL_HTTP)
    }

    private fun cacheFile(context: Context): File = File(context.cacheDir, CACHE_FILE_NAME)

    private fun readCacheText(context: Context): String? {
        val f = cacheFile(context)
        if (!f.exists() || f.length() == 0L) return null
        return try {
            f.readText(Charsets.UTF_8)
        } catch (_: Exception) {
            null
        }
    }

    private fun writeCacheText(context: Context, text: String) {
        try {
            cacheFile(context).writeText(text, Charsets.UTF_8)
        } catch (_: Exception) {
            // ignore
        }
    }

    private fun parse(text: String): List<MixShowEntry> {
        return text
            .lineSequence()
            .map { it.trim() }
            .filter { it.isNotBlank() && !it.startsWith("#") }
            .mapNotNull { line ->
                val cols = line.split('|')
                if (cols.size < 9) return@mapNotNull null
                val day = cols[0].trim()
                val time = cols[1].trim()
                val title = cols[2].trim()
                val author = cols[3].trim()
                val w1 = cols[4].trim()
                val w2 = cols[5].trim()
                val w3 = cols[6].trim()
                val w4 = cols[7].trim()
                // If the show is not scheduled for any week (all 0) - do not display
                if (w1 == "0" && w2 == "0" && w3 == "0" && w4 == "0") return@mapNotNull null
                val desc = cols[8].trim()
                    .replace("<br/>", "\n")
                    .replace("<br />", "\n")
                    .replace("<br>", "\n")
                if (day.isBlank() || title.isBlank()) return@mapNotNull null
                MixShowEntry(
                    day = day,
                    time = time,
                    title = title,
                    author = author,
                    week1 = w1,
                    week2 = w2,
                    week3 = w3,
                    week4 = w4,
                    description = desc,
                )
            }
            .toList()
    }
}
