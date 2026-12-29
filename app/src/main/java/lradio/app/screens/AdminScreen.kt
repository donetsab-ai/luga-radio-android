package lradio.app.screens

import android.content.Intent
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
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import lradio.app.network.AdminApi
import lradio.app.network.PodcastMainRepository
import lradio.app.network.SiteApi
import lradio.app.playlists.PlaylistStore
import lradio.app.ui.SiteCard
import lradio.app.ui.SiteSectionHeading
import org.json.JSONArray
import org.json.JSONObject
import lradio.app.ui.AppFooterBar
import lradio.app.ui.rememberScrollMemory
import lradio.app.ui.rememberRememberedScrollState
import lradio.app.ui.nightVeil

private data class AdminSection(val id: String, val label: String)

/** The site's admin user bar: standalone pills plus the "Messaging / Audio Base / Status" groups. */
private sealed class AdminBarItem {
    data class Single(val section: AdminSection) : AdminBarItem()
    data class Group(val label: String, val items: List<AdminSection>) : AdminBarItem()
}

private val ADMIN_BAR: List<AdminBarItem> = listOf(
    AdminBarItem.Single(AdminSection("users", "Users")),
    AdminBarItem.Single(AdminSection("schedule", "Air Schedule")),
    AdminBarItem.Single(AdminSection("mix_upload", "Upload Mix")),
    AdminBarItem.Group(
        "Messaging",
        listOf(
            AdminSection("chat", "Chat"),
            AdminSection("comments", "Comments"),
            AdminSection("mailer", "Mailing")
        )
    ),
    AdminBarItem.Single(AdminSection("geo", "Geography")),
    AdminBarItem.Single(AdminSection("guest_submissions", "Guest DJs")),
    AdminBarItem.Single(AdminSection("track_battles", "Track Battles")),
    AdminBarItem.Group(
        "Audio Base",
        listOf(
            AdminSection("tracks", "Track base"),
            AdminSection("track_upload", "Upload tracks"),
            AdminSection("track_scan", "Update Base"),
            AdminSection("covers", "Track covers"),
            AdminSection("proposals", "Cover proposals"),
            AdminSection("cover_finder", "Auto-find covers"),
            AdminSection("podcast_scan", "Update podcast")
        )
    ),
    AdminBarItem.Group(
        "Status",
        listOf(
            AdminSection("listeners", "Listeners"),
            AdminSection("live", "Live counter"),
            AdminSection("ip", "IP"),
            AdminSection("server", "Server")
        )
    )
)

/** Site-like administration screen (web admin panel sections over admin_tools.php / admin_mail.php). */
@Composable
fun AdminScreen(
    onBack: () -> Unit = {},
    onOpenStats: () -> Unit = {},
    onOpenListeners: () -> Unit = {},
    onOpenUploadMix: () -> Unit = {},
    currentUsername: String? = null
) {
    val context = LocalContext.current
    val token = remember { PlaylistStore.getToken(context) }
    var selected by remember { mutableStateOf("users") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                brush = Brush.linearGradient(
                    listOf(
                        Color(0xFFA51A1A),
                        Color(0xFF841616),
                        Color(0xFF5B1010),
                        Color(0xFF3B0B0B)
                    )
                )
            )
            // Site .night-veil on top of this screen's own background.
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
                text = "Administration",
                color = Color.White,
                fontSize = 16.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.Bold
            )
        }

        // Site-like admin user bar: standalone pills + grouped dropdowns (Messaging / Audio Base /
        // Status), see the "My Account" page of the site.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ADMIN_BAR.forEach { item ->
                when (item) {
                    is AdminBarItem.Single -> AdminBarPill(
                        label = item.section.label,
                        selected = selected == item.section.id
                    ) { selected = item.section.id }

                    is AdminBarItem.Group -> {
                        var expanded by remember { mutableStateOf(false) }
                        val groupActive = item.items.any { it.id == selected }
                        Box {
                            AdminBarPill(label = "${item.label} \u25BE", selected = groupActive) {
                                expanded = true
                            }
                            DropdownMenu(
                                expanded = expanded,
                                onDismissRequest = { expanded = false }
                            ) {
                                item.items.forEach { s ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = s.label,
                                                color = if (s.id == selected) Color(0xFFF97519) else Color.White,
                                                fontSize = 12.sp,
                                                fontWeight = if (s.id == selected) FontWeight.Bold else FontWeight.Normal
                                            )
                                        },
                                        onClick = {
                                            selected = s.id
                                            expanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }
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
                    text = "Sign in as administrator to use the admin tools.",
                    color = Color.White,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(16.dp)
                )
            } else {
                val tk = token
                when (selected) {
                    "users" -> AdminUsersSection(tk, currentUsername)
                    "schedule" -> AdminScheduleSection(tk)
                    "mix_upload" -> AdminMixUploadSection(onOpenUploadMix = onOpenUploadMix)
                    "chat" -> AdminChatSection(tk)
                    "comments" -> AdminCommentsSection(tk)
                    "geo" -> AdminGeoSection(tk)
                    "mailer" -> AdminMailSection(tk)
                    "guest_submissions" -> AdminGuestSection(tk)
                    "track_battles" -> AdminBattlesSection(tk)
                    "tracks" -> AdminTracksSection(tk)
                    "track_upload" -> AdminTrackUploadSection(tk)
                    "track_scan" -> AdminCatalogScanSection(tk, kind = "tracks")
                    "covers" -> AdminCoversSection(tk)
                    "proposals" -> AdminProposalsSection(tk)
                    "cover_finder" -> AdminCoverFinderSection(tk)
                    "podcast_scan" -> AdminCatalogScanSection(tk, kind = "podcasts")
                    "live" -> AdminLiveSection(tk)
                    "ip" -> AdminIpSection(tk)
                    "server" -> AdminServerSection()
                    "listeners" -> AdminListenersSection(tk, onOpenStats, onOpenListeners)
                }
            }
        }
    }
}

