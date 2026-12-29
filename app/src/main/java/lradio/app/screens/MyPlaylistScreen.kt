package lradio.app.screens

import android.content.Context
import android.content.Intent
import android.app.DownloadManager
import android.os.Environment
import android.widget.Toast
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import lradio.app.R
import lradio.app.RadioService
import lradio.app.playlists.PlaylistApi
import lradio.app.playlists.PlaylistStore
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import lradio.app.network.TrackBaseRepository
import lradio.app.network.CoverRepository
import lradio.app.network.AirBaseShowRepository
import coil.compose.AsyncImage
import coil.request.ImageRequest
import androidx.compose.ui.draw.clip
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import kotlinx.coroutines.delay
import kotlin.math.max
import androidx.media3.common.C
import androidx.compose.runtime.mutableLongStateOf
import org.json.JSONArray
import org.json.JSONObject
import lradio.app.network.sendTrackLike
import lradio.app.ui.AppFooterBar
import lradio.app.ui.LazyFooterGap
import androidx.compose.ui.text.style.TextAlign
import android.view.MotionEvent
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.ExperimentalComposeUiApi
import kotlin.math.abs

/**
 * Holds playlist open state + pending autoplay flags.
 * Using a single remembered object avoids Kotlin forward-reference issues with local vars.
 */
private class PlaylistOpenState {
    var openedPlaylistId by mutableStateOf<String?>(null)
    var openedPlaylistName by mutableStateOf("")
    var pendingAutoPlay by mutableStateOf(false)
    var pendingPlayWhenReady by mutableStateOf(false)
}


/**
 * Server-based Playlists screen for logged-in users.
 *
 * v607: grid "covers" + per-playlist edit + playlist details with Now Playing header.
 */
@Composable
fun MyPlaylistScreen(
    controller: MediaController?,
    initialPlaylistId: String? = null,
    autoPlayOnOpen: Boolean = false,
    onRequestConsumed: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // Online/offline state (used to avoid API sync and artwork lookups when offline).
    var isOnline by remember { mutableStateOf(isDeviceOnline(context)) }
    DisposableEffect(Unit) {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        if (cm == null) return@DisposableEffect onDispose { }

        val cb = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                isOnline = true
            }

            override fun onLost(network: Network) {
                isOnline = isDeviceOnline(context)
            }

            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                isOnline = isDeviceOnline(context)
            }
        }

        runCatching {
            cm.registerNetworkCallback(NetworkRequest.Builder().build(), cb)
        }

        onDispose {
            runCatching { cm.unregisterNetworkCallback(cb) }
        }
    }

    val token = remember { PlaylistStore.getToken(context) }
    if (token.isNullOrBlank()) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Text("Playlists are available after Sign In", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Text(
                "Please sign in again to refresh the playlist token.",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    val api = remember { PlaylistApi() }

    var playlists by remember { mutableStateOf<List<PlaylistApi.Playlist>>(emptyList()) }
    var defaultId by remember { mutableStateOf<String?>(null) }

    // current opened playlist (null = grid view)
    // Start from the playlists grid, not from the last selected playlist.

    val tracks = remember { mutableStateListOf<PlaylistApi.PlaylistTrack>() }
    

    val openState = remember { PlaylistOpenState() }
var loadingPlaylists by remember { mutableStateOf(false) }
    var loadingTracks by remember { mutableStateOf(false) }

    // dialogs
    var showCreate by remember { mutableStateOf(false) }
    var createName by remember { mutableStateOf("") }

    var editTarget by remember { mutableStateOf<PlaylistApi.Playlist?>(null) }
    var editName by remember { mutableStateOf("") }
    var confirmDeleteTarget by remember { mutableStateOf<PlaylistApi.Playlist?>(null) }

    fun refreshPlaylists() {
        scope.launch {
            loadingPlaylists = true
            val (list, def) = if (isOnline) {
                api.listPlaylists(token)
            } else {
                val cached = loadCachedPlaylists(context)
                cached.playlists to cached.defaultId
            }

            playlists = list.sortedWith(
                compareBy<PlaylistApi.Playlist> { if (it.isDefault) 0 else 1 }
                    .thenBy { it.name.lowercase() }
            )
            defaultId = def
            if (def != null) PlaylistStore.setDefaultPlaylistId(context, def)

            if (isOnline) {
                // Cache for offline mode.
                saveCachedPlaylists(context, playlists, defaultId)
            }

            // Keep an already opened playlist only if it still exists.
            if (openState.openedPlaylistId != null) {
                val current = openState.openedPlaylistId
                if (current != null && playlists.any { it.id == current }) {
                    openState.openedPlaylistName = playlists.firstOrNull { it.id == current }
                        ?.let { displayPlaylistName(it) } ?: openState.openedPlaylistName
                } else {
                    openState.openedPlaylistId = null
                }
            }
            // Like the website: when My Playlists opens, the default playlist ("Lradio Best")
            // is selected right away; otherwise fall back to the first playlist.
            if (openState.openedPlaylistId == null && playlists.isNotEmpty() && initialPlaylistId.isNullOrBlank()) {
                val auto = playlists.firstOrNull { it.id == defaultId }
                    ?: playlists.firstOrNull { it.isDefault }
                    ?: playlists.first()
                openState.openedPlaylistId = auto.id
                openState.openedPlaylistName = displayPlaylistName(auto)
            }
            loadingPlaylists = false
        }
    }

    fun refreshTracks(forId: String?) {
        val pid = forId ?: defaultId ?: PlaylistStore.getDefaultPlaylistId(context) ?: return
        scope.launch {
            loadingTracks = true
            val list = if (isOnline) {
                api.getPlaylistTracks(token, pid)
            } else {
                loadCachedPlaylistTracks(context, pid)
            }
            tracks.clear()
            tracks.addAll(list)
            openState.openedPlaylistName = playlists.firstOrNull { it.id == pid }?.let { displayPlaylistName(it) }
                ?: openState.openedPlaylistName
            if (isOnline) {
                saveCachedPlaylistTracks(context, pid, list)
            }
            loadingTracks = false
        }
    }

    // Initial load (do NOT auto-open any playlist; start from the grid)
    LaunchedEffect(Unit) { refreshPlaylists() }
    LaunchedEffect(openState.openedPlaylistId) {
        // only refresh tracks if we are in details view (playlist selected)
        if (openState.openedPlaylistId != null) refreshTracks(openState.openedPlaylistId)
    }

    // If we were asked to open a specific playlist (e.g., from the top player bar),
    // switch to its details page and (optionally) start playback.
    var pendingOpenPlaylistId by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(initialPlaylistId) {
        val pid = initialPlaylistId?.trim().orEmpty()
        if (pid.isNotBlank()) {
            // Open details immediately (avoid showing the root grid first)
            openState.openedPlaylistId = pid
            if (openState.openedPlaylistName.isBlank()) openState.openedPlaylistName = "Playlist"
            if (autoPlayOnOpen) {
                // Trigger autoplay even before playlists list is fully loaded.
                // PlaylistDetailsView will start playback once it resolves currentMp3Url.
                openState.pendingAutoPlay = true
                openState.pendingPlayWhenReady = true
            }
            pendingOpenPlaylistId = pid
        } else {
            pendingOpenPlaylistId = null
        }
    }
    LaunchedEffect(playlists, pendingOpenPlaylistId) {
        val pid = pendingOpenPlaylistId?.trim().orEmpty()
        if (pid.isBlank()) return@LaunchedEffect

        val pl = playlists.firstOrNull { it.id == pid }
        if (pl != null) {
            openState.openedPlaylistId = pl.id
            openState.openedPlaylistName = displayPlaylistName(pl)
            if (autoPlayOnOpen) {
                openState.pendingAutoPlay = true
                openState.pendingPlayWhenReady = true
            }
        }
        pendingOpenPlaylistId = null
        onRequestConsumed?.invoke()
    }


    // Refresh when screen becomes visible again (e.g., after adding a track from Home tab).
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, openState.openedPlaylistId) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                isOnline = isDeviceOnline(context)
                refreshPlaylists()
                if (openState.openedPlaylistId != null) refreshTracks(openState.openedPlaylistId)
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    // dialogs: create
    if (showCreate) {
        AlertDialog(
            onDismissRequest = { showCreate = false },
            title = { Text("Create playlist") },
            text = {
                OutlinedTextField(
                    value = createName,
                    onValueChange = { createName = it },
                    label = { Text("Playlist name") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val name = createName.trim()
                    if (name.isBlank()) return@TextButton
                    scope.launch {
                        runCatching { api.createPlaylist(token, name) }
                            .onSuccess { created ->
                                Toast.makeText(context, "Playlist created", Toast.LENGTH_SHORT).show()
                                createName = ""
                                showCreate = false
                                refreshPlaylists()
                                if (created != null) {
                                    openState.openedPlaylistId = created.id
                                    openState.openedPlaylistName = displayPlaylistName(created)
                                    PlaylistStore.setDefaultPlaylistId(context, created.id)
                                }
                            }
                            .onFailure {
                                Toast.makeText(context, "Failed to create playlist", Toast.LENGTH_SHORT).show()
                            }
                    }
                }) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showCreate = false }) { Text("Cancel") } }
        )
    }

    // dialogs: edit (rename / delete)
    val target = editTarget
    if (target != null) {
        AlertDialog(
            onDismissRequest = { editTarget = null },
            title = { Text("Edit playlist") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = editName,
                        onValueChange = { editName = it },
                        label = { Text("Playlist name") },
                        singleLine = true
                    )
                    Text(
                        text = if (target.isDefault) "Main playlist can't be deleted." else "You can rename or delete this playlist.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val name = editName.trim()
                    if (name.isBlank()) return@TextButton
                    if (target.isDefault) {
                        Toast.makeText(context, "Main playlist can't be renamed", Toast.LENGTH_SHORT).show()
                        return@TextButton
                    }
                    scope.launch {
                        runCatching { api.renamePlaylist(token, target.id, name) }
                            .onSuccess { ok ->
                                if (ok) {
                                    Toast.makeText(context, "Playlist renamed", Toast.LENGTH_SHORT).show()
                                    if (openState.openedPlaylistId == target.id) openState.openedPlaylistName = name
                                    editTarget = null
                                    refreshPlaylists()
                                } else {
                                    Toast.makeText(context, "Failed to rename playlist", Toast.LENGTH_SHORT).show()
                                }
                            }
                            .onFailure {
                                Toast.makeText(context, "Failed to rename playlist", Toast.LENGTH_SHORT).show()
                            }
                    }
                }) { Text("Save") }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!target.isDefault) {
                        TextButton(onClick = { confirmDeleteTarget = target; editTarget = null }) {
                            Text("Delete", color = Color(0xFFFF6B6B))
                        }
                    }
                    TextButton(onClick = { editTarget = null }) { Text("Cancel") }
                }
            }
        )
    }

    val delTarget = confirmDeleteTarget
    if (delTarget != null) {
        AlertDialog(
            onDismissRequest = { confirmDeleteTarget = null },
            title = { Text("Delete playlist?") },
            text = { Text("This action cannot be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        // If this playlist has offline-downloaded tracks, delete them from internal storage too.
                        // We do this *before* deleting the playlist on the server so we still can list tracks.
                        val tr = runCatching { api.getPlaylistTracks(token, delTarget.id) }.getOrNull().orEmpty()
                        tr.forEach { t ->
                            runCatching { deleteOfflineTrack(context, t.externalId) }
                        }

                        runCatching { api.deletePlaylist(token, delTarget.id) }
                            .onSuccess {
                                Toast.makeText(context, "Playlist deleted", Toast.LENGTH_SHORT).show()
                                // close details if deleted
                                if (openState.openedPlaylistId == delTarget.id) openState.openedPlaylistId = null
                                confirmDeleteTarget = null
                                refreshPlaylists()
                            }
                            .onFailure {
                                Toast.makeText(context, "Failed to delete playlist", Toast.LENGTH_SHORT).show()
                            }
                    }
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmDeleteTarget = null }) { Text("Cancel") } }
        )
    }

    fun openPlaylist(pl: PlaylistApi.Playlist) {
        openState.openedPlaylistId = pl.id
        openState.openedPlaylistName = displayPlaylistName(pl)
        PlaylistStore.setDefaultPlaylistId(context, pl.id)
    }

    val openedPlaylist = playlists.firstOrNull { it.id == openState.openedPlaylistId }

    // UI — site layout (index.php?page=playlists): "My Playlists" heading with the playlist
    // selector and "+ New" on the right, the selected playlist (default = "Lradio Best") below.
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF8E1414))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "My Playlists",
                color = Color.White,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            PlaylistSelector(
                playlists = playlists,
                selectedId = openState.openedPlaylistId,
                onSelect = { pl -> openPlaylist(pl) }
            )
            Row(
                modifier = Modifier
                    .heightIn(min = 42.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(Color(0xFFF97519))
                    .clickable { showCreate = true }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Filled.Add,
                    contentDescription = "New playlist",
                    tint = Color(0xFF2A100F),
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(3.dp))
                Text(
                    text = "New",
                    color = Color(0xFF2A100F),
                    fontSize = 12.sp,
                    lineHeight = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when {
                openState.openedPlaylistId != null -> PlaylistDetailsView(
                    controller = controller,
                    token = token,
                    api = api,
                    playlists = playlists,
                    openState = openState,
                    playlistId = openState.openedPlaylistId ?: "",
                    playlistName = openState.openedPlaylistName.ifBlank { "Playlist" },
                    loadingTracks = loadingTracks && tracks.isEmpty(),
                    tracks = tracks,
                    isOnline = isOnline,
                    onEdit = if (openedPlaylist != null && !openedPlaylist.isDefault) {
                        {
                            editName = openedPlaylist.name
                            editTarget = openedPlaylist
                        }
                    } else {
                        null
                    },
                    onRefresh = {
                        refreshPlaylists()
                        refreshTracks(openState.openedPlaylistId)
                    }
                )
                loadingPlaylists -> Text(
                    text = "Loading your playlists\u2026",
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 13.sp,
                    modifier = Modifier.padding(16.dp)
                )
                else -> Text(
                    text = "No playlists yet. Create one to start saving mixes.",
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 13.sp,
                    modifier = Modifier.padding(16.dp)
                )
            }
        }
    }
}

