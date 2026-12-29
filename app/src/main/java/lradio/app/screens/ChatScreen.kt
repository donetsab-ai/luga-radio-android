package lradio.app.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState

import androidx.compose.material.ExperimentalMaterialApi
import androidx.compose.material.pullrefresh.PullRefreshIndicator
import androidx.compose.material.pullrefresh.pullRefresh
import androidx.compose.material.pullrefresh.rememberPullRefreshState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.compose.AsyncImagePainter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import lradio.app.auth.AuthStore
import lradio.app.auth.AuthRepository
import lradio.app.chat.ChatMessage
import lradio.app.chat.ChatRepository
import lradio.app.network.GifItem
import lradio.app.network.GifRepository
import lradio.app.ui.SiteCard
import lradio.app.ui.SiteSectionHeading
import lradio.app.util.countryFlagEmoji
import lradio.app.ui.AppFooterBar
import lradio.app.ui.nightVeil
import java.util.Locale
import java.text.SimpleDateFormat
import java.util.Date
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.compose.foundation.layout.Spacer

/**
 * Chat screen (text DB with '^' separator).
 * - Newest messages are displayed on TOP.
 * - Pull down while at TOP triggers refresh from network (re-read server file).
 */
@OptIn(ExperimentalMaterialApi::class)
@Composable
fun ChatScreen(
    onGoToSignIn: () -> Unit = {},
    // Used by navigation/host to force refresh when external state changes.
    externalRefreshKey: Any? = Unit
) {
    val context = LocalContext.current
    val colors = rememberChatUiColors()
    val repo = remember { ChatRepository(context.applicationContext) }
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var messages by remember { mutableStateOf<List<ChatMessage>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var isSending by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var noInternet by remember { mutableStateOf(false) }

    // Composer state
    val session = remember { AuthStore.load(context) }
    var input by remember { mutableStateOf("") }
    var replyTo by remember { mutableStateOf<String?>(null) }
    var showSmileys by remember { mutableStateOf(false) }

    fun refresh(force: Boolean) {
        // If offline, show cached messages and banner
        if (!isOnline(context)) {
            noInternet = true
            errorText = null
            messages = repo.loadCachedMessages()
            isLoading = false
            return
        } else {
            noInternet = false
        }

        if (isLoading) return
        isLoading = true
        errorText = null
        scope.launch {
            try {
                val fresh = withContext(Dispatchers.IO) { repo.loadMessages(forceRefresh = force) }
                messages = fresh
                // Sync user country codes for authors (to show small flag under avatar).
                try {
                    val authors = fresh.map { it.author }.toSet()
                    val map = AuthRepository.fetchUserCountries(authors)
                    map.forEach { (u, c) -> AuthStore.putUserCountry(context, u, c) }
                } catch (_: Throwable) {
                    // ignore (flags are optional)
                }
            } catch (t: Throwable) {
                errorText = (t.message ?: "Failed to load")
            } finally {
                isLoading = false
            }
        }
    }

    // 1) Refresh chat DB each time the Chat screen is opened.
    // 2) While Chat is open, refresh every minute.
    // LaunchedEffect coroutine is cancelled automatically when we leave the Chat screen.
    LaunchedEffect(externalRefreshKey) {
        refresh(true)
        while (isActive) {
            delay(60_000)
            refresh(true)
        }
    }



    // Pull-to-refresh: works with LazyColumn via nested scroll (Material pullRefresh)
    val pullRefreshState = rememberPullRefreshState(
        refreshing = isLoading,
        onRefresh = { refresh(true) }
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                brush = Brush.linearGradient(
                    listOf(
                        Color(0xFFA51A1A),
                        Color(0xFF841616),
                        Color(0xFF5B1010),
                        Color(0xFF3B0B0B)
                    )
                )
            )
            // Site .night-veil on top of this screen's own background.
            .nightVeil()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 10.dp)
            ) {
                // Site chat page: dark .content-card with the "LUGA RADIO COMMUNITY / Live Chat" heading.
                SiteCard(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    SiteSectionHeading(
                        eyebrow = "LUGA RADIO COMMUNITY",
                        title = "Live Chat"
                    )

                    if (noInternet) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFFB00020))
                                .padding(horizontal = 16.dp, vertical = 6.dp)
                        ) {
                            BasicText(
                                text = "No internet Connection...",
                                style = TextStyle(color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            )
                        }
                    }

                    RefreshBar(isLoading = isLoading, colors = colors)

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .pullRefresh(pullRefreshState)
                    ) {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(messages.size) { idx ->
                                ChatRow(
                                    msg = messages[idx],
                                    colors = colors,
                                    onReplyUser = { author ->
                                        replyTo = author
                                        val newPrefix = "${author}, "
                                        val current = input
                                        val replaced = current.replaceFirst(Regex("^\\s*[^,]+,\\s+"), newPrefix)
                                        input = when {
                                            current.isBlank() -> newPrefix
                                            replaced != current -> replaced
                                            else -> newPrefix + current
                                        }
                                    }
                                )
                            }
                        }

                        PullRefreshIndicator(
                            refreshing = isLoading,
                            state = pullRefreshState,
                            modifier = Modifier.align(Alignment.TopCenter)
                        )

                        if (errorText != null) {
                            BasicText(
                                text = errorText!!,
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .padding(8.dp),
                                style = TextStyle(color = colors.errorText, fontSize = 13.sp)
                            )
                        }
                    }

                    // Site sign-in notice / composer inside the card.
                    if (session == null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 14.dp)
                                .pointerInput(Unit) { detectTapGestures { onGoToSignIn() } }
                        ) {
                            val shape = RoundedCornerShape(10.dp)
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(shape)
                                    .background(Color(41, 34, 35, 148))
                                    .border(1.dp, Color(255, 235, 222, 31), shape)
                                    .padding(horizontal = 16.dp, vertical = 14.dp)
                            ) {
                                BasicText(
                                    text = "Please log in or register to send a message.",
                                    style = TextStyle(color = Color(0xFFA3A8AA), fontSize = 13.sp, lineHeight = 16.sp)
                                )
                                Spacer(Modifier.height(8.dp))
                                BasicText(
                                    text = "Log in or register \u2192",
                                    style = TextStyle(color = Color(0xFFF97519), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                )
                            }
                        }
                    } else {
                        Composer(
                            sessionLoggedIn = true,
                            colors = colors,
                            text = input,
                            showSmileys = showSmileys,
                            onToggleSmileys = { showSmileys = !showSmileys },
                            onTextChange = { v ->
                                input = v
                                if (v.isBlank()) replyTo = null
                            },
                            onSmiley = { token -> input += token },
                            onSend = {
                                val toSend = input.trim()
                                val sendBody = replyTo?.let { rt ->
                                    val prefixPlain = "${rt}, "
                                    val rest = if (toSend.startsWith(prefixPlain)) toSend.removePrefix(prefixPlain) else toSend
                                    "<b>${rt}</b>, " + rest
                                } ?: toSend
                                if (toSend.isBlank() || isSending) {
                                    // do nothing
                                } else {
                                    val local = ChatMessage(
                                        id = (messages.firstOrNull()?.id ?: 0L) + 1L,
                                        author = session.username,
                                        timestamp = currentTimeString(),
                                        rawMessage = sendBody
                                    )

                                    // Optimistic UI (newest at top)
                                    messages = listOf(local) + messages
                                    input = ""
                                    showSmileys = false

                                    isSending = true
                                    scope.launch {
                                        try {
                                            withContext(Dispatchers.IO) {
                                                repo.sendMessage(
                                                    user = session.username,
                                                    time = local.timestamp,
                                                    msg = sendBody
                                                )
                                            }
                                            refresh(true)
                                        } catch (t: Throwable) {
                                            errorText = (t.message ?: "Failed to send")
                                        } finally {
                                            isSending = false
                                            replyTo = null
                                        }
                                    }
                                }
                            }
                        )
                    }
                }
            }
            // Copyright strip: pinned at the bottom of the chat page, under the composer.
            // AppFooterBar paints its own background over the system navigation bar, so the
            // composer never runs under the phone navigation buttons.
            AppFooterBar()
        }
    }
}

