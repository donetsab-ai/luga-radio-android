package lradio.app.network

import android.content.Context
import org.json.JSONObject

/**
 * Admin endpoints of the site (same calls as the web admin panel):
 *  - admin_tools.php?section=<section>  (GET lists, POST actions)
 *  - admin_stats.php?days=14            (listener statistics)
 *  - admin_mail.php?action=<action>     (e-mail broadcast)
 */
object AdminApi {
    suspend fun getTools(
        context: Context,
        section: String,
        query: String = "",
        token: String
    ): SiteApi.JsonResponse = SiteApi.getJson(
        context,
        "admin_tools.php?section=${SiteApi.enc(section)}$query",
        bearer = token
    )

    suspend fun postTools(
        context: Context,
        body: JSONObject,
        token: String
    ): SiteApi.JsonResponse = SiteApi.postJson(
        context,
        "admin_tools.php",
        body,
        bearer = token
    )

    /**
     * Upload a user avatar (site admin action: POST admin_tools.php?action=user_avatar&username=...,
     * multipart field "avatar"). The server centre-crops the image to a 512 px JPEG.
     */
    suspend fun postUserAvatar(
        context: Context,
        username: String,
        jpegBytes: ByteArray,
        token: String
    ): SiteApi.JsonResponse = SiteApi.postMultipart(
        context = context,
        path = "admin_tools.php?action=user_avatar&username=${SiteApi.enc(username)}",
        fields = emptyMap(),
        fileField = "avatar",
        fileName = "avatar.jpg",
        fileBytes = jpegBytes,
        fileMime = "image/jpeg",
        bearer = token
    )

    /**
     * Upload a show logo (site admin action: POST admin_tools.php?action=show_logo&author=...,
     * multipart field "avatar"). The server centre-crops it to a 512 px JPEG in img/shows/.
     */
    suspend fun postShowLogo(
        context: Context,
        author: String,
        jpegBytes: ByteArray,
        token: String
    ): SiteApi.JsonResponse = SiteApi.postMultipart(
        context = context,
        path = "admin_tools.php?action=show_logo&author=${SiteApi.enc(author)}",
        fields = emptyMap(),
        fileField = "avatar",
        fileName = "avatar.jpg",
        fileBytes = jpegBytes,
        fileMime = "image/jpeg",
        bearer = token
    )

    /**
     * Track comments moderation (site uses comments_api.php?admin=1, not admin_tools.php):
     *  GET  -> list of tracks with their comments
     *  POST -> {action: "admin_edit"|"admin_delete", hash, id, text}
     */
    suspend fun getCommentsAdmin(context: Context, token: String): SiteApi.JsonResponse = SiteApi.getJson(
        context,
        "comments_api.php?admin=1",
        bearer = token,
        useRoot = true
    )

    suspend fun postCommentAdmin(
        context: Context,
        body: JSONObject,
        token: String
    ): SiteApi.JsonResponse = SiteApi.postJson(
        context,
        "comments_api.php?admin=1",
        body,
        bearer = token,
        useRoot = true
    )

    suspend fun getStats(
        context: Context,
        days: Int,
        token: String,
        live: Boolean = false
    ): SiteApi.JsonResponse = SiteApi.getJson(
        context,
        "admin_stats.php?days=$days" + if (live) "&live=1" else "",
        bearer = token,
        // The live sampler (data/listeners_15s.txt) is read by the domain-root stats endpoint;
        // the /new/ copy returns null listeners/history.
        useRoot = true
    )

    suspend fun getMail(context: Context, action: String, token: String): SiteApi.JsonResponse =
        SiteApi.getJson(context, "admin_mail.php?action=${SiteApi.enc(action)}", bearer = token)

    suspend fun postMail(
        context: Context,
        action: String,
        body: JSONObject,
        token: String
    ): SiteApi.JsonResponse = SiteApi.postJson(
        context,
        "admin_mail.php?action=${SiteApi.enc(action)}",
        body,
        bearer = token
    )

    /** Human message for an admin response error (site error codes/strings). */
    fun errorMessage(res: SiteApi.JsonResponse): String {
        val j = res.json
        val code = j?.optString("error")?.takeIf { it.isNotBlank() }
        val msg = j?.optString("message")?.takeIf { it.isNotBlank() }
        return msg ?: code ?: res.error ?: "Request failed (HTTP ${res.code})"
    }
}
