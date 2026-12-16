package lradio.app.network

import android.content.Context
import org.json.JSONObject

/**
 * Track dislike (site: track_dislike.php, 7.10).
 * Requires a signed-in Bearer token; the server subtracts 1 like and enforces a cooldown (429 + retry_after).
 */
data class DislikeResult(
    val ok: Boolean,
    val likes: Int? = null,
    val errorCode: String? = null,
    val errorDesc: String? = null,
    val retryAfterSec: Int? = null
)

suspend fun sendTrackDislike(
    context: Context,
    trackTitle: String,
    token: String
): DislikeResult {
    val t = trackTitle.trim()
    if (t.isBlank()) return DislikeResult(ok = false, errorDesc = "Track is empty")
    val body = JSONObject().put("track", t)
    val resp = SiteApi.postJson(context, "track_dislike.php", body, bearer = token)
    val j = resp.json
    if (resp.ok && j?.optBoolean("ok", false) == true) {
        return DislikeResult(ok = true, likes = if (j.has("likes")) j.optInt("likes") else null)
    }
    val code = j?.optString("error")?.takeIf { it.isNotBlank() } ?: resp.errorCode()
    val retry = if (j?.has("retry_after") == true) j.optInt("retry_after") else null
    return DislikeResult(
        ok = false,
        errorCode = code,
        errorDesc = when (code) {
            "login_required" -> "Sign in to dislike tracks"
            "cooldown" -> "Dislike cooldown: try again in ${retry ?: 0} s"
            "track_not_found" -> "Track not found"
            "method_not_allowed" -> "Dislike is not supported"
            else -> code ?: "Dislike failed"
        },
        retryAfterSec = retry
    )
}
