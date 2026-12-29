package lradio.app.screens

import android.graphics.Bitmap
import android.net.Uri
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import kotlinx.coroutines.launch
import lradio.app.network.AdminApi
import lradio.app.network.ResidentApi
import lradio.app.playlists.PlaylistStore
import lradio.app.ui.AppFooterBar
import lradio.app.ui.SiteCard
import lradio.app.ui.SiteSectionHeading
import lradio.app.ui.nightVeil
import lradio.app.ui.rememberScrollMemory
import lradio.app.ui.rememberRememberedScrollState
import org.json.JSONObject

/** Tabs of the Resident DJ panel (site user bar: Resident DJ / Upload Mix / Listeners). */
private val RESIDENT_TABS = listOf(
    "shows" to "My Mixshows",
    "upload" to "Upload Mix",
    "comments" to "Comments",
    "listeners" to "Listeners"
)

/**
 * Resident DJ panel (access level 2, the main admin is allowed too) - the site's `resident_tools.php`
 * panel: edit the description and logo of the bound mixshows, moderate comments on their episodes,
 * upload new mixes (chunked mp3 upload -> publish into the Air Schedule show) and the Listeners
 * statistics (admin_stats.php, allowed for level 2).
 */
@Composable
fun ResidentDjScreen(
    onBack: () -> Unit = {},
    startTab: String = "shows",
) {
    val context = LocalContext.current
    val token = remember { PlaylistStore.getToken(context) }
    var tab by remember(startTab) { mutableStateOf(startTab) }

    // Opening the panel marks the comments as seen (site: POST {action: mark_seen}).
    LaunchedEffect(Unit) {
        val tk = token
        if (!tk.isNullOrBlank()) {
            runCatching {
                ResidentApi.postAction(context, tk, JSONObject().put("action", "mark_seen"))
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .nightVeil()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = Color.White
                )
            }
            Text(
                text = "Resident DJ",
                color = Color.White,
                fontSize = 16.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RESIDENT_TABS.forEach { (id, label) ->
                val sel = id == tab
                val shape = RoundedCornerShape(20.dp)
                Box(
                    modifier = Modifier
                        .clip(shape)
                        .background(if (sel) Color(0xFFF97519) else Color.White.copy(alpha = 0.08f))
                        .border(1.dp, if (sel) Color(0xFFF97519) else Color.White.copy(alpha = 0.18f), shape)
                        .clickable { tab = id }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = label,
                        color = if (sel) Color(0xFF2A100F) else Color.White,
                        fontSize = 11.sp,
                        lineHeight = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 10.dp)
        ) {
            if (token.isNullOrBlank()) {
                Text(
                    text = "Sign in as a Resident DJ to use this panel.",
                    color = Color.White,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(16.dp)
                )
            } else {
                val tk = token
                when (tab) {
                    "upload" -> ResidentUploadSection(tk)
                    "comments" -> AdminCommentsSection(tk)
                    "listeners" -> AdminListenersSection(tk, onOpenStats = {}, onOpenListeners = {})
                    else -> ResidentShowsSection(tk) { tab = "upload" }
                }
            }
        }
    }
}

/** Resident panel heading card (eyebrow "RESIDENT DJ"). */
@Composable
internal fun ResidentPanel(title: String, content: @Composable () -> Unit) {
    SiteCard(modifier = Modifier.fillMaxWidth()) {
        SiteSectionHeading(eyebrow = "RESIDENT DJ", title = title)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            content()
        }
    }
}

/**
 * "My Mixshows": the mixshows bound to this Resident DJ (site renderResidentPanel). Each card edits
 * the Air Schedule description (`update_description`) and the show logo (`show_logo`).
 */
@Composable
internal fun ResidentShowsSection(token: String, onOpenUpload: () -> Unit = {}) {
    val context = LocalContext.current
    var loading by remember { mutableStateOf(true) }
    var shows by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var status by remember { mutableStateOf("") }
    var reload by remember { mutableStateOf(0) }
    var logoVersion by remember { mutableStateOf(System.currentTimeMillis()) }

    LaunchedEffect(reload) {
        loading = true
        val res = runCatching { ResidentApi.getSection(context, token, "shows") }.getOrNull()
        val j = res?.json
        if (res == null || j == null || !j.optBoolean("ok", false)) {
            status = res?.let { AdminApi.errorMessage(it) } ?: "The Resident DJ data could not be loaded."
        } else {
            status = ""
            shows = j.optJSONArray("shows").objects()
        }
        loading = false
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberRememberedScrollState(rememberScrollMemory("resident.shows"))),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        ResidentPanel("My Mixshows") {
            if (loading) AdminLoaderText()
            AdminStatusText(status)
            Text(
                text = "Edit the description and logo of your mixshows, moderate comments on your " +
                    "episodes and upload new mixes.",
                color = Color.White.copy(alpha = 0.75f),
                fontSize = 11.sp,
                lineHeight = 15.sp
            )
            AdminButton(text = "Upload / manage mixes") { onOpenUpload() }
            if (!loading && shows.isEmpty()) {
                Text(
                    text = "No mixshow is linked to your account yet. Ask the main admin to link " +
                        "your mixshow in the Users section.",
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = 12.sp,
                    lineHeight = 16.sp
                )
            }
        }

        shows.forEach { show ->
            ResidentShowCard(
                show = show,
                token = token,
                logoVersion = logoVersion,
                onLogoUploaded = { logoVersion = System.currentTimeMillis() },
                onSaved = { message ->
                    status = message
                    reload++
                }
            )
        }

        Spacer(Modifier.height(6.dp))
        Spacer(Modifier.weight(1f))
        AppFooterBar()
    }
}

