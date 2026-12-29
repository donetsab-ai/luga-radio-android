package lradio.app.ui

import android.provider.Settings
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import lradio.app.util.isAutomotiveOs
import kotlinx.coroutines.delay
import java.time.LocalTime
import java.util.Random
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * Automatic night veil + warm twilight tint (site `.night-veil` / `--night` / `--twilight`), drawn
 * at the root above the page background and below the content. The factor is recomputed every
 * 30 seconds from the device clock (site ambient.js).
 */
@Composable
fun AmbientOverlay(modifier: Modifier = Modifier) {
    var tick by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            tick++
        }
    }
    val night = remember(tick) { computeNightFactor(LocalTime.now()) }
    val twilight = (1f - abs(2f * night - 1f)).coerceIn(0f, 1f)
    Canvas(modifier = modifier.fillMaxSize()) {
        drawNightVeil(night)
        if (twilight > 0.01f) {
            drawRect(
                color = Color(0xFFFF7A2F).copy(alpha = twilight * 0.08f),
                size = Size(size.width, size.height)
            )
        }
    }
}

/**
 * Site `.night-veil` (background darkening by time of day), drawn above a screen that paints its
 * own opaque background, so the day/night cycle works on every page:
 *   radial-gradient(ellipse at 16% 12%, rgba(249,145,60,.16), transparent 34%),
 *   radial-gradient(ellipse at 84% 20%, rgba(120,30,40,.30), transparent 40%),
 *   linear-gradient(145deg, #241016 0%, #170d1a 42%, #0b0a14 100%)
 * with `opacity: var(--night)`.
 */
@Composable
fun Modifier.nightVeil(): Modifier {
    var tick by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            tick++
        }
    }
    val night = remember(tick) { computeNightFactor(LocalTime.now()) }
    return drawBehind { drawNightVeil(night) }
}

/**
 * Site surface wash for night (`.content-card::after`, `.player-panel::after`, `.eq-panel::after`,
 * `.topbar::after` ...): a flat `rgba(5, 8, 16, .58)` layer at `opacity: var(--night)`. Unlike
 * [nightVeil] (the page background gradient) this keeps the surface colour and only dims it, so it
 * is used for the player bar, the EQ panel, cards and other panels.
 */
@Composable
fun Modifier.nightWash(): Modifier {
    var tick by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            tick++
        }
    }
    val night = remember(tick) { computeNightFactor(LocalTime.now()) }
    return drawBehind {
        if (night > 0.01f) {
            drawRect(color = Color(5, 8, 16).copy(alpha = 0.58f * night.coerceIn(0f, 1f)))
        }
    }
}

/** Draws the site `.night-veil` layers for the given night factor (0..1). */
fun DrawScope.drawNightVeil(night: Float) {
    if (night <= 0.01f) return
    val w = size.width
    val h = size.height
    val a = night.coerceIn(0f, 1f)

    // linear-gradient(145deg, #241016 0%, #170d1a 42%, #0b0a14 100%)
    drawRect(
        brush = Brush.linearGradient(
            colorStops = arrayOf(
                0f to Color(0xFF241016).copy(alpha = a),
                0.42f to Color(0xFF170D1A).copy(alpha = a),
                1f to Color(0xFF0B0A14).copy(alpha = a)
            ),
            start = Offset(0f, 0f),
            end = Offset(w * 0.82f, h)
        ),
        size = Size(w, h)
    )

    // Warm glow top-left: radial-gradient(at 16% 12%, rgba(249,145,60,.16), transparent 34%)
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0x29F9913C).copy(alpha = 0.16f * a),
                Color(0x00F9913C)
            ),
            center = Offset(w * 0.16f, h * 0.12f),
            radius = max(w, h) * 0.34f
        ),
        size = Size(w, h)
    )

    // Deep red glow top-right: radial-gradient(at 84% 20%, rgba(120,30,40,.30), transparent 40%)
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0x4D781E28).copy(alpha = 0.30f * a),
                Color(0x00781E28)
            ),
            center = Offset(w * 0.84f, h * 0.20f),
            radius = max(w, h) * 0.40f
        ),
        size = Size(w, h)
    )
}

/**
 * Shared low-frequency clock (nanoseconds since app start) provided once at the app root, so every
 * slow ambient animation (backdrop blobs, particles, clouds, weather glyph) ticks on the SAME frame
 * instead of each one invalidating the window at its own offset.
 *
 * It is a [State] on purpose: the scenes read it inside their draw lambdas (`canvas` content), so a
 * tick only invalidates DRAWING - no recomposition, no layout (reading the value in the composition
 * phase cost ~5x more CPU per frame).
 */
val LocalSlowClock = staticCompositionLocalOf<State<Long>> { mutableLongStateOf(0L) }

