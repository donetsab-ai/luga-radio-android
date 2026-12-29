package lradio.app.screens

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import lradio.app.network.AdminApi
import lradio.app.network.ResidentApi
import lradio.app.ui.AppFooterBar
import lradio.app.ui.rememberScrollMemory
import lradio.app.ui.rememberRememberedScrollState
import org.json.JSONObject
import java.util.Locale
import kotlin.random.Random

private const val MIX_CHUNK_BYTES = 1024 * 1024

/**
 * "Upload Mixshow" (site `loadMixUploadPanel`): pick an mp3 -> 1 MB chunks to
 * `resident_tools.php?action=mix_upload_chunk` -> fill the episode number / extra title /
 * availability and publish with `mix_apply`. Below it the list of the show's mixes (max 5 per
 * show) with Edit (`mix_edit`) and Delete (`mix_delete`).
 */
@Composable
internal fun ResidentUploadSection(token: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var loading by remember { mutableStateOf(true) }
    var status by remember { mutableStateOf("") }
    var reload by remember { mutableStateOf(0) }
    var shows by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var mixes by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var maxMixes by remember { mutableStateOf(5) }

    // Step 1: uploaded temp file
    var uploadToken by remember { mutableStateOf("") }
    var uploadName by remember { mutableStateOf("") }
    var uploadInfo by remember { mutableStateOf("") }
    var uploading by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf(0) }

    // Step 2: mix details
    var showIndex by remember { mutableStateOf(0) }
    var number by remember { mutableStateOf("") }
    var extra by remember { mutableStateOf("") }
    var activateLocal by remember { mutableStateOf("") }
    var publishing by remember { mutableStateOf(false) }

    LaunchedEffect(reload) {
        loading = true
        val res = runCatching { ResidentApi.getSection(context, token, "upload") }.getOrNull()
        val j = res?.json
        if (res == null || j == null || !j.optBoolean("ok", false)) {
            status = res?.let { AdminApi.errorMessage(it) } ?: "The upload page could not be loaded."
        } else {
            shows = j.optJSONArray("shows").objects()
            mixes = j.optJSONArray("mixes").objects()
            maxMixes = j.optInt("max_mixes", 5)
            if (activateLocal.isBlank()) {
                activateLocal = shows.firstOrNull()?.optString("next_air").orEmpty()
            }
        }
        loading = false
    }

    fun prefillActivate(index: Int) {
        val s = shows.getOrNull(index) ?: return
        activateLocal = s.optString("next_air")
    }

    fun uploadFile(uri: Uri) {
        scope.launch {
            uploading = true
            progress = 0
            uploadInfo = ""
            val newToken = randomUploadToken()
            val res = withContext(Dispatchers.IO) {
                uploadMixChunks(context, uri, newToken, token) { percent -> progress = percent }
            }
            uploading = false
            uploadToken = res.first
            uploadName = res.second
            uploadInfo = res.third
            status = if (res.third.isBlank()) res.second else res.third
        }
    }

    val pickMp3 = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) uploadFile(uri)
    }

    fun publish() {
        val show = shows.getOrNull(showIndex) ?: return
        if (uploadToken.isBlank()) {
            status = "Choose and upload an MP3 file first."
            return
        }
        if (activateLocal.isBlank()) {
            status = "Choose the date and time when the mix becomes available."
            return
        }
        publishing = true
        status = "Publishing\u2026"
        scope.launch {
            val body = JSONObject()
                .put("action", "mix_apply")
                .put("token", uploadToken)
                .put("author", show.optString("author"))
                .put("title", show.optString("title"))
                .put("number", number.filter { it.isDigit() }.take(6))
                .put("extra", extra.trim())
                .put("activate_local", activateLocal.trim())
            val res = runCatching { ResidentApi.postAction(context, token, body) }.getOrNull()
            val j = res?.json
            publishing = false
            if (res == null || j == null || !j.optBoolean("ok", false)) {
                status = res?.let { AdminApi.errorMessage(it) } ?: "Publishing failed"
            } else {
                val queued = j.optBoolean("queued", false)
                status = (if (queued) "Mix scheduled: " else "Mix published: ") + j.optString("title")
                uploadToken = ""
                uploadName = ""
                uploadInfo = ""
                progress = 0
                number = ""
                extra = ""
                reload++
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberRememberedScrollState(rememberScrollMemory("resident.upload"))),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        ResidentPanel("Upload Mixshow") {
            if (loading) AdminLoaderText()
            AdminStatusText(status)
            if (!loading && shows.isEmpty()) {
                Text(
                    text = "No mixshow is linked to your account yet. Ask the main admin to link " +
                        "your mixshow in the Users section.",
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = 12.sp,
                    lineHeight = 16.sp
                )
            }
            // Step 1: the mp3 file (1 MB chunks, like the site)
            Text(
                text = "1. Mix file (MP3, at least 128 kbps, up to 500 MB)",
                color = Color.White.copy(alpha = 0.75f),
                fontSize = 11.sp,
                lineHeight = 14.sp
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AdminButton(
                    text = if (uploading) "Uploading\u2026 $progress%" else "Choose MP3\u2026",
                    enabled = !uploading && !publishing
                ) {
                    pickMp3.launch(arrayOf("audio/mpeg", "audio/*", "*/*"))
                }
                if (uploadToken.isNotBlank() && !uploading) {
                    AdminButton(text = "Delete uploaded file", danger = true) {
                        val t = uploadToken
                        uploadToken = ""
                        uploadName = ""
                        uploadInfo = ""
                        progress = 0
                        status = ""
                        scope.launch {
                            runCatching {
                                ResidentApi.postAction(
                                    context,
                                    token,
                                    JSONObject().put("action", "mix_cancel_upload").put("token", t)
                                )
                            }
                        }
                    }
                }
            }
            if (uploadName.isNotBlank()) {
                Text(
                    text = uploadName + if (uploadInfo.isNotBlank()) " \u00B7 $uploadInfo" else "",
                    color = Color(0xFFA7E6AC),
                    fontSize = 11.sp,
                    lineHeight = 14.sp
                )
            }

            // Step 2: mix details
            Text(
                text = "2. Mix details",
                color = Color.White.copy(alpha = 0.75f),
                fontSize = 11.sp,
                lineHeight = 14.sp
            )
            if (shows.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    shows.forEachIndexed { index, s ->
                        val sel = index == showIndex
                        val shape = RoundedCornerShape(20.dp)
                        Box(
                            modifier = Modifier
                                .clip(shape)
                                .background(if (sel) Color(0xFFF97519) else Color.White.copy(alpha = 0.08f))
                                .border(1.dp, if (sel) Color(0xFFF97519) else Color.White.copy(alpha = 0.18f), shape)
                                .clickable(enabled = !publishing) {
                                    showIndex = index
                                    prefillActivate(index)
                                }
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = s.optString("title").ifBlank { s.optString("author") },
                                color = if (sel) Color(0xFF2A100F) else Color.White,
                                fontSize = 11.sp,
                                lineHeight = 13.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }
                }
                shows.getOrNull(showIndex)?.let { s ->
                    Text(
                        text = listOf(
                            s.optString("author"),
                            s.optString("next_air_label")
                        ).filter { it.isNotBlank() }.joinToString(" \u00B7 "),
                        color = Color(0xFFC0B4B1),
                        fontSize = 11.sp,
                        lineHeight = 14.sp
                    )
                }
            }
            AdminField(
                value = number,
                onChange = { v -> number = v.filter { it.isDigit() }.take(6) },
                label = "Episode number (digits only, optional)"
            )
            AdminField(
                value = extra,
                onChange = { extra = it },
                label = "Extra title (optional)"
            )
            AdminField(
                value = activateLocal,
                onChange = { activateLocal = it },
                label = "Available from (Cyprus time, e.g. 2027-01-02T20:00)"
            )
            AdminButton(
                text = if (publishing) "Publishing\u2026" else "Publish mix",
                enabled = !publishing && !uploading && shows.isNotEmpty(),
                onClick = { publish() }
            )
        }

        if (mixes.isNotEmpty()) {
            ResidentPanel("My mixes") {
                Text(
                    text = "Up to $maxMixes mixes per show: the oldest one is removed automatically.",
                    color = Color.White.copy(alpha = 0.65f),
                    fontSize = 10.sp,
                    lineHeight = 13.sp
                )
                mixes.forEach { mix ->
                    ResidentMixRow(
                        mix = mix,
                        token = token,
                        onChanged = { message ->
                            status = message
                            reload++
                        }
                    )
                }
            }
        }

        Spacer(Modifier.height(6.dp))
        Spacer(Modifier.weight(1f))
        AppFooterBar()
    }
}

