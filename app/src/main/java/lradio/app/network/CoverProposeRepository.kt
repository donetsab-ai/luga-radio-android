package lradio.app.network

import android.content.Context

/** User cover proposal (site: track_cover_propose.php, 7.20). Multipart POST with Bearer token. */
data class CoverProposeResult(val ok: Boolean, val error: String?)

object CoverProposeRepository {
    suspend fun propose(
        context: Context,
        track: String,
        imageBytes: ByteArray,
        token: String,
        fileName: String = "cover.jpg",
        mime: String = "image/jpeg"
    ): CoverProposeResult {
        val resp = SiteApi.postMultipart(
            context = context,
            path = "track_cover_propose.php",
            fields = mapOf("track" to track),
            fileField = "cover",
            fileName = fileName,
            fileBytes = imageBytes,
            fileMime = mime,
            bearer = token
        )
        val j = resp.json
        if (resp.ok && j?.optBoolean("ok", false) == true) {
            return CoverProposeResult(ok = true, error = null)
        }
        val code = j?.optString("error")?.takeIf { it.isNotBlank() } ?: resp.error
        val msg = when (code) {
            "authentication_required" -> "Sign in to propose a cover"
            "track_not_found" -> "Track not found"
            "cover_size_invalid" -> "Image is too large (max 5 MB)"
            "cover_type_invalid" -> "Only JPG, PNG or GIF images are allowed"
            "track_proposal_limit" -> "Too many pending proposals for this track"
            "user_proposal_limit" -> "Too many pending proposals from your account"
            else -> code ?: "Failed to propose cover"
        }
        return CoverProposeResult(ok = false, error = msg)
    }
}
