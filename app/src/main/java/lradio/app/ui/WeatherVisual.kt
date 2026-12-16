package lradio.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlin.math.PI
import kotlin.math.sin

private const val GLYPH_TWO_PI = (2.0 * PI).toFloat()

private val GLYPH_STARS = listOf(
    Triple(-0.95f, -0.55f, 0.085f),
    Triple(0.78f, -0.72f, 0.065f),
    Triple(0.95f, 0.35f, 0.055f),
    Triple(-0.82f, 0.62f, 0.050f)
)

/**
 * Animated weather visual for [WeatherHeaderChip] / [WeatherWidget] (sun/moon, soft clouds,
 * fog, rain, snow, storm). Everything is scaled from the canvas size (no hard-coded pixels) and
 * the visual crossfades smoothly when the weather condition or day/night flag changes.
 */
@Composable
fun WeatherVisual(
    condition: String,
    isDay: Boolean,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "weather")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2_600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "weatherPhase"
    )
    val glow by transition.animateFloat(
        initialValue = 0.72f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2_100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "weatherGlow"
    )
    val sway by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4_200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "weatherSway"
    )
    val spin by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "weatherSpin"
    )
    val flash by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4_200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "weatherFlash"
    )

    // Crossfade between weather glyphs instead of an instant swap.
    val target = remember(condition, isDay) { condition to isDay }
    var from by remember { mutableStateOf(target) }
    var to by remember { mutableStateOf(target) }
    val mix = remember { Animatable(1f) }
    LaunchedEffect(target) {
        if (target == to) return@LaunchedEffect
        from = to
        to = target
        mix.snapTo(0f)
        mix.animateTo(1f, tween(durationMillis = 650, easing = FastOutSlowInEasing))
    }

    val pathCache = remember { WeatherPathCache() }

    Canvas(modifier = modifier) {
        val m = mix.value
        if (from != to && m < 0.995f) {
            drawWeatherGlyph(
                condition = from.first,
                isDay = from.second,
                alpha = 1f - m,
                phase = phase, glow = glow, sway = sway, spin = spin, flash = flash,
                cache = pathCache
            )
        }
        drawWeatherGlyph(
            condition = to.first,
            isDay = to.second,
            alpha = m,
            phase = phase, glow = glow, sway = sway, spin = spin, flash = flash,
            cache = pathCache
        )
    }
}

