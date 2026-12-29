package lradio.app.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import lradio.app.ui.AppFooterBar
import lradio.app.ui.rememberScrollMemory
import lradio.app.ui.rememberRememberedScrollState
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacyPolicyScreen(onBack: () -> Unit) {
    // Nested inside AppScaffold, which already pads for the system bars (edge-to-edge on
    // Android 16+): zero insets here so the status bar height is not applied twice.
    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        // Transparent: the page background (with the site night veil) comes from the app root,
        // otherwise this nested Scaffold would paint an opaque colour over the day/night veil.
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(0, 0, 0, 0),
                colors = androidx.compose.material3.TopAppBarDefaults.topAppBarColors(
                    containerColor = androidx.compose.ui.graphics.Color.Transparent
                ),
                title = { Text("Privacy Policy") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                // No bottom padding: the copyright footer is the last element of the page.
                .padding(start = 16.dp, end = 16.dp, top = 16.dp)
                .verticalScroll(rememberRememberedScrollState(rememberScrollMemory("page.privacy")))
        ) {
            Text("Luga Radio", style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(8.dp))
            Text("Effective date: February 15, 2026")
            Spacer(Modifier.height(16.dp))

            Text("This Privacy Policy explains how the mobile application Luga Radio collects, uses, and protects information when you use it.")
            Spacer(Modifier.height(16.dp))

            Text("Information We Collect", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(6.dp))
            Text("The app does not require registration and does not collect personal information such as name, phone number, or address.")
            Spacer(Modifier.height(6.dp))
            Text("We may automatically collect technical information such as device type, OS version, IP address, app version, crash logs, and usage statistics.")
            Spacer(Modifier.height(16.dp))

            Text("How We Use Information", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(6.dp))
            Text("• To provide and maintain the radio streaming service")
            Text("• To improve app stability and performance")
            Text("• To analyze usage and fix technical issues")
            Text("• To display ads (if enabled)")
            Spacer(Modifier.height(16.dp))

            Text("Third-Party Services", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(6.dp))
            Text("The app may use third-party services such as Google Play Services, Google AdMob, and Firebase Analytics. These services may collect data according to their own privacy policies.")
            Spacer(Modifier.height(6.dp))
            Text("Google Privacy Policy: https://policies.google.com/privacy")
            Spacer(Modifier.height(16.dp))

            Text("Children's Privacy", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(6.dp))
            Text("The app is not directed to children under 13. We do not knowingly collect personal information from children.")
            Spacer(Modifier.height(16.dp))

            Text("Security", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(6.dp))
            Text("We take reasonable measures to protect information, but no method of transmission over the Internet is completely secure.")
            Spacer(Modifier.height(16.dp))

            Text("Changes to This Policy", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(6.dp))
            Text("We may update this Privacy Policy from time to time. Updates will be posted on this page with a revised effective date.")
            Spacer(Modifier.height(16.dp))

            Text("Contact", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(6.dp))
            Text("Email: lugaradiocyprus@gmail.com")
            Spacer(Modifier.height(16.dp))

            // Fill the remaining height so the footer stays at the bottom of short pages.
            Spacer(Modifier.weight(1f))
            // Copyright strip at the bottom of the page (visible only when scrolled to the end).
            AppFooterBar()
        }
    }
}
