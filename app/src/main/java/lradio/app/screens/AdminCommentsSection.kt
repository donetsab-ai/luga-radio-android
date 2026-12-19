package lradio.app.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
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
import org.json.JSONObject
import lradio.app.ui.AppFooterBar
import lradio.app.ui.rememberScrollMemory
import lradio.app.ui.rememberRememberedScrollState

/**
 * Admin track comments (site renderAdminComments): grouped by track, each comment as a chat-like
 * row with avatar, rendered text (emoji/GIF), inline edit (comments_api.php admin_edit) and
 * delete (admin_delete).
 */
@Composable
internal fun AdminCommentsSection(token: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var tracks by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var status by remember { mutableStateOf("") }
    var reload by remember { mutableStateOf(0) }
    var editingKey by remember { mutableStateOf("") }
    var editText by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var confirmKey by remember { mutableStateOf("") }
    val colors = rememberChatUiColors()

    LaunchedEffect(reload) {
        loading = true
        val res = runCatching { AdminApi.getCommentsAdmin(context, token) }.getOrNull()
        val j = res?.json
        if (res == null || j == null || !j.optBoolean("ok", true)) {
            status = res?.let { AdminApi.errorMessage(it) } ?: "Failed to load comments"
        } else {
            tracks = j.optJSONArray("tracks").objects()
        }
        loading = false
    }

    fun saveComment(hash: String, id: String) {
        val text = editText.replace("\n", " ").replace("\r", " ").trim()
        if (text.isEmpty() || text.length > 300) {
            status = "Comment must be 1-300 characters."
            return
        }
        busy = true
        scope.launch {
            val body = JSONObject()
                .put("action", "admin_edit")
                .put("hash", hash)
                .put("id", id)
                .put("text", text)
            val res = runCatching { AdminApi.postCommentAdmin(context, body, token) }.getOrNull()
            val j = res?.json
            busy = false
            if (res == null || j == null || !j.optBoolean("ok", false)) {
                status = res?.let { AdminApi.errorMessage(it) } ?: "Request failed"
            } else {
                status = "Comment saved"
                editingKey = ""
                editText = ""
                reload++
            }
        }
    }

    fun deleteComment(hash: String, id: String) {
        busy = true
        scope.launch {
            val body = JSONObject().put("action", "admin_delete").put("hash", hash).put("id", id)
            val res = runCatching { AdminApi.postCommentAdmin(context, body, token) }.getOrNull()
            val j = res?.json
            busy = false
            confirmKey = ""
            if (res == null || j == null || !j.optBoolean("ok", false)) {
                status = res?.let { AdminApi.errorMessage(it) } ?: "Request failed"
            } else {
                status = "Comment deleted"
                reload++
            }
        }
    }
    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberRememberedScrollState(rememberScrollMemory("admin.comments")))) {
        AdminPanel("Track comments") {
            if (loading) AdminLoaderText()
            AdminStatusText(status)
            if (!loading && tracks.isEmpty()) {
                Text(
                    text = "There are no track comments yet.",
                    color = Color.White.copy(alpha = 0.75f),
                    fontSize = 12.sp
                )
            }
            tracks.forEach { t ->
                val trackName = t.optString("track")
                val hash = t.optString("hash")
                Text(
                    text = trackName,
                    color = Color(0xFFF97519),
                    fontSize = 12.sp,
                    lineHeight = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)
                )
                t.optJSONArray("comments").objects().reversed().forEach { c ->
                    val id = c.optString("id")
                    val key = hash + ":" + id
                    val editing = editingKey == key
                    val user = c.optString("user")
                    val shape = RoundedCornerShape(10.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shape)
                            .background(if (editing) Color(249, 117, 25, 20) else Color.White.copy(alpha = 0.03f))
                            .border(1.dp, Color.White.copy(alpha = 0.10f), shape)
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        AdminUserAvatar(name = user, size = 32.dp, version = 0L)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = user,
                                    color = Color(0xFFFFF6F1),
                                    fontSize = 12.sp,
                                    lineHeight = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = formatAdminDate(c.optLong("time", 0L)),
                                    color = Color(0xFFC0B4B1),
                                    fontSize = 11.sp,
                                    lineHeight = 14.sp,
                                    maxLines = 1
                                )
                            }
                            Spacer(Modifier.height(3.dp))
                            if (editing) {
                                AdminMultilineField(
                                    value = editText,
                                    onChange = { editText = it.replace("\n", "").take(300) },
                                    label = "Comment (max 300)",
                                    minHeight = 64.dp
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AdminButton(text = "Save", enabled = !busy) { saveComment(hash, id) }
                                    AdminButton(text = "Cancel", enabled = !busy) {
                                        editingKey = ""
                                        editText = ""
                                    }
                                }
                            } else {
                                MessageBasicText(text = c.optString("text"), colors = colors)
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (!editing) {
                                AdminIconButton(Icons.Filled.Edit, "Edit comment", enabled = !busy) {
                                    editingKey = key
                                    editText = c.optString("text")
                                }
                            } else {
                                AdminIconButton(Icons.Filled.Check, "Save comment", enabled = !busy) {
                                    saveComment(hash, id)
                                }
                                AdminIconButton(Icons.Filled.Close, "Cancel editing", enabled = !busy) {
                                    editingKey = ""
                                    editText = ""
                                }
                            }
                            AdminIconButton(Icons.Filled.Close, "Delete comment", danger = true, enabled = !busy) {
                                confirmKey = key
                            }
                        }
                    }
                    if (confirmKey == key) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(top = 2.dp)
                        ) {
                            Text("Delete this comment?", color = Color(0xFFFFD0AE), fontSize = 11.sp)
                            AdminButton(text = "Confirm", danger = true, enabled = !busy) {
                                deleteComment(hash, id)
                            }
                            AdminButton(text = "Cancel", enabled = !busy) { confirmKey = "" }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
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