/** Site-like playlist selector (#playlist-select): rounded dark box + dropdown menu. */
@Composable
private fun PlaylistSelector(
    playlists: List<PlaylistApi.Playlist>,
    selectedId: String?,
    onSelect: (PlaylistApi.Playlist) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val selected = playlists.firstOrNull { it.id == selectedId }
    val shape = RoundedCornerShape(9.dp)
    Box {
        Row(
            modifier = Modifier
                .heightIn(min = 42.dp)
                .clip(shape)
                .background(Color(0xFF282223))
                .border(1.dp, Color(255, 235, 222, 51), shape)
                .clickable(enabled = playlists.isNotEmpty()) { expanded = true }
                .padding(start = 10.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = selected?.let { displayPlaylistName(it) } ?: "Choose playlist",
                color = Color(0xFFFFF6F1),
                fontSize = 13.sp,
                lineHeight = 16.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            Spacer(Modifier.width(4.dp))
            Icon(
                imageVector = Icons.Filled.ExpandMore,
                contentDescription = "Choose playlist",
                tint = Color(0xFFFFF6F1),
                modifier = Modifier.size(18.dp)
            )
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.background(Color(0xFF282223))
        ) {
            playlists.forEach { pl ->
                val isSel = pl.id == selectedId
                DropdownMenuItem(
                    text = {
                        Text(
                            text = displayPlaylistName(pl),
                            color = if (isSel) Color(0xFFF97519) else Color(0xFFFFF6F1),
                            fontSize = 13.sp,
                            lineHeight = 16.sp,
                            fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    onClick = {
                        expanded = false
                        onSelect(pl)
                    }
                )
            }
        }
    }
}

@Composable
private fun PlaylistDetailsView(
    controller: MediaController?,
    token: String,
    api: PlaylistApi,
    playlists: List<PlaylistApi.Playlist>,
    openState: PlaylistOpenState,
    playlistId: String,
    playlistName: String,
    loadingTracks: Boolean,
    tracks: MutableList<PlaylistApi.PlaylistTrack>,
    isOnline: Boolean,
    onEdit: (() -> Unit)? = null,
    onRefresh: () -> Unit
) {
    val context = LocalContext.current
    val playScope = rememberCoroutineScope()
    var playJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    val isMixShows = playlistName.trim().equals("MixShows", ignoreCase = true)


    // Per-playlist "last played" history + playback UI flags
    var lastPlayedExternalId by remember { mutableStateOf(loadPlaylistLastPlayed(context, playlistId)) }
    var shuffleEnabled by remember { mutableStateOf(loadPlaylistShuffle(context, playlistId)) }
    var repeatEnabled by remember { mutableStateOf(loadPlaylistRepeat(context, playlistId)) }
    // Playback auto-start flag used when navigating Prev/Next while a playlist track is playing.
    // IMPORTANT: after seeking, Media3 can briefly flip isPlaying=false while playWhenReady stays true,
    // so we store the desired play state explicitly.

    // Seekbar state (same logic as EpisodePlayerScreen)
    var durationMs by remember { mutableLongStateOf(0L) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var sliderPos by remember { mutableFloatStateOf(0f) }
    var isUserSeeking by remember { mutableStateOf(false) }

    // Current opened playlist (null = playlists grid view)


    LaunchedEffect(controller) {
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
            } else {
                durationMs = 0L
                positionMs = 0L
                if (!isUserSeeking) sliderPos = 0f
            }
            delay(250)
        }
    }

    // Ensure we always have a valid "current" track when tracks list changes
    LaunchedEffect(tracks) {
        if (tracks.isEmpty()) return@LaunchedEffect
        val currentIdx = lastPlayedExternalId?.let { id -> tracks.indexOfFirst { it.externalId == id } } ?: -1
        if (currentIdx < 0) {
            lastPlayedExternalId = tracks.first().externalId
            savePlaylistLastPlayed(context, playlistId, lastPlayedExternalId)
        }
    }

    fun currentIndex(): Int {
        val id = lastPlayedExternalId
        if (id.isNullOrBlank()) return if (tracks.isNotEmpty()) 0 else -1
        val idx = tracks.indexOfFirst { it.externalId == id }
        return if (idx >= 0) idx else if (tracks.isNotEmpty()) 0 else -1
    }

    fun setCurrentByIndex(idx: Int) {
        if (idx < 0 || idx >= tracks.size) return
        lastPlayedExternalId = tracks[idx].externalId
        savePlaylistLastPlayed(context, playlistId, lastPlayedExternalId)
    }

    fun isDownloadedAt(idx: Int): Boolean {
        val id = tracks.getOrNull(idx)?.externalId?.trim().orEmpty()
        return id.isNotBlank() && loadOfflineTrackUri(context, id) != null
    }

    fun pickNextDownloaded(fromIdx: Int, forward: Boolean): Int? {
        if (tracks.isEmpty()) return null
        val downloadedIdx = tracks.indices.filter { isDownloadedAt(it) }
        if (downloadedIdx.isEmpty()) return null

        // Respect shuffle among available offline items.
        if (shuffleEnabled && downloadedIdx.size > 1) {
            val candidates = downloadedIdx.filter { it != fromIdx }
            return if (candidates.isNotEmpty()) candidates.random() else downloadedIdx.random()
        }

        val step = if (forward) 1 else -1
        var i = fromIdx
        var guard = 0
        while (guard < tracks.size + 1) {
            i += step
            if (i < 0 || i > tracks.lastIndex) {
                if (!repeatEnabled) return downloadedIdx.firstOrNull()
                i = if (forward) 0 else tracks.lastIndex
            }
            if (isDownloadedAt(i)) return i
            guard++
        }
        return downloadedIdx.firstOrNull()
    }

    fun movePrev() {
        if (tracks.isEmpty()) return
        val idx = currentIndex()
        val newIdx = if (!isOnline) {
            pickNextDownloaded(idx, forward = false) ?: idx
        } else {
            when {
                idx <= 0 && repeatEnabled -> tracks.size - 1
                else -> (idx - 1).coerceAtLeast(0)
            }
        }
        setCurrentByIndex(newIdx)
        // Always start playing the newly selected track (even if the user just scrubbed/seeked).
        openState.pendingPlayWhenReady = true
        openState.pendingAutoPlay = true
    }

    fun moveNext() {
        if (tracks.isEmpty()) return
        val idx = currentIndex()
        val newIdx = if (!isOnline) {
            pickNextDownloaded(idx, forward = true) ?: idx
        } else {
            when {
                shuffleEnabled && tracks.size > 1 -> {
                    val candidates = tracks.indices.filter { it != idx }
                    candidates.random()
                }
                idx >= tracks.size - 1 && repeatEnabled -> 0
                else -> (idx + 1).coerceAtMost(tracks.size - 1)
            }
        }
        setCurrentByIndex(newIdx)
        // Always start playing the newly selected track (even if the user just scrubbed/seeked).
        openState.pendingPlayWhenReady = true
        openState.pendingAutoPlay = true
    }

    val currentTrack = tracks.getOrNull(currentIndex())

    val baseRepo = remember(isMixShows) {
        TrackBaseRepository(if (isMixShows) "http://lradio.in/data/main.txt" else "http://lradio.in/data/base.txt")
    }

    // IMPORTANT:
    // These are derived states for the currently opened playlist. They MUST reset when playlistId changes,
    // otherwise autoplay can accidentally fire using stale (previous playlist) mp3/url/title.
    var currentMp3Url by remember(playlistId) { mutableStateOf<String?>(null) }
    var currentArtworkUrl by remember(playlistId) { mutableStateOf<String?>(null) }
    var currentArtworkLocalUri by remember(playlistId) { mutableStateOf<Uri?>(null) }
    var currentWaveLocalUri by remember(playlistId) { mutableStateOf<Uri?>(null) }
    var currentStyle by remember(playlistId) { mutableStateOf<String?>(null) }
    var currentLikes by remember(playlistId) { mutableStateOf<Int?>(null) }
    var currentArtist by remember(playlistId) { mutableStateOf("") }
    var currentTitle by remember(playlistId) { mutableStateOf("") }

    fun splitArtistTitle(full: String): Pair<String, String> {
        val s = full.trim()
        if (s.isBlank()) return "" to ""
        val parts = s.split(" - ", limit = 2)
        return if (parts.size == 2) parts[0].trim() to parts[1].trim() else "" to s
    }

    fun buildMp3Url(style: String, rawTitle: String): String {
    var filename = rawTitle.trim()
    if (filename.isBlank()) filename = "track"
    if (!filename.lowercase().endsWith(".mp3")) filename += ".mp3"

    return if (isMixShows) {
        // MixShows: http://lradio.in/mp3_lradio/main/podcast/<file>.mp3
        val encoded = Uri.encode(filename)
        "http://lradio.in/mp3_lradio/main/podcast/$encoded"
    } else {
        // Regular base styles: http://lradio.in/mp3_lradio/main/base/<style>/<file>.mp3
        val styleSafe = style.trim().ifBlank { "trance" }
        val encoded = Uri.encode(filename)
        "http://lradio.in/mp3_lradio/main/base/$styleSafe/$encoded"
    }
}

    fun buildWaveUrlFromMp3Url(mp3Url: String?): String? {
    return if (isMixShows) {
        // MixShows: http://lradio.in/mp3_lradio/main/podcast/Waves/<file>.png
        val name = currentTrack?.name?.trim().orEmpty()
        if (name.isBlank()) return null
        var filename = name
        if (!filename.lowercase().endsWith(".mp3")) filename += ".mp3"
        val pngName = filename.replace(Regex("\\.mp3$", RegexOption.IGNORE_CASE), ".png")
        val encoded = Uri.encode(pngName)
        "http://lradio.in/mp3_lradio/main/podcast/Waves/$encoded"
    } else {
        val u = mp3Url?.trim().orEmpty()
        if (u.isBlank()) return null
        val last = runCatching { Uri.parse(u).lastPathSegment }.getOrNull()?.trim().orEmpty()
        if (last.isBlank()) return null
        val pngName = last.replace(Regex("\\.mp3$", RegexOption.IGNORE_CASE), ".png")
        val base = u.substringBeforeLast("/", missingDelimiterValue = "").ifBlank { return null }
        "$base/Waves/$pngName"
    }
}


    // Recompute UI + playback metadata when the selected track changes.
    // Key by externalId as well, because different playlist items may share the same filename.
    LaunchedEffect(currentTrack?.externalId, currentTrack?.name) {
        val name = currentTrack?.name?.trim().orEmpty()
        if (name.isBlank()) {
            currentMp3Url = null
            currentArtworkUrl = null
            currentStyle = null
            currentLikes = null
            currentArtist = ""
            currentTitle = ""
            return@LaunchedEffect
        }

        // Reset derived state early to avoid race conditions (e.g., autoplay triggering before artwork is resolved).
        currentMp3Url = null
        currentArtworkUrl = null
        currentArtworkLocalUri = null
        currentWaveLocalUri = null

        val meta = runCatching { baseRepo.getMetaFor(name) }.getOrNull()
        // base.txt sometimes contains names with ".mp3" already. For UI/metadata we strip it,
        // but for the real URL we add the extension back in buildMp3Url().
        val raw0 = meta?.rawTitle?.trim().takeIf { !it.isNullOrBlank() } ?: name
        val raw = if (raw0.lowercase().endsWith(".mp3")) raw0.dropLast(4) else raw0
        val style = meta?.style?.trim().takeIf { !it.isNullOrBlank() }
            ?: currentTrack?.style?.trim().takeIf { !it.isNullOrBlank() }
            ?: if (isMixShows) "mixshow" else "trance"

        currentStyle = if (isMixShows) "mixshow" else style
        currentLikes = meta?.likes ?: (currentTrack?.likes ?: 0)
        val (a, t) = splitArtistTitle(raw)
        currentArtist = a
        currentTitle = t

        // Artwork: when offline, do not attempt remote lookup; rely on disk cache only.
        // Order: site cover database → internet (show artwork + iTunes) → null (placeholder).
        currentArtworkUrl = if (isOnline) {
            runCatching {
                CoverRepository.resolveCached(context, raw, a, t)
            }.getOrNull()
        } else null
        currentArtworkLocalUri = null
        val extId = currentTrack?.externalId?.trim().orEmpty()
        val artUrl = currentArtworkUrl?.trim().orEmpty()
        // Cache key for large cover uses a dedicated suffix so we can upgrade from low-res cache.
        val coverCacheId = if (extId.isNotBlank()) "$extId|cover600" else ""

        if (coverCacheId.isNotBlank()) {
            // If we already have cached artwork, use it immediately (works offline).
            loadCachedArtworkUri(context, coverCacheId)?.let { currentArtworkLocalUri = it }
        }
        if (isOnline && coverCacheId.isNotBlank() && artUrl.isNotBlank()) {
            // Cache artwork on disk so it is available when the app starts offline.
            ensureArtworkCached(context, coverCacheId, artUrl)?.let { currentArtworkLocalUri = it }
        }
        // Set URL last so autoplay doesn't start before artwork/title are ready.
        val mp3Url = buildMp3Url(style, raw)

        // Waveform ("signature") image under seekbar: try to load from disk cache first (works offline).
        val waveCacheId = if (extId.isNotBlank()) "$extId|wave" else ""
        if (waveCacheId.isNotBlank()) {
            loadCachedWaveUri(context, waveCacheId)?.let { currentWaveLocalUri = it }
        }
        if (isOnline && waveCacheId.isNotBlank()) {
            val waveUrl = buildWaveUrlFromMp3Url(mp3Url)
            if (!waveUrl.isNullOrBlank()) {
                ensureWaveCachedIfExists(context, waveCacheId, waveUrl)?.let { currentWaveLocalUri = it }
            }
        }

        currentMp3Url = mp3Url
    }

    val playingMediaId = controller?.currentMediaItem?.mediaId
    val currentExternalId = currentTrack?.externalId?.trim().orEmpty()
    // We compare by mediaId because when playing offline we use file:// uri, not the http url.
    val isActiveTrack = currentExternalId.isNotBlank() && playingMediaId == currentExternalId
    val isPlayingTrack = (controller?.playWhenReady == true) && isActiveTrack

    // Persist playback position per playlist+track, so we can resume later.
    LaunchedEffect(openState.openedPlaylistId, currentExternalId, isActiveTrack) {
        val pid = openState.openedPlaylistId ?: return@LaunchedEffect
        val eid = currentExternalId.trim()
        if (eid.isBlank()) return@LaunchedEffect

        while (true) {
            val c = controller
            if (c != null && isActiveTrack) {
                val pos = max(c.currentPosition, 0L)
                savePlaylistLastPosition(context, pid, eid, pos)
            }
            delay(1500)
        }
    }


    // Auto-advance: when a playlist track finishes, move to the next track and start playing.
    // Media3 can fire STATE_ENDED multiple times (especially around stop/clearMediaItems),
    // so we guard by the last handled mediaId.
    var lastHandledEndedMediaId by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(playingMediaId) {
        // Reset the guard when controller transitions to another item.
        if (playingMediaId != lastHandledEndedMediaId) lastHandledEndedMediaId = null
    }
    DisposableEffect(controller, isActiveTrack) {
        val c = controller
        if (c == null) return@DisposableEffect onDispose { }

        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState != Player.STATE_ENDED) return
                val mid = c.currentMediaItem?.mediaId?.trim().orEmpty()
                if (mid.isBlank()) return
                if (!isActiveTrack) return
                if (lastHandledEndedMediaId == mid) return
                lastHandledEndedMediaId = mid
                // Advance selection and autoplay next.
                moveNext()
            }
        }

        c.addListener(listener)
        onDispose { c.removeListener(listener) }
    }

    // If controller is playing another playlist track (e.g., after seek/next), sync our UI selection to it.
    LaunchedEffect(playingMediaId) {
        val id = playingMediaId?.trim().orEmpty()
        if (id.isNotBlank()) {
            tracks.firstOrNull { it.externalId == id }?.let { _ ->
                if (lastPlayedExternalId != id) {
                    lastPlayedExternalId = id
                    savePlaylistLastPlayed(context, playlistId, id)
                }

            }
        }
    }

    fun loadAndPlayCurrent(forcePlay: Boolean = true) {
        val c = controller
        if (c == null) {
            Toast.makeText(context, "Player is unavailable", Toast.LENGTH_SHORT).show()
            return
        }

        val idx = currentIndex()
        val selected = tracks.getOrNull(idx)
        if (selected == null) {
            Toast.makeText(context, "Track is unavailable", Toast.LENGTH_SHORT).show()
            return
        }

        // Offline mode: do not attempt to play online-only tracks.
        if (!isOnline) {
            val downloaded = tracks.mapIndexedNotNull { i, tr ->
                val ext = tr.externalId.trim()
                val uri = if (ext.isNotBlank()) loadOfflineTrackUri(context, ext) else null
                if (uri != null) Triple(i, tr, uri) else null
            }
            if (downloaded.isEmpty()) {
                Toast.makeText(context, "No downloaded tracks available", Toast.LENGTH_SHORT).show()
                return
            }

            val currentExt = selected.externalId.trim()
            val downloadedIdx = downloaded.indexOfFirst { it.second.externalId.trim() == currentExt }
            val useIdxInDownloaded = if (downloadedIdx >= 0) downloadedIdx else 0
            val chosen = downloaded[useIdxInDownloaded].second
            if (chosen.externalId != selected.externalId) {
                lastPlayedExternalId = chosen.externalId
                savePlaylistLastPlayed(context, playlistId, lastPlayedExternalId)
            }

            playJob?.cancel()
            playJob = playScope.launch {
                
                val downloadedSnapshot = downloaded.toList()
                val items: List<MediaItem> = withContext(Dispatchers.IO) {
                    downloadedSnapshot.map { (_, tr, offlineUri) ->
                        val name = tr.name?.trim().orEmpty()
                        val meta = runCatching { baseRepo.getMetaFor(name) }.getOrNull()
                        val raw0 = meta?.rawTitle?.trim().takeIf { !it.isNullOrBlank() } ?: name
                        val raw = if (raw0.lowercase().endsWith(".mp3")) raw0.dropLast(4) else raw0
                        val (a, t) = splitArtistTitle(raw)

                        // Use cached artwork if present (no network requests here).
                        val cover = loadCachedArtworkUri(context, "${tr.externalId.trim()}|cover600")
                            ?: loadCachedArtworkUri(context, tr.externalId.trim())

                        val mdBuilder = MediaMetadata.Builder()
                            .setArtist(a)
                            .setTitle(t)
                        .setIsBrowsable(false)
                        .setIsPlayable(true)
                        if (cover != null) mdBuilder.setArtworkUri(cover)

                        MediaItem.Builder()
                            .setMediaId(tr.externalId.trim().ifBlank { offlineUri.toString() })
                            .setUri(offlineUri)
                            .setMediaMetadata(mdBuilder.build())
                            .build()
                    }
                }
                val resumePosMs = loadPlaylistLastPosition(context, playlistId, chosen.externalId)
                c.setMediaItems(items, useIdxInDownloaded, resumePosMs)
                c.prepare()
                if (forcePlay) c.play()
            }
            return
        }

        // Build a proper playlist queue for Media3 so notification/lockscreen controls (Next/Prev)
        // work in background and artwork/title are shown per item.
        playJob?.cancel()
            playJob = playScope.launch {
                
            val selLocalArt = currentArtworkLocalUri
            val tracksSnapshot = tracks.toList()
            val items: List<MediaItem> = withContext(Dispatchers.IO) {
                tracksSnapshot.mapIndexed { i, tr ->
                    val name = tr.name?.trim().orEmpty()
                    val meta = runCatching { baseRepo.getMetaFor(name) }.getOrNull()
                    val raw0 = meta?.rawTitle?.trim().takeIf { !it.isNullOrBlank() } ?: name
                    val raw = raw0.replace(Regex("\\.mp3$", RegexOption.IGNORE_CASE), "")
                    val style = meta?.style?.trim().orEmpty()

                    val mp3Url = buildMp3Url(style, raw)
                    val extId = tr.externalId.trim()

                    // Prefer offline file if already downloaded for this track.
                    val offlineUri = if (extId.isNotBlank()) loadOfflineTrackUri(context, extId) else null
                    val playUri = offlineUri ?: Uri.parse(mp3Url)

                    val (a, t) = splitArtistTitle(raw)

                    val mdBuilder = MediaMetadata.Builder()
                        .setArtist(a)
                        .setTitle(t)
                        .setIsBrowsable(false)
                        .setIsPlayable(true)

                    // Prefer cached (local) artwork for the currently selected track so it works offline and updates instantly.
                    val isSelected = i == idx
                    if (isSelected && selLocalArt != null) {
                        mdBuilder.setArtworkUri(selLocalArt)
                    } else {
                        val artUrl = runCatching {
                            // Site cover database → internet (show artwork + iTunes) → null.
                            CoverRepository.resolveCached(context, name, a, t)
                        }.getOrNull()?.trim().orEmpty()

                        if (artUrl.isNotBlank()) {
                            runCatching { Uri.parse(artUrl) }.getOrNull()?.let { mdBuilder.setArtworkUri(it) }
                        }
                    }

                    MediaItem.Builder()
                        .setMediaId(extId.ifBlank { playUri.toString() })
                        .setUri(playUri)
                        .setMediaMetadata(mdBuilder.build())
                        .build()
                }
            }

            // Apply on main thread
            val resumePosMs = loadPlaylistLastPosition(context, playlistId, selected.externalId)
            c.setMediaItems(items, idx, resumePosMs)
            c.prepare()
            if (forcePlay) c.play()

            // Keep the top marquee (and service) in sync immediately for playlist tracks.
        // MainActivity will also pick this up via onMediaItemTransition.
        val display = listOf(currentArtist.trim(), currentTitle.trim())
            .filter { it.isNotBlank() }
            .joinToString(" - ")
        if (display.isNotBlank()) {
            context.sendBroadcast(Intent(RadioService.ACTION_UPDATE_TRACK).setPackage(context.packageName).apply {
                putExtra(RadioService.EXTRA_TRACK_TITLE, display)
            })
        }
        }
    }

    fun togglePlayPauseCurrent() {
        val c = controller
        if (c == null) {
            Toast.makeText(context, "Player is unavailable", Toast.LENGTH_SHORT).show()
            return
        }
        if (!isActiveTrack) {
            loadAndPlayCurrent(forcePlay = true)
            return
        }
        if (c.isPlaying) c.pause() else c.play()
    }

    LaunchedEffect(currentMp3Url, openState.pendingAutoPlay, openState.pendingPlayWhenReady) {
        if (openState.pendingAutoPlay && currentMp3Url != null) {
            val playNow = openState.pendingPlayWhenReady
            openState.pendingAutoPlay = false
            openState.pendingPlayWhenReady = false
            loadAndPlayCurrent(forcePlay = playNow)
        }
    }

    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var menuTrackId by remember { mutableStateOf<String?>(null) }
    var moveTrack by remember { mutableStateOf<PlaylistApi.PlaylistTrack?>(null) }
    var confirmRemoveTrack by remember { mutableStateOf<PlaylistApi.PlaylistTrack?>(null) }
    var showDownloadedOnly by remember { mutableStateOf(false) }
    var offlineRefreshTick by remember { mutableLongStateOf(0L) }

    fun displayTrackName(raw: String?): String {
        val s = raw?.trim().orEmpty()
        return if (s.lowercase().endsWith(".mp3")) s.dropLast(4) else s
    }

    suspend fun startOfflineDownload(track: PlaylistApi.PlaylistTrack) {
        val name = track.name?.trim().orEmpty()
        if (name.isBlank()) {
            Toast.makeText(context, "Track is unavailable", Toast.LENGTH_SHORT).show()
            return
        }
        val meta = runCatching { baseRepo.getMetaFor(name) }.getOrNull()
        val rawTitle = meta?.rawTitle?.trim().takeIf { !it.isNullOrBlank() } ?: name
        val style = meta?.style?.trim().takeIf { !it.isNullOrBlank() }
            ?: track.style?.trim().takeIf { !it.isNullOrBlank() }
            ?: if (isMixShows) "mixshow" else "trance"
        val url = buildMp3Url(style, rawTitle)
        val uri = enqueueOfflineDownload(context, track.externalId, url)
        if (uri != null) {
            Toast.makeText(context, "Downloading for offline...", Toast.LENGTH_SHORT).show()
            offlineRefreshTick = offlineRefreshTick + 1
        } else {
            Toast.makeText(context, "Failed to start download", Toast.LENGTH_SHORT).show()
        }
    }

    suspend fun persistOrder() {
        runCatching { api.reorder(token, playlistId, tracks.map { it.externalId }) }
            .onFailure { Toast.makeText(context, "Failed to save order", Toast.LENGTH_SHORT).show() }
    }

    // Move track between playlists: add to target, then remove from current
    suspend fun moveTrackTo(track: PlaylistApi.PlaylistTrack, targetPlaylistId: String) {
        val okAdd = runCatching { api.addTrack(token, targetPlaylistId, externalId = track.externalId) }.getOrDefault(false)
        if (!okAdd) {
            Toast.makeText(context, "Failed to move track", Toast.LENGTH_SHORT).show()
            return
        }
        runCatching { api.removeTrack(token, playlistId, track.externalId) }.getOrNull()
        tracks.removeAll { it.externalId == track.externalId }
        if (lastPlayedExternalId == track.externalId) {
            lastPlayedExternalId = tracks.firstOrNull()?.externalId
            savePlaylistLastPlayed(context, playlistId, lastPlayedExternalId)
        }
    }

    // --- dialogs ---
    confirmRemoveTrack?.let { tr ->
        AlertDialog(
            onDismissRequest = { confirmRemoveTrack = null },
            title = { Text("Remove track") },
            text = { Text("Remove '${displayTrackName(tr.name)}' from this playlist?") },
            confirmButton = {
                TextButton(onClick = {
                    confirmRemoveTrack = null
                    scope.launch {
                        val ok = runCatching { api.removeTrack(token, playlistId, tr.externalId) }.getOrDefault(false)
                        if (ok) {
                            // If the track was saved for offline listening, delete it from device too.
                            deleteOfflineTrack(context, tr.externalId)
                            tracks.removeAll { it.externalId == tr.externalId }
                            if (lastPlayedExternalId == tr.externalId) {
                                lastPlayedExternalId = tracks.firstOrNull()?.externalId
                                savePlaylistLastPlayed(context, playlistId, lastPlayedExternalId)
                            }
                        } else {
                            Toast.makeText(context, "Failed to remove track", Toast.LENGTH_SHORT).show()
                        }
                    }
                }) { Text("Remove") }
            },
            dismissButton = { TextButton(onClick = { confirmRemoveTrack = null }) { Text("Cancel") } }
        )
    }

    moveTrack?.let { tr ->
        val targets = playlists.filter { it.id != playlistId }
        AlertDialog(
            onDismissRequest = { moveTrack = null },
            title = { Text("Move to playlist") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (targets.isEmpty()) {
                        Text("No other playlists")
                    } else {
                        targets.forEach { pl ->
                            TextButton(onClick = {
                                moveTrack = null
                                scope.launch { moveTrackTo(tr, pl.id) }
                            }) {
                                Text(pl.name)
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { moveTrack = null }) { Text("Close") } }
        )
    }

    LazyColumn(
        state = listState,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        // No global padding: make this screen align like Main/Tracks played.
        // We apply per-item padding instead.
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            val headerBg = Color(0xFF8E1A1A)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(headerBg)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = playlistName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = Color.White
                )
                if (onEdit != null) {
                    IconButton(onClick = onEdit, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Filled.Edit, contentDescription = "Edit playlist", modifier = Modifier.size(16.dp), tint = Color.White)
                    }
                }
                IconButton(onClick = onRefresh, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Refresh", modifier = Modifier.size(18.dp), tint = Color.White)
                }
            }
        }

        // "Current" track header for this playlist
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0x11000000))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(264.dp)
                                .clip(RoundedCornerShape(22.dp))
                                .background(Color(0x22000000), RoundedCornerShape(22.dp))
                        ) {
	                            // Cover rendering rules (fix "stretched logo" flicker):
	                            // - Always draw the default player cover FIRST (centered, not stretched).
	                            // - If we have a cached/local cover OR a remote URL -> draw the real cover on top.
	                            // - Do not use Coil placeholder/error (it can briefly show a stretched logo and cause 2-3 swaps).
	                            // - Do not use controllerArtworkUri here (it may briefly point to a generic logo artwork).
	                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
	                            	val coverModel: Any? = currentArtworkLocalUri
	                            		?: (currentArtworkUrl?.takeIf { it.isNotBlank() })

	                            	var coverLoadFailed by remember(coverModel) { mutableStateOf(false) }

	                            	if (coverModel == null || coverLoadFailed) {
	                            		Image(
								painter = painterResource(id = R.drawable.lugaradio_white),
								contentDescription = "Default cover",
								// This cover is designed for the full area; keep it filling the box.
								contentScale = ContentScale.Crop,
								modifier = Modifier.fillMaxSize()
							)
	                            	}

	                            	if (coverModel != null && !coverLoadFailed) {
	                            		AsyncImage(
	                            			model = ImageRequest.Builder(context)
	                            				.data(coverModel)
	                            				.crossfade(true)
	                            				.build(),
	                            			contentDescription = "Track cover",
	                            			contentScale = ContentScale.Crop,
	                            			modifier = Modifier.fillMaxSize(),
	                            			onError = { coverLoadFailed = true }
	                            		)
	                            	}
	                            }
                        }
                    }


                    Text(
                        text = if (currentArtist.isNotBlank() || currentTitle.isNotBlank()) "${currentArtist.trim()} - ${currentTitle.trim()}".trim(' ', '-') else (currentTrack?.name ?: if (loadingTracks) "Loading..." else "No track selected"),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = styleToIcon(currentStyle),
                            contentDescription = "Style",
                            tint = Color.White
                        )
                        Text(
                            text = (currentStyle ?: "").ifBlank { "" },
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        IconButton(
    modifier = Modifier.size(28.dp),
    onClick = {
        val nameForServer = currentTrack?.name?.trim().orEmpty()
        if (nameForServer.isBlank()) return@IconButton
        val throttleKey = currentTrack?.externalId?.trim().orEmpty().ifBlank { nameForServer }
        val now = System.currentTimeMillis()
        val last = getLastLikeTsMs(context, throttleKey)
        if (now - last < 3 * 60 * 1000) {
            Toast.makeText(context, "You can like this track once every 3 minutes", Toast.LENGTH_SHORT).show()
            return@IconButton
        }
        scope.launch {
            val res = sendTrackLike(nameForServer, delta = 1)
            withContext(Dispatchers.Main) {
                if (res.ok) {
                    currentLikes = res.newLikes ?: ((currentLikes ?: 0) + 1)
                    setLastLikeTsMs(context, throttleKey, now)
                    Toast.makeText(context, "Liked", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, mapLikeErrorToEnglish(res.errorDesc), Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
) {
    Icon(
        imageVector = Icons.Filled.Favorite,
        contentDescription = "Likes",
        tint = Color.White,
        modifier = Modifier.size(16.dp)
    )
}
Text(
    text = "${currentLikes ?: 0}",
    color = Color.White,
    fontWeight = FontWeight.Medium,
    fontSize = 12.sp
)

Text(
    text = "${formatMsLocal(positionMs)} / ${formatMsLocal(durationMs)}",
    color = Color.White.copy(alpha = 0.85f),
    fontSize = 12.sp,
    textAlign = TextAlign.End
)

Spacer(Modifier.weight(1f))
                    }

// Seek bar (waveform as background if available)
if (isMixShows && currentWaveLocalUri != null) {
    ZoomablePlaylistMixSignatureSeekBar(
        signatureModel = currentWaveLocalUri,
        progress = sliderPos,
        durationMs = durationMs,
        enabled = true,
        onSeek = { v ->
            isUserSeeking = true
            sliderPos = v.coerceIn(0f, 1f)
            val c = controller
            val dur = durationMs
            if (c != null && dur > 0) {
                c.seekTo((dur.toFloat() * sliderPos).toLong())
            }
        },
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp)
    )
    LaunchedEffect(isUserSeeking) {
        if (isUserSeeking) isUserSeeking = false
    }
} else {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp)
            .height(44.dp)
    ) {
        currentWaveLocalUri?.let { waveUri ->
            AsyncImage(
                model = waveUri,
                contentDescription = "Waveform",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.FillWidth,
                alpha = 0.85f
            )
        }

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
            colors = if (currentWaveLocalUri != null) {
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
}

Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        
                        IconButton(onClick = { movePrev() }) {
                            Icon(Icons.Filled.SkipPrevious, contentDescription = "Previous", tint = Color.White)
                        }
                        IconButton(onClick = { togglePlayPauseCurrent() }) {
                            Icon(
                                imageVector = if (isPlayingTrack) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = if (isPlayingTrack) "Pause" else "Play",
                                tint = Color.White
                            )
                        }
                        IconButton(onClick = { moveNext() }) {
                            Icon(Icons.Filled.SkipNext, contentDescription = "Next", tint = Color.White)
                        }
IconButton(onClick = {
                            repeatEnabled = !repeatEnabled
                            savePlaylistRepeat(context, playlistId, repeatEnabled)
                        }) {
                            Icon(
                                Icons.Filled.Repeat,
                                contentDescription = "Repeat",
                                tint = if (repeatEnabled) Color.White else Color.White.copy(alpha = 0.45f)
                            )
                        }
                        IconButton(onClick = {
                            shuffleEnabled = !shuffleEnabled
                            savePlaylistShuffle(context, playlistId, shuffleEnabled)
                        }) {
                            Icon(
                                Icons.Filled.Shuffle,
                                contentDescription = "Shuffle",
                                tint = if (shuffleEnabled) Color.White else Color.White.copy(alpha = 0.45f)
                            )
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Tracks",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White
                )

                // Toggle: show only downloaded tracks (useful for offline mode)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Filled.Download,
                        contentDescription = null,
                        tint = if (showDownloadedOnly) Color(0xFF7CFF7C) else Color.White.copy(alpha = 0.8f),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (showDownloadedOnly) "Downloaded" else "All",
                        color = Color.White.copy(alpha = 0.9f),
                        fontSize = 12.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { showDownloadedOnly = !showDownloadedOnly }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }

        if (loadingTracks) {
            item { Text("Loading...", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }

        if (tracks.isEmpty() && !loadingTracks) {
            item { Text("This playlist is empty.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }

        val tracksToShow = if (showDownloadedOnly) {
            tracks.filter { tr -> loadOfflineTrackUri(context, tr.externalId.trim()) != null }
        } else tracks

        itemsIndexed(
            items = tracksToShow,
            key = { _, t -> t.externalId }
        ) { index, t ->
            val isDownloaded = remember(t.externalId, offlineRefreshTick) { loadOfflineTrackUri(context, t.externalId.trim()) != null }
            val selected = t.externalId == lastPlayedExternalId
            val rowBg = when {
                // Swap the visuals: active (selected/playing) track is RED (transparent),
                // inactive tracks are DARK (transparent).
                selected -> Color(0xFFB03232).copy(alpha = 0.50f)
                (index % 2 == 0) -> Color(0x22000000)
                else -> Color(0x33000000)
            }

            val rowBgFinal = if (!isOnline && !isDownloaded) {
                // Offline + not downloaded: slightly gray background to indicate unavailable track.
                Color(0xFF5A5A5A).copy(alpha = 0.55f)
            } else rowBg
            val displayName = displayTrackName(t.name)

            // Artwork (same logic as "Tracks played" on Main). Cached on disk for offline.
            // For MixShows rows we always use the show cover, not the waveform/signature image.
            val (rowArtist, rowTitle) = splitArtistTitle(displayName)
            val thumbCacheId = remember(t.externalId, isMixShows) {
                if (isMixShows) "${t.externalId}|mixshowcover" else t.externalId
            }
            val cachedThumb = remember(thumbCacheId, offlineRefreshTick) { loadCachedArtworkUri(context, thumbCacheId) }
            var thumbLocalUri by remember(thumbCacheId) { mutableStateOf<Uri?>(cachedThumb) }
            var thumbRemoteUrl by remember(thumbCacheId) { mutableStateOf<String?>(null) }

            LaunchedEffect(thumbCacheId, displayName, isOnline, isMixShows) {
                if (!isOnline) return@LaunchedEffect
                if (thumbLocalUri == null && thumbRemoteUrl == null) {
                    val found = if (isMixShows) {
                        // MixShows: the site show cover first, then the cover database / iTunes.
                        AirBaseShowRepository.findShowArtworkUrlByTrackTitle(displayName)
                            ?: CoverRepository.resolveCached(context, displayName, rowArtist, rowTitle)
                    } else {
                        // Site cover database → internet (show artwork + iTunes) → null (placeholder).
                        CoverRepository.resolveCached(context, displayName, rowArtist, rowTitle)
                    }
                    thumbRemoteUrl = found
                    if (!found.isNullOrBlank()) {
                        thumbLocalUri = ensureArtworkCached(context, thumbCacheId, found)
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(rowBgFinal, shape = RoundedCornerShape(16.dp))
                        // Single tap toggles the action "dropdown" under the full row (like Main → Tracks played).
                        .clickable { menuTrackId = if (menuTrackId == t.externalId) null else t.externalId }
                        // Long press + drag reorders (swap-style, can move from 1st to 10th by dragging)
                        .pointerInput(t.externalId) {
                            val thresholdPx = 56.dp.toPx()
                            var acc = 0f
                            detectDragGesturesAfterLongPress(
                                onDragEnd = {
                                    acc = 0f
                                    scope.launch { persistOrder() }
                                },
                                onDragCancel = { acc = 0f },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    acc += dragAmount.y
                                    val currentIdx = tracks.indexOfFirst { it.externalId == t.externalId }
                                    if (currentIdx == -1) return@detectDragGesturesAfterLongPress

                                    if (acc > thresholdPx && currentIdx < tracks.lastIndex) {
                                        val tmp = tracks[currentIdx]
                                        tracks[currentIdx] = tracks[currentIdx + 1]
                                        tracks[currentIdx + 1] = tmp
                                        acc -= thresholdPx
                                    } else if (acc < -thresholdPx && currentIdx > 0) {
                                        val tmp = tracks[currentIdx]
                                        tracks[currentIdx] = tracks[currentIdx - 1]
                                        tracks[currentIdx - 1] = tmp
                                        acc += thresholdPx
                                    }
                                }
                            )
                        }
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                // Thumbnail (same size/look as in Main -> Tracks played list)
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(thumbLocalUri ?: (thumbRemoteUrl ?: ""))
                        .crossfade(true)
                        .build(),
                    contentDescription = null,
                    // IMPORTANT: mini covers must not be "zoomed" / center-cropped.
                    // Some artworks are not square; Crop makes them look enlarged and shows only the center.
                    // FillBounds makes the cover occupy the whole thumbnail area without center-cropping.
                    // NOTE: This may slightly stretch non-square covers, but keeps them fully visible and sized correctly.
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0x22000000), RoundedCornerShape(12.dp)),
                    placeholder = painterResource(id = R.drawable.mainlogo_m),
                    error = painterResource(id = R.drawable.mainlogo_m)
                )

                Spacer(Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = displayName.ifBlank { "Unknown track" },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        color = Color.White
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            styleToIcon(t.style),
                            contentDescription = "Style",
                            tint = Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = (t.style ?: "").ifBlank { "" },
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
                            text = "${t.likes ?: 0}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xCCFFFFFF)
                        )
                    }
                }

                // Small hint icon (menu is opened by tapping the whole row)
                Icon(
                    imageVector = Icons.Filled.MoreVert,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(20.dp)
                )
            }

                AnimatedVisibility(visible = menuTrackId == t.externalId) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp)
                            .background(Color(0xFF8E2424), RoundedCornerShape(14.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ActionIconWithLabel(
                            icon = Icons.Filled.PlayArrow,
                            label = "Play",
                            onClick = {
                                menuTrackId = null
                                if (!isOnline && !isDownloaded) {
                                    Toast.makeText(context, "Track is not downloaded", Toast.LENGTH_SHORT).show()
                                } else {
                                    setCurrentByIndex(tracks.indexOfFirst { it.externalId == t.externalId })
                                    openState.pendingAutoPlay = true
                                }
                            }
                        )
                        if (!isMixShows) {
                            ActionIconWithLabel(
                                icon = Icons.AutoMirrored.Filled.DriveFileMove,
                                label = "Move",
                                onClick = {
                                    menuTrackId = null
                                    moveTrack = t
                                }
                            )
                        }
                        ActionIconWithLabel(
                            icon = Icons.Filled.Delete,
                            label = "Remove",
                            onClick = {
                                menuTrackId = null
                                confirmRemoveTrack = t
                            }
                        )
                        ActionIconWithLabel(
                            icon = Icons.Filled.Download,
                            label = "Offline",
                            tint = if (isDownloaded) Color(0xFF7CFF7C) else Color.White,
                            onClick = {
                                menuTrackId = null
                                if (!isOnline) {
                                    Toast.makeText(context, "No internet connection", Toast.LENGTH_SHORT).show()
                                } else {
                                    scope.launch { startOfflineDownload(t) }
                                }
                            }
                        )
                    }
                }
            }
                }

                // Copyright strip at the bottom of the page (visible only when scrolled to the end).
                item { LazyFooterGap(listState) }
                item { AppFooterBar() }
            }
        }