@Composable
fun MiniChatBlock(
    modifier: Modifier = Modifier,
    maxMessages: Int = 5,
    externalRefreshKey: Int = 0
) {
    val context = LocalContext.current
    val colors = rememberChatUiColors()
    val repo = remember { ChatRepository(context.applicationContext) }
    val scope = rememberCoroutineScope()

    var messages by remember { mutableStateOf<List<ChatMessage>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var isSending by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var noInternet by remember { mutableStateOf(false) }

    // Composer state
    val session = remember { AuthStore.load(context) }
    var input by remember { mutableStateOf("") }
    var replyTo by remember { mutableStateOf<String?>(null) }
    var showSmileys by remember { mutableStateOf(false) }

    fun refresh(force: Boolean) {
        if (!isOnline(context)) {
            noInternet = true
            errorText = null
            messages = repo.loadCachedMessages()
            isLoading = false
            return
        } else {
            noInternet = false
        }

        if (isLoading) return
        isLoading = true
        errorText = null
        scope.launch {
            try {
                val fresh = withContext(Dispatchers.IO) { repo.loadMessages(forceRefresh = force) }
                messages = fresh
            } catch (t: Throwable) {
                errorText = (t.message ?: "Failed to load")
            } finally {
                isLoading = false
            }
        }
    }

    LaunchedEffect(externalRefreshKey) {
        refresh(true)
        while (isActive) {
            delay(60_000)
            refresh(true)
        }
    }



    Column(
        modifier = modifier
            .fillMaxWidth()
    ) {
        // Header (site: section-heading "LUGA RADIO COMMUNITY" / "Live Chat")
        SiteSectionHeading(
            eyebrow = "LUGA RADIO COMMUNITY",
            title = "Live Chat"
        )

        if (noInternet) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFFB00020))
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                BasicText(
                    text = "No internet Connection...",
                    style = TextStyle(color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                )
            }
        }

        // Thin loading bar (same as full chat)
        RefreshBar(isLoading = isLoading, colors = colors)

        // Messages (newest on top) â€” only last 5
        val visible = remember(messages, maxMessages) { messages.take(maxMessages) }
        if (visible.isEmpty() && !isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                BasicText(
                    text = "No messages",
                    style = TextStyle(color = Color.White, fontSize = 13.sp)
                )
            }
        } else {
            Column(modifier = Modifier.fillMaxWidth()) {
                visible.forEach { m ->
                    ChatRow(
                        msg = m,
                        colors = colors,
                        onReplyUser = { author ->
                            replyTo = author
                            val newPrefix = "${author}, "
                            val current = input
                            val replaced = current.replaceFirst(Regex("^\\s*[^,]+,\\s+"), newPrefix)
                            input = when {
                                current.isBlank() -> newPrefix
                                replaced != current -> replaced
                                else -> newPrefix + current
                            }
                        }
                    )
                }
            }
        }

        if (errorText != null) {
            BasicText(
                text = errorText!!,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                style = TextStyle(color = colors.errorText, fontSize = 12.sp)
            )
        }

        // Composer
        if (session == null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 14.dp)
            ) {
                val signInShape = RoundedCornerShape(10.dp)
                BasicText(
                    text = "Please log in or register to send a message.",
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(signInShape)
                        .background(Color(41, 34, 35, 148))
                        .border(1.dp, Color(255, 235, 222, 31), signInShape)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    style = TextStyle(color = Color(0xFFA3A8AA), fontSize = 13.sp, lineHeight = 16.sp)
                )
            }
        } else {
            Composer(
                sessionLoggedIn = true,
                colors = colors,
                text = input,
                showSmileys = showSmileys,
                onToggleSmileys = { showSmileys = !showSmileys },
                onTextChange = { v ->
                    input = v
                    if (v.isBlank()) replyTo = null
                },
                onSmiley = { token -> input += token },
                onSend = {
                    val toSend = input.trim()
                    val sendBody = replyTo?.let { rt ->
                        val prefixPlain = "${rt}, "
                        val rest = if (toSend.startsWith(prefixPlain)) toSend.removePrefix(prefixPlain) else toSend
                        "<b>${rt}</b>, " + rest
                    } ?: toSend

                    if (toSend.isBlank() || isSending) return@Composer

                    val local = ChatMessage(
                        id = (messages.firstOrNull()?.id ?: 0L) + 1L,
                        author = session.username,
                        timestamp = currentTimeString(),
                        rawMessage = sendBody
                    )

                    messages = (listOf(local) + messages).take(maxMessages)
                    input = ""
                    showSmileys = false

                    isSending = true
                    scope.launch {
                        try {
                            withContext(Dispatchers.IO) {
                                repo.sendMessage(
                                    user = session.username,
                                    time = local.timestamp,
                                    msg = sendBody
                                )
                            }
                            refresh(true)
                        } catch (t: Throwable) {
                            errorText = (t.message ?: "Failed to send")
                        } finally {
                            isSending = false
                            replyTo = null
                        }
                    }
                }
            )
        }
    }
}

