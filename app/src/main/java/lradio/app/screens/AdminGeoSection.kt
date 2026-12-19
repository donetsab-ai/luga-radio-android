package lradio.app.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import lradio.app.network.AdminApi
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import lradio.app.ui.AppFooterBar
import lradio.app.ui.rememberScrollMemory
import lradio.app.ui.rememberRememberedScrollState

/**
 * Admin listener geography (site renderAdminGeo): password form + "Run sampler now" link,
 * stat cards (listeners now, countries 24h, samples 24h, cached addresses, lookup queue),
 * last-run and collection footnotes and the per-country list with flags.
 */
private val ADMIN_GEO_TIME_FORMATTER: java.time.format.DateTimeFormatter =
    java.time.format.DateTimeFormatter.ofPattern("HH:mm")

@Composable
internal fun AdminGeoSection(token: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var payload by remember { mutableStateOf<JSONObject?>(null) }
    var countries by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var source by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }
    var status by remember { mutableStateOf("") }
    var reload by remember { mutableStateOf(0) }
    var password by remember { mutableStateOf("") }

    LaunchedEffect(reload) {
        loading = true
        val res = runCatching { AdminApi.getTools(context, "geo", token = token) }.getOrNull()
        val j = res?.json
        if (res == null || j == null || !j.optBoolean("ok", false)) {
            status = res?.let { AdminApi.errorMessage(it) } ?: "Failed to load geography"
        } else {
            payload = j
            countries = j.optJSONObject("data")?.optJSONArray("countries").objects()
            source = j.optString("password_source")
        }
        loading = false
    }

    fun post(body: JSONObject, okMessage: String) {
        status = "Saving\u2026"
        scope.launch {
            val res = runCatching { AdminApi.postTools(context, body, token) }.getOrNull()
            val j = res?.json
            if (res == null || j == null || !j.optBoolean("ok", false)) {
                status = res?.let { AdminApi.errorMessage(it) } ?: "Request failed"
            } else {
                status = okMessage
                reload++
            }
        }
    }

    val sourceText = when (source) {
        "env" -> "Password comes from the LRADIO_SHOUTCAST_PASSWORD environment variable."
        "file" -> "Password is stored in data/shoutcast_admin.txt."
        else -> "Using the built-in default password. Save the current one if the stream host changes it."
    }

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberRememberedScrollState(rememberScrollMemory("admin.geo")))) {
        AdminPanel("Listener geography") {
            if (loading) AdminLoaderText()
            AdminStatusText(status)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                AdminButton(text = "Clear data", danger = true) {
                    post(JSONObject().put("action", "geo_purge"), "Geography data cleared")
                }
            }
            Text(
                text = "Stream admin password (user \u201Cadmin\u201D)",
                color = Color(0xFFC0B4B1),
                fontSize = 11.sp,
                lineHeight = 14.sp
            )
            AdminField(value = password, onChange = { password = it }, label = "admin.cgi password")
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AdminButton(text = "Save password") {
                    val value = password.trim()
                    val message = if (value.isEmpty()) {
                        "Password cleared, the built-in default is used."
                    } else {
                        "Password saved. Run the sampler to check it."
                    }
                    post(JSONObject().put("action", "geo_password").put("password", value), message)
                    password = ""
                }
                Text(
                    text = "Run sampler now",
                    color = Color(0xFFF97519),
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable {
                        runCatching {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse("http://lradio.in/new/geo_sampler.php"))
                            )
                        }
                    }
                )
            }
            AdminFootnote(sourceText)
            val data = payload?.optJSONObject("data")
            val cards = listOf(
                "Listeners now" to (data?.optInt("current_total", 0) ?: 0),
                "Countries (24 h)" to (data?.optInt("countries_24h", 0) ?: 0),
                "Samples (24 h)" to (data?.optInt("samples_24h", 0) ?: 0),
                "Cached addresses" to (payload?.optInt("cache_rows", 0) ?: 0),
                "Lookup queue" to (payload?.optInt("pending_rows", 0) ?: 0)
            )
            Spacer(Modifier.height(6.dp))
            cards.chunked(3).forEach { rowCards ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowCards.forEach { (label, value) ->
                        AdminStatCard(label = label, value = value, modifier = Modifier.weight(1f))
                    }
                    repeat(3 - rowCards.size) { Spacer(Modifier.weight(1f)) }
                }
            }

            val lastRun = payload?.optJSONObject("last_run")
            val lastRunText = if (lastRun != null) {
                val whenText = try {
                    ADMIN_GEO_TIME_FORMATTER
                        .format(java.time.Instant.ofEpochSecond(lastRun.optLong("time", 0L)).atZone(java.time.ZoneId.systemDefault()))
                } catch (_: Throwable) {
                    ""
                }
                val ok = lastRun.optBoolean("ok", false)
                val detail = lastRun.optString("detail").ifBlank {
                    if (ok) "collected" else "unknown reason"
                }
                "Last run: $whenText \u2014 " + (if (ok) "ok, $detail" else "failed, $detail")
            } else {
                "No run recorded yet. Collection runs inside listeners_sampler.php every 5 minutes."
            }
            AdminFootnote(lastRunText)
            AdminFootnote(
                "Collected by listeners_sampler.php (at most every 5 minutes; geo_sampler.php is " +
                    "only for manual runs). Addresses are cached for 30 days; hourly totals are kept " +
                    "7 days. Raw addresses never appear on the site."
            )

            Spacer(Modifier.height(4.dp))
            if (countries.isEmpty()) {
                Text(
                    text = "No located listeners yet. The first samples appear a few minutes after the cron starts.",
                    color = Color.White.copy(alpha = 0.75f),
                    fontSize = 12.sp,
                    lineHeight = 15.sp,
                    modifier = Modifier.padding(vertical = 6.dp)
                )
            }
            countries.forEach { c ->
                val countryCode = c.optString("cc").ifBlank { c.optString("country") }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AdminFlag(cc = countryCode)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = c.optString("country").ifBlank { c.optString("cc") },
                        color = Color(0xFFFFF6F1),
                        fontSize = 13.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "${c.optInt("current", 0)} now \u00B7 ${c.optInt("today", 0)} / 24 h",
                        color = Color(0xFFC0B4B1),
                        fontSize = 12.sp,
                        lineHeight = 15.sp,
                        maxLines = 1
                    )
                }
                HorizontalDivider(color = Color.White.copy(alpha = 0.07f), thickness = 1.dp)
            }
        }
        Spacer(Modifier.height(10.dp))

        // Fill the remaining height so the footer stays at the bottom of short pages.
        Spacer(Modifier.weight(1f))
        // Copyright strip at the bottom of the page (visible only when scrolled to the end).
        AppFooterBar()
    }
}
