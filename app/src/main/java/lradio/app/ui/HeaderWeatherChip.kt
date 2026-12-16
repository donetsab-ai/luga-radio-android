package lradio.app.ui

import android.content.res.Configuration
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import lradio.app.network.WeatherInfo

/**
 * Header weather (site weather-chip): only the weather icon and the temperature, no pill,
 * border or backdrop. Condition and city are shown in landscape orientation only.
 */
@Composable
fun HeaderWeatherChip(weather: WeatherInfo, modifier: Modifier = Modifier) {
    val condition = normalizeWeatherCondition(weather.condition)
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        WeatherVisual(
            condition = condition,
            isDay = weather.isDay,
            modifier = Modifier
                .width(26.dp)
                .height(18.dp)
        )
        Spacer(Modifier.width(6.dp))
        Column {
            Text(
                text = "${weather.temp}\u00B0C",
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            if (landscape) {
                val city = weather.city.ifBlank { weather.country }
                val details = listOf(weatherConditionLabel(condition), city)
                    .filter { it.isNotBlank() }
                    .joinToString(" \u00B7 ")
                Text(
                    text = details,
                    color = Color.White.copy(alpha = 0.72f),
                    fontSize = 9.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

