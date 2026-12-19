package lradio.app.screens

import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import lradio.app.network.AdminApi
import org.json.JSONObject
import lradio.app.ui.AppFooterBar
import lradio.app.ui.rememberScrollMemory
import lradio.app.ui.rememberRememberedScrollState

private val BATTLE_ERRORS = mapOf(
    "invalid_battle" to "Enter two different tracks, a title and valid dates.",
    "invalid_schedule" to "The scheduled battle must end in the future.",
    "schedule_overlap" to "This time overlaps another scheduled or active battle.",
    "battle_locked" to "Started battles cannot be edited or activated, and completed battles cannot be cancelled.",
    "battle_not_found" to "This battle no longer exists.",
    "manual_battle_exists" to "An administrator battle is already set for today.",
    "catalog_unavailable" to "The track catalogue is unavailable or has fewer than two different tracks.",
    "storage_unavailable" to "Battle storage is unavailable or not writable.",
    "storage_corrupt" to "Battle storage data could not be read."
)

internal fun battleError(res: lradio.app.network.SiteApi.JsonResponse?): String {
    val code = res?.json?.optString("error").orEmpty()
    return BATTLE_ERRORS[code] ?: (res?.let { AdminApi.errorMessage(it) } ?: "Request failed")
}

/**
 * Admin Track Battles (site renderAdminTrackBattles): battle editor (title, two tracks with
 * catalogue quick pick, start/end, draft/scheduled), battles list with votes and per-battle
 * actions, and the track nominations queue with moderation buttons.
 */
