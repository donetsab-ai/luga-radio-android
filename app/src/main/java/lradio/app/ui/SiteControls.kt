package lradio.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ThumbDown
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Site-like action button (.action-button on the site):
 * rounded 9dp, min 44x40 dp, translucent warm background, thin light border,
 * icon + optional orange count (13 sp, #f97519).
 */
@Composable
fun SiteActionButton(
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    count: Int? = null,
    iconTint: Color = Color(0xFFFFF1ED),
    enabled: Boolean = true
) {
    val shape = RoundedCornerShape(9.dp)
    val bg = Color(255, 231, 220, if (enabled) 19 else 8)
    Row(
        modifier = modifier
            .heightIn(min = 40.dp)
            .widthIn(min = 44.dp)
            .clip(shape)
            .background(bg)
            .border(1.dp, Color(255, 235, 222, if (enabled) 43 else 22), shape)
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (enabled) iconTint else iconTint.copy(alpha = 0.45f),
            modifier = Modifier.size(18.dp)
        )
        if (count != null) {
            Spacer(Modifier.width(2.dp))
            Text(
                text = count.toString(),
                color = if (enabled) Color(0xFFF97519) else Color(0xFFF97519).copy(alpha = 0.5f),
                fontSize = 13.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}

/**
 * Site "track-actions" row: like (with count) / dislike / add to playlist /
 * share / comments. Left aligned with 10 dp gaps, like the mobile layout of the
 * site's hero panel. ("Propose cover" is intentionally not shown in the app so
 * the 5 buttons always fit into one row.)
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NowPlayingActionButtons(
    likes: Int,
    inPlaylist: Boolean,
    likeEnabled: Boolean,
    onLike: () -> Unit,
    onDislike: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onShare: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenComments: (() -> Unit)? = null
) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SiteActionButton(
            icon = Icons.Filled.Favorite,
            onClick = onLike,
            contentDescription = "Like",
            count = likes,
            iconTint = Color(0xFFF97519),
            enabled = likeEnabled
        )
        SiteActionButton(
            icon = Icons.Filled.ThumbDown,
            onClick = onDislike,
            contentDescription = "Dislike"
        )
        SiteActionButton(
            icon = Icons.AutoMirrored.Filled.PlaylistAdd,
            onClick = onAddToPlaylist,
            contentDescription = "Add to playlist",
            iconTint = if (inPlaylist) Color(0xFF4CAF50) else Color(0xFFFFF1ED)
        )
        SiteActionButton(
            icon = Icons.Filled.Share,
            onClick = onShare,
            contentDescription = "Share"
        )
        if (onOpenComments != null) {
            SiteActionButton(
                icon = Icons.Filled.ChatBubbleOutline,
                onClick = onOpenComments,
                contentDescription = "Comments on current track"
            )
        }
    }
}

/**
 * Site-like hero panel (.hero-panel): dark translucent card with a warm orange
 * glow in the top-right corner, 15 dp radius, thin light border.
 */
@Composable
fun SiteHeroPanel(
    modifier: Modifier = Modifier,
    contentPadding: Dp = 18.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(15.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .drawBehind {
                drawRect(
                    brush = Brush.linearGradient(
                        colorStops = arrayOf(
                            0f to Color(30, 30, 30, 138),
                            0.58f to Color(40, 30, 30, 128),
                            1f to Color(80, 20, 20, 117)
                        ),
                        start = Offset(0f, 0f),
                        end = Offset(size.width, size.height)
                    )
                )
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(249, 117, 25, 46), Color.Transparent),
                        center = Offset(size.width * 0.95f, size.height * 0.10f),
                        radius = maxOf(size.width, size.height) * 0.6f
                    )
                )
            }
            .border(1.dp, Color.White.copy(alpha = 0.12f), shape)
            .padding(contentPadding),
        content = content
    )
}

/** Site hero eyebrow: glowing orange dot + "ON AIR · CYPRUS". */
@Composable
fun SiteHeroEyebrow(
    modifier: Modifier = Modifier,
    text: String = "ON AIR \u00B7 CYPRUS"
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .drawBehind {
                    drawCircle(Color(0xFFF97519).copy(alpha = 0.28f), radius = size.minDimension)
                }
                .clip(CircleShape)
                .background(Color(0xFFF97519))
        )
        Text(
            text = text.uppercase(),
            color = Color(0xFFF97519),
            fontSize = 10.sp,
            lineHeight = 12.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.6.sp,
            maxLines = 1
        )
    }
}



/** Site pill badge (.quality-badge / .live-chip): orange text on translucent orange. */
@Composable
fun SitePillBadge(text: String, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(Color(249, 117, 25, 26))
            .border(1.dp, Color(249, 117, 25, 77), shape)
            .padding(horizontal = 9.dp, vertical = 6.dp)
    ) {
        Text(
            text = text.uppercase(),
            color = Color(0xFFFFAD68),
            fontSize = 9.sp,
            lineHeight = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.9.sp,
            maxLines = 1
        )
    }
}

