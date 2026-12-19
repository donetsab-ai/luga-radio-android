package lradio.app.screens

import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import lradio.app.network.AdminApi
import lradio.app.network.SiteApi
import org.json.JSONArray
import org.json.JSONObject
import lradio.app.ui.AppFooterBar
import lradio.app.ui.rememberScrollMemory
import lradio.app.ui.rememberRememberedScrollState

internal val GDJ_SOCIALS = listOf(
    "instagram" to "Instagram",
    "facebook" to "Facebook",
    "soundcloud" to "SoundCloud",
    "mixcloud" to "Mixcloud",
    "youtube" to "YouTube",
    "other" to "Other"
)

private val GDJ_ERRORS = mapOf(
    "invalid_status" to "This status change is not allowed.",
    "unpublish_first" to "Unpublish the mix before changing its status.",
    "approve_first" to "Approve the submission first.",
    "profile_required" to "Create and publish the DJ profile first.",
    "audio_not_confirmed" to "The audio URL must be https and both confirmations must be checked.",
    "image_unavailable" to "The submission has no usable image.",
    "invalid_email" to "The email address is invalid.",
    "invalid_submission" to "Check the required fields, genre, duration and mix link.",
    "invalid_profile" to "The DJ name is required.",
    "invalid_mix" to "Check the mix title, genre and duration.",
    "invalid_external_url" to "The external link must be a valid http(s) URL.",
    "empty_note" to "The note is empty.",
    "storage_failed" to "The data could not be saved. Check that data/guest_dj is writable."
)

internal fun gdjError(res: SiteApi.JsonResponse?): String {
    val code = res?.json?.optString("error").orEmpty()
    return GDJ_ERRORS[code] ?: (res?.let { AdminApi.errorMessage(it) } ?: "Request failed")
}

/**
 * Admin Guest DJ submissions (site guest_submissions / guest_submission): filterable list,
 * then a detail screen with status buttons, editable submission, notes, public DJ profile
 * and "publish mix" sections.
 */
