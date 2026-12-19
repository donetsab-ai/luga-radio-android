package lradio.app.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import lradio.app.network.AdminApi
import lradio.app.network.SiteApi
import org.json.JSONObject
import lradio.app.ui.AppFooterBar
import lradio.app.ui.rememberScrollMemory
import lradio.app.ui.rememberRememberedScrollState

/**
 * Admin track base (site renderAdminTracks): search + status filter, sortable columns,
 * pagination, per-track activate/deactivate and the "Update Base" / "Update podcast" scans.
 */
@Composable
internal fun AdminTracksSection(token: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var tracks by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var total by remember { mutableStateOf(0) }
    var offset by remember { mutableStateOf(0) }
    var limit by remember { mutableStateOf(50) }
    var activeTotal by remember { mutableStateOf(0) }
    var inactiveTotal by remember { mutableStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    var status by remember { mutableStateOf("") }
    var reload by remember { mutableStateOf(0) }
    var query by remember { mutableStateOf("") }
    var submittedQuery by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("all") }
    var sort by remember { mutableStateOf("name") }
    var dir by remember { mutableStateOf("asc") }

    LaunchedEffect(reload, filter, sort, dir, offset, submittedQuery) {
        loading = true
        val q = "&filter=$filter&sort=$sort&dir=$dir&offset=$offset&q=${SiteApi.enc(submittedQuery)}"
        val res = runCatching { AdminApi.getTools(context, "tracks", q, token = token) }.getOrNull()
        val j = res?.json
        if (res == null || j == null || !j.optBoolean("ok", false)) {
            status = res?.let { AdminApi.errorMessage(it) } ?: "Failed to load track base"
        } else {
            tracks = j.optJSONArray("tracks").objects()
            total = j.optInt("total", tracks.size)
            offset = j.optInt("offset", offset)
            limit = j.optInt("limit", limit).coerceAtLeast(1)
            activeTotal = j.optInt("active_total", activeTotal)
            inactiveTotal = j.optInt("inactive_total", inactiveTotal)
        }
        loading = false
    }

    fun action(body: JSONObject, okMessage: String) {
        scope.launch {
            val res = runCatching { AdminApi.postTools(context, body, token) }.getOrNull()
            val j = res?.json
            if (res == null || j == null || !j.optBoolean("ok", false)) {
                status = res?.let { AdminApi.errorMessage(it) } ?: "Request failed"
            } else {
                val files = j.optJSONArray("files")?.let { arr ->
                    (0 until arr.length()).map { arr.optString(it) }.filter { it.isNotBlank() }
                }.orEmpty()
                status = if (files.isEmpty()) okMessage
                else okMessage + " (${files.size}): " + files.take(12).joinToString(", ")
                reload++
            }
        }
    }

    fun toggleSort(key: String) {
        if (sort == key) {
            dir = if (dir == "asc") "desc" else "asc"
        } else {
            sort = key
            dir = "asc"
        }
        offset = 0
    }
    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberRememberedScrollState(rememberScrollMemory("admin.tracks")))) {
        AdminPanel("Track base") {
            if (loading) AdminLoaderText()
            AdminStatusText(status)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AdminButton(text = "Update Base") {
                    action(JSONObject().put("action", "scan_tracks"), "Track base rescanned")
                }
                AdminButton(text = "Update podcast") {
                    action(JSONObject().put("action", "scan_podcasts"), "Podcast base rescanned")
                }
            }
            AdminFootnote(
                "$activeTotal active \u00B7 $inactiveTotal inactive. Inactive records keep their likes " +
                    "but are skipped by rotation, search and the cover finder."
            )
            AdminField(value = query, onChange = { query = it }, label = "Filter by artist, title or genre")
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AdminFilterChip("All tracks", filter == "all") { filter = "all"; offset = 0 }
                AdminFilterChip("Active only", filter == "active") { filter = "active"; offset = 0 }
                AdminFilterChip("Inactive only", filter == "inactive") { filter = "inactive"; offset = 0 }
                AdminButton(text = "Apply") {
                    submittedQuery = query.trim()
                    offset = 0
                    reload++
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf(
                    "name" to "Track",
                    "genre" to "Genre",
                    "likes" to "Likes",
                    "added" to "Added",
                    "status" to "Status"
                ).forEach { (key, label) ->
                    val arrow = if (sort == key) (if (dir == "asc") " \u2191" else " \u2193") else ""
                    AdminFilterChip("$label$arrow", sort == key) { toggleSort(key) }
                }
            }
            Spacer(Modifier.height(4.dp))
            if (!loading && tracks.isEmpty()) {
                Text(
                    text = "No tracks match this filter.",
                    color = Color.White.copy(alpha = 0.75f),
                    fontSize = 12.sp
                )
            }
            tracks.forEach { t ->
                val name = t.optString("name")
                val active = t.optInt("active", 1) == 1 || t.optBoolean("active", false)
                val genre = t.optString("genre").ifBlank { "\u2014" }
                val added = formatAdminDate(t.optLong("added", 0L)).substringBefore(" ")
                AdminRow(
                    title = name.replace(Regex("(?i)\\.mp3$"), ""),
                    subtitle = listOf(
                        genre,
                        "\u2665 ${t.optInt("likes", 0)}",
                        added.ifBlank { "\u2014" },
                        if (active) "active" else "inactive"
                    ).joinToString(" \u00B7 ")
                ) {
                    AdminButton(
                        text = if (active) "Deactivate" else "Activate",
                        danger = active
                    ) {
                        action(
                            JSONObject().put("action", "track_state").put("name", name).put("active", if (active) 0 else 1),
                            if (active) "Track marked inactive." else "Track activated."
                        )
                    }
                }
            }
            if (total > 0) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    AdminButton(text = "Previous", enabled = offset > 0 && !loading) {
                        offset = (offset - limit).coerceAtLeast(0)
                    }
                    Text(
                        text = "${offset + 1}\u2013${offset + tracks.size} of $total",
                        color = Color(0xFF858B8D),
                        fontSize = 10.sp
                    )
                    AdminButton(text = "Next", enabled = offset + tracks.size < total && !loading) {
                        offset += limit
                    }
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
