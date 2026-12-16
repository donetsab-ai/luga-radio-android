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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlinx.coroutines.delay
import lradio.app.network.WeatherInfo
import java.time.LocalTime
import java.util.Random
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

private const val WX_TWO_PI = (2.0 * PI).toFloat()

/** Weather state rendered by the header scene (condition + day/night flag). */
private data class WxScene(val condition: String, val isDay: Boolean)

/**
 * Weather-reactive header background: soft volumetric clouds, a large sun/moon, stars, mist,
 * layered rain/snow and a glowing lightning strike — all scaled to the header height so the
 * graphics stay large and crisp. When the weather state changes (condition or day/night) the
 * old scene crossfades into the new one instead of snapping. Night phase and twilight horizon
 * layers follow the same time windows as the site's ambient.js.
 */
@Composable
fun WeatherHeaderBackground(weather: WeatherInfo, modifier: Modifier = Modifier) {
    val condition = normalizeWeatherCondition(weather.condition)
    val seasonGlow = weatherSeasonGlow(weatherSeason(weather.season))
    val targetScene = remember(condition, weather.isDay) { WxScene(condition, weather.isDay) }

    var tick by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            tick++
        }
    }
    val night = remember(tick) { computeNightFactor(LocalTime.now()) }
    val twilight = (1f - abs(2f * night - 1f)).coerceIn(0f, 1f)
    val visualsAlpha = (1f - night * 0.22f).coerceIn(0f, 1f)

    // Crossfade between weather states (condition or day/night switch).
    var fromScene by remember { mutableStateOf(targetScene) }
    var toScene by remember { mutableStateOf(targetScene) }
    val sceneMix = remember { Animatable(1f) }
    LaunchedEffect(targetScene) {
        if (targetScene == toScene) return@LaunchedEffect
        fromScene = toScene
        toScene = targetScene
        sceneMix.snapTo(0f)
        sceneMix.animateTo(1f, tween(durationMillis = 1_100, easing = FastOutSlowInEasing))
    }

    val transition = rememberInfiniteTransition(label = "wxHeader")
    val drift by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 30_000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "wxDrift"
    )
    val driftSlow by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 48_000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "wxDriftSlow"
    )
    val fall by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 6_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wxFall"
    )
    val flash by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 8_400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wxFlash"
    )
    val spin by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 60_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wxSpin"
    )
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3_800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "wxPulse"
    )

    val pathCache = remember { WeatherPathCache() }
    val stars = remember {
        val rnd = Random(20261L)
        List(16) {
            floatArrayOf(
                0.04f + rnd.nextFloat() * 0.92f,   // x fraction
                0.06f + rnd.nextFloat() * 0.74f,   // y fraction
                rnd.nextFloat(),                    // twinkle phase
                0.010f + rnd.nextFloat() * 0.018f  // radius (fraction of height)
            )
        }
    }
    val rain = remember {
        val rnd = Random(1337L)
        List(40) { index ->
            val near = index % 3 == 0
            floatArrayOf(
                rnd.nextFloat(),
                rnd.nextFloat(),
                0.85f + rnd.nextFloat() * 0.65f,
                (if (near) 0.22f else 0.12f) + rnd.nextFloat() * 0.12f,
                (if (near) 0.42f else 0.24f) + rnd.nextFloat() * 0.10f,
                (if (near) 0.026f else 0.014f) + rnd.nextFloat() * 0.006f
            )
        }
    }
    val snow = remember {
        val rnd = Random(4242L)
        List(26) {
            floatArrayOf(
                rnd.nextFloat(),
                rnd.nextFloat(),
                0.32f + rnd.nextFloat() * 0.48f,
                rnd.nextFloat(),
                0.014f + rnd.nextFloat() * 0.026f
            )
        }
    }

    Canvas(modifier = modifier.clipToBounds()) {
        val w = size.width
        val h = size.height
        drawHeaderBackdrop(seasonGlow, night)

        val mix = sceneMix.value
        if (fromScene != toScene && mix < 0.995f) {
            drawWeatherScene(
                scene = fromScene,
                alpha = 1f - mix,
                w = w, h = h,
                drift = drift, driftSlow = driftSlow, fall = fall,
                flash = flash, spin = spin, pulse = pulse,
                visuals = visualsAlpha,
                cache = pathCache, stars = stars, rain = rain, snow = snow
            )
        }
        drawWeatherScene(
            scene = toScene,
            alpha = mix,
            w = w, h = h,
            drift = drift, driftSlow = driftSlow, fall = fall,
            flash = flash, spin = spin, pulse = pulse,
            visuals = visualsAlpha,
            cache = pathCache, stars = stars, rain = rain, snow = snow
        )

        drawHorizonGlow(w, h, twilight)
    }
}