/** Creates the app-wide slow clock: a state that ticks every [intervalMs] milliseconds. */
@Composable
fun rememberSlowClockState(intervalMs: Long = 66L): State<Long> {
    val state = remember { mutableLongStateOf(0L) }
    LaunchedEffect(intervalMs) {
        val start = System.nanoTime()
        while (true) {
            delay(intervalMs)
            state.longValue = System.nanoTime() - start
        }
    }
    return state
}

/**
 * Slow clock value for composables that need it in the composition phase (e.g. a dot alpha).
 * Prefers the app-wide clock from [LocalSlowClock]; falls back to a private ticker outside the root.
 */
@Composable
fun rememberSlowTick(intervalMs: Long = 66L, enabled: Boolean = true): Long {
    if (!enabled) return 0L
    val shared = LocalSlowClock.current.value
    if (shared > 0L) return shared
    var elapsedNs by remember { mutableStateOf(0L) }
    LaunchedEffect(intervalMs) {
        val start = System.nanoTime()
        while (true) {
            delay(intervalMs)
            elapsedNs = System.nanoTime() - start
        }
    }
    return elapsedNs
}

/**
 * Seasonal particles and the big soft gradient blobs from the site page background.
 * Drawn inside the content area (above the screen background, below the header and the player
 * bar), so particles start under them and never cross the menu. Night fades both layers.
 */
@Composable
fun AmbientBackdrop(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var tick by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            tick++
        }
    }
    val month = remember(tick) { java.time.LocalDate.now().monthValue }
    val night = remember(tick) { computeNightFactor(LocalTime.now()) }
    val animationsEnabled = remember {
        val systemAnimations = runCatching {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
        }.getOrDefault(true)
        // SA-1: no animated elements on the car screen (Android Automotive OS): static blobs only.
        systemAnimations && !context.isAutomotiveOs()
    }

    // Slow clock read in the draw phase (see LocalSlowClock): 15 fps, draw-only invalidation.
    val clockState = LocalSlowClock.current

    // Season from the device month, same shapes/palette as the site: snow, petals, fireflies, leaves.
    val color = when (month) {
        12, 1, 2 -> Color.White.copy(alpha = 0.82f)
        3, 4, 5 -> Color(0xFFFFC0CB).copy(alpha = 0.80f)
        6, 7, 8 -> Color(0xFFFFE082).copy(alpha = 0.88f)
        else -> Color(0xFFD6763A).copy(alpha = 0.82f)
    }
    val particleCount = when (month) {
        12, 1, 2 -> 24
        3, 4, 5 -> 12
        6, 7, 8 -> 10
        else -> 14
    }
    val baseRadius = when (month) {
        12, 1, 2 -> 1.6f
        3, 4, 5 -> 2.6f
        6, 7, 8 -> 1.7f
        else -> 2.8f
    }
    val rising = month == 6 || month == 7 || month == 8

    val particles = remember(month) {
        val rnd = Random(month.toLong() * 7919L)
        List(particleCount) {
            FloatArray(5).also { a ->
                a[0] = rnd.nextFloat()                      // start x (0..1)
                a[1] = rnd.nextFloat()                      // start y (0..1)
                a[2] = 0.22f + rnd.nextFloat() * 0.55f      // speed multiplier
                a[3] = -0.30f + rnd.nextFloat() * 0.60f     // horizontal drift
                a[4] = 0.65f + rnd.nextFloat() * 0.85f      // size scale
            }
        }
    }

    val blobAlpha = (1f - night * 0.5f).coerceIn(0f, 1f)
    val particleAlpha = (1f - night * 0.2f).coerceIn(0f, 1f)

    // Radial gradients are cheap to keep and expensive to build: without the cache every animation
    // frame created 5 new shaders (blobs only move, their colour/radius/alpha stay the same).
    val blobBrushes = remember { HashMap<Long, Brush>() }

    // Soft fade-in of the glow/particles from the top edge: the top blob used to start abruptly right
    // under the player bar, which read as a lighter band ("step") between the player and the page.
    val topFadePx = with(LocalDensity.current) { 96.dp.toPx() }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
            .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
            .drawWithContent {
                drawContent()
                val h = size.height
                if (h > 0f) {
                    val stop = (topFadePx / h).coerceIn(0.0001f, 1f)
                    drawRect(
                        brush = Brush.verticalGradient(
                            0f to Color.Transparent,
                            stop to Color.Black,
                            1f to Color.Black
                        ),
                        blendMode = BlendMode.DstIn
                    )
                }
            }
    ) {
        val w = size.width
        val h = size.height
        if (w < 2f || h < 2f) return@Canvas
        val unit = max(w, h)

        // Slow clock is read HERE (draw phase): a tick invalidates only drawing, not the composition.
        val clockNs = if (animationsEnabled) clockState.value else 0L
        val phase = ((clockNs % 38_000_000_000L).toDouble() / 38_000_000_000.0).toFloat()
        val fall = ((clockNs % 16_000_000_000L).toDouble() / 16_000_000_000.0).toFloat()

        // Five large chaotic gradient blobs (site .ambient-orb): faint, slow, never dominant.
        // NOTE: only when the canvas has a sane height. When the content area collapses
        // (e.g. the EQ panel is open in landscape), blob radius (0.34 * max(w, h)) becomes much
        // bigger than the canvas and the radial-gradient shader rendered as huge black circles
        // that covered the whole screen. Also clipToBounds() keeps them inside the content.
        if (blobAlpha > 0.01f && h >= 160f) {
            val twoPi = (2.0 * PI).toFloat()
            val p = if (animationsEnabled) phase else 0f
            blob(
                blobBrushes,
                Offset(w * 0.10f + sin(p * twoPi) * w * 0.045f, h * 0.06f + cos(p * twoPi * 0.8f) * h * 0.03f),
                unit * 0.34f, Color(0xFFF97519), 0.30f * blobAlpha
            )
            blob(
                blobBrushes,
                Offset(w * 0.92f + sin((p + 0.35f) * twoPi) * w * 0.035f, h * 0.42f + cos((p + 0.2f) * twoPi) * h * 0.04f),
                unit * 0.36f, Color(0xFFFF5527), 0.24f * blobAlpha
            )
            blob(
                blobBrushes,
                Offset(w * 0.40f + sin((p + 0.6f) * twoPi) * w * 0.04f, h * 0.96f + cos((p + 0.5f) * twoPi) * h * 0.03f),
                unit * 0.34f, Color(0xFFBC0000), 0.26f * blobAlpha
            )
            blob(
                blobBrushes,
                Offset(w * 0.56f + cos((p + 0.8f) * twoPi) * w * 0.04f, h * 0.52f + sin((p + 0.7f) * twoPi) * h * 0.04f),
                unit * 0.27f, Color(0xFFFFA945), 0.18f * blobAlpha
            )
            blob(
                blobBrushes,
                Offset(w * 0.80f + sin((p + 1.1f) * twoPi) * w * 0.03f, h * 0.10f + cos((p + 1.0f) * twoPi) * h * 0.03f),
                unit * 0.25f, Color(0xFFFF5034), 0.20f * blobAlpha
            )
        }

        if (!animationsEnabled) return@Canvas

        particles.forEach { pt ->
            val t = ((pt[1] + fall * pt[2]) % 1f + 1f) % 1f
            val y = if (rising) (1f - t) * h else t * h
            val x = (((pt[0] + fall * pt[3]) % 1f + 1f) % 1f) * w
            drawCircle(
                color = color.copy(alpha = (color.alpha * particleAlpha).coerceIn(0f, 1f)),
                radius = baseRadius * pt[4],
                center = Offset(x, y)
            )
        }
    }
}

