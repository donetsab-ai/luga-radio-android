package lradio.app.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import lradio.app.network.AirBaseShowRepository
import lradio.app.network.PodcastMainRepository
import lradio.app.ui.AppFooterBar
import lradio.app.ui.LazyFooterGap

@Composable
fun PodcastScreen(
    onEpisodeSelected: (EpisodePlayerModel) -> Unit,
) {
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val covers = remember { androidx.compose.runtime.mutableStateMapOf<String, String>() }

    var loading by remember { mutableStateOf(true) }
    var episodes by remember { mutableStateOf<List<PodcastMainRepository.Episode>>(emptyList()) }
    var archivedCount by remember { mutableStateOf(0) }

    LaunchedEffect(Unit) {
        loading = true
        val all = PodcastMainRepository.loadAllCached(force = true)
        // Site parity: mixes whose file was removed stay in main.txt for the likes total but are
        // not listed ("N archived mixes hidden (file removed)").
        archivedCount = all.count { it.removed }
        episodes = all
            .filter { !it.removed }
            .sortedWith(
                compareByDescending<PodcastMainRepository.Episode> { it.epochMs ?: Long.MIN_VALUE }
                    .thenByDescending { it.dateRaw }
            )
        loading = false
    }

    LazyColumn(
        state = listState,
        verticalArrangement = Arrangement.spacedBy(0.dp),
        // No bottom padding: the copyright footer is the last element of the page.
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp)
    ) {
        item {
            val headerBg = Color(0xFF8E1A1A)
            Text(
                text = "Podcast:",
                color = Color.White,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(headerBg)
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }

        if (!loading && archivedCount > 0) {
            item {
                Text(
                    text = "$archivedCount archived mix${if (archivedCount == 1) "" else "es"} hidden " +
                        "(file removed) — their likes still count towards the mixshow total.",
                    color = Color(0xFF9E9E9E),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
                )
            }
        }

        if (loading) {
            item {
                Text(
                    text = "Loading…",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = 10.dp)
                )
            }
        } else {
            itemsIndexed(
                items = episodes,
                key = { _, it -> it.fileName }
            ) { index, ep ->
                PodcastEpisodeRow(
                    episode = ep,
                    imageUrl = covers[ep.fileName].orEmpty(),
                    isEven = (index % 2 == 0),
                    onEnsureImage = {
                        if (!covers.containsKey(ep.fileName)) {
                            scope.launch {
                                val cover = AirBaseShowRepository.findShowArtworkUrlByTrackTitle(ep.title) ?: ""
                                covers[ep.fileName] = cover
                            }
                        }
                    },
                    onClick = {
                        scope.launch {
                            val cover = covers[ep.fileName] ?: (AirBaseShowRepository.findShowArtworkUrlByTrackTitle(ep.title) ?: "")
                            onEpisodeSelected(EpisodePlayerModel(showCoverUrl = cover, episode = ep))
                        }
                    }
                )
            }
        }
    
            item { LazyFooterGap(listState) }
            item {
                Spacer(modifier = Modifier.height(12.dp))
                AppFooterBar()
            }
}
}

@Composable
private fun PodcastEpisodeRow(
    episode: PodcastMainRepository.Episode,
    imageUrl: String,
    isEven: Boolean,
    onEnsureImage: () -> Unit,
    onClick: () -> Unit,
) {
    val rowBg = if (isEven) Color(0xFFB03232) else Color(0xFFA22A2A)

    LaunchedEffect(episode.fileName) {
        onEnsureImage()
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(rowBg)
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 10.dp)
    ) {
        Text(
            text = formatEpochDateOnly(episode.epochMs) ?: episode.dateRaw.ifBlank { "—" },
            color = Color.White,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.weight(0.22f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.padding(2.dp))
        AsyncImage(
            model = imageUrl.ifBlank { null },
            contentDescription = episode.title,
            modifier = Modifier
                .size(44.dp)
                .align(Alignment.CenterVertically)
        )
        Spacer(Modifier.padding(4.dp))
        Text(
            text = episode.title,
            color = Color.White,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(0.65f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private val PODCAST_DATE_FORMATTER: java.time.format.DateTimeFormatter =
    java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy")

private fun formatEpochDateOnly(epochMs: Long?): String? {
    if (epochMs == null) return null
    return try {
        val dt = java.time.Instant.ofEpochMilli(epochMs)
            .atZone(java.time.ZoneId.systemDefault())
            .toLocalDate()
        dt.format(PODCAST_DATE_FORMATTER)
    } catch (_: Exception) {
        null
    }
}
