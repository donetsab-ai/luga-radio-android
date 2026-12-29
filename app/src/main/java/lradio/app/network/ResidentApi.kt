package lradio.app.network

import android.content.Context
import org.json.JSONObject

/**
 * Resident DJ panel of the site (`resident_tools.php`, access level 2 - the main admin is allowed
 * too). Same calls the web panel makes:
 *  - GET  ?section=shows            bound mixshows with description / episodes / comments
 *  - GET  ?section=notify           new comments counter + items
 *  - GET  ?section=upload           bound shows + mixes (max 5 per show)
 *  - POST {action: update_description | mark_seen | mix_apply | mix_edit | mix_delete |
 *          mix_cancel_upload}
 *  - POST ?action=show_logo&author=...            multipart field "avatar"
 *  - POST ?action=mix_upload_chunk&token=&index=&chunks=&filename=  multipart field "chunk"
 */
object ResidentApi {
    suspend fun getSection(context: Context, token: String, section: String): SiteApi.JsonResponse =
        SiteApi.getJson(
            context,
            "resident_tools.php?section=${SiteApi.enc(section)}",
            bearer = token,
            useRoot = true
        )

    suspend fun postAction(
        context: Context,
        token: String,
        body: JSONObject
    ): SiteApi.JsonResponse = SiteApi.postJson(
        context,
        "resident_tools.php",
        body,
        bearer = token,
        useRoot = true
    )

    /** Mixshow logo upload (site `resident_tools.php?action=show_logo&author=...`, field "avatar"). */
    suspend fun postShowLogo(
        context: Context,
        author: String,
        jpegBytes: ByteArray,
        token: String
    ): SiteApi.JsonResponse = SiteApi.postMultipart(
        context = context,
        path = "resident_tools.php?action=show_logo&author=${SiteApi.enc(author)}",
        fields = emptyMap(),
        fileField = "avatar",
        fileName = "avatar.jpg",
        fileBytes = jpegBytes,
        fileMime = "image/jpeg",
        bearer = token,
        useRoot = true
    )

    /**
     * One chunk of the mix upload (site uploads 1 MB chunks to
     * `resident_tools.php?action=mix_upload_chunk&token=<upload token>&index=&chunks=&filename=`).
     * The last chunk validates the mp3 and returns {token, bitrate, duration, size, filename}.
     */
    suspend fun postMixChunk(
        context: Context,
        token: String,
        uploadToken: String,
        index: Int,
        chunks: Int,
        fileName: String,
        bytes: ByteArray
    ): SiteApi.JsonResponse = SiteApi.postMultipart(
        context = context,
        path = "resident_tools.php?action=mix_upload_chunk" +
            "&token=${SiteApi.enc(uploadToken)}" +
            "&index=$index&chunks=$chunks" +
            "&filename=${SiteApi.enc(fileName)}",
        fields = emptyMap(),
        fileField = "chunk",
        fileName = "chunk.bin",
        fileBytes = bytes,
        fileMime = "application/octet-stream",
        bearer = token,
        useRoot = true
    )
}
