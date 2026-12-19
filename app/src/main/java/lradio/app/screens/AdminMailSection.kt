package lradio.app.screens

import android.net.Uri
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.text.HtmlCompat
import kotlinx.coroutines.launch
import lradio.app.network.AdminApi
import org.json.JSONArray
import org.json.JSONObject
import lradio.app.ui.AppFooterBar
import lradio.app.ui.rememberScrollMemory
import lradio.app.ui.rememberRememberedScrollState

private val MAILER_EMOJIS = listOf(
    "\uD83C\uDFB5", "\uD83C\uDFB6", "\uD83C\uDFA7", "\uD83D\uDCFB", "\u2764\uFE0F", "\uD83D\uDD25",
    "\u2728", "\uD83C\uDF89", "\uD83C\uDF8A", "\uD83C\uDF1F", "\u26A1", "\uD83C\uDF0D"
)

/**
 * Mailing (site renderAdminMailer): recipients with "Send to all" + filter, subject, HTML editor
 * with formatting toolbar (bold/italic/underline/link/image/emoji), preview, "Send test to me"
 * and batched sending (8 addresses per request) with a per-address log.
 */
@Composable
internal fun AdminMailSection(token: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var loading by remember { mutableStateOf(true) }
    var users by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var configured by remember { mutableStateOf(true) }
    var missing by remember { mutableStateOf("") }
    var query by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf<Set<String>>(emptySet()) }
    var sendAll by remember { mutableStateOf(false) }
    var subject by remember { mutableStateOf("") }
    var html by remember { mutableStateOf("") }
    var preview by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var uploading by remember { mutableStateOf(false) }
    var log by remember { mutableStateOf<List<String>>(emptyList()) }

    LaunchedEffect(Unit) {
        loading = true
        val res = runCatching { AdminApi.getMail(context, "list", token) }.getOrNull()
        val j = res?.json
        if (res == null || j == null || !j.optBoolean("ok", false)) {
            status = res?.let { AdminApi.errorMessage(it) } ?: "Recipients could not be loaded."
        } else {
            users = j.optJSONArray("users").objects()
            configured = j.optBoolean("configured", true)
            missing = j.optJSONArray("missing")?.let { arr ->
                (0 until arr.length()).map { arr.optString(it) }.filter { it.isNotBlank() }.joinToString(", ")
            }.orEmpty()
        }
        loading = false
    }

    val filteredUsers = remember(users, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) users else users.filter {
            (it.optString("username") + " " + it.optString("email")).lowercase().contains(q)
        }
    }
    fun insertSnippet(snippet: String) {
        html = html + snippet
    }

    fun uploadImage(uri: Uri) {
        uploading = true
        status = "Uploading image\u2026"
        scope.launch {
            val bytes = runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()
            if (bytes == null || bytes.isEmpty()) {
                status = "The image could not be read."
                uploading = false
                return@launch
            }
            val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
            val body = JSONObject().put("image", "data:image/jpeg;base64,$b64")
            val res = runCatching { AdminApi.postMail(context, "image", body, token) }.getOrNull()
            val url = res?.json?.optString("url").orEmpty()
            if (res == null || !res.isOk() || url.isBlank()) {
                val code = res?.code ?: 0
                status = when (code) {
                    413 -> "Image is too large for the server."
                    415 -> "Unsupported image type."
                    else -> "The image could not be uploaded."
                }
            } else {
                insertSnippet("<img src=\"$url\" style=\"max-width:100%;height:auto;border-radius:8px;display:block;margin:10px 0;\">")
                status = "Image added to the message."
            }
            uploading = false
        }
    }

    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) uploadImage(uri)
    }

    fun sendTest() {
        if (busy) return
        busy = true
        status = "Sending test\u2026"
        scope.launch {
            val body = JSONObject().put("subject", subject.trim()).put("html", html)
            val res = runCatching { AdminApi.postMail(context, "test", body, token) }.getOrNull()
            val j = res?.json
            busy = false
            status = if (res != null && res.isOk() && j != null) {
                "Test sent to " + j.optString("email")
            } else {
                val code = res?.let { AdminApi.errorMessage(it) } ?: "error"
                val detail = j?.optString("reason").orEmpty().ifBlank {
                    j?.optJSONArray("missing")?.let { arr ->
                        (0 until arr.length()).map { arr.optString(it) }.joinToString(", ")
                    }.orEmpty()
                }
                "Test failed: $code" + if (detail.isNotBlank()) " ($detail)" else ""
            }
        }
    }
    fun sendMessage() {
        if (busy) return
        val mailSubject = subject.trim()
        if (mailSubject.isEmpty()) {
            status = "Add a subject."
            return
        }
        if (html.isBlank() || html.replace(Regex("<[^>]*>"), "").isBlank()) {
            status = "Write the message text."
            return
        }
        if (!sendAll && selected.isEmpty()) {
            status = "Select at least one recipient."
            return
        }
        busy = true
        log = emptyList()
        status = "Sending\u2026"
        scope.launch {
            var sent = 0
            var failed = 0
            var offset = 0
            var total = 0
            val lines = ArrayList<String>()
            while (true) {
                val recipients = JSONArray()
                selected.forEach { recipients.put(it) }
                val body = JSONObject()
                    .put("subject", mailSubject)
                    .put("html", html)
                    .put("all", sendAll)
                    .put("recipients", recipients)
                    .put("offset", offset)
                val res = runCatching { AdminApi.postMail(context, "send", body, token) }.getOrNull()
                val j = res?.json
                if (res == null || !res.isOk() || j == null) {
                    status = "Stopped: " + (res?.let { AdminApi.errorMessage(it) } ?: "error")
                    busy = false
                    log = lines.toList()
                    return@launch
                }
                sent += j.optInt("sent", 0)
                total = j.optInt("total", total)
                val sentTo = j.optJSONArray("sent_to")
                if (sentTo != null) {
                    for (i in 0 until sentTo.length()) lines.add("\u2713 " + sentTo.optString(i))
                }
                val fails = j.optJSONArray("failed").objects()
                failed += fails.size
                fails.forEach { f ->
                    lines.add("\u2717 " + f.optString("email") + " \u2014 " + f.optString("error"))
                }
                offset = j.optInt("offset", offset)
                status = "Sent $sent of $total" + if (failed > 0) " \u00B7 $failed failed" else ""
                log = lines.toList()
                if (j.optBoolean("done", false)) break
            }
            status = "Sent $sent of $total" + if (failed > 0) " \u00B7 $failed failed" else " \u00B7 done"
            busy = false
        }
    }
    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberRememberedScrollState(rememberScrollMemory("admin.mail")))) {
        AdminPanel("E-mail broadcast") {
            if (loading) AdminLoaderText("Loading recipients\u2026")
            AdminStatusText(status)
            if (!configured) {
                Text(
                    text = "Sending is not configured: $missing. The contact form uses the same Gmail credentials.",
                    color = Color(0xFFFFD0AE),
                    fontSize = 11.sp,
                    lineHeight = 14.sp
                )
            }
            if (!loading && users.isEmpty()) {
                Text(
                    text = "No registered accounts have an e-mail address yet.",
                    color = Color(0xFFFFD0AE),
                    fontSize = 11.sp,
                    lineHeight = 14.sp
                )
            }
            val selectedCount = if (sendAll) users.size else selected.size
            Text(
                text = "$selectedCount selected",
                color = Color(0xFFF97519),
                fontSize = 11.sp,
                lineHeight = 14.sp,
                fontWeight = FontWeight.Bold
            )

            Text(
                text = "Recipients",
                color = Color(0xFFFFF6F1),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 4.dp)
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = sendAll,
                    onCheckedChange = { checked ->
                        sendAll = checked
                        if (checked) selected = users.map { it.optString("username") }.toSet()
                    }
                )
                Text("Send to all (${users.size})", color = Color.White, fontSize = 12.sp, lineHeight = 15.sp)
            }
            AdminField(value = query, onChange = { query = it }, label = "Filter by name or e-mail")
            // Recipients live in their own scrollable block (max ~5 rows) so a large user base
            // does not turn the mailing screen into an endless list.
            val recipientsShape = RoundedCornerShape(8.dp)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 240.dp)
                    .clip(recipientsShape)
                    .background(Color.White.copy(alpha = 0.03f))
                    .border(1.dp, Color.White.copy(alpha = 0.10f), recipientsShape)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 4.dp, vertical = 2.dp)
            ) {
                if (!loading && filteredUsers.isEmpty() && users.isNotEmpty()) {
                    Text(
                        text = "No recipients match \"${query.trim()}\".",
                        color = Color.White.copy(alpha = 0.75f),
                        fontSize = 11.sp,
                        lineHeight = 14.sp,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                    )
                }
                filteredUsers.forEach { u ->
                    val name = u.optString("username")
                    val checked = sendAll || selected.contains(name)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !sendAll) {
                                selected = if (selected.contains(name)) selected - name else selected + name
                            }
                            .padding(vertical = 1.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = checked,
                            enabled = !sendAll,
                            onCheckedChange = { c ->
                                selected = if (c) selected + name else selected - name
                            }
                        )
                        Text(name, color = Color.White, fontSize = 12.sp, lineHeight = 15.sp, maxLines = 1)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = u.optString("email"),
                            color = Color(0xFFC0B4B1),
                            fontSize = 10.sp,
                            lineHeight = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
            Text(
                text = "${filteredUsers.size} of ${users.size} shown",
                color = Color(0xFFC0B4B1),
                fontSize = 10.sp,
                lineHeight = 13.sp,
                modifier = Modifier.padding(top = 2.dp)
            )
            Text(
                text = "Message",
                color = Color(0xFFFFF6F1),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 6.dp)
            )
            AdminField(value = subject, onChange = { subject = it.take(180) }, label = "Subject")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MailToolButton("B") { insertSnippet("<b>bold text</b>") }
                MailToolButton("I") { insertSnippet("<i>italic text</i>") }
                MailToolButton("U") { insertSnippet("<u>underlined text</u>") }
                MailToolButton("Link") { insertSnippet("<a href=\"https://lradio.in\">link text</a>") }
                MailToolButton(if (uploading) "\u2026" else "Image") {
                    if (!uploading) pickImage.launch("image/*")
                }
                MAILER_EMOJIS.forEach { e -> MailToolButton(e) { insertSnippet(e) } }
            }
            AdminMultilineField(
                value = html,
                onChange = { html = it },
                label = "Message (HTML)",
                minHeight = 160.dp
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AdminButton(text = "Send", enabled = !busy && !uploading) { sendMessage() }
                Text(
                    text = "Send test to me",
                    color = Color(0xFFF97519),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable(enabled = !busy) { sendTest() }
                )
                Text(
                    text = if (preview) "Hide preview" else "Preview",
                    color = Color(0xFFF97519),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable { preview = !preview }
                )
            }
            if (preview) {
                val shape = RoundedCornerShape(8.dp)
                val rendered = remember(html) {
                    runCatching {
                        HtmlCompat.fromHtml(html, HtmlCompat.FROM_HTML_MODE_LEGACY).toString()
                    }.getOrDefault(html)
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 40.dp)
                        .clip(shape)
                        .background(Color(255, 255, 255, 240))
                        .border(1.dp, Color.White.copy(alpha = 0.2f), shape)
                        .padding(8.dp)
                ) {
                    Text(
                        text = rendered,
                        color = Color(0xFF1A1A1A),
                        fontSize = 12.sp,
                        lineHeight = 16.sp
                    )
                }
            }
            if (log.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    log.forEach { line ->
                        Text(
                            text = line,
                            color = if (line.startsWith("\u2717")) Color(0xFFFF9B94) else Color(0xFFA7E6AC),
                            fontSize = 10.sp,
                            lineHeight = 13.sp
                        )
                    }
                }
            }
            AdminFootnote("Images are uploaded to the server and inserted as absolute links, so they show in any mail client. Emoji are inserted as text.")
        }
        Spacer(Modifier.height(10.dp))

        // Fill the remaining height so the footer stays at the bottom of short pages.
        Spacer(Modifier.weight(1f))
        // Copyright strip at the bottom of the page (visible only when scrolled to the end).
        AppFooterBar()
    }
}

@Composable
private fun MailToolButton(label: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(7.dp)
    Box(
        modifier = Modifier
            .heightIn(min = 30.dp)
            .clip(shape)
            .background(Color.White.copy(alpha = 0.06f))
            .border(1.dp, Color.White.copy(alpha = 0.14f), shape)
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = Color(0xFFFFF6F1),
            fontSize = 12.sp,
            lineHeight = 15.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}