/** One mix of the show: title, status, likes + Edit (number/extra) and Delete. */
@Composable
private fun ResidentMixRow(
    mix: JSONObject,
    token: String,
    onChanged: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val name = mix.optString("name")
    val status = mix.optString("status")
    val likes = mix.optInt("likes", 0)
    val activateAt = mix.optLong("activate_at", 0L)
    val scheduled = status.equals("scheduled", ignoreCase = true)
    val stateKey = name

    var editing by remember(stateKey) { mutableStateOf(false) }
    var number by remember(stateKey) { mutableStateOf(mix.optString("number").filter { it.isDigit() }) }
    var extra by remember(stateKey) { mutableStateOf(mix.optString("extra")) }
    var busy by remember(stateKey) { mutableStateOf(false) }
    var statusText by remember(stateKey) { mutableStateOf("") }

    val shape = RoundedCornerShape(10.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color.White.copy(alpha = 0.03f))
            .border(1.dp, Color.White.copy(alpha = 0.10f), shape)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = mix.optString("title").ifBlank { name },
            color = Color(0xFFFFF6F1),
            fontSize = 12.sp,
            lineHeight = 15.sp,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = buildString {
                append(if (scheduled) "scheduled" else "active")
                if (scheduled && activateAt > 0L) {
                    append(" \u00B7 ").append(
                        java.time.Instant.ofEpochSecond(activateAt)
                            .atZone(java.time.ZoneId.systemDefault())
                            .format(java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm", Locale.US))
                    )
                }
                append(" \u00B7 ").append(likes).append(if (likes == 1) " like" else " likes")
            },
            color = Color(0xFFC0B4B1),
            fontSize = 10.sp,
            lineHeight = 13.sp
        )

        if (editing) {
            AdminField(
                value = number,
                onChange = { v -> number = v.filter { it.isDigit() }.take(6) },
                label = "Episode number"
            )
            AdminField(value = extra, onChange = { extra = it }, label = "Extra title")
        }
        AdminStatusText(statusText)

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (editing) {
                AdminButton(text = if (busy) "Saving\u2026" else "Save", enabled = !busy) {
                    busy = true
                    scope.launch {
                        val body = JSONObject()
                            .put("action", "mix_edit")
                            .put("name", name)
                            .put("number", number.filter { it.isDigit() })
                            .put("extra", extra.trim())
                        val res = runCatching { ResidentApi.postAction(context, token, body) }.getOrNull()
                        val j = res?.json
                        busy = false
                        if (res == null || j == null || !j.optBoolean("ok", false)) {
                            statusText = res?.let { AdminApi.errorMessage(it) } ?: "Request failed"
                        } else {
                            editing = false
                            onChanged("Mix updated: " + j.optString("title"))
                        }
                    }
                }
                AdminButton(text = "Cancel", enabled = !busy) { editing = false }
            } else {
                AdminButton(text = "Edit", enabled = !busy) { editing = true }
                AdminButton(text = "Delete", danger = true, enabled = !busy) {
                    busy = true
                    scope.launch {
                        val body = JSONObject().put("action", "mix_delete").put("name", name)
                        val res = runCatching { ResidentApi.postAction(context, token, body) }.getOrNull()
                        val j = res?.json
                        busy = false
                        if (res == null || j == null || !j.optBoolean("ok", false)) {
                            statusText = res?.let { AdminApi.errorMessage(it) } ?: "Request failed"
                        } else {
                            onChanged("Mix deleted.")
                        }
                    }
                }
            }
        }
    }
}

