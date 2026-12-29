package lradio.app.network

import android.content.Context
import org.json.JSONObject

/**
 * Admin endpoints of the site (same calls as the web admin panel):
 *  - admin_tools.php?section=<section>  (GET lists, POST actions)
 *  - admin_stats.php?days=14            (listener statistics)
 *  - admin_mail.php?action=<action>     (e-mail broadcast)
 *
 * NOTE: the site calls the **root** admin_tools.php (`rootUrl('admin_tools.php')`). The copy under
 * /new/ is older and does not know the newest sections (e.g. `track_upload`), so every admin call
 * here uses the root path too (`useRoot = true`).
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
        bearer = token,
        useRoot = true
    )

    suspend fun postTools(
        context: Context,
        body: JSONObject,
        token: String
    ): SiteApi.JsonResponse = SiteApi.postJson(
        context,
        "admin_tools.php",
        body,
        bearer = token,
        useRoot = true
    )

    /**
     * Site admin "Upload tracks" (Audio Base -> Upload tracks): GET admin_tools.php?section=track_upload
     * returns {ok, genres: [...], default_genre, uploads: [...]}.
     */
    suspend fun getTrackUploads(context: Context, token: String): SiteApi.JsonResponse =
        SiteApi.getJson(context, "admin_tools.php?section=track_upload", bearer = token, useRoot = true)

    /**
     * Upload an mp3 to the track base (site admin "Upload tracks"): POST admin_tools.php with
     * {action: track_upload_save, genre} + the audio file. The uploaded files are listed by
     * [getTrackUploads] until the server moves them into mp3_lradio/main/base/<style>/.
     *
     * The site's uploader posts the file in the "file" field; "audio" and "track" are retried when
     * the server answers invalid_request, so the upload works with either field name.
     */
    suspend fun postTrackUpload(
        context: Context,
        genre: String,
        fileName: String,
        bytes: ByteArray,
        token: String
    ): SiteApi.JsonResponse {
        var last: SiteApi.JsonResponse? = null
        for (field in listOf("file", "audio", "track")) {
            val res = SiteApi.postMultipart(
                context = context,
                path = "admin_tools.php",
                fields = mapOf("action" to "track_upload_save", "genre" to genre),
                fileField = field,
                fileName = fileName,
                fileBytes = bytes,
                fileMime = "audio/mpeg",
                bearer = token,
                useRoot = true
            )
            last = res
            val error = res.json?.optString("error").orEmpty()
            if (res.code in 200..299 || error != "invalid_request") return res
        }
        return last ?: SiteApi.JsonResponse(code = 0, json = null, raw = "", error = "upload_failed")
    }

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
        bearer = token,
        useRoot = true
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
        bearer = token,
        useRoot = true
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