@Composable
private fun RefreshBar(isLoading: Boolean, colors: ChatUiColors) {
    if (!isLoading) return

    val infinite = rememberInfiniteTransition()
    val pos by infinite.animateFloat(
        initialValue = -0.35f,
        targetValue = 1.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        )
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(3.dp)
            .background(colors.refreshTrack)
    ) {
        // We don't have Canvas everywhere, so use a moving Box
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(0.30f)
                .offset(x = (pos * 300f).dp) // simple constant width travel
                .background(colors.refreshThumb)
        )
    }
}

@Composable
private fun ChatRow(
    msg: ChatMessage,
    colors: ChatUiColors,
    onReplyUser: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val countryCode = remember(msg.author) { AuthStore.getUserCountry(context, msg.author) }

    // Site "chat-message": avatar 42 dp, author + time row, message text, hairline below.
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 13.dp),
            verticalAlignment = Alignment.Top
        ) {
            Avatar(
                author = msg.author,
                countryCode = countryCode,
                sizeDp = 42.dp,
                modifier = Modifier.pointerInput(Unit) { detectTapGestures { onReplyUser(msg.author) } }
            )
            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BasicText(
                        text = msg.author,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .pointerInput(Unit) { detectTapGestures { onReplyUser(msg.author) } },
                        style = TextStyle(
                            color = Color(0xFFEEEEEE),
                            fontSize = 12.sp,
                            lineHeight = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Spacer(Modifier.width(10.dp))
                    BasicText(
                        text = msg.timestamp,
                        style = TextStyle(
                            color = Color.White.copy(alpha = 0.55f),
                            fontSize = 11.sp,
                            lineHeight = 13.sp
                        )
                    )
                }

                Spacer(Modifier.height(4.dp))
                MessageBasicText(text = msg.rawMessage, colors = colors)
            }
        }
        HorizontalDivider(color = Color.White.copy(alpha = 0.05f), thickness = 1.dp)
    }
}

