package lradio.app.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.colorResource
import lradio.app.R

/**
 * All chat colors in one place (text + backgrounds) so it's easy to edit.
 *
 * Base palette follows Mixshows by reusing existing app colors:
 * - R.color.screen_schedule_background
 * - R.color.menu_overlay_active
 */
data class ChatUiColors(
    // Screen + header
    val screenBackground: Color,
    val headerBackground: Color,
    val headerTitle: Color,

    // Row stripes
    val rowEvenBackground: Color,
    val rowOddBackground: Color,

    // Text colors
    val authorText: Color,
    val timeText: Color,
    val messageText: Color,
    val errorText: Color,

    // Input / composer
    val composerBackground: Color,
    val inputBackground: Color,
    val inputText: Color,
    val inputHint: Color,
    val sendButtonBackground: Color,
    val sendButtonText: Color,
    val smileyBarBackground: Color,
    val registerText: Color,

    // Refresh indicator
    val refreshTrack: Color,
    val refreshThumb: Color,
)

@Composable
fun rememberChatUiColors(): ChatUiColors {
    val screenBg = colorResource(R.color.screen_schedule_background)
    val accent = colorResource(R.color.menu_overlay_active)

    return remember(screenBg, accent) {
        ChatUiColors(
            // Screen + header
            screenBackground = screenBg,
            headerBackground = screenBg,
            headerTitle = Color.White,

            // Row stripes (tweak these two to change the "zebra" look)
            rowEvenBackground = Color.White.copy(alpha = 0.06f),
            rowOddBackground = Color.White.copy(alpha = 0.03f),

            // Text
            authorText = accent,
            timeText = Color.White.copy(alpha = 0.75f),
            messageText = Color.White,
            errorText = Color(0xFFFFCCCC),

            // Input / composer
            composerBackground = screenBg,
            inputBackground = Color.White.copy(alpha = 0.10f),
            inputText = Color.White,
            inputHint = Color.White.copy(alpha = 0.55f),
            sendButtonBackground = accent,
            sendButtonText = Color.Black,
            smileyBarBackground = Color.White.copy(alpha = 0.05f),
            registerText = Color.White.copy(alpha = 0.80f),
            // Refresh indicator
            refreshTrack = Color.White.copy(alpha = 0.10f),
            refreshThumb = accent,
        )
    }
}
