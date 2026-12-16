package lradio.app.auth

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class EditUserResult(
    val ok: Boolean,
    val error: String? = null,
)

object EditUserDataRepository {
    // Example: http://lradio.in/edit_userdata.php?user=Grom&country=NL
    // NOTE: Server HTTPS is not reliable (SSLHandshakeException). Use HTTP.
    // Some devices/networks may have DNS issues; keep a small set of HTTP fallbacks.
    private val EDIT_URLS = listOf(
        "http://lradio.in/edit_userdata.php",
        "http://www.lradio.in/edit_userdata.php",
        // IP fallback (virtual host) – we'll set Host header to lradio.in.
        "http://91.200.41.23/edit_userdata.php",
    )

    suspend fun editUser(
        username: String,
        newPassword: String,
        newEmail: String,
        newCountryCode: String,
    ): EditUserResult = withContext(Dispatchers.IO) {
        return@withContext try {
            var resp: String? = null
            for (base in EDIT_URLS) {
                val url = buildUrl(
                    baseUrl = base,
                    user = username,
                    pass = newPassword,
                    email = newEmail,
                    country = newCountryCode,
                )
                resp = httpGet(url)
                if (!resp.isNullOrBlank()) break
            }

            val body = resp.orEmpty()
            if (body.isBlank()) return@withContext EditUserResult(ok = false, error = "network")

            try {
                val json = JSONObject(body)
                val ok = json.optBoolean("ok", false)
                if (ok) {
                    EditUserResult(ok = true, error = null)
                } else {
                    val desc = json.optString("error_desc").takeIf { it.isNotBlank() }
                    val code = json.optString("error_code").takeIf { it.isNotBlank() }
                    val result = json.optString("result").takeIf { it.isNotBlank() }
                    EditUserResult(ok = false, error = desc ?: code ?: result ?: "edit_failed")
                }
            } catch (_: Exception) {
                // Some endpoints return plain text. Treat non-empty response as success.
                EditUserResult(ok = true, error = null)
            }
        } catch (e: Exception) {
            EditUserResult(ok = false, error = if (e is java.net.ConnectException || e is java.net.UnknownHostException || e is java.net.SocketTimeoutException) "network" else (e.message ?: e.javaClass.simpleName))
        }
    }

    
    suspend fun deleteUser(
        username: String,
    ): EditUserResult = withContext(Dispatchers.IO) {
        return@withContext try {
            var resp: String? = null
            for (base in EDIT_URLS) {
                val url = buildDeleteUrl(baseUrl = base, user = username)
                resp = httpGet(url)
                if (!resp.isNullOrBlank()) break
            }

            val body = resp.orEmpty()
            if (body.isBlank()) return@withContext EditUserResult(ok = false, error = "network")

            return@withContext try {
                val json = JSONObject(body)
                val ok = json.optBoolean("ok", false)
                if (ok) {
                    EditUserResult(ok = true, error = null)
                } else {
                    val desc = json.optString("error_desc").takeIf { it.isNotBlank() }
                    val code = json.optString("error_code").takeIf { it.isNotBlank() }
                    val result = json.optString("result").takeIf { it.isNotBlank() }
                    EditUserResult(ok = false, error = desc ?: code ?: result ?: "delete_failed")
                }
            } catch (_: Exception) {
                // If backend returns plain text, treat non-empty response as success.
                EditUserResult(ok = true, error = null)
            }
        } catch (e: Exception) {
            EditUserResult(
                ok = false,
                error = if (e is java.net.ConnectException ||
                    e is java.net.UnknownHostException ||
                    e is java.net.SocketTimeoutException
                ) "network" else (e.message ?: e.javaClass.simpleName)
            )
        }
    }

    private fun buildDeleteUrl(
        baseUrl: String,
        user: String,
    ): String {
        val u = URLEncoder.encode(user, "UTF-8")
        // Supported formats:
        //  - ?user=LOGIN&delete=1
        //  - ?user=LOGIN&action=delete
        return "$baseUrl?user=$u&action=delete"
    }

private fun buildUrl(
    baseUrl: String,
    user: String,
    pass: String,
    email: String,
    country: String,
): String {
    val u = URLEncoder.encode(user, "UTF-8")
    val p = URLEncoder.encode(pass, "UTF-8")
    val e = URLEncoder.encode(email, "UTF-8")
    val c = URLEncoder.encode(country, "UTF-8")
    // Server expects: ?user=...&pass=...&type=1&country=...
    // Email is optional on the backend; sending it is harmless even if ignored.
    return "$baseUrl?user=$u&pass=$p&type=1&country=$c&email=$e"
}


    private fun httpGet(urlString: String): String? {
        var url = URL(urlString)
        var redirects = 0

        while (true) {
            val conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 15000
                readTimeout = 20000
                requestMethod = "GET"
                instanceFollowRedirects = false
                setRequestProperty("Accept", "application/json,text/plain,*/*")
                setRequestProperty("User-Agent", "Mozilla/5.0 (Android) LRadio")
                // If we use an IP as a fallback, force virtual host.
                if (url.host == "91.200.41.23") {
                    setRequestProperty("Host", "lradio.in")
                }
            }

            try {
                val code = conn.responseCode

                if (code == HttpURLConnection.HTTP_MOVED_PERM ||
                    code == HttpURLConnection.HTTP_MOVED_TEMP ||
                    code == HttpURLConnection.HTTP_SEE_OTHER ||
                    code == 307 || code == 308
                ) {
                    var location = conn.getHeaderField("Location") ?: return null
                    // If server redirects to HTTPS, force back to HTTP to avoid SSLHandshakeException.
                    if (location.startsWith("https://", ignoreCase = true)) {
                        location = "http://" + location.removePrefix("https://")
                    }
                    if (redirects++ >= 5) return null
                    url = URL(location)
                    continue
                }

                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                return stream?.bufferedReader()?.use { it.readText() }
            } finally {
                conn.disconnect()
            }
        }
    }
}