/** One bound mixshow: logo + description (site `.resident-show-card`). */
@Composable
private fun ResidentShowCard(
    show: JSONObject,
    token: String,
    logoVersion: Long,
    onLogoUploaded: () -> Unit,
    onSaved: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val author = show.optString("author").trim()
    val title = show.optString("title").trim()
    val episodes = show.optInt("episodes", 0)
    val comments = show.optInt("comments", 0)
    val newComments = show.optInt("new_comments", 0)
    val stateKey = "$author|$title"

    var description by remember(stateKey) { mutableStateOf(show.optString("description")) }
    var status by remember(stateKey) { mutableStateOf("") }
    var busy by remember(stateKey) { mutableStateOf(false) }
    var cropBitmap by remember(stateKey) { mutableStateOf<Bitmap?>(null) }
    var cropTick by remember(stateKey) { mutableStateOf(0) }

    fun uploadLogo(bytes: ByteArray) {
        busy = true
        status = "Uploading logo\u2026"
        scope.launch {
            val res = runCatching { ResidentApi.postShowLogo(context, author, bytes, token) }.getOrNull()
            val j = res?.json
            busy = false
            if (res == null || j == null || !j.optBoolean("ok", false)) {
                status = res?.let { AdminApi.errorMessage(it) } ?: "The logo could not be saved."
            } else {
                status = "Logo saved."
                onLogoUploaded()
            }
        }
    }

    val pickLogo = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val bmp = decodeAdminImage(context, uri)
        if (bmp == null) {
            status = "Could not read the selected image."
        } else {
            cropBitmap = bmp
            cropTick++
        }
    }

    val toCrop = cropBitmap
    if (toCrop != null) {
        androidx.compose.runtime.key(cropTick) {
            AvatarCropDialog(
                bitmap = toCrop,
                onCancel = { cropBitmap = null },
                onCropped = { bytes ->
                    cropBitmap = null
                    uploadLogo(bytes)
                }
            )
        }
    }

    fun saveDescription() {
        busy = true
        status = "Saving\u2026"
        scope.launch {
            val body = JSONObject()
                .put("action", "update_description")
                .put("author", author)
                .put("title", title)
                .put("description", description.trim())
            val res = runCatching { ResidentApi.postAction(context, token, body) }.getOrNull()
            val j = res?.json
            busy = false
            if (res == null || j == null || !j.optBoolean("ok", false)) {
                status = res?.let { AdminApi.errorMessage(it) } ?: "Request failed"
            } else {
                status = "Description saved."
                onSaved("Mixshow saved: $title")
            }
        }
    }

    SiteCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = title.ifBlank { "Untitled show" },
                color = Color(0xFFFFF6F1),
                fontSize = 14.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = buildString {
                    append(author)
                    append(" \u00B7 ").append(episodes).append(if (episodes == 1) " episode" else " episodes")
                    append(" \u00B7 ").append(comments).append(if (comments == 1) " comment" else " comments")
                    if (newComments > 0) append(" \u00B7 ").append(newComments).append(" new")
                },
                color = Color(0xFFC0B4B1),
                fontSize = 11.sp,
                lineHeight = 14.sp
            )

            AdminShowLogo(author = author, size = 120.dp, version = logoVersion)
            AdminButton(text = if (busy) "Uploading\u2026" else "Change logo", enabled = !busy) {
                pickLogo.launch("image/*")
            }

            AdminMultilineField(
                value = description,
                onChange = { description = it },
                label = "Mixshow description",
                minHeight = 140.dp
            )
            AdminStatusText(status)
            AdminButton(
                text = if (busy) "Saving\u2026" else "Save description",
                enabled = !busy
            ) { saveDescription() }
        }
    }
}

