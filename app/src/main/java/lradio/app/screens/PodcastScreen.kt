package lradio.app.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import lradio.app.R
import lradio.app.network.AirBaseShowRepository
import lradio.app.network.PodcastMainRepository
import lradio.app.ui.AppFooterBar
import lradio.app.ui.LazyFooterGap
import lradio.app.ui.nightVeil
import java.util.Locale

/**
 * Podcast (mixes) list, styled like the Top 40 page: rounded rows with the show cover thumbnail,
 * the rank badge, the title and the "MIXSHOW · likes" meta row. No upload date column on the rows
 * (the date lives on the mix page itself).
 */
@Composable
fun PodcastScreen(
    onEpisodeSelected: (EpisodePlayerModel) -> Unit,
) {
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val covers = remember { androidx.compose.runtime.mutableStateMapOf<String, String>() }

    var loading by remember { mutableStateOf(true) }
    var episodes by remember { mutableStateOf<List<PodcastMainRepository.Episode>>(emptyList()) }

    LaunchedEffect(Unit) {
        loading = true
        val all = PodcastMainRepository.loadAllCached(force = true)
        // Site parity: mixes whose file was removed stay in main.txt for the likes total but are
        // not listed here (no archive counter on the page).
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
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF5A1200))
            // Site .night-veil: day/night darkening on top of this page's own background.
            .nightVeil()
    ) {
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFFB03232).copy(alpha = 0.25f))
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Text(
                    text = "Podcast:",
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    style = MaterialTheme.typography.titleSmall
                )
            }
        }

        if (loading) {
            item {
                Text(
                    text = "Loading…",
                    color = Color.White,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                )
            }
        } else {
            itemsIndexed(
                items = episodes,
                key = { _, it -> it.fileName }
            ) { index, ep ->
                PodcastEpisodeRow(
                    episode = ep,
                    index = index + 1,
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
    index: Int,
    imageUrl: String,
    isEven: Boolean,
    onEnsureImage: () -> Unit,
    onClick: () -> Unit,
) {
    // Same row palette as the Top 40 page.
    val baseRowBg = if (isEven) Color(0xFFB03232) else Color(0xFFA22A2A)
    val accentYellow = Color(0xFFFFC107)

    LaunchedEffect(episode.fileName) {
        onEnsureImage()
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(baseRowBg.copy(alpha = 0.45f), shape = RoundedCornerShape(16.dp))
                .clickable { onClick() }
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Thumbnail with the rank badge (like the Top 40 rows)
            val thumbShape = RoundedCornerShape(12.dp)
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(thumbShape)
                    .background(Color(0x22000000), thumbShape)
            ) {
                AsyncImage(
                    model = imageUrl.ifBlank { null },
                    contentDescription = null,
                    modifier = Modifier.matchParentSize(),
                    contentScale = ContentScale.Crop,
                    placeholder = painterResource(id = R.drawable.lugaradio_white),
                    error = painterResource(id = R.drawable.lugaradio_white)
                )
                Text(
                    text = String.format(Locale.US, "%02d", index),
                    color = accentYellow,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(2.dp)
                        .background(Color(0x66000000), RoundedCornerShape(4.dp))
                        .padding(horizontal = 4.dp, vertical = 1.dp),
                    maxLines = 1,
                    overflow = TextOverflow.Clip
                )
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = episode.title,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = Color.White
                )
                Spacer(Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.Filled.GraphicEq,
                        contentDescription = "Style",
                        tint = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "MIXSHOW",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xCCFFFFFF),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Icon(
                        Icons.Filled.Favorite,
                        contentDescription = "Likes",
                        tint = Color(0xCCFFFFFF),
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = episode.likes.toString(),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xCCFFFFFF)
                    )
                }
            }

            Icon(
                imageVector = Icons.Filled.MoreVert,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.85f),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

