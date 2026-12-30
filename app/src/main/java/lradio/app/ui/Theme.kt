package lradio.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.colorResource
import lradio.app.R

// Overlay menu colors (used by the top-right dropdown / overlay menu)
val OverlayMenuSelected = Color(0xFFF97519) // orange
val OverlayMenuUnselected = Color(0xFF8B1E1E) // dark red

// Overlay menu container (popup) colors
val OverlayMenuContainerBackground = Color(0xFF000000) // base; alpha applied at usage
val OverlayMenuContainerBorder = Color.Black

/**
 * Page background under the player bar: it CONTINUES the bar's bottom colour (#7A0D0D) and eases
 * down into the site's dark red and the near-black bottom, so there is no visible step between the
 * player, the background and the content. Used by every page that paints its own background
 * (the app root and the pages with a solid background).
 */
val PageBackgroundBrush: Brush = Brush.verticalGradient(
    0f to Color(0xFF7A0D0D),
    0.05f to Color(0xFF7C0E0E),
    0.28f to Color(0xFF601010),
    0.58f to Color(0xFF3B0B0B),
    0.80f to Color(0xFF1E0C0C),
    1f to Color(0xFF0B0B0B)
)

@Composable
private fun lRadioColorScheme() = darkColorScheme(
    background = colorResource(R.color.app_background),
    surface = colorResource(R.color.menu_background),
    primary = colorResource(R.color.primary),
    secondary = colorResource(R.color.secondary),
    onBackground = colorResource(R.color.text_primary),
    onSurface = colorResource(R.color.text_secondary),
    onPrimary = colorResource(R.color.on_primary),
)

@Composable
fun LRadioTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lRadioColorScheme(),
        typography = Typography(),
        content = content
    )
}