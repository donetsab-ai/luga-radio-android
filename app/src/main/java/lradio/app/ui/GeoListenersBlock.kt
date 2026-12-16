package lradio.app.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import lradio.app.network.GeoInfo
import lradio.app.network.GeoRepository

/**
 * "Listening from N countries" block under the main-screen chat (site 7.17).
 * Shows only flag icons + country codes (no per-country numbers), hidden on errors.
 */
@Composable
fun GeoListenersBlock(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var info by remember { mutableStateOf<GeoInfo?>(null) }
    LaunchedEffect(Unit) {
        while (true) {
            info = runCatching { GeoRepository.fetch(context) }.getOrNull()
            delay(300_000)
        }
    }
    val g = info ?: return
    // Show ALL countries returned by the server (no "current > 0" filtering); the row scrolls horizontally.
    val shown = remember(g) { g.countries }
    if (shown.isEmpty()) return
    val countryCount = if (g.countries24h > 0) g.countries24h else g.countries.size

    SiteCard(modifier = modifier) {
        SiteSectionHeading(
            eyebrow = "LISTENERS WORLDWIDE",
            title = "Listening from $countryCount countries",
            trailing = { SiteLiveChip() }
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            shown.forEach { c ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AsyncImage(
                        model = "https://flagcdn.com/h20/${c.cc.lowercase()}.png",
                        contentDescription = c.country,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .width(20.dp)
                            .height(14.dp)
                    )
                    Spacer(Modifier.width(3.dp))
                    Text(
                        text = c.cc,
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 10.sp,
                        lineHeight = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Clip
                    )
                }
            }
        }
    }
}
