package lradio.app.auth

import android.util.Log
import lradio.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import lradio.app.util.AppConfig
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class ForgotPasswordResult(
    val ok: Boolean,
    val mailSent: Boolean? = null,
    val error: String? = null,
)

object ForgotPasswordRepository {

    suspend fun requestPassword(query: String): ForgotPasswordResult = withContext(Dispatchers.IO) {
        val q = query.trim()
        if (q.isEmpty()) return@withContext ForgotPasswordResult(ok = false, error = "empty")

        val formBody = buildFormBody(
            key = AppConfig.SECURE_KEY,
            query = q,
            debug = if (BuildConfig.DEBUG) "1" else null,
        )

        val http = httpPostForm(AppConfig.FORGOT_PASSWORD_URL, formBody)
            ?: return@withContext ForgotPasswordResult(ok = false, error = "network")

        val body = http.body ?: ""
        return@withContext try {
            val cleaned = body.replace("\uFEFF", "").trim()
            if (BuildConfig.DEBUG) Log.i("ForgotPasswordRepo", "HTTP ${http.code} body=" + cleaned.take(1000))
            val jsonText = if (cleaned.startsWith("{")) cleaned else {
                val start = cleaned.indexOf('{')
                val end = cleaned.lastIndexOf('}')
                if (start >= 0 && end > start) cleaned.substring(start, end + 1) else cleaned
            }
            val json = JSONObject(jsonText)
            ForgotPasswordResult(
                ok = json.optBoolean("ok", false),
                mailSent = if (json.has("mail_sent")) json.optBoolean("mail_sent") else null,
                error = json.optString("error").takeIf { it.isNotBlank() },
            )
        } catch (e: Exception) {
            val sample = body.take(500)
            Log.w("ForgotPasswordRepo", "Bad response (HTTP ${http.code}): $sample", e)

            val okTrue = Regex("\"ok\"\\s*:\\s*true", RegexOption.IGNORE_CASE).containsMatchIn(body)
            val okFalse = Regex("\"ok\"\\s*:\\s*false", RegexOption.IGNORE_CASE).containsMatchIn(body)
            val err = Regex("\"error\"\\s*:\\s*\"([^\"]+)\"", RegexOption.IGNORE_CASE).find(body)?.groupValues?.getOrNull(1)

            when {
                okTrue -> {
                    val ms = Regex("\"mail_sent\"\\s*:\\s*(true|false)", RegexOption.IGNORE_CASE)
                        .find(body)?.groupValues?.getOrNull(1)?.lowercase()
                    val mailSent = when (ms) { "true" -> true; "false" -> false; else -> null }
                    ForgotPasswordResult(true, mailSent = mailSent)
                }
                okFalse -> ForgotPasswordResult(ok = false, error = err ?: "server_error")
                http.code in 200..299 -> ForgotPasswordResult(true, mailSent = null) // fallback if server injected noise but likely succeeded
                else -> ForgotPasswordResult(ok = false, error = err ?: "bad_response")
            }
        }
    }

    private fun buildFormBody(key: String, query: String, debug: String? = null): String {
        fun enc(v: String) = URLEncoder.encode(v, "UTF-8")
        return buildString {
            append("key=${enc(key)}&query=${enc(query)}")
            if (!debug.isNullOrBlank()) append("&debug=${enc(debug)}")
        }
    }

    private data class HttpResult(val code: Int, val body: String?)

    private fun httpPostForm(urlString: String, formBody: String): HttpResult? {
        return try {
            val bytes = formBody.toByteArray(Charsets.UTF_8)
            val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10000
                readTimeout = 10000
                requestMethod = "POST"
                doOutput = true
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
                setRequestProperty("Content-Length", bytes.size.toString())
            }
            conn.outputStream.use { it.write(bytes) }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.use { it.bufferedReader().readText() }
            HttpResult(code = code, body = body)
        } catch (_: Exception) {
            null
        }
    }
}