@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun ZoomablePlaylistMixSignatureSeekBar(
    signatureModel: Any?,
    progress: Float,
    durationMs: Long,
    enabled: Boolean,
    onSeek: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    var zoom by remember { mutableStateOf(1f) }
    var widthPx by remember { mutableStateOf(1f) }
    var dragProgress by remember { mutableStateOf(progress.coerceIn(0f, 1f)) }
    var lastSingleX by remember { mutableStateOf(0f) }
    var lastSpan by remember { mutableStateOf(0f) }

    LaunchedEffect(progress) {
        dragProgress = progress.coerceIn(0f, 1f)
    }

    fun viewportStartFraction(currentZoom: Float, centerFraction: Float): Float {
        if (currentZoom <= 1f) return 0f
        val visibleFraction = 1f / currentZoom
        return (centerFraction - visibleFraction / 2f).coerceIn(0f, 1f - visibleFraction)
    }

    fun offsetForProgress(currentZoom: Float, centerFraction: Float): Float {
        if (currentZoom <= 1f) return 0f
        val startFraction = viewportStartFraction(currentZoom, centerFraction)
        return -(startFraction * currentZoom * widthPx)
    }

    val effectiveProgress = dragProgress.coerceIn(0f, 1f)
    val safeZoom = zoom.coerceAtLeast(1f)
    val offsetX = offsetForProgress(safeZoom, effectiveProgress)
    val viewportFractionStart = viewportStartFraction(safeZoom, effectiveProgress)
    val viewportFractionEnd = if (safeZoom > 1f) {
        (viewportFractionStart + 1f / safeZoom).coerceIn(0f, 1f)
    } else {
        1f
    }
    val blockStartMs = (durationMs.coerceAtLeast(0L) * viewportFractionStart).toLong()
    val blockEndMs = (durationMs.coerceAtLeast(0L) * viewportFractionEnd).toLong()

    Column(modifier = modifier) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0x22000000))
                .onSizeChanged { widthPx = it.width.toFloat().coerceAtLeast(1f) }
                .pointerInteropFilter { event ->
                    if (!enabled) return@pointerInteropFilter false
                    when (event.actionMasked) {
                        MotionEvent.ACTION_DOWN -> {
                            lastSingleX = event.x
                            lastSpan = 0f
                            if (zoom <= 1f) {
                                dragProgress = (event.x / widthPx).coerceIn(0f, 1f)
                                onSeek(dragProgress)
                            }
                            true
                        }
                        MotionEvent.ACTION_POINTER_DOWN -> {
                            if (event.pointerCount >= 2) {
                                lastSpan = abs(event.getX(1) - event.getX(0))
                            }
                            true
                        }
                        MotionEvent.ACTION_MOVE -> {
                            if (event.pointerCount >= 2) {
                                val span = abs(event.getX(1) - event.getX(0))
                                if (lastSpan > 0f && span > 0f) {
                                    val factor = span / lastSpan
                                    if (factor.isFinite() && factor > 0f) {
                                        zoom = (zoom * factor).coerceIn(1f, 5f)
                                    }
                                }
                                lastSpan = span
                            } else if (event.pointerCount == 1) {
                                val x = event.x
                                if (zoom <= 1f) {
                                    dragProgress = (x / widthPx).coerceIn(0f, 1f)
                                } else {
                                    val deltaFraction = (x - lastSingleX) / (widthPx * zoom.coerceAtLeast(1f))
                                    dragProgress = (dragProgress - deltaFraction).coerceIn(0f, 1f)
                                }
                                lastSingleX = x
                                onSeek(dragProgress)
                            }
                            true
                        }
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                            lastSpan = 0f
                            true
                        }
                        MotionEvent.ACTION_POINTER_UP -> {
                            if (event.pointerCount - 1 < 2) {
                                lastSpan = 0f
                                val remainingIndex = if (event.actionIndex == 0) 1 else 0
                                if (remainingIndex in 0 until event.pointerCount) {
                                    lastSingleX = event.getX(remainingIndex)
                                }
                            }
                            true
                        }
                        else -> false
                    }
                }
        ) {
            AsyncImage(
                model = signatureModel,
                contentDescription = null,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = zoom
                        scaleY = 1.9f
                        transformOrigin = TransformOrigin(0f, 0.5f)
                        translationX = offsetX
                    },
                contentScale = ContentScale.FillBounds,
                alpha = if (enabled) 0.95f else 0.7f
            )

            Canvas(modifier = Modifier.fillMaxSize()) {
                val progressX = if (zoom > 1f) size.width / 2f else size.width * effectiveProgress
                drawRect(
                    color = Color.Black.copy(alpha = 0.22f),
                    topLeft = Offset(progressX, 0f),
                    size = androidx.compose.ui.geometry.Size((size.width - progressX).coerceAtLeast(0f), size.height)
                )
                drawRect(
                    color = Color.White.copy(alpha = 0.22f),
                    size = androidx.compose.ui.geometry.Size(progressX.coerceIn(0f, size.width), size.height)
                )
                drawLine(
                    color = Color.White,
                    start = Offset(progressX, 0f),
                    end = Offset(progressX, size.height),
                    strokeWidth = 3.dp.toPx()
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = formatMsLocal(blockStartMs),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.75f)
            )
            Text(
                text = formatMsLocal(blockEndMs),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.75f)
            )
        }
    }
}

