package lradio.app.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp

@Composable
fun AboutScreen(onPrivacyPolicy: () -> Unit) {
    val uriHandler = LocalUriHandler.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "🎧 LUGA RADIO",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Dance Radio Station",
            style = MaterialTheme.typography.titleMedium
        )

        Spacer(Modifier.height(8.dp))

        Text(
            text = "Founded in 2005 and streaming live from Cyprus, LUGA RADIO is an online station dedicated to Trance and Progressive music.",
            style = MaterialTheme.typography.bodyLarge
        )
        Text(
            text = "Broadcasting 24/7, we deliver the latest releases, iconic dance hits, and exclusive radio shows from world-class DJs and producers.",
            style = MaterialTheme.typography.bodyLarge
        )
        Text(
            text = "Fast, energetic, and always evolving — tune in and feel the rhythm.",
            style = MaterialTheme.typography.bodyLarge
        )

        Spacer(Modifier.height(12.dp))

        Text(
            text = "Contact",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = "lugaradiocyprus@gmail.com",
            style = MaterialTheme.typography.bodyLarge.copy(textDecoration = TextDecoration.Underline),
            modifier = Modifier.clickable { uriHandler.openUri("mailto:lugaradiocyprus@gmail.com") }
        )

Text(
    text = "https://lradio.in",
    style = MaterialTheme.typography.bodyLarge.copy(textDecoration = TextDecoration.Underline),
    modifier = Modifier.clickable { uriHandler.openUri("https://lradio.in") }
)

Spacer(Modifier.height(24.dp))

Text(
    text = "Privacy Policy",
    style = MaterialTheme.typography.bodyLarge.copy(textDecoration = TextDecoration.Underline),
    modifier = Modifier.clickable { onPrivacyPolicy() }
)

    }
}
