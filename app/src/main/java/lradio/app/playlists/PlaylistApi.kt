package lradio.app.playlists

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets

/**
 * TXT-based Playlist API (PHP).
 *
 * Default expected deployment (can be changed later):
 *   http://lradio.in/api/api.php?r=...
 *
 * Endpoints:
 *  - POST auth/login                 {username,password} -> {token,expires_at}
 *  - GET  catalog/version            -> {version}
 *  - GET  playlists                  -> {playlists:[...], default_id}
 *  - POST playlists/create           {name} -> {id,name}
 *  - POST playlists/rename?id=...    {name} -> {ok:true} (server supports POST or PATCH; optional header X-HTTP-Method-Override: PATCH)
 *  - DELETE playlists/delete?id=...  -> {ok:true}
 *  - GET  playlists/get?id=...       -> {tracks:[...]}
 *  - POST playlists/add_track?id=... {name} -> {ok:true}
 *  - DELETE playlists/remove_track?id=...&external_id=... -> {ok:true}
 *  - PUT  playlists/reorder?id=...   {order:[external_id,...]} -> {ok:true}
 */
class PlaylistApi(
    private val baseApiUrl: String = "http://lradio.in/api/api.php"
) {
    data class Playlist(
        val id: String,
        val name: String,
        val isDefault: Boolean,
        val updatedAtSec: Long
    )

    data class PlaylistTrack(
        val externalId: String,
        val position: Int,
        val name: String?,
        val likes: Int?,
        val style: String?
    )

    data class LoginResult(
        val token: String,
        val expiresAtSec: Long
    )

    suspend fun login(username: String, password: String): LoginResult? = withContext(Dispatchers.IO) {
        val body = JSONObject()
            .put("username", username.trim())
            .put("password", password)
            .toString()
        val json = requestJson(
            method = "POST",
            url = urlFor("auth/login"),
            token = null,
            bodyJson = body
        ) ?: return@withContext null

        val token = json.optString("token", "")
        val exp = json.optLong("expires_at", 0L)
        if (token.isBlank()) return@withContext null
        LoginResult(token = token, expiresAtSec = exp)
    }

    suspend fun catalogVersion(token: String): String? = withContext(Dispatchers.IO) {
        val json = requestJson("GET", urlFor("catalog/version"), token, null) ?: return@withContext null
        json.optString("version", "").ifBlank { null }
    }

    suspend fun listPlaylists(token: String): Pair<List<Playlist>, String?> = withContext(Dispatchers.IO) {
        val json = requestJson("GET", urlFor("playlists"), token, null) ?: return@withContext emptyList<Playlist>() to null
        val arr = json.optJSONArray("playlists") ?: JSONArray()
        val list = buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                add(
                    Playlist(
                        id = o.optString("id", ""),
                        name = o.optString("name", ""),
                        isDefault = o.optBoolean("is_default", false),
                        updatedAtSec = o.optLong("updated_at", 0L)
                    )
                )
            }
        }.filter { it.id.isNotBlank() }
        val def = json.optString("default_id", "").ifBlank { null }
        list to def
    }

    suspend fun createPlaylist(token: String, name: String): Playlist? = withContext(Dispatchers.IO) {
        val body = JSONObject().put("name", name.trim()).toString()
        val json = requestJson("POST", urlFor("playlists/create"), token, body) ?: return@withContext null
        val id = json.optString("id", "").trim()
        val nm = json.optString("name", "").trim()
        if (id.isBlank() || nm.isBlank()) return@withContext null
        Playlist(id = id, name = nm, isDefault = false, updatedAtSec = System.currentTimeMillis() / 1000L)
    }

    suspend fun renamePlaylist(token: String, id: String, newName: String): Boolean = withContext(Dispatchers.IO) {
        val nm = newName.trim()
        if (nm.isBlank()) return@withContext false

        // Server expects:
        // POST http://lradio.in/api/api.php?r=playlists/rename&id=<playlistId>
        // JSON body: {"name":"..."}
        // Header: Authorization: Bearer <token>
        val url = urlFor("playlists/rename", mapOf("id" to id))
        val body = JSONObject().put("name", nm).toString()
        val json = requestJson(
            method = "POST",
            url = url,
            token = token,
            bodyJson = body,
            extraHeaders = mapOf("X-HTTP-Method-Override" to "PATCH")
        )
            ?: return@withContext false

        // Most deployments return either {ok:true} or the updated playlist object.
        when {
            json.optBoolean("ok", false) -> true
            json.has("id") && json.optString("id") == id -> true
            else -> {
                // Still log unexpected responses for debugging.
                Log.w("PlaylistApi", "Unexpected rename response for $url: $json")
                false
            }
        }
    }

    suspend fun deletePlaylist(token: String, id: String): Boolean = withContext(Dispatchers.IO) {
        val json = requestJson("DELETE", urlFor("playlists/delete", mapOf("id" to id)), token, null) ?: return@withContext false
        json.optBoolean("ok", false)
    }

    suspend fun getPlaylistTracks(token: String, id: String): List<PlaylistTrack> = withContext(Dispatchers.IO) {
        val json = requestJson("GET", urlFor("playlists/get", mapOf("id" to id)), token, null) ?: return@withContext emptyList()
        val arr = json.optJSONArray("tracks") ?: JSONArray()
        buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                add(
                    PlaylistTrack(
                        externalId = o.optString("external_id", ""),
                        position = o.optInt("position", i + 1),
                        name = o.optString("name", "").ifBlank { null },
                        likes = if (o.has("likes")) o.optInt("likes") else null,
                        style = o.optString("style", "").ifBlank { null }
                    )
                )
            }
        }.filter { it.externalId.isNotBlank() }.sortedBy { it.position }
    }

    /**
 * Add track to a playlist.
 *
 * Server (api.php) expects either:
 *  - {"external_id":"<sha1(lowercase(normalize_spaces(name)))>"} OR
 *  - {"name":"<exact catalog name>"} (server will compute external_id)
 *
 * IMPORTANT: catalog name is taken from main.txt (first column) on the server,
 * so sending "Artist - Title" often fails if catalog stores a different string.
 */