/** Site "LIVE" chip (.live-chip): 5 dp orange dot + LIVE. */
@Composable
fun SiteLiveChip(modifier: Modifier = Modifier, text: String = "LIVE") {
    val shape = RoundedCornerShape(20.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(Color(249, 117, 25, 26))
            .border(1.dp, Color(249, 117, 25, 77), shape)
            .padding(horizontal = 9.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(5.dp)
                .clip(CircleShape)
                .background(Color(0xFFF97519))
        )
        Text(
            text = text.uppercase(),
            color = Color(0xFFFFAD68),
            fontSize = 9.sp,
            lineHeight = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.9.sp,
            maxLines = 1
        )
    }
}

/**
 * Site hero "live-stats" row: "LIVE · 24/7" badge and the live listeners counter
 * (admins only — hidden by the chip itself).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SiteLiveStatsRow(modifier: Modifier = Modifier) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SitePillBadge(
            text = "LIVE \u00B7 24/7",
            modifier = Modifier.align(Alignment.CenterVertically)
        )
        LiveListenersChip(modifier = Modifier.align(Alignment.CenterVertically))
    }
}

/**
 * Site-like content card (.content-card): translucent dark card with a thin light
 * border and 12 dp radius. Sections (heading + rows) live inside it.
 */
@Composable
fun SiteCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color(30, 30, 30, 194))
            .border(1.dp, Color.White.copy(alpha = 0.10f), shape),
        content = content
    )
}

/**
 * Site card heading (.section-heading): eyebrow + title on the left, optional trailing
 * content, 1 dp hairline underneath (site uses a transparent heading inside .content-card).
 */
@Composable
fun SiteSectionHeading(
    eyebrow: String,
    title: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = eyebrow.uppercase(),
                    color = Color(0xFFF97519),
                    fontSize = 10.sp,
                    lineHeight = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.6.sp,
                    maxLines = 1
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = title,
                    color = Color.White,
                    fontSize = 17.sp,
                    lineHeight = 20.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (trailing != null) {
                Spacer(Modifier.width(12.dp))
                trailing()
            }
        }
        HorizontalDivider(color = Color.White.copy(alpha = 0.07f), thickness = 1.dp)
    }
}

/** Cover frame matching the site's artwork-frame: rounded 16dp with a soft drop shadow. */
fun Modifier.siteCoverFrame(): Modifier = this
    .shadow(18.dp, RoundedCornerShape(16.dp), clip = false)
    .clip(RoundedCornerShape(16.dp))

/** Site-like cover category badge (dark translucent, thin light border, uppercase). */
@Composable
fun SiteCoverBadge(text: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(7.dp))
            .background(Color(0xFF0F1216).copy(alpha = 0.76f))
            .border(1.dp, Color.White.copy(alpha = 0.32f), RoundedCornerShape(7.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp)
    ) {
        Text(
            text = text.uppercase(),
            color = Color.White,
            fontSize = 11.sp,
            lineHeight = 13.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 1.1.sp,
            maxLines = 1
        )
    }
}

/**
 * Slim site-like volume slider for the wide player bar: 3 dp track, 10 dp thumb, orange active
 * part. Drag or tap anywhere on it to change the volume (replaces the bulky Material slider).
 */
@Composable
fun CompactVolumeSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var widthPx by remember { mutableStateOf(1f) }
    val v = value.coerceIn(0f, 1f)
    fun setFromX(x: Float) {
        if (widthPx <= 1f) return
        onValueChange((x / widthPx).coerceIn(0f, 1f))
    }
    Box(
        modifier = modifier
            .height(22.dp)
            .onSizeChanged { widthPx = it.width.toFloat().coerceAtLeast(1f) }
            .pointerInput(Unit) { detectTapGestures { off -> setFromX(off.x) } }
            .pointerInput(Unit) {
                detectDragGestures { change, _ ->
                    change.consume()
                    setFromX(change.position.x)
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cy = size.height / 2f
            val trackH = 3.dp.toPx()
            val thumbR = 5.dp.toPx()
            val xStart = thumbR
            val xEnd = size.width - thumbR
            val radius = CornerRadius(trackH / 2f, trackH / 2f)
            // Track
            drawRoundRect(
                color = Color.White.copy(alpha = 0.26f),
                topLeft = Offset(xStart, cy - trackH / 2f),
                size = Size((xEnd - xStart).coerceAtLeast(0f), trackH),
                cornerRadius = radius
            )
            val thumbX = xStart + (xEnd - xStart) * v
            // Active part
            drawRoundRect(
                color = Color(0xFFF97519),
                topLeft = Offset(xStart, cy - trackH / 2f),
                size = Size((thumbX - xStart).coerceAtLeast(0f), trackH),
                cornerRadius = radius
            )
            // Thumb
            drawCircle(color = Color(0xFFF97519), radius = thumbR, center = Offset(thumbX, cy))
            drawCircle(
                color = Color.White.copy(alpha = 0.85f),
                radius = thumbR * 0.42f,
                center = Offset(thumbX, cy)
            )
        }
    }
}
