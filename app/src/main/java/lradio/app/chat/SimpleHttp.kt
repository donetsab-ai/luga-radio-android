package lradio.app.chat

import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL

object SimpleHttp {

    @Throws(Exception::class)
    fun getBytes(
        url: String,
        connectTimeoutMs: Int = 15000,
        readTimeoutMs: Int = 20000,
        maxBytes: Int = 5_000_000
    ): ByteArray = getBytesInternal(
        url = url,
        connectTimeoutMs = connectTimeoutMs,
        readTimeoutMs = readTimeoutMs,
        maxBytes = maxBytes,
        noCache = false
    )

    /**
     * Same as [getBytes] but asks intermediaries not to serve cached responses.
     * Useful for "pull-to-refresh" where the user expects to re-read the server file.
     */
    @Throws(Exception::class)
    fun getBytesNoCache(
        url: String,
        connectTimeoutMs: Int = 15000,
        readTimeoutMs: Int = 20000,
        maxBytes: Int = 5_000_000
    ): ByteArray = getBytesInternal(
        url = url,
        connectTimeoutMs = connectTimeoutMs,
        readTimeoutMs = readTimeoutMs,
        maxBytes = maxBytes,
        noCache = true
    )

    @Throws(Exception::class)
    private fun getBytesInternal(
        url: String,
        connectTimeoutMs: Int,
        readTimeoutMs: Int,
        maxBytes: Int,
        noCache: Boolean
    ): ByteArray {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = true
            connectTimeout = connectTimeoutMs
            readTimeout = readTimeoutMs
            requestMethod = "GET"
            setRequestProperty("User-Agent", "LRadioAndroid/1.0")
            if (noCache) {
                setRequestProperty("Cache-Control", "no-cache, no-store, must-revalidate")
                setRequestProperty("Pragma", "no-cache")
                setRequestProperty("If-Modified-Since", "0")
                setRequestProperty("Expires", "0")
            }
        }

        conn.connect()
        val code = conn.responseCode
        if (code !in 200..299) {
            val err = try { conn.errorStream?.readBytes()?.decodeToString() } catch (_: Exception) { null }
            throw IllegalStateException("HTTP $code for $url" + (if (!err.isNullOrBlank()) ": $err" else ""))
        }

        val input = conn.inputStream
        val buffer = ByteArray(16 * 1024)
        val out = ByteArrayOutputStream()
        var total = 0
        while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            out.write(buffer, 0, read)
            total += read
            if (total > maxBytes) {
                throw IllegalStateException("Response too large for $url (>$maxBytes bytes)")
            }
        }
        return out.toByteArray()
    }
}
