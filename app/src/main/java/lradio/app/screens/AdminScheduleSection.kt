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
import kotlinx.coroutines.launch
import lradio.app.network.AdminApi
import org.json.JSONArray
import org.json.JSONObject
import lradio.app.ui.AppFooterBar
import lradio.app.ui.rememberScrollMemory
import lradio.app.ui.rememberRememberedScrollState

internal val ADMIN_DAY_NAMES = listOf(
    "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"
)
private val ADMIN_DAY_SHORT = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

/**
 * Admin air schedule (site renderAdminSchedule): shows grouped by day with the day heading and
 * count, expandable show cards (logo, time, title, author) with the full editor inside and a
 * "+ Add show on <Day>" card per day.
 */
@Composable
internal fun AdminScheduleSection(token: String) {
    val context = LocalContext.current
    var shows by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var status by remember { mutableStateOf("") }
    var reload by remember { mutableStateOf(0) }
    // "show:<index>" or "add:<day>"
    var expandedKey by remember { mutableStateOf<String?>(null) }
    var logoVersion by remember { mutableStateOf(System.currentTimeMillis()) }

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

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberRememberedScrollState(rememberScrollMemory("admin.schedule")))) {
        AdminPanel("Air Schedule") {
            if (loading) AdminLoaderText()
            AdminStatusText(status)
            for ((dayIndex, dayName) in ADMIN_DAY_NAMES.withIndex()) {
                val day = dayIndex + 1
                val dayShows = shows
                    .filter { it.optInt("day", 0) == day }
                    .sortedBy { it.optString("time") }

                Row(
                    modifier = Modifier.padding(top = 8.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = dayName,
                        color = Color(0xFFFFF6F1),
                        fontSize = 15.sp,
                        lineHeight = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = dayShows.size.toString(),
                        color = Color(0xFFC0B4B1),
                        fontSize = 11.sp,
                        lineHeight = 14.sp
                    )
                }

                dayShows.forEach { show ->
                    val key = "show:${show.optInt("index", -1)}"
                    AdminShowCard(
                        show = show,
                        expanded = expandedKey == key,
                        token = token,
                        logoVersion = logoVersion,
                        onToggle = { expandedKey = if (expandedKey == key) null else key },
                        onLogoUploaded = { logoVersion = System.currentTimeMillis() },
                        onDone = { message ->
                            status = message
                            expandedKey = null
                            reload++
                        },
                        onStatus = { status = it }
                    )
                }

                val addKey = "add:$day"
                AdminAddShowCard(
                    day = day,
                    expanded = expandedKey == addKey,
                    token = token,
                    onToggle = { expandedKey = if (expandedKey == addKey) null else addKey },
                    onDone = { message ->
                        status = message
                        expandedKey = null
                        reload++
                    }
                )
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
private fun AdminShowCard(
    show: JSONObject,
    expanded: Boolean,
    token: String,
    logoVersion: Long,
    onToggle: () -> Unit,
    onLogoUploaded: () -> Unit,
    onDone: (String) -> Unit,
    onStatus: (String) -> Unit
) {
    val author = show.optString("author").trim()
    val shape = RoundedCornerShape(10.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color.White.copy(alpha = 0.03f))
            .border(1.dp, Color.White.copy(alpha = 0.10f), shape)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(if (expanded) Color(249, 117, 25, 20) else Color.Transparent)
                .clickable { onToggle() }
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AdminShowLogo(author = author, size = 36.dp, version = logoVersion)
            Spacer(Modifier.width(12.dp))
            Text(
                text = show.optString("time"),
                color = Color(0xFFFFF6F1),
                fontSize = 12.sp,
                lineHeight = 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = show.optString("title").ifBlank { "Untitled show" },
                color = Color(0xFFFFF6F1),
                fontSize = 12.sp,
                lineHeight = 15.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (author.isNotBlank()) {
                Spacer(Modifier.width(8.dp))
                Text(
                    text = author,
                    color = Color(0xFFC0B4B1),
                    fontSize = 10.sp,
                    lineHeight = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (expanded) {
            AdminShowForm(
                show = show,
                presetDay = show.optInt("day", 1),
                token = token,
                logoVersion = logoVersion,
                onLogoUploaded = onLogoUploaded,
                onDone = onDone,
                onStatus = onStatus
            )
        }
    }
}

@Composable
private fun AdminAddShowCard(
    day: Int,
    expanded: Boolean,
    token: String,
    onToggle: () -> Unit,
    onDone: (String) -> Unit
) {
    val shape = RoundedCornerShape(10.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color.White.copy(alpha = 0.03f))
            .border(1.dp, Color.White.copy(alpha = 0.10f), shape)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(if (expanded) Color(249, 117, 25, 20) else Color.Transparent)
                .clickable { onToggle() }
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "+ Add show on ${ADMIN_DAY_NAMES[(day - 1).coerceIn(0, 6)]}",
                color = Color(0xFFF97519),
                fontSize = 12.sp,
                lineHeight = 15.sp,
                fontWeight = FontWeight.Bold
            )
        }
        if (expanded) {
            AdminShowForm(
                show = null,
                presetDay = day,
                token = token,
                logoVersion = 0L,
                onLogoUploaded = {},
                onDone = onDone,
                onStatus = {}
            )
        }
    }
}

@Composable
private fun AdminShowForm(
    show: JSONObject?,
    presetDay: Int,
    token: String,
    logoVersion: Long,
    onLogoUploaded: () -> Unit,
    onDone: (String) -> Unit,
    onStatus: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isNew = show == null
    val showIndex = show?.optInt("index", -1) ?: -1
    val stateKey = if (isNew) "new:$presetDay" else "show:$showIndex"

    var day by remember(stateKey) { mutableStateOf(show?.optInt("day", presetDay) ?: presetDay) }
    var time by remember(stateKey) { mutableStateOf(show?.optString("time")?.ifBlank { "12:00" } ?: "12:00") }
    var title by remember(stateKey) { mutableStateOf(show?.optString("title") ?: "") }
    var author by remember(stateKey) { mutableStateOf(show?.optString("author") ?: "") }
    var description by remember(stateKey) { mutableStateOf(show?.optString("description") ?: "") }
    var weeks by remember(stateKey) {
        val arr = show?.optJSONArray("weeks")
        mutableStateOf(BooleanArray(4) { i ->
            val def = if (isNew) 1 else 0
            (arr?.optInt(i, def) ?: def) == 1
        })
    }
    var formStatus by remember(stateKey) { mutableStateOf("") }
    var busy by remember(stateKey) { mutableStateOf(false) }
    var confirmDelete by remember(stateKey) { mutableStateOf(false) }
    var cropBitmap by remember(stateKey) { mutableStateOf<Bitmap?>(null) }
    var cropTick by remember(stateKey) { mutableStateOf(0) }

    fun uploadLogo(bytes: ByteArray) {
        val name = author.trim()
        if (name.isEmpty()) {
            formStatus = "Set the DJ / author first, then upload the logo."
            onStatus(formStatus)
            return
        }
        busy = true
        formStatus = "Uploading logo\u2026"
        scope.launch {
            val res = runCatching { AdminApi.postShowLogo(context, name, bytes, token) }.getOrNull()
            val j = res?.json
            busy = false
            if (res == null || j == null || !j.optBoolean("ok", false)) {
                formStatus = res?.let { AdminApi.errorMessage(it) } ?: "The logo could not be saved."
            } else {
                formStatus = "Logo saved."
                onLogoUploaded()
            }
        }
    }

    val pickLogo = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val bmp = decodeAdminImage(context, uri)
        if (bmp == null) {
            formStatus = "Could not read the selected image."
        } else {
            cropBitmap = bmp
            cropTick++
        }
    }

    val bitmapToCrop = cropBitmap
    if (bitmapToCrop != null) {
        androidx.compose.runtime.key(cropTick) {
            AvatarCropDialog(
                bitmap = bitmapToCrop,
                onCancel = { cropBitmap = null },
                onCropped = { bytes ->
                    cropBitmap = null
                    uploadLogo(bytes)
                }
            )
        }
    }

    fun saveShow() {
        val t = time.trim()
        val ti = title.trim()
        if (!Regex("^([01][0-9]|2[0-3]):[0-5][0-9]$").matches(t)) {
            formStatus = "Time must be HH:mm (e.g. 21:00)."
            return
        }
        if (ti.isEmpty()) {
            formStatus = "Show title is required."
            return
        }
        busy = true
        formStatus = if (isNew) "Adding\u2026" else "Saving\u2026"
        scope.launch {
            val weeksArray = JSONArray()
            for (i in 0 until 4) weeksArray.put(if (weeks[i]) 1 else 0)
            val body = JSONObject()
                .put("action", if (isNew) "add_schedule" else "update_schedule")
                .put("day", day.coerceIn(1, 7))
                .put("time", t)
                .put("title", ti)
                .put("author", author.trim())
                .put("weeks", weeksArray)
                .put("description", description.trim())
            if (!isNew) body.put("index", showIndex)
            val res = runCatching { AdminApi.postTools(context, body, token) }.getOrNull()
            val j = res?.json
            busy = false
            if (res == null || j == null || !j.optBoolean("ok", false)) {
                formStatus = res?.let { AdminApi.errorMessage(it) } ?: "Request failed"
            } else {
                onDone(if (isNew) "Show added" else "Show saved")
            }
        }
    }

    fun deleteShow() {
        busy = true
        formStatus = "Deleting\u2026"
        scope.launch {
            val body = JSONObject().put("action", "delete_schedule").put("index", showIndex)
            val res = runCatching { AdminApi.postTools(context, body, token) }.getOrNull()
            val j = res?.json
            busy = false
            if (res == null || j == null || !j.optBoolean("ok", false)) {
                formStatus = res?.let { AdminApi.errorMessage(it) } ?: "Request failed"
            } else {
                onDone("Show deleted")
            }
        }
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (isNew) {
            Column {
                Text(
                    text = "Add scheduled show",
                    color = Color(0xFFFFF6F1),
                    fontSize = 13.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Add the logo after saving",
                    color = Color(0xFFC0B4B1),
                    fontSize = 10.sp,
                    lineHeight = 13.sp
                )
            }
        } else {
            Column {
                AdminShowLogo(author = author, size = 140.dp, version = logoVersion)
                Spacer(Modifier.height(6.dp))
                AdminButton(
                    text = if (busy) "Uploading\u2026" else "Change logo",
                    enabled = !busy
                ) { pickLogo.launch("image/*") }
            }
        }

        AdminField(value = time, onChange = { time = it }, label = "Time (HH:mm)")
        AdminField(value = title, onChange = { title = it }, label = "Show title")
        AdminField(value = author, onChange = { author = it }, label = "DJ / author")

        Text(
            text = "Day",
            color = Color.White.copy(alpha = 0.75f),
            fontSize = 11.sp,
            lineHeight = 13.sp
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ADMIN_DAY_SHORT.forEachIndexed { i, label ->
                val value = i + 1
                val sel = day == value
                val shape = RoundedCornerShape(20.dp)
                Box(
                    modifier = Modifier
                        .clip(shape)
                        .background(if (sel) Color(0xFFF97519) else Color.White.copy(alpha = 0.08f))
                        .border(1.dp, if (sel) Color(0xFFF97519) else Color.White.copy(alpha = 0.18f), shape)
                        .clickable(enabled = !busy) { day = value }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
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

        // Broadcast weeks (site fieldset .admin-week-fields)
        val weeksShape = RoundedCornerShape(8.dp)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp)
                .clip(weeksShape)
                .border(1.dp, Color.White.copy(alpha = 0.12f), weeksShape)
                .padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            Text(
                text = "Broadcast weeks",
                color = Color(0xFFC0B4B1),
                fontSize = 11.sp,
                lineHeight = 14.sp
            )
            (0 until 4).toList().chunked(2).forEach { pair ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    pair.forEach { i ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Checkbox(
                                checked = weeks[i],
                                enabled = !busy,
                                onCheckedChange = { checked ->
                                    val copy = weeks.copyOf()
                                    copy[i] = checked
                                    weeks = copy
                                }
                            )
                            Text(
                                text = "Week ${i + 1}",
                                color = Color.White,
                                fontSize = 11.sp,
                                lineHeight = 14.sp
                            )
                        }
                    }
                }
            }
        }

        AdminMultilineField(
            value = description,
            onChange = { description = it },
            label = "Description",
            minHeight = 120.dp
        )

        AdminStatusText(formStatus)

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AdminButton(
                text = if (busy) "Saving\u2026" else if (isNew) "Add show" else "Save show",
                enabled = !busy
            ) { saveShow() }
            if (!isNew) {
                AdminButton(text = "Delete show", danger = true, enabled = !busy) {
                    confirmDelete = true
                }
            }
        }
        if (confirmDelete) {
            Text(
                text = "Delete \"${title.ifBlank { "this show" }}\"? This cannot be undone.",
                color = Color(0xFFFFD0AE),
                fontSize = 12.sp,
                lineHeight = 15.sp
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AdminButton(text = "Confirm delete", danger = true, enabled = !busy) {
                    confirmDelete = false
                    deleteShow()
                }
                AdminButton(text = "Cancel", enabled = !busy) { confirmDelete = false }
            }
        }
    }
}