private fun formatMsLocal(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

private const val PLAYLIST_LIKE_PREFS = "playlist_like_cache"

private fun playlistLikePrefs(context: Context) =
    context.getSharedPreferences(PLAYLIST_LIKE_PREFS, Context.MODE_PRIVATE)

private fun getLastLikeTsMs(context: Context, trackKey: String): Long {
    if (trackKey.isBlank()) return 0L
    return playlistLikePrefs(context).getLong("like_ts_$trackKey", 0L)
}

private fun setLastLikeTsMs(context: Context, trackKey: String, tsMs: Long) {
    if (trackKey.isBlank()) return
    playlistLikePrefs(context).edit().putLong("like_ts_$trackKey", tsMs).apply()
}

private fun mapLikeErrorToEnglish(raw: String?): String {
    val s = raw?.trim().orEmpty()
    if (s.isBlank()) return "Like failed"

    val lower = s.lowercase()
    return when {
        ("трек" in lower && "не найден" in lower) -> "Track not found"
        ("track" in lower && "not found" in lower) -> "Track not found"
        ("timeout" in lower) -> "Network timeout"
        (lower.startsWith("http")) -> "Request failed"
        else -> s
    }
}

/** Display-only name of the default playlist (the server keeps storing it as "default"). */
private const val DEFAULT_PLAYLIST_DISPLAY_NAME = "Lradio Best"

private fun displayPlaylistName(p: PlaylistApi.Playlist): String {
    val n = p.name.trim()
    return if (p.isDefault || n.equals("default", ignoreCase = true)) DEFAULT_PLAYLIST_DISPLAY_NAME else n
}

private fun styleToIcon(style: String?): androidx.compose.ui.graphics.vector.ImageVector {
    return when (style?.trim()?.lowercase()) {
        "trance" -> Icons.Filled.GraphicEq
        "house" -> Icons.Filled.Home
        "chill" -> Icons.Filled.AcUnit
        "re" -> Icons.Filled.MusicNote
        else -> Icons.Filled.MusicNote
    }
}

@Composable
private fun ActionIconWithLabel(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color = Color.White,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clickable(onClick = onClick).padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Icon(icon, contentDescription = label, tint = tint)
        Text(
            text = label,
            color = Color.White.copy(alpha = 0.9f),
            fontSize = 11.sp,
            maxLines = 1
        )
    }
}

