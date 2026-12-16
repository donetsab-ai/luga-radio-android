package lradio.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay
import lradio.app.network.WeatherInfo
import lradio.app.network.WeatherRepository

/**
 * Shared weather state for the app header and any in-page weather widget.
 * Provided once at the root of the app so the header background, the small header chip
 * and page widgets all react to the same data (no duplicate requests).
 */
val LocalWeatherInfo = staticCompositionLocalOf<WeatherInfo?> { null }

/** Loads weather and refreshes it like the site: every 20 min on success, every 5 min after failure. */
@Composable
fun rememberWeatherInfo(): WeatherInfo? {
    val context = LocalContext.current
    var info by remember { mutableStateOf<WeatherInfo?>(null) }
    LaunchedEffect(Unit) {
        while (true) {
            val loaded = runCatching { WeatherRepository.fetch(context) }.getOrNull()
            if (loaded != null) info = loaded
            delay(if (loaded != null) 20 * 60 * 1000L else 5 * 60 * 1000L)
        }
    }
    return info
}
