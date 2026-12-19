package lradio.app.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import lradio.app.network.AdminApi
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import lradio.app.ui.AppFooterBar
import lradio.app.ui.rememberScrollMemory
import lradio.app.ui.rememberRememberedScrollState

private const val STATS_DAYS = 14

/** One sample of the 15s listener history: [unixSeconds, total, 192 kbps, 128 kbps]; NaN = missing. */
private data class ListenerSample(val ts: Long, val total: Float, val s192: Float, val s128: Float)

private fun parseListenerHistory(arr: JSONArray?): List<ListenerSample> {
    if (arr == null) return emptyList()
    val out = ArrayList<ListenerSample>()
    for (i in 0 until arr.length()) {
        val row = arr.optJSONArray(i) ?: continue
        val ts = row.optLong(0, 0L)
        if (ts <= 0L) continue
        fun num(idx: Int): Float {
            if (row.isNull(idx)) return Float.NaN
            val v = row.optDouble(idx, Double.NaN)
            return if (v.isNaN()) Float.NaN else v.toFloat()
        }
        out.add(ListenerSample(ts, num(1), num(2), num(3)))
    }
    return out
}

/** Site formatTime(): "1h 5m" / "5m". */
private fun statsFormatTime(seconds: Long): String {
    val v = seconds.coerceAtLeast(0L)
    val hours = v / 3600
    val minutes = (v % 3600) / 60
    return if (hours > 0) "${hours}h ${minutes}m" else "${minutes}m"
}

/** Site formatOnlineTime(): H:MM:SS. */
private fun formatOnlineDuration(seconds: Int): String {
    val s = seconds.coerceAtLeast(0)
    return String.format(Locale.US, "%d:%02d:%02d", s / 3600, (s % 3600) / 60, s % 60)
}

// DateTimeFormatter is immutable/thread-safe, so a single instance can be shared by every row.
private val CLOCK_HM_FORMATTER: java.time.format.DateTimeFormatter =
    java.time.format.DateTimeFormatter.ofPattern("HH:mm", Locale.US)
private val CLOCK_HMS_FORMATTER: java.time.format.DateTimeFormatter =
    java.time.format.DateTimeFormatter.ofPattern("HH:mm:ss", Locale.US)

private fun formatClockHM(epochSec: Long): String =
    java.time.Instant.ofEpochSecond(epochSec)
        .atZone(java.time.ZoneId.systemDefault())
        .format(CLOCK_HM_FORMATTER)

private fun formatClockHMS(epochSec: Long): String =
    java.time.Instant.ofEpochSecond(epochSec)
        .atZone(java.time.ZoneId.systemDefault())
        .format(CLOCK_HMS_FORMATTER)

/**
 * Admin "Listeners" section, same layout as the website (renderAdminStats over admin_stats.php):
 * broadcast channel cards (live), 15-second listeners history chart with 24h..1h ranges,
 * app activity totals + daily install bars and the connected listeners tables, refreshed every 15 s.
 */
