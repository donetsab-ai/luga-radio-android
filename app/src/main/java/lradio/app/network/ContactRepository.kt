package lradio.app.network

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

data class ContactResult(val ok: Boolean, val message: String)

/**
 * "Contact the station" form from the About page: POST contact.php (root URL) with
 * {name, email, subject, message, website}; the server e-mails the station via Gmail OAuth.
 * Error messages follow the same wording as the web page (site submitAboutContact).
 */
object ContactRepository {
    suspend fun send(
        context: Context,
        name: String,
        email: String,
        subject: String,
        message: String,
        website: String = ""
    ): ContactResult = withContext(Dispatchers.IO) {
        val body = JSONObject()
            .put("name", name.trim())
            .put("email", email.trim())
            .put("subject", subject.trim())
            .put("message", message.trim())
            .put("website", website.trim())
        val res = SiteApi.postJson(context, "contact.php", body, useRoot = true)
        val j = res.json
        if (res.code in 200..299 && j != null && j.optBoolean("ok", false)) {
            return@withContext ContactResult(true, "Your message has been sent.")
        }
        var failure = j?.optString("message")?.takeIf { it.isNotBlank() }
            ?: "The message could not be sent. Please try again later."
        val code = j?.optString("code").orEmpty()
        if (code.isNotEmpty()) {
            failure = when {
                code == "email_not_configured" -> {
                    val missing = j?.optJSONObject("details")?.optJSONArray("missing")
                    val list = missing?.let { arr ->
                        (0 until arr.length()).map { arr.optString(it) }.filter { it.isNotBlank() }
                    }.orEmpty()
                    "Email service configuration is unavailable. Please contact the site administrator." +
                        if (list.isNotEmpty()) " Missing settings: " + list.joinToString(", ") + "." else ""
                }
                code == "oauth_invalid_grant" ->
                    "Gmail rejected the saved authorization (invalid_grant). Reconnect the configured Gmail account; no password change is needed."
                code.startsWith("oauth") ->
                    "Gmail authentication failed ($code). Please contact the site administrator."
                code.startsWith("gmail_") ->
                    "Gmail could not send the message ($code). Please contact the site administrator."
                else -> failure
            }
        }
        ContactResult(false, failure)
    }
}
