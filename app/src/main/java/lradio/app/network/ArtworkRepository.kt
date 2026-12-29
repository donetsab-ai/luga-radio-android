package lradio.app.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import android.util.Log
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/**
 * Shared artwork lookup used across screens (the "internet" step of CoverRepository):
 * 1) AirBase mixshow artwork (the site's img/shows/<author>.jpg covers)
 * 2) iTunes Search
 * 3) Deezer Search (second online source, like the site admin cover finder)
 * The site's own cover database (track_covers.php) is checked BEFORE this by CoverRepository.
 */
object ArtworkRepository {

    private const val TAG = "ArtworkRepository"

    private val ITUNES_SIZE_REGEX = Regex("/(\\d+)x(\\d+)bb\\.")

    suspend fun findArtworkUrl(artist: String, title: String): String? {
        val combined = listOf(artist.trim(), title.trim())
            .filter { it.isNotBlank() }
            .joinToString(" - ")
            .trim()

        if (combined.isBlank()) return null

        for (query in queryVariants(combined)) {
            // 1) mixshow artwork
            val showUrl = AirBaseShowRepository.findShowArtworkUrlByTrackTitle(query)
            if (!showUrl.isNullOrBlank()) return showUrl

            // 2) iTunes fallback — upgrade the 60/100 px thumbnail to a 600 px image so covers stay sharp
            //    (the URL is buffered in the session cover cache, so we want good quality once and for all).
            val itunes = fetchArtworkFromITunes(query)?.let { upgradeITunesArtworkUrl(it, 600) }
            if (!itunes.isNullOrBlank()) return itunes

            // 3) Deezer fallback (second online source).
            val deezer = fetchArtworkFromDeezer(query)
            if (!deezer.isNullOrBlank()) return deezer
        }
        return null
    }

    /**
     * Online lookup queries: when the name contains underscores (e.g. "I_m Leaving") the search is
     * done with underscores replaced by dots ("I.m Leaving"), then with the original spelling.
     */
    private fun queryVariants(combined: String): List<String> {
        val list = ArrayList<String>(2)
        if (combined.contains('_')) list.add(combined.replace('_', '.'))
        list.add(combined)
        return list.distinct()
    }

    /**
     * High-resolution artwork (used for enlarged covers).
     * For iTunes URLs, the API often returns small (60/100px) images; we rewrite
     * them to a bigger size (600px) to avoid blurry large covers.
     */
    suspend fun findArtworkUrlHighRes(artist: String, title: String): String? {
        val combined = listOf(artist.trim(), title.trim())
            .filter { it.isNotBlank() }
            .joinToString(" - ")
            .trim()

        if (combined.isBlank()) return null

        for (query in queryVariants(combined)) {
            // 1) mixshow artwork
            val showUrl = AirBaseShowRepository.findShowArtworkUrlByTrackTitle(query)
            if (!showUrl.isNullOrBlank()) return showUrl

            // 2) iTunes fallback (upgrade URL)
            val itunes = fetchArtworkFromITunes(query)?.let { upgradeITunesArtworkUrl(it, 1200) }
            if (!itunes.isNullOrBlank()) return itunes

            // 3) Deezer fallback (cover_xl is 1000 px, so no upgrade needed).
            val deezer = fetchArtworkFromDeezer(query)
            if (!deezer.isNullOrBlank()) return deezer
        }
        return null
    }

    private suspend fun fetchArtworkFromITunes(queryRaw: String): String? = withContext(Dispatchers.IO) {
        try {
            val query = queryRaw.trim()
            if (query.isBlank()) return@withContext null

            val term = URLEncoder.encode(query, StandardCharsets.UTF_8.toString())
            val url = URL("https://itunes.apple.com/search?term=$term&media=music&limit=1")

            val conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 5000
                readTimeout = 5000
                instanceFollowRedirects = true
                requestMethod = "GET"
                setRequestProperty("Accept", "application/json")
                // Some older Android/Java stacks send a very bare User-Agent; certain CDNs may respond oddly.
                // A browser-like UA improves compatibility on Android 5.x devices.
                setRequestProperty(
                    "User-Agent",
                    "Mozilla/5.0 (Linux; Android 5.0; LRadio) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"
                )
            }

            if (conn.responseCode != 200) return@withContext null

            val body = conn.inputStream.use { it.bufferedReader().readText() }
            val json = JSONObject(body)
            val results = json.optJSONArray("results") ?: return@withContext null
            val first = results.optJSONObject(0) ?: return@withContext null

            first.optString("artworkUrl100").takeIf { it.isNotBlank() }
                ?: first.optString("artworkUrl60").takeIf { it.isNotBlank() }
        } catch (t: Throwable) {
            // Android 5.x can fail here due to TLS / cipher / certificate-chain issues.
            // We intentionally log the root cause so it can be diagnosed from Logcat.
            Log.w(TAG, "iTunes artwork lookup failed for: '$queryRaw'", t)
            null
        }
    }

    /** Deezer Search API (no key needed): album.cover_xl (1000 px) / cover_big (500 px). */
    private suspend fun fetchArtworkFromDeezer(queryRaw: String): String? = withContext(Dispatchers.IO) {
        try {
            val query = queryRaw.trim()
            if (query.isBlank()) return@withContext null

            val term = URLEncoder.encode(query, StandardCharsets.UTF_8.toString())
            val url = URL("https://api.deezer.com/search?q=$term&limit=1")

            val conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 5000
                readTimeout = 5000
                instanceFollowRedirects = true
                requestMethod = "GET"
                setRequestProperty("Accept", "application/json")
            }

            if (conn.responseCode != 200) return@withContext null

            val body = conn.inputStream.use { it.bufferedReader().readText() }
            val json = JSONObject(body)
            val data = json.optJSONArray("data") ?: return@withContext null
            val first = data.optJSONObject(0) ?: return@withContext null
            val album = first.optJSONObject("album")
            album?.optString("cover_xl")?.takeIf { it.isNotBlank() }
                ?: album?.optString("cover_big")?.takeIf { it.isNotBlank() }
                ?: first.optString("picture_xl").takeIf { it.isNotBlank() }
        } catch (t: Throwable) {
            Log.w(TAG, "Deezer artwork lookup failed for: '$queryRaw'", t)
            null
        }
    }

    private fun upgradeITunesArtworkUrl(url: String, size: Int): String {
        // Typical format: .../100x100bb.jpg or .../60x60bb.jpg
        // Replace the size chunk with a bigger one.
        return ITUNES_SIZE_REGEX.replace(url) { "/${size}x${size}bb." }
    }
}
