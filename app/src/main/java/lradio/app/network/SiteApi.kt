package lradio.app.network

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Shared HTTP layer for the "new site" public API (PHP endpoints under https://lradio.in/new/).
 *
 * Conventions (see ANDROID_PORT_GUIDE.md in the site project):
 *  - public endpoints live under /new/
 *  - legacy endpoints (login, playlists, chat) live in the domain root
 *  - responses are JSON {ok:true,...} or {ok:false,error:"code"}
 *  - auth uses "Authorization: Bearer <token>" (same token as the playlist API)
 *  - some endpoints (Track Battle) also rely on a signed cookie, so a small
 *    persistent cookie jar is kept here
 */
object SiteApi {
    private const val TAG = "SiteApi"
    private const val PREF = "lradio_site_cookies"
    private const val KEY_COOKIES = "cookies"

    const val SITE_BASE_HTTPS = "https://lradio.in/new/"
    const val SITE_BASE_HTTP = "http://lradio.in/new/"
    const val ROOT_BASE_HTTPS = "https://lradio.in/"
    const val ROOT_BASE_HTTP = "http://lradio.in/"

    data class JsonResponse(
        val code: Int,
        val json: JSONObject?,
        val raw: String,
        val error: String?
    ) {
        val ok: Boolean
            get() = code in 200..299 && (json == null || json.optBoolean("ok", true))
        fun errorCode(): String? =
            json?.optString("error")?.takeIf { it.isNotBlank() } ?: error
    }

    fun enc(v: String): String =
        runCatching { URLEncoder.encode(v, "UTF-8").replace("+", "%20") }.getOrDefault(v)

    private fun baseUrls(path: String, useRoot: Boolean): List<String> {
        val p = path.trimStart('/')
        // HTTP first (same as the rest of the app: lradio.in HTTPS is unreliable on older devices),
        // HTTPS kept as a fallback.
        return if (useRoot) listOf(ROOT_BASE_HTTP + p, ROOT_BASE_HTTPS + p)
        else listOf(SITE_BASE_HTTP + p, SITE_BASE_HTTPS + p)
    }

    // ---- persistent cookie jar -------------------------------------------------

    private fun cookiePrefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREF, Context.MODE_PRIVATE)

    private fun readCookies(context: Context): MutableList<Pair<String, String>> {
        val raw = cookiePrefs(context).getString(KEY_COOKIES, "").orEmpty()
        return raw.split(';').mapNotNull { part ->
            val idx = part.indexOf('=')
            if (idx <= 0) null else part.substring(0, idx).trim() to part.substring(idx + 1).trim()
        }.filter { it.first.isNotBlank() && it.second.isNotBlank() }.toMutableList()
    }

    private fun saveCookies(context: Context, cookies: List<Pair<String, String>>) {
        val raw = cookies.joinToString("; ") { "${it.first}=${it.second}" }
        cookiePrefs(context).edit().putString(KEY_COOKIES, raw).apply()
    }

    private fun cookieHeader(context: Context): String? {
        val all = readCookies(context)
        return if (all.isEmpty()) null else all.joinToString("; ") { "${it.first}=${it.second}" }
    }

    private fun storeSetCookies(context: Context, conn: HttpURLConnection) {
        val fields = conn.headerFields ?: return
        val existing = readCookies(context)
        var changed = false
        for ((name, values) in fields) {
            if (name == null || !name.equals("Set-Cookie", ignoreCase = true)) continue
            for (v in values ?: emptyList()) {
                val first = v.substringBefore(';')
                val idx = first.indexOf('=')
                if (idx <= 0) continue
                val ckName = first.substring(0, idx).trim()
                val ckVal = first.substring(idx + 1).trim()
                if (ckName.isBlank()) continue
                val pos = existing.indexOfFirst { it.first == ckName }
                if (pos >= 0) {
                    existing[pos] = ckName to ckVal
                } else {
                    existing.add(ckName to ckVal)
                }
                changed = true
            }
        }
        if (changed) saveCookies(context, existing)
    }

    // ---- requests --------------------------------------------------------------

    suspend fun getJson(
        context: Context,
        path: String,
        bearer: String? = null,
        useRoot: Boolean = false
    ): JsonResponse = request(context, "GET", path, null, bearer, useRoot)

    suspend fun postJson(
        context: Context,
        path: String,
        body: JSONObject,
        bearer: String? = null,
        useRoot: Boolean = false
    ): JsonResponse = request(context, "POST", path, body.toString(), bearer, useRoot)

    private suspend fun request(
        context: Context,
        method: String,
        path: String,
        body: String?,
        bearer: String?,
        useRoot: Boolean
    ): JsonResponse = withContext(Dispatchers.IO) {
        var lastError: String? = null
        for (url in baseUrls(path, useRoot)) {
            try {
                val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    requestMethod = method
                    connectTimeout = 9000
                    readTimeout = 12000
                    instanceFollowRedirects = true
                    setRequestProperty("Accept", "application/json")
                    setRequestProperty("User-Agent", "Mozilla/5.0 (Android) LRadio")
                }
                if (!bearer.isNullOrBlank()) conn.setRequestProperty("Authorization", "Bearer $bearer")
                cookieHeader(context)?.let { conn.setRequestProperty("Cookie", it) }
                if (body != null) {
                    conn.doOutput = true
                    conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                }
                val code = conn.responseCode
                val stream = if (code >= 400) conn.errorStream else conn.inputStream
                val raw = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                storeSetCookies(context, conn)
                conn.disconnect()

                val trimmed = raw.trim().removePrefix("\uFEFF")
                val json = runCatching { JSONObject(trimmed) }.getOrNull()
                return@withContext JsonResponse(
                    code = code,
                    json = json,
                    raw = trimmed,
                    error = if (json == null) "Invalid server response" else null
                )
            } catch (t: Throwable) {
                lastError = t.message ?: t.javaClass.simpleName
                Log.w(TAG, "Request failed: $url", t)
            }
        }
        JsonResponse(0, null, "", lastError ?: "Network error")
    }

    /**
     * Multipart/form-data upload (Guest DJ form, cover proposals).
     */
    suspend fun postMultipart(
        context: Context,
        path: String,
        fields: Map<String, String>,
        fileField: String? = null,
        fileName: String? = null,
        fileBytes: ByteArray? = null,
        fileMime: String? = "image/jpeg",
        bearer: String? = null,
        useRoot: Boolean = false
    ): JsonResponse = withContext(Dispatchers.IO) {
        val boundary = "----LRadioBoundary" + System.currentTimeMillis().toString(16)
        val lineEnd = "\r\n"
        val out = ByteArrayOutputStream()
        fun writeText(s: String) = out.write(s.toByteArray(Charsets.UTF_8))

        for ((k, v) in fields) {
            writeText("--$boundary$lineEnd")
            writeText("Content-Disposition: form-data; name=\"$k\"$lineEnd$lineEnd")
            writeText(v)
            writeText(lineEnd)
        }
        if (fileField != null && fileBytes != null) {
            val safeName = fileName?.takeIf { it.isNotBlank() } ?: "upload.jpg"
            writeText("--$boundary$lineEnd")
            writeText(
                "Content-Disposition: form-data; name=\"$fileField\"; filename=\"$safeName\"$lineEnd" +
                    "Content-Type: ${fileMime ?: "application/octet-stream"}$lineEnd$lineEnd"
            )
            out.write(fileBytes)
            writeText(lineEnd)
        }
        writeText("--$boundary--$lineEnd")
        val payload = out.toByteArray()

        var lastError: String? = null
        for (url in baseUrls(path, useRoot)) {
            try {
                val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 12000
                    readTimeout = 30000
                    instanceFollowRedirects = true
                    doOutput = true
                    setRequestProperty("Accept", "application/json")
                    setRequestProperty("User-Agent", "Mozilla/5.0 (Android) LRadio")
                    setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
                    setRequestProperty("Content-Length", payload.size.toString())
                }
                if (!bearer.isNullOrBlank()) conn.setRequestProperty("Authorization", "Bearer $bearer")
                cookieHeader(context)?.let { conn.setRequestProperty("Cookie", it) }
                conn.outputStream.use { it.write(payload) }

                val code = conn.responseCode
                val stream = if (code >= 400) conn.errorStream else conn.inputStream
                val raw = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                storeSetCookies(context, conn)
                conn.disconnect()

                val trimmed = raw.trim().removePrefix("\uFEFF")
                val json = runCatching { JSONObject(trimmed) }.getOrNull()
                return@withContext JsonResponse(
                    code = code,
                    json = json,
                    raw = trimmed,
                    error = if (json == null) "Invalid server response" else null
                )
            } catch (t: Throwable) {
                lastError = t.message ?: t.javaClass.simpleName
                Log.w(TAG, "Multipart request failed: $url", t)
            }
        }
        JsonResponse(0, null, "", lastError ?: "Network error")
    }

    /** Make an absolute media URL for a relative site path (e.g. "/img/covers/x.jpg"). */
    fun siteAbsoluteUrl(relativeOrAbsolute: String): String {
        val s = relativeOrAbsolute.trim()
        if (s.isBlank()) return ""
        if (s.startsWith("http://") || s.startsWith("https://")) return s
        val path = if (s.startsWith("/")) s else "/$s"
        // HTTP first: lradio.in HTTPS often fails on devices (missing intermediate cert / trust anchor),
        // and cleartext for lradio.in is allowed in network_security_config.xml.
        return ROOT_BASE_HTTP.trimEnd('/') + path
    }

    /** Rewrites `https://lradio.in/...` (and www.) to `http://lradio.in/...` — HTTPS is unreliable on devices. */
    fun httpLradio(url: String): String {
        val s = url.trim()
        if (s.isBlank()) return s
        return s.replaceFirst(
            Regex("^https://(www\\.)?lradio\\.in", RegexOption.IGNORE_CASE),
            "http://lradio.in"
        )
    }
}
