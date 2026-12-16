package lradio.app.chat

import android.content.Context
import java.io.File
import java.nio.charset.Charset

class ChatRepository(private val appContext: Context) {

    private val messagesUrl = "http://lradio.in/data/mesage.db"
    private val cacheFileName = "mesage.txt"

    /**
     * IMPORTANT: We do NOT try to infer ordering by timestamps.
     * We take messages "as-is" from DB file order, and ALWAYS show the last DB messages at the TOP of UI.
     *
     * Server DB is typically appended (oldest -> newest), so we simply reverse the parsed list.
     *
     * @param forceRefresh if true, always re-downloads the file from the server (cache-busted + no-cache headers).
     *                     If download fails, an exception is thrown (so UI can show an error instead of stale cache).
     */
    fun loadMessages(forceRefresh: Boolean = false, limit: Int = 15): List<ChatMessage> {
        val text = fetchTextWithCache(forceRefresh = forceRefresh)
        val limitedText = trimTextToLastNMessages(text, limit)
        return parseTextMessages(limitedText).asReversed()
    }

    private fun fetchTextWithCache(forceRefresh: Boolean): String {
        val cacheFile = File(appContext.cacheDir, cacheFileName)

        if (!forceRefresh) {
            // Fast path: cached first.
            if (cacheFile.exists() && cacheFile.length() > 0) {
                return try {
                    cacheFile.readText(Charsets.UTF_8)
                } catch (_: Exception) {
                    // ignore and refetch
                    ""
                }
            }
        }

        // Force refresh OR cache missing -> download.
        val url = if (forceRefresh) {
            // cache busting so proxies / intermediaries won't serve stale file
            messagesUrl + "?t=" + System.currentTimeMillis().toString()
        } else {
            messagesUrl
        }

        val bytes = if (forceRefresh) {
            SimpleHttp.getBytesNoCache(url)
        } else {
            SimpleHttp.getBytes(url)
        }

        val txtRaw = bytes.toString(Charset.forName("UTF-8"))

        // Hard-limit: keep only last N non-blank lines so we never show/store older messages.
        val txt = trimTextToLastNMessages(txtRaw, 15)

        try {
            cacheFile.writeText(txt, Charsets.UTF_8)
        } catch (_: Exception) {
            // ignore cache write errors
        }

        return txt
    }
    fun loadCachedMessages(limit: Int = 15): List<ChatMessage> {
        val cacheFile = File(appContext.cacheDir, cacheFileName)
        if (!cacheFile.exists() || cacheFile.length() == 0L) return emptyList()
        val text = try { cacheFile.readText(Charsets.UTF_8) } catch (_: Exception) { return emptyList() }
        // parseTextMessages returns oldest->newest; UI expects newest at top
        val limitedText = trimTextToLastNMessages(text, limit)
        return parseTextMessages(limitedText).asReversed()
    }



    
    private fun trimTextToLastNMessages(text: String, n: Int): String {
        if (n <= 0) return ""
        val lines = text
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .split("\n")
            .map { it.trimEnd() }
            .filter { it.isNotBlank() }

        if (lines.isEmpty()) return ""
        val last = if (lines.size <= n) lines else lines.takeLast(n)
        return last.joinToString("\n") + "\n"
    }

private fun parseTextMessages(text: String): List<ChatMessage> {
        val lines = text
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .split("\n")
            .map { it.trimEnd() }
            .filter { it.isNotBlank() }

        val result = ArrayList<ChatMessage>(lines.size)
        var id = 1L
        for (line in lines) {
            val parts = line.split("^", limit = 3)
            if (parts.size < 3) continue
            val author = parts[0].trim()
            val time = parts[1].trim()
            val msg = parts[2].trim()
            result.add(ChatMessage(id = id++, author = author, timestamp = time, rawMessage = msg))
        }
        return result
    }

    
    @Throws(Exception::class)
    fun sendMessage(user: String, time: String, msg: String) {
        // Example:
        // http://lradio.in/add_message.php?user=Bos&time=09:25:38&msg=Listening%20from%20Amsterdam.
        val encUser = java.net.URLEncoder.encode(user, "UTF-8")
        val encTime = java.net.URLEncoder.encode(time, "UTF-8")
        val encMsg = java.net.URLEncoder.encode(msg, "UTF-8")
        val url = "http://lradio.in/add_message.php?user=$encUser&time=$encTime&msg=$encMsg"
        SimpleHttp.getBytesNoCache(url, maxBytes = 200_000)
    }

companion object {
        private const val SMILEY_BASE_URL = "http://lradio.in/chat/images/images/"

        // token -> name
        val CHAT_SMILEYS: List<Pair<String, String>> = listOf(
            ":)" to "smiley",
            ";)" to "wink",
            ":cheesy:" to "cheesy",
            ":grin:" to "grin",
            ":angry:" to "angry",
            ":(" to "sad",
            ":o" to "shocked",
            ":cool:" to "cool",
            "::)" to "rolleyes",
            ":tongue:" to "tongue",
            ":embarassed:" to "tongue",
            ":lipsrsealed:" to "lipsrsealed",
            ":-/" to "undecided",
            ":kiss:" to "kiss",
            ":cry:" to "cry"
        )

        val SMILEY_TOKENS: List<String> = CHAT_SMILEYS.map { it.first }
        val SMILEY_MAP: Map<String, String> = CHAT_SMILEYS.toMap()

        fun smileyUrlByName(name: String): String = SMILEY_BASE_URL + name + ".gif"

        /**
         * Splits message into segments:
         * - Optional leading <b>...</b> rendered as bold text
         * - Then interleaves text and smileys (by tokens)
         */
        fun parseToSegmentsWithBoldPrefix(raw: String): List<ChatSegment> {
            // Bold prefix: <b>text</b> at the very beginning
            var msg = raw
            var boldPrefix: String? = null
            if (msg.startsWith("<b>", ignoreCase = true)) {
                val end = msg.indexOf("</b>", startIndex = 3, ignoreCase = true)
                if (end > 3) {
                    boldPrefix = msg.substring(3, end)
                    msg = msg.substring(end + 4).trimStart()
                }
            }

            val segments = ArrayList<ChatSegment>()

            if (!boldPrefix.isNullOrEmpty()) {
                segments.add(ChatSegment.Text(boldPrefix, bold = true))
                if (msg.isNotEmpty()) segments.add(ChatSegment.Text(" "))
            }

            fun flushText(buf: StringBuilder) {
                if (buf.isNotEmpty()) {
                    segments.add(ChatSegment.Text(buf.toString()))
                    buf.setLength(0)
                }
            }

            val sb = StringBuilder()
            var i = 0
            while (i < msg.length) {
                var matchedToken: String? = null
                for (token in SMILEY_TOKENS) {
                    if (msg.startsWith(token, startIndex = i)) {
                        matchedToken = token
                        break
                    }
                }

                if (matchedToken != null) {
                    flushText(sb)
                    val name = SMILEY_MAP[matchedToken]
                    if (name != null) {
                        segments.add(ChatSegment.Smiley(name))
                    } else {
                        segments.add(ChatSegment.Text(matchedToken))
                    }
                    i += matchedToken.length
                } else {
                    sb.append(msg[i])
                    i++
                }
            }
            flushText(sb)

            return segments
        }
    }
}
