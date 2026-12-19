package lradio.app.screens

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import coil.compose.AsyncImage
import lradio.app.R
import lradio.app.ui.AppFooterBar
import lradio.app.ui.rememberScrollMemory
import lradio.app.ui.rememberRememberedScrollState
import kotlinx.coroutines.delay
import kotlin.math.max

@Composable
fun EpisodePlayerScreen(
    model: EpisodePlayerModel,
    controller: MediaController?,
    onBack: () -> Unit,
) {
    val context = LocalContext.current

    var durationMs by remember { mutableLongStateOf(0L) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var sliderPos by remember { mutableFloatStateOf(0f) }
    var isUserSeeking by remember { mutableStateOf(false) }

    var isPlaying by remember { mutableStateOf(false) }
    var isPreparing by remember { mutableStateOf(false) }
    var episodeRequested by remember { mutableStateOf(false) }

    LaunchedEffect(controller, model.episode.fileName) {
        while (true) {
            val c = controller
            if (c != null) {
                val d = c.duration
                durationMs = if (d == C.TIME_UNSET) 0L else max(d, 0L)
                val pos = max(c.currentPosition, 0L)
                positionMs = pos
                if (!isUserSeeking && durationMs > 0) {
                    sliderPos = pos.toFloat() / durationMs.toFloat()
                }
                isPlaying = c.isPlaying
                isPreparing = episodeRequested && (c.playbackState == Player.STATE_BUFFERING || c.playbackState == Player.STATE_IDLE)
            } else {
                durationMs = 0L
                positionMs = 0L
                if (!isUserSeeking) sliderPos = 0f
                isPlaying = false
                isPreparing = false
            }
            delay(250)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberRememberedScrollState(rememberScrollMemory("page.episodeplayer")))
            .padding(start = 16.dp, end = 16.dp, top = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Back (top)
        Text(
            text = "← Back",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onBack() }
        )

        // Cover + loader overlay
        Box(modifier = Modifier.fillMaxWidth()) {
            val coverModel: Any = if (model.showCoverUrl.isNotBlank()) model.showCoverUrl else R.drawable.lugaradio_white

            AsyncImage(
                model = coverModel,
                contentDescription = model.episode.title,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
            )

            if (isPreparing) {
                CircularProgressIndicator(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(46.dp)
                )
            }
        }

        // Centered title (without .mp3)
        Text(
            text = model.episode.title,
            style = MaterialTheme.typography.headlineSmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )

        // Play + Download side-by-side
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Button(
                onClick = {
                    controller?.let { c ->
                        if (c.isPlaying) {
                            c.pause()
                        } else {
                            // Switch from radio to episode only when user presses Play
                            episodeRequested = true

                            val mediaItem = MediaItem.Builder()
                                .setUri(model.episode.url())
                                .setMediaMetadata(
                                    MediaMetadata.Builder()
                                        .setTitle(model.episode.title)
                                        .setArtworkUri(Uri.parse(model.showCoverUrl))
                                        .setIsBrowsable(false)
                                        .setIsPlayable(true)
                                        .build()
                                )
                                .build()

                            c.setMediaItem(mediaItem)
                            c.prepare()
                            c.play()
                        }
                    }
                },
                enabled = controller != null,
                modifier = Modifier.weight(1f)
            ) {
                Text(if (isPlaying) "Pause" else "Play")
            }

            Button(
                onClick = { enqueueDownload(context, model.episode.url(), model.episode.fileName) },
                modifier = Modifier.weight(1f)
            ) {
                Text("Download")
            }
        }

        // Seek
        Slider(
            value = sliderPos,
            onValueChange = { v ->
                isUserSeeking = true
                sliderPos = v
            },
            onValueChangeFinished = {
                val c = controller
                val dur = durationMs
                if (c != null && dur > 0) {
                    val seekTo = (dur.toFloat() * sliderPos).toLong()
                    c.seekTo(seekTo)
                }
                isUserSeeking = false
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = controller != null && durationMs > 0
        )

        Text(
            text = "${formatMs(positionMs)} / ${formatMs(durationMs)}",
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center
        )

        // Fill the remaining height so the footer stays at the bottom of short pages.
        Spacer(Modifier.weight(1f))
        // Copyright strip at the bottom of the page.
        AppFooterBar()
    }
}

private fun enqueueDownload(context: Context, url: String, fileName: String) {
    try {
        val req = DownloadManager.Request(Uri.parse(url)).apply {
            setTitle(fileName)
            setDescription("LRadio mix download")
            setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
            setAllowedOverRoaming(true)
            setAllowedOverMetered(true)
        }
        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        dm.enqueue(req)
    } catch (_: Exception) {
        // ignore
    }
}

private fun formatMs(ms: Long): String {
    if (ms <= 0) return "0:00"
    val totalSec = ms / 1000
    val m = totalSec / 60
    val s = totalSec % 60
    return "${m}:${s.toString().padStart(2, '0')}"
}
