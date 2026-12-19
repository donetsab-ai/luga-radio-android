package lradio.app.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets

/**
 * Loads TOP tracks database from: http://lradio.in/data/base.txt
 *
 * Line format:
 *   Title|votes|date_added_unix|style|
 *
 * We compute score using [Top40Scoring], sort by score desc and keep clean TOP 40.
 * Matching is done by normalized title (same approach as the site: lowercase + collapse spaces).
 */
class Top40Repository(
    private val baseUrl: String = "http://lradio.in/data/base.txt",
    private val feedHttpUrl: String = "http://lradio.in/new/index.php?page=top40&format=feed",
    private val feedHttpsUrl: String = "https://lradio.in/new/index.php?page=top40&format=feed"
) {

    data class Top40Entry(
        val rawTitle: String,
        val votes: Int,
        val dateAddedUnix: Long?,
        val style: String,
        val score: Int
    )

    private companion object {
        // Precompiled: normalizeKey() is called for every row of the chart on each recomposition.
        val MP3_TAIL_REGEX = Regex("(?i)\\.mp3\\s*$")
        val SPACES_REGEX = Regex("\\s+")
    }

    data class Top40Index(
        val entries: List<Top40Entry>,
        val keySet: Set<String>
    ) {
        companion object {
            val EMPTY = Top40Index(emptyList(), emptySet())
        }
    }

    /**
     * Loads the chart. The site's Top 40 page uses the server feed
     * (`index.php?page=top40&format=feed`, rows: likes|name|date|style) which already returns the
     * final ranked list — we use it first, and only fall back to the local base.txt scoring when
     * the feed is unavailable.
     */
    suspend fun loadTop40Keys(): Top40Index = withContext(Dispatchers.IO) {
        loadTop40FromFeed()?.takeIf { it.entries.isNotEmpty() } ?: loadTop40FromBaseTxt()
    }

    private suspend fun loadTop40FromFeed(): Top40Index? = withContext(Dispatchers.IO) {
        val text = fetchTextOrNull(feedHttpUrl)?.takeIf { it.isNotBlank() }
            ?: fetchTextOrNull(feedHttpsUrl)?.takeIf { it.isNotBlank() }
            ?: return@withContext null
        val entries = ArrayList<Top40Entry>()
        val keys = LinkedHashSet<String>()
        text.lineSequence()
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .forEach { line ->
                val parts = line.split('|')
                val rawName = parts.getOrNull(1)?.trim().orEmpty()
                if (rawName.isBlank()) return@forEach
                val cleanTitle = rawName.replace(MP3_TAIL_REGEX, "").trim()
                val likes = parts.getOrNull(0)?.trim()?.replace(',', '.')?.toDoubleOrNull()?.toInt() ?: 0
                val dateAdded = parts.getOrNull(2)?.trim()?.toLongOrNull()
                val style = parts.getOrNull(3)?.trim().orEmpty()
                val key = normalizeKey(cleanTitle)
                if (key.isBlank() || keys.contains(key)) return@forEach
                keys.add(key)
                entries.add(
                    Top40Entry(
                        rawTitle = cleanTitle,
                        votes = likes,
                        dateAddedUnix = dateAdded,
                        style = style,
                        score = likes
                    )
                )
            }
        if (entries.isEmpty()) null else Top40Index(entries = entries, keySet = keys)
    }

    private suspend fun loadTop40FromBaseTxt(): Top40Index = withContext(Dispatchers.IO) {
        val text = fetchText(baseUrl)
        if (text.isBlank()) return@withContext Top40Index.EMPTY

        val nowUnix = System.currentTimeMillis() / 1000
        val byKey = linkedMapOf<String, Top40Entry>()

        text.lineSequence()
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .forEach { line ->
                // Expect at least: title|weight|date|style|
                val parts = line.split('|')
                if (parts.isEmpty()) return@forEach
                val rawTitle = parts.getOrNull(0)?.trim().orEmpty()
                if (rawTitle.isBlank()) return@forEach

                val votes = parts.getOrNull(1)?.trim()?.replace(',', '.')?.toDoubleOrNull()?.toInt() ?: 0
                val dateAddedUnix = parts.getOrNull(2)?.trim()?.toLongOrNull()
                val style = parts.getOrNull(3)?.trim().orEmpty()

                val score = Top40Scoring.score(
                    votes = votes,
                    dateAddedUnix = dateAddedUnix,
                    nowUnix = nowUnix
                )

                val entry = Top40Entry(
                    rawTitle = rawTitle,
                    votes = votes,
                    dateAddedUnix = dateAddedUnix,
                    style = style,
                    score = score
                )

                // Deduplicate by normalized key: keep best-scoring entry.
                val key = normalizeKey(rawTitle)
                if (key.isBlank()) return@forEach

                val cur = byKey[key]
                if (cur == null || isBetter(entry, cur)) {
                    byKey[key] = entry
                }
            }

        val top = byKey.values
            .sortedWith(
                compareByDescending<Top40Entry> { it.score }
                    .thenByDescending { it.votes }
                    .thenByDescending { it.dateAddedUnix ?: 0L }
                    .thenBy { it.rawTitle.lowercase() }
            )
            .take(40)

        val keys = top
            .map { normalizeKey(it.rawTitle) }
            .filter { it.isNotBlank() }
            .toSet()

        Top40Index(entries = top, keySet = keys)
    }

    private fun isBetter(a: Top40Entry, b: Top40Entry): Boolean {
        // Prefer higher score; then higher votes; then newer date.
        if (a.score != b.score) return a.score > b.score
        if (a.votes != b.votes) return a.votes > b.votes
        return (a.dateAddedUnix ?: 0L) > (b.dateAddedUnix ?: 0L)
    }

    /**
     * Check if given track is in TOP40.
     * Matching strategy: normalize("Artist - Title"). If artist is blank, normalize(title).
     */
    fun isTop40(index: Top40Index, artist: String, title: String): Boolean {
        if (index.keySet.isEmpty()) return false
        val a = artist.trim()
        val t = title.trim()
        val combined = when {
            a.isBlank() && t.isBlank() -> ""
            a.isBlank() -> t
            t.isBlank() -> a
            else -> "$a - $t"
        }
        val key = normalizeKey(combined)
        return key.isNotBlank() && index.keySet.contains(key)
    }

    fun isTop40(index: Top40Index, trackTitle: String): Boolean {
        if (index.keySet.isEmpty()) return false
        val key = normalizeKey(trackTitle)
        return key.isNotBlank() && index.keySet.contains(key)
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

    private fun fetchTextOrNull(urlStr: String): String? = try {
        fetchText(urlStr)
    } catch (_: Throwable) {
        null
    }

    private fun normalizeKey(s: String): String {
        // Site logic: strtolower(trim(title)), .mp3 dropped, collapse double spaces.
        return decodeHtmlEntities(s)
            .lowercase()
            .replace(MP3_TAIL_REGEX, "")
            .replace(SPACES_REGEX, " ")
            .trim()
    }

    // Minimal HTML entities decode (used in other parts of the app too)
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
