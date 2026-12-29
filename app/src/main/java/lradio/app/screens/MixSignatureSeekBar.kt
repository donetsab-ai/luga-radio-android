package lradio.app.screens

import android.view.MotionEvent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import java.net.URLEncoder
import kotlin.math.abs

/**
 * Mix signature (waveform PNG) URL - the same "Waves" signature the site uses on the podcast
 * player and on the episode page:
 *   http://lradio.in/mp3_lradio/main/podcast/Waves/<mix title without .mp3>.png
 */
fun buildMixShowSignatureUrl(mixName: String): String {
    val name = mixName.trim().let { if (it.lowercase().endsWith(".mp3")) it.dropLast(4) else it }
    val encoded = URLEncoder.encode(name, "UTF-8").replace("+", "%20")
    return "http://lradio.in/mp3_lradio/main/podcast/Waves/$encoded.png"
}

fun formatMixMs(ms: Long): String {
    val t = (ms.coerceAtLeast(0L) / 1000L).toInt()
    return "%d:%02d".format(t / 60, t % 60)
}

/**
 * Waveform ("signature") seek bar of the mix player (site: `.podcast-waveform` with the Waves PNG,
 * pinch to zoom 1x-5x and drag to seek). [progress] is 0..1, [onSeek] receives the new fraction.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun MixSignatureSeekBar(
    signatureUrl: String?,
    progress: Float,
    durationMs: Long,
    enabled: Boolean,
    onSeek: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    var zoom by remember { mutableStateOf(1f) }
    var widthPx by remember { mutableStateOf(1f) }
    var dragProgress by remember { mutableStateOf(progress.coerceIn(0f, 1f)) }
    var lastSingleX by remember { mutableStateOf(0f) }
    var lastSpan by remember { mutableStateOf(0f) }

    LaunchedEffect(progress) {
        dragProgress = progress.coerceIn(0f, 1f)
    }

    fun viewportStartFraction(currentZoom: Float, centerFraction: Float): Float {
        if (currentZoom <= 1f) return 0f
        val visibleFraction = 1f / currentZoom
        return (centerFraction - visibleFraction / 2f).coerceIn(0f, 1f - visibleFraction)
    }

    fun offsetForProgress(currentZoom: Float, centerFraction: Float): Float {
        if (currentZoom <= 1f) return 0f
        val startFraction = viewportStartFraction(currentZoom, centerFraction)
        return -(startFraction * currentZoom * widthPx)
    }

    val effectiveProgress = dragProgress.coerceIn(0f, 1f)
    val safeZoom = zoom.coerceAtLeast(1f)
    val offsetX = offsetForProgress(safeZoom, effectiveProgress)
    val viewportFractionStart = viewportStartFraction(safeZoom, effectiveProgress)
    val viewportFractionEnd = if (safeZoom > 1f) {
        (viewportFractionStart + 1f / safeZoom).coerceIn(0f, 1f)
    } else {
        1f
    }
    val blockStartMs = (durationMs.coerceAtLeast(0L) * viewportFractionStart).toLong()
    val blockEndMs = (durationMs.coerceAtLeast(0L) * viewportFractionEnd).toLong()

    Column(modifier = modifier) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0x22000000))
                .onSizeChanged { widthPx = it.width.toFloat().coerceAtLeast(1f) }
                .pointerInteropFilter { event ->
                    if (!enabled) return@pointerInteropFilter false
                    when (event.actionMasked) {
                        MotionEvent.ACTION_DOWN -> {
                            lastSingleX = event.x
                            lastSpan = 0f
                            if (zoom <= 1f) {
                                dragProgress = (event.x / widthPx).coerceIn(0f, 1f)
                                onSeek(dragProgress)
                            }
                            true
                        }
                        MotionEvent.ACTION_POINTER_DOWN -> {
                            if (event.pointerCount >= 2) {
                                lastSpan = abs(event.getX(1) - event.getX(0))
                            }
                            true
                        }
                        MotionEvent.ACTION_MOVE -> {
                            if (event.pointerCount >= 2) {
                                val span = abs(event.getX(1) - event.getX(0))
                                if (lastSpan > 0f && span > 0f) {
                                    val factor = span / lastSpan
                                    if (factor.isFinite() && factor > 0f) {
                                        zoom = (zoom * factor).coerceIn(1f, 5f)
                                    }
                                }
                                lastSpan = span
                            } else if (event.pointerCount == 1) {
                                val x = event.x
                                if (zoom <= 1f) {
                                    dragProgress = (x / widthPx).coerceIn(0f, 1f)
                                } else {
                                    val deltaFraction = (x - lastSingleX) / (widthPx * zoom.coerceAtLeast(1f))
                                    dragProgress = (dragProgress - deltaFraction).coerceIn(0f, 1f)
                                }
                                lastSingleX = x
                                onSeek(dragProgress)
                            }
                            true
                        }
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                            lastSpan = 0f
                            true
                        }
                        MotionEvent.ACTION_POINTER_UP -> {
                            if (event.pointerCount - 1 < 2) {
                                lastSpan = 0f
                                val remainingIndex = if (event.actionIndex == 0) 1 else 0
                                if (remainingIndex in 0 until event.pointerCount) {
                                    lastSingleX = event.getX(remainingIndex)
                                }
                            }
                            true
                        }
                        else -> false
                    }
                }
        ) {
            if (!signatureUrl.isNullOrBlank()) {
                AsyncImage(
                    model = signatureUrl,
                    contentDescription = null,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = zoom
                            scaleY = 1.9f
                            transformOrigin = TransformOrigin(0f, 0.5f)
                            translationX = offsetX
                        },
                    contentScale = ContentScale.FillBounds,
                    alpha = if (enabled) 0.95f else 0.7f
                )
            }

            Canvas(modifier = Modifier.fillMaxSize()) {
                val progressX = if (zoom > 1f) {
                    size.width / 2f
                } else {
                    size.width * effectiveProgress
                }
                drawRect(
                    color = Color.Black.copy(alpha = 0.22f),
                    topLeft = Offset(progressX, 0f),
                    size = androidx.compose.ui.geometry.Size((size.width - progressX).coerceAtLeast(0f), size.height)
                )
                drawRect(
                    color = Color.White.copy(alpha = 0.22f),
                    size = androidx.compose.ui.geometry.Size(progressX.coerceIn(0f, size.width), size.height)
                )
                drawLine(
                    color = Color.White,
                    start = Offset(progressX, 0f),
                    end = Offset(progressX, size.height),
                    strokeWidth = 3.dp.toPx()
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = formatMixMs(blockStartMs),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.75f)
            )
            Text(
                text = formatMixMs(blockEndMs),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.75f)
            )
        }
    }
}

