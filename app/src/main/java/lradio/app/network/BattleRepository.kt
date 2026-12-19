package lradio.app.network

import android.content.Context
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/** Track Battle (site: track_battles_api.php / track_nominations_api.php, 7.12). */

data class BattleTrack(
    val artist: String,
    val title: String,
    val genre: String,
    val cover: String
) {
    val displayName: String
        get() = listOf(artist, title).filter { it.isNotBlank() }.joinToString(" - ")
}

data class BattleInfo(
    val battleId: String,
    val title: String,
    val date: String,
    val trackA: BattleTrack,
    val trackB: BattleTrack,
    val percentA: Int,
    val percentB: Int,
    val hasVotes: Boolean,
    val leader: String,
    val status: String,
    val canVote: Boolean,
    val userVoted: Boolean,
    val votedTrack: String,
    val startsAt: Long,
    val endsAt: Long
)

data class BattleDetails(
    val battle: BattleInfo?,
    val yesterday: BattleInfo?,
    val csrfToken: String,
    val error: String?
)

data class BattleVoteResult(
    val ok: Boolean,
    val battle: BattleInfo? = null,
    val error: String? = null
)

data class BattleHistoryPage(
    val items: List<BattleInfo>,
    val page: Int,
    val hasMore: Boolean,
    val error: String? = null
)

data class NominationTrack(
    val id: String,
    val artist: String,
    val title: String,
    val genre: String,
    val previewUrl: String,
    val previewName: String
)

data class NominationSearchResult(
    val results: List<NominationTrack>,
    val csrfToken: String,
    val error: String? = null
)

data class NominationResult(val ok: Boolean, val error: String? = null)

object BattleRepository {
    private fun absoluteCover(raw: String): String {
        val c = raw.trim()
        if (c.isBlank()) return ""
        if (c.startsWith("http://") || c.startsWith("https://")) return SiteApi.httpLradio(c)
        // "assets/img/..." lives under /new/ (site root), other relative paths (img/covers/...) under the root.
        return if (c.startsWith("assets/")) {
            SiteApi.SITE_BASE_HTTP + c.trimStart('/')
        } else {
            SiteApi.siteAbsoluteUrl(c)
        }
    }

    /** Cover + audio URL parsed from the site's track page (`index.php?page=track&t=<name>`). */
    data class TrackMedia(val coverUrl: String?, val audioUrl: String?)

