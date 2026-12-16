package lradio.app.network

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/**
 * Shared API helper for track likes.
 * Endpoint: http://lradio.in/track_like.php?track=<ENC>&delta=<N>
 *
 * PHP returns JSON like:
 *  - {"ok":true,"new_likes":6,...}
 *  - {"ok":false,"error_desc":"..."}
 */
data class LikeApiResult(
    val ok: Boolean,
    val newLikes: Int? = null,
    val errorDesc: String? = null
)

suspend fun sendTrackLike(trackTitle: String, delta: Int = 1): LikeApiResult = withContext(Dispatchers.IO) {
    val encTrack = runCatching {
        URLEncoder.encode(trackTitle, StandardCharsets.UTF_8.name()).replace("+", "%20")
    }.getOrDefault(trackTitle)

    val url = URL("http://lradio.in/track_like.php?track=$encTrack&delta=$delta")

    try {
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            instanceFollowRedirects = true
            connectTimeout = 8000
            readTimeout = 8000
            setRequestProperty("Accept", "application/json,text/plain,*/*")
            setRequestProperty("User-Agent", "Mozilla/5.0 (Android) LRadio")
        }

        val code = conn.responseCode
        val body = runCatching {
            val stream = if (code >= 400) conn.errorStream else conn.inputStream
            stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
        }.getOrDefault("")

        conn.disconnect()

        val parsed = runCatching {
            val obj = JSONObject(body)
            val ok = obj.optBoolean("ok", false)
            val newLikes = if (obj.has("new_likes")) obj.optInt("new_likes") else null
            val err = obj.optString("error_desc", obj.optString("result", ""))
                .takeIf { it.isNotBlank() && !ok }
            LikeApiResult(ok = ok, newLikes = newLikes, errorDesc = err)
        }.getOrNull()

        when {
            parsed != null -> parsed
            code in 200..399 -> LikeApiResult(ok = true) // fallback if server didn't return JSON
            else -> LikeApiResult(ok = false, errorDesc = "HTTP $code")
        }
    } catch (e: Exception) {
        Log.e("LRadio", "Like request failed: $url", e)
        LikeApiResult(ok = false, errorDesc = e.message ?: "Network error")
    }
}
