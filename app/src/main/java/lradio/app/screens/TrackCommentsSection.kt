package lradio.app.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import lradio.app.network.TrackComment
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Track comments list + composer (site 7.8). */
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
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0x33B03232), RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Text(
            text = "Comments (${comments.size})",
            color = Color.White,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(6.dp))

        if (loading) {
            Text("Loading comments\u2026", color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp)
        }
        if (!error.isNullOrBlank()) {
            Text(error, color = Color(0xFFFFCDD2), fontSize = 12.sp)
        }
        if (!loading && comments.isEmpty() && error.isNullOrBlank()) {
            Text("No comments yet", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
        }

        comments.forEach { c ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = c.user,
                            color = Color(0xFFFFC107),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (c.timeSec > 0) {
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = formatCommentTime(c.timeSec),
                                color = Color.White.copy(alpha = 0.6f),
                                fontSize = 10.sp
                            )
                        }
                    }
                    Text(text = c.text, color = Color.White, fontSize = 13.sp)
                }
                if (c.mine) {
                    IconButton(onClick = { onDelete(c) }) {
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = "Delete comment",
                            tint = Color.White.copy(alpha = 0.75f)
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        if (!canPost) {
            Text("Sign in to post comments", color = Color.White.copy(alpha = 0.75f), fontSize = 12.sp)
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { v -> onInputChange(v.take(300)) },
                    singleLine = true,
                    placeholder = { Text("Add a comment\u2026") },
                    textStyle = TextStyle(color = Color.White, fontSize = 13.sp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        cursorColor = Color.White,
                        focusedBorderColor = Color(0xFFFFC107),
                        unfocusedBorderColor = Color.White.copy(alpha = 0.5f),
                        focusedPlaceholderColor = Color.White.copy(alpha = 0.6f),
                        unfocusedPlaceholderColor = Color.White.copy(alpha = 0.6f)
                    ),
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = onSend,
                    enabled = !sending && input.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFC107))
                ) {
                    Text(if (sending) "\u2026" else "Send", color = Color.Black)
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
