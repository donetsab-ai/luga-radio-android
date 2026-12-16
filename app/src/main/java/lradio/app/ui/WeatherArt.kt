package lradio.app.ui

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

private const val TWO_PI = (2.0 * PI).toFloat()

/** One cloud puff in cloud-width units, positioned relative to the cloud centre/base line. */
private class CloudPuff(val x: Float, val y: Float, val r: Float)

/**
 * Cloud silhouettes: puffs that are merged with a base capsule into one path, so a cloud can
 * be filled as a single shape. Drawing several translucent circles one over another produces
 * visible seams/sloppy circles — this keeps the silhouette smooth.
 */
private val CLOUD_LAYOUTS: List<List<CloudPuff>> = listOf(
    // Wide cumulus.
    listOf(
        CloudPuff(-0.28f, -0.12f, 0.16f),
        CloudPuff(-0.07f, -0.24f, 0.22f),
        CloudPuff(0.16f, -0.20f, 0.19f),
        CloudPuff(0.33f, -0.12f, 0.14f),
        CloudPuff(0.42f, -0.06f, 0.08f)
    ),
    // Compact cloud.
    listOf(
        CloudPuff(-0.24f, -0.15f, 0.20f),
        CloudPuff(0.00f, -0.25f, 0.25f),
        CloudPuff(0.27f, -0.14f, 0.19f)
    ),
    // Long cloud bank.
    listOf(
        CloudPuff(-0.36f, -0.10f, 0.13f),
        CloudPuff(-0.18f, -0.18f, 0.17f),
        CloudPuff(0.02f, -0.23f, 0.21f),
        CloudPuff(0.22f, -0.17f, 0.18f),
        CloudPuff(0.40f, -0.09f, 0.10f)
    )
)

/**
 * Builds a smooth cloud silhouette with width [width] (cloud height is about 0.46 * width).
 * The cloud is centred at x = 0 and grows upwards from y = 0 (its base line).
 * [variant] picks one of the predefined puff layouts.
 */
fun buildCloudPath(width: Float, variant: Int): Path {
    val baseHeight = width * 0.20f
    var acc = Path().apply {
        addRoundRect(
            RoundRect(
                left = -width * 0.5f,
                top = -baseHeight,
                right = width * 0.5f,
                bottom = 0f,
                cornerRadius = CornerRadius(baseHeight * 0.5f, baseHeight * 0.5f)
            )
        )
    }
    val layouts = CLOUD_LAYOUTS
    val puffs = layouts[((variant % layouts.size) + layouts.size) % layouts.size]
    for (puff in puffs) {
        val r = puff.r * width
        val cx = puff.x * width
        val cy = puff.y * width
        val puffPath = Path().apply {
            addOval(Rect(cx - r, cy - r, cx + r, cy + r))
        }
        acc = Path().apply { op(acc, puffPath, PathOperation.Union) }
    }
    return acc
}

/** Caches cloud silhouettes by size/variant so infinite animations do not rebuild paths every frame. */
class WeatherPathCache {
    private val cache = HashMap<Long, Path>()

    fun cloud(width: Float, variant: Int): Path {
        val key = (width.toInt().toLong() shl 8) or (variant.toLong() and 0xFFL)
        return cache.getOrPut(key) { buildCloudPath(width, variant) }
    }
}

/**
 * Draws a soft, volumetric cloud: one unified silhouette filled with a vertical gradient and a
 * clipped highlight, so the puffs read as a single smooth shape instead of separate circles.
 * [centerX] is the cloud centre and [bottomY] is its base line.
 */
