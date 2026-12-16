package lradio.app.util

import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL

object SimpleHttp {

    private const val MAX_REDIRECTS = 5

    fun getBytes(url: String, connectTimeoutMs: Int = 12_000, readTimeoutMs: Int = 25_000): ByteArray {
        var current = url
        var redirects = 0

        while (true) {
            val conn = (URL(current).openConnection() as HttpURLConnection).apply {
                // Some Android versions won't reliably follow http->https redirects automatically.
                instanceFollowRedirects = false
                connectTimeout = connectTimeoutMs
                readTimeout = readTimeoutMs
                requestMethod = "GET"
                useCaches = false
                setRequestProperty("Cache-Control", "no-cache, no-store, must-revalidate")
                setRequestProperty("Pragma", "no-cache")
                setRequestProperty("Expires", "0")
                setRequestProperty("If-Modified-Since", "0")
                setRequestProperty("User-Agent", "LRadioAndroid/1.0")
                setRequestProperty("Accept", "*/*")
                setRequestProperty("Accept-Encoding", "identity")
            }

            try {
                val code = conn.responseCode

                if (code in setOf(301, 302, 303, 307, 308)) {
                    val loc = conn.getHeaderField("Location")
                        ?: throw RuntimeException("HTTP $code for $current (no Location header)")
                    redirects++
                    if (redirects > MAX_REDIRECTS) {
                        throw RuntimeException("Too many redirects for $url")
                    }
                    current = URL(URL(current), loc).toString()
                    continue
                }

                if (code !in 200..299) {
                    val err = try { conn.errorStream?.readBytes()?.decodeToString() } catch (_: Throwable) { null }
                    throw RuntimeException("HTTP $code for $current" + (if (!err.isNullOrBlank()) ": $err" else ""))
                }

                BufferedInputStream(conn.inputStream).use { input ->
                    val out = ByteArrayOutputStream()
                    val buf = ByteArray(8 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n <= 0) break
                        out.write(buf, 0, n)
                    }
                    return out.toByteArray()
                }
            } finally {
                conn.disconnect()
            }
        }
    }

    fun getText(url: String, connectTimeoutMs: Int = 12_000, readTimeoutMs: Int = 25_000): String =
        getBytes(url, connectTimeoutMs, readTimeoutMs).toString(Charsets.UTF_8)
}
