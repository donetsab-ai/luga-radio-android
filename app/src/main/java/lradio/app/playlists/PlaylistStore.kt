package lradio.app.playlists

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

object PlaylistStore {
    private const val PREF = "lradio_playlist"
    private const val KEY_TOKEN = "token"
    private const val KEY_TOKEN_EXPIRES = "token_expires_at"
    private const val KEY_DEFAULT_ID = "default_id"
    private const val KEY_CACHED_PLAYLISTS = "cached_playlists"
    private const val KEY_CACHED_DEFAULT_ID = "cached_default_id"
    private const val KEY_CACHED_TRACKS_PREFIX = "cached_tracks_"

    data class PlaylistCacheEntry(
        val id: String,
        val name: String,
        val isDefault: Boolean
    )

    data class PlaylistTrackCacheEntry(
        val externalId: String,
        val name: String,
        val style: String?
    )

    private fun p(context: Context) = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)

    fun getToken(context: Context): String? = p(context).getString(KEY_TOKEN, null)
    fun setToken(context: Context, token: String) { p(context).edit().putString(KEY_TOKEN, token).apply() }


    fun saveToken(context: Context, token: String, expiresAtSec: Long = 0L) {
        p(context).edit()
            .putString(KEY_TOKEN, token)
            .putLong(KEY_TOKEN_EXPIRES, expiresAtSec)
            .apply()
    }

    /** Expiry (unix seconds) of the stored API token; 0 when unknown. */
    fun getTokenExpiresAt(context: Context): Long = p(context).getLong(KEY_TOKEN_EXPIRES, 0L)

    fun getDefaultPlaylistId(context: Context): String? = p(context).getString(KEY_DEFAULT_ID, null)
    fun setDefaultPlaylistId(context: Context, id: String) { p(context).edit().putString(KEY_DEFAULT_ID, id).apply() }

    fun saveCachedPlaylists(
        context: Context,
        playlists: List<PlaylistApi.Playlist>,
        defaultId: String?
    ) {
        val arr = JSONArray()
        playlists.forEach { pl ->
            arr.put(
                JSONObject().apply {
                    put("id", pl.id)
                    put("name", pl.name)
                    put("isDefault", pl.isDefault)
                }
            )
        }
        p(context).edit()
            .putString(KEY_CACHED_PLAYLISTS, arr.toString())
            .putString(KEY_CACHED_DEFAULT_ID, defaultId)
            .apply()
    }

    fun loadCachedPlaylists(context: Context): Pair<List<PlaylistCacheEntry>, String?> {
        val raw = p(context).getString(KEY_CACHED_PLAYLISTS, null).orEmpty()
        val defaultId = p(context).getString(KEY_CACHED_DEFAULT_ID, null)
        if (raw.isBlank()) return emptyList<PlaylistCacheEntry>() to defaultId
        val arr = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList<PlaylistCacheEntry>() to defaultId
        val out = mutableListOf<PlaylistCacheEntry>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            out += PlaylistCacheEntry(
                id = obj.optString("id").trim(),
                name = obj.optString("name").trim(),
                isDefault = obj.optBoolean("isDefault", false)
            )
        }
        return out to defaultId
    }

    fun saveCachedPlaylistTracks(
        context: Context,
        playlistId: String,
        tracks: List<PlaylistApi.PlaylistTrack>
    ) {
        val arr = JSONArray()
        tracks.forEach { tr ->
            arr.put(
                JSONObject().apply {
                    put("externalId", tr.externalId)
                    put("name", tr.name)
                    put("style", tr.style)
                }
            )
        }
        p(context).edit().putString(KEY_CACHED_TRACKS_PREFIX + playlistId, arr.toString()).apply()
    }

    fun loadCachedPlaylistTracks(context: Context, playlistId: String): List<PlaylistTrackCacheEntry> {
        val raw = p(context).getString(KEY_CACHED_TRACKS_PREFIX + playlistId, null).orEmpty()
        if (raw.isBlank()) return emptyList()
        val arr = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
        val out = mutableListOf<PlaylistTrackCacheEntry>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            out += PlaylistTrackCacheEntry(
                externalId = obj.optString("externalId").trim(),
                name = obj.optString("name").trim(),
                style = obj.optString("style").trim().ifBlank { null }
            )
        }
        return out
    }

    fun clear(context: Context) {
        p(context).edit().clear().apply()
    }
}