suspend fun addTrack(
    token: String,
    playlistId: String,
    externalId: String? = null,
    name: String? = null
): Boolean = withContext(Dispatchers.IO) {
    val bodyObj = JSONObject()
    val ext = externalId?.trim().orEmpty()
    val nm = name?.trim().orEmpty()
    if (ext.isNotBlank()) bodyObj.put("external_id", ext)
    if (nm.isNotBlank()) bodyObj.put("name", nm)

    if (bodyObj.length() == 0) return@withContext false

    val json = requestJson(
        "POST",
        urlFor("playlists/add_track", mapOf("id" to playlistId)),
        token,
        bodyObj.toString()
    ) ?: return@withContext false

    json.optBoolean("ok", false)
}

/**
 * Convenience: add track to user's default playlist.
 * POST r=playlists/add_track_default
 */
suspend fun addTrackToDefault(
    token: String,
    externalId: String? = null,
    name: String? = null
): Boolean = withContext(Dispatchers.IO) {
    val bodyObj = JSONObject()
    val ext = externalId?.trim().orEmpty()
    val nm = name?.trim().orEmpty()
    if (ext.isNotBlank()) bodyObj.put("external_id", ext)
    if (nm.isNotBlank()) bodyObj.put("name", nm)
    if (bodyObj.length() == 0) return@withContext false

    val json = requestJson(
        "POST",
        urlFor("playlists/add_track_default"),
        token,
        bodyObj.toString()
    ) ?: return@withContext false

    json.optBoolean("ok", false)
}


    suspend fun removeTrack(token: String, playlistId: String, externalId: String): Boolean = withContext(Dispatchers.IO) {
        val json = requestJson(
            "DELETE",
            urlFor("playlists/remove_track", mapOf("id" to playlistId, "external_id" to externalId)),
            token,
            null
        ) ?: return@withContext false
        json.optBoolean("ok", false)
    }

    suspend fun reorder(token: String, playlistId: String, orderExternalIds: List<String>): Boolean = withContext(Dispatchers.IO) {
        val arr = JSONArray()
        orderExternalIds.forEach { arr.put(it) }
        val body = JSONObject().put("order", arr).toString()
        val json = requestJson("PUT", urlFor("playlists/reorder", mapOf("id" to playlistId)), token, body) ?: return@withContext false
        json.optBoolean("ok", false)
    }

    private fun urlFor(route: String, query: Map<String, String> = emptyMap()): String {
        val q = StringBuilder()
        q.append(baseApiUrl)
        q.append("?r=").append(route)
        if (query.isNotEmpty()) {
            for ((k, v) in query) {
                q.append("&").append(k).append("=")
                    .append(java.net.URLEncoder.encode(v, "UTF-8"))
            }
        }
        return q.toString()
    }
    private fun requestJsonForm(
        method: String,
        url: String,
        token: String?,
        formBody: String?,
        extraHeaders: Map<String, String> = emptyMap()
    ): JSONObject? {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10000
            readTimeout = 10000
            requestMethod = method
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "Mozilla/5.0")
            if (!token.isNullOrBlank()) {
                setRequestProperty("Authorization", "Bearer $token")
            }
            for ((k, v) in extraHeaders) {
                setRequestProperty(k, v)
            }
            if (formBody != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=utf-8")
            }
        }

        if (formBody != null) {
            val bytes = formBody.toByteArray(StandardCharsets.UTF_8)
            conn.outputStream.use { it.write(bytes) }
        }

        val code = runCatching { conn.responseCode }.getOrElse { 0 }
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val raw = runCatching { stream?.use { it.readBytes().toString(StandardCharsets.UTF_8) } }.getOrNull().orEmpty()
        if (raw.isBlank()) return null

        if (code !in 200..299) {
            Log.w("PlaylistApi", "HTTP $code for $method $url: $raw")
            return null
        }

        return runCatching { JSONObject(raw) }.getOrNull()
    }



    private fun requestJson(
        method: String,
        url: String,
        token: String?,
        bodyJson: String?,
        extraHeaders: Map<String, String> = emptyMap()
    ): JSONObject? {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10000
            readTimeout = 10000
            requestMethod = method
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "Mozilla/5.0")
            if (!token.isNullOrBlank()) {
                setRequestProperty("Authorization", "Bearer $token")
            }
            for ((k, v) in extraHeaders) {
                setRequestProperty(k, v)
            }
            if (bodyJson != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
        }

        if (bodyJson != null) {
            val bytes = bodyJson.toByteArray(StandardCharsets.UTF_8)
            conn.outputStream.use { it.write(bytes) }
        }

        val code = runCatching { conn.responseCode }.getOrElse { 0 }
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val raw = runCatching { stream?.use { it.readBytes().toString(StandardCharsets.UTF_8) } }.getOrNull().orEmpty()
        if (raw.isBlank()) return null

        if (code !in 200..299) {
            Log.w("PlaylistApi", "HTTP $code for $method $url: $raw")
            return null
        }

        val json = runCatching { JSONObject(raw) }.getOrNull() ?: return null
        return json
    }
}