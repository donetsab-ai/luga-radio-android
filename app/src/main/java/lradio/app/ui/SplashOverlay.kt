package lradio.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import lradio.app.R
import lradio.app.util.isAutomotiveOs

/** Shows [SplashOverlay] for ~2 seconds on app start and fades it out. */
@Composable
fun SplashHost(modifier: Modifier = Modifier) {
    // SA-1: no animated elements on the car screen (the splash has a zoom + light sweep).
    if (LocalContext.current.isAutomotiveOs()) return
    var visible by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        delay(2000)
        visible = false
    }
    AnimatedVisibility(
        visible = visible,
        exit = fadeOut(tween(durationMillis = 500)),
        modifier = modifier
    ) {
        SplashOverlay(Modifier.fillMaxSize())
    }
}

/**
 * Launch splash screen: the new Luga Radio logo (transparent PNG) on a dark-red top-to-bottom
 * gradient, with a slight zoom-in on appear and left-to-right light sweeps (glint) masked to
 * the logo while the app is loading.
 */
@Composable
fun SplashOverlay(modifier: Modifier = Modifier) {
    // Appear zoom: 0.86 -> 1.12 then settle to 1.0 (bigger logo, stronger "приближение").
    val zoom = remember { Animatable(0.86f) }
    LaunchedEffect(Unit) {
        zoom.animateTo(1.12f, tween(durationMillis = 1100, easing = FastOutSlowInEasing))
        zoom.animateTo(1.0f, tween(durationMillis = 420, easing = FastOutSlowInEasing))
    }

    // Shine sweep: glint moves left -> right across the logo while loading.
    val transition = rememberInfiniteTransition(label = "splash")
    val sweep by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1300, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "splashSweep"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                // Dark red gradient, top -> bottom.
                Brush.verticalGradient(
                    listOf(
                        Color(0xFF7A0D0D),
                        Color(0xFF5B1010),
                        Color(0xFF3B0B0B),
                        Color(0xFF1E0707)
                    )
                )
            )
            // Same day/night veil as the pages (site .night-veil) on the splash background.
            .nightVeil(),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.lugaradio_header_low),
            contentDescription = "Luga Radio",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .width(330.dp)
                .graphicsLayer {
                    scaleX = zoom.value
                    scaleY = zoom.value
                    compositingStrategy = CompositingStrategy.Offscreen
                }
                .drawWithContent {
                    drawContent()
                    // Diagonal light band, masked to the logo's own alpha (SrcAtop).
                    val band = size.width * 0.38f
                    val startX = -band + sweep * (size.width + band * 2f)
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0f),
                                Color.White.copy(alpha = 0.62f),
                                Color.White.copy(alpha = 0f)
                            ),
                            start = Offset(startX, 0f),
                            end = Offset(startX + band, size.height)
                        ),
                        blendMode = BlendMode.SrcAtop
                    )
                }
        )
    }
}
