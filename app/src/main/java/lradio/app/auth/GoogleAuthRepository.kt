package lradio.app.auth

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class GoogleSignInResult(
    val ok: Boolean,
    val token: String = "",
    val username: String = "",
    val level: Int = 0,
    val expiresAtSec: Long = 0L,
    val created: Boolean = false,
    val error: String? = null
)

/**
 * "Sign in with Google" using the site's own backend (google_auth.php):
 * the browser part (Google Identity Services) returns an ID token (credential) with our nonce,
 * the server verifies it with Google, finds/creates the account and issues the usual API token.
 * Same flow as the web login page.
 */
object GoogleAuthRepository {
    private const val INDEX_URL_HTTP = "http://lradio.in/new/index.php"
    private const val INDEX_URL_HTTPS = "https://lradio.in/new/index.php"
    private val AUTH_URLS = listOf("http://lradio.in/google_auth.php", "https://lradio.in/google_auth.php")

    /** Web client id is published by the site page config (kept as fallback in case parsing fails). */
    private const val FALLBACK_CLIENT_ID =
        "659621737639-fl3nh8sa4f87umhdsmb08l3s1iehoud4.apps.googleusercontent.com"

    /** Reads the Google client id from the site page (same value the web page uses). */
    suspend fun clientId(): String = withContext(Dispatchers.IO) {
        for (url in listOf(INDEX_URL_HTTP, INDEX_URL_HTTPS)) {
            try {
                val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 8000
                    readTimeout = 8000
                    requestMethod = "GET"
                    setRequestProperty("Accept", "text/html")
                    setRequestProperty("User-Agent", "Mozilla/5.0 (Android) LRadio")
                }
                val html = conn.inputStream.use { it.bufferedReader().readText() }
                conn.disconnect()
                val m = Regex("googleClientId\\s*:\\s*\"([^\"]+)\"").find(html)
                val id = m?.groupValues?.getOrNull(1)?.trim().orEmpty()
                if (id.endsWith(".apps.googleusercontent.com")) return@withContext id
            } catch (_: Throwable) {
                // try the next scheme
            }
        }
        FALLBACK_CLIENT_ID
    }

    /** Exchanges the Google credential for the app login token (POST google_auth.php). */
    suspend fun authenticate(credential: String, nonce: String): GoogleSignInResult = withContext(Dispatchers.IO) {
        val body = JSONObject()
            .put("credential", credential)
            .put("nonce", nonce)
            .toString()
        var lastError: String? = null
        for (url in AUTH_URLS) {
            try {
                val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 10000
                    readTimeout = 20000
                    requestMethod = "POST"
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    setRequestProperty("Accept", "application/json")
                    setRequestProperty("User-Agent", "Mozilla/5.0 (Android) LRadio")
                }
                conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                val code = conn.responseCode
                val stream = if (code >= 400) conn.errorStream else conn.inputStream
                val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
                conn.disconnect()

                val json = runCatching { JSONObject(text.trim().removePrefix("\uFEFF")) }.getOrNull()
                if (json != null && json.optBoolean("ok", false) && json.optString("token").isNotBlank()) {
                    return@withContext GoogleSignInResult(
                        ok = true,
                        token = json.optString("token"),
                        username = json.optString("username"),
                        level = json.optInt("level", 0),
                        expiresAtSec = json.optLong("expires_at", 0L),
                        created = json.optBoolean("created", false)
                    )
                }
                val err = json?.optString("error")?.takeIf { it.isNotBlank() }
                return@withContext GoogleSignInResult(
                    ok = false,
                    error = err ?: if (code == 401) "invalid_google_credential" else "http_$code"
                )
            } catch (t: Throwable) {
                lastError = t.javaClass.simpleName
            }
        }
        GoogleSignInResult(ok = false, error = lastError ?: "network")
    }

    /** Human message for a google_auth.php error code (same texts as the web login page). */
    fun errorMessage(code: String?): String = when (code) {
        "google_sign_in_not_configured" -> "Google sign-in is not configured yet."
        "invalid_google_credential" -> "Google could not verify your account. Please try again."
        "account_email_conflict" ->
            "This email is linked to more than one LUGA RADIO account. Please sign in with your username and password."
        "account_storage_unavailable" -> "Account storage is temporarily unavailable. Please try again later."
        "google_verification_unavailable" -> "Could not contact Google to verify your sign-in. Please try again later."
        "secure_random_unavailable" -> "Secure sign-in is unavailable on the server. Please contact support."
        "invalid_request" -> "Google sign-in expired or could not be verified. Please try again."
        else -> "Google sign-in is temporarily unavailable. Please try again."
    }
}