fun DrawScope.drawSoftCloud(
    cache: WeatherPathCache,
    centerX: Float,
    bottomY: Float,
    width: Float,
    variant: Int,
    topColor: Color,
    bottomColor: Color,
    alpha: Float = 1f,
    highlightAlpha: Float = 0.32f
) {
    if (alpha <= 0.004f || width <= 0f) return
    val path = cache.cloud(width, variant)
    translate(left = centerX, top = bottomY) {
        drawPath(
            path = path,
            brush = Brush.verticalGradient(
                colors = listOf(
                    topColor.copy(alpha = (topColor.alpha * alpha).coerceIn(0f, 1f)),
                    bottomColor.copy(alpha = (bottomColor.alpha * alpha).coerceIn(0f, 1f))
                ),
                startY = -width * 0.50f,
                endY = 0f
            )
        )
        if (highlightAlpha > 0.004f) {
            clipPath(path) {
                val radius = width * 0.36f
                val center = Offset(-width * 0.08f, -width * 0.26f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = (highlightAlpha * alpha).coerceIn(0f, 1f)),
                            Color.Transparent
                        ),
                        center = center,
                        radius = radius
                    ),
                    radius = radius,
                    center = center
                )
            }
        }
    }
}

/** Soft glowing sun with slowly rotating rounded rays. */
fun DrawScope.drawSun(
    center: Offset,
    radius: Float,
    alpha: Float,
    rayAngleRad: Float,
    pulse: Float = 0f,
    rayCount: Int = 12,
    rayAlpha: Float = 0.30f
) {
    if (alpha <= 0.004f || radius <= 0f) return
    val haloRadius = radius * (3.0f + 0.25f * pulse)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFFFE3A6).copy(alpha = (0.42f * alpha).coerceIn(0f, 1f)),
                Color(0xFFFFA457).copy(alpha = (0.20f * alpha).coerceIn(0f, 1f)),
                Color.Transparent
            ),
            center = center,
            radius = haloRadius
        ),
        radius = haloRadius,
        center = center
    )
    val inner = radius * 1.42f
    val outer = radius * (1.96f + 0.20f * pulse)
    val rayColor = Color(0xFFFFC478).copy(alpha = (rayAlpha * alpha).coerceIn(0f, 1f))
    for (i in 0 until rayCount) {
        val angle = rayAngleRad + i * (TWO_PI / rayCount)
        val dx = cos(angle)
        val dy = sin(angle)
        drawLine(
            color = rayColor,
            start = Offset(center.x + dx * inner, center.y + dy * inner),
            end = Offset(center.x + dx * outer, center.y + dy * outer),
            strokeWidth = (radius * 0.20f).coerceAtLeast(1f),
            cap = StrokeCap.Round
        )
    }
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFFFF7DE).copy(alpha = alpha.coerceIn(0f, 1f)),
                Color(0xFFFFD37E).copy(alpha = alpha.coerceIn(0f, 1f)),
                Color(0xFFFF9F52).copy(alpha = alpha.coerceIn(0f, 1f))
            ),
            center = Offset(center.x - radius * 0.18f, center.y - radius * 0.22f),
            radius = radius * 1.35f
        ),
        radius = radius,
        center = center
    )
}

/** Crescent moon: soft halo, faint earthshine disc and a smooth lit crescent. */
fun DrawScope.drawCrescentMoon(
    center: Offset,
    radius: Float,
    alpha: Float,
    haloColor: Color = Color(0xFFBFD1FF)
) {
    if (alpha <= 0.004f || radius <= 0f) return
    val haloRadius = radius * 3.0f
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                haloColor.copy(alpha = (0.34f * alpha).coerceIn(0f, 1f)),
                Color.Transparent
            ),
            center = center,
            radius = haloRadius
        ),
        radius = haloRadius,
        center = center
    )
    drawCircle(
        color = Color(0xFFDCE4FF).copy(alpha = (0.16f * alpha).coerceIn(0f, 1f)),
        radius = radius,
        center = center
    )
    val disc = Path().apply {
        addOval(Rect(center.x - radius, center.y - radius, center.x + radius, center.y + radius))
    }
    val cutRadius = radius * 0.88f
    val cutCenter = Offset(center.x + radius * 0.46f, center.y - radius * 0.20f)
    val cut = Path().apply {
        addOval(
            Rect(
                cutCenter.x - cutRadius,
                cutCenter.y - cutRadius,
                cutCenter.x + cutRadius,
                cutCenter.y + cutRadius
            )
        )
    }
    val crescent = Path().apply { op(disc, cut, PathOperation.Difference) }
    drawPath(
        path = crescent,
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFFFFDF2).copy(alpha = alpha.coerceIn(0f, 1f)),
                Color(0xFFE6DCFF).copy(alpha = alpha.coerceIn(0f, 1f))
            ),
            center = Offset(center.x - radius * 0.25f, center.y),
            radius = radius * 1.6f
        )
    )
}

