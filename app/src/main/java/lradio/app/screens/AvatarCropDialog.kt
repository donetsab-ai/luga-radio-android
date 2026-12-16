package lradio.app.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

/** Decodes a picked image (downsampled to about [maxSide] px for speed). */
internal fun decodeAdminImage(context: Context, uri: Uri, maxSide: Int = 1024): Bitmap? {
    return try {
        val cr = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        val w = bounds.outWidth
        val h = bounds.outHeight
        if (w <= 0 || h <= 0) return null
        var sample = 1
        var tw = w
        var th = h
        while (tw / 2 >= maxSide || th / 2 >= maxSide) {
            sample *= 2
            tw /= 2
            th /= 2
        }
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
    } catch (_: Throwable) {
        null
    }
}

/** Centre-crops [src] to a square and compresses it to JPEG ([size] px). */
internal fun squareJpegBytes(src: Bitmap, size: Int = 512, quality: Int = 90): ByteArray {
    val side = minOf(src.width, src.height)
    val square = Bitmap.createBitmap(src, (src.width - side) / 2, (src.height - side) / 2, side, side)
    val scaled = Bitmap.createScaledBitmap(square, size, size, true)
    val out = ByteArrayOutputStream()
    scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
    if (scaled !== square) scaled.recycle()
    if (square !== src) square.recycle()
    return out.toByteArray()
}

/**
 * Interactive cropper: pinch to zoom, drag to centre; "Use photo" returns a square JPEG
 * (512 px) of the visible area — used for admin user avatars and show logos.
 */
@Composable
internal fun AvatarCropDialog(
    bitmap: Bitmap,
    onCancel: () -> Unit,
    onCropped: (ByteArray) -> Unit
) {
    val image: ImageBitmap = remember(bitmap) { bitmap.asImageBitmap() }
    val bw = image.width.toFloat()
    val bh = image.height.toFloat()
    val viewPx = with(LocalDensity.current) { 280.dp.toPx() }
    // Scale (view px per bitmap px) at which the image just covers the square viewport.
    val base = max(viewPx / bw, viewPx / bh)

    var zoom by remember(bitmap) { mutableStateOf(1f) }
    var offset by remember(bitmap) { mutableStateOf(Offset.Zero) }

    fun clamp(o: Offset, z: Float): Offset {
        val maxX = max(0f, (bw * base * z - viewPx) / 2f)
        val maxY = max(0f, (bh * base * z - viewPx) / 2f)
        return Offset(o.x.coerceIn(-maxX, maxX), o.y.coerceIn(-maxY, maxY))
    }

    fun cropNow() {
        val scale = base * zoom
        val dispW = bw * scale
        val dispH = bh * scale
        val left = (viewPx - dispW) / 2f + offset.x
        val top = (viewPx - dispH) / 2f + offset.y
        val side = (viewPx / scale).roundToInt().coerceAtLeast(1)
        val maxX0 = (bw.roundToInt() - side).coerceAtLeast(0)
        val maxY0 = (bh.roundToInt() - side).coerceAtLeast(0)
        val x0 = ((0f - left) / scale).roundToInt().coerceIn(0, maxX0)
        val y0 = ((0f - top) / scale).roundToInt().coerceIn(0, maxY0)
        val safeSide = minOf(side, bitmap.width - x0, bitmap.height - y0).coerceAtLeast(1)
        val cropped = Bitmap.createBitmap(bitmap, x0, y0, safeSide, safeSide)
        val bytes = squareJpegBytes(cropped, 512, 90)
        if (cropped !== bitmap) cropped.recycle()
        onCropped(bytes)
    }

    val cardShape = RoundedCornerShape(14.dp)
    Dialog(onDismissRequest = onCancel) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(Color(0xFF331313))
                .border(1.dp, Color.White.copy(alpha = 0.12f), cardShape),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Crop photo",
                color = Color(0xFFFFF6F1),
                fontSize = 14.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 12.dp, bottom = 8.dp)
            )
            Box(
                modifier = Modifier
                    .size(280.dp)
                    .clipToBounds()
                    .background(Color(0xFF140C0C))
                    .border(1.dp, Color(0xFFF97519).copy(alpha = 0.55f), RoundedCornerShape(2.dp))
                    .pointerInput(bitmap) {
                        detectTransformGestures { _, pan, gestureZoom, _ ->
                            val newZoom = (zoom * gestureZoom).coerceIn(1f, 5f)
                            zoom = newZoom
                            offset = clamp(offset + pan, newZoom)
                        }
                    }
            ) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    val scale = base * zoom
                    val dispW = (bw * scale).roundToInt().coerceAtLeast(1)
                    val dispH = (bh * scale).roundToInt().coerceAtLeast(1)
                    val left = ((viewPx - dispW) / 2f + offset.x).roundToInt()
                    val top = ((viewPx - dispH) / 2f + offset.y).roundToInt()
                    drawImage(
                        image = image,
                        dstOffset = IntOffset(left, top),
                        dstSize = IntSize(dispW, dispH)
                    )
                }
            }
            Text(
                text = "Pinch to zoom, drag to centre the picture",
                color = Color(0xFFC0B4B1),
                fontSize = 10.sp,
                lineHeight = 13.sp,
                modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AdminButton(text = "Center") {
                    zoom = 1f
                    offset = Offset.Zero
                }
                Spacer(Modifier.weight(1f))
                AdminButton(text = "Cancel") { onCancel() }
                AdminButton(text = "Use photo") { cropNow() }
            }
        }
    }
}
