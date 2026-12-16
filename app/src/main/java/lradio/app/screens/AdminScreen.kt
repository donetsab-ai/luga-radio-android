package lradio.app.screens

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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import lradio.app.network.AdminApi
import lradio.app.network.SiteApi
import lradio.app.playlists.PlaylistStore
import lradio.app.ui.SiteCard
import lradio.app.ui.SiteSectionHeading
import org.json.JSONArray
import org.json.JSONObject

private data class AdminSection(val id: String, val label: String)

private val ADMIN_SECTIONS = listOf(
    AdminSection("users", "Users"),
    AdminSection("schedule", "Air Schedule"),
    AdminSection("chat", "Chat"),
    AdminSection("comments", "Comments"),
    AdminSection("geo", "Geography"),
    AdminSection("mailer", "Mailing"),
    AdminSection("guest_submissions", "Guest DJs"),
    AdminSection("track_battles", "Track Battles"),
    AdminSection("tracks", "Track base"),
    AdminSection("covers", "Covers"),
    AdminSection("proposals", "Cover proposals"),
    AdminSection("cover_finder", "Auto-find covers"),
    AdminSection("live", "Live counter"),
    AdminSection("ip", "IP"),
    AdminSection("links", "Stats / Listeners")
)

/** Site-like administration screen (web admin panel sections over admin_tools.php / admin_mail.php). */
@Composable
fun AdminScreen(
    onBack: () -> Unit = {},
    onOpenStats: () -> Unit = {},
    onOpenListeners: () -> Unit = {},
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

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ADMIN_SECTIONS.forEach { s ->
                val sel = s.id == selected
                val shape = RoundedCornerShape(20.dp)
                Box(
                    modifier = Modifier
                        .clip(shape)
                        .background(if (sel) Color(0xFFF97519) else Color.White.copy(alpha = 0.08f))
                        .border(
                            1.dp,
                            if (sel) Color(0xFFF97519) else Color.White.copy(alpha = 0.18f),
                            shape
                        )
                        .clickable { selected = s.id }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = s.label,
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
                    "chat" -> AdminChatSection(tk)
                    "comments" -> AdminCommentsSection(tk)
                    "geo" -> AdminGeoSection(tk)
                    "mailer" -> AdminMailSection(tk)
                    "guest_submissions" -> AdminGuestSection(tk)
                    "track_battles" -> AdminBattlesSection(tk)
                    "tracks" -> AdminTracksSection(tk)
                    "covers" -> AdminCoversSection(tk)
                    "proposals" -> AdminProposalsSection(tk)
                    "cover_finder" -> AdminCoverFinderSection(tk)
                    "live" -> AdminLiveSection(tk)
                    "ip" -> AdminIpSection(tk)
                    "links" -> AdminLinksSection(onOpenStats, onOpenListeners)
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
    enabled: Boolean = true,
    danger: Boolean = false,
    modifier: Modifier = Modifier,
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

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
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
                    title = if (level == 1) "$name  (admin)" else if (level == 2) "$name  (pro)" else name,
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
    }

    val opened = users.firstOrNull { it.optString("username") == openedName }
    if (opened != null) {
        AdminUserDialog(
            user = opened,
            token = token,
            currentUsername = currentUsername,
            avatarVersion = avatarVersion,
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
private fun AdminScheduleSection(token: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var shows by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var status by remember { mutableStateOf("") }
    var reload by remember { mutableStateOf(0) }
    var day by remember { mutableStateOf("1") }
    var time by remember { mutableStateOf("12:00") }
    var title by remember { mutableStateOf("") }
    var author by remember { mutableStateOf("") }
    var w1 by remember { mutableStateOf(true) }
    var w2 by remember { mutableStateOf(true) }
    var w3 by remember { mutableStateOf(true) }
    var w4 by remember { mutableStateOf(true) }
    val dayNames = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

    LaunchedEffect(reload) {
        loading = true
        val res = runCatching { AdminApi.getTools(context, "schedule", token = token) }.getOrNull()
        val j = res?.json
        if (res == null || j == null || !j.optBoolean("ok", false)) {
            status = res?.let { AdminApi.errorMessage(it) } ?: "Failed to load schedule"
        } else {
            shows = j.optJSONArray("shows").objects()
        }
        loading = false
    }

    fun action(body: JSONObject, ok: String) {
        scope.launch {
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

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        AdminPanel("Air Schedule") {
            if (loading) AdminLoaderText()
            AdminStatusText(status)
            AdminField(day, { day = it }, "Day (1 = Mon \u2026 7 = Sun)")
            AdminField(time, { time = it }, "Time (HH:mm)")
            AdminField(title, { title = it }, "Show title")
            AdminField(author, { author = it }, "DJ / author")
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = w1, onCheckedChange = { w1 = it })
                Text("W1", color = Color.White, fontSize = 11.sp)
                Checkbox(checked = w2, onCheckedChange = { w2 = it })
                Text("W2", color = Color.White, fontSize = 11.sp)
                Checkbox(checked = w3, onCheckedChange = { w3 = it })
                Text("W3", color = Color.White, fontSize = 11.sp)
                Checkbox(checked = w4, onCheckedChange = { w4 = it })
                Text("W4", color = Color.White, fontSize = 11.sp)
            }
            Spacer(Modifier.height(4.dp))
            AdminButton("Add show") {
                val body = JSONObject()
                    .put("action", "add_schedule")
                    .put("day", day.trim().toIntOrNull()?.coerceIn(1, 7) ?: 1)
                    .put("time", time.trim())
                    .put("title", title.trim())
                    .put("author", author.trim())
                    .put("week0", if (w1) 1 else 0)
                    .put("week1", if (w2) 1 else 0)
                    .put("week2", if (w3) 1 else 0)
                    .put("week3", if (w4) 1 else 0)
                    .put("description", "")
                action(body, "Show added")
                title = ""
            }
            Spacer(Modifier.height(8.dp))
            shows.sortedWith(compareBy({ it.optInt("day", 1) }, { it.optString("time") })).forEach { s ->
                val d = (s.optInt("day", 1) - 1).coerceIn(0, 6)
                AdminRow(
                    title = "${s.optString("time")}  ${s.optString("title")}",
                    subtitle = "${dayNames[d]} \u00B7 ${s.optString("author")}"
                ) {
                    AdminButton("Delete", danger = true) {
                        action(
                            JSONObject().put("action", "delete_schedule").put("index", s.optInt("index", -1)),
                            "Show deleted"
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun AdminChatSection(token: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var messages by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var status by remember { mutableStateOf("") }
    var reload by remember { mutableStateOf(0) }

    LaunchedEffect(reload) {
        loading = true
        val res = runCatching { AdminApi.getTools(context, "chat", token = token) }.getOrNull()
        val j = res?.json
        if (res == null || j == null || !j.optBoolean("ok", false)) {
            status = res?.let { AdminApi.errorMessage(it) } ?: "Failed to load chat"
        } else {
            messages = j.optJSONArray("messages").objects()
        }
        loading = false
    }

    fun delete(index: Int) {
        scope.launch {
            val res = runCatching {
                AdminApi.postTools(context, JSONObject().put("action", "delete_chat").put("index", index), token)
            }.getOrNull()
            val j = res?.json
            if (res == null || j == null || !j.optBoolean("ok", false)) {
                status = res?.let { AdminApi.errorMessage(it) } ?: "Request failed"
            } else {
                status = "Message deleted"
                reload++
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        AdminPanel("Chat moderation") {
            if (loading) AdminLoaderText()
            AdminStatusText(status)
            messages.reversed().forEach { m ->
                AdminRow(
                    title = "${m.optString("username")}  ${m.optString("time")}",
                    subtitle = m.optString("message")
                ) {
                    AdminButton("Delete", danger = true) { delete(m.optInt("index", -1)) }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun AdminCommentsSection(token: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var tracks by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var status by remember { mutableStateOf("") }
    var reload by remember { mutableStateOf(0) }

    LaunchedEffect(reload) {
        loading = true
        val res = runCatching { AdminApi.getTools(context, "comments", token = token) }.getOrNull()
        val j = res?.json
        if (res == null || j == null || !j.optBoolean("ok", false)) {
            status = res?.let { AdminApi.errorMessage(it) } ?: "Failed to load comments"
        } else {
            tracks = j.optJSONArray("tracks").objects()
        }
        loading = false
    }

    fun delete(hash: String, id: String) {
        scope.launch {
            val body = JSONObject().put("action", "admin_delete").put("hash", hash).put("id", id)
            val res = runCatching { AdminApi.postTools(context, body, token) }.getOrNull()
            val j = res?.json
            if (res == null || j == null || !j.optBoolean("ok", false)) {
                status = res?.let { AdminApi.errorMessage(it) } ?: "Request failed"
            } else {
                status = "Comment deleted"
                reload++
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        AdminPanel("Track comments") {
            if (loading) AdminLoaderText()
            AdminStatusText(status)
            tracks.forEach { t ->
                val trackName = t.optString("track")
                val hash = t.optString("hash")
                Text(
                    text = trackName,
                    color = Color(0xFFF97519),
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 6.dp)
                )
                t.optJSONArray("comments").objects().reversed().forEach { c ->
                    AdminRow(
                        title = c.optString("user"),
                        subtitle = c.optString("text")
                    ) {
                        AdminButton("Delete", danger = true) {
                            delete(hash, c.optString("id"))
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun AdminGeoSection(token: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var countries by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var source by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }
    var status by remember { mutableStateOf("") }
    var reload by remember { mutableStateOf(0) }
    var password by remember { mutableStateOf("") }

    LaunchedEffect(reload) {
        loading = true
        val res = runCatching { AdminApi.getTools(context, "geo", token = token) }.getOrNull()
        val j = res?.json
        if (res == null || j == null || !j.optBoolean("ok", false)) {
            status = res?.let { AdminApi.errorMessage(it) } ?: "Failed to load geography"
        } else {
            countries = j.optJSONObject("data")?.optJSONArray("countries").objects()
            source = j.optString("password_source")
        }
        loading = false
    }

    fun action(body: JSONObject, ok: String) {
        scope.launch {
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

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        AdminPanel("Listener geography") {
            if (loading) AdminLoaderText()
            AdminStatusText(status)
            if (source.isNotBlank()) {
                Text(
                    text = "Password source: $source",
                    color = Color(0xFFC0B4B1),
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    modifier = Modifier.padding(vertical = 2.dp)
                )
            }
            AdminButton("Clear data", danger = true) {
                action(JSONObject().put("action", "geo_purge"), "Geography data cleared")
            }
            Spacer(Modifier.height(4.dp))
            AdminField(password, { password = it }, "Shoutcast admin password")
            AdminButton("Save password") {
                action(JSONObject().put("action", "geo_password").put("password", password), "Password saved")
                password = ""
            }
            Spacer(Modifier.height(6.dp))
            countries.take(60).forEach { c ->
                AdminRow(
                    title = c.optString("country").ifBlank { c.optString("cc") },
                    subtitle = "now: ${c.optInt("current", 0)} \u00B7 today: ${c.optInt("today", 0)}"
                )
            }
        }
        Spacer(Modifier.height(10.dp))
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

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        AdminPanel("Live listener counter") {
            if (loading) AdminLoaderText()
            AdminStatusText(status)
            listOf(
                "off" to "Off",
                "admins" to "Admins only",
                "all" to "Everyone"
            ).forEach { (value, label) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { if (mode != value) saveMode(value) }
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(selected = mode == value, onClick = { if (mode != value) saveMode(value) })
                    Text(text = label, color = Color.White, fontSize = 12.sp, lineHeight = 15.sp)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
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

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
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
    }
}

@Composable
private fun AdminBattlesSection(token: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var battles by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var status by remember { mutableStateOf("") }
    var reload by remember { mutableStateOf(0) }

    LaunchedEffect(reload) {
        loading = true
        val res = runCatching { AdminApi.getTools(context, "track_battles", token = token) }.getOrNull()
        val j = res?.json
        if (res == null || j == null || !j.optBoolean("ok", false)) {
            status = res?.let { AdminApi.errorMessage(it) } ?: "Failed to load battles"
        } else {
            battles = j.optJSONArray("battles").objects()
        }
        loading = false
    }

    fun action(body: JSONObject, ok: String) {
        scope.launch {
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

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        AdminPanel("Track Battles") {
            if (loading) AdminLoaderText()
            AdminStatusText(status)
            AdminButton("Generate random battle") {
                action(JSONObject().put("action", "battle_generate"), "Random battle generated")
            }
            Spacer(Modifier.height(6.dp))
            battles.forEach { b ->
                val id = b.optString("battle_id").ifBlank { b.optString("id") }
                val st = b.optString("status").lowercase()
                AdminRow(
                    title = b.optString("title").ifBlank { id },
                    subtitle = "${b.optString("date")} \u00B7 ${b.optString("status")}"
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (st != "active") {
                            AdminButton("Activate") {
                                action(
                                    JSONObject().put("action", "battle_activate").put("id", id),
                                    "Battle activated"
                                )
                            }
                        }
                        if (st == "active") {
                            AdminButton("Cancel", danger = true) {
                                action(
                                    JSONObject().put("action", "battle_cancel").put("id", id),
                                    "Battle cancelled"
                                )
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun AdminGuestSection(token: String) {
    val context = LocalContext.current
    var items by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var status by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        loading = true
        val res = runCatching { AdminApi.getTools(context, "guest_submissions", token = token) }.getOrNull()
        val j = res?.json
        if (res == null || j == null || !j.optBoolean("ok", false)) {
            status = res?.let { AdminApi.errorMessage(it) } ?: "Failed to load submissions"
        } else {
            items = j.optJSONArray("items").objects().ifEmpty { j.optJSONArray("submissions").objects() }
        }
        loading = false
    }

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        AdminPanel("Guest DJ submissions") {
            if (loading) AdminLoaderText()
            AdminStatusText(status)
            if (!loading && items.isEmpty()) AdminLoaderText("No submissions yet.")
            items.forEach { g ->
                val name = listOf(
                    g.optString("dj_name"),
                    g.optString("name"),
                    g.optString("title"),
                    g.optString("email")
                ).firstOrNull { it.isNotBlank() }.orEmpty()
                AdminRow(
                    title = name.ifBlank { "Submission" },
                    subtitle = listOf(g.optString("status"), g.optString("genre"), g.optString("created_at"))
                        .filter { it.isNotBlank() }
                        .joinToString(" \u00B7 ")
                )
            }
        }
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun AdminTracksSection(token: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var tracks by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var total by remember { mutableStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    var status by remember { mutableStateOf("") }
    var reload by remember { mutableStateOf(0) }
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("all") }

    LaunchedEffect(reload, filter) {
        loading = true
        val q = "&filter=$filter&sort=name&dir=asc&offset=0&q=${SiteApi.enc(query.trim())}"
        val res = runCatching { AdminApi.getTools(context, "tracks", q, token = token) }.getOrNull()
        val j = res?.json
        if (res == null || j == null || !j.optBoolean("ok", false)) {
            status = res?.let { AdminApi.errorMessage(it) } ?: "Failed to load track base"
        } else {
            tracks = j.optJSONArray("tracks").objects()
            total = j.optInt("total", tracks.size)
        }
        loading = false
    }

    fun action(body: JSONObject, ok: String) {
        scope.launch {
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

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        AdminPanel("Track base") {
            if (loading) AdminLoaderText()
            AdminStatusText(status)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AdminButton("Update Base") {
                    action(JSONObject().put("action", "scan_tracks"), "Track base rescanned")
                }
                AdminButton("Update podcast") {
                    action(JSONObject().put("action", "scan_podcasts"), "Podcast base rescanned")
                }
            }
            AdminField(query, { query = it }, "Search (artist or title)")
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("all" to "All", "active" to "Active", "inactive" to "Inactive").forEach { (id, label) ->
                    AdminButton(if (id == filter) "[$label]" else label) {
                        filter = id
                        reload++
                    }
                }
            }
            Text(
                text = "Showing ${tracks.size} of $total track(s)",
                color = Color(0xFFC0B4B1),
                fontSize = 11.sp,
                modifier = Modifier.padding(vertical = 4.dp)
            )
            tracks.take(120).forEach { t ->
                val name = t.optString("name")
                val active = t.optInt("active", 1) == 1 || t.optBoolean("active", false)
                AdminRow(
                    title = name,
                    subtitle = "${t.optString("style")} \u00B7 ${if (active) "active" else "inactive"}"
                ) {
                    AdminButton(if (active) "Disable" else "Enable", danger = active) {
                        action(
                            JSONObject().put("action", "track_state").put("name", name).put("active", if (active) 0 else 1),
                            "Track updated: $name"
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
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

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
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

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        AdminPanel("Cover proposals") {
            if (loading) AdminLoaderText()
            AdminStatusText(status)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("pending", "approved", "rejected", "all").forEach { f ->
                    AdminButton(if (f == filter) "[$f]" else f) {
                        filter = f
                        reload++
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            if (!loading && proposals.isEmpty()) AdminLoaderText("No proposals found.")
            proposals.take(80).forEach { p ->
                val id = p.optString("proposal_id").ifBlank { p.optString("id") }
                AdminRow(
                    title = p.optString("track").ifBlank { p.optString("name").ifBlank { "Proposal" } },
                    subtitle = listOf(p.optString("user"), p.optString("status")).filter { it.isNotBlank() }.joinToString(" \u00B7 ")
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AdminButton("Approve") { decide("proposal_approve", id, "Proposal approved") }
                        AdminButton("Reject", danger = true) { decide("proposal_reject", id, "Proposal rejected") }
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
    }
}

private fun adminJsonSummary(j: JSONObject?): String {
    if (j == null) return "No data"
    val sb = StringBuilder()
    val keys = j.keys()
    while (keys.hasNext()) {
        val k = keys.next()
        val v = j.opt(k)
        if (v is String || v is Number || v is Boolean) {
            if (sb.isNotEmpty()) sb.append(" \u00B7 ")
            sb.append(k).append(": ").append(v)
        }
    }
    return sb.toString().ifBlank { "Done" }
}

@Composable
private fun AdminCoverFinderSection(token: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var info by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    fun call(actionQuery: String) {
        if (busy) return
        busy = true
        scope.launch {
            val res = runCatching { AdminApi.getTools(context, "cover_finder", actionQuery, token = token) }.getOrNull()
            info = if (res == null) "Request failed" else if (res.isOk()) adminJsonSummary(res.json) else AdminApi.errorMessage(res)
            busy = false
        }
    }

    LaunchedEffect(Unit) { call("&action=stats") }

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        AdminPanel("Auto-find covers") {
            AdminStatusText(info)
            if (busy) AdminLoaderText("Working\u2026")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AdminButton("Refresh stats") { call("&action=stats") }
                AdminButton("Start search") { call("&action=find&limit=3") }
            }
            Text(
                text = "Searches iTunes / Deezer / Cover Art Archive for tracks without a cover and stores the best match locally.",
                color = Color(0xFFC0B4B1),
                fontSize = 11.sp,
                lineHeight = 14.sp,
                modifier = Modifier.padding(top = 6.dp)
            )
        }
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun AdminMailSection(token: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var subject by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }

    fun send() {
        if (sending) return
        sending = true
        scope.launch {
            val body = JSONObject()
                .put("subject", subject.trim())
                .put("html", message)
                .put("all", true)
                .put("recipients", JSONArray())
                .put("offset", 0)
            val res = runCatching { AdminApi.postMail(context, "send", body, token) }.getOrNull()
            status = if (res == null) "Send failed"
            else if (res.isOk()) "Sent: " + adminJsonSummary(res.json)
            else AdminApi.errorMessage(res)
            sending = false
        }
    }

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        AdminPanel("E-mail broadcast") {
            AdminStatusText(status)
            if (sending) AdminLoaderText("Sending\u2026")
            AdminField(subject, { subject = it }, "Subject")
            AdminField(message, { message = it }, "Message (text or HTML)")
            AdminButton("Send to all", enabled = subject.isNotBlank() && message.isNotBlank()) { send() }
        }
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun AdminLinksSection(onOpenStats: () -> Unit, onOpenListeners: () -> Unit) {
    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        AdminPanel("Status") {
            AdminRow(
                title = "Listener statistics",
                subtitle = "admin_stats.php?days=14"
            ) {
                AdminButton("Open Stats") { onOpenStats() }
            }
            AdminRow(
                title = "Listeners (live clients)",
                subtitle = "Connected IPs and channels"
            ) {
                AdminButton("Open Listeners") { onOpenListeners() }
            }
        }
        Spacer(Modifier.height(10.dp))
    }
}