@Composable
private fun Avatar(
    author: String,
    countryCode: String?,
    sizeDp: Dp,
    modifier: Modifier = Modifier
) {
    val clean = author.trim()
    val primary = "http://lradio.in/img/users/$clean.jpg"
    val fallback = "http://lradio.in/img/users/default.jpg"

    var url by remember(clean) { mutableStateOf(primary) }

    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        AsyncImage(
        model = url,
        contentDescription = clean,
        modifier = Modifier
            .size(sizeDp)
            .clip(RoundedCornerShape(6.dp))
            .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(6.dp)),
        onState = { st ->
            if (st is AsyncImagePainter.State.Error && url != fallback) {
                url = fallback
            }
        }
    )
        val flag = countryFlagEmoji(countryCode)
        if (countryCode != null && flag != "ðŸ³ï¸") {
            BasicText(flag, style = TextStyle(fontSize = 10.sp, color = Color.White.copy(alpha = 0.75f)))
        }
    }

}

private val CHAT_SMILEYS: List<Pair<String, String>> = listOf(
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

private val SMILEY_TOKENS = CHAT_SMILEYS.map { it.first }

internal sealed class MsgSeg {
    data class Plain(val text: String, val bold: Boolean = false) : MsgSeg()
    data class Smiley(val url: String) : MsgSeg()
    data class Gif(val url: String) : MsgSeg()
}

@Composable
internal fun MessageBasicText(text: String, colors: ChatUiColors) {
    val segments = remember(text) { parseToSegmentsWithBoldPrefix(text) }

    WrapLayout(
        modifier = Modifier.fillMaxWidth(),
        itemSpacing = 2.dp,
        lineSpacing = 2.dp
    ) {
        for (seg in segments) {
            when (seg) {
                is MsgSeg.Plain -> {
                    BasicText(
                        text = buildAnnotatedString {
                            pushStyle(
                                SpanStyle(
                                    fontWeight = if (seg.bold) FontWeight.Bold else FontWeight.Normal,
                                    color = colors.messageText,
                                    fontSize = 14.sp
                                )
                            )
                            append(seg.text)
                            pop()
                        }
                    )
                }

                is MsgSeg.Smiley -> {
                    AsyncImage(
                        model = seg.url,
                        contentDescription = "smiley",
                        modifier = Modifier.size(18.dp)
                    )
                }

                is MsgSeg.Gif -> {
                    Box(
                        modifier = Modifier
                            .padding(vertical = 2.dp)
                            .size(46.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0x800F0F0F))
                            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(6.dp))
                    ) {
                        AsyncImage(
                            model = seg.url,
                            contentDescription = "GIF",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }
    }
}

/**
 * If message starts with <b>..</b>, that prefix is bold. Also replaces tokens with smiley gifs.
 */
internal fun parseToSegmentsWithBoldPrefix(raw: String): List<MsgSeg> {
    var s = raw
    var boldPrefix: String? = null

    if (s.startsWith("<b>")) {
        val end = s.indexOf("</b>")
        if (end > 3) {
            boldPrefix = s.substring(3, end)
            s = s.substring(end + 4)
        }
    }

    val tokenToUrl = CHAT_SMILEYS.associate { (token, name) ->
        token to "http://lradio.in/chat/images/$name.gif"
    }

    fun tokenize(text: String, bold: Boolean): List<MsgSeg> {
        if (text.isEmpty()) return emptyList()
        val out = ArrayList<MsgSeg>()
        var i = 0
        while (i < text.length) {
            var matchedToken: String? = null
            for (t in SMILEY_TOKENS) {
                if (text.regionMatches(i, t, 0, t.length, ignoreCase = false)) {
                    matchedToken = t
                    break
                }
            }
            if (matchedToken != null) {
                tokenToUrl[matchedToken]?.let { out.add(MsgSeg.Smiley(it)) }
                i += matchedToken.length
            } else {
                val start = i
                i++
                while (i < text.length) {
                    var next = false
                    for (t in SMILEY_TOKENS) {
                        if (text.regionMatches(i, t, 0, t.length, ignoreCase = false)) {
                            next = true
                            break
                        }
                    }
                    if (next) break
                    i++
                }
                out.add(MsgSeg.Plain(text.substring(start, i), bold))
            }
        }
        return out
    }

    val res = ArrayList<MsgSeg>()
    if (!boldPrefix.isNullOrEmpty()) res.addAll(splitGifUrls(boldPrefix, bold = true, tokenize = ::tokenize))
    res.addAll(splitGifUrls(s, bold = false, tokenize = ::tokenize))
    return res
}

private val CHAT_GIF_URL_REGEX = Regex("(?i)https?://\\S+\\.gif")

/** Splits text into plain/smiley segments and inline GIF tiles (site formatChatMessage). */
private fun splitGifUrls(
    text: String,
    bold: Boolean,
    tokenize: (String, Boolean) -> List<MsgSeg>
): List<MsgSeg> {
    if (text.isEmpty()) return emptyList()
    val out = ArrayList<MsgSeg>()
    var last = 0
    for (m in CHAT_GIF_URL_REGEX.findAll(text)) {
        if (m.range.first > last) {
            out.addAll(tokenize(text.substring(last, m.range.first), bold))
        }
        out.add(MsgSeg.Gif(m.value))
        last = m.range.last + 1
    }
    if (last < text.length) {
        out.addAll(tokenize(text.substring(last), bold))
    }
    if (out.isEmpty()) out.addAll(tokenize(text, bold))
    return out
}

@Composable
private fun Composer(
    sessionLoggedIn: Boolean,
    colors: ChatUiColors,
    text: String,
    showSmileys: Boolean,
    onToggleSmileys: () -> Unit,
    onTextChange: (String) -> Unit,
    onSmiley: (token: String) -> Unit,
    onSend: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.Transparent)
            .padding(10.dp)
    ) {
        if (!sessionLoggedIn) {
            BasicText(
                text = "Please register",
                style = TextStyle(color = colors.registerText, fontSize = 14.sp)
            )
            return@Column
        }

        var showEmoji by remember { mutableStateOf(false) }
        var showGifs by remember { mutableStateOf(false) }

        Row(verticalAlignment = Alignment.CenterVertically) {
            // Smiley toggle
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.inputBackground)
                    .padding(horizontal = 10.dp, vertical = 8.dp)
                    .pointerInput(Unit) { detectTapGestures { onToggleSmileys() } }
            ) {
                BasicText(text = ":-)", style = TextStyle(color = colors.inputText, fontSize = 14.sp))
            }

            Spacer(Modifier.width(6.dp))

            // Emoji panel toggle
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.inputBackground)
                    .padding(horizontal = 8.dp, vertical = 8.dp)
                    .pointerInput(Unit) {
                        detectTapGestures {
                            showEmoji = !showEmoji
                            if (showEmoji) showGifs = false
                        }
                    }
            ) {
                BasicText(text = "\uD83D\uDE42", style = TextStyle(color = colors.inputText, fontSize = 14.sp))
            }

            Spacer(Modifier.width(6.dp))

            // GIF panel toggle
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.inputBackground)
                    .padding(horizontal = 8.dp, vertical = 8.dp)
                    .pointerInput(Unit) {
                        detectTapGestures {
                            showGifs = !showGifs
                            if (showGifs) showEmoji = false
                        }
                    }
            ) {
                BasicText(text = "GIF", style = TextStyle(color = colors.inputText, fontSize = 12.sp))
            }

            Spacer(Modifier.width(8.dp))

            // Text input
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.inputBackground)
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                if (text.isEmpty()) {
                    BasicText(
                        text = "Message...",
                        style = TextStyle(color = colors.inputHint, fontSize = 14.sp)
                    )
                }
                BasicTextField(
                    value = text,
                    onValueChange = onTextChange,
                    textStyle = TextStyle(color = colors.inputText, fontSize = 14.sp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(Modifier.width(8.dp))

            // Send button
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.sendButtonBackground)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .pointerInput(Unit) { detectTapGestures { onSend() } }
            ) {
                BasicText(
                    text = "Send",
                    style = TextStyle(color = colors.sendButtonText, fontSize = 14.sp)
                )
            }
        }

        if (showSmileys) {
            Spacer(Modifier.height(8.dp))
            SmileyBar(colors = colors, onSmiley = onSmiley)
        }

        if (showEmoji) {
            Spacer(Modifier.height(8.dp))
            EmojiPanel(colors = colors, onEmoji = onSmiley)
        }

        if (showGifs) {
            Spacer(Modifier.height(8.dp))
            GifPanel(colors = colors, onPick = onSmiley)
        }
    }
}

