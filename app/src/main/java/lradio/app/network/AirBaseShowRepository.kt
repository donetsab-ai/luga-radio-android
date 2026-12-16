package lradio.app.network
import android.util.Log
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import okhttp3.HttpUrl.Companion.toHttpUrl
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
/**
 * Работа с базой активных миксшоу:
 * http://lradio.in/data/air_base.txt
 *
 * Формат строк: колонки разделены '|'
 *  - [2] (3-я колонка) = название шоу
 *  - [3] (4-я колонка) = автор
 *
 * Обложка шоу:
 * https://lradio.in/img/shows/<Author>.jpg
 */
object AirBaseShowRepository {
    private const val TAG = "AirBaseShowRepository"
    private const val BASE_URL_HTTPS = "https://lradio.in/data/air_base.txt"
    private const val BASE_URL_HTTP = "http://lradio.in/data/air_base.txt"
    private const val SHOW_IMAGE_BASE = "http://lradio.in/img/shows/"
    // Кэшируем, чтобы не скачивать файл слишком часто
    private const val CACHE_TTL_MS: Long = 6 * 60 * 60 * 1000 // 6 часов
    @Volatile private var cacheAtMs: Long = 0
    @Volatile private var cachedShows: List<ShowEntry> = emptyList()
    data class ShowEntry(
        val title: String,
        val author: String,
    )
    suspend fun findShowArtworkUrlByTrackTitle(trackTitle: String): String? = withContext(Dispatchers.IO) {
        val parsed = parseArtistTitle(trackTitle)
        val normalizedTitle = normalizeTitle(parsed.title)
        if (normalizedTitle.isBlank()) return@withContext null
        val shows = loadShowsCached()
        // 1) Точное совпадение нормализованного названия
        val exact = shows.firstOrNull { normalizeTitle(it.title).equals(normalizedTitle, ignoreCase = true) }
        if (exact != null) return@withContext buildShowImageUrl(exact.author)
        // 2) Более мягкое совпадение: если текущий title содержит название шоу или наоборот
        val soft = shows.firstOrNull {
            val t = normalizeTitle(it.title)
            t.isNotBlank() && (
                normalizedTitle.contains(t, ignoreCase = true) || t.contains(normalizedTitle, ignoreCase = true)
            )
        }
        return@withContext soft?.let { buildShowImageUrl(it.author) }
    }
    private fun buildShowImageUrl(author: String): String {
        // Важно: пробелы должны быть в виде "%20" (а не "+").
        // OkHttp HttpUrl корректно кодирует path-segment (пробел -> %20).
        return SHOW_IMAGE_BASE
            .toHttpUrl()
            .newBuilder()
            .addPathSegment("${author}.jpg")
            .build()
            .toString()
    }
    private fun parseArtistTitle(trackTitle: String): ArtistTitle {
        val s = trackTitle.trim()
        if (s.isBlank()) return ArtistTitle(artist = "", title = "")
        // Поддержка разных тире/дефисов между артистом и названием:
        // " - ", " – ", " — ", а также вариант без пробелов: "Artist-Title"
        val dashRegex = Regex("^\\s*(.+?)\\s*[-–—]\\s*(.+?)\\s*$")
        val m = dashRegex.matchEntire(s)
        if (m != null) {
            return ArtistTitle(
                artist = m.groupValues[1].trim(),
                title = m.groupValues[2].trim()
            )
        }
        // fallback: если вдруг уже пришло в виде "Author - Show" без разделителя по regex
        val parts = s.split(" - ", limit = 2)
        return if (parts.size == 2) {
            ArtistTitle(artist = parts[0].trim(), title = parts[1].trim())
        } else {
            ArtistTitle(artist = "", title = s)
        }
    }
    data class ArtistTitle(val artist: String, val title: String)
    private fun normalizeTitle(input: String): String {
        var t = input
        // убираем содержимое в скобках/квадратных скобках: (Radio Edit), [Live] и т.п.
        t = t.replace(Regex("\\([^)]*\\)|\\[[^]]*]"), " ")
        // убираем хвостовые номера выпусков: "Sessions 697" -> "Sessions"
        t = t.replace(Regex("\\s+#?\\d{2,5}\\s*$"), " ")
        // схлопываем пробелы
        t = t.replace(Regex("\\s+"), " ")
        return t.trim()
    }
    private fun loadShowsCached(): List<ShowEntry> {
        val now = System.currentTimeMillis()
        val cached = cachedShows
        if (cached.isNotEmpty() && (now - cacheAtMs) < CACHE_TTL_MS) return cached
        val text = downloadAirBaseText() ?: return cached
        val parsed = parseAirBase(text)
        cachedShows = parsed
        cacheAtMs = now
        return parsed
    }
    /**
     * Скачиваем air_base.txt.
     * На некоторых устройствах/версиях Android HTTPS может падать из-за TLS/цепочки сертификатов на стороне сервера.
     * Поэтому пробуем HTTPS, а при ошибке — HTTP (cleartext для lradio.in разрешён в network_security_config.xml).
     */
    private fun downloadAirBaseText(): String? {
        fun fetch(urlString: String): String? = try {
            val url = URL(urlString)
            val conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 7000
                readTimeout = 7000
                requestMethod = "GET"
                setRequestProperty("Accept", "text/plain")
            }
            if (conn.responseCode != 200) null else conn.inputStream.use { it.bufferedReader().readText() }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to fetch: $urlString", e)
            null
        }
        return fetch(BASE_URL_HTTPS) ?: fetch(BASE_URL_HTTP)
    }
    private fun parseAirBase(text: String): List<ShowEntry> {
        return text
            .lineSequence()
            .map { it.trim() }
            .filter { it.isNotBlank() && !it.startsWith("#") }
            .mapNotNull { line ->
                val cols = line.split('|')
                if (cols.size < 4) return@mapNotNull null
                val title = cols[2].trim()
                val author = cols[3].trim()
                if (title.isBlank() || author.isBlank()) null else ShowEntry(title, author)
            }
            .toList()
    }
}