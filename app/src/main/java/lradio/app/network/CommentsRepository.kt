package lradio.app.network

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Track comments (site: comments_api.php, 7.8).
 * GET ?t=<track> is public; POST (add/delete) requires the Bearer token.
 */
data class TrackComment(
    val id: String,
    val user: String,
    val text: String,
    val timeSec: Long,
    val pos: Int,
    val dur: Int,
    val mine: Boolean
)

data class CommentsResult(
    val ok: Boolean,
    val comments: List<TrackComment>,
    val error: String? = null
)

object CommentsRepository {
    private fun parseComments(arr: JSONArray?): List<TrackComment> {
        if (arr == null) return emptyList()
        val out = ArrayList<TrackComment>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val id = o.optString("id").trim()
            if (id.isBlank()) continue
            out += TrackComment(
                id = id,
                user = o.optString("user").trim(),
                text = o.optString("text"),
                timeSec = o.optLong("time", 0L),
                pos = o.optInt("pos", 0),
                dur = o.optInt("dur", 0),
                mine = o.optBoolean("mine", false)
            )
        }
        return out
    }

    suspend fun list(context: Context, track: String, token: String? = null): List<TrackComment>? {
        val t = track.trim()
        if (t.isBlank()) return null
        val resp = SiteApi.getJson(context, "comments_api.php?t=${SiteApi.enc(t)}", bearer = token)
        val j = resp.json ?: return null
        val arr = j.optJSONArray("comments") ?: return null
        return parseComments(arr)
    }

    suspend fun add(
        context: Context,
        track: String,
        text: String,
        token: String,
        posSec: Int = 0,
        durSec: Int = 0
    ): CommentsResult {
        val body = JSONObject()
            .put("action", "add")
            .put("text", text)
            .put("pos", posSec)
            .put("dur", durSec)
        val resp = SiteApi.postJson(context, "comments_api.php?t=${SiteApi.enc(track)}", body, bearer = token)
        val j = resp.json
        if (resp.ok && j != null && j.optBoolean("ok", false)) {
            return CommentsResult(ok = true, comments = parseComments(j.optJSONArray("comments")))
        }
        val rawErr = j?.optString("error")?.takeIf { it.isNotBlank() }
        val msg = when (rawErr) {
            "login_required" -> "Sign in to comment"
            "too_fast" -> "Please wait a few seconds between comments"
            "empty" -> "Comment is empty"
            "track_not_found" -> "Track not found"
            else -> rawErr ?: resp.error ?: "Failed to send comment"
        }
        return CommentsResult(ok = false, comments = emptyList(), error = msg)
    }

    suspend fun delete(context: Context, track: String, commentId: String, token: String): Boolean {
        val body = JSONObject().put("action", "delete").put("id", commentId)
        val resp = SiteApi.postJson(context, "comments_api.php?t=${SiteApi.enc(track)}", body, bearer = token)
        return resp.ok && resp.json?.optBoolean("ok", false) == true
    }
}
