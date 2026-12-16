package lradio.app.network

import android.content.Context

/** Guest DJ submission (site: guest_dj_submit.php, 7.13). */

data class GuestDjForm(
    val name: String,
    val email: String,
    val country: String,
    val title: String,
    val genre: String,
    val duration: String,
    val description: String,
    val tracklist: String,
    val mixUrl: String,
    val socials: Map<String, String> = emptyMap(),
    val consentRules: Boolean = false,
    val consentRights: Boolean = false
)

data class GuestDjResult(
    val ok: Boolean,
    val message: String? = null,
    val reference: String? = null,
    val errors: Map<String, String> = emptyMap()
)

object GuestDjRepository {
    val GENRES: List<String> = listOf(
        "Trance", "Progressive Trance", "Progressive House", "Melodic Techno", "Electronic Music"
    )

    val SOCIAL_FIELDS: List<Pair<String, String>> = listOf(
        "instagram" to "Instagram",
        "facebook" to "Facebook",
        "soundcloud" to "SoundCloud",
        "mixcloud" to "Mixcloud",
        "youtube" to "YouTube",
        "other" to "Other"
    )

    /** GET guest_dj_submit.php returns a short-lived token (must be at least 4 s old on submit). */
    suspend fun token(context: Context): String? {
        val r = SiteApi.getJson(context, "guest_dj_submit.php")
        return r.json?.optString("token")?.takeIf { it.isNotBlank() }
    }

    suspend fun submit(
        context: Context,
        form: GuestDjForm,
        token: String,
        imageBytes: ByteArray? = null,
        imageName: String? = null,
        imageMime: String? = "image/jpeg"
    ): GuestDjResult {
        val fields = LinkedHashMap<String, String>()
        fields["name"] = form.name.trim()
        fields["email"] = form.email.trim().lowercase()
        fields["country"] = form.country.trim()
        fields["title"] = form.title.trim()
        fields["genre"] = form.genre.trim()
        fields["duration"] = form.duration.trim()
        fields["description"] = form.description.trim()
        fields["tracklist"] = form.tracklist.replace("\r\n", "\n").trim()
        fields["mix_url"] = form.mixUrl.trim()
        form.socials.forEach { (k, v) ->
            if (v.isNotBlank()) fields["social_$k"] = v.trim()
        }
        fields["website"] = ""
        fields["token"] = token
        if (form.consentRules) fields["consent_rules"] = "1"
        if (form.consentRights) fields["consent_rights"] = "1"

        val r = SiteApi.postMultipart(
            context = context,
            path = "guest_dj_submit.php",
            fields = fields,
            fileField = if (imageBytes != null) "image" else null,
            fileName = imageName,
            fileBytes = imageBytes,
            fileMime = imageMime
        )
        val j = r.json
        if (r.ok && j?.optBoolean("ok", false) == true) {
            return GuestDjResult(
                ok = true,
                message = j.optString("message").takeIf { it.isNotBlank() },
                reference = j.optString("reference").takeIf { it.isNotBlank() }
            )
        }
        val errs = LinkedHashMap<String, String>()
        j?.optJSONObject("errors")?.let { eo ->
            val keys = eo.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val v = eo.optString(k).trim()
                if (v.isNotBlank()) errs[k] = v
            }
        }
        val msg = j?.optString("message")?.takeIf { it.isNotBlank() }
            ?: errs.values.firstOrNull()
            ?: r.error
            ?: "Submission failed"
        return GuestDjResult(ok = false, message = msg, errors = errs)
    }
}