@Composable
internal fun AdminGuestSection(token: String) {
    val context = LocalContext.current
    var items by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var counts by remember { mutableStateOf<JSONObject?>(null) }
    var statuses by remember { mutableStateOf<JSONObject?>(null) }
    var genres by remember { mutableStateOf<List<String>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var status by remember { mutableStateOf("") }
    var reload by remember { mutableStateOf(0) }
    var filterStatus by remember { mutableStateOf("") }
    var filterGenre by remember { mutableStateOf("") }
    var query by remember { mutableStateOf("") }
    var openedId by remember { mutableStateOf("") }
    var openedTitle by remember { mutableStateOf("") }

    LaunchedEffect(reload, filterStatus, filterGenre) {
        loading = true
        val q = buildString {
            if (filterStatus.isNotBlank()) append("&status=${SiteApi.enc(filterStatus)}")
            if (filterGenre.isNotBlank()) append("&genre=${SiteApi.enc(filterGenre)}")
            if (query.isNotBlank()) append("&q=${SiteApi.enc(query.trim())}")
        }
        val res = runCatching { AdminApi.getTools(context, "guest_submissions", q, token = token) }.getOrNull()
        val j = res?.json
        if (res == null || j == null || !j.optBoolean("ok", false)) {
            status = res?.let { AdminApi.errorMessage(it) } ?: "Failed to load submissions"
        } else {
            items = j.optJSONArray("items").objects()
            counts = j.optJSONObject("counts")
            statuses = j.optJSONObject("statuses")
            genres = j.optJSONArray("genres")?.let { arr ->
                (0 until arr.length()).map { arr.optString(it) }.filter { it.isNotBlank() }
            } ?: emptyList()
        }
        loading = false
    }

    if (openedId.isNotBlank()) {
        AdminGuestDetail(
            id = openedId,
            title = openedTitle,
            token = token,
            onBack = {
                openedId = ""
                openedTitle = ""
                reload++
            }
        )
        return
    }

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberRememberedScrollState(rememberScrollMemory("admin.guest")))) {
        AdminPanel("Guest DJ Submissions") {
            if (loading) AdminLoaderText()
            AdminStatusText(status)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AdminFilterChip(label = "All", selected = filterStatus.isEmpty()) { filterStatus = "" }
                statuses?.keys()?.asSequence()?.toList().orEmpty().forEach { key ->
                    val label = statuses?.optString(key).orEmpty().ifBlank { key }
                    val count = counts?.optInt(key, 0) ?: 0
                    AdminFilterChip(label = "$label ($count)", selected = filterStatus == key) {
                        filterStatus = key
                    }
                }
            }
            AdminField(value = query, onChange = { query = it }, label = "Search DJ or mix title")
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AdminButton(text = "Apply filter") { reload++ }
                if (filterStatus.isNotBlank() || filterGenre.isNotBlank() || query.isNotBlank()) {
                    Text(
                        text = "Reset",
                        color = Color(0xFFF97519),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable {
                            filterStatus = ""
                            filterGenre = ""
                            query = ""
                            reload++
                        }
                    )
                }
            }
            if (genres.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Genre:", color = Color(0xFFC0B4B1), fontSize = 10.sp)
                    AdminFilterChip(label = "Any", selected = filterGenre.isEmpty()) { filterGenre = "" }
                    genres.forEach { g ->
                        AdminFilterChip(label = g, selected = filterGenre == g) {
                            filterGenre = if (filterGenre == g) "" else g
                        }
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            if (!loading && items.isEmpty()) {
                Text(
                    text = "No submissions match these filters.",
                    color = Color.White.copy(alpha = 0.75f),
                    fontSize = 12.sp,
                    lineHeight = 15.sp
                )
            }
            items.forEach { item ->
                val id = item.optString("id")
                val st = item.optString("status")
                val stLabel = statuses?.optString(st).orEmpty().ifBlank { st }
                AdminRow(
                    title = "${item.optString("name").ifBlank { "Guest DJ" }} \u2014 ${item.optString("title")}",
                    subtitle = listOf(
                        stLabel,
                        item.optString("genre"),
                        formatAdminDate(item.optLong("created", 0L))
                    ).filter { it.isNotBlank() }.joinToString(" \u00B7 "),
                    onClick = {
                        openedId = id
                        openedTitle = "${item.optString("name")} \u2014 ${item.optString("title")}"
                    }
                ) {
                    Text(
                        text = "\u203A",
                        color = Color(0xFFF97519),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))

        // Fill the remaining height so the footer stays at the bottom of short pages.
        Spacer(Modifier.weight(1f))
        // Copyright strip at the bottom of the page (visible only when scrolled to the end).
        AppFooterBar()
    }
}
@Composable
internal fun AdminFilterChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(if (selected) Color(0xFFF97519) else Color.White.copy(alpha = 0.08f))
            .border(1.dp, if (selected) Color(0xFFF97519) else Color.White.copy(alpha = 0.18f), shape)
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            color = if (selected) Color(0xFF2A100F) else Color.White,
            fontSize = 11.sp,
            lineHeight = 13.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}