private const val PLAYLIST_UI_PREF = "lradio_playlists_ui"
private const val KEY_LAST_PLAYED_PREFIX = "last_played_"
private const val KEY_SHUFFLE_PREFIX = "shuffle_"
private const val KEY_REPEAT_PREFIX = "repeat_"
private const val KEY_LAST_POS_PREFIX = "last_pos_"

private fun loadPlaylistLastPlayed(context: Context, playlistId: String): String? {
    if (playlistId.isBlank()) return null
    return context.getSharedPreferences(PLAYLIST_UI_PREF, Context.MODE_PRIVATE)
        .getString(KEY_LAST_PLAYED_PREFIX + playlistId, null)
}

private fun savePlaylistLastPlayed(context: Context, playlistId: String, externalId: String?) {
    if (playlistId.isBlank()) return
    context.getSharedPreferences(PLAYLIST_UI_PREF, Context.MODE_PRIVATE).edit()
        .putString(KEY_LAST_PLAYED_PREFIX + playlistId, externalId)
        .apply()
}

private fun loadPlaylistShuffle(context: Context, playlistId: String): Boolean {
    if (playlistId.isBlank()) return false
    return context.getSharedPreferences(PLAYLIST_UI_PREF, Context.MODE_PRIVATE)
        .getBoolean(KEY_SHUFFLE_PREFIX + playlistId, false)
}

