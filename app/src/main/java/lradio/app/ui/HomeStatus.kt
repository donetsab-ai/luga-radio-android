package lradio.app.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import lradio.app.network.ListenersLiveInfo
import lradio.app.network.ListenersLiveRepository
import lradio.app.playlists.PlaylistStore

/**
 * Live listeners counter (site `.live-listeners` inside the hero "live-stats" row, 7.18).
 * Pill: 6 dp glowing green dot + count + delta. Hidden when the server denies access
 * (admins only), when the counter is switched off, or while data is unavailable.
 */
@Composable
fun LiveListenersChip(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var info by remember { mutableStateOf<ListenersLiveInfo?>(null) }
    LaunchedEffect(Unit) {
        while (true) {
            val token = PlaylistStore.getToken(context)
            info = runCatching { ListenersLiveRepository.fetch(context, token) }.getOrNull()
            delay(15_000)
        }
    }
    val l = info ?: return
    if (!l.allowed) return
    if (l.mode.equals("off", ignoreCase = true)) return

    val deltaText = when {
        l.delta > 0 -> "\u25B2${l.delta}"
        l.delta < 0 -> "\u25BC${-l.delta}"
        else -> "\u00B10"
    }
    val deltaColor = when {
        l.delta > 0 -> Color(0xFF4ADE80)
        l.delta < 0 -> Color(0xFFFF9B94)
        else -> Color(0xFFA5AAAB)
    }

    // 15 fps clock instead of a per-frame infinite transition: the "live" dot pulses once a second,
    // so this looks the same and no longer keeps the window redrawing at 60 fps.
    val dotClockNs = rememberSlowTick(66L)
    val dotPhase = 1f - kotlin.math.abs(2f * ((dotClockNs % 1_000_000_000L).toFloat() / 1_000_000_000f) - 1f)
    val dotAlpha = 0.3f + 0.7f * dotPhase

    val shape = RoundedCornerShape(999.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(Color.White.copy(alpha = 0.06f))
            .border(1.dp, Color.White.copy(alpha = 0.18f), shape)
            .padding(horizontal = 9.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .drawBehind {
                    drawCircle(
                        color = Color(0xFF4ADE80).copy(alpha = 0.35f * dotAlpha),
                        radius = size.minDimension * 1.1f
                    )
                }
                .clip(CircleShape)
                .background(Color(0xFF4ADE80).copy(alpha = dotAlpha))
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = l.current.toString(),
            color = Color.White,
            fontSize = 12.sp,
            lineHeight = 14.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = deltaText,
            color = deltaColor,
            fontSize = 11.sp,
            lineHeight = 13.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}
