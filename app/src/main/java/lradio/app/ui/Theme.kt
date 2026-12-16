package lradio.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.colorResource
import lradio.app.R

// Overlay menu colors (used by the top-right dropdown / overlay menu)
val OverlayMenuSelected = Color(0xFFF97519) // orange
val OverlayMenuUnselected = Color(0xFF8B1E1E) // dark red

// Overlay menu container (popup) colors
val OverlayMenuContainerBackground = Color(0xFF000000) // base; alpha applied at usage
val OverlayMenuContainerBorder = Color.Black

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