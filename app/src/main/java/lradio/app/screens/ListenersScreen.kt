package lradio.app.screens

import android.graphics.Paint
import android.util.Base64
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import lradio.app.ui.AppFooterBar
import lradio.app.ui.rememberScrollMemory
import lradio.app.ui.rememberRememberedScrollState
private const val STEP_SECONDS = 300L // 5 мин

private data class Bucket(
    val index: Int,
    val tsSec: Long,
    val values: Map<String, Int>, // 192/128 only
    val total: Int,               // total includes hidden channels too
)

private data class LiveClient(
    val streamLabel: String, // "192" or "128"
    val ip: String,
    val player: String,
    val durationSec: Int,
    val updatedAtMs: Long,
)


private data class GeoInfo(
    val countryCode: String,
    val countryName: String,
    val region: String?,
    val city: String?
)

private object GeoCache {
    private data class Entry(val info: GeoInfo, val fetchedAtMs: Long)
    private val map = mutableMapOf<String, Entry>()
    private const val TTL_MS = 24L * 60L * 60L * 1000L // 24h
    private const val MAX_NEW_LOOKUPS_PER_REFRESH = 25 // protect from rate limits

    fun get(ip: String): GeoInfo? {
        val e = map[ip] ?: return null
        return if (System.currentTimeMillis() - e.fetchedAtMs <= TTL_MS) e.info else null
    }

    fun put(ip: String, info: GeoInfo) {
        map[ip] = Entry(info, System.currentTimeMillis())
    }

    fun canLookupMore(currentNew: Int): Boolean = currentNew < MAX_NEW_LOOKUPS_PER_REFRESH
}

private fun isPrivateOrLocalIp(ip: String): Boolean {
    return ip.startsWith("10.") ||
            ip.startsWith("192.168.") ||
            ip.startsWith("127.") ||
            ip.startsWith("0.") ||
            ip.startsWith("169.254.") ||
            ip.matches(Regex("^172\\.(1[6-9]|2\\d|3[0-1])\\..*"))
}

private fun countryFlagEmoji(countryCode: String): String {
    val cc = countryCode.trim().uppercase(Locale.US)
    if (cc.length != 2) return "🏳️"
    val first = cc[0]
    val second = cc[1]
    if (first !in 'A'..'Z' || second !in 'A'..'Z') return "🏳️"
    val base = 0x1F1E6
    val a = base + (first.code - 'A'.code)
    val b = base + (second.code - 'A'.code)
    return String(Character.toChars(a)) + String(Character.toChars(b))
}

private suspend fun fetchGeoInfo(ip: String): GeoInfo? = withContext(Dispatchers.IO) {
    // HTTPS endpoint: https://ipapi.co/{ip}/json/
    try {
        val url = URL("https://ipapi.co/$ip/json/")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 7000
            readTimeout = 7000
            requestMethod = "GET"
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "Lugaradio-Android")
        }
        val body = conn.inputStream.bufferedReader().use { it.readText() }
        conn.disconnect()

        fun findJsonString(key: String): String? {
            val re = Regex("\"$key\"\\s*:\\s*\"(.*?)\"", RegexOption.IGNORE_CASE)
            return re.find(body)?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }
        }

        val cc = findJsonString("country_code") ?: return@withContext null
        val country = findJsonString("country_name") ?: cc
        val region = findJsonString("region")
        val city = findJsonString("city")

        GeoInfo(countryCode = cc, countryName = country, region = region, city = city)
    } catch (_: Exception) {
        null
    }
}

private object PeakCache {
    private var lastFetchedAtMs: Long = 0L
    private var cachedText: String? = null
    private const val TTL_MS = 60_000L

    suspend fun getPeakText(url: String): String = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val current = cachedText
        if (current != null && (now - lastFetchedAtMs) <= TTL_MS) return@withContext current
        val text = URL(url).readText()
        cachedText = text
        lastFetchedAtMs = now
        text
    }
}

