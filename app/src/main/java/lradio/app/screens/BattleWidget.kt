package lradio.app.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import lradio.app.R
import lradio.app.network.BattleInfo
import lradio.app.network.BattleRepository
import lradio.app.network.BattleTrack
import lradio.app.playlists.PlaylistStore
import lradio.app.ui.SiteCard
import lradio.app.ui.SiteSectionHeading

/**
 * Site-like compact "Track Battle of the Day" widget (site .battle-widget-compact):
 * eyebrow + title + countdown/status chip, two track cards with Vote buttons,
 * percent + progress results bar, feedback line. Hidden while there is no active battle.
 */
@Composable
fun MainBattleWidget(
    modifier: Modifier = Modifier,
    onOpenBattle: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var battle by remember { mutableStateOf<BattleInfo?>(null) }
    var csrf by remember { mutableStateOf("") }
    var voting by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf("") }
    var nowSec by remember { mutableStateOf(System.currentTimeMillis() / 1000L) }
    var mediaA by remember { mutableStateOf<BattleRepository.TrackMedia?>(null) }
    var mediaB by remember { mutableStateOf<BattleRepository.TrackMedia?>(null) }

    LaunchedEffect(Unit) {
        val first = runCatching {
            BattleRepository.current(context, PlaylistStore.getToken(context))
        }.getOrNull()
        if (first != null) {
            battle = first.battle
            csrf = first.csrfToken
        }
        while (true) {
            delay(30_000)
            nowSec = System.currentTimeMillis() / 1000L
            val fresh = runCatching {
                BattleRepository.current(context, PlaylistStore.getToken(context))
            }.getOrNull()
            if (fresh?.battle != null) battle = fresh.battle
            if (fresh?.csrfToken?.isNotBlank() == true) csrf = fresh.csrfToken
        }
    }

    // Resolve real covers from the site's track page (the battle API only returns a placeholder path).
    LaunchedEffect(battle?.battleId) {
        val bb = battle ?: return@LaunchedEffect
        mediaA = runCatching { BattleRepository.trackMedia(context, bb.trackA.displayName) }.getOrNull()
        mediaB = runCatching { BattleRepository.trackMedia(context, bb.trackB.displayName) }.getOrNull()
    }

    val b = battle ?: return

    fun vote(choice: String) {
        if (voting || !b.canVote || b.userVoted) return
        voting = true
        scope.launch {
            val res = runCatching {
                BattleRepository.vote(context, b.battleId, choice, csrf, PlaylistStore.getToken(context))
            }.getOrNull()
            voting = false
            if (res == null) {
                feedback = "Your vote could not be submitted. Please try again."
                return@launch
            }
            if (res.ok) {
                res.battle?.let { battle = it }
                feedback = "Thanks for voting!"
            } else {
                feedback = res.error ?: "Your vote could not be submitted. Please try again."
            }
        }
    }
    SiteCard(modifier = modifier.clickable { onOpenBattle() }) {
        SiteSectionHeading(
            eyebrow = "TRACK BATTLE",
            title = b.title.ifBlank { "Track Battle of the Day" },
            trailing = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    val countdown = battleCountdownText(b, nowSec)
                    if (countdown.isNotBlank()) {
                        Text(
                            text = countdown,
                            color = Color(0xFFC0B4B1),
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                            maxLines = 1
                        )
                    }
                    BattleStatusChip(status = b.status)
                }
            }
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BattleTrackCard(
                    label = "TRACK A",
                    track = b.trackA,
                    coverUrl = mediaA?.coverUrl ?: b.trackA.cover,
                    leading = battleLeadingLabel(b, "a"),
                    voted = b.userVoted && b.votedTrack.equals("a", ignoreCase = true),
                    voteEnabled = b.canVote && !b.userVoted && !voting,
                    isLeading = b.hasVotes && b.leader.equals("a", ignoreCase = true),
                    isSelected = b.userVoted && b.votedTrack.equals("a", ignoreCase = true),
                    onVote = { vote("a") },
                    onOpen = { onOpenBattle() },
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "VS",
                    color = Color(0xFFFFAD68),
                    fontSize = 10.sp,
                    lineHeight = 12.sp,
                    fontWeight = FontWeight.Black,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 5.dp)
                )
                BattleTrackCard(
                    label = "TRACK B",
                    track = b.trackB,
                    coverUrl = mediaB?.coverUrl ?: b.trackB.cover,
                    leading = battleLeadingLabel(b, "b"),
                    voted = b.userVoted && b.votedTrack.equals("b", ignoreCase = true),
                    voteEnabled = b.canVote && !b.userVoted && !voting,
                    isLeading = b.hasVotes && b.leader.equals("b", ignoreCase = true),
                    isSelected = b.userVoted && b.votedTrack.equals("b", ignoreCase = true),
                    onVote = { vote("b") },
                    onOpen = { onOpenBattle() },
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(Modifier.height(12.dp))

            val pA = if (b.hasVotes) b.percentA.coerceIn(0, 100) else 50
            val pB = if (b.hasVotes) b.percentB.coerceIn(0, 100) else 50
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "$pA%",
                    color = Color.White,
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                Text(
                    text = "$pB%",
                    color = Color.White,
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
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
            if (feedback.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = feedback,
                    color = Color(0xFFA7E6AC),
                    fontSize = 10.sp,
                    lineHeight = 13.sp,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
/** One battle contestant card (site .battle-track): cover 52 dp, TRACK A/B label, title, artist, Vote. */
@Composable
private fun BattleTrackCard(
    label: String,
    track: BattleTrack,
    coverUrl: String? = null,
    leading: String,
    voted: Boolean,
    voteEnabled: Boolean,
    isLeading: Boolean,
    isSelected: Boolean,
    onVote: () -> Unit,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(9.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(
                if (isSelected) Color(249, 117, 25, 31) else Color.White.copy(alpha = 0.035f)
            )
            .border(
                1.dp,
                if (isLeading || isSelected) Color(249, 117, 25, 128) else Color.Transparent,
                shape
            )
            .clickable { onOpen() }
            .padding(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AsyncImage(
                model = (coverUrl ?: track.cover).takeIf { it.isNotBlank() },
                contentDescription = track.displayName,
                contentScale = ContentScale.Crop,
                placeholder = painterResource(id = R.drawable.lugaradio_white),
                error = painterResource(id = R.drawable.lugaradio_white),
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xFF242424))
            )
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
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
                    maxLines = 1,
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
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            Box(
                modifier = Modifier
                    .heightIn(min = 26.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(157, 1, 1, 122))
                    .border(1.dp, Color(249, 117, 25, 92), RoundedCornerShape(6.dp))
                    .clickable(enabled = voteEnabled) { onVote() }
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (voted) "Voted" else "Vote",
                    color = if (voteEnabled || voted) Color.White else Color.White.copy(alpha = 0.5f),
                    fontSize = 10.sp,
                    lineHeight = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }
    }
}

/** Site .battle-status chip: LIVE (red) / COMPLETED / UPCOMING. */
@Composable
internal fun BattleStatusChip(status: String) {
    val s = status.trim().lowercase()
    val text = when (s) {
        "active" -> "LIVE"
        "completed" -> "COMPLETED"
        else -> "UPCOMING"
    }
    val bg = if (s == "active") Color(196, 24, 24, 166) else Color.White.copy(alpha = 0.09f)
    val fg = if (s == "active") Color.White else Color(0xFFDDDDDD)
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            color = fg,
            fontSize = 9.sp,
            lineHeight = 11.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.7.sp,
            maxLines = 1
        )
    }
}

/** Site countdown text: "Ends in Xh Ym" (active) / "Starts in …" (scheduled) / empty (completed). */
internal fun battleCountdownText(b: BattleInfo, nowSec: Long): String {
    val status = b.status.trim().lowercase()
    val target = when (status) {
        "active" -> b.endsAt
        "scheduled" -> b.startsAt
        else -> 0L
    }
    if (target <= 0L) return ""
    val remaining = ((target - nowSec) * 1000L).coerceAtLeast(0L)
    val hours = remaining / 3_600_000L
    val minutes = (remaining % 3_600_000L) / 60_000L
    val prefix = if (status == "active") "Ends in " else "Starts in "
    return prefix + (if (hours > 0L) "${hours}h " else "") + "${minutes}m"
}

/** Site leading/winner label under the contestant card. */
internal fun battleLeadingLabel(b: BattleInfo, choice: String): String {
    if (!b.hasVotes || !b.leader.equals(choice, ignoreCase = true)) return ""
    return if (b.status.trim().lowercase() == "completed") "Winner" else "Leading"
}