/**
 * Base header backdrop: the site's red topbar gradient (`#9d0101 → #8a0000 → #5e0202`),
 * a soft warm glow near the bottom and the purple night phase overlay (site `.wx-phase`).
 *
 * The very top edge is always exactly `#9d0101` (same as the window status bar colour) and both
 * the warm glow and the night overlay fade in from alpha 0 at the top, so the header blends
 * smoothly into the phone's status bar area without a hard colour seam.
 */
private fun DrawScope.drawHeaderBackdrop(seasonGlow: Color, night: Float) {
    // Red topbar gradient (vertical so the top edge matches the system status bar colour).
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFF9D0101), Color(0xFF8A0000), Color(0xFF5E0202))
        )
    )
    // Soft warm glow near the bottom (does not touch the top edge -> no seam under the status bar).
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(seasonGlow.copy(alpha = 0.16f), seasonGlow.copy(alpha = 0f)),
            center = Offset(size.width * 0.70f, size.height * 1.15f),
            radius = size.width * 0.60f
        )
    )
    if (night > 0.01f) {
        // Site .wx-phase gradient, faded in from the top edge so the seam with the status bar stays smooth.
        val a = (night * 0.92f).coerceIn(0f, 1f)
        drawRect(
            brush = Brush.verticalGradient(
                0f to Color(0xFF1C1128).copy(alpha = 0f),
                0.30f to Color(0xFF1C1128).copy(alpha = a),
                1f to Color(0xFF0A0610).copy(alpha = a)
            )
        )
    }
}

/** Warm twilight horizon glow (site .wx-glow), drawn above the weather layers. */
private fun DrawScope.drawHorizonGlow(w: Float, h: Float, twilight: Float) {
    if (twilight <= 0.01f) return
    drawRect(
        brush = Brush.verticalGradient(
            listOf(Color.Transparent, Color(0x3DFF7846)),
            startY = h * 0.25f,
            endY = h
        ),
        alpha = twilight
    )
    val leftCenter = Offset(w * 0.14f, h * 1.08f)
    val leftRadius = w * 0.52f
    drawCircle(
        brush = Brush.radialGradient(
            listOf(Color(0x99FF843E), Color.Transparent),
            center = leftCenter,
            radius = leftRadius
        ),
        radius = leftRadius,
        center = leftCenter,
        alpha = twilight
    )
    val rightCenter = Offset(w * 0.88f, h * 1.08f)
    val rightRadius = w * 0.48f
    drawCircle(
        brush = Brush.radialGradient(
            listOf(Color(0x70FF603C), Color.Transparent),
            center = rightCenter,
            radius = rightRadius
        ),
        radius = rightRadius,
        center = rightCenter,
        alpha = twilight
    )
}

