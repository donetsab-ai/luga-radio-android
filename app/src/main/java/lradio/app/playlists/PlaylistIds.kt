package lradio.app.playlists

import java.security.MessageDigest

/**
 * Must match server-side make_external_id() in api.php:
 *   sha1(strtolower(normalize_spaces(name)))
 */
object PlaylistIds {
    fun externalIdFromName(name: String): String {
        val normalized = normalizeSpaces(name).lowercase()
        return sha1Hex(normalized)
    }

    private fun normalizeSpaces(s: String): String {
        return s.trim()
            .replace(Regex("""\s+"""), " ")
    }

    private fun sha1Hex(s: String): String {
        val md = MessageDigest.getInstance("SHA-1")
        val bytes = md.digest(s.toByteArray(Charsets.UTF_8))
        val sb = StringBuilder(bytes.size * 2)
        for (b in bytes) {
            sb.append(((b.toInt() shr 4) and 0xF).toString(16))
            sb.append((b.toInt() and 0xF).toString(16))
        }
        return sb.toString()
    }
}