@Composable
internal fun AdminBattlesSection(token: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var data by remember { mutableStateOf<JSONObject?>(null) }
    var loading by remember { mutableStateOf(true) }
    var status by remember { mutableStateOf("") }
    var reload by remember { mutableStateOf(0) }
    var busy by remember { mutableStateOf(false) }

    var fId by remember { mutableStateOf("") }
    var fNominationId by remember { mutableStateOf("") }
    var fTitle by remember { mutableStateOf("Track Battle of the Day") }
    var aSource by remember { mutableStateOf("") }
    var aArtist by remember { mutableStateOf("") }
    var aTitle by remember { mutableStateOf("") }
    var aGenre by remember { mutableStateOf("") }
    var aCover by remember { mutableStateOf("") }
    var bSource by remember { mutableStateOf("") }
    var bArtist by remember { mutableStateOf("") }
    var bTitle by remember { mutableStateOf("") }
    var bGenre by remember { mutableStateOf("") }
    var bCover by remember { mutableStateOf("") }
    var fStarts by remember { mutableStateOf("") }
    var fEnds by remember { mutableStateOf("") }
    var fStatus by remember { mutableStateOf("draft") }

    var nQuery by remember { mutableStateOf("") }
    var nStatus by remember { mutableStateOf("") }
    var nSort by remember { mutableStateOf("queue") }

    LaunchedEffect(reload) {
        loading = true
        val res = runCatching { AdminApi.getTools(context, "track_battles", token = token) }.getOrNull()
        val j = res?.json
        if (res == null || j == null || !j.optBoolean("ok", false)) {
            status = res?.let { AdminApi.errorMessage(it) } ?: "Failed to load battles"
        } else {
            data = j
            if (fStarts.isBlank()) fStarts = j.optString("default_starts_at")
            if (fEnds.isBlank()) fEnds = j.optString("default_ends_at")
        }
        loading = false
    }

    fun action(body: JSONObject, okMessage: String) {
        if (busy) return
        busy = true
        scope.launch {
            val res = runCatching { AdminApi.postTools(context, body, token) }.getOrNull()
            busy = false
            if (res == null || !res.isOk()) {
                status = battleError(res)
            } else {
                status = okMessage
                reload++
            }
        }
    }
    fun clearForm() {
        fId = ""
        fNominationId = ""
        fTitle = "Track Battle of the Day"
        aSource = ""; aArtist = ""; aTitle = ""; aGenre = ""; aCover = ""
        bSource = ""; bArtist = ""; bTitle = ""; bGenre = ""; bCover = ""
        fStarts = data?.optString("default_starts_at").orEmpty()
        fEnds = data?.optString("default_ends_at").orEmpty()
        fStatus = "draft"
    }

    fun submitBattle() {
        val body = JSONObject()
            .put("action", "battle_save")
            .put("id", fId)
            .put("nomination_id", fNominationId)
            .put("title", fTitle.trim())
            .put("starts_at", fStarts.trim())
            .put("ends_at", fEnds.trim())
            .put("status", fStatus)
            .put(
                "track_a",
                JSONObject()
                    .put("source", aSource.trim())
                    .put("artist", aArtist.trim())
                    .put("title", aTitle.trim())
                    .put("genre", aGenre.trim())
                    .put("cover", aCover.trim())
            )
            .put(
                "track_b",
                JSONObject()
                    .put("source", bSource.trim())
                    .put("artist", bArtist.trim())
                    .put("title", bTitle.trim())
                    .put("genre", bGenre.trim())
                    .put("cover", bCover.trim())
            )
        action(body, "Track Battle saved.")
    }

    fun fillTrack(prefixIsA: Boolean, item: JSONObject) {
        if (prefixIsA) {
            aSource = item.optString("source")
            aArtist = item.optString("artist")
            aTitle = item.optString("title")
            aGenre = item.optString("genre")
            aCover = item.optString("cover")
        } else {
            bSource = item.optString("source")
            bArtist = item.optString("artist")
            bTitle = item.optString("title")
            bGenre = item.optString("genre")
            bCover = item.optString("cover")
        }
    }

    val battles = data?.optJSONArray("battles").objects()
    val catalog = data?.optJSONArray("catalog").objects()
    val nominations = data?.optJSONArray("nominations").objects()

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberRememberedScrollState(rememberScrollMemory("admin.battles")))) {
        AdminPanel("Track Battles") {
            if (loading) AdminLoaderText()
            AdminStatusText(status)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                AdminButton(text = "Generate random battle", enabled = !busy) {
                    action(JSONObject().put("action", "battle_generate"), "Random battle generated")
                }
            }
            if (data != null && !data!!.optBoolean("catalog_available", true)) {
                Text(
                    text = "The music catalogue is unavailable. You can still add custom track details.",
                    color = Color(0xFFFFD0AE),
                    fontSize = 11.sp,
                    lineHeight = 14.sp
                )
            }
            Text(
                text = if (fId.isBlank()) "New battle" else "Edit battle ($fId)",
                color = Color(0xFFFFF6F1),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 4.dp)
            )
            AdminField(value = fTitle, onChange = { fTitle = it.take(120) }, label = "Battle title")
            BattleTrackBlock(
                label = "Track A",
                catalog = catalog,
                artist = aArtist,
                onArtist = { aArtist = it },
                title = aTitle,
                onTitle = { aTitle = it },
                genre = aGenre,
                onGenre = { aGenre = it },
                cover = aCover,
                onCover = { aCover = it },
                onPick = { item -> fillTrack(true, item) }
            )
            BattleTrackBlock(
                label = "Track B",
                catalog = catalog,
                artist = bArtist,
                onArtist = { bArtist = it },
                title = bTitle,
                onTitle = { bTitle = it },
                genre = bGenre,
                onGenre = { bGenre = it },
                cover = bCover,
                onCover = { bCover = it },
                onPick = { item -> fillTrack(false, item) }
            )
            AdminField(value = fStarts, onChange = { fStarts = it }, label = "Starts (Nicosia, YYYY-MM-DDTHH:MM)")
            AdminField(value = fEnds, onChange = { fEnds = it }, label = "Ends (Nicosia, YYYY-MM-DDTHH:MM)")
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                AdminFilterChip(label = "Draft", selected = fStatus == "draft") { fStatus = "draft" }
                AdminFilterChip(label = "Schedule / Publish", selected = fStatus == "scheduled") { fStatus = "scheduled" }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AdminButton(text = if (busy) "Saving\u2026" else "Save battle", enabled = !busy) { submitBattle() }
                Text(
                    text = "Clear form",
                    color = Color(0xFFF97519),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .padding(vertical = 8.dp)
                        .then(Modifier)
                        .clickable { clearForm() }
                )
                if (fId.isNotBlank()) {
                    Text(
                        text = "Cancel edit",
                        color = Color(0xFFC0B4B1),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clickable { clearForm() }
                            .padding(vertical = 8.dp)
                    )
                }
            }
            Text(
                text = "Battles (${battles.size})",
                color = Color(0xFFFFF6F1),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 10.dp)
            )
            var confirmDeleteId by remember { mutableStateOf("") }
            if (!loading && battles.isEmpty()) {
                Text(
                    text = "No Track Battles have been created.",
                    color = Color.White.copy(alpha = 0.75f),
                    fontSize = 12.sp
                )
            }
            battles.forEach { rec ->
                val b = rec.optJSONObject("battle") ?: return@forEach
                val id = b.optString("battle_id")
                val ta = b.optJSONObject("track_a")
                val tb = b.optJSONObject("track_b")
                val stLabel = rec.optString("status")
                val editable = (stLabel == "draft" || stLabel == "scheduled") && rec.optInt("total_votes", 0) == 0
                val leader = when (b.optString("leader")) {
                    "a" -> "A leads"
                    "b" -> "B leads"
                    "draw" -> "Draw"
                    else -> "No votes"
                }
                val summaryA = (ta?.optString("artist").orEmpty() + " \u2014 " + ta?.optString("title").orEmpty()).trim(' ', '\u2014')
                val summaryB = (tb?.optString("artist").orEmpty() + " \u2014 " + tb?.optString("title").orEmpty()).trim(' ', '\u2014')
                AdminRow(
                    title = "$summaryA vs $summaryB",
                    subtitle = listOf(
                        b.optString("date").ifBlank { "Unscheduled" },
                        (if (rec.optBoolean("automatic", false)) "Automatic" else ""),
                        stLabel
                    ).filter { it.isNotBlank() }.joinToString(" \u00B7 ") +
                        "\nA ${rec.optInt("votes_a", 0)} \u00B7 B ${rec.optInt("votes_b", 0)} \u00B7 Total ${rec.optInt("total_votes", 0)} \u00B7 " +
                        "${b.optString("track_a_percent")}% / ${b.optString("track_b_percent")}% \u00B7 $leader"
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (editable) {
                            AdminIconButton(Icons.Filled.Edit, "Edit battle", enabled = !busy) {
                                fId = id
                                fNominationId = rec.optString("nomination_id")
                                fTitle = b.optString("title")
                                aSource = rec.optString("track_a_source")
                                bSource = rec.optString("track_b_source")
                                aArtist = ta?.optString("artist").orEmpty()
                                aTitle = ta?.optString("title").orEmpty()
                                aGenre = ta?.optString("genre").orEmpty()
                                aCover = ta?.optString("cover").orEmpty()
                                bArtist = tb?.optString("artist").orEmpty()
                                bTitle = tb?.optString("title").orEmpty()
                                bGenre = tb?.optString("genre").orEmpty()
                                bCover = tb?.optString("cover").orEmpty()
                                fStarts = b.optString("starts_at").replace(" ", "T").take(16)
                                fEnds = b.optString("ends_at").replace(" ", "T").take(16)
                                fStatus = if (stLabel == "draft") "draft" else "scheduled"
                                status = "Editing battle $id"
                            }
                            AdminIconButton(Icons.Filled.PlayArrow, "Activate now", enabled = !busy) {
                                action(JSONObject().put("action", "battle_activate").put("id", id), "Battle activated.")
                            }
                        }
                        if (stLabel == "scheduled" || stLabel == "active") {
                            AdminIconButton(Icons.Filled.Close, "Cancel battle", danger = true, enabled = !busy) {
                                action(JSONObject().put("action", "battle_cancel").put("id", id), "Battle cancelled.")
                            }
                        }
                        AdminIconButton(Icons.Filled.Delete, "Delete battle", danger = true, enabled = !busy) {
                            confirmDeleteId = id
                        }
                    }
                }
                if (confirmDeleteId == id) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Delete this battle and its votes?",
                            color = Color(0xFFFFD0AE),
                            fontSize = 11.sp
                        )
                        AdminButton(text = "Confirm", danger = true, enabled = !busy) {
                            confirmDeleteId = ""
                            action(JSONObject().put("action", "battle_delete").put("id", id), "Track Battle deleted.")
                        }
                        AdminButton(text = "Cancel", enabled = !busy) { confirmDeleteId = "" }
                    }
                }
            }
            Text(
                text = "Track Nominations (${nominations.size})",
                color = Color(0xFFFFF6F1),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 12.dp)
            )
            AdminField(value = nQuery, onChange = { nQuery = it }, label = "Search artist or title")
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AdminFilterChip("All", nStatus.isEmpty()) { nStatus = "" }
                AdminFilterChip("Pending", nStatus == "pending") { nStatus = "pending" }
                AdminFilterChip("Shortlisted", nStatus == "shortlisted") { nStatus = "shortlisted" }
                AdminFilterChip("Used in Battle", nStatus == "used") { nStatus = "used" }
                AdminFilterChip("Rejected", nStatus == "rejected") { nStatus = "rejected" }
            }
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AdminFilterChip("Automatic queue", nSort == "queue") { nSort = "queue" }
                AdminFilterChip("Most nominated", nSort == "popular") { nSort = "popular" }
                AdminFilterChip("Latest nominated", nSort == "date") { nSort = "date" }
                AdminFilterChip("Artist A\u2013Z", nSort == "artist") { nSort = "artist" }
                AdminFilterChip("Title A\u2013Z", nSort == "title") { nSort = "title" }
            }

            val shownNoms = remember(nominations, nQuery, nStatus, nSort) {
                var items = nominations
                if (nStatus.isNotBlank()) items = items.filter { it.optString("status") == nStatus }
                val q = nQuery.lowercase().trim()
                if (q.isNotEmpty()) {
                    items = items.filter { (it.optString("artist") + " " + it.optString("title")).lowercase().contains(q) }
                }
                when (nSort) {
                    "queue" -> items.sortedWith(
                        compareBy<JSONObject> { if (it.optInt("queue_position", 0) == 0) Int.MAX_VALUE else it.optInt("queue_position", 0) }
                            .thenByDescending { it.optLong("last_nominated_at", 0L) }
                    )
                    "artist" -> items.sortedBy { it.optString("artist").lowercase() }
                    "title" -> items.sortedBy { it.optString("title").lowercase() }
                    "date" -> items.sortedByDescending { it.optLong("last_nominated_at", 0L) }
                    else -> items.sortedWith(
                        compareByDescending<JSONObject> { it.optInt("unique_nominations", 0) }
                            .thenByDescending { it.optLong("last_nominated_at", 0L) }
                    )
                }
            }
            if (shownNoms.isEmpty()) {
                Text(
                    text = "No track nominations found.",
                    color = Color.White.copy(alpha = 0.75f),
                    fontSize = 12.sp
                )
            }
            shownNoms.forEach { item ->
                val nid = item.optString("id")
                val st = item.optString("status")
                val approved = item.optBoolean("approved", false)
                val queuePos = item.optInt("queue_position", 0)
                val label = (if (st == "used") "Used in Battle" else st.replaceFirstChar { it.uppercase() }) +
                    (if (approved && st == "pending") " \u00B7 Approved" else "") +
                    (if (queuePos > 0) " \u00B7 Automatic queue #$queuePos" else "") +
                    " \u00B7 ${item.optInt("unique_nominations", 0)} unique nomination(s)"
                AdminRow(
                    title = item.optString("artist") + " \u2014 " + item.optString("title"),
                    subtitle = label
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (st == "pending" && !approved) {
                            AdminIconButton(Icons.Filled.Check, "Approve and add to automatic queue", enabled = !busy) {
                                action(
                                    JSONObject().put("action", "nomination_approve").put("nomination_id", nid),
                                    "Track approved and added to the automatic queue."
                                )
                            }
                        }
                        if (st == "pending") {
                            AdminIconButton(Icons.Filled.Star, "Add to shortlist", enabled = !busy) {
                                action(
                                    JSONObject().put("action", "nomination_status")
                                        .put("nomination_id", nid).put("status", "shortlisted"),
                                    "Track added to the automatic queue."
                                )
                            }
                        }
                        if (st == "pending" || st == "shortlisted") {
                            AdminIconButton(Icons.Filled.Close, "Reject nomination", danger = true, enabled = !busy) {
                                action(
                                    JSONObject().put("action", "nomination_status")
                                        .put("nomination_id", nid).put("status", "rejected"),
                                    "Nomination rejected."
                                )
                            }
                        }
                        if (st == "rejected") {
                            AdminIconButton(Icons.Filled.Refresh, "Restore nomination", enabled = !busy) {
                                action(
                                    JSONObject().put("action", "nomination_status")
                                        .put("nomination_id", nid).put("status", "pending"),
                                    "Nomination restored."
                                )
                            }
                        }
                        if (st != "used") {
                            AdminIconButton(Icons.Filled.Add, "Add to new battle", enabled = !busy) {
                                val targetA = aSource.isBlank() || bSource.isNotBlank()
                                fNominationId = nid
                                if (targetA) {
                                    aSource = item.optString("source")
                                    aArtist = item.optString("artist")
                                    aTitle = item.optString("title")
                                    aGenre = item.optString("genre")
                                    aCover = item.optString("cover")
                                } else {
                                    bSource = item.optString("source")
                                    bArtist = item.optString("artist")
                                    bTitle = item.optString("title")
                                    bGenre = item.optString("genre")
                                    bCover = item.optString("cover")
                                }
                                status = "Nomination added to " + (if (targetA) "Track A" else "Track B") + "."
                            }
                        }
                        AdminIconButton(Icons.Filled.Delete, "Delete nomination", danger = true, enabled = !busy) {
                            action(
                                JSONObject().put("action", "nomination_delete").put("nomination_id", nid),
                                "Track nomination deleted."
                            )
                        }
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

@Composable
private fun BattleTrackBlock(
    label: String,
    catalog: List<JSONObject>,
    artist: String,
    onArtist: (String) -> Unit,
    title: String,
    onTitle: (String) -> Unit,
    genre: String,
    onGenre: (String) -> Unit,
    cover: String,
    onCover: (String) -> Unit,
    onPick: (JSONObject) -> Unit
) {
    var q by remember { mutableStateOf("") }
    Text(
        text = label,
        color = Color(0xFFFFD0AE),
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(top = 6.dp)
    )
    if (catalog.isNotEmpty()) {
        AdminField(value = q, onChange = { q = it }, label = "Find $label in the catalogue")
        val matches = remember(catalog, q) {
            val needle = q.lowercase().trim()
            if (needle.isEmpty()) emptyList()
            else catalog
                .filter { (it.optString("artist") + " " + it.optString("title")).lowercase().contains(needle) }
                .take(6)
        }
        if (matches.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                matches.forEach { item ->
                    AdminFilterChip(
                        label = item.optString("artist") + " \u2014 " + item.optString("title"),
                        selected = false
                    ) {
                        onPick(item)
                        q = ""
                    }
                }
            }
        }
    }
    AdminField(value = artist, onChange = onArtist, label = "$label artist")
    AdminField(value = title, onChange = onTitle, label = "$label title")
    AdminField(value = genre, onChange = onGenre, label = "$label genre")
    AdminField(value = cover, onChange = onCover, label = "$label cover URL (optional)")
}