    // Bounded LRU: entries are small, but the map used to grow for every track ever opened.
    private val mediaCache = java.util.Collections.synchronizedMap(
        object : java.util.LinkedHashMap<String, String>(128, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?): Boolean =
                size > 512
        }
    )
    private const val MEDIA_NONE = "-"

    private val MP3_EXT_REGEX = Regex("(?i)\\.mp3$")
    private val DATA_COVER_REGEX = Regex("data-cover=\"([^\"]+)\"")
    private val DATA_AUDIO_REGEX = Regex("data-url=\"([^\"]*mp3_lradio[^\"]*)\"")

    /**
     * Resolves the real cover and audio URL of a track the same way the site does on its track
     * page (`data-cover` / `data-url` attributes). Cached in memory per track (incl. misses).
     */
    suspend fun trackMedia(displayName: String): TrackMedia {
        val clean = displayName.trim().replace(MP3_EXT_REGEX, "").trim()
        if (clean.isBlank()) return TrackMedia(null, null)
        val key = clean.lowercase()
        val cached = mediaCache[key]
        if (cached != null) {
            if (cached == MEDIA_NONE) return TrackMedia(null, null)
            val parts = cached.split("|", limit = 2)
            return TrackMedia(
                coverUrl = parts.getOrNull(0)?.takeIf { it.isNotBlank() },
                audioUrl = parts.getOrNull(1)?.takeIf { it.isNotBlank() }
            )
        }
        val html = withContext(kotlinx.coroutines.Dispatchers.IO) {
            fetchTrackPageHtml(clean)
        }
        if (html.isNullOrBlank()) {
            mediaCache[key] = MEDIA_NONE
            return TrackMedia(null, null)
        }
        val cover = DATA_COVER_REGEX
            .find(html)?.groupValues?.getOrNull(1)
            ?.replace("&amp;", "&")
            ?.let { absoluteCover(SiteApi.httpLradio(it)) }
            ?.takeIf { it.isNotBlank() }
        val audio = DATA_AUDIO_REGEX
            .find(html)?.groupValues?.getOrNull(1)
            ?.replace("&amp;", "&")
            ?.let { raw ->
                val s = SiteApi.httpLradio(raw)
                if (s.startsWith("http://") || s.startsWith("https://")) s
                else SiteApi.ROOT_BASE_HTTP.trimEnd('/') + "/" + s.trimStart('/')
            }
            ?.takeIf { it.isNotBlank() }
        mediaCache[key] = (cover.orEmpty()) + "|" + (audio.orEmpty())
        return TrackMedia(cover, audio)
    }

    private fun fetchTrackPageHtml(nameNoExt: String): String? {
        val path = "index.php?page=track&t=" + SiteApi.enc(nameNoExt)
        val urls = listOf(SiteApi.SITE_BASE_HTTP + path, SiteApi.SITE_BASE_HTTPS + path)
        for (u in urls) {
            val text = runCatching {
                val url = java.net.URL(u)
                val conn = (url.openConnection() as java.net.HttpURLConnection).apply {
                    connectTimeout = 8000
                    readTimeout = 8000
                    requestMethod = "GET"
                    setRequestProperty("Accept", "text/html,*/*")
                    setRequestProperty("User-Agent", "Mozilla/5.0")
                }
                if (conn.responseCode != 200) null
                else conn.inputStream.use { it.readBytes().toString(Charsets.UTF_8) }
            }.getOrNull()
            if (!text.isNullOrBlank()) return text
        }
        return null
    }

    private fun absoluteAudio(raw: String): String {
        val c = raw.trim()
        if (c.isBlank()) return ""
        if (c.startsWith("http://") || c.startsWith("https://")) return c
        return "http://lradio.in/" + c.trimStart('/')
    }

    private fun parseBattle(o: JSONObject?): BattleInfo? {
        if (o == null) return null
        val id = o.optString("battle_id").trim()
        if (id.isBlank()) return null
        fun parseTrack(key: String): BattleTrack {
            val t = o.optJSONObject(key) ?: JSONObject()
            return BattleTrack(
                artist = t.optString("artist").trim(),
                title = t.optString("title").trim(),
                genre = t.optString("genre").trim(),
                cover = absoluteCover(t.optString("cover"))
            )
        }
        return BattleInfo(
            battleId = id,
            title = o.optString("title").trim(),
            date = o.optString("date").trim(),
            trackA = parseTrack("track_a"),
            trackB = parseTrack("track_b"),
            percentA = o.optInt("track_a_percent", 0),
            percentB = o.optInt("track_b_percent", 0),
            hasVotes = o.optBoolean("has_votes", false),
            leader = o.optString("leader").trim(),
            status = o.optString("status").trim(),
            canVote = o.optBoolean("can_vote", false),
            userVoted = o.optBoolean("user_voted", false),
            votedTrack = o.optString("voted_track").trim(),
            startsAt = o.optLong("starts_at", 0L),
            endsAt = o.optLong("ends_at", 0L)
        )
    }

    suspend fun current(context: Context, token: String?): BattleDetails {
        val r = SiteApi.getJson(context, "track_battles_api.php?action=current", bearer = token)
        val j = r.json
        val err = if (j == null) (r.error ?: "Failed to load battle")
        else j.optString("error").takeIf { it.isNotBlank() }
        return BattleDetails(
            battle = parseBattle(j?.optJSONObject("battle")),
            yesterday = null,
            csrfToken = j?.optString("csrf_token").orEmpty(),
            error = err
        )
    }

    suspend fun battleById(context: Context, battleId: String, token: String?): BattleDetails {
        val r = SiteApi.getJson(
            context,
            "track_battles_api.php?action=battle&id=${SiteApi.enc(battleId)}",
            bearer = token
        )
        val j = r.json
        val err = if (j == null) (r.error ?: "Failed to load battle")
        else j.optString("error").takeIf { it.isNotBlank() }
        return BattleDetails(
            battle = parseBattle(j?.optJSONObject("battle")),
            yesterday = parseBattle(j?.optJSONObject("yesterday")),
            csrfToken = j?.optString("csrf_token").orEmpty(),
            error = err
        )
    }

    suspend fun vote(
        context: Context,
        battleId: String,
        choice: String,
        csrfToken: String,
        token: String?
    ): BattleVoteResult {
        val body = JSONObject()
            .put("battle_id", battleId)
            .put("choice", choice)
            .put("csrf_token", csrfToken)
        val r = SiteApi.postJson(context, "track_battles_api.php?action=vote", body, bearer = token)
        val j = r.json
        if (r.ok && j?.optBoolean("ok", false) == true) {
            return BattleVoteResult(ok = true, battle = parseBattle(j.optJSONObject("battle")))
        }
        val code = j?.optString("error")?.takeIf { it.isNotBlank() } ?: r.error
        val msg = when (code) {
            "already_voted" -> "You have already voted in this battle"
            "voting_closed" -> "Voting is closed"
            "rate_limited" -> "Too many votes, try again later"
            "csrf_invalid" -> "Session expired, refresh and try again"
            "battle_not_found" -> "Battle not found"
            else -> code ?: "Vote failed"
        }
        return BattleVoteResult(ok = false, error = msg)
    }

    suspend fun history(context: Context, page: Int, token: String?): BattleHistoryPage {
        val r = SiteApi.getJson(
            context,
            "track_battles_api.php?action=history&page=$page",
            bearer = token
        )
        val j = r.json
        val h = j?.optJSONObject("history")
        val arr = h?.optJSONArray("items") ?: JSONArray()
        val items = ArrayList<BattleInfo>()
        for (i in 0 until arr.length()) {
            parseBattle(arr.optJSONObject(i))?.let { items.add(it) }
        }
        return BattleHistoryPage(
            items = items,
            page = h?.optInt("page", page) ?: page,
            hasMore = h?.optBoolean("has_more", false) ?: false,
            error = if (j == null) (r.error ?: "Failed to load history") else null
        )
    }

    suspend fun searchNominations(
        context: Context,
        query: String,
        excludeIds: List<String> = emptyList(),
        token: String? = null
    ): NominationSearchResult {
        val qs = buildString {
            append("track_nominations_api.php?action=search&q=").append(SiteApi.enc(query))
            if (excludeIds.isNotEmpty()) append("&exclude=").append(SiteApi.enc(excludeIds.joinToString(",")))
        }
        val r = SiteApi.getJson(context, qs, bearer = token)
        val j = r.json
        if (j == null) return NominationSearchResult(emptyList(), "", r.error ?: "Search failed")
        val arr = j.optJSONArray("results") ?: JSONArray()
        val out = ArrayList<NominationTrack>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val id = o.optString("id").trim()
            if (id.isBlank()) continue
            out += NominationTrack(
                id = id,
                artist = o.optString("artist").trim(),
                title = o.optString("title").trim(),
                genre = o.optString("genre").trim(),
                previewUrl = absoluteAudio(o.optString("preview_url")),
                previewName = o.optString("preview_name").trim()
            )
        }
        return NominationSearchResult(
            results = out,
            csrfToken = j.optString("csrf_token").orEmpty(),
            error = j.optString("error").takeIf { it.isNotBlank() }
        )
    }

    suspend fun nominate(
        context: Context,
        trackId: String,
        csrfToken: String,
        token: String? = null
    ): NominationResult {
        val body = JSONObject()
            .put("track_id", trackId)
            .put("csrf_token", csrfToken)
        val r = SiteApi.postJson(context, "track_nominations_api.php?action=nominate", body, bearer = token)
        val j = r.json
        if (r.ok && j?.optBoolean("ok", false) == true) return NominationResult(ok = true)
        val code = j?.optString("error")?.takeIf { it.isNotBlank() } ?: r.error
        val msg = when (code) {
            "duplicate_nomination" -> "This track is already nominated"
            "rate_limited" -> "Too many nominations, try again later"
            "csrf_invalid" -> "Session expired, try searching again"
            "track_not_found" -> "Track not found"
            else -> code ?: "Nomination failed"
        }
        return NominationResult(ok = false, error = msg)
    }
}