/**
 * One soft radial blob: bright core, wide falloff, fully transparent edge.
 * NOTE: the outer stop uses the SAME rgb with alpha 0 (not Color.Transparent = transparent black),
 * otherwise some GPUs interpolate the gradient through black and show dark rings/circles.
 */
private fun DrawScope.blob(
    cache: MutableMap<Long, Brush>,
    center: Offset,
    radius: Float,
    color: Color,
    alpha: Float
) {
    val a = alpha.coerceIn(0f, 1f)
    if (a <= 0.004f || radius <= 1f || radius.isNaN() || center.x.isNaN() || center.y.isNaN()) return
    // The gradient is anchored at (0, 0) and cached per colour/alpha/radius; the animated position
    // is applied by translating the drawing origin, so no new Shader is built per frame.
    val key = (color.value.toLong() shl 24) xor radius.toLong() xor (a * 100_000f).toLong()
    val brush = cache.getOrPut(key) {
        Brush.radialGradient(
            colors = listOf(color.copy(alpha = a), color.copy(alpha = a * 0.42f), color.copy(alpha = 0f)),
            center = Offset.Zero,
            radius = radius
        )
    }
    translate(left = center.x, top = center.y) {
        drawCircle(brush = brush, radius = radius, center = Offset.Zero)
    }
}

/**
 * Night factor 0..1 (same windows and smoothing as the site's ambient.js):
 *  day 07:30-17:30 -> 0
 *  sunset 17:30-21:00 -> smooth ramp up
 *  night 21:00-05:00 -> 1
 *  dawn 05:00-07:30 -> smooth ramp down
 */
fun computeNightFactor(time: LocalTime): Float {
    val hour = time.hour + time.minute / 60f
    return when {
        hour < 5f || hour >= 21f -> 1f
        hour < 7.5f -> 1f - smoothStep((hour - 5f) / 2.5f)
        hour < 17.5f -> 0f
        else -> smoothStep((hour - 17.5f) / 3.5f)
    }.coerceIn(0f, 1f)
}

private fun smoothStep(t: Float): Float {
    val x = t.coerceIn(0f, 1f)
    return x * x * (3f - 2f * x)
}