@Composable
private fun SmileyBar(colors: ChatUiColors, onSmiley: (String) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.smileyBarBackground, RoundedCornerShape(10.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .horizontalScroll(rememberScrollState()),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for ((token, name) in CHAT_SMILEYS) {
            val url = "http://lradio.in/chat/images/$name.gif"
            Box(
                modifier = Modifier
                    .padding(end = 6.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.inputBackground)
                    .padding(6.dp)
                    .pointerInput(token) { detectTapGestures { onSmiley(token) } }
            ) {
                AsyncImage(
                    model = url,
                    contentDescription = name,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

/**
 * Simple wrapping layout (no experimental APIs).
 */
@Composable
private fun WrapLayout(
    modifier: Modifier = Modifier,
    itemSpacing: Dp,
    lineSpacing: Dp,
    content: @Composable () -> Unit
) {
    Layout(modifier = modifier, content = content) { measurables, constraints ->
        val hSpace = (itemSpacing.value * density).toInt().coerceAtLeast(0)
        val vSpace = (lineSpacing.value * density).toInt().coerceAtLeast(0)

        val maxWidth = constraints.maxWidth
        val placeables = measurables.map { it.measure(constraints.copy(minWidth = 0, minHeight = 0)) }

        val positions = ArrayList<Pair<Int, Int>>(placeables.size)
        var x = 0
        var y = 0
        var lineHeight = 0
        var usedWidth = 0

        for (p in placeables) {
            if (x > 0 && x + p.width > maxWidth) {
                x = 0
                y += lineHeight + vSpace
                lineHeight = 0
            }
            positions.add(x to y)
            x += p.width + hSpace
            usedWidth = maxOf(usedWidth, x)
            lineHeight = maxOf(lineHeight, p.height)
        }

        val height = (y + lineHeight).coerceAtLeast(constraints.minHeight)

        layout(width = maxWidth, height = height) {
            placeables.forEachIndexed { idx, p ->
                val (px, py) = positions[idx]
                p.placeRelative(px, py)
            }
        }
    }
}

private val CHAT_TIME_FORMAT = java.time.format.DateTimeFormatter.ofPattern("HH:mm:ss", Locale.US)

private fun currentTimeString(): String {
    return java.time.LocalTime.now().format(CHAT_TIME_FORMAT)
}

private val CHAT_EMOJIS: List<String> = listOf(
    "\uD83D\uDE00", "\uD83D\uDE03", "\uD83D\uDE04", "\uD83D\uDE01", "\uD83D\uDE06", "\uD83D\uDE05",
    "\uD83D\uDE02", "\uD83E\uDD23", "\uD83D\uDE0A", "\uD83D\uDE07", "\uD83D\uDE42", "\uD83D\uDE43",
    "\uD83D\uDE09", "\uD83D\uDE0C", "\uD83D\uDE0D", "\uD83E\uDD70", "\uD83D\uDE18", "\uD83D\uDE17",
    "\uD83D\uDE19", "\uD83D\uDE1A", "\uD83D\uDE0B", "\uD83D\uDE1B", "\uD83D\uDE1D", "\uD83D\uDE1C",
    "\uD83E\uDD2A", "\uD83E\uDD28", "\uD83E\uDDD0", "\uD83E\uDD13", "\uD83D\uDE0E", "\uD83E\uDD29",
    "\uD83E\uDD73", "\uD83D\uDE0F", "\uD83D\uDE12", "\uD83D\uDE1E", "\uD83D\uDE14", "\uD83D\uDE1F",
    "\uD83D\uDE15", "\uD83D\uDE41", "\u2639\uFE0F", "\uD83D\uDE23", "\uD83D\uDE16", "\uD83D\uDE2B",
    "\uD83D\uDE29", "\uD83E\uDD7A", "\uD83D\uDE22", "\uD83D\uDE2D", "\uD83D\uDE24", "\uD83D\uDE20",
    "\uD83D\uDE21", "\uD83E\uDD2C", "\uD83E\uDD2F", "\uD83D\uDE33", "\uD83E\uDD75", "\uD83E\uDD76",
    "\uD83D\uDE31", "\uD83D\uDE28", "\uD83D\uDE30", "\uD83D\uDE25", "\uD83D\uDE13", "\uD83E\uDD17",
    "\uD83E\uDD14", "\uD83E\uDD2D", "\uD83E\uDD2B", "\uD83D\uDE10", "\uD83D\uDE11", "\uD83D\uDE2C",
    "\uD83D\uDE44", "\uD83D\uDE2F", "\uD83D\uDE26", "\uD83D\uDE27", "\uD83D\uDE2E", "\uD83D\uDE32",
    "\uD83E\uDD71", "\uD83D\uDE34", "\uD83E\uDD24", "\uD83D\uDE2A", "\uD83D\uDE35", "\uD83E\uDD74",
    "\uD83E\uDD22", "\uD83E\uDD2E", "\uD83E\uDD27", "\uD83D\uDE37", "\uD83E\uDD12", "\uD83E\uDD15",
    "\uD83E\uDD11", "\uD83E\uDD20", "\uD83D\uDE08", "\uD83D\uDC7F", "\uD83D\uDC7D", "\uD83D\uDE80"
)

@Composable
private fun EmojiPanel(colors: ChatUiColors, onEmoji: (String) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.smileyBarBackground, RoundedCornerShape(10.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        WrapLayout(
            modifier = Modifier.fillMaxWidth(),
            itemSpacing = 6.dp,
            lineSpacing = 4.dp
        ) {
            CHAT_EMOJIS.forEach { e ->
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(colors.inputBackground)
                        .clickable { onEmoji(e) }
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                ) {
                    BasicText(text = e, style = TextStyle(color = colors.inputText, fontSize = 16.sp))
                }
            }
        }
    }
}

@Composable
private fun GifPanel(colors: ChatUiColors, onPick: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<GifItem>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun doSearch(q: String) {
        if (loading) return
        loading = true
        error = null
        scope.launch {
            val res = runCatching { withContext(Dispatchers.IO) { GifRepository.search(context, q) } }.getOrNull()
            loading = false
            if (res == null) {
                error = "GIF search failed"
            } else {
                results = res.take(9)
                if (results.isEmpty()) error = "No GIFs found"
            }
        }
    }

    LaunchedEffect(Unit) { doSearch("") }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.smileyBarBackground, RoundedCornerShape(10.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.inputBackground)
                    .padding(horizontal = 10.dp, vertical = 7.dp)
            ) {
                if (query.isEmpty()) {
                    BasicText(
                        text = "Search GIF\u2026",
                        style = TextStyle(color = colors.inputHint, fontSize = 13.sp)
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    textStyle = TextStyle(color = colors.inputText, fontSize = 13.sp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.sendButtonBackground)
                    .clickable { doSearch(query) }
                    .padding(horizontal = 10.dp, vertical = 7.dp)
            ) {
                BasicText(
                    text = if (loading) "\u2026" else "Find",
                    style = TextStyle(color = colors.sendButtonText, fontSize = 13.sp)
                )
            }
        }

        val err = error
        if (err != null) {
            Spacer(Modifier.height(6.dp))
            BasicText(text = err, style = TextStyle(color = colors.errorText, fontSize = 12.sp))
        }

        if (results.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                results.chunked(3).forEach { rowItems ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        rowItems.forEach { gif ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(64.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(colors.inputBackground)
                                    .clickable { onPick(gif.url) }
                            ) {
                                AsyncImage(
                                    model = gif.preview,
                                    contentDescription = gif.title.ifBlank { "GIF" },
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                        repeat(3 - rowItems.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

private fun isOnline(context: android.content.Context): Boolean {
    val cm = context.getSystemService(android.content.Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    val network = cm.activeNetwork ?: return false
    val caps = cm.getNetworkCapabilities(network) ?: return false
    return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
}