// ---- shared helpers ---------------------------------------------------------

internal fun JSONArray?.objects(): List<JSONObject> {
    val out = ArrayList<JSONObject>()
    if (this == null) return out
    for (i in 0 until length()) {
        optJSONObject(i)?.let { out.add(it) }
    }
    return out
}

internal fun SiteApi.JsonResponse.isOk(): Boolean {
    val j = json ?: return false
    return code in 200..299 && j.optBoolean("ok", true)
}

@Composable
internal fun AdminPanel(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    SiteCard(modifier = modifier.fillMaxWidth()) {
        SiteSectionHeading(eyebrow = "ADMINISTRATION", title = title)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content
        )
    }
}

/** One pill of the site-like admin user bar (group pills pass the "▾" in the label). */
@Composable
private fun AdminBarPill(label: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(if (selected) Color(0xFFF97519) else Color.White.copy(alpha = 0.08f))
            .border(
                1.dp,
                if (selected) Color(0xFFF97519) else Color.White.copy(alpha = 0.18f),
                shape
            )
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 7.dp)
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
internal fun AdminStatusText(text: String) {
    if (text.isNotBlank()) {
        Text(
            text = text,
            color = Color(0xFFA7E6AC),
            fontSize = 11.sp,
            lineHeight = 14.sp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)
        )
    }
}

@Composable
internal fun AdminLoaderText(text: String = "Loading\u2026") {
    Text(
        text = text,
        color = Color.White.copy(alpha = 0.8f),
        fontSize = 12.sp,
        lineHeight = 15.sp,
        modifier = Modifier.padding(vertical = 8.dp)
    )
}

@Composable
internal fun AdminField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label, fontSize = 11.sp) },
        singleLine = true,
        textStyle = TextStyle(color = Color.White, fontSize = 13.sp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = Color.White,
            unfocusedTextColor = Color.White,
            focusedBorderColor = Color(0xFFF97519),
            unfocusedBorderColor = Color.White.copy(alpha = 0.35f),
            focusedLabelColor = Color(0xFFF97519),
            unfocusedLabelColor = Color.White.copy(alpha = 0.7f),
            cursorColor = Color.White
        ),
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
    )
}