private fun savePlaylistShuffle(context: Context, playlistId: String, enabled: Boolean) {
    if (playlistId.isBlank()) return
    context.getSharedPreferences(PLAYLIST_UI_PREF, Context.MODE_PRIVATE).edit()
        .putBoolean(KEY_SHUFFLE_PREFIX + playlistId, enabled)
        .apply()
}

private fun loadPlaylistRepeat(context: Context, playlistId: String): Boolean {
    if (playlistId.isBlank()) return false
    return context.getSharedPreferences(PLAYLIST_UI_PREF, Context.MODE_PRIVATE)
        .getBoolean(KEY_REPEAT_PREFIX + playlistId, false)
}

private fun savePlaylistRepeat(context: Context, playlistId: String, enabled: Boolean) {
    if (playlistId.isBlank()) return
    context.getSharedPreferences(PLAYLIST_UI_PREF, Context.MODE_PRIVATE).edit()
        .putBoolean(KEY_REPEAT_PREFIX + playlistId, enabled)
        .apply()
}


private fun posKey(playlistId: String, externalId: String): String {
    // Keep it stable & safe for SharedPreferences keys
    val pid = playlistId.trim()
    val eid = externalId.trim()
    return KEY_LAST_POS_PREFIX + pid + "__" + eid
}

