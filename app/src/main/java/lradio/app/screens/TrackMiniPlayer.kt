package lradio.app.screens

import android.net.Uri
import android.widget.Toast
import java.util.Locale
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import coil.compose.AsyncImage
import kotlinx.coroutines.delay

/** Compact track player used on the track page (play/pause + seek + waveform background). */
@Composable
fun TrackMiniPlayer(
    controller: MediaController?,
    trackUrl: String,
    artworkUrl: Any?,
    waveformUrl: String?,
    artist: String,
    title: String
) {
    val context = LocalContext.current

    val currentUri = controller
        ?.currentMediaItem
        ?.localConfiguration
        ?.uri
        ?.toString()

    val isActiveTrack = currentUri == trackUrl
    val isPlaying = (controller?.isPlaying == true) && isActiveTrack

    var durationMs by remember { mutableLongStateOf(0L) }
    var positionMs by remember { mutableLongStateOf(0L) }

    DisposableEffect(controller) {
        if (controller == null) return@DisposableEffect onDispose { }
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                durationMs = controller.duration.coerceAtLeast(0L)
            }
        }
        controller.addListener(listener)
        onDispose { controller.removeListener(listener) }
    }

    LaunchedEffect(controller, isActiveTrack) {
        while (true) {
            if (controller != null && isActiveTrack) {
                positionMs = controller.currentPosition.coerceAtLeast(0L)
                val d = controller.duration
                if (d > 0) durationMs = d
            } else {
                positionMs = 0L
                durationMs = 0L
            }
            delay(300)
        }
    }

    fun ensureLoadedAndPlayToggle() {
        val c = controller
        if (c == null) {
            Toast.makeText(context, "Player is unavailable", Toast.LENGTH_SHORT).show()
            return
        }
        if (!isActiveTrack) {
            val mdBuilder = MediaMetadata.Builder()
                .setArtist(artist)
                .setTitle(title)
                .setIsBrowsable(false)
                .setIsPlayable(true)

            val art = artworkUrl?.toString()?.trim().orEmpty()
            if (art.isNotBlank()) {
                runCatching { Uri.parse(art) }.getOrNull()?.let { mdBuilder.setArtworkUri(it) }
            }

            val item = MediaItem.Builder()
                .setUri(Uri.parse(trackUrl))
                .setMediaMetadata(mdBuilder.build())
                .build()

            c.stop()
            c.clearMediaItems()
            c.setMediaItem(item)
            c.prepare()
        }
        if (c.isPlaying) c.pause() else c.play()
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = listOf(artist.trim(), title.trim()).filter { it.isNotBlank() }.joinToString(" - "),
            color = Color.White,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            IconButton(onClick = { ensureLoadedAndPlayToggle() }) {
                Icon(
                    imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = if (isPlaying) "Pause" else "Play",
                    tint = Color.White
                )
            }

            val dur = durationMs.coerceAtLeast(1L)

            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 8.dp)
                    .height(32.dp)
            ) {
                if (!waveformUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = waveformUrl,
                        contentDescription = "Waveform",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.FillWidth,
                        alpha = 0.85f
                    )
                }

                Slider(
                    value = if (isActiveTrack) (positionMs.toFloat() / dur.toFloat()).coerceIn(0f, 1f) else 0f,
                    onValueChange = { frac ->
                        val c = controller
                        if (c != null && isActiveTrack) {
                            val seekTo = (dur * frac).toLong()
                            c.seekTo(seekTo)
                        }
                    },
                    enabled = isActiveTrack,
                    colors = if (!waveformUrl.isNullOrBlank()) {
                        SliderDefaults.colors(
                            activeTrackColor = Color.Transparent,
                            inactiveTrackColor = Color.Transparent
                        )
                    } else {
                        SliderDefaults.colors()
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Text(
                text = if (isActiveTrack) formatTrackMs(positionMs) + " / " + formatTrackMs(durationMs) else "0:00 / 0:00",
                color = Color.White.copy(alpha = 0.9f),
                style = MaterialTheme.typography.labelSmall
            )
        }
    }
}

fun formatTrackMs(ms: Long): String {
    val totalSec = (ms / 1000).coerceAtLeast(0)
    val m = totalSec / 60
    val s = totalSec % 60
    return String.format(Locale.US, "%d:%02d", m, s)
}
