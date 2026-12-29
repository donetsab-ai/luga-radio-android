package lradio.app.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import coil.compose.AsyncImagePainter
import kotlinx.coroutines.launch
import lradio.app.network.AdminApi
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * User details popup for the admin "Users" section (site: <details class="admin-user-row">):
 * avatar + "Change photo", e-mail, country, access level, new password, dates,
 * "Save user" (admin_tools.php action=update_user) and "Delete user" (action=delete_user).
 */
@Composable
internal fun AdminUserDialog(
    user: JSONObject,
    token: String,
    currentUsername: String?,
    avatarVersion: Long,
    allShows: List<JSONObject> = emptyList(),
    onAvatarChanged: () -> Unit,
    onDismiss: () -> Unit,
    onResult: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val username = user.optString("username")

    var email by remember(username) { mutableStateOf(user.optString("email")) }
    var country by remember(username) { mutableStateOf(user.optString("country").uppercase()) }
    var level by remember(username) { mutableStateOf(user.optInt("level", 0)) }
    // Mixshows bound to a Resident DJ (site: user.shows [{author,title}]).
    var boundShows by remember(username) {
        val arr = user.optJSONArray("shows")
        val out = LinkedHashSet<String>()
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                out += o.optString("author").trim() + "|" + o.optString("title").trim()
            }
        }
        mutableStateOf<Set<String>>(out)
    }
    var newPassword by remember(username) { mutableStateOf("") }
    var status by remember(username) { mutableStateOf("") }
    var busy by remember(username) { mutableStateOf(false) }
    var uploading by remember(username) { mutableStateOf(false) }
    var confirmDelete by remember(username) { mutableStateOf(false) }
    // Picked image waiting to be cropped (zoom / centre) before upload.
    var cropBitmap by remember(username) { mutableStateOf<Bitmap?>(null) }
    var cropTick by remember(username) { mutableStateOf(0) }

    fun uploadAvatar(bytes: ByteArray) {
        uploading = true
        status = "Uploading photo\u2026"
        scope.launch {
            val res = runCatching { AdminApi.postUserAvatar(context, username, bytes, token) }.getOrNull()
            val j = res?.json
            if (res == null || j == null || !j.optBoolean("ok", false)) {
                status = res?.let { AdminApi.errorMessage(it) } ?: "The photo could not be saved."
            } else {
                status = "Photo saved."
                onAvatarChanged()
            }
            uploading = false
        }
    }

    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val bmp = decodeAdminImage(context, uri)
        if (bmp == null) {
            status = "Could not read the selected image."
        } else {
            cropBitmap = bmp
            cropTick++
        }
    }

    // Crop step: zoom / centre the picture, then upload the visible square.
    val bitmapToCrop = cropBitmap
    if (bitmapToCrop != null) {
        androidx.compose.runtime.key(cropTick) {
            AvatarCropDialog(
                bitmap = bitmapToCrop,
                onCancel = { cropBitmap = null },
                onCropped = { bytes ->
                    cropBitmap = null
                    uploadAvatar(bytes)
                }
            )
        }
    }
    fun saveUser() {
        val mail = email.trim()
        val code = country.trim().uppercase()
        if (code.isNotEmpty() && !Regex("^[A-Z]{2}$").matches(code)) {
            status = "Country must be a 2-letter code (e.g. DE)."
            return
        }
        if (newPassword.isNotEmpty() && (newPassword.length < 8 || newPassword.length > 128)) {
            status = "Password must be 8-128 characters."
            return
        }
        busy = true
        status = "Saving\u2026"
        scope.launch {
            val body = JSONObject()
                .put("action", "update_user")
                .put("username", username)
                .put("email", mail)
                .put("level", level)
                .put("country", code)
            if (newPassword.isNotEmpty()) body.put("new_password", newPassword)
            // Resident DJ (level 2): the bound mixshows of the Air Schedule.
            if (level == 2) {
                val showsArray = org.json.JSONArray()
                boundShows.forEach { key ->
                    val parts = key.split("|", limit = 2)
                    if (parts.size == 2) {
                        showsArray.put(JSONObject().put("author", parts[0]).put("title", parts[1]))
                    }
                }
                body.put("shows", showsArray)
            }
            val res = runCatching { AdminApi.postTools(context, body, token) }.getOrNull()
            val j = res?.json
            busy = false
            if (res == null || j == null || !j.optBoolean("ok", false)) {
                status = res?.let { AdminApi.errorMessage(it) } ?: "Request failed"
            } else {
                onResult("User saved: $username")
            }
        }
    }

    fun deleteUser() {
        busy = true
        status = "Deleting\u2026"
        scope.launch {
            val body = JSONObject().put("action", "delete_user").put("username", username)
            val res = runCatching { AdminApi.postTools(context, body, token) }.getOrNull()
            val j = res?.json
            busy = false
            if (res == null || j == null || !j.optBoolean("ok", false)) {
                status = res?.let { AdminApi.errorMessage(it) } ?: "Request failed"
            } else {
                onResult("User deleted: $username")
            }
        }
    }

    Dialog(onDismissRequest = { if (!busy && !uploading) onDismiss() }) {
        val cardShape = RoundedCornerShape(12.dp)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 620.dp)
                .clip(cardShape)
                .background(Color(0xFF331313))
                .border(1.dp, Color.White.copy(alpha = 0.12f), cardShape)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                AdminUserHeader(
                    username = username,
                    countryCode = country,
                    level = level,
                    registered = formatAdminDate(user.optLong("registered", 0L)),
                    lastLogin = formatAdminDate(user.optLong("last_login", 0L)),
                    avatarVersion = avatarVersion
                )

                AdminButton(
                    text = if (uploading) "Uploading\u2026" else "Change photo",
                    enabled = !busy && !uploading
                ) { pickPhoto.launch("image/*") }

                AdminField(value = email, onChange = { email = it }, label = "Email")
                AdminField(
                    value = country,
                    onChange = { v -> country = v.filter { it.isLetter() }.uppercase().take(2) },
                    label = "Country code (2 letters)"
                )

                AdminLevelPicker(level = level, enabled = !busy && !uploading) { level = it }

                // Site: "Resident DJ mixshows" fieldset - the mixshows bound to a level-2 account
                // (admin_tools.php update_user {shows:[{author,title}]}).
                if (level == 2) {
                    AdminResidentShowsPicker(
                        allShows = allShows,
                        selected = boundShows,
                        enabled = !busy && !uploading,
                        onToggle = { key ->
                            boundShows = if (boundShows.contains(key)) boundShows - key else boundShows + key
                        }
                    )
                }

                AdminField(
                    value = newPassword,
                    onChange = { newPassword = it },
                    label = "New password (leave blank to keep current)"
                )

                AdminStatusText(status)

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AdminButton(
                        text = if (busy) "Saving\u2026" else "Save user",
                        enabled = !busy && !uploading
                    ) { saveUser() }
                    if (username != currentUsername) {
                        AdminButton(
                            text = "Delete user",
                            danger = true,
                            enabled = !busy && !uploading
                        ) { confirmDelete = true }
                    }
                    Spacer(Modifier.weight(1f))
                    AdminButton(text = "Close", enabled = !busy && !uploading) { onDismiss() }
                }

                if (confirmDelete) {
                    Text(
                        text = "Delete \"$username\"? This cannot be undone.",
                        color = Color(0xFFFFD0AE),
                        fontSize = 12.sp,
                        lineHeight = 15.sp
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AdminButton(text = "Confirm delete", danger = true, enabled = !busy) {
                            confirmDelete = false
                            deleteUser()
                        }
                        AdminButton(text = "Cancel", enabled = !busy) { confirmDelete = false }
                    }
                }
            }
        }
    }
}
/** Dialog header: avatar, username, flag/level and registration/login dates. */
@Composable
private fun AdminUserHeader(
    username: String,
    countryCode: String,
    level: Int,
    registered: String,
    lastLogin: String,
    avatarVersion: Long
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        AdminUserAvatar(name = username, size = 62.dp, version = avatarVersion)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = username,
                color = Color(0xFFFFF6F1),
                fontSize = 15.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            val code = countryCode.trim().uppercase(Locale.US)
            val meta = listOf(
                if (code.length == 2) adminFlagEmoji(code) + "  " + code else "",
                adminLevelLabel(level)
            ).filter { it.isNotBlank() }.joinToString(" \u00B7 ")
            Spacer(Modifier.height(2.dp))
            Text(
                text = meta,
                color = Color(0xFFF97519),
                fontSize = 11.sp,
                lineHeight = 13.sp,
                fontWeight = FontWeight.Bold
            )
            if (registered.isNotBlank() || lastLogin.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = listOf(
                        if (registered.isNotBlank()) "Registered: $registered" else "",
                        if (lastLogin.isNotBlank()) "Last login: $lastLogin" else ""
                    ).filter { it.isNotBlank() }.joinToString(" \u00B7 "),
                    color = Color(0xFFC0B4B1),
                    fontSize = 10.sp,
                    lineHeight = 13.sp
                )
            }
        }
    }
}

