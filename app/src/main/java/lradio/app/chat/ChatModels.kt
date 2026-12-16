package lradio.app.chat

data class ChatMessage(
    val id: Long,
    val author: String,
    val timestamp: String,
    val rawMessage: String
)

sealed class ChatSegment {
    data class Text(val text: String, val bold: Boolean = false) : ChatSegment()
    data class Smiley(val name: String) : ChatSegment()
}
