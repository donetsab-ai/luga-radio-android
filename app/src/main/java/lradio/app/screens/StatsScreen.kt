package lradio.app.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import lradio.app.ui.AppFooterBar
import lradio.app.ui.LazyFooterGap
import java.text.DecimalFormat
import java.util.Calendar
import java.util.TimeZone

@Composable
fun StatsScreen(
    onBack: () -> Unit
) {
    val listState = rememberLazyListState()
    var days by remember { mutableStateOf(14) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var model by remember { mutableStateOf<StatsUiModel?>(null) }
    var topUsersExpanded by remember { mutableStateOf(true) }

    suspend fun load() {
        loading = true
        error = null
        try {
            model = fetchStats(days)
        } catch (t: Throwable) {
            error = t.message ?: "Failed to load stats"
        } finally {
            loading = false
        }
    }

    // NOTE: Avoid early returns inside layout scopes. They can trigger a Compose runtime
    // group mismatch on some Compose versions/devices when state flips quickly.
    LaunchedEffect(days) { load() }

    Column(Modifier.fillMaxSize().padding(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Stats", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onBack) { Text("Back") }
        }

        Spacer(Modifier.height(8.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DaysChip(value = 7, current = days, onPick = { days = it })
            DaysChip(value = 14, current = days, onPick = { days = it })
            DaysChip(value = 30, current = days, onPick = { days = it })
        }

        Spacer(Modifier.height(10.dp))

        Box(Modifier.fillMaxSize()) {
            when {
                loading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                error != null -> {
                    Text(error!!, color = MaterialTheme.colorScheme.error)
                }
                model == null -> {
                    Text("No data")
                }
                else -> {
                    val m = model!!

                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        item {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                StatCard("Unique", m.uniqueInstalls.toString(), Modifier.weight(1f))
                                StatCard("Avg DAU", formatNum(m.avgDau), Modifier.weight(1f))
                            }
                            Spacer(Modifier.height(10.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                StatCard("Total time", formatTime(m.totalTimeSec), Modifier.weight(1f))
                                StatCard("Avg session", formatTime(m.avgSessionSec.toInt()), Modifier.weight(1f))
                            }
                            Spacer(Modifier.height(10.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                StatCard("Opens", m.totalOpens.toString(), Modifier.weight(1f))
                                StatCard("Sessions", m.totalSessions.toString(), Modifier.weight(1f))
                            }
                        }

                        item {
                            LineChartWithAxes(
                                title = "DAU",
                                values = m.dau,
                                labels = m.dates
                            )
                        }

                        item {
                            LineChartWithAxes(
                                title = "Total time (per day)",
                                values = m.totalTime,
                                labels = m.dates,
                                yFormatter = { formatTime(it) }
                            )
                        }

                        item {
                            LineChartWithAxes(
                                title = "Opens (per day)",
                                values = m.opens,
                                labels = m.dates
                            )
                        }

                        item {
                            LineChartWithAxes(
                                title = "Sessions (per day)",
                                values = m.sessions,
                                labels = m.dates
                            )
                        }

                        item {
                            Column {
                                LineChartWithAxes(
                                    title = "Avg session (per day)",
                                    values = m.avgSessionPerDaySec,
                                    labels = m.dates,
                                    yFormatter = { formatTime(it) }
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    "Shown as seconds: total_time / sessions for each day.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        item {
                            Column {
                                LineChartWithAxes(
                                    title = "New installs per day" + if (m.newInstallsIsExact) "" else " (within selected window)",
                                    values = m.newInstallsPerDay,
                                    labels = m.dates
                                )
                                if (!m.newInstallsIsExact) {
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        "Exact installs.json wasn't available; showing installs first seen in this period.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { topUsersExpanded = !topUsersExpanded },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (topUsersExpanded) "▼" else "▶",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "Top installs/users (by time)",
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                        }

                        if (topUsersExpanded) {
                            itemsIndexed(m.top) { idx, item ->
                                val userLabel = item.userId.ifBlank { "—" }
                                Card {
                                    Column(Modifier.padding(12.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text("#${idx + 1}", modifier = Modifier.width(44.dp), fontSize = 12.sp)
                                            Text(item.installId, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        Text("User: $userLabel", fontSize = 12.sp)
                                        Spacer(Modifier.height(6.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                            Text("Opens: ${item.opens}", fontSize = 12.sp)
                                            Text("Sessions: ${item.sessions}", fontSize = 12.sp)
                                            Text("Time: ${formatTime(item.timeSec)}", fontSize = 12.sp)
                                        }
                                    }
                                }
                            }
                        }

                        // Copyright strip at the bottom of the page (visible only when scrolled to the end).
                        item { LazyFooterGap(listState) }
                        item { AppFooterBar() }
                    }
                }
            }
        }
    }
}

@Composable
private fun DaysChip(value: Int, current: Int, onPick: (Int) -> Unit) {
    val selected = value == current
    AssistChip(
        onClick = { onPick(value) },
        label = { Text("${value}d") },
        colors = AssistChipDefaults.assistChipColors(
            containerColor = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.20f)
            else MaterialTheme.colorScheme.surfaceVariant
        )
    )
}

@Composable
private fun StatCard(title: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier) {
        Column(Modifier.padding(12.dp)) {
            Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            Text(value, style = MaterialTheme.typography.titleLarge)
        }
    }
}

@Composable
private fun LineChartWithAxes(
    title: String,
    values: List<Int>,
    labels: List<String>,
    modifier: Modifier = Modifier,
    yFormatter: (Int) -> String = { it.toString() }
) {
    Card(modifier) {
        Column(Modifier.padding(12.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))

            val onSurface = MaterialTheme.colorScheme.onSurface
            val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant

            // Reserve space for axes labels.
            val yLabelWidth = 46.dp
            val xLabelHeight = 18.dp

            Box(
                Modifier
                    .fillMaxWidth()
                    .height(180.dp)
            ) {
                Row(Modifier.fillMaxSize()) {
                    // Y labels column
                    Column(
                        Modifier
                            .width(yLabelWidth)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        val maxV = (values.maxOrNull() ?: 0).coerceAtLeast(1)
                        val ticks = 4
                        for (i in ticks downTo 0) {
                            val v = (maxV * i) / ticks
                            Text(
                                yFormatter(v),
                                fontSize = 10.sp,
                                color = onSurfaceVariant
                            )
                        }
                    }

                    // Chart + X labels
                    Column(Modifier.weight(1f).fillMaxHeight()) {
                        Canvas(Modifier.weight(1f).fillMaxWidth()) {
                            val w = size.width
                            val h = size.height

                            val maxV = (values.maxOrNull() ?: 0).coerceAtLeast(1)
                            val n = values.size.coerceAtLeast(1)

                            // grid lines (Y)
                            val ticks = 4
                            for (i in 0..ticks) {
                                val y = h - (h * i / ticks.toFloat())
                                drawLine(
                                    color = onSurfaceVariant.copy(alpha = 0.22f),
                                    start = Offset(0f, y),
                                    end = Offset(w, y),
                                    strokeWidth = 1f
                                )
                            }

                            // line path
                            if (values.isNotEmpty()) {
                                val stepX = if (n <= 1) 0f else w / (n - 1).toFloat()
                                val path = Path()
                                values.forEachIndexed { idx, v ->
                                    val x = stepX * idx
                                    val y = h - (h * (v.toFloat() / maxV.toFloat()))
                                    if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                                }
                                drawPath(
                                    path = path,
                                    color = onSurface,
                                    style = Stroke(width = 3f)
                                )
                            }
                        }

                        Spacer(Modifier.height(6.dp))

                        // X labels (pick 4-5 evenly)
                        Row(Modifier.fillMaxWidth().height(xLabelHeight)) {
                            val n = labels.size
                            if (n <= 1) {
                                Text(shortDate(labels.firstOrNull().orEmpty()), fontSize = 10.sp, color = onSurfaceVariant)
                            } else {
                                val ticks = 4
                                for (i in 0..ticks) {
                                    val idx = ((n - 1) * i) / ticks
                                    val lab = shortDate(labels.getOrNull(idx).orEmpty())
                                    Box(Modifier.weight(1f)) {
                                        Text(lab, fontSize = 10.sp, color = onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun shortDate(ymd: String): String {
    // "YYYY-MM-DD" -> "MM-DD"
    val p = ymd.split("-")
    return if (p.size >= 3) "${p[1]}-${p[2]}" else ymd
}

data class StatsUiModel(
    val days: Int,
    val dates: List<String>,
    val dau: List<Int>,
    val totalTime: List<Int>,

    // New analytics series
    val opens: List<Int>,
    val sessions: List<Int>,
    val avgSessionPerDaySec: List<Int>,
    val newInstallsPerDay: List<Int>,
    val newInstallsIsExact: Boolean,

    // Summary
    val uniqueInstalls: Int,
    val avgDau: Double,
    val totalTimeSec: Int,
    val totalOpens: Int,
    val totalSessions: Int,
    val avgSessionSec: Double,

    val top: List<TopInstall>
)

data class TopInstall(
    val installId: String,
    val userId: String,
    val opens: Int,
    val sessions: Int,
    val timeSec: Int
)

private suspend fun fetchStats(days: Int): StatsUiModel = withContext(Dispatchers.IO) {
    val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
    val dateList = mutableListOf<String>()
    for (i in 0 until days) {
        val c = cal.clone() as Calendar
        c.add(Calendar.DAY_OF_YEAR, -(days - 1 - i))
        val y = c.get(Calendar.YEAR)
        val m = c.get(Calendar.MONTH) + 1
        val d = c.get(Calendar.DAY_OF_MONTH)
        dateList += "%04d-%02d-%02d".format(y, m, d)
    }

    // Try to build "New installs per day" from an optional installs.json on the server.
    // If it isn't available/parsable, fall back to "new within selected window" heuristic.
    val newInstallsExactByDate: Map<String, Int>? = fetchNewInstallsExactByDateOrNull(dateList)
    val newInstallsIsExact = newInstallsExactByDate != null

    val dau = mutableListOf<Int>()
    val totalTime = mutableListOf<Int>()
    val opensPerDay = mutableListOf<Int>()
    val sessionsPerDay = mutableListOf<Int>()
    val avgSessionPerDay = mutableListOf<Int>()
    val newInstallsPerDay = mutableListOf<Int>()

    val allInstalls = linkedSetOf<String>()

    var periodSessions = 0
    var periodTime = 0
    var periodOpens = 0

    val agg = linkedMapOf<String, TopInstallBuilder>()
    val seenInWindow = linkedSetOf<String>()

    for (date in dateList) {
        val url = "http://lradio.in/api/stats.php?date=$date"
        val json = httpGet(url)
        val obj = JSONObject(json)
        val summary = obj.optJSONObject("summary") ?: JSONObject()

        val dayDau = summary.optInt("dau", 0)
        val dayTime = summary.optInt("total_time_sec", 0)

        val rows = obj.optJSONArray("rows")

        var dayOpens = summary.optInt("total_opens", 0)
        var daySessions = summary.optInt("total_sessions", 0)

        // If summary doesn't provide opens/sessions, compute from rows.
        var computedOpens = 0
        var computedSessions = 0

        if (rows != null) {
            for (i in 0 until rows.length()) {
                val r = rows.optJSONObject(i) ?: continue
                val installId = r.optString("install_id", "").trim()
                if (installId.isBlank()) continue
                allInstalls += installId

                val userId = r.optString("user_id", "").trim()
                val opens = r.optInt("opens", 0)
                val sessions = r.optInt("sessions", 0)
                val timeSec = r.optInt("total_time_sec", 0)

                computedOpens += opens
                computedSessions += sessions

                val b = agg.getOrPut(installId) { TopInstallBuilder(installId) }
                if (b.userId.isBlank() && userId.isNotBlank()) b.userId = userId
                b.opens += opens
                b.sessions += sessions
                b.timeSec += timeSec
            }
        }

        if (dayOpens <= 0) dayOpens = computedOpens
        if (daySessions <= 0) daySessions = computedSessions

        dau += dayDau
        totalTime += dayTime
        opensPerDay += dayOpens
        sessionsPerDay += daySessions
        avgSessionPerDay += if (daySessions > 0) (dayTime.toDouble() / daySessions.toDouble()).toInt() else 0

        periodSessions += daySessions
        periodTime += dayTime
        periodOpens += dayOpens

        // New installs per day: exact if installs.json was available, else heuristic (new within window).
        val newCount = if (newInstallsExactByDate != null) {
            newInstallsExactByDate[date] ?: 0
        } else {
            var cnt = 0
            if (rows != null) {
                for (i in 0 until rows.length()) {
                    val r = rows.optJSONObject(i) ?: continue
                    val installId = r.optString("install_id", "").trim()
                    if (installId.isBlank()) continue
                    if (!seenInWindow.contains(installId)) {
                        seenInWindow += installId
                        cnt += 1
                    }
                }
            }
            cnt
        }
        newInstallsPerDay += newCount
    }

    val top = agg.values
        .map { it.build() }
        .sortedWith(compareByDescending<TopInstall> { it.timeSec }.thenByDescending { it.opens })
        .take(50)

    val avgDau = if (days > 0) dau.sum().toDouble() / days.toDouble() else 0.0
    val avgSession = if (periodSessions > 0) periodTime.toDouble() / periodSessions.toDouble() else 0.0

    StatsUiModel(
        days = days,
        dates = dateList,
        dau = dau,
        totalTime = totalTime,

        opens = opensPerDay,
        sessions = sessionsPerDay,
        avgSessionPerDaySec = avgSessionPerDay,
        newInstallsPerDay = newInstallsPerDay,
        newInstallsIsExact = newInstallsIsExact,

        uniqueInstalls = allInstalls.size,
        avgDau = avgDau,
        totalTimeSec = periodTime,
        totalOpens = periodOpens,
        totalSessions = periodSessions,
        avgSessionSec = avgSession,
        top = top
    )
}

private data class TopInstallBuilder(
    val installId: String,
    var userId: String = "",
    var opens: Int = 0,
    var sessions: Int = 0,
    var timeSec: Int = 0
) {
    fun build(): TopInstall = TopInstall(installId, userId, opens, sessions, timeSec)
}

private fun formatTime(sec: Int): String {
    val s = sec.coerceAtLeast(0)
    val h = s / 3600
    val m = (s % 3600) / 60
    val ss = s % 60
    return when {
        h > 0 -> "${h}h ${m}m"
        m > 0 -> "${m}m ${ss}s"
        else -> "${ss}s"
    }
}

private fun formatNum(v: Double): String = DecimalFormat("#.##").format(v)

private fun fetchNewInstallsExactByDateOrNull(dateList: List<String>): Map<String, Int>? {
    // NOTE: The server format isn't guaranteed. We support a few common shapes:
    // 1) JSON array of objects: [{"install_id":"...","created_at":"2026-02-01T12:34:56Z"}, ...]
    // 2) JSON object with field "installs": { "installs": [ ... ] }
    // 3) Timestamps in seconds or millis in fields: ts, timestamp, created_ts
    val candidates = listOf(
        "https://lradio.in/installs.json",
        "http://lradio.in/installs.json",
        "https://lradio.in/api/installs.json",
        "http://lradio.in/api/installs.json"
    )

    val set = dateList.toHashSet()
    for (u in candidates) {
        try {
            val json = httpGet(u)
            val trimmed = json.trim()

            val installsArr = if (trimmed.startsWith("[")) {
                JSONArray(trimmed)
            } else {
                val root = JSONObject(trimmed)
                when {
                    root.has("installs") -> root.optJSONArray("installs")
                    root.has("data") -> root.optJSONArray("data")
                    else -> null
                } ?: continue
            }

            val counts = linkedMapOf<String, Int>()
            for (i in 0 until installsArr.length()) {
                val o = installsArr.optJSONObject(i) ?: continue
                val date = extractDateYmdOrNull(o) ?: continue
                if (!set.contains(date)) continue
                counts[date] = (counts[date] ?: 0) + 1
            }

            if (counts.isNotEmpty()) {
                val full = linkedMapOf<String, Int>()
                for (d in dateList) full[d] = counts[d] ?: 0
                return full
            }
        } catch (_: Throwable) {
            // try next url
        }
    }
    return null
}

private fun extractDateYmdOrNull(o: JSONObject): String? {
    val strKeys = listOf("date", "created_at", "created", "install_date", "time", "ts_iso")
    for (k in strKeys) {
        val v = o.optString(k, "").trim()
        if (v.length >= 10 && v[4] == '-' && v[7] == '-') {
            return v.substring(0, 10)
        }
    }

    val numKeys = listOf("ts", "timestamp", "created_ts", "createdAt", "created_at_ts")
    for (k in numKeys) {
        val n = o.optLong(k, Long.MIN_VALUE)
        if (n == Long.MIN_VALUE) continue
        val millis = if (n > 10_000_000_000L) n else n * 1000L
        return java.time.Instant.ofEpochMilli(millis)
            .atZone(java.time.ZoneOffset.UTC)
            .toLocalDate()
            .toString()
    }

    return null
}

private fun httpGet(url: String): String {
    val conn = (URL(url).openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = 8000
        readTimeout = 12000
        setRequestProperty("Accept", "application/json")
    }
    return conn.use {
        val code = it.responseCode
        val stream = if (code in 200..299) it.inputStream else it.errorStream
        val body = stream?.bufferedReader(Charsets.UTF_8)?.readText().orEmpty()
        if (code !in 200..299) throw RuntimeException("HTTP $code: $body")
        body
    }
}

private inline fun <T: HttpURLConnection, R> T.use(block: (T) -> R): R {
    try { return block(this) } finally { disconnect() }
}
