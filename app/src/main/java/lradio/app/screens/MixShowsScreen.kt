package lradio.app.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import lradio.app.network.AirBaseScheduleRepository
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import java.time.LocalDate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.content.res.Configuration
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.border
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import lradio.app.network.TrackBaseRepository
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd

@Composable
fun MixShowsScreen(onSelect: (MixShowDetailsModel) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var loading by remember { mutableStateOf(true) }
    var entries by remember { mutableStateOf<List<AirBaseScheduleRepository.MixShowEntry>>(emptyList()) }
    var noInternet by remember { mutableStateOf(false) }

    // Aggregate likes for a show = sum of likes of all its episodes in main.txt.
    // (We use TrackBaseRepository because main.txt follows the same "title|likes|..." pattern.)
    val mixShowsBaseRepo = remember { TrackBaseRepository("http://lradio.in/data/main.txt") }
    var showLikes by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }

    fun refresh(force: Boolean) {
        if (!isOnline(context)) {
            noInternet = true
            loading = false
            scope.launch {
                entries = AirBaseScheduleRepository.loadCached(context.applicationContext)
            }
            return
        } else {
            noInternet = false
        }

        scope.launch {
            loading = true
            entries = AirBaseScheduleRepository.loadAllCached(context.applicationContext, force = force)
            loading = false
        }
    }

    LaunchedEffect(Unit) {
        // Refresh only when user opens this section from the main menu
        refresh(true)
    }

    // Recompute likes aggregation when schedule entries change.
    LaunchedEffect(entries, noInternet) {
        if (entries.isEmpty()) return@LaunchedEffect
        val all = runCatching { mixShowsBaseRepo.loadAllMetas(force = !noInternet) }.getOrDefault(emptyMap())
        if (all.isEmpty()) {
            showLikes = emptyMap()
            return@LaunchedEffect
        }

        val out = HashMap<String, Int>(entries.size)
        for (e in entries) {
            val showName = e.title.trim()
            if (showName.isBlank()) continue

            // Match the same way as MixShowDetailsScreen: episode title contains showName.
            val sum = all.values
                .asSequence()
                .filter { it.rawTitle.contains(showName, ignoreCase = true) }
                .sumOf { it.likes }
            out[showName] = sum
        }
        showLikes = out
    }


    val todayName = remember {
        LocalDate.now().dayOfWeek.name.lowercase().replaceFirstChar { it.uppercase() }
    }

    if (loading && entries.isEmpty()) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            CircularProgressIndicator()
            Spacer(Modifier.height(12.dp))
            Text("Loading MixShows…")
        }
        return
    }

    val displayEntries = remember(entries) {
        entries.mapNotNull { e ->
            val baseDow = dayOfWeekFromRaw(e.day) ?: return@mapNotNull null
            val baseTime = parseTimeOrNull(e.time) ?: return@mapNotNull null
            val (localDay, localTime) = convertFromCyprusToLocal(baseDow, baseTime)
            DisplayEntry(
                model = MixShowDetailsModel(entry = e, localDay = localDay, localTime = localTime),
            )
        }
    }

    val grouped = remember(displayEntries) {
        val order = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")
        val normalized = displayEntries.groupBy { it.model.localDay }
        val result = LinkedHashMap<String, List<DisplayEntry>>()

        for (d in order) {
            val list = normalized[d].orEmpty()
            if (list.isNotEmpty()) result[d] = list.sortedBy { it.model.localTime }
        }
        // unknown keys (if any)
        normalized.keys
            .filter { it !in order }
            .sorted()
            .forEach { k ->
                val list = normalized[k].orEmpty()
                if (list.isNotEmpty()) result[k] = list.sortedBy { it.model.localTime }
            }

        result
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (noInternet) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFFB00020))
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text(
                    text = "No Internet Connection",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White
                )
            }
            Spacer(Modifier.height(6.dp))
        }

        
        val configuration = LocalConfiguration.current
        val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

        if (isLandscape) {
            val leftDays = listOf("Monday", "Tuesday", "Wednesday", "Thursday")
            val rightDays = listOf("Friday", "Saturday", "Sunday")
            val rowCount = maxOf(leftDays.size, rightDays.size)

            // One shared scroll for the whole page (instead of separate scrolling per column).
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                items(rowCount) { idx ->
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 6.dp)
                        ) {
                            DaySection(
                                day = leftDays.getOrNull(idx),
                                grouped = grouped,
                                todayName = todayName,
                                 showLikes = showLikes,
                                onSelect = onSelect
                            )
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 6.dp)
                        ) {
                            DaySection(
                                day = rightDays.getOrNull(idx),
                                grouped = grouped,
                                todayName = todayName,
                                 showLikes = showLikes,
                                onSelect = onSelect
                            )
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(12.dp)) }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                grouped.forEach { (day, list) ->
                    item(key = "hdr_$day") { DayHeader(day = day, isToday = (day == todayName)) }
                    items(list, key = { "${it.model.entry.day}|${it.model.entry.time}|${it.model.entry.title}|${it.model.entry.author}" }) { e ->
                        MixShowCard(
                            entry = e,
                            likesCount = showLikes[e.model.entry.title.trim()] ?: 0,
                            onClick = { onSelect(e.model) }
                        )
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(12.dp))
                    // Footer вынесен в общий Scaffold.bottomBar
                }
            }
        }
}
}