private fun loadPlaylistLastPosition(context: Context, playlistId: String, externalId: String): Long {
    if (playlistId.isBlank() || externalId.isBlank()) return 0L
    return context.getSharedPreferences(PLAYLIST_UI_PREF, Context.MODE_PRIVATE)
        .getLong(posKey(playlistId, externalId), 0L)
}

private fun savePlaylistLastPosition(context: Context, playlistId: String, externalId: String, positionMs: Long) {
    if (playlistId.isBlank() || externalId.isBlank()) return
    val pos = positionMs.coerceAtLeast(0L)
    context.getSharedPreferences(PLAYLIST_UI_PREF, Context.MODE_PRIVATE).edit()
        .putLong(posKey(playlistId, externalId), pos)
        .apply()
}


// ---- Offline track cache (DownloadManager) ----
private const val OFFLINE_PREF = "lradio_offline_tracks"

private fun loadOfflineTrackUri(context: Context, externalId: String): Uri? {
    if (externalId.isBlank()) return null
    val s = context.getSharedPreferences(OFFLINE_PREF, Context.MODE_PRIVATE)
        .getString(externalId, null)
        ?.trim()
        .orEmpty()
    if (s.isBlank()) return null
    val uri = runCatching { Uri.parse(s) }.getOrNull() ?: return null
    // Best-effort existence check for file:// and content:// URIs
    return try {
        when (uri.scheme) {
            "file" -> if (File(uri.path ?: "").exists()) uri else null
            else -> uri
        }
    } catch (_: Throwable) {
        null
    }
}

