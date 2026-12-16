package lradio.app.auth

import android.util.Log
import lradio.app.util.AppConfig

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class RegisterResult(
    val ok: Boolean,
    val code: String? = null,      // machine-readable error code (e.g. "email_exists")
    val message: String? = null,   // user-facing message from server
    val user: String? = null,
)

object RegisterRepository {
    suspend fun registerNewUser(
        username: String,
        password: String,
        email: String,
        countryCode: String,
    ): RegisterResult = withContext(Dispatchers.IO) {
        val ts = (System.currentTimeMillis() / 1000L).toString()

        // Backend expects lower-case country codes (e.g. "cy")
        val country = countryCode.trim().lowercase()

        val formBody = buildFormBody(
            key = AppConfig.SECURE_KEY,
            user = username,
            pass = password,
            type = "1",
            email = email,
            regTs = ts,
            lastTs = ts,
            country = country,
        )

        val http = httpPostForm(AppConfig.ADD_USER_SECURE_URL, formBody)
            ?: return@withContext RegisterResult(ok = false, code = "network", message = "Network error")

        val body = http.body
            ?: return@withContext RegisterResult(ok = false, code = "network", message = "Network error")

        return@withContext try {
            val cleaned = body
                .replace("\uFEFF", "")
                .trim()

            // Some hosts inject HTML (ErrorDocument) on non-200 responses.
            // We always try to extract the JSON object from the response body.
            val jsonText = if (cleaned.startsWith("{")) cleaned else {
                val start = cleaned.indexOf('{')
                val end = cleaned.lastIndexOf('}')
                if (start >= 0 && end > start) cleaned.substring(start, end + 1) else cleaned
            }

            val json = JSONObject(jsonText)

            val ok = json.optBoolean("ok", false)
            val code = json.optString("code")
                .ifBlank { json.optString("error") }
                .takeIf { it.isNotBlank() }

            val message = json.optString("message")
                .ifBlank { json.optString("error_message") }
                .ifBlank { json.optString("error") }
                .takeIf { it.isNotBlank() }

            val userOut = json.optString("user").takeIf { it.isNotBlank() }

            RegisterResult(
                ok = ok,
                code = code,
                message = message,
                user = userOut ?: username,
            )
        } catch (e: Exception) {
            // Some hosts inject warnings/HTML around JSON. Try a heuristic before failing.
            val sample = body.take(700)
            Log.w("RegisterRepository", "Bad response (HTTP ${http.code}): $sample", e)

            val okTrue = Regex("\"ok\"\\s*:\\s*true", RegexOption.IGNORE_CASE).containsMatchIn(body)
            val okFalse = Regex("\"ok\"\\s*:\\s*false", RegexOption.IGNORE_CASE).containsMatchIn(body)

            val code = Regex("\"code\"\\s*:\\s*\"([^\"]+)\"", RegexOption.IGNORE_CASE)
                .find(body)?.groupValues?.getOrNull(1)
                ?: Regex("\"error\"\\s*:\\s*\"([^\"]+)\"", RegexOption.IGNORE_CASE)
                    .find(body)?.groupValues?.getOrNull(1)

            val message = Regex("\"message\"\\s*:\\s*\"([^\"]+)\"", RegexOption.IGNORE_CASE)
                .find(body)?.groupValues?.getOrNull(1)
                ?: Regex("\"error_message\"\\s*:\\s*\"([^\"]+)\"", RegexOption.IGNORE_CASE)
                    .find(body)?.groupValues?.getOrNull(1)

            when {
                okTrue -> RegisterResult(ok = true, user = username)
                okFalse -> RegisterResult(
                    ok = false,
                    code = code,
                    message = message ?: code ?: "server_error",
                    user = username
                )
                http.code in 200..299 ->
                    // fallback: server likely added user, but response isn't JSON
                    RegisterResult(ok = true, user = username)
                else -> RegisterResult(
                    ok = false,
                    code = code,
                    message = message ?: code ?: "bad_response",
                    user = username
                )
            }
        }
    }

    private fun buildFormBody(
        key: String,
        user: String,
        pass: String,
        type: String,
        email: String,
        regTs: String,
        lastTs: String,
        country: String,
    ): String {
        fun enc(v: String) = URLEncoder.encode(v, "UTF-8")
        // Keep order stable to match server-side expectations
        return "key=${enc(key)}" +
            "&user=${enc(user)}" +
            "&pass=${enc(pass)}" +
            "&type=${enc(type)}" +
            "&email=${enc(email)}" +
            "&reg_ts=${enc(regTs)}" +
            "&last_ts=${enc(lastTs)}" +
            "&country=${enc(country)}"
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
