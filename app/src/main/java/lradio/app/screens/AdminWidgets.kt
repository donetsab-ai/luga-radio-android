package lradio.app.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import java.util.Locale

/** Small square icon button of the admin rows (site .admin-chat-icon, 30 dp). */
@Composable
internal fun AdminIconButton(
    icon: ImageVector,
    contentDescription: String?,
    danger: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(7.dp)
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(shape)
            .border(
                1.dp,
                if (danger) Color(248, 113, 113, 97) else Color.White.copy(alpha = 0.14f),
                shape
            )
            .clickable(enabled = enabled) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (danger) Color(0xFFFECACA) else Color(0xFFFFF6F1),
            modifier = Modifier.size(15.dp)
        )
    }
}

/** Multi-line admin text field (show description, chat message editing). */
@Composable
internal fun AdminMultilineField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    minHeight: Dp = 96.dp
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label, fontSize = 11.sp) },
        textStyle = TextStyle(color = Color.White, fontSize = 13.sp, lineHeight = 17.sp),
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
            .heightIn(min = minHeight)
            .padding(vertical = 3.dp)
    )
}

/** Site-like stat card (.stat-card): muted label + big bold value. */
@Composable
internal fun AdminStatCard(label: String, value: Int, modifier: Modifier = Modifier) {
    AdminStatCardText(label = label, value = value.toString(), modifier = modifier)
}

/** Stat card with a preformatted value (e.g. "12.5", "1h 5m", "\u2014"). */
@Composable
internal fun AdminStatCardText(label: String, value: String, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(8.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(Color(50, 42, 43, 222))
            .border(1.dp, Color(255, 229, 218, 33), shape)
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Text(
            text = label,
            color = Color(0xFF969C9E),
            fontSize = 10.sp,
            lineHeight = 12.sp,
            maxLines = 2
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            color = Color.White,
            fontSize = 20.sp,
            lineHeight = 24.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

/** Muted footnote line (site .analytics-footnote). */
@Composable
internal fun AdminFootnote(text: String) {
    Text(
        text = text,
        color = Color(0xFF858B8D),
        fontSize = 10.sp,
        lineHeight = 13.sp,
        modifier = Modifier.padding(top = 6.dp)
    )
}

/** Country flag from flagcdn (site .geo-flag-img, 27 px wide). */
@Composable
internal fun AdminFlag(cc: String, modifier: Modifier = Modifier) {
    val code = cc.trim().lowercase(Locale.US)
    if (code.length != 2 || code.any { it !in 'a'..'z' }) {
        Spacer(modifier.width(27.dp))
        return
    }
    AsyncImage(
        model = "https://flagcdn.com/w40/$code.png",
        contentDescription = code,
        contentScale = ContentScale.Fit,
        modifier = modifier
            .width(27.dp)
            .height(18.dp)
    )
}

/** Show logo (img/shows/<author>.jpg) with the site's rounded placeholder background. */
@Composable
internal fun AdminShowLogo(author: String, size: Dp, version: Long, modifier: Modifier = Modifier) {
    val clean = author.trim().replace(" ", "%20")
    val shape = RoundedCornerShape(6.dp)
    if (clean.isBlank()) {
        Box(
            modifier = modifier
                .size(size)
                .clip(shape)
                .background(Color.White.copy(alpha = 0.08f))
        )
        return
    }
    AsyncImage(
        model = "http://lradio.in/img/shows/$clean.jpg?v=$version",
        contentDescription = author,
        contentScale = ContentScale.Crop,
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(Color.White.copy(alpha = 0.08f))
            .border(1.dp, Color.White.copy(alpha = 0.10f), shape)
    )
}
