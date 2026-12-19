package lradio.app.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import lradio.app.R
import lradio.app.auth.UserSession
import lradio.app.network.ContactRepository
import lradio.app.ui.SiteCard
import lradio.app.ui.AppFooterBar
import lradio.app.ui.rememberScrollMemory
import lradio.app.ui.rememberRememberedScrollState

private data class AboutValue(val number: String, val title: String, val text: String)

private val ABOUT_VALUES = listOf(
    AboutValue("01", "Always on", "Live dance radio from Cyprus, around the clock."),
    AboutValue("02", "Made for music", "Trance, progressive, guest mixes and new discoveries."),
    AboutValue("03", "One community", "Listeners, DJs and music lovers sharing the frequency.")
)

/**
 * About page, same content and structure as the site (renderAboutPage):
 * hero card with the logo, eyebrow + slogan, description and the "Contact the station" form
 * (POST contact.php), followed by the three value cards.
 */
@Composable
fun AboutScreen(
    onPrivacyPolicy: () -> Unit,
    session: UserSession? = null
) {
    val uriHandler = LocalUriHandler.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val wide = LocalConfiguration.current.screenWidthDp >= 600

    var showForm by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var subject by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    var statusIsError by remember { mutableStateOf(false) }
    var sending by remember { mutableStateOf(false) }

    fun sendMessage() {
        if (sending) return
        if (name.isBlank() || email.isBlank() || subject.isBlank() || message.isBlank()) {
            status = "Please fill in all fields."
            statusIsError = true
            return
        }
        if (!email.contains("@") || !email.contains(".")) {
            status = "Please enter a valid email address."
            statusIsError = true
            return
        }
        sending = true
        status = "Sending\u2026"
        statusIsError = false
        scope.launch {
            val res = ContactRepository.send(context, name, email, subject, message)
            sending = false
            status = res.message
            statusIsError = !res.ok
            if (res.ok) {
                subject = ""
                message = ""
            }
        }
    }
    val copy: @Composable ColumnScope.() -> Unit = {
        Text(
            text = "DANCE RADIO STATION \u00B7 CYPRUS",
            color = Color(0xFFF97519),
            fontSize = 10.sp,
            lineHeight = 12.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.6.sp
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = "Feel the rhythm.\nWherever you are.",
            color = Color(0xFFFFF6F1),
            fontSize = if (wide) 34.sp else 28.sp,
            lineHeight = if (wide) 38.sp else 32.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.5f).sp
        )
        Spacer(Modifier.height(14.dp))
        Text(
            text = "Founded in 2005 and broadcasting from Cyprus, LUGA RADIO is an online station " +
                "dedicated to Trance and Progressive music. We stream around the clock with fresh " +
                "releases, timeless dance tracks and exclusive radio shows.",
            color = Color(0xFFD0C5C2),
            fontSize = 13.sp,
            lineHeight = 22.sp
        )
        Spacer(Modifier.height(16.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(15.dp)
        ) {
            Text(
                text = if (showForm) "Contact the station \u25BE" else "Contact the station",
                color = Color(0xFFF27B74),
                fontSize = 12.sp,
                lineHeight = 15.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clickable {
                        showForm = !showForm
                        if (showForm) {
                            if (name.isBlank() && session != null) name = session.username
                            if (email.isBlank() && session != null) email = session.email
                            status = ""
                        }
                    }
                    .padding(vertical = 6.dp)
            )
            Text(
                text = "Privacy policy",
                color = Color(0xFFF27B74),
                fontSize = 12.sp,
                lineHeight = 15.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clickable { onPrivacyPolicy() }
                    .padding(vertical = 6.dp)
            )
        }
        if (showForm) {
            Spacer(Modifier.height(8.dp))
            AdminField(value = name, onChange = { name = it.take(100) }, label = "Your name")
            AdminField(value = email, onChange = { email = it.take(254) }, label = "Your email")
            AdminField(value = subject, onChange = { subject = it.take(150) }, label = "Subject")
            AdminMultilineField(
                value = message,
                onChange = { message = it.take(5000) },
                label = "Message",
                minHeight = 130.dp
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AdminButton(
                    text = if (sending) "Sending\u2026" else "Send message",
                    enabled = !sending
                ) { sendMessage() }
                Text(
                    text = "Contact email: lugaradiocyprus@gmail.com",
                    color = Color(0xFFD0C5C2),
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .clickable {
                            runCatching { uriHandler.openUri("mailto:lugaradiocyprus@gmail.com") }
                        }
                        .padding(vertical = 6.dp)
                )
            }
            if (status.isNotBlank()) {
                Text(
                    text = status,
                    color = if (statusIsError) Color(0xFFFF9B94) else Color(0xFF8FE0A5),
                    fontSize = 12.sp,
                    lineHeight = 16.sp
                )
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberRememberedScrollState(rememberScrollMemory("page.about")))
            // No bottom padding: the copyright footer is the last element of the page.
            .padding(start = 12.dp, end = 12.dp, top = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SiteCard {
            if (wide) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 26.dp, vertical = 22.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier.weight(0.7f),
                        contentAlignment = Alignment.Center
                    ) { AboutLogo() }
                    Spacer(Modifier.width(30.dp))
                    Column(modifier = Modifier.weight(1.3f), content = copy)
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    AboutLogo()
                    Spacer(Modifier.height(14.dp))
                    Column(modifier = Modifier.fillMaxWidth(), content = copy)
                }
            }
        }
        ABOUT_VALUES.forEach { v -> AboutValueCard(v) }
        Spacer(Modifier.height(4.dp))

        // Fill the remaining height so the footer stays at the bottom of short pages.
        Spacer(Modifier.weight(1f))
        // Copyright strip at the bottom of the page (visible only when scrolled to the end).
        AppFooterBar()
    }
}

@Composable
private fun AboutLogo() {
    Image(
        painter = painterResource(id = R.drawable.lugaradio_header_low),
        contentDescription = "Luga Radio",
        contentScale = ContentScale.Fit,
        modifier = Modifier
            .widthIn(max = 280.dp)
            .heightIn(max = 150.dp)
    )
}

@Composable
private fun AboutValueCard(v: AboutValue) {
    SiteCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Text(
                text = v.number,
                color = Color(0xFFF0716B),
                fontSize = 11.sp,
                lineHeight = 14.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = v.title,
                color = Color(0xFFFFF6F1),
                fontSize = 15.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = v.text,
                color = Color(0xFF979D9F),
                fontSize = 11.sp,
                lineHeight = 16.sp
            )
        }
    }
}