/**
 * Stable logic:
 * - Parse only channel lines (ignore head)
 * - Align to 5-min buckets
 * - Seed lastKnown from latest values BEFORE range
 * - Forward-fill missing values inside range (prevents false 0)
 */
private suspend fun buildBuckets(hours: Int): List<Bucket> = withContext(Dispatchers.Default) {
    val text = PeakCache.getPeakText("http://lradio.in/data/peak.txt")

    val allChannels = listOf("192", "128", "256", "64")
    val shownChannels = listOf("192", "128")

    data class Row(val tsAligned: Long, val channel: String, val count: Int)

    val rows = text.lineSequence()
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .mapNotNull { line ->
            val parts = line.split("|")
            if (parts.size < 3) return@mapNotNull null
            val tsRaw = parts[0].toLongOrNull() ?: return@mapNotNull null
            val count = parts[1].toIntOrNull() ?: return@mapNotNull null
            val ch = parts[2].trim()
            if (ch !in allChannels) return@mapNotNull null
            val tsAligned = tsRaw - (tsRaw % STEP_SECONDS)
            Row(tsAligned, ch, count)
        }
        .toList()

    if (rows.isEmpty()) return@withContext emptyList()

    val pointCount = hours * 12 + 1
    val endTs = rows.maxOf { it.tsAligned }
    val startTs = endTs - (pointCount - 1) * STEP_SECONDS

    val byTs = mutableMapOf<Long, MutableMap<String, Int>>()
    for (r in rows) {
        byTs.getOrPut(r.tsAligned) { mutableMapOf() }[r.channel] = r.count
    }

    // Seed from latest values <= startTs
    val lastKnown = mutableMapOf<String, Int>().apply { allChannels.forEach { put(it, 0) } }
    val bestTs = mutableMapOf<String, Long>().apply { allChannels.forEach { put(it, Long.MIN_VALUE) } }

    for (r in rows) {
        if (r.tsAligned <= startTs) {
            val prev = bestTs[r.channel] ?: Long.MIN_VALUE
            if (r.tsAligned >= prev) {
                bestTs[r.channel] = r.tsAligned
                lastKnown[r.channel] = r.count
            }
        }
    }

    val buckets = ArrayList<Bucket>(pointCount)
    for (i in 0 until pointCount) {
        val ts = startTs + i * STEP_SECONDS
        val m = byTs[ts]
        if (m != null) {
            for (ch in allChannels) {
                val v = m[ch]
                if (v != null) lastKnown[ch] = v
            }
        }
        val total = allChannels.sumOf { lastKnown[it] ?: 0 }
        val visible = buildMap { shownChannels.forEach { put(it, lastKnown[it] ?: 0) } }
        buckets.add(Bucket(index = i, tsSec = ts, values = visible, total = total))
    }
    buckets
}