private fun saveOfflineTrackUri(context: Context, externalId: String, uri: Uri) {
    if (externalId.isBlank()) return
    context.getSharedPreferences(OFFLINE_PREF, Context.MODE_PRIVATE).edit()
        .putString(externalId, uri.toString())
        .apply()
}

private fun deleteOfflineTrack(context: Context, externalId: String) {
    if (externalId.isBlank()) return
    // Remove mapping
    val prefs = context.getSharedPreferences(OFFLINE_PREF, Context.MODE_PRIVATE)
    val uriStr = prefs.getString(externalId, null)
    prefs.edit().remove(externalId).apply()

    // Delete referenced file if it is file://
    runCatching {
        val uri = uriStr?.let { Uri.parse(it) }
        if (uri?.scheme == "file") {
            val p = uri.path
            if (!p.isNullOrBlank()) File(p).delete()
        }
    }

    // Also delete by known file names (legacy + current)
    val dir = context.getExternalFilesDir(Environment.DIRECTORY_MUSIC)
    if (dir != null) {
        runCatching { File(dir, "lradio_${externalId}.mp3").delete() }
        runCatching { File(dir, "lradio_${artKey(externalId)}.mp3").delete() }
    }
}


private fun enqueueOfflineDownload(context: Context, externalId: String, url: String): Uri? {
    if (externalId.isBlank() || url.isBlank()) return null

    val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager ?: return null
    val request = DownloadManager.Request(Uri.parse(url))
        .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
        .setAllowedOverMetered(true)
        .setAllowedOverRoaming(true)

    // Save into app-scoped external Music directory
    val fileName = "lradio_${artKey(externalId)}.mp3"
    request.setDestinationInExternalFilesDir(context, Environment.DIRECTORY_MUSIC, fileName)

    runCatching { dm.enqueue(request) }.getOrNull() ?: return null
    // We can’t know final content:// URI right away, but we can reference the file path that we set.
    val f = File(context.getExternalFilesDir(Environment.DIRECTORY_MUSIC), fileName)
    val uri = Uri.fromFile(f)
    saveOfflineTrackUri(context, externalId, uri)
    return uri
}

// ---- Artwork disk cache (simple jpg/png download to filesDir) ----
private const val ART_CACHE_DIR = "artwork_cache"

private fun artKey(externalId: String): String {
    // externalId may contain '/' or other characters that are not safe for file names.
    // Use a stable hash to avoid collisions and path issues.
    return runCatching {
        val md = MessageDigest.getInstance("MD5")
        val bytes = md.digest(externalId.toByteArray(Charsets.UTF_8))
        bytes.joinToString("") { b -> "%02x".format(b) }
    }.getOrElse {
        externalId.hashCode().toString()
    }
}

private fun artFileFor(context: Context, externalId: String): File {
    val dir = File(context.filesDir, ART_CACHE_DIR)
    if (!dir.exists()) dir.mkdirs()
    return File(dir, "${artKey(externalId)}.img")
}

private fun loadCachedArtworkUri(context: Context, externalId: String): Uri? {
    val f = artFileFor(context, externalId)
    return if (f.exists() && f.length() > 0) Uri.fromFile(f) else null
}

private suspend fun ensureArtworkCached(context: Context, externalId: String, artUrl: String): Uri? {
    val f = artFileFor(context, externalId)
    if (f.exists() && f.length() > 0) return Uri.fromFile(f)
    return withContext(Dispatchers.IO) {
        runCatching {
        val url = URL(artUrl)
        val conn = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 8000
            readTimeout = 8000
            instanceFollowRedirects = true
        }
        conn.inputStream.use { input ->
            f.outputStream().use { out ->
                input.copyTo(out)
            }
        }
        Uri.fromFile(f)
        }.getOrNull()
    }
}

// ---- Waveform ("signature") disk cache (png download to filesDir; cached for offline use) ----
private const val WAVE_CACHE_DIR = "wave_cache"

private fun waveFileFor(context: Context, cacheId: String): File {
    val dir = File(context.filesDir, WAVE_CACHE_DIR)
    if (!dir.exists()) dir.mkdirs()
    return File(dir, "${artKey(cacheId)}.png")
}

private fun loadCachedWaveUri(context: Context, cacheId: String): Uri? {
    if (cacheId.isBlank()) return null
    val f = waveFileFor(context, cacheId)
    return if (f.exists() && f.length() > 0) Uri.fromFile(f) else null
}

private suspend fun ensureWaveCachedIfExists(context: Context, cacheId: String, waveUrl: String): Uri? {
    if (cacheId.isBlank() || waveUrl.isBlank()) return null
    val f = waveFileFor(context, cacheId)
    if (f.exists() && f.length() > 0) return Uri.fromFile(f)
    return withContext(Dispatchers.IO) {
        runCatching {
            val url = URL(waveUrl)
            val conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 8000
                readTimeout = 8000
                instanceFollowRedirects = true
                requestMethod = "GET"
            }
            val code = runCatching { conn.responseCode }.getOrDefault(-1)
            if (code != HttpURLConnection.HTTP_OK) return@runCatching null
            conn.inputStream.use { input ->
                f.outputStream().use { out ->
                    input.copyTo(out)
                }
            }
            if (f.length() <= 0) {
                runCatching { f.delete() }
                return@runCatching null
            }
            Uri.fromFile(f)
        }.getOrNull()
    }
}


// ---- Playlists offline cache (SharedPreferences JSON) ----
private const val PLAYLIST_CACHE_PREF = "lradio_playlists_cache"
private const val KEY_PLAYLISTS_JSON = "playlists_json"
private const val KEY_DEFAULT_ID_CACHE = "default_id"
private const val KEY_TRACKS_PREFIX = "tracks_"

private data class CachedPlaylists(
    val playlists: List<PlaylistApi.Playlist>,
    val defaultId: String?
)

private fun saveCachedPlaylists(context: Context, playlists: List<PlaylistApi.Playlist>, defaultId: String?) {
    val arr = JSONArray()
    playlists.forEach { p ->
        arr.put(
            JSONObject()
                .put("id", p.id)
                .put("name", p.name)
                .put("is_default", p.isDefault)
                .put("updated_at", p.updatedAtSec)
        )
    }
    context.getSharedPreferences(PLAYLIST_CACHE_PREF, Context.MODE_PRIVATE).edit()
        .putString(KEY_PLAYLISTS_JSON, arr.toString())
        .putString(KEY_DEFAULT_ID_CACHE, defaultId)
        .apply()
}

private fun loadCachedPlaylists(context: Context): CachedPlaylists {
    val sp = context.getSharedPreferences(PLAYLIST_CACHE_PREF, Context.MODE_PRIVATE)
    val json = sp.getString(KEY_PLAYLISTS_JSON, null).orEmpty()
    val def = sp.getString(KEY_DEFAULT_ID_CACHE, null)
    if (json.isBlank()) return CachedPlaylists(emptyList(), def)
    return try {
        val arr = JSONArray(json)
        val list = buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id", "").trim()
                if (id.isBlank()) continue
                add(
                    PlaylistApi.Playlist(
                        id = id,
                        name = o.optString("name", ""),
                        isDefault = o.optBoolean("is_default", false),
                        updatedAtSec = o.optLong("updated_at", 0L)
                    )
                )
            }
        }
        CachedPlaylists(list, def)
    } catch (_: Throwable) {
        CachedPlaylists(emptyList(), def)
    }
}

private fun saveCachedPlaylistTracks(context: Context, playlistId: String, tracks: List<PlaylistApi.PlaylistTrack>) {
    if (playlistId.isBlank()) return
    val arr = JSONArray()
    tracks.forEach { t ->
        arr.put(
            JSONObject()
                .put("external_id", t.externalId)
                .put("position", t.position)
                .put("name", t.name ?: "")
                .put("likes", t.likes ?: 0)
                .put("style", t.style ?: "")
        )
    }
    context.getSharedPreferences(PLAYLIST_CACHE_PREF, Context.MODE_PRIVATE).edit()
        .putString(KEY_TRACKS_PREFIX + playlistId, arr.toString())
        .apply()
}

private fun loadCachedPlaylistTracks(context: Context, playlistId: String): List<PlaylistApi.PlaylistTrack> {
    if (playlistId.isBlank()) return emptyList()
    val sp = context.getSharedPreferences(PLAYLIST_CACHE_PREF, Context.MODE_PRIVATE)
    val json = sp.getString(KEY_TRACKS_PREFIX + playlistId, null).orEmpty()
    if (json.isBlank()) return emptyList()
    return try {
        val arr = JSONArray(json)
        buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val ext = o.optString("external_id", "").trim()
                if (ext.isBlank()) continue
                add(
                    PlaylistApi.PlaylistTrack(
                        externalId = ext,
                        position = o.optInt("position", i + 1),
                        name = o.optString("name", "").ifBlank { null },
                        likes = if (o.has("likes")) o.optInt("likes") else null,
                        style = o.optString("style", "").ifBlank { null }
                    )
                )
            }
        }.sortedBy { it.position }
    } catch (_: Throwable) {
        emptyList()
    }
}

private fun isDeviceOnline(context: Context): Boolean {
    return try {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    } catch (_: Throwable) {
        false
    }
}