/** Twinkling star: soft glow plus a bright core. [twinkle] is a 0..1 brightness modulation. */
fun DrawScope.drawTwinkleStar(center: Offset, radius: Float, alpha: Float, twinkle: Float) {
    if (alpha <= 0.004f || radius <= 0f) return
    val a = (alpha * twinkle).coerceIn(0f, 1f)
    if (a <= 0.004f) return
    val glowRadius = radius * 2.6f
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFEAF1FF).copy(alpha = (0.42f * a).coerceIn(0f, 1f)),
                Color.Transparent
            ),
            center = center,
            radius = glowRadius
        ),
        radius = glowRadius,
        center = center
    )
    drawCircle(color = Color(0xFFF7FAFF).copy(alpha = a), radius = radius, center = center)
}

/** Soft fog/mist band that fades out on both ends (no hard rectangle edges). */
fun DrawScope.drawMistBand(
    y: Float,
    left: Float,
    right: Float,
    thickness: Float,
    alpha: Float,
    color: Color = Color(0xFFFFE9E1)
) {
    if (alpha <= 0.004f || right <= left) return
    drawLine(
        brush = Brush.horizontalGradient(
            colors = listOf(
                Color.Transparent,
                color.copy(alpha = alpha.coerceIn(0f, 1f)),
                Color.Transparent
            ),
            startX = left,
            endX = right
        ),
        start = Offset(left, y),
        end = Offset(right, y),
        strokeWidth = thickness.coerceAtLeast(1f),
        cap = StrokeCap.Round
    )
}

/**
 * Sharp lightning flash envelope for a 0..1 loop: two quick strikes near the end of the cycle
 * (fast rise, exponential-looking falloff).
 */
fun lightningIntensity(progress: Float): Float {
    val p = ((progress % 1f) + 1f) % 1f
    fun pulse(start: Float, span: Float): Float {
        val t = (p - start) / span
        if (t <= 0f || t >= 1f) return 0f
        return if (t < 0.18f) t / 0.18f else ((1f - t) / 0.82f).pow(2)
    }
    return maxOf(pulse(0.80f, 0.07f), pulse(0.90f, 0.06f) * 0.75f).coerceIn(0f, 1f)
}

/** Lightning bolt path anchored at [top] with the given [height] (bolt width is about 0.5 * height). */
fun buildBoltPath(top: Offset, height: Float): Path {
    val h = height
    return Path().apply {
        moveTo(top.x + h * 0.06f, top.y)
        lineTo(top.x - h * 0.24f, top.y + h * 0.46f)
        lineTo(top.x, top.y + h * 0.46f)
        lineTo(top.x - h * 0.18f, top.y + h)
        lineTo(top.x + h * 0.26f, top.y + h * 0.40f)
        lineTo(top.x + h * 0.04f, top.y + h * 0.40f)
        lineTo(top.x + h * 0.22f, top.y)
        close()
    }
}

/** Draws a glowing lightning bolt; [intensity] and [alpha] are 0..1. */
fun DrawScope.drawLightning(top: Offset, height: Float, intensity: Float, alpha: Float) {
    if (intensity <= 0.01f || alpha <= 0.004f || height <= 0f) return
    val bolt = buildBoltPath(top, height)
    val k = intensity.coerceIn(0f, 1f)
    drawPath(
        path = bolt,
        color = Color(0xFFFFE7A8).copy(alpha = (0.35f * k * alpha).coerceIn(0f, 1f)),
        style = Stroke(
            width = (height * 0.10f).coerceAtLeast(1f),
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
    )
    drawPath(
        path = bolt,
        brush = Brush.verticalGradient(
            colors = listOf(
                Color(0xFFFFFCE8).copy(alpha = alpha.coerceIn(0f, 1f)),
                Color(0xFFFFD066).copy(alpha = alpha.coerceIn(0f, 1f))
            ),
            startY = top.y,
            endY = top.y + height
        ),
        alpha = k
    )
}