private suspend fun fetchLiveClientsForUrl(streamLabel: String, urlStr: String, limit: Int): List<LiveClient> =
    withContext(Dispatchers.IO) {
        val url = URL(urlStr)
        val conn = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 8000
            readTimeout = 8000
            requestMethod = "GET"
            val auth = "admin:lugaradio"
            val encoded = Base64.encodeToString(auth.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
            setRequestProperty("Authorization", "Basic $encoded")
            setRequestProperty("User-Agent", "Lugaradio-Android")
        }

        val xml = conn.inputStream.bufferedReader().use { it.readText() }
        conn.disconnect()

        // Parse per <listener>...</listener> blocks to keep columns aligned (hostname/useragent/connected).
        val blocks = Regex("<listener>(.*?)</listener>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
            .findAll(xml)
            .map { it.groupValues[1] }
            .toList()

        fun extract(tag: String, src: String): String? {
            val re = Regex("<$tag>(.*?)</$tag>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
            return re.find(src)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() }
        }

        val now = System.currentTimeMillis()
        val out = ArrayList<LiveClient>(minOf(limit, blocks.size))

        for (b in blocks.take(limit)) {
            val ip = extract("hostname", b) ?: continue
            val player = extract("useragent", b) ?: ""
            val connected = extract("connected", b)
                ?: extract("connecttime", b)
                ?: extract("duration", b)
            val durationSec = connected?.toIntOrNull() ?: 0
            out.add(
                LiveClient(
                    streamLabel = streamLabel,
                    ip = ip,
                    player = player,
                    durationSec = durationSec,
                    updatedAtMs = now
                )
            )
        }

        out
    }

private suspend fun fetchAllClients(limitPerStream: Int = 80): List<LiveClient> = withContext(Dispatchers.Default) {
    val a = try {
        fetchLiveClientsForUrl("192", "http://91.200.41.23:8000/admin.cgi?sid=1&mode=viewxml&page=3", limitPerStream)
    } catch (_: Exception) { emptyList() }

    val b = try {
        fetchLiveClientsForUrl("128", "http://91.200.41.23:8002/admin.cgi?sid=1&mode=viewxml&page=3", limitPerStream)
    } catch (_: Exception) { emptyList() }

    a + b
}

@Composable
fun ListenersScreen(onBack: () -> Unit) {
    var hours by remember { mutableIntStateOf(1) }
    var refreshMinutes by remember { mutableIntStateOf(5) }
    var refreshKey by remember { mutableIntStateOf(0) }

    var buckets by remember { mutableStateOf<List<Bucket>>(emptyList()) }
    var clients by remember { mutableStateOf<List<LiveClient>>(emptyList()) }
    val geoByIp = remember { mutableStateMapOf<String, GeoInfo>() }

    var isLoading by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    suspend fun reload() {
        isLoading = true
        errorText = null
        try {
            buckets = buildBuckets(hours)
            clients = try { fetchAllClients(80) } catch (_: Exception) { clients }

            // Geo lookup for listener IPs (country/city). Limited per refresh to avoid rate limits.
            try {
                val uniqueIps = clients.map { it.ip }.distinct()
                var newLookups = 0
                for (ip in uniqueIps) {
                    if (!GeoCache.canLookupMore(newLookups)) break
                    if (isPrivateOrLocalIp(ip)) continue
                    if (geoByIp.containsKey(ip)) continue

                    val cached = GeoCache.get(ip)
                    if (cached != null) {
                        geoByIp[ip] = cached
                        continue
                    }

                    val info = fetchGeoInfo(ip)
                    if (info != null) {
                        GeoCache.put(ip, info)
                        geoByIp[ip] = info
                    }
                    newLookups++
                }
            } catch (_: Exception) {
                // ignore geo errors
            }

            if (buckets.isEmpty()) errorText = "Нет данных для выбранного диапазона."
        } catch (_: Exception) {
            errorText = "Не удалось загрузить данные слушателей."
        } finally {
            isLoading = false
        }
    }

    LaunchedEffect(hours, refreshMinutes, refreshKey) {
        reload()
        while (isActive) {
            delay((refreshMinutes.coerceAtLeast(1) * 60_000).toLong())
            reload()
        }
    }

    // Screen must be TRANSPARENT so parent gradient (red→dark) is visible.
    val plotBg = Color(0xFF3A3A3A) // dark grey plot area like Stats

    val totalColor = Color(0xFF3A78FF)
    val c192 = Color(0xFF9B59FF)
    val c128 = Color(0xFFFF4FA3)
    val channelColors = remember { mapOf("192" to c192, "128" to c128) }

    val scroll = rememberRememberedScrollState(rememberScrollMemory("page.listeners"))

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Transparent)
            .verticalScroll(scroll)
    ) {
        // Back row only (transparent), no title
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(
                onClick = onBack,
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                Spacer(Modifier.width(4.dp))
                Text("Back")
            }
            Spacer(Modifier.weight(1f))
            RefreshDropDown(value = refreshMinutes, onChange = { refreshMinutes = it })
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            TinyTimeButton("1ч", hours == 1, Modifier.weight(1f)) { hours = 1 }
            TinyTimeButton("2ч", hours == 2, Modifier.weight(1f)) { hours = 2 }
            TinyTimeButton("6ч", hours == 6, Modifier.weight(1f)) { hours = 6 }
            TinyTimeButton("12ч", hours == 12, Modifier.weight(1f)) { hours = 12 }
            TinyTimeButton("24ч", hours == 24, Modifier.weight(1f)) { hours = 24 }
        }

        Spacer(Modifier.height(10.dp))

        Text(
            text = "График за последние ${hours} ${pluralHoursRu(hours)}, шаг 5 мин",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(horizontal = 12.dp)
        )

        Spacer(Modifier.height(10.dp))

        if (isLoading) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp))
            Spacer(Modifier.height(10.dp))
        }

        if (errorText != null) {
            Text(
                text = errorText!!,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 12.dp)
            )
            Spacer(Modifier.height(12.dp))
        }

        if (buckets.isNotEmpty()) {
            ListenerChart(
                buckets = buckets,
                totalColor = totalColor,
                channelColors = channelColors,
                plotBackground = plotBg
            )
        } else {
            Text("Нет данных для отображения.", modifier = Modifier.padding(horizontal = 12.dp))
        }

        Spacer(Modifier.height(12.dp))

        ClientsBlockFull(clients = clients, geoByIp = geoByIp, modifier = Modifier.padding(horizontal = 12.dp), summaryBackground = plotBg)

        Spacer(Modifier.height(14.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(onClick = { refreshKey++ }) { Text("Обновить") }
            Spacer(Modifier.weight(1f))
            Text("Кэш: 60с • Авто: ${refreshMinutes} мин", style = MaterialTheme.typography.bodySmall)
        }

        Spacer(Modifier.height(14.dp))

        // Fill the remaining height so the footer stays at the bottom of short pages.
        Spacer(Modifier.weight(1f))
        // Copyright strip at the bottom of the page (visible only when scrolled to the end).
        AppFooterBar()
    }
}

