package lradio.app.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import lradio.app.network.TrackComment
import java.util.Locale

/**
 * Track / mix comments (site `.chat-card.track-comments`): eyebrow "LUGA RADIO COMMUNITY",
 * "Track comments" heading, comment rows with an avatar circle and a rounded composer with a send
 * icon button. Sign-in is required to post.
 */
@Composable
fun TrackCommentsSection(
    comments: List<TrackComment>,
    loading: Boolean,
    error: String?,
    input: String,
    onInputChange: (String) -> Unit,
    canPost: Boolean,
    sending: Boolean,
    onSend: () -> Unit,
    onDelete: (TrackComment) -> Unit
) {
    val accent = Color(0xFFF97519)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF1E1C1C))
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Text(
            text = "LUGA RADIO COMMUNITY",
            color = accent,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.2.sp
        )
        Spacer(Modifier.height(2.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Track comments",
                color = Color.White,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = comments.size.toString(),
                color = Color.White.copy(alpha = 0.65f),
                style = MaterialTheme.typography.bodySmall
            )
        }

        Spacer(Modifier.height(8.dp))

        if (loading) {
            Text("Loading comments\u2026", color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp)
        }
        if (!error.isNullOrBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(error, color = Color(0xFFFFCDD2), fontSize = 12.sp)
        }
        if (!loading && comments.isEmpty() && error.isNullOrBlank()) {
            Text("No comments yet", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
        }

        comments.forEach { c ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 5.dp),
                verticalAlignment = Alignment.Top
            ) {
                // Avatar circle with the first letter of the user name
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(Color(0x33F97519)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = c.user.trim().take(1).uppercase().ifBlank { "?" },
                        color = accent,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = c.user,
                            color = Color(0xFFF9B37A),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                        if (c.timeSec > 0) {
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = formatCommentTime(c.timeSec),
                                color = Color.White.copy(alpha = 0.5f),
                                fontSize = 10.sp
                            )
                        }
                    }
                    Spacer(Modifier.height(1.dp))
                    Text(text = c.text, color = Color.White, fontSize = 13.sp, lineHeight = 17.sp)
                }
                if (c.mine) {
                    IconButton(
                        onClick = { onDelete(c) },
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = "Delete comment",
                            tint = Color.White.copy(alpha = 0.65f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        if (!canPost) {
            Text(
                text = "Sign in to post comments",
                color = accent.copy(alpha = 0.9f),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White.copy(alpha = 0.05f))
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            )
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color.White.copy(alpha = 0.05f))
                    .padding(start = 6.dp, end = 4.dp, top = 2.dp, bottom = 2.dp)
            ) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { v -> onInputChange(v.take(300)) },
                    singleLine = true,
                    placeholder = { Text("Write a comment about this track\u2026", fontSize = 13.sp) },
                    textStyle = TextStyle(color = Color.White, fontSize = 13.sp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        cursorColor = accent,
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent,
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        focusedPlaceholderColor = Color.White.copy(alpha = 0.5f),
                        unfocusedPlaceholderColor = Color.White.copy(alpha = 0.5f)
                    ),
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(if (sending || input.isBlank()) Color.White.copy(alpha = 0.12f) else accent)
                        .clickable(enabled = !sending && input.isNotBlank()) { onSend() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Send",
                        tint = if (sending || input.isBlank()) Color.White.copy(alpha = 0.55f) else Color(0xFF2A100F),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

private val COMMENT_TIME_FORMATTER: java.time.format.DateTimeFormatter =
    java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm", Locale.US)

private fun formatCommentTime(sec: Long): String {
    return runCatching {
        java.time.Instant.ofEpochSecond(sec)
            .atZone(java.time.ZoneId.systemDefault())
            .format(COMMENT_TIME_FORMATTER)
    }.getOrDefault("")
}
