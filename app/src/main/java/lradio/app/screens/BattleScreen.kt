package lradio.app.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.session.MediaController
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import lradio.app.R
import lradio.app.network.BattleInfo
import lradio.app.network.BattleRepository
import lradio.app.network.BattleTrack
import lradio.app.network.NominationTrack
import lradio.app.network.TrackCatalogRepository
import lradio.app.playlists.PlaylistStore
import lradio.app.ui.SiteCard
import lradio.app.ui.SiteSectionHeading
import lradio.app.util.ShareUtils

/** Track Battle (site 7.12): daily A/B battle, voting, results, history, track nominations. */
@Composable
fun BattleScreen(
    controller: MediaController?,
    onBack: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var battle by remember { mutableStateOf<BattleInfo?>(null) }
    var yesterday by remember { mutableStateOf<BattleInfo?>(null) }
    var csrf by remember { mutableStateOf("") }
    var voting by remember { mutableStateOf(false) }
    var nowSec by remember { mutableStateOf(System.currentTimeMillis() / 1000L) }
    var mediaA by remember { mutableStateOf<BattleRepository.TrackMedia?>(null) }
    var mediaB by remember { mutableStateOf<BattleRepository.TrackMedia?>(null) }

    // Countdown ticker (site polls the battle and refreshes the countdown every 30 s as well).
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            nowSec = System.currentTimeMillis() / 1000L
        }
    }

    // Real covers + audio URLs come from the site's track page (battle API returns only a placeholder).
    LaunchedEffect(battle?.battleId) {
        val bb = battle ?: return@LaunchedEffect
        mediaA = runCatching { BattleRepository.trackMedia(context, bb.trackA.displayName) }.getOrNull()
        mediaB = runCatching { BattleRepository.trackMedia(context, bb.trackB.displayName) }.getOrNull()
    }

    var history by remember { mutableStateOf<List<BattleInfo>>(emptyList()) }
    var historyPage by remember { mutableStateOf(1) }
    var historyHasMore by remember { mutableStateOf(false) }
    var historyLoading by remember { mutableStateOf(false) }

    var nomQuery by remember { mutableStateOf("") }
    var nomResults by remember { mutableStateOf<List<NominationTrack>>(emptyList()) }
    var nomCsrf by remember { mutableStateOf("") }
    var nomLoading by remember { mutableStateOf(false) }
    var nomError by remember { mutableStateOf<String?>(null) }
    var nominatingId by remember { mutableStateOf<String?>(null) }

    fun loadCurrent() {
        scope.launch {
            loading = battle == null
            error = null
            val res = runCatching {
                BattleRepository.current(context, PlaylistStore.getToken(context))
            }.getOrNull()
            if (res == null) {
                error = "Failed to load battle"
                loading = false
                return@launch
            }
            battle = res.battle
            csrf = res.csrfToken
            if (res.error != null && res.battle == null) error = res.error
            loading = false
            val b = res.battle
            if (b != null) {
                val details = runCatching {
                    BattleRepository.battleById(context, b.battleId, PlaylistStore.getToken(context))
                }.getOrNull()
                if (details?.yesterday != null) yesterday = details.yesterday
            }
        }
    }

    fun loadHistory(reset: Boolean) {
        if (historyLoading) return
        historyLoading = true
        val pageToLoad = if (reset) 1 else historyPage + 1
        scope.launch {
            val res = runCatching {
                BattleRepository.history(context, pageToLoad, PlaylistStore.getToken(context))
            }.getOrNull()
            historyLoading = false
            if (res != null) {
                history = if (reset) res.items else (history + res.items).distinctBy { it.battleId }
                historyPage = res.page
                historyHasMore = res.hasMore
            }
        }
    }

    fun doVote(choice: String) {
        val b = battle ?: return
        if (voting) return
        voting = true
        scope.launch {
            val res = runCatching {
                BattleRepository.vote(context, b.battleId, choice, csrf, PlaylistStore.getToken(context))
            }.getOrNull()
            voting = false
            if (res == null) {
                Toast.makeText(context, "Vote failed", Toast.LENGTH_SHORT).show()
                return@launch
            }
            if (res.ok) {
                res.battle?.let { battle = it }
                Toast.makeText(context, "Vote counted", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, res.error ?: "Vote failed", Toast.LENGTH_SHORT).show()
                loadCurrent()
            }
        }
    }

    fun doNominationSearch(q: String) {
        if (nomLoading) return
        nomLoading = true
        nomError = null
        scope.launch {
            val res = runCatching {
                BattleRepository.searchNominations(context, q, emptyList(), PlaylistStore.getToken(context))
            }.getOrNull()
            nomLoading = false
            if (res == null) {
                nomError = "Search failed"
                return@launch
            }
            nomResults = res.results
            nomCsrf = res.csrfToken
            if (res.error != null) nomError = res.error
        }
    }

    fun doNominate(t: NominationTrack) {
        if (nominatingId != null) return
        nominatingId = t.id
        scope.launch {
            val res = runCatching {
                BattleRepository.nominate(context, t.id, nomCsrf, PlaylistStore.getToken(context))
            }.getOrNull()
            nominatingId = null
            if (res?.ok == true) {
                Toast.makeText(context, "Track submitted for the next battle", Toast.LENGTH_SHORT).show()
                nomResults = nomResults.filter { it.id != t.id }
            } else {
                Toast.makeText(context, res?.error ?: "Nomination failed", Toast.LENGTH_SHORT).show()
            }
        }
    }

    LaunchedEffect(Unit) {
        loadCurrent()
        loadHistory(reset = true)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                brush = Brush.linearGradient(
                    listOf(
                        Color(0xFFA51A1A),
                        Color(0xFF841616),
                        Color(0xFF5B1010),
                        Color(0xFF3B0B0B)
                    )
                )
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onBack() }
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back",
                tint = Color.White
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "Track Battle",
                color = Color.White,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
        }

        val b = battle
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 24.dp)
        ) {
            if (loading && b == null) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Loading battle\u2026", color = Color.White)
                    }
                }
            } else if (b == null) {
                item {
                    Text(
                        text = error ?: "No active battle today",
                        color = Color.White,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(vertical = 16.dp)
                    )
                }
            } else {
                item {
                    // Site battle page card (battleCardMarkup(false)): heading + countdown/status,
                    // big TRACK A / VS / TRACK B cards with real covers and playback, results + feedback.
                    SiteCard(modifier = Modifier.fillMaxWidth()) {
                        val countdown = battleCountdownText(b, nowSec)
                        SiteSectionHeading(
                            eyebrow = "TRACK BATTLE",
                            title = b.title.ifBlank { "Track Battle of the Day" },
                            trailing = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    if (countdown.isNotBlank()) {
                                        Text(
                                            text = countdown,
                                            color = Color(0xFFC0B4B1),
                                            fontSize = 11.sp,
                                            lineHeight = 14.sp,
                                            maxLines = 1
                                        )
                                    }
                                    BattleStatusChip(b.status)
                                }
                            }
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Top
                            ) {
                                BattleTrackBigCard(
                                    label = "TRACK A",
                                    track = b.trackA,
                                    coverUrl = mediaA?.coverUrl,
                                    audioUrl = mediaA?.audioUrl,
                                    controller = controller,
                                    leading = battleLeadingLabel(b, "a"),
                                    voted = b.votedTrack.equals("a", ignoreCase = true),
                                    canVote = b.canVote && !voting,
                                    voting = voting,
                                    isLeading = b.hasVotes && b.leader.equals("a", ignoreCase = true),
                                    isSelected = b.userVoted && b.votedTrack.equals("a", ignoreCase = true),
                                    onVote = { doVote("a") },
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "VS",
                                    color = Color(0xFFFFAD68),
                                    fontSize = 11.sp,
                                    lineHeight = 13.sp,
                                    fontWeight = FontWeight.Black,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 70.dp)
                                )
                                BattleTrackBigCard(
                                    label = "TRACK B",
                                    track = b.trackB,
                                    coverUrl = mediaB?.coverUrl,
                                    audioUrl = mediaB?.audioUrl,
                                    controller = controller,
                                    leading = battleLeadingLabel(b, "b"),
                                    voted = b.votedTrack.equals("b", ignoreCase = true),
                                    canVote = b.canVote && !voting,
                                    voting = voting,
                                    isLeading = b.hasVotes && b.leader.equals("b", ignoreCase = true),
                                    isSelected = b.userVoted && b.votedTrack.equals("b", ignoreCase = true),
                                    onVote = { doVote("b") },
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Spacer(Modifier.height(14.dp))
                            val pA = if (b.hasVotes) b.percentA.coerceIn(0, 100) else 50
                            val pB = if (b.hasVotes) b.percentB.coerceIn(0, 100) else 50
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "$pA%",
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    lineHeight = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                                Text(
                                    text = "$pB%",
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    lineHeight = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                            Spacer(Modifier.height(5.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(99.dp))
                                    .background(Color.White.copy(alpha = 0.12f))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .weight(pA.coerceAtLeast(1).toFloat())
                                        .fillMaxHeight()
                                        .background(Color(0xFFF97519))
                                )
                                Box(
                                    modifier = Modifier
                                        .weight(pB.coerceAtLeast(1).toFloat())
                                        .fillMaxHeight()
                                        .background(Color(0xFF9D0101))
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = when {
                                    b.userVoted -> "Thanks for voting!"
                                    b.canVote -> "Vote for your favourite track"
                                    else -> "Voting is closed"
                                },
                                color = if (b.userVoted) Color(0xFFA7E6AC) else Color.White.copy(alpha = 0.85f),
                                fontSize = 11.sp,
                                lineHeight = 14.sp,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
                val y = yesterday
                if (y != null) {
                    item {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Yesterday's winner",
                            color = Color.White,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                        HistoryRow(y)
                    }
                }
            }

            if (history.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = "Battle history",
                        color = Color.White,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                }
                items(history, key = { it.battleId }) { h ->
                    HistoryRow(h)
                }
                if (historyHasMore) {
                    item {
                        TextButton(onClick = { loadHistory(false) }, enabled = !historyLoading) {
                            Text(
                                text = if (historyLoading) "Loading\u2026" else "Load more",
                                color = Color(0xFFFFC107)
                            )
                        }
                    }
                }
            }

            item {
                Spacer(Modifier.height(18.dp))
                Text(
                    text = "Suggest a track for the next battle",
                    color = Color.White,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = nomQuery,
                        onValueChange = { nomQuery = it },
                        singleLine = true,
                        placeholder = { Text("Artist or track name") },
                        textStyle = TextStyle(color = Color.White, fontSize = 13.sp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            cursorColor = Color.White,
                            focusedBorderColor = Color(0xFFFFC107),
                            unfocusedBorderColor = Color.White.copy(alpha = 0.5f),
                            focusedPlaceholderColor = Color.White.copy(alpha = 0.6f),
                            unfocusedPlaceholderColor = Color.White.copy(alpha = 0.6f)
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = { doNominationSearch(nomQuery) },
                        enabled = !nomLoading,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFC107))
                    ) {
                        Text(if (nomLoading) "\u2026" else "Search", color = Color.Black)
                    }
                }
                val err = nomError
                if (!err.isNullOrBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(err, color = Color(0xFFFFCDD2), fontSize = 12.sp)
                }
                nomResults.forEach { t ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = listOf(t.artist, t.title).filter { it.isNotBlank() }.joinToString(" - "),
                                color = Color.White,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (t.genre.isNotBlank()) {
                                Text(t.genre, color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp)
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = { doNominate(t) },
                            enabled = nominatingId == null,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFC107))
                        ) {
                            Text(if (nominatingId == t.id) "\u2026" else "Nominate", color = Color.Black)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

private fun battleStatusLabel(status: String): String = when (status.lowercase()) {
    "active" -> "Voting open"
    "completed" -> "Finished"
    "upcoming" -> "Starting soon"
    else -> status.ifBlank { "Battle" }
}

@Composable
private fun BattleCard(
    controller: MediaController?,
    track: BattleTrack,
    percent: Int,
    votedForThis: Boolean,
    canVote: Boolean,
    voting: Boolean,
    showResults: Boolean,
    onVote: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0x33B03232), RoundedCornerShape(10.dp))
            .padding(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .clip(RoundedCornerShape(10.dp))
            ) {
                AsyncImage(
                    model = track.cover.takeIf { it.isNotBlank() },
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    placeholder = painterResource(id = R.drawable.lugaradio_white),
                    error = painterResource(id = R.drawable.lugaradio_white),
                    modifier = Modifier.matchParentSize()
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                if (track.genre.isNotBlank()) {
                    Text(
                        text = track.genre.uppercase(),
                        color = Color(0xFFFFC107),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Text(
                    text = track.title.ifBlank { track.artist },
                    color = Color.White,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (track.artist.isNotBlank()) {
                    Text(
                        text = track.artist,
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 12.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (votedForThis) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = "Your vote",
                    tint = Color(0xFF4CAF50)
                )
            }
        }

        if (track.displayName.isNotBlank()) {
            val url = remember(track.displayName, track.genre) {
                TrackCatalogRepository.buildUrl(track.displayName, track.genre)
            }
            TrackMiniPlayer(
                controller = controller,
                trackUrl = url,
                artworkUrl = track.cover,
                waveformUrl = null,
                artist = track.artist,
                title = track.title
            )
        }

        if (showResults) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = "$percent%",
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(3.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color.White.copy(alpha = 0.2f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth((percent / 100f).coerceIn(0f, 1f))
                        .background(Color(0xFFFFC107))
                )
            }
        }

        if (canVote) {
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = onVote,
                enabled = !voting,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFC107)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Vote for this track", color = Color.Black)
            }
        }
    }
}