private fun isOnline(context: android.content.Context): Boolean {
    val cm = context.getSystemService(android.content.Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    } else {
        @Suppress("DEPRECATION")
        cm.activeNetworkInfo?.isConnected == true
    }
}

private data class DisplayEntry(
    val model: MixShowDetailsModel,
)

@Composable
private fun DayHeader(day: String, isToday: Boolean) {
    // Match the main screen section header styling.
    val headerBg = if (isToday) Color(0xFFB45309) else Color(0xFF8E1A1A)
    val shape = RoundedCornerShape(6.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .then(
                if (isToday) {
                    Modifier
                        // Light glow effect
                        .shadow(
                            elevation = 10.dp,
                            shape = shape,
                            clip = false,
                            ambientColor = Color(0x66F59E0B),
                            spotColor = Color(0x66F59E0B)
                        )
                        .border(width = 1.dp, color = Color(0x80FCD34D), shape = shape)
                } else Modifier
            )
            .background(headerBg, shape)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = day,
            color = Color.White,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )

        if (isToday) {
            Text(
                text = "On Air Today",
                color = Color.White,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DaySection(
    day: String?,
    grouped: Map<String, List<DisplayEntry>>,
    todayName: String,
    showLikes: Map<String, Int>,
    onSelect: (MixShowDetailsModel) -> Unit
) {
    if (day == null) return
    val list = grouped[day].orEmpty()
    if (list.isEmpty()) return

    Column {
        DayHeader(day = day, isToday = (day == todayName))
        list.forEach { e ->
            MixShowCard(
                entry = e,
                likesCount = showLikes[e.model.entry.title.trim()] ?: 0,
                onClick = { onSelect(e.model) }
            )
        }
    }
}


@Composable
private fun MixShowCard(entry: DisplayEntry, likesCount: Int, onClick: () -> Unit) {
    val e = entry.model.entry
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .clickable { onClick() },
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1E1E)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            AsyncImage(
                model = e.imageUrl(),
                contentDescription = e.title,
                modifier = Modifier
                    // Make the cover taller so the info block can comfortably fit 4 rows:
                    // 1) Title 2) Author 3) On Air Weekly 4) Likes
                    .size(80.dp)
                    .background(Color(0xFF2A2A2A), RoundedCornerShape(10.dp))
            )
            Spacer(Modifier.size(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = e.title,
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(2.dp))
                if (e.author.isNotBlank()) {
                    Text(
                        text = e.author,
                        color = Color(0xFFBDBDBD),
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                }
                Text(
                    text = buildOnAirLabel(e),
                    color = Color(0xFFFF9800),
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                // 4th row: Likes (moved under "On Air Weekly")
                Spacer(Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Favorite,
                        contentDescription = null,
                        tint = Color(0xFFFFC107),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = likesCount.toString(),
                        color = Color(0xFFFFC107),
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1
                    )
                }
            }

            Spacer(Modifier.size(12.dp))

            Text(
                text = entry.model.localTime,
                color = Color.White,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
    }
}

private fun buildOnAirLabel(entry: AirBaseScheduleRepository.MixShowEntry): String {
    val flags = listOf(entry.week1, entry.week2, entry.week3, entry.week4).map { it.trim() }
    val weeks = flags.mapIndexedNotNull { idx, v -> if (v == "1") (idx + 1) else null }

    return if (weeks.size == 4) {
        "On Air weekly"
    } else if (weeks.isNotEmpty()) {
        "On Air " + weeks.joinToString(",") + " week of the month"
    } else {
        "On Air"
    }
}

private val CYPRUS_ZONE: ZoneId = ZoneId.of("Europe/Nicosia")
private val TIME_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

private fun parseTimeOrNull(raw: String): LocalTime? = try {
    LocalTime.parse(raw.trim(), TIME_FMT)
} catch (_: Exception) {
    null
}

private fun dayOfWeekFromRaw(raw: String): DayOfWeek? {
    val t = raw.trim()
    // Sometimes day is encoded as a number in air_base.txt (1..7)
    when (t) {
        "1" -> return DayOfWeek.MONDAY
        "2" -> return DayOfWeek.TUESDAY
        "3" -> return DayOfWeek.WEDNESDAY
        "4" -> return DayOfWeek.THURSDAY
        "5" -> return DayOfWeek.FRIDAY
        "6" -> return DayOfWeek.SATURDAY
        "7" -> return DayOfWeek.SUNDAY
    }

    return when (t.lowercase()) {
        "monday" -> DayOfWeek.MONDAY
        "tuesday", "thuesday", "tusday", "tues" -> DayOfWeek.TUESDAY
        "wednesday", "wendsday", "wednsday" -> DayOfWeek.WEDNESDAY
        "thursday", "thusday", "thurday", "thu" -> DayOfWeek.THURSDAY
        "friday" -> DayOfWeek.FRIDAY
        "saturday", "sat" -> DayOfWeek.SATURDAY
        "sunday", "sun" -> DayOfWeek.SUNDAY
        else -> null
    }
}

/**
 * Convert show time from Cyprus local time (Europe/Nicosia) into device local time.
 * Uses "next occurrence" of the weekday in Cyprus so DST is handled correctly.
 *
 * Returns Pair(localDayName, localTimeString)
 */
private fun convertFromCyprusToLocal(baseDay: DayOfWeek, baseTime: LocalTime): Pair<String, String> {
    val nowCyprus = ZonedDateTime.now(CYPRUS_ZONE)

    var dateCyprus = nowCyprus.toLocalDate().with(TemporalAdjusters.nextOrSame(baseDay))
    var zdtCyprus = dateCyprus.atTime(baseTime).atZone(CYPRUS_ZONE)
    if (zdtCyprus.isBefore(nowCyprus)) {
        zdtCyprus = zdtCyprus.plusWeeks(1)
    }

    val deviceZone = ZoneId.systemDefault()
    val localZdt = zdtCyprus.withZoneSameInstant(deviceZone)

    val localDayName = localZdt.dayOfWeek.name.lowercase().replaceFirstChar { it.uppercase() }
    val localTimeStr = localZdt.toLocalTime().format(TIME_FMT)
    return localDayName to localTimeStr
}

@Composable
fun MixShowDropdownStyled(
    title: String,
    coverUrl: String?,
    signatureUrl: String?,
    isPlaying: Boolean,
    currentTime: String,
    totalTime: String,
    onPlayPause: () -> Unit,
    onLike: () -> Unit,
    onAddToPlaylist: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth().padding(8.dp)) {

        // Cover + Title
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (coverUrl != null) {
                AsyncImage(
                    model = coverUrl,
                    contentDescription = null,
                    modifier = Modifier.size(64.dp)
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(text = title, style = MaterialTheme.typography.titleMedium)
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Player controls
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onPlayPause) {
                Icon(
                    imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = null
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                if (signatureUrl != null) {
                    AsyncImage(
                        model = signatureUrl,
                        contentDescription = null,
                        modifier = Modifier.fillMaxWidth().height(32.dp)
                    )
                } else {
                    Slider(
                        value = 0f,
                        onValueChange = {},
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Text("$currentTime / $totalTime", style = MaterialTheme.typography.bodySmall)
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Bottom actions
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "MIXSHOW",
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.padding(end = 12.dp)
            )
            IconButton(onClick = onLike) {
                Icon(Icons.Outlined.FavoriteBorder, contentDescription = null)
            }
            IconButton(onClick = onAddToPlaylist) {
                Icon(Icons.AutoMirrored.Filled.PlaylistAdd, contentDescription = null)
            }
        }
    }
}
