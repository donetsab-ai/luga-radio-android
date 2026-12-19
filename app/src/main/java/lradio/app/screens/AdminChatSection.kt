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
 * Admin chat moderation (site renderAdminChat): newest first, avatar + name/time, message
 * rendered exactly like in the chat (emoji gifs, inline GIF tiles, <b> prefix), inline editing
 * (action=update_chat) and deleting (action=delete_chat).
 */
@Composable
internal fun AdminChatSection(token: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var messages by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var status by remember { mutableStateOf("") }
    var reload by remember { mutableStateOf(0) }
    var editingIndex by remember { mutableStateOf<Int?>(null) }
    var editText by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val colors = rememberChatUiColors()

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

    fun saveEdit(index: Int) {
        val text = editText.replace("\n", " ").replace("\r", " ").trim()
        if (text.isEmpty() || text.length > 300) {
            status = "Message must be 1-300 characters."
            return
        }
        busy = true
        scope.launch {
            val body = JSONObject()
                .put("action", "update_chat")
                .put("index", index)
                .put("message", text)
            val res = runCatching { AdminApi.postTools(context, body, token) }.getOrNull()
            val j = res?.json
            busy = false
            if (res == null || j == null || !j.optBoolean("ok", false)) {
                status = res?.let { AdminApi.errorMessage(it) } ?: "Request failed"
            } else {
                status = "Message saved"
                editingIndex = null
                editText = ""
                reload++
            }
        }
    }

    fun deleteMessage(index: Int) {
        busy = true
        scope.launch {
            val body = JSONObject().put("action", "delete_chat").put("index", index)
            val res = runCatching { AdminApi.postTools(context, body, token) }.getOrNull()
            val j = res?.json
            busy = false
            if (res == null || j == null || !j.optBoolean("ok", false)) {
                status = res?.let { AdminApi.errorMessage(it) } ?: "Request failed"
            } else {
                status = "Message deleted"
                if (editingIndex == index) {
                    editingIndex = null
                    editText = ""
                }
                reload++
            }
        }
    }
    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberRememberedScrollState(rememberScrollMemory("admin.chat")))) {
        AdminPanel("Chat moderation") {
            if (loading) AdminLoaderText()
            AdminStatusText(status)
            if (!loading && messages.isEmpty()) {
                Text(
                    text = "There are no chat messages to moderate.",
                    color = Color.White.copy(alpha = 0.75f),
                    fontSize = 12.sp,
                    lineHeight = 15.sp,
                    modifier = Modifier.padding(vertical = 6.dp)
                )
            }
            messages.reversed().forEach { m ->
                val index = m.optInt("index", -1)
                val editing = editingIndex == index
                val username = m.optString("username")
                val shape = RoundedCornerShape(10.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(shape)
                        .background(
                            if (editing) Color(249, 117, 25, 20) else Color.White.copy(alpha = 0.03f)
                        )
                        .border(1.dp, Color.White.copy(alpha = 0.10f), shape)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    AdminUserAvatar(name = username, size = 32.dp, version = 0L)
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = username,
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
                                text = m.optString("time"),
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
                                label = "Message (max 300)",
                                minHeight = 64.dp
                            )
                        } else {
                            MessageBasicText(text = m.optString("message"), colors = colors)
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (editing) {
                            AdminIconButton(
                                icon = Icons.Filled.Check,
                                contentDescription = "Save message",
                                enabled = !busy
                            ) { saveEdit(index) }
                            AdminIconButton(
                                icon = Icons.Filled.Close,
                                contentDescription = "Cancel editing",
                                enabled = !busy
                            ) {
                                editingIndex = null
                                editText = ""
                            }
                        } else {
                            AdminIconButton(
                                icon = Icons.Filled.Edit,
                                contentDescription = "Edit message",
                                enabled = !busy
                            ) {
                                editingIndex = index
                                editText = m.optString("message")
                            }
                        }
                        AdminIconButton(
                            icon = Icons.Filled.Close,
                            contentDescription = "Delete message",
                            danger = true,
                            enabled = !busy
                        ) { deleteMessage(index) }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
        Spacer(Modifier.height(10.dp))

        // Fill the remaining height so the footer stays at the bottom of short pages.
        Spacer(Modifier.weight(1f))
        // Copyright strip at the bottom of the page (visible only when scrolled to the end).
        AppFooterBar()
    }
}