/**
 * Site battle-page contestant card (.battle-track in .battle-page): big square cover,
 * TRACK A/B label, title, artist, leading label, mini player (resolved audio) and Vote button.
 */
@Composable
private fun BattleTrackBigCard(
    label: String,
    track: BattleTrack,
    coverUrl: String?,
    audioUrl: String?,
    controller: MediaController?,
    leading: String,
    voted: Boolean,
    canVote: Boolean,
    voting: Boolean,
    isLeading: Boolean,
    isSelected: Boolean,
    onVote: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(10.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(if (isSelected) Color(249, 117, 25, 31) else Color.White.copy(alpha = 0.035f))
            .border(
                1.dp,
                if (isLeading || isSelected) Color(249, 117, 25, 128) else Color.Transparent,
                shape
            )
            .padding(8.dp)
    ) {
        AsyncImage(
            model = (coverUrl ?: track.cover).takeIf { it.isNotBlank() },
            contentDescription = track.displayName,
            contentScale = ContentScale.Crop,
            placeholder = painterResource(id = R.drawable.lugaradio_white),
            error = painterResource(id = R.drawable.lugaradio_white),
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(9.dp))
                .background(Color(0xFF242424))
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = label,
            color = Color(0xFFFFAB5D),
            fontSize = 8.sp,
            lineHeight = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp,
            maxLines = 1
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = track.title.ifBlank { "Unknown track" },
            color = Color(0xFFFFF6F1),
            fontSize = 12.sp,
            lineHeight = 15.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = track.artist.ifBlank { "Unknown artist" },
            color = Color(0xFFC0B4B1),
            fontSize = 10.sp,
            lineHeight = 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (track.genre.isNotBlank()) {
            Text(
                text = track.genre.uppercase(),
                color = Color(0xFFFFAB5D),
                fontSize = 8.sp,
                lineHeight = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp,
                maxLines = 1
            )
        }
        if (leading.isNotBlank()) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = leading,
                color = Color(0xFFFFB66F),
                fontSize = 9.sp,
                lineHeight = 11.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
        Spacer(Modifier.height(6.dp))
        val url = audioUrl?.takeIf { it.isNotBlank() }
            ?: remember(track.displayName, track.genre) {
                TrackCatalogRepository.buildUrl(track.displayName, track.genre)
            }
        if (url.isNotBlank()) {
            TrackMiniPlayer(
                controller = controller,
                trackUrl = url,
                artworkUrl = coverUrl ?: track.cover,
                waveformUrl = null,
                artist = track.artist,
                title = track.title
            )
        }
        Spacer(Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 34.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(if (voted) Color(249, 117, 25, 60) else Color(157, 1, 1, 133))
                .border(1.dp, Color(249, 117, 25, 128), RoundedCornerShape(7.dp))
                .clickable(enabled = canVote && !voting) { onVote() }
                .padding(horizontal = 10.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (voted) "Voted" else "Vote",
                color = if ((canVote && !voting) || voted) Color.White else Color.White.copy(alpha = 0.5f),
                fontSize = 11.sp,
                lineHeight = 13.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun HistoryRow(b: BattleInfo) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .background(Color(0x22B03232), RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Text(
            text = b.date.ifBlank { b.battleId },
            color = Color.White.copy(alpha = 0.75f),
            fontSize = 11.sp
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = "${b.trackA.displayName}  ${b.percentA}%  \u2014  ${b.percentB}%  ${b.trackB.displayName}",
            color = Color.White,
            fontSize = 12.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        val leaderText = when (b.leader) {
            "a" -> "Winner: ${b.trackA.displayName}"
            "b" -> "Winner: ${b.trackB.displayName}"
            "draw" -> "Result: draw"
            else -> "No votes"
        }
        Text(
            text = leaderText,
            color = Color(0xFFFFC107),
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}