@Composable
internal fun AdminListenersSection(
    token: String,
    onOpenStats: () -> Unit = {},
    onOpenListeners: () -> Unit = {}
) {
    val context = LocalContext.current
    var data by remember { mutableStateOf<JSONObject?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf("") }
    var hours by remember { mutableStateOf(24) }
    var liveTotal by remember { mutableStateOf<Int?>(null) }
    var live192 by remember { mutableStateOf<Int?>(null) }
    var live128 by remember { mutableStateOf<Int?>(null) }
    var history by remember { mutableStateOf<List<ListenerSample>>(emptyList()) }
    var detail by remember { mutableStateOf<JSONObject?>(null) }

    fun applyLive(j: JSONObject) {
        liveTotal = if (j.isNull("current_listeners")) null else j.optInt("current_listeners", 0)
        val streams = j.optJSONObject("streams")
        live192 = if (streams == null || streams.isNull("192")) null else streams.optInt("192", 0)
        live128 = if (streams == null || streams.isNull("128")) null else streams.optInt("128", 0)
        history = parseListenerHistory(j.optJSONArray("listeners_history"))
        detail = j.optJSONObject("listeners_detail")
    }

    LaunchedEffect(Unit) {
        loading = true
        val res = runCatching { AdminApi.getStats(context, STATS_DAYS, token) }.getOrNull()
        val j = res?.json
        error = when {
            res == null || j == null -> "Private statistics are temporarily unavailable."
            res.code == 401 || res.code == 403 -> "Your Admin access could not be verified. Please sign in again."
            !j.optBoolean("ok", false) || j.optJSONArray("daily") == null ->
                "Private statistics are temporarily unavailable."
            else -> ""
        }
        if (error.isEmpty()) {
            data = j
            j?.let { applyLive(it) }
        }
        loading = false
    }

    // Live refresh every 15 s (site: admin_stats.php?days=7&live=1).
    val loaded = data != null
    LaunchedEffect(loaded) {
        if (!loaded) return@LaunchedEffect
        while (true) {
            delay(15_000)
            val res = runCatching { AdminApi.getStats(context, 7, token, live = true) }.getOrNull()
            val j = res?.json
            if (res != null && j != null && j.optBoolean("ok", false)) applyLive(j)
        }
    }
    val d = data
    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberRememberedScrollState(rememberScrollMemory("admin.listeners")))) {
        AdminPanel("Listeners") {
            if (loading) AdminLoaderText("Verifying administrator access\u2026")
            if (error.isNotBlank()) {
                Text(error, color = Color(0xFFFF9B94), fontSize = 12.sp, lineHeight = 15.sp)
            }
            if (d != null) {
                // Broadcast channels (live)
                Text("Broadcast channels", color = Color(0xFFFFF6F1), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                AdminFootnote("Live \u00B7 updates every 15 s")
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AdminStatCardText("Current listeners", liveTotal?.toString() ?: "\u2014", Modifier.weight(1f))
                    AdminStatCardText("192 kbps", live192?.toString() ?: "\u2014", Modifier.weight(1f))
                    AdminStatCardText("128 kbps", live128?.toString() ?: "\u2014", Modifier.weight(1f))
                }

                // 15 s listeners history + chart
                ListenersHistoryCard(
                    history = history,
                    hours = hours,
                    current = liveTotal,
                    s192 = live192,
                    s128 = live128,
                    onHoursChange = { hours = it }
                )

                // App activity (last N days)
                val totals = d.optJSONObject("totals")
                val days = d.optInt("days", STATS_DAYS)
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "App activity \u00B7 last $days days",
                    color = Color(0xFFFFF6F1),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
                AdminFootnote("Aggregated app data")
                val avgInstalls = totals?.optDouble("avg_daily_installs", 0.0) ?: 0.0
                val avgInstallsText = if (avgInstalls == Math.floor(avgInstalls)) {
                    avgInstalls.toLong().toString()
                } else {
                    String.format(Locale.US, "%.1f", avgInstalls)
                }
                val cards = listOf(
                    "Unique installs" to (totals?.optInt("unique_installs", 0) ?: 0).toString(),
                    "Avg daily installs" to avgInstallsText,
                    "Install-days" to (totals?.optInt("active_installs", 0) ?: 0).toString(),
                    "Sessions" to (totals?.optInt("sessions", 0) ?: 0).toString(),
                    "App opens" to (totals?.optInt("opens", 0) ?: 0).toString(),
                    "Listening time" to statsFormatTime(totals?.optLong("total_time_sec", 0L) ?: 0L),
                    "Avg session" to statsFormatTime(totals?.optLong("avg_session_sec", 0L) ?: 0L)
                )
                cards.chunked(3).forEach { rowCards ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowCards.forEach { (label, value) ->
                            AdminStatCardText(label, value, Modifier.weight(1f))
                        }
                        repeat(3 - rowCards.size) { Spacer(Modifier.weight(1f)) }
                    }
                }

                DailyInstallBars(d.optJSONArray("daily").objects())
                AdminFootnote("Data files available for ${d.optInt("available_days", 0)} of $days days.")
                AdminFootnote("Individual install identifiers and user records are not sent to this page.")
                // Connected listeners (live details)
                Spacer(Modifier.height(16.dp))
                Text(
                    text = "LIVE \u00B7 UPDATES EVERY 15 SECONDS",
                    color = Color(0xFFF97519),
                    fontSize = 9.sp,
                    lineHeight = 12.sp,
                    letterSpacing = 1.sp,
                    fontWeight = FontWeight.Bold
                )
                Text("Connected listeners", color = Color(0xFFFFF6F1), fontSize = 15.sp, fontWeight = FontWeight.Bold)
                val det = detail
                if (det == null) {
                    AdminFootnote("Listener details are unavailable right now.")
                } else {
                    listOf("192", "128").forEach { key ->
                        val entries = det.optJSONArray(key)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = if (entries != null) "$key kbps \u00B7 ${entries.length()}" else "$key kbps",
                            color = Color(0xFFFFF6F1),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                        when {
                            entries == null -> AdminFootnote("Stream data unavailable.")
                            entries.length() == 0 -> AdminFootnote("No listeners connected.")
                            else -> {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("IP", color = Color(0xFF969C9E), fontSize = 10.sp, modifier = Modifier.width(108.dp))
                                    Text("Player", color = Color(0xFF969C9E), fontSize = 10.sp, modifier = Modifier.weight(1f))
                                    Text("Online", color = Color(0xFF969C9E), fontSize = 10.sp, modifier = Modifier.width(60.dp))
                                }
                                entries.objects().forEach { e ->
                                    val ip = e.optString("ip", "\u2014")
                                    val agent = e.optString("agent", "\u2014").ifBlank { "\u2014" }
                                    val sec = e.optInt("seconds", 0)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = ip,
                                            color = Color.White,
                                            fontSize = 11.sp,
                                            lineHeight = 14.sp,
                                            fontFamily = FontFamily.Monospace,
                                            maxLines = 1,
                                            modifier = Modifier.width(108.dp)
                                        )
                                        Text(
                                            text = agent,
                                            color = Color(0xFFE4E1DE),
                                            fontSize = 11.sp,
                                            lineHeight = 14.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f).padding(horizontal = 4.dp)
                                        )
                                        Text(
                                            text = formatOnlineDuration(sec),
                                            color = Color(0xFFE4E1DE),
                                            fontSize = 11.sp,
                                            lineHeight = 14.sp,
                                            maxLines = 1,
                                            modifier = Modifier.width(60.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AdminButton("Open Stats") { onOpenStats() }
                    AdminButton("Open Listeners") { onOpenListeners() }
                }
            }
        }
        Spacer(Modifier.height(10.dp))

        // Fill the remaining height so the footer stays at the bottom of short pages.
        Spacer(Modifier.weight(1f))
        // Copyright strip at the bottom of the page (visible only when scrolled to the end).
        AppFooterBar()
    }
}

/** Site .listeners-history card: title row, 24h/12h/6h/2h/1h range chips, legend and the chart. */
@Composable
private fun ListenersHistoryCard(
    history: List<ListenerSample>,
    hours: Int,
    current: Int?,
    s192: Int?,
    s128: Int?,
    onHoursChange: (Int) -> Unit
) {
    val shape = RoundedCornerShape(10.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp)
            .clip(shape)
            .background(Color(20, 16, 17, 200))
            .border(1.dp, Color(255, 229, 218, 26), shape)
            .padding(10.dp)
    ) {
        val now = System.currentTimeMillis() / 1000L
        val since = now - hours * 3600L
        val points = history.filter { it.ts >= since }
        val peak = points.maxOfOrNull { if (it.total.isNaN()) 0f else it.total }?.toInt() ?: 0
        val avg = if (points.isEmpty()) "\u2014" else {
            val sum = points.sumOf { if (it.total.isNaN()) 0.0 else it.total.toDouble() }
            Math.round(sum / points.size).toInt().toString()
        }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            if (maxWidth < 400.dp) {
                Column {
                    ListenersTitle(hours = hours, avg = avg, peak = peak)
                    Spacer(Modifier.height(6.dp))
                    HourRangeChips(hours = hours, onHoursChange = onHoursChange)
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        ListenersTitle(hours = hours, avg = avg, peak = peak)
                    }
                    HourRangeChips(hours = hours, onHoursChange = onHoursChange)
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            LegendItem(Color(0xFFF97316), "Total ${current?.toString() ?: "\u2014"}")
            LegendItem(Color(0xFF38BDF8), "192 kbps ${s192?.toString() ?: "\u2014"}")
            LegendItem(Color(0xFFA3E635), "128 kbps ${s128?.toString() ?: "\u2014"}")
        }
        Spacer(Modifier.height(6.dp))
        ListenersHistoryChart(history = history, hours = hours)
    }
}