@Composable
private fun TinyTimeButton(text: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val bg = if (selected) Color(0xFFFFD24D) else Color(0xFFFFA94D)
    val fg = Color(0xFF3A2A00)
    Button(
        onClick = onClick,
        modifier = modifier.height(34.dp),
        colors = ButtonDefaults.buttonColors(containerColor = bg, contentColor = fg),
        shape = RoundedCornerShape(8.dp),
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
    ) {
        Text(text, textAlign = TextAlign.Center, maxLines = 1)
    }
}

@Composable
private fun RefreshDropDown(value: Int, onChange: (Int) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val options = listOf(1, 2, 5, 10, 15)

    Box {
        OutlinedButton(
            onClick = { expanded = true },
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
            modifier = Modifier.height(34.dp)
        ) { Text("${value}м") }

        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { v ->
                DropdownMenuItem(
                    text = { Text("${v} мин") },
                    onClick = { expanded = false; onChange(v) }
                )
            }
        }
    }
}

@Composable
private fun ClientsBlockFull(
    clients: List<LiveClient>,
    geoByIp: Map<String, GeoInfo>,
    modifier: Modifier = Modifier,
    summaryBackground: Color
) {
    // Website-like layout:
    // - Summary with counts (192/128/Total) in a dark-grey container (like chart background).
    // - Then per channel table: left column (IP + player), right column (listening time).
    val count192 = clients.count { it.streamLabel == "192" }
    val count128 = clients.count { it.streamLabel == "128" }
    val total = count192 + count128

    Column(modifier = modifier.fillMaxWidth()) {
        // Summary container background should match chart/Stats dark grey
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(summaryBackground, RoundedCornerShape(12.dp))
                .padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            SummaryRow(label = "192 Kbps", value = count192)
            SummaryRow(label = "128 Kbps", value = count128)
            SummaryRow(
                label = "Total",
                value = total,
                isTotal = true
            )
        }

        Spacer(Modifier.height(10.dp))

        if (clients.isEmpty()) {
            Text("Нет данных клиентов.", style = MaterialTheme.typography.bodySmall, color = Color.White)
        } else {
            val groups = clients.groupBy { it.streamLabel }

            listOf("192", "128").forEach { label ->
                val list = groups[label].orEmpty()
                if (list.isNotEmpty()) {
                    Text("Канал $label", style = MaterialTheme.typography.titleSmall, color = Color.White)
                    Spacer(Modifier.height(6.dp))

                    // Alternating row backgrounds like Top40 (light/dark)
                    list.forEachIndexed { idx, c ->
                        ListenerTableRow(ip = c.ip, player = c.player, durationSec = c.durationSec, isEven = idx % 2 == 0, geo = geoByIp[c.ip])
                    }

                    Spacer(Modifier.height(14.dp))
                }
            }
        }
    }
}