@Composable
internal fun AdminButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    danger: Boolean = false,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(34.dp),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (danger) Color(0xFF9D0101) else Color(0xFFF97519),
            contentColor = if (danger) Color.White else Color(0xFF2A100F)
        )
    ) {
        Text(text = text, fontSize = 11.sp, lineHeight = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

/**
 * Site-like admin record row (.admin-row): rounded card row with a thin light border and
 * translucent background, title + muted subtitle and optional trailing action.
 */
@Composable
internal fun AdminRow(
    title: String,
    subtitle: String = "",
    leading: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    val shape = RoundedCornerShape(10.dp)
    var rowModifier = Modifier
        .fillMaxWidth()
        .clip(shape)
        .background(Color.White.copy(alpha = 0.03f))
        .border(1.dp, Color.White.copy(alpha = 0.10f), shape)
    if (onClick != null) rowModifier = rowModifier.clickable { onClick() }
    Row(
        modifier = rowModifier.padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (leading != null) {
            leading()
            Spacer(Modifier.width(10.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = Color(0xFFFFF6F1),
                fontSize = 12.sp,
                lineHeight = 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = Color(0xFFC0B4B1),
                    fontSize = 11.sp,
                    lineHeight = 13.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            trailing()
        }
    }
}

// ---- sections ---------------------------------------------------------------

@Composable
private fun AdminUsersSection(token: String, currentUsername: String?) {
    val context = LocalContext.current
    var users by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var status by remember { mutableStateOf("") }
    var reload by remember { mutableStateOf(0) }
    var query by remember { mutableStateOf("") }
    var openedName by remember { mutableStateOf<String?>(null) }
    // All Air Schedule shows: the admin binds them to a Resident DJ account (level 2).
    var allShows by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    // A tap on a dialog button can fall through to the row underneath right after the dialog
    // window disappears, so ignore row clicks for a short moment after closing the dialog.
    var dialogClosedAt by remember { mutableStateOf(0L) }
    // Bumped after every avatar upload so AsyncImage reloads the fresh photo.
    var avatarVersion by remember { mutableStateOf(System.currentTimeMillis()) }

    LaunchedEffect(reload) {
        loading = true
        val res = runCatching { AdminApi.getTools(context, "users", token = token) }.getOrNull()
        val j = res?.json
        if (res == null || j == null || !j.optBoolean("ok", false)) {
            status = res?.let { AdminApi.errorMessage(it) } ?: "Failed to load users"
        } else {
            users = j.optJSONArray("users").objects()
            allShows = j.optJSONArray("shows").objects()
        }
        loading = false
    }

    val filtered = remember(users, query) {
        val q = query.trim()
        if (q.isEmpty()) users else users.filter { u ->
            u.optString("username").contains(q, ignoreCase = true) ||
                u.optString("email").contains(q, ignoreCase = true)
        }
    }

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberRememberedScrollState(rememberScrollMemory("admin.users")))) {
        AdminPanel("Users") {
            if (loading) AdminLoaderText()
            AdminStatusText(status)
            // Quick filter: search users by name (or e-mail)
            AdminField(
                value = query,
                onChange = { query = it },
                label = "Search by name"
            )
            if (!loading && filtered.isEmpty()) {
                Text(
                    text = if (users.isEmpty()) "No registered users were found."
                    else "No users match \"${query.trim()}\".",
                    color = Color.White.copy(alpha = 0.75f),
                    fontSize = 12.sp,
                    lineHeight = 15.sp,
                    modifier = Modifier.padding(vertical = 6.dp)
                )
            }
            filtered.forEach { u ->
                val name = u.optString("username")
                val level = u.optInt("level", 0)
                val lastLogin = formatAdminDate(u.optLong("last_login", 0L))
                val subtitle = listOf(
                    u.optString("email"),
                    u.optString("country"),
                    if (lastLogin.isNotBlank()) "Last login: $lastLogin" else ""
                ).filter { it.isNotBlank() }.joinToString(" \u00B7 ")
                AdminRow(
                    title = name + lradio.app.auth.UserLevels.adminSuffix(level),
                    subtitle = subtitle,
                    leading = { AdminUserAvatar(name = name, size = 34.dp, version = avatarVersion) },
                    onClick = {
                        if (System.currentTimeMillis() - dialogClosedAt > 450L) openedName = name
                    }
                ) {
                    Icon(
                        imageVector = Icons.Filled.ChevronRight,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.55f),
                        modifier = Modifier.size(18.dp)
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

    val opened = users.firstOrNull { it.optString("username") == openedName }
    if (opened != null) {
        AdminUserDialog(
            user = opened,
            token = token,
            currentUsername = currentUsername,
            avatarVersion = avatarVersion,
            allShows = allShows,
            onAvatarChanged = { avatarVersion = System.currentTimeMillis() },
            onDismiss = {
                dialogClosedAt = System.currentTimeMillis()
                openedName = null
            },
            onResult = { message ->
                dialogClosedAt = System.currentTimeMillis()
                status = message
                openedName = null
                avatarVersion = System.currentTimeMillis()
                reload++
            }
        )
    }
}

@Composable
private fun AdminLiveSection(token: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var mode by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }
    var status by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        loading = true
        val res = runCatching { AdminApi.getTools(context, "live", token = token) }.getOrNull()
        val j = res?.json
        if (res == null || j == null || !j.optBoolean("ok", false)) {
            status = res?.let { AdminApi.errorMessage(it) } ?: "Failed to load counter mode"
        } else {
            mode = j.optString("mode")
        }
        loading = false
    }

    fun saveMode(value: String) {
        mode = value
        scope.launch {
            val res = runCatching {
                AdminApi.postTools(context, JSONObject().put("action", "live_mode").put("mode", value), token)
            }.getOrNull()
            val j = res?.json
            status = if (res != null && j != null && j.optBoolean("ok", false)) "Counter mode saved: $value"
            else (res?.let { AdminApi.errorMessage(it) } ?: "Request failed")
        }
    }

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberRememberedScrollState(rememberScrollMemory("admin.live")))) {
        AdminPanel("Live listener counter") {
            if (loading) AdminLoaderText()
            AdminStatusText(status)
            AdminFootnote(
                "Number of connected listeners in the player area of the main page, with the change " +
                    "against an hour ago. Data comes from the listener sampler."
            )
            listOf(
                Triple("off", "Off", "The counter is hidden for everyone."),
                Triple("admins", "Admins only", "Visible only to signed-in administrators."),
                Triple("all", "Everyone", "Visible to every visitor, guests included.")
            ).forEach { (value, label, hint) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { if (mode != value) saveMode(value) }
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(selected = mode == value, onClick = { if (mode != value) saveMode(value) })
                    Column {
                        Text(
                            text = label,
                            color = Color.White,
                            fontSize = 12.sp,
                            lineHeight = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = hint,
                            color = Color(0xFFC0B4B1),
                            fontSize = 10.sp,
                            lineHeight = 13.sp
                        )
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

/**
 * Site admin "Upload Mix" (user bar of the "My Account" page): the site pill opens the mix upload
 * form (the same guest_dj_submit.php form as "Submit a mix"). In the app that is the Guest DJ screen.
 */
@Composable
private fun AdminMixUploadSection(onOpenUploadMix: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberRememberedScrollState(rememberScrollMemory("admin.mix_upload")))
    ) {
        AdminPanel("Upload Mix") {
            AdminFootnote(
                "Upload a mix (mp3) to LUGA RADIO - the same form the site's \"Upload Mix\" opens. The mix " +
                    "is sent for review and appears in the mix archive (Mix Shows / Podcast) once approved."
            )
            AdminButton(text = "Open upload form") { onOpenUploadMix() }
        }
        Spacer(Modifier.height(10.dp))
        Spacer(Modifier.weight(1f))
        AppFooterBar()
    }
}

/** File name of a picked document (content:// URI), used for the upload form. */
private fun queryDisplayName(context: android.content.Context, uri: Uri): String? {
    return try {
        context.contentResolver
            .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
    } catch (_: Throwable) {
        null
    }
}

/**
 * Site admin "Upload tracks" (Audio Base -> Upload tracks): pending uploads from
 * admin_tools.php?section=track_upload, the style chips and an mp3 picker that posts the file with
 * action=track_upload_save (see AdminApi.postTrackUpload).
 */
@Composable
private fun AdminTrackUploadSection(token: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var loading by remember { mutableStateOf(true) }
    var genres by remember { mutableStateOf<List<String>>(emptyList()) }
    var genre by remember { mutableStateOf("") }
    var uploads by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var status by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var fileName by remember { mutableStateOf("") }
    var fileBytes by remember { mutableStateOf<ByteArray?>(null) }

    fun load() {
        scope.launch {
            loading = true
            val res = runCatching { AdminApi.getTrackUploads(context, token) }.getOrNull()
            val j = res?.json
            if (res == null || j == null || !j.optBoolean("ok", false)) {
                status = res?.let { AdminApi.errorMessage(it) } ?: "Failed to load the upload list"
            } else {
                val arr = j.optJSONArray("genres")
                val list = ArrayList<String>()
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val v = arr.optString(i).trim()
                        if (v.isNotEmpty()) list.add(v)
                    }
                }
                genres = list
                if (genre.isBlank()) {
                    genre = j.optString("default_genre").trim().ifBlank { list.firstOrNull().orEmpty() }
                }
                uploads = j.optJSONArray("uploads").objects()
            }
            loading = false
        }
    }

    LaunchedEffect(Unit) { load() }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            busy = true
            val picked = runCatching {
                withContext(Dispatchers.IO) {
                    val name = queryDisplayName(context, uri) ?: "upload.mp3"
                    val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    name to bytes
                }
            }.getOrNull()
            busy = false
            if (picked?.second == null) {
                status = "Could not read the selected file"
            } else {
                fileName = picked.first
                fileBytes = picked.second
                status = ""
            }
        }
    }

    fun upload() {
        val bytes = fileBytes ?: return
        val name = fileName.ifBlank { "upload.mp3" }
        val style = genre.ifBlank { "trance" }
        busy = true
        status = ""
        scope.launch {
            val res = runCatching { AdminApi.postTrackUpload(context, style, name, bytes, token) }.getOrNull()
            val j = res?.json
            busy = false
            if (res == null || j == null || !j.optBoolean("ok", false)) {
                status = res?.let { AdminApi.errorMessage(it) } ?: "Upload failed"
                return@launch
            }
            status = "Uploaded: $name ($style)"
            fileBytes = null
            fileName = ""
            load()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberRememberedScrollState(rememberScrollMemory("admin.track_upload")))
    ) {
        AdminPanel("Upload tracks") {
            if (loading) AdminLoaderText()
            AdminStatusText(status)
            AdminFootnote(
                "Adds an mp3 to the track base: the file is stored under mp3_lradio/main/base/<style>/ on " +
                    "the server - the same uploader as \"Upload tracks\" in the site admin."
            )
            if (genres.isNotEmpty()) {
                Text(
                    text = "Style",
                    color = Color.White.copy(alpha = 0.75f),
                    fontSize = 11.sp,
                    lineHeight = 13.sp
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    genres.forEach { g ->
                        val sel = g == genre
                        val shape = RoundedCornerShape(20.dp)
                        Box(
                            modifier = Modifier
                                .clip(shape)
                                .background(if (sel) Color(0xFFF97519) else Color.White.copy(alpha = 0.08f))
                                .border(1.dp, if (sel) Color(0xFFF97519) else Color.White.copy(alpha = 0.18f), shape)
                                .clickable(enabled = !busy) { genre = g }
                                .padding(horizontal = 14.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = g,
                                color = if (sel) Color(0xFF2A100F) else Color.White,
                                fontSize = 11.sp,
                                lineHeight = 13.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = fileName.ifBlank { "No file selected" },
                color = Color(0xFFC0B4B1),
                fontSize = 11.sp,
                lineHeight = 14.sp
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AdminButton(text = "Choose mp3\u2026", enabled = !busy) {
                    picker.launch(arrayOf("audio/mpeg", "audio/*", "*/*"))
                }
                AdminButton(
                    text = if (busy) "Uploading\u2026" else "Upload",
                    enabled = !busy && fileBytes != null && genre.isNotBlank()
                ) { upload() }
            }
            if (uploads.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Uploads: ${uploads.size}",
                    color = Color.White,
                    fontSize = 12.sp,
                    lineHeight = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                uploads.take(15).forEach { u ->
                    val label = listOf("name", "file", "filename", "title", "track")
                        .map { u.optString(it).trim() }
                        .firstOrNull { it.isNotBlank() }
                        .orEmpty()
                    val style = u.optString("genre").trim()
                    val line = listOf(label, style).filter { it.isNotBlank() }.joinToString(" \u00B7 ")
                    if (line.isNotBlank()) {
                        Text(
                            text = line,
                            color = Color(0xFFC0B4B1),
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Spacer(Modifier.weight(1f))
        AppFooterBar()
    }
}

/** Status -> Server: the site links to listeners_sampler.php (it opens in a new browser tab). */
@Composable
private fun AdminServerSection() {
    val context = LocalContext.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberRememberedScrollState(rememberScrollMemory("admin.server")))
    ) {
        AdminPanel("Server status") {
            AdminFootnote(
                "Listener sampler and server status - the same page the site's \"Server\" link opens " +
                    "(listeners_sampler.php): sampler health, 192/128 kbps listener counts, peaks and the " +
                    "listening history graph."
            )
            AdminButton(text = "Open server status") {
                runCatching {
                    context.startActivity(
                        Intent(Intent.ACTION_VIEW, Uri.parse("https://lradio.in/listeners_sampler.php"))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Spacer(Modifier.weight(1f))
        AppFooterBar()
    }
}

/**
 * Site admin "Update Base" (track-scan) and "Update podcast" (podcast-scan): POST admin_tools.php with
 * {action: scan_tracks | scan_podcasts}. The server re-reads the audio directories: new files are
 * added to base.txt / main.txt, tracks whose file is gone are flagged inactive and mixes whose file is
 * gone are marked "removed" - such a mix stays in main.txt so its likes still count towards the show
 * total, but it is no longer listed (see PodcastMainRepository.Episode.removed).
 */
@Composable
private fun AdminCatalogScanSection(token: String, kind: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isTracks = kind == "tracks"
    var busy by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    var inactiveTitles by remember { mutableStateOf<List<String>>(emptyList()) }

    fun rescan() {
        if (busy) return
        busy = true
        status = ""
        inactiveTitles = emptyList()
        scope.launch {
            val action = if (isTracks) "scan_tracks" else "scan_podcasts"
            val res = runCatching {
                AdminApi.postTools(context, JSONObject().put("action", action), token)
            }.getOrNull()
            val j = res?.json
            busy = false
            if (res == null || j == null || !j.optBoolean("ok", false)) {
                status = "The audio catalog could not be rescanned. Check that the server data " +
                    "directories are available and writable."
                return@launch
            }
            if (!isTracks) {
                // The rescan may have flagged mixes as removed: drop the cached main.txt so the
                // Podcast / MixShows lists refresh immediately (the site clears podcastCache too).
                PodcastMainRepository.invalidateCache()
            }
            val added = j.optInt("added", 0)
            status = buildString {
                append("Scan complete. Added $added new file(s).")
                if (isTracks) {
                    val inactive = j.optJSONArray("inactive")
                    val titles = ArrayList<String>()
                    if (inactive != null) {
                        for (i in 0 until inactive.length()) {
                            val t = inactive.optString(i).trim()
                            if (t.isNotEmpty()) titles.add(t)
                        }
                    }
                    inactiveTitles = titles
                    append(" Flagged inactive: ${titles.size}.")
                    val reactivated = j.optInt("reactivated", 0)
                    if (reactivated > 0) append(" Reactivated: $reactivated.")
                } else {
                    append(" Hidden (file removed): ${j.optInt("removed", 0)}.")
                    val reactivated = j.optInt("reactivated", 0)
                    if (reactivated > 0) append(" Restored: $reactivated.")
                }
            }
        }
    }

    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text(if (isTracks) "Rescan the track base?" else "Rescan the podcast base?") },
            text = {
                Text(
                    if (isTracks)
                        "Existing catalog entries are preserved and tracks whose file is gone are flagged inactive."
                    else
                        "Existing catalog entries are preserved; mixes whose file is gone are marked removed and hidden in the lists (their likes still count)."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirm = false
                    rescan()
                }) { Text("Rescan") }
            },
            dismissButton = {
                TextButton(onClick = { confirm = false }) { Text("Cancel") }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberRememberedScrollState(rememberScrollMemory("admin.scan.$kind")))
    ) {
        AdminPanel(if (isTracks) "Update track base" else "Update podcast base") {
            if (busy) AdminLoaderText("Scanning the audio catalog…")
            AdminStatusText(status)
            AdminFootnote(
                if (isTracks)
                    "Re-reads the track audio directories on the server: new files are added to the " +
                        "catalog, tracks whose file is gone are flagged inactive."
                else
                    "Re-reads the podcast audio directory on the server: new mixes are added; mixes " +
                        "whose file is gone are marked removed (hidden in Podcast and MixShows) and " +
                        "their likes still count towards the show total."
            )
            AdminButton(
                text = if (busy) "Scanning…" else if (isTracks) "Update Base" else "Update podcast",
                enabled = !busy
            ) { confirm = true }
            if (inactiveTitles.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Marked inactive",
                    color = Color.White,
                    fontSize = 12.sp,
                    lineHeight = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                inactiveTitles.forEach { title ->
                    Text(
                        text = title,
                        color = Color(0xFFC0B4B1),
                        fontSize = 11.sp,
                        lineHeight = 14.sp,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Spacer(Modifier.weight(1f))
        AppFooterBar()
    }
}

@Composable
private fun AdminIpSection(token: String) {
    val context = LocalContext.current
    var streams by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var status by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        loading = true
        val res = runCatching { AdminApi.getTools(context, "ip", token = token) }.getOrNull()
        val j = res?.json
        if (res == null || j == null || !j.optBoolean("ok", false)) {
            status = res?.let { AdminApi.errorMessage(it) } ?: "Failed to load IP connections"
        } else {
            streams = j.optJSONArray("streams").objects()
        }
        loading = false
    }

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberRememberedScrollState(rememberScrollMemory("admin.ip")))) {
        AdminPanel("IP connections") {
            if (loading) AdminLoaderText()
            AdminStatusText(status)
            if (!loading && streams.isEmpty()) AdminLoaderText("No IP connection records are available.")
            streams.forEach { s ->
                Text(
                    text = s.optString("name"),
                    color = Color(0xFFF97519),
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 6.dp)
                )
                s.optJSONArray("entries").objects().take(60).forEach { e ->
                    AdminRow(
                        title = e.optString("ip"),
                        subtitle = "${e.optInt("connections", 0)} connection(s)"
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
private fun AdminCoversSection(token: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var submitted by remember { mutableStateOf("") }
    var tracks by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    var reload by remember { mutableStateOf(0) }

    LaunchedEffect(reload, submitted) {
        if (submitted.isBlank()) {
            tracks = emptyList()
            return@LaunchedEffect
        }
        loading = true
        val q = "&q=${SiteApi.enc(submitted.trim())}"
        val res = runCatching { AdminApi.getTools(context, "covers", q, token = token) }.getOrNull()
        val j = res?.json
        if (res == null || j == null || !j.optBoolean("ok", false)) {
            status = res?.let { AdminApi.errorMessage(it) } ?: "Search failed"
        } else {
            tracks = j.optJSONArray("tracks").objects()
            status = ""
        }
        loading = false
    }

    fun removeCover(track: String) {
        scope.launch {
            val body = JSONObject().put("action", "track_cover_delete").put("track", track)
            val res = runCatching { AdminApi.postTools(context, body, token) }.getOrNull()
            val j = res?.json
            if (res == null || j == null || !j.optBoolean("ok", false)) {
                status = res?.let { AdminApi.errorMessage(it) } ?: "Request failed"
            } else {
                status = "Cover removed: $track"
                reload++
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberRememberedScrollState(rememberScrollMemory("admin.covers")))) {
        AdminPanel("Track covers") {
            AdminStatusText(status)
            AdminField(query, { query = it }, "Search the track database (artist or title)")
            AdminButton("Search") {
                submitted = query
                reload++
            }
            if (loading) AdminLoaderText("Searching\u2026")
            tracks.take(80).forEach { t ->
                val name = t.optString("name").ifBlank { t.optString("track") }
                val hasCover = t.optBoolean("has_cover", false) ||
                    t.optString("cover").isNotBlank() || t.optBoolean("local", false)
                AdminRow(
                    title = name,
                    subtitle = if (hasCover) "Server cover stored" else "No server cover"
                ) {
                    if (hasCover) {
                        AdminButton("Remove", danger = true) { removeCover(name) }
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

@Composable
private fun AdminProposalsSection(token: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var filter by remember { mutableStateOf("pending") }
    var proposals by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var status by remember { mutableStateOf("") }
    var reload by remember { mutableStateOf(0) }

    LaunchedEffect(reload, filter) {
        loading = true
        val q = "&filter=$filter"
        val res = runCatching { AdminApi.getTools(context, "cover_proposals", q, token = token) }.getOrNull()
        val j = res?.json
        if (res == null || j == null || !j.optBoolean("ok", false)) {
            status = res?.let { AdminApi.errorMessage(it) } ?: "Failed to load proposals"
        } else {
            proposals = j.optJSONArray("proposals").objects()
        }
        loading = false
    }

    fun decide(action: String, proposalId: String, ok: String) {
        scope.launch {
            val body = JSONObject().put("action", action).put("proposal_id", proposalId)
            val res = runCatching { AdminApi.postTools(context, body, token) }.getOrNull()
            val j = res?.json
            if (res == null || j == null || !j.optBoolean("ok", false)) {
                status = res?.let { AdminApi.errorMessage(it) } ?: "Request failed"
            } else {
                status = ok
                reload++
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberRememberedScrollState(rememberScrollMemory("admin.proposals")))) {
        AdminPanel("Cover proposals") {
            if (loading) AdminLoaderText()
            AdminStatusText(status)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("pending" to "Pending", "approved" to "Approved", "rejected" to "Rejected", "all" to "All")
                    .forEach { (f, label) ->
                        AdminFilterChip(label, filter == f) {
                            filter = f
                            reload++
                        }
                    }
            }
            Spacer(Modifier.height(4.dp))
            if (!loading && proposals.isEmpty()) AdminLoaderText("No proposals found.")
            proposals.take(80).forEach { p ->
                val id = p.optString("proposal_id").ifBlank { p.optString("id") }
                val pStatus = p.optString("status")
                val trackName = p.optString("track").ifBlank { p.optString("name").ifBlank { "Proposal" } }
                val user = p.optString("username").ifBlank { p.optString("user") }
                val whenText = formatAdminDate(p.optLong("timestamp", 0L))
                AdminRow(
                    title = trackName.replace(Regex("(?i)\\.mp3$"), ""),
                    subtitle = listOf(
                        if (user.isNotBlank()) "by $user" else "",
                        whenText,
                        pStatus.uppercase()
                    ).filter { it.isNotBlank() }.joinToString(" \u00B7 ")
                ) {
                    if (pStatus.lowercase() == "pending") {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            AdminButton("Approve") {
                                decide("proposal_approve", id, "Cover approved and applied to the track.")
                            }
                            AdminButton("Reject", danger = true) {
                                decide("proposal_reject", id, "Cover proposal rejected.")
                            }
                        }
                    }
                }
                val coverUrl = p.optString("url")
                if (coverUrl.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    AsyncImage(
                        model = SiteApi.siteAbsoluteUrl(coverUrl),
                        contentDescription = "Proposed cover",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(96.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(8.dp))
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
private fun AdminCoverFinderSection(token: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var stats by remember { mutableStateOf<JSONObject?>(null) }
    var status by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var progressText by remember { mutableStateOf("") }

    fun loadStats() {
        scope.launch {
            val res = runCatching { AdminApi.getTools(context, "cover_finder", "&action=stats", token = token) }.getOrNull()
            val j = res?.json
            if (res == null || j == null || !j.optBoolean("ok", false)) {
                status = res?.let { AdminApi.errorMessage(it) } ?: "Could not load statistics."
            } else {
                stats = j.optJSONObject("stats")
            }
        }
    }

    fun startSearch() {
        if (busy) return
        busy = true
        status = "Searching\u2026"
        progressText = ""
        scope.launch {
            var processedTotal = 0
            var foundTotal = 0
            var after = ""
            while (true) {
                val q = "&action=find&limit=3" + if (after.isNotBlank()) "&after=${SiteApi.enc(after)}" else ""
                val res = runCatching { AdminApi.getTools(context, "cover_finder", q, token = token) }.getOrNull()
                val j = res?.json
                if (res == null || !res.isOk() || j == null) {
                    status = "Search failed: " + (res?.let { AdminApi.errorMessage(it) } ?: "error")
                    busy = false
                    return@launch
                }
                val result = j.optJSONObject("result")
                processedTotal += result?.optInt("processed", 0) ?: 0
                foundTotal += result?.optInt("found", 0) ?: 0
                val remaining = result?.optInt("remaining", 0) ?: 0
                progressText = "$processedTotal processed \u00B7 $foundTotal found \u00B7 $remaining left"
                val done = result?.optBoolean("done", true) ?: true
                val next = result?.optString("next").orEmpty()
                if (done || next.isBlank()) break
                after = next
                kotlinx.coroutines.delay(400)
            }
            status = "Search complete. Found $foundTotal cover(s). $progressText"
            busy = false
            loadStats()
        }
    }

    LaunchedEffect(Unit) { loadStats() }

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberRememberedScrollState(rememberScrollMemory("admin.coverfinder")))) {
        AdminPanel("Auto-find covers") {
            AdminStatusText(status)
            val s = stats
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AdminStatCard("Total tracks", s?.optInt("total_tracks", 0) ?: 0, Modifier.weight(1f))
                AdminStatCard("Covers found", s?.optInt("covers_found", 0) ?: 0, Modifier.weight(1f))
                AdminStatCard("Missing covers", s?.optInt("missing", 0) ?: 0, Modifier.weight(1f))
                AdminStatCard("Coverage %", s?.optInt("coverage_percent", 0) ?: 0, Modifier.weight(1f))
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AdminButton(text = if (busy) "Searching\u2026" else "Start search", enabled = !busy) { startSearch() }
                Text(
                    text = "Refresh stats",
                    color = Color(0xFFF97519),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable(enabled = !busy) { loadStats() }
                )
            }
            if (progressText.isNotBlank()) {
                Text(
                    text = progressText,
                    color = Color(0xFFC0B4B1),
                    fontSize = 11.sp,
                    lineHeight = 14.sp
                )
            }
            AdminFootnote(
                "Automatically searches iTunes, Deezer and Cover Art Archive (MusicBrainz) for tracks " +
                    "that are missing a cover and stores the best match locally."
            )
        }
        Spacer(Modifier.height(10.dp))

        // Fill the remaining height so the footer stays at the bottom of short pages.
        Spacer(Modifier.weight(1f))
        // Copyright strip at the bottom of the page (visible only when scrolled to the end).
        AppFooterBar()
    }
}