@Composable
private fun ListenersTitle(hours: Int, avg: String, peak: Int) {
    Column {
        Text(
            text = "LISTENERS",
            color = Color(0xFFF97519),
            fontSize = 9.sp,
            lineHeight = 12.sp,
            letterSpacing = 1.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Last ${hours}h \u00B7 avg $avg \u00B7 peak $peak",
            color = Color(0xFFFFF6F1),
            fontSize = 13.sp,
            lineHeight = 17.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun HourRangeChips(hours: Int, onHoursChange: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        listOf(24, 12, 6, 2, 1).forEach { h ->
            val selected = h == hours
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(7.dp))
                    .background(if (selected) Color(0xFFB00B0B) else Color(255, 255, 255, 12))
                    .border(
                        1.dp,
                        if (selected) Color(255, 255, 255, 40) else Color(255, 255, 255, 26),
                        RoundedCornerShape(7.dp)
                    )
                    .clickable { onHoursChange(h) }
                    .padding(horizontal = 7.dp, vertical = 5.dp)
            ) {
                Text(
                    text = "${h}h",
                    color = Color.White,
                    fontSize = 10.sp,
                    lineHeight = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun LegendItem(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .width(7.dp)
                .height(7.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(color)
        )
        Spacer(Modifier.width(4.dp))
        Text(text = label, color = Color(0xFFE4E1DE), fontSize = 10.sp, lineHeight = 13.sp)
    }
}

/** Site .analytics-chart: per-day vertical bars of active installs (with a compact caption per 3rd day). */
@Composable
private fun DailyInstallBars(daily: List<JSONObject>) {
    if (daily.isEmpty()) return
    val max = daily.maxOf { it.optInt("active_installs", 0) }.coerceAtLeast(1)
    val shape = RoundedCornerShape(10.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .clip(shape)
            .background(Color(20, 16, 17, 200))
            .border(1.dp, Color(255, 229, 218, 26), shape)
            .padding(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().height(110.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            daily.forEach { day ->
                val available = day.optBoolean("available", false)
                val value = day.optInt("active_installs", 0)
                val frac = if (available) (value.toFloat() / max).coerceIn(0.03f, 1f) else 0f
                Column(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    verticalArrangement = Arrangement.Bottom,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = if (available) value.toString() else "\u2014",
                        color = if (available) Color(0xFFE4E1DE) else Color(0xFF6B6F70),
                        fontSize = 7.sp,
                        lineHeight = 9.sp,
                        maxLines = 1
                    )
                    Spacer(Modifier.height(2.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(frac)
                            .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                            .background(if (available) Color(0xFFF97519) else Color(255, 255, 255, 20))
                    )
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            daily.forEachIndexed { idx, day ->
                val date = day.optString("date", "")
                Text(
                    text = if (idx % 3 == 0 && date.length >= 10) date.substring(5) else "",
                    color = Color(0xFF969C9E),
                    fontSize = 7.sp,
                    lineHeight = 9.sp,
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

/** Multi-series line chart (site renderListenersChart): 800x200 viewport scaled to the card. */
@Composable
private fun ListenersHistoryChart(history: List<ListenerSample>, hours: Int) {
    val now = System.currentTimeMillis() / 1000L
    val since = now - hours * 3600L
    val span = hours * 3600f
    val points = history.filter { it.ts >= since }
    if (points.size < 2) {
        AdminFootnote("Not enough samples yet. Data is collected every 15 seconds while this page is open.")
        return
    }
    val peak = points.maxOf { if (it.total.isNaN()) 0f else it.total }
    val top = maxOf(4f, kotlin.math.ceil(peak / 4f) * 4f)
    val gridColor = Color(255, 255, 255, 30)
    val gridSoft = Color(255, 255, 255, 20)

    Column(Modifier.fillMaxWidth()) {
        Box(modifier = Modifier.fillMaxWidth().height(200.dp)) {
            Canvas(Modifier.fillMaxSize().padding(start = 22.dp)) {
                val w = size.width
                val h = size.height
                // horizontal grid + y labels are drawn as Compose text below, lines here
                for (g in 0..4) {
                    val y = h * (g / 4f)
                    drawLine(gridColor, Offset(0f, y), Offset(w, y), strokeWidth = 1f)
                }
                for (t in 0..6) {
                    val x = w * (t / 6f)
                    drawLine(gridSoft, Offset(x, 0f), Offset(x, h), strokeWidth = 1f)
                }
                val series = listOf(
                    Triple(0, 0xFFF97316.toInt(), { s: ListenerSample -> s.total }),
                    Triple(1, 0xFF38BDF8.toInt(), { s: ListenerSample -> s.s192 }),
                    Triple(2, 0xFFA3E635.toInt(), { s: ListenerSample -> s.s128 })
                )
                for ((_, colorInt, pick) in series) {
                    val path = Path()
                    var pen = false
                    var prevTs = 0L
                    for (s in points) {
                        if (prevTs != 0L && s.ts - prevTs > 900L) pen = false
                        prevTs = s.ts
                        val v = pick(s)
                        if (v.isNaN()) {
                            pen = false
                            continue
                        }
                        val x = ((s.ts - since) / span) * w
                        val y = h - (v / top) * h
                        if (!pen) path.moveTo(x, y) else path.lineTo(x, y)
                        pen = true
                    }
                    drawPath(
                        path = path,
                        color = Color(colorInt),
                        style = Stroke(width = 2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }
            }
            // Y axis labels (top..0)
            Column(
                modifier = Modifier.fillMaxHeight().width(22.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End
            ) {
                for (g in 0..4) {
                    Text(
                        text = Math.round(top - (g / 4f) * top).toString(),
                        color = Color(0xFF969C9E),
                        fontSize = 8.sp,
                        lineHeight = 10.sp
                    )
                }
            }
        }
        Spacer(Modifier.height(2.dp))
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 22.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            for (t in 0..6) {
                Text(
                    text = formatClockHM(since + ((t / 6f) * span).toLong()),
                    color = Color(0xFF969C9E),
                    fontSize = 8.sp,
                    lineHeight = 10.sp
                )
            }
        }
        val last = history.lastOrNull()
        AdminFootnote(
            "Sampled every 15 s \u00B7 last point " +
                (if (last != null) formatClockHMS(last.ts) else "\u2014")
        )
    }
}