@Composable
private fun SummaryRow(label: String, value: Int, isTotal: Boolean = false) {
    val totalBg = Color(0xFF8E2424).copy(alpha = 0.97f) // dark red with 97% opacity
    val bg = if (isTotal) totalBg else Color.Transparent

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(bg)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = Color.White)
        Spacer(Modifier.weight(1f))
        Text(value.toString(), style = MaterialTheme.typography.bodyMedium, color = Color.White)
    }
}

@Composable
private fun ListenerTableRow(ip: String, player: String, durationSec: Int, isEven: Boolean, geo: GeoInfo?) {
    // Match Top40 alternating rows
    val rowBg = if (isEven) Color(0xFFB03232) else Color(0xFFA22A2A)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(rowBg.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.Top
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
            val flag = geo?.countryCode?.let { countryFlagEmoji(it) } ?: "🏳️"
            Text(flag, style = MaterialTheme.typography.bodyMedium, color = Color.White)
            Spacer(Modifier.width(6.dp))
            Text(ip, style = MaterialTheme.typography.bodyMedium, color = Color.White)
        }
        val loc = geo?.let {
            val city = it.city?.takeIf { c -> c.isNotBlank() }
            val country = it.countryName.takeIf { c -> c.isNotBlank() } ?: it.countryCode
            if (city != null) "$city, $country" else country
        }
        if (!loc.isNullOrBlank()) {
            Text(loc, style = MaterialTheme.typography.labelSmall, color = Color.White)
        }
            if (player.isNotBlank()) {
                Text(
                    player,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Text(
            formatDuration(durationSec),
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White,
            textAlign = TextAlign.End,
            modifier = Modifier.widthIn(min = 78.dp)
        )
    }
}

private fun formatDuration(sec: Int): String {
    val s = if (sec < 0) 0 else sec
    val h = s / 3600
    val m = (s % 3600) / 60
    val ss = s % 60
    return String.format(Locale.US, "%d:%02d:%02d", h, m, ss)
}

@Composable
private fun ListenerChart(
    buckets: List<Bucket>,
    totalColor: Color,
    channelColors: Map<String, Color>,
    plotBackground: Color
) {
    val paddingLeft = 48.dp
    val paddingBottom = 28.dp
    val paddingTop = 16.dp
    val paddingRight = 16.dp

    val density = LocalDensity.current
    val shownChannels = listOf("192", "128")
    val maxY = max(1, buckets.maxOf { max(it.total, it.values.values.maxOrNull() ?: 0) })
    val ySteps = 5
    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(260.dp)
            .padding(horizontal = 12.dp)
            .background(plotBackground, RoundedCornerShape(12.dp))
            .padding(8.dp)
    ) {
        Column(Modifier.fillMaxSize()) {

            // Legend ABOVE the drawing area (no overlap)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp)
                    .background(Color.Black.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LegendItem("Total", totalColor)
                LegendItem("192", channelColors["192"] ?: Color.Gray)
                LegendItem("128", channelColors["128"] ?: Color.Gray)
            }

            androidx.compose.foundation.Canvas(
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                val w = size.width
                val h = size.height

                val left = with(density) { paddingLeft.toPx() }
                val right = w - with(density) { paddingRight.toPx() }
                val top = with(density) { paddingTop.toPx() }
                val bottom = h - with(density) { paddingBottom.toPx() }

                val yTick = maxY.toFloat() / ySteps.toFloat()

                val labelPaint = Paint().apply {
                    isAntiAlias = true
                    textSize = with(density) { 11.dp.toPx() }
                    color = android.graphics.Color.LTGRAY
                }

                for (i in 0..ySteps) {
                    val yVal = yTick * i
                    val y = bottom - (yVal / maxY.toFloat()) * (bottom - top)
                    drawLine(Color(0xFF555555), Offset(left, y), Offset(right, y), 1f)
                    drawContext.canvas.nativeCanvas.drawText(trimNumber(yVal), 6f, y + labelPaint.textSize / 3f, labelPaint)
                }

                drawLine(Color(0xFFBBBBBB), Offset(left, top), Offset(left, bottom), 2f)
                drawLine(Color(0xFFBBBBBB), Offset(left, bottom), Offset(right, bottom), 2f)

                val n = buckets.size
                val stepX = if (n <= 1) 0f else (right - left) / (n - 1).toFloat()

                val xPaint = Paint().apply {
                    isAntiAlias = true
                    textSize = with(density) { 11.dp.toPx() }
                    color = android.graphics.Color.LTGRAY
                }

                fun drawXLabel(i: Int, alignEnd: Boolean) {
                    val x = left + i * stepX
                    val label = timeFmt.format(Date(buckets[i].tsSec * 1000L))
                    val textW = xPaint.measureText(label)
                    val drawX = if (alignEnd) (x - textW) else x
                    drawContext.canvas.nativeCanvas.drawText(label, drawX, bottom + 22f, xPaint)
                }

                drawLine(Color(0xFFBBBBBB), Offset(left, bottom), Offset(left, bottom + 6f), 1f)
                drawLine(Color(0xFFBBBBBB), Offset(right, bottom), Offset(right, bottom + 6f), 1f)
                drawXLabel(0, alignEnd = false)
                drawXLabel(n - 1, alignEnd = true)

                fun yFor(v: Int): Float {
                    val norm = v.toFloat() / maxY.toFloat()
                    return bottom - norm * (bottom - top)
                }

                fun drawSeries(values: List<Int>, color: Color) {
                    for (i in 0 until (n - 1)) {
                        val x1 = left + i * stepX
                        val x2 = left + (i + 1) * stepX
                        drawLine(
                            color = color,
                            start = Offset(x1, yFor(values[i])),
                            end = Offset(x2, yFor(values[i + 1])),
                            strokeWidth = 3.5f
                        )
                    }
                }

                drawSeries(buckets.map { it.total }, totalColor)
                for (ch in shownChannels) {
                    drawSeries(buckets.map { it.values[ch] ?: 0 }, channelColors[ch] ?: Color.Gray)
                }
            }
        }
    }
}

@Composable
private fun LegendItem(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).background(color, RoundedCornerShape(2.dp)))
        Spacer(Modifier.width(8.dp))
        Text(label, style = MaterialTheme.typography.bodySmall, color = Color.White)
    }
}

private fun trimNumber(v: Float): String {
    val r = ((v * 10f).toInt()) / 10f
    return if (r == r.toInt().toFloat()) r.toInt().toString() else r.toString()
}

private fun pluralHoursRu(h: Int): String {
    val mod10 = h % 10
    val mod100 = h % 100
    return if (mod100 in 11..14) "часов"
    else when (mod10) {
        1 -> "час"
        2, 3, 4 -> "часа"
        else -> "часов"
    }
}