/** Random 32-hex upload token (site mixUploadRandomToken). */
private fun randomUploadToken(): String =
    (1..32).map { "0123456789abcdef"[Random.nextInt(16)] }.joinToString("")

/**
 * Streams the picked mp3 to the server in 1 MB chunks (site uploadMixTempFile).
 * Returns (upload token, file name, "info line" like "320 kbps · 59:07").
 */
private suspend fun uploadMixChunks(
    context: Context,
    uri: Uri,
    uploadToken: String,
    bearer: String,
    onProgress: (Int) -> Unit
): Triple<String, String, String> = withContext(Dispatchers.IO) {
    val resolver = context.contentResolver
    var displayName = "mix.mp3"
    var size = -1L
    runCatching {
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
            ?.use { c ->
                if (c.moveToFirst()) {
                    displayName = c.getString(0)?.takeIf { it.isNotBlank() } ?: displayName
                    size = c.getLong(1)
                }
            }
    }
    if (!displayName.lowercase(Locale.US).endsWith(".mp3")) displayName += ".mp3"

    val stream = resolver.openInputStream(uri)
        ?: return@withContext Triple("", "The file could not be read.", "")
    stream.use { input ->
        var index = 0
        var total = if (size > 0) ((size + MIX_CHUNK_BYTES - 1) / MIX_CHUNK_BYTES).toInt() else 0
        var last: lradio.app.network.SiteApi.JsonResponse? = null
        val buffer = ByteArray(MIX_CHUNK_BYTES)
        while (true) {
            var read = 0
            while (read < MIX_CHUNK_BYTES) {
                val n = input.read(buffer, read, MIX_CHUNK_BYTES - read)
                if (n < 0) break
                read += n
            }
            if (read == 0) break
            val part = if (read == MIX_CHUNK_BYTES) buffer else buffer.copyOf(read)
            if (total <= 0) total = index + 1
            val res = ResidentApi.postMixChunk(
                context = context,
                token = bearer,
                uploadToken = uploadToken,
                index = index,
                chunks = total,
                fileName = displayName,
                bytes = part
            )
            last = res
            val j = res.json
            if (res.code !in 200..299 || j == null || !j.optBoolean("ok", false)) {
                val msg = j?.optString("error")?.takeIf { it.isNotBlank() }
                    ?: res.error ?: "HTTP ${res.code}"
                return@withContext Triple("", displayName, "Upload error: $msg")
            }
            index++
            if (total > 0) onProgress(((index.toFloat() / total) * 100f).toInt().coerceIn(0, 100))
            if (read < MIX_CHUNK_BYTES) break
        }
        val j = last?.json ?: return@withContext Triple("", displayName, "Upload failed")
        val info = buildString {
            val bitrate = j.optInt("bitrate", 0)
            if (bitrate > 0) append(bitrate).append(" kbps")
            val duration = j.optLong("duration", 0L)
            if (duration > 0L) {
                if (isNotEmpty()) append(" \u00B7 ")
                append(formatMixMs(duration * 1000L))
            }
        }
        Triple(
            j.optString("token").ifBlank { uploadToken },
            j.optString("filename").ifBlank { displayName },
            info
        )
    }
}
