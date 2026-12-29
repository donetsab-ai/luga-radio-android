package lradio.app.playlists

import android.content.Context
import lradio.app.network.TrackBaseRepository

/**
 * Shared "Add to playlist" action (uses the legacy /api/api.php with the stored Bearer token).
 * Mirrors Top40Screen.addToPlaylist(): adds the track to the default (Main) playlist and moves it to the top.
 */
object PlaylistActions {
    suspend fun addToDefaultPlaylist(context: Context, trackTitle: String): Boolean {
        val t = trackTitle.trim()
        if (t.isBlank()) return false
        val token = PlaylistStore.getToken(context)
        if (token.isNullOrBlank()) return false

        val baseRepo = TrackBaseRepository()
        val meta = runCatching { baseRepo.getMetaFor(t) }.getOrNull()
        val catalogName = meta?.rawTitle?.trim().takeIf { !it.isNullOrBlank() } ?: t
        val extId = PlaylistIds.externalIdFromName(catalogName)

        val api = PlaylistApi()
        return runCatching {
            val ok = api.addTrackToDefault(token, externalId = extId, name = catalogName)
            if (ok) {
                val defId = PlaylistStore.getDefaultPlaylistId(context)
                    ?: api.listPlaylists(token).second.also {
                        if (it != null) PlaylistStore.setDefaultPlaylistId(context, it)
                    }
                if (defId != null) {
                    val tracks = api.getPlaylistTracks(token, defId)
                    val order = buildList {
                        add(extId)
                        tracks.forEach { if (it.externalId != extId) add(it.externalId) }
                    }
                    api.reorder(token, defId, order)
                }
            }
            ok
        }.getOrDefault(false)
    }

    /**
     * Adds a mix/track to a named playlist (site: "Add to MixShows" on mixes). Creates the playlist
     * when it does not exist yet and moves the new track to the top, like the web player does.
     *
     * [trackName] is the site's track key (for mixes: the mp3 file name as in data/main.txt).
     */
    suspend fun addToNamedPlaylist(
        context: Context,
        playlistName: String,
        trackName: String
    ): Boolean {
        val name = trackName.trim()
        val playlist = playlistName.trim()
        if (name.isBlank() || playlist.isBlank()) return false
        val token = PlaylistStore.getToken(context)
        if (token.isNullOrBlank()) return false

        val extId = PlaylistIds.externalIdFromName(name)
        val api = PlaylistApi()
        return runCatching {
            val playlists = api.listPlaylists(token).first
            val existing = playlists.firstOrNull { it.name.trim().equals(playlist, ignoreCase = true) }
            val pid = existing?.id ?: runCatching { api.createPlaylist(token, playlist)?.id }.getOrNull()
            val ok = !pid.isNullOrBlank() &&
                runCatching { api.addTrack(token, pid!!, externalId = extId, name = name) }.getOrDefault(false)
            if (ok && !pid.isNullOrBlank()) {
                val tracks = runCatching { api.getPlaylistTracks(token, pid) }.getOrDefault(emptyList())
                val order = buildList {
                    add(extId)
                    tracks.forEach { if (it.externalId != extId) add(it.externalId) }
                }
                runCatching { api.reorder(token, pid, order) }
            }
            ok
        }.getOrDefault(false)
    }
}
