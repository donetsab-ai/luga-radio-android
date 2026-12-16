package lradio.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import lradio.app.network.WeatherInfo
import lradio.app.network.WeatherRepository

/**
 * Weather widget (site 7.16): animated weather visual + temperature + "condition · city"
 * with seasonal glow. Hidden when data is unavailable; retries every 5 min after failure
 * and refreshes every 20 min after success (same cadence as the site).
 */
@Composable
fun WeatherWidget(modifier: Modifier = Modifier) {
    val w = LocalWeatherInfo.current ?: return
    val condition = normalizeWeatherCondition(w.condition)
    val season = weatherSeason(w.season)
    val seasonGlow = weatherSeasonGlow(season)
    val shape = RoundedCornerShape(999.dp)

    Row(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.horizontalGradient(
                    listOf(seasonGlow.copy(alpha = 0.22f), Color(0xFF140C0C).copy(alpha = 0.38f))
                )
            )
            .border(1.dp, Color.White.copy(alpha = 0.18f), shape)
            .padding(horizontal = 11.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        WeatherVisual(
            condition = condition,
            isDay = w.isDay,
            modifier = Modifier
                .width(40.dp)
                .height(26.dp)
        )
        Spacer(Modifier.width(8.dp))
        Column {
            Text(
                text = "${w.temp}\u00B0C",
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            val cityPart = w.city.ifBlank { w.country }
            Text(
                text = weatherConditionLabel(condition) + if (cityPart.isNotBlank()) " \u00B7 $cityPart" else "",
                color = Color.White.copy(alpha = 0.74f),
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

fun normalizeWeatherCondition(raw: String): String = when (raw.trim().lowercase()) {
    "clear", "sunny" -> "clear"
    "partly", "partly_cloudy", "partly-cloudy" -> "partly"
    "cloudy", "overcast" -> "cloudy"
    "fog", "mist", "haze" -> "fog"
    "rain", "drizzle", "showers" -> "rain"
    "snow" -> "snow"
    "storm", "thunderstorm" -> "storm"
    else -> "cloudy"
}

fun weatherConditionLabel(condition: String): String = when (condition) {
    "clear" -> "Sunny"
    "partly" -> "Partly cloudy"
    "cloudy" -> "Cloudy"
    "fog" -> "Fog"
    "rain" -> "Rain"
    "snow" -> "Snow"
    "storm" -> "Thunderstorm"
    else -> "Cloudy"
}

fun weatherSeason(raw: String): String = raw.trim().lowercase().let {
    if (it == "winter" || it == "spring" || it == "summer" || it == "autumn") it else "summer"
}

fun weatherSeasonGlow(season: String): Color = when (season) {
    "winter" -> Color(0xFF78B4FF)
    "spring" -> Color(0xFF78DC8C)
    "summer" -> Color(0xFFFFBE5A)
    else -> Color(0xFFFF8C3C)
}