/** Draws one weather scene layer faded by [alpha] (used for the state crossfade). */
private fun DrawScope.drawWeatherScene(
    scene: WxScene,
    alpha: Float,
    w: Float,
    h: Float,
    drift: Float,
    driftSlow: Float,
    fall: Float,
    flash: Float,
    spin: Float,
    pulse: Float,
    visuals: Float,
    cache: WeatherPathCache,
    stars: List<FloatArray>,
    rain: List<FloatArray>,
    snow: List<FloatArray>
) {
    if (alpha <= 0.004f) return
    val v = (alpha * visuals).coerceIn(0f, 1f)
    val cloudTop = if (scene.isDay) Color(0xFFFFF2E9) else Color(0xFFC9CFE9)
    val cloudBottom = if (scene.isDay) Color(0xFFD79A8F) else Color(0xFF6E6A91)

    fun cloud(
        cx: Float,
        baseY: Float,
        width: Float,
        variant: Int,
        cloudAlpha: Float,
        top: Color = cloudTop,
        bottom: Color = cloudBottom,
        highlight: Float = 0.32f
    ) {
        drawSoftCloud(
            cache = cache,
            centerX = cx,
            bottomY = baseY,
            width = width,
            variant = variant,
            topColor = top,
            bottomColor = bottom,
            alpha = (cloudAlpha * v).coerceIn(0f, 1f),
            highlightAlpha = highlight
        )
    }

    fun starField(starAlpha: Float) {
        stars.forEach { s ->
            val twinkle = 0.5f + 0.5f * sin(WX_TWO_PI * (fall + s[2]))
            drawTwinkleStar(
                center = Offset(s[0] * w, s[1] * h),
                radius = h * s[3],
                alpha = starAlpha,
                twinkle = twinkle.coerceIn(0f, 1f)
            )
        }
    }

    when (scene.condition) {
        "clear" -> {
            if (scene.isDay) {
                drawSun(
                    center = Offset(w * 0.91f, h * 0.14f),
                    radius = h * 0.27f,
                    alpha = v,
                    rayAngleRad = spin * WX_TWO_PI,
                    pulse = pulse,
                    rayCount = 12,
                    rayAlpha = 0.26f
                )
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color(0x2EFF9A52), Color(0x14FFB066)),
                        startY = h * 0.30f,
                        endY = h
                    ),
                    alpha = v
                )
            } else {
                starField(v)
                drawCrescentMoon(Offset(w * 0.90f, h * 0.18f), h * 0.26f, v)
            }
        }
        "partly" -> {
            val shift = (drift - 0.5f) * w * 0.10f
            val shiftSlow = (driftSlow - 0.5f) * w * 0.06f
            if (scene.isDay) {
                drawSun(
                    center = Offset(w * 0.90f, h * 0.12f),
                    radius = h * 0.24f,
                    alpha = v,
                    rayAngleRad = spin * WX_TWO_PI,
                    pulse = pulse,
                    rayCount = 12,
                    rayAlpha = 0.22f
                )
            } else {
                starField(v * 0.85f)
                drawCrescentMoon(Offset(w * 0.89f, h * 0.16f), h * 0.24f, v)
            }
            cloud(w * 0.90f + shiftSlow, h * 0.84f, h * 0.72f, 2, 0.34f, highlight = 0.24f)
            cloud(w * 0.64f + shift, h * 1.00f, h * 1.12f, 0, 0.58f, highlight = 0.40f)
        }
        "cloudy" -> {
            val shift = (drift - 0.5f) * w * 0.08f
            val shiftSlow = (driftSlow - 0.5f) * w * 0.10f
            if (scene.isDay) {
                val glowCenter = Offset(w * 0.78f, h * 0.28f)
                val glowRadius = h * 1.6f
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(
                            Color(0xFFFFC98A).copy(alpha = (0.26f * v).coerceIn(0f, 1f)),
                            Color.Transparent
                        ),
                        center = glowCenter,
                        radius = glowRadius
                    ),
                    radius = glowRadius,
                    center = glowCenter
                )
            } else {
                starField(v * 0.65f)
            }
            cloud(w * 0.22f + shiftSlow, h * 0.92f, h * 1.05f, 2, 0.30f, highlight = 0.22f)
            cloud(w * 0.86f - shift, h * 0.86f, h * 0.80f, 1, 0.40f, highlight = 0.26f)
            cloud(w * 0.60f + shiftSlow * 0.5f, h * 1.05f, h * 1.24f, 0, 0.52f, highlight = 0.36f)
        }
        "fog" -> {
            val shift = (drift - 0.5f) * w * 0.08f
            cloud(w * 0.62f + shift, h * 0.80f, h * 1.02f, 2, 0.36f, highlight = 0.22f)
            val mistColor = if (scene.isDay) Color(0xFFFFE4DA) else Color(0xFFC6C9E8)
            for (i in 0 until 4) {
                val phase = ((drift * (0.6f + i * 0.18f)) % 1f + 1f) % 1f
                val y = h * (0.24f + i * 0.19f)
                val left = -w * 0.30f + phase * w * 0.24f
                val right = w * 0.90f + phase * w * 0.24f
                drawMistBand(
                    y = y,
                    left = left,
                    right = right,
                    thickness = h * 0.22f,
                    alpha = (0.26f - i * 0.03f) * v,
                    color = mistColor
                )
            }
        }
        "rain", "storm" -> {
            val storm = scene.condition == "storm"
            if (storm) {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0x66140A16), Color(0x33140A14), Color.Transparent)
                    ),
                    alpha = alpha
                )
            }
            val stormTop = if (scene.isDay) Color(0xFFE4E2F4) else Color(0xFFC0C0E4)
            val stormBottom = if (scene.isDay) Color(0xFF736283) else Color(0xFF4E466C)
            val burst = if (storm) lightningIntensity(flash) else 0f
            val boltX = w * 0.68f
            if (storm && burst > 0.01f) {
                // Sky flash + bloom behind the clouds.
                drawRect(color = Color(0xFFFFEDE1), alpha = (0.20f * burst * alpha).coerceIn(0f, 1f))
                val bloomCenter = Offset(boltX, h * 0.34f)
                val bloomRadius = h * 1.7f
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(
                            Color(0xFFFFE6C8).copy(alpha = (0.40f * burst * v).coerceIn(0f, 1f)),
                            Color.Transparent
                        ),
                        center = bloomCenter,
                        radius = bloomRadius
                    ),
                    radius = bloomRadius,
                    center = bloomCenter
                )
            }
            val shift = (driftSlow - 0.5f) * w * 0.05f
            val shiftFast = (drift - 0.5f) * w * 0.04f
            cloud(w * 0.28f + shift, h * 0.52f, h * 0.95f, 2, 0.60f, top = stormTop, bottom = stormBottom, highlight = 0.22f)
            cloud(w * 0.74f - shift, h * 0.48f, h * 1.10f, 0, 0.72f, top = stormTop, bottom = stormBottom, highlight = 0.28f)
            cloud(w * 0.52f + shiftFast, h * 0.40f, h * 0.80f, 1, 0.52f, top = stormTop, bottom = stormBottom, highlight = 0.20f)

            val dropColor = if (storm) Color(0xFFC9DCFF) else Color(0xFFDCEEFF)
            rain.forEach { d ->
                val progress = (((d[1] + fall * d[2]) % 1f) + 1f) % 1f
                // Drops enter from above the top edge of the header and leave below the bottom.
                val y = (progress * 1.25f - 0.25f) * h
                val len = h * d[3]
                val x = d[0] * (w + len) - len * 0.5f
                drawLine(
                    color = dropColor.copy(alpha = (d[4] * v).coerceIn(0f, 1f)),
                    start = Offset(x, y),
                    end = Offset(x - len * 0.24f, y + len),
                    strokeWidth = (h * d[5]).coerceAtLeast(1f),
                    cap = StrokeCap.Round
                )
            }
            if (storm && burst > 0.01f) {
                drawLightning(
                    top = Offset(boltX, h * 0.10f),
                    height = h * 0.92f,
                    intensity = burst,
                    alpha = v
                )
            }
        }
        "snow" -> {
            val shift = (drift - 0.5f) * w * 0.07f
            val snowTop = if (scene.isDay) Color(0xFFF4F8FF) else Color(0xFFD6DCF2)
            val snowBottom = if (scene.isDay) Color(0xFFA8BCDD) else Color(0xFF7F8DB0)
            cloud(w * 0.36f + shift, h * 0.64f, h * 0.95f, 2, 0.44f, top = snowTop, bottom = snowBottom, highlight = 0.40f)
            cloud(w * 0.80f - shift, h * 0.58f, h * 0.80f, 1, 0.38f, top = snowTop, bottom = snowBottom, highlight = 0.34f)
            snow.forEach { f ->
                val progress = (((f[1] + fall * f[2]) % 1f) + 1f) % 1f
                val y = (progress * 1.10f - 0.10f) * h
                val sway = sin(WX_TWO_PI * (fall * 0.7f + f[3])) * w * 0.018f
                val x = f[0] * w + sway
                val r = (h * f[4]).coerceAtLeast(1f)
                drawCircle(
                    color = Color(0xFFF3F7FF).copy(alpha = (0.20f * v).coerceIn(0f, 1f)),
                    radius = r * 2.1f,
                    center = Offset(x, y)
                )
                drawCircle(
                    color = Color.White.copy(alpha = (0.92f * v).coerceIn(0f, 1f)),
                    radius = r,
                    center = Offset(x, y)
                )
            }
        }
        else -> {
            cloud(w * 0.60f, h * 0.95f, h * 1.05f, 0, 0.40f)
        }
    }
}