/**
 * "Resident DJ mixshows" picker (site `.admin-user-shows` fieldset): the Air Schedule shows that a
 * level-2 account can edit / upload mixes for. Keys are "author|title".
 */
@Composable
private fun AdminResidentShowsPicker(
    allShows: List<JSONObject>,
    selected: Set<String>,
    enabled: Boolean,
    onToggle: (String) -> Unit
) {
    val shape = RoundedCornerShape(8.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .border(1.dp, Color.White.copy(alpha = 0.12f), shape)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = "Resident DJ mixshows",
            color = Color.White.copy(alpha = 0.75f),
            fontSize = 11.sp,
            lineHeight = 13.sp
        )
        if (allShows.isEmpty()) {
            Text(
                text = "No shows in the Air Schedule yet.",
                color = Color.White.copy(alpha = 0.6f),
                fontSize = 11.sp
            )
            return@Column
        }
        allShows.forEach { s ->
            val author = s.optString("author").trim()
            val title = s.optString("title").trim()
            val key = "$author|$title"
            WashCheckRow(
                label = if (title.isBlank()) author else "$title \u00B7 $author",
                checked = selected.contains(key),
                enabled = enabled
            ) { onToggle(key) }
        }
    }
}

@Composable
private fun WashCheckRow(label: String, checked: Boolean, enabled: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled) { onClick() }
            .padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = checked,
            enabled = enabled,
            onCheckedChange = { onClick() }
        )
        Text(
            text = label,
            color = Color.White,
            fontSize = 12.sp,
            lineHeight = 15.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Access level chips - the same three values as the site: 0 = User, 1 = Admin, 2 = Pro
 * ("Resident DJ" is the same role as Pro, see [lradio.app.auth.UserLevels]).
 */
@Composable
private fun AdminLevelPicker(level: Int, enabled: Boolean, onChange: (Int) -> Unit) {
    Text(
        text = "Access level",
        color = Color.White.copy(alpha = 0.75f),
        fontSize = 11.sp,
        lineHeight = 13.sp
    )
    // Two rows: "Resident DJ" is too wide for a single row on narrow phones.
    listOf(
        listOf(0 to "User", 1 to "Admin"),
        listOf(2 to "Resident DJ")
    ).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            row.forEach { (value, label) ->
                val sel = level == value
                val shape = RoundedCornerShape(20.dp)
                Box(
                    modifier = Modifier
                        .clip(shape)
                        .background(if (sel) Color(0xFFF97519) else Color.White.copy(alpha = 0.08f))
                        .border(1.dp, if (sel) Color(0xFFF97519) else Color.White.copy(alpha = 0.18f), shape)
                        .clickable(enabled = enabled) { onChange(value) }
                        .padding(horizontal = 14.dp, vertical = 7.dp)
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
    }
}

/** Flag emoji from a 2-letter country code ("DE" -> 🇩🇪). */
internal fun adminFlagEmoji(code: String): String {
    val cc = code.trim().uppercase(Locale.US)
    if (cc.length != 2 || cc.any { it !in 'A'..'Z' }) return ""
    val base = 0x1F1E6
    return String(Character.toChars(base + (cc[0] - 'A'))) + String(Character.toChars(base + (cc[1] - 'A')))
}

/** Role name for an access level - one source of truth, see [lradio.app.auth.UserLevels]. */
internal fun adminLevelLabel(level: Int): String = lradio.app.auth.UserLevels.label(level)

private val ADMIN_DATE_FORMATTER: java.time.format.DateTimeFormatter =
    java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")

/** Unix seconds -> "dd.MM.yyyy HH:mm" (empty string for 0 / invalid). */
internal fun formatAdminDate(seconds: Long): String {
    if (seconds <= 0L) return ""
    return try {
        java.time.Instant.ofEpochSecond(seconds)
            .atZone(java.time.ZoneId.systemDefault())
            .format(ADMIN_DATE_FORMATTER)
    } catch (_: Throwable) {
        ""
    }
}

/** Site-like user avatar (img/users/<name>.jpg with default.jpg fallback). */
@Composable
internal fun AdminUserAvatar(
    name: String,
    size: Dp,
    version: Long,
    modifier: Modifier = Modifier
) {
    val clean = name.trim().replace(" ", "%20")
    val primary = "http://lradio.in/img/users/$clean.jpg?v=$version"
    val fallback = "http://lradio.in/img/users/default.jpg"
    var url by remember(clean, version) { mutableStateOf(primary) }
    val shape = RoundedCornerShape(8.dp)
    AsyncImage(
        model = url,
        contentDescription = name,
        contentScale = ContentScale.Crop,
        modifier = modifier
            .size(size)
            .clip(shape)
            .border(1.dp, Color.White.copy(alpha = 0.15f), shape),
        onState = { st ->
            if (st is AsyncImagePainter.State.Error && url != fallback) url = fallback
        }
    )
}