@Composable
private fun AdminGuestDetail(id: String, title: String, token: String, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var loading by remember(id) { mutableStateOf(true) }
    var detail by remember(id) { mutableStateOf<JSONObject?>(null) }
    var status by remember(id) { mutableStateOf("") }
    var busy by remember(id) { mutableStateOf(false) }
    var reload by remember(id) { mutableStateOf(0) }
    var noteText by remember(id) { mutableStateOf("") }

    LaunchedEffect(id, reload) {
        loading = true
        val res = runCatching {
            AdminApi.getTools(context, "guest_submission", "&id=${SiteApi.enc(id)}", token = token)
        }.getOrNull()
        val j = res?.json
        if (res == null || j == null || !j.optBoolean("ok", false)) {
            status = res?.let { AdminApi.errorMessage(it) } ?: "Failed to load the submission"
        } else {
            detail = j
        }
        loading = false
    }

    fun post(body: JSONObject, okMessage: String = "Saved.") {
        if (busy) return
        busy = true
        scope.launch {
            val res = runCatching { AdminApi.postTools(context, body, token) }.getOrNull()
            busy = false
            val j = res?.json
            if (res == null || j == null || !j.optBoolean("ok", false)) {
                status = gdjError(res)
            } else {
                status = okMessage
                if (j.optJSONObject("submission") != null) detail = j else reload++
            }
        }
    }

    val d = detail
    val sub = d?.optJSONObject("submission")
    val dj = d?.optJSONObject("dj")
    val mix = d?.optJSONObject("mix")
    val statuses = d?.optJSONObject("statuses")
    val genres = d?.optJSONArray("genres")?.let { arr ->
        (0 until arr.length()).map { arr.optString(it) }.filter { it.isNotBlank() }
    } ?: emptyList()
    val st = sub?.optString("status").orEmpty()
    val imageData = d?.optString("image_data").orEmpty()

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberRememberedScrollState(rememberScrollMemory("admin.guest.detail")))) {
        AdminPanel("Guest DJ submission") {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "\u2039 Back to list",
                    color = Color(0xFFF97519),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable { onBack() }
                )
                Text(
                    text = title,
                    color = Color(0xFFFFF6F1),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
            if (loading) AdminLoaderText()
            AdminStatusText(status)
            if (sub != null) {
                Text(
                    text = (statuses?.optString(st).orEmpty().ifBlank { st }) +
                        " \u00B7 Received " + formatAdminDate(sub.optLong("created", 0L)) +
                        " \u00B7 ID " + sub.optString("id"),
                    color = Color(0xFFC0B4B1),
                    fontSize = 11.sp,
                    lineHeight = 14.sp
                )
            }
            if (sub != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf("pending" to "Pending", "review" to "Under Review", "approved" to "Approve", "rejected" to "Reject")
                        .forEach { (key, label) ->
                            val lbl = statuses?.optString(key).orEmpty().ifBlank { label }
                            if (st == key) {
                                AdminButton(text = lbl, enabled = !busy) {
                                    post(
                                        JSONObject().put("action", "gdj_status").put("id", id).put("status", key),
                                        "Status: $lbl"
                                    )
                                }
                            } else {
                                Text(
                                    text = lbl,
                                    color = Color(0xFFF97519),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .clickable(enabled = !busy) {
                                            post(
                                                JSONObject().put("action", "gdj_status").put("id", id).put("status", key),
                                                "Status: $lbl"
                                            )
                                        }
                                        .padding(vertical = 8.dp)
                                )
                            }
                        }
                    val mixUrl = sub.optString("mix_url")
                    if (mixUrl.isNotBlank()) {
                        Text(
                            text = "Open mix link \u2197",
                            color = Color(0xFFF97519),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clickable {
                                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(mixUrl))) }
                                }
                                .padding(vertical = 8.dp)
                        )
                    }
                }
                if (st == "approved" || st == "rejected") {
                    val tpl = d.optJSONObject("mail")?.optJSONObject(st)
                    if (tpl != null) {
                        val email = sub.optString("email")
                        Text(
                            text = "Email template",
                            color = Color(0xFFF97519),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.clickable {
                                val uri = Uri.parse(
                                    "mailto:" + Uri.encode(email) +
                                        "?subject=" + Uri.encode(tpl.optString("subject")) +
                                        "&body=" + Uri.encode(tpl.optString("body"))
                                )
                                runCatching { context.startActivity(Intent(Intent.ACTION_SENDTO, uri)) }
                            }
                        )
                    }
                }
                val imgBmp = remember(imageData) {
                    if (imageData.startsWith("data:image")) {
                        runCatching {
                            val bytes = Base64.decode(imageData.substringAfter(","), Base64.DEFAULT)
                            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                        }.getOrNull()
                    } else null
                }
                if (imgBmp != null) {
                    Spacer(Modifier.height(6.dp))
                    Image(
                        bitmap = imgBmp.asImageBitmap(),
                        contentDescription = "Submitted artwork",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(120.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(8.dp))
                    )
                }
                val socials = sub.optJSONObject("socials")
                var fName by remember(d) { mutableStateOf(sub.optString("name")) }
                var fEmail by remember(d) { mutableStateOf(sub.optString("email")) }
                var fCountry by remember(d) { mutableStateOf(sub.optString("country")) }
                var fTitle by remember(d) { mutableStateOf(sub.optString("title")) }
                var fGenre by remember(d) { mutableStateOf(sub.optString("genre")) }
                var fDuration by remember(d) { mutableStateOf(sub.optString("duration")) }
                var fMixUrl by remember(d) { mutableStateOf(sub.optString("mix_url")) }
                var fDesc by remember(d) { mutableStateOf(sub.optString("description")) }
                var fTracklist by remember(d) { mutableStateOf(sub.optString("tracklist")) }
                var fSocials by remember(d) {
                    mutableStateOf(GDJ_SOCIALS.associate { (k, _) -> k to socials?.optString(k).orEmpty() })
                }

                Text("Submission", color = Color(0xFFFFF6F1), fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
                AdminField(value = fName, onChange = { fName = it }, label = "DJ name")
                AdminField(value = fEmail, onChange = { fEmail = it }, label = "Email (private)")
                AdminField(value = fCountry, onChange = { fCountry = it }, label = "Country")
                AdminField(value = fTitle, onChange = { fTitle = it }, label = "Mix title")
                if (genres.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        genres.forEach { g ->
                            AdminFilterChip(label = g, selected = fGenre == g) { fGenre = g }
                        }
                    }
                } else {
                    AdminField(value = fGenre, onChange = { fGenre = it }, label = "Genre")
                }
                AdminField(value = fDuration, onChange = { fDuration = it }, label = "Duration (min)")
                AdminField(value = fMixUrl, onChange = { fMixUrl = it }, label = "Mix URL")
                AdminMultilineField(value = fDesc, onChange = { fDesc = it }, label = "Description", minHeight = 72.dp)
                AdminMultilineField(value = fTracklist, onChange = { fTracklist = it }, label = "Tracklist", minHeight = 96.dp)
                GDJ_SOCIALS.forEach { (key, label) ->
                    AdminField(
                        value = fSocials[key].orEmpty(),
                        onChange = { v -> fSocials = fSocials + (key to v) },
                        label = label
                    )
                }
                AdminButton(text = if (busy) "Saving\u2026" else "Save changes", enabled = !busy) {
                    val body = JSONObject()
                        .put("action", "gdj_update")
                        .put("id", id)
                        .put("name", fName.trim())
                        .put("email", fEmail.trim())
                        .put("country", fCountry.trim())
                        .put("title", fTitle.trim())
                        .put("genre", fGenre)
                        .put("duration", fDuration.trim())
                        .put("mix_url", fMixUrl.trim())
                        .put("description", fDesc)
                        .put("tracklist", fTracklist)
                        .put("socials", JSONObject().apply { fSocials.forEach { (k, v) -> put(k, v.trim()) } })
                    post(body, "Changes saved.")
                }

                // Internal notes
                Text("Internal notes", color = Color(0xFFFFF6F1), fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 10.dp))
                sub.optJSONArray("notes")?.objects().orEmpty().forEach { n ->
                    Column(modifier = Modifier.padding(bottom = 4.dp)) {
                        Text(
                            text = formatAdminDate(n.optLong("time", 0L)) + " \u00B7 " + n.optString("user"),
                            color = Color(0xFFC0B4B1),
                            fontSize = 10.sp,
                            lineHeight = 13.sp
                        )
                        Text(
                            text = n.optString("text"),
                            color = if (n.optBoolean("system", false)) Color(0xFFC0B4B1) else Color(0xFFFFF6F1),
                            fontSize = 12.sp,
                            lineHeight = 15.sp
                        )
                    }
                }
                AdminMultilineField(value = noteText, onChange = { noteText = it }, label = "New note", minHeight = 56.dp)
                Text(
                    text = "Add note",
                    color = Color(0xFFF97519),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable(enabled = !busy && noteText.isNotBlank()) {
                        post(JSONObject().put("action", "gdj_note").put("id", id).put("text", noteText.trim()), "Note added.")
                        noteText = ""
                    }
                )
                if (st == "approved" || st == "published") {
                    val djGenres = dj?.optJSONArray("genres")?.let { arr ->
                        (0 until arr.length()).map { arr.optString(it) }
                    } ?: listOf(sub.optString("genre"))
                    var pName by remember(d) { mutableStateOf(dj?.optString("name") ?: sub.optString("name")) }
                    var pCountry by remember(d) { mutableStateOf(dj?.optString("country") ?: sub.optString("country")) }
                    var pBio by remember(d) { mutableStateOf(dj?.optString("bio").orEmpty()) }
                    var pGenres by remember(d) { mutableStateOf(djGenres.toSet()) }
                    var pUseImage by remember(d) { mutableStateOf(dj?.optString("image").isNullOrEmpty()) }
                    var pPublic by remember(d) { mutableStateOf(dj?.optBoolean("public", false) ?: false) }

                    Text("Public DJ profile", color = Color(0xFFFFF6F1), fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 10.dp))
                    AdminField(value = pName, onChange = { pName = it }, label = "Name")
                    AdminField(value = pCountry, onChange = { pCountry = it }, label = "Country")
                    AdminMultilineField(value = pBio, onChange = { pBio = it }, label = "Biography", minHeight = 72.dp)
                    genres.toList().chunked(3).forEach { rowGenres ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            rowGenres.forEach { g ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Checkbox(
                                        checked = pGenres.contains(g),
                                        enabled = !busy,
                                        onCheckedChange = { c ->
                                            pGenres = if (c) pGenres + g else pGenres - g
                                        }
                                    )
                                    Text(g, color = Color.White, fontSize = 11.sp, maxLines = 1)
                                }
                            }
                        }
                    }
                    if (imageData.isNotBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = pUseImage, enabled = !busy, onCheckedChange = { pUseImage = it })
                            Text("Use the submitted image for the profile", color = Color.White, fontSize = 11.sp)
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = pPublic, enabled = !busy, onCheckedChange = { pPublic = it })
                        Text("Profile is public", color = Color.White, fontSize = 11.sp)
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AdminButton(text = "Save profile", enabled = !busy) {
                            val body = JSONObject()
                                .put("action", "gdj_profile_save")
                                .put("id", id)
                                .put("name", pName.trim())
                                .put("country", pCountry.trim())
                                .put("bio", pBio)
                                .put("use_image", pUseImage)
                                .put("public", pPublic)
                                .put("genres", JSONArray().apply { pGenres.forEach { put(it) } })
                                .put("socials", JSONObject().apply { fSocials.forEach { (k, v) -> put(k, v.trim()) } })
                            post(body, "Profile saved.")
                        }
                        val djUrl = d.optString("dj_url").orEmpty()
                        if (dj != null && djUrl.isNotBlank()) {
                            Text(
                                text = "Open profile \u2197",
                                color = Color(0xFFF97519),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.clickable {
                                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(djUrl))) }
                                }
                            )
                        }
                    }
                    if (dj != null && dj.optBoolean("public", false)) {
                        var mTitle by remember(d) { mutableStateOf(mix?.optString("title") ?: sub.optString("title")) }
                        var mDesc by remember(d) { mutableStateOf(mix?.optString("description") ?: sub.optString("description")) }
                        var mTracklist by remember(d) { mutableStateOf(mix?.optString("tracklist") ?: sub.optString("tracklist")) }
                        var mAudioUrl by remember(d) { mutableStateOf(mix?.optString("audio_url").orEmpty()) }
                        var mAudioConfirmed by remember(d) { mutableStateOf(mix?.optBoolean("audio_confirmed", false) ?: false) }
                        var mBroadcastConfirmed by remember(d) { mutableStateOf(mix?.optBoolean("broadcast_confirmed", false) ?: false) }
                        var mExternalUrl by remember(d) { mutableStateOf(mix?.optString("external_url") ?: sub.optString("mix_url")) }
                        var mUseImage by remember(d) { mutableStateOf(mix?.optString("image").isNullOrEmpty()) }

                        Text("Publish mix", color = Color(0xFFFFF6F1), fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 10.dp))
                        AdminField(value = mTitle, onChange = { mTitle = it }, label = "Title")
                        AdminMultilineField(value = mDesc, onChange = { mDesc = it }, label = "Description", minHeight = 72.dp)
                        AdminMultilineField(value = mTracklist, onChange = { mTracklist = it }, label = "Tracklist", minHeight = 96.dp)
                        AdminField(value = mAudioUrl, onChange = { mAudioUrl = it }, label = "Playable audio URL (https, optional)")
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = mAudioConfirmed, enabled = !busy, onCheckedChange = { mAudioConfirmed = it })
                            Text("I verified that this URL plays in the browser", color = Color.White, fontSize = 11.sp)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = mBroadcastConfirmed, enabled = !busy, onCheckedChange = { mBroadcastConfirmed = it })
                            Text("The DJ gave permission to broadcast and publish", color = Color.White, fontSize = 11.sp)
                        }
                        AdminField(value = mExternalUrl, onChange = { mExternalUrl = it }, label = "External listen link")
                        if (imageData.isNotBlank()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = mUseImage, enabled = !busy, onCheckedChange = { mUseImage = it })
                                Text("Use the submitted image as the mix cover", color = Color.White, fontSize = 11.sp)
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            val published = mix?.optBoolean("published", false) ?: false
                            AdminButton(
                                text = if (published) "Update published mix" else "Publish mix",
                                enabled = !busy
                            ) {
                                val body = JSONObject()
                                    .put("action", "gdj_publish")
                                    .put("id", id)
                                    .put("title", mTitle.trim())
                                    .put("description", mDesc)
                                    .put("tracklist", mTracklist)
                                    .put("audio_url", mAudioUrl.trim())
                                    .put("audio_confirmed", mAudioConfirmed)
                                    .put("broadcast_confirmed", mBroadcastConfirmed)
                                    .put("external_url", mExternalUrl.trim())
                                    .put("use_image", mUseImage)
                                post(body, "Mix published.")
                            }
                            if (published) {
                                Text(
                                    text = "Unpublish",
                                    color = Color(0xFFF97519),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.clickable(enabled = !busy) {
                                        post(JSONObject().put("action", "gdj_unpublish").put("id", id), "Mix unpublished.")
                                    }
                                )
                                val mixUrl = d.optString("mix_url_public").orEmpty()
                                if (mixUrl.isNotBlank()) {
                                    Text(
                                        text = "Open mix page \u2197",
                                        color = Color(0xFFF97519),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.clickable {
                                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(mixUrl))) }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))

        // Fill the remaining height so the footer stays at the bottom of short pages.
        Spacer(Modifier.weight(1f))
        // Copyright strip at the bottom of the page (visible only when scrolled to the end).
        AppFooterBar()
    }
}