/** Draws a single weather glyph scaled to the canvas size and faded by [alpha]. */
private fun DrawScope.drawWeatherGlyph(
    condition: String,
    isDay: Boolean,
    alpha: Float,
    phase: Float,
    glow: Float,
    sway: Float,
    spin: Float,
    flash: Float,
    cache: WeatherPathCache
) {
    if (alpha <= 0.004f) return
    val w = size.width
    val h = size.height
    if (w <= 0f || h <= 0f) return
    val unit = minOf(w, h)
    val cx = w * 0.5f
    val swayPx = (sway - 0.5f) * unit * 0.08f
    val pulse = ((glow - 0.72f) / 0.28f).coerceIn(0f, 1f)

    val cloudTop = if (isDay) Color(0xFFF7FAFE) else Color(0xFFD5DEF4)
    val cloudBottom = if (isDay) Color(0xFFC5D2E6) else Color(0xFF8E9CB9)

    fun cloud(
        centerX: Float,
        bottomY: Float,
        widthFraction: Float,
        variant: Int,
        cloudAlpha: Float,
        top: Color = cloudTop,
        bottom: Color = cloudBottom,
        highlight: Float = 0.55f
    ) {
        val cloudWidth = minOf(w * widthFraction, h * 2.1f)
        drawSoftCloud(
            cache = cache,
            centerX = centerX,
            bottomY = bottomY,
            width = cloudWidth,
            variant = variant,
            topColor = top,
            bottomColor = bottom,
            alpha = (cloudAlpha * alpha).coerceIn(0f, 1f),
            highlightAlpha = highlight
        )
    }

    fun sun(center: Offset, radius: Float, rayAlpha: Float) {
        drawSun(
            center = center,
            radius = radius,
            alpha = alpha,
            rayAngleRad = spin * GLYPH_TWO_PI,
            pulse = pulse,
            rayCount = 8,
            rayAlpha = rayAlpha
        )
    }

    fun starField(center: Offset, spread: Float, starAlpha: Float) {
        GLYPH_STARS.forEachIndexed { i, (dx, dy, r) ->
            val twinkle = 0.55f + 0.45f * sin(GLYPH_TWO_PI * (phase + i * 0.27f))
            drawTwinkleStar(
                center = Offset(center.x + dx * spread, center.y + dy * spread),
                radius = unit * r,
                alpha = starAlpha,
                twinkle = twinkle.coerceIn(0f, 1f)
            )
        }
    }

    when (condition) {
        "clear" -> {
            if (isDay) {
                sun(Offset(cx, h * 0.48f), unit * 0.22f, rayAlpha = 0.85f)
            } else {
                val center = Offset(cx, h * 0.48f)
                drawCrescentMoon(center, unit * 0.25f, alpha)
                starField(center, unit * 0.68f, alpha * 0.85f)
            }
        }
        "partly" -> {
            val sunCenter = Offset(w * 0.34f, h * 0.36f)
            if (isDay) {
                sun(sunCenter, unit * 0.18f, rayAlpha = 0.72f)
            } else {
                drawCrescentMoon(sunCenter, unit * 0.19f, alpha * 0.95f)
                starField(sunCenter, unit * 0.50f, alpha * 0.75f)
            }
            cloud(w * 0.56f + swayPx * 0.5f, h * 0.82f, 0.88f, 0, 0.96f, highlight = 0.55f)
        }
        "cloudy" -> {
            cloud(w * 0.66f + swayPx, h * 0.66f, 0.62f, 1, 0.62f, highlight = 0.35f)
            cloud(w * 0.46f - swayPx * 0.6f, h * 0.88f, 0.88f, 0, 0.98f, highlight = 0.55f)
        }
        "fog" -> {
            cloud(w * 0.52f + swayPx * 0.4f, h * 0.62f, 0.72f, 1, 0.86f, highlight = 0.45f)
            val mistColor = if (isDay) Color.White else Color(0xFFD6DCF4)
            for (i in 0 until 3) {
                val y = h * (0.72f + i * 0.11f)
                val shift = sin(GLYPH_TWO_PI * (phase * 0.5f + i * 0.31f)) * unit * 0.05f
                drawMistBand(
                    y = y,
                    left = w * 0.12f + shift,
                    right = w * 0.88f + shift,
                    thickness = unit * (0.11f - i * 0.015f),
                    alpha = (0.55f - i * 0.08f) * alpha,
                    color = mistColor
                )
            }
        }
        "rain" -> {
            val rainTop = if (isDay) Color(0xFFE6EDFA) else Color(0xFFC5CFEA)
            val rainBottom = if (isDay) Color(0xFFA6B6D4) else Color(0xFF7C89A9)
            cloud(
                w * 0.50f + swayPx * 0.3f, h * 0.62f, 0.88f, 0, 0.98f,
                top = rainTop, bottom = rainBottom, highlight = 0.50f
            )
            val dropColor = if (isDay) Color(0xFF64A9F2) else Color(0xFF8FB7FF)
            for (i in 0 until 4) {
                val t = ((phase + i * 0.25f) % 1f)
                val x = w * (0.30f + i * 0.135f) + swayPx * 0.3f
                val y = h * (0.62f + t * 0.40f)
                val len = h * 0.17f
                drawLine(
                    color = dropColor.copy(alpha = (0.92f * alpha * (1f - t * 0.35f)).coerceIn(0f, 1f)),
                    start = Offset(x, y),
                    end = Offset(x - len * 0.22f, y + len),
                    strokeWidth = (unit * 0.075f).coerceAtLeast(1f),
                    cap = StrokeCap.Round
                )
            }
        }
        "snow" -> {
            val snowTop = if (isDay) Color(0xFFF6FAFF) else Color(0xFFD8DEF4)
            val snowBottom = if (isDay) Color(0xFFB6C7E2) else Color(0xFF8894B4)
            cloud(
                w * 0.50f + swayPx * 0.3f, h * 0.60f, 0.86f, 0, 0.96f,
                top = snowTop, bottom = snowBottom, highlight = 0.52f
            )
            for (i in 0 until 4) {
                val t = ((phase + i * 0.27f) % 1f)
                val x = w * (0.30f + i * 0.135f) + sin(GLYPH_TWO_PI * (phase + i * 0.4f)) * unit * 0.04f
                val y = h * (0.64f + t * 0.36f)
                val r = (unit * 0.055f).coerceAtLeast(1f)
                drawCircle(
                    color = Color.White.copy(alpha = (0.25f * alpha).coerceIn(0f, 1f)),
                    radius = r * 1.9f,
                    center = Offset(x, y)
                )
                drawCircle(
                    color = Color.White.copy(alpha = (0.95f * alpha).coerceIn(0f, 1f)),
                    radius = r,
                    center = Offset(x, y)
                )
            }
        }
        "storm" -> {
            val stormTop = if (isDay) Color(0xFFDDD9EF) else Color(0xFFC1C0E2)
            val stormBottom = if (isDay) Color(0xFF7D6E95) else Color(0xFF564D76)
            val burst = lightningIntensity(flash)
            cloud(
                w * 0.50f + swayPx * 0.3f, h * 0.60f, 0.88f, 1, 0.98f,
                top = stormTop, bottom = stormBottom, highlight = 0.42f
            )
            drawLightning(
                top = Offset(cx, h * 0.54f),
                height = h * 0.44f,
                intensity = 0.55f + 0.45f * burst,
                alpha = alpha
            )
        }
        else -> {
            cloud(w * 0.50f + swayPx * 0.3f, h * 0.82f, 0.88f, 0, 0.98f)
        }
    }
}
