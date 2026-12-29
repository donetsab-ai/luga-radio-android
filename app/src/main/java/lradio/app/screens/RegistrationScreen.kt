package lradio.app.screens

import android.widget.Toast
import android.util.Log
import android.content.res.Configuration
import androidx.compose.foundation.clickable
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.text.style.TextDecoration
import lradio.app.auth.ForgotPasswordRepository
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import kotlinx.coroutines.launch
import lradio.app.auth.AuthRepository
import lradio.app.auth.AuthStore
import lradio.app.auth.GoogleAuthRepository
import lradio.app.auth.UserSession
import lradio.app.ui.GoogleSignInDialog
import lradio.app.util.countryFlagEmoji
import lradio.app.ui.AppFooterBar
import lradio.app.ui.rememberScrollMemory
import lradio.app.ui.rememberRememberedScrollState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun RegistrationScreen(
    session: UserSession?,
    onSessionChanged: (UserSession?) -> Unit,
    prefillUsername: String? = null,
    onRegisterUser: () -> Unit = {},
    onEditUser: () -> Unit = {},
    onStats: () -> Unit = {},
    onListeners: () -> Unit = {},
    onAdmin: () -> Unit = {},
    onResidentDj: () -> Unit = {},
    onPrivacyPolicy: () -> Unit = {},
    keepScreenOnDuringPlayback: Boolean = false,
    onKeepScreenOnDuringPlaybackChange: (Boolean) -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val scrollState = rememberRememberedScrollState(rememberScrollMemory("page.registration"))

    // Refresh the account meta (registration date, country, access level) from the site DB on
    // every visit to the account page - so a level changed on the site (Pro / Resident DJ / Admin)
    // is picked up without signing out and back in.
    LaunchedEffect(session?.username) {
        val s = session ?: return@LaunchedEffect
        val meta = runCatching { AuthRepository.fetchUserMeta(s.username) }.getOrNull() ?: return@LaunchedEffect
        val updated = s.copy(
            email = if (s.email.isBlank()) meta.email else s.email,
            countryCode = if (s.countryCode.isBlank()) meta.countryCode else s.countryCode,
            registeredAtSec = s.registeredAtSec ?: meta.registeredAtSec,
            accountType = meta.accountType
        )
        if (updated != s) onSessionChanged(updated)
    }



    var username by remember { mutableStateOf(prefillUsername ?: "") }
    var password by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    // Google sign-in (site google_auth.php flow)
    var googleLoading by remember { mutableStateOf(false) }
    var googleError by remember { mutableStateOf<String?>(null) }
    // clientId to nonce while the Google web dialog is open
    var googleFlow by remember { mutableStateOf<Pair<String, String>?>(null) }

    fun finishGoogleSignIn(credential: String, nonce: String) {
        googleFlow = null
        googleLoading = true
        googleError = null
        scope.launch {
            try {
                val res = GoogleAuthRepository.authenticate(credential, nonce)
                if (!res.ok) {
                    googleError = GoogleAuthRepository.errorMessage(res.error)
                    return@launch
                }
                val meta = AuthRepository.fetchUserMeta(res.username)
                val s = UserSession(
                    username = res.username,
                    accountType = res.level,
                    email = meta?.email.orEmpty(),
                    countryCode = meta?.countryCode.orEmpty(),
                    registeredAtSec = meta?.registeredAtSec
                )
                AuthStore.save(context, s)
                lradio.app.playlists.PlaylistStore.saveToken(context, res.token, res.expiresAtSec)
                error = null
                onSessionChanged(s)
            } finally {
                googleLoading = false
            }
        }
    }

    // Forgot password UI
    var showForgot by remember { mutableStateOf(false) }
    var forgotQuery by remember { mutableStateOf("") }
    var forgotLoading by remember { mutableStateOf(false) }
    var forgotError by remember { mutableStateOf<String?>(null) }
    var forgotStatus by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(prefillUsername) {
        if (!prefillUsername.isNullOrBlank()) username = prefillUsername
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            // No bottom padding: the copyright footer is the last element of the page.
            .padding(start = 16.dp, end = 16.dp, top = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (session == null) {
            Text(
                text = "Sign In",
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))
        } else {
            Spacer(Modifier.height(12.dp))
        }

        Spacer(Modifier.height(12.dp))

        if (session == null) {
            OutlinedTextField(
                value = username,
                onValueChange = {
                    username = it
                    error = null
                },
                label = { Text("Username") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                enabled = !loading
            )

            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = password,
                onValueChange = {
                    password = it
                    error = null
                },
                label = { Text("Password") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                enabled = !loading,
                visualTransformation = PasswordVisualTransformation()
            )

            if (error != null) {
                Spacer(Modifier.height(10.dp))
                Text(text = error!!, color = MaterialTheme.colorScheme.error)
            }

            Spacer(Modifier.height(12.dp))

            Button(
                onClick = {
                    if (loading) return@Button
                    loading = true
                    error = null
                    scope.launch {
                        try {
                            val s = AuthRepository.authenticate(username.trim(), password)
                            if (s != null) {
                                AuthStore.save(context, s)
                                AuthStore.savePassword(context, s.username, password)
                                // Playlist API token (TXT API on server)
                                runCatching {
                                    val pl = lradio.app.playlists.PlaylistApi().login(s.username, password)
                                    if (pl != null) {
                                        lradio.app.playlists.PlaylistStore.saveToken(context, pl.token, pl.expiresAtSec)
                                    } else {
                                        // If playlist API is not available, keep app session but clear playlist token.
                                        lradio.app.playlists.PlaylistStore.clear(context)
                                    }
                                }
                                onSessionChanged(s)
                            } else {
                                error = "Wrong username or password"
                            }
                        } finally {
                            loading = false
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = !loading
            ) {
                if (loading) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp))
                    Spacer(Modifier.padding(6.dp))
                }
                Text("Sign In")
            }

            Spacer(Modifier.height(8.dp))

            // Google sign-in (site: divider "or" + Google button)
            Spacer(Modifier.height(12.dp))
            HorizontalDivider(
                modifier = Modifier.fillMaxWidth(),
                color = Color.White.copy(alpha = 0.20f)
            )
            Spacer(Modifier.height(10.dp))

            Button(
                onClick = {
                    if (googleLoading || loading) return@Button
                    googleLoading = true
                    googleError = null
                    scope.launch {
                        try {
                            val clientId = GoogleAuthRepository.clientId()
                            val bytes = ByteArray(32).also { java.security.SecureRandom().nextBytes(it) }
                            val nonce = bytes.joinToString("") { b -> "%02x".format(b) }
                            googleFlow = clientId to nonce
                        } finally {
                            googleLoading = false
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = !loading && !googleLoading,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFFFFFFF),
                    contentColor = Color(0xFF1F1F1F),
                    disabledContainerColor = Color(0xFFFFFFFF).copy(alpha = 0.6f),
                    disabledContentColor = Color(0xFF1F1F1F).copy(alpha = 0.6f)
                )
            ) {
                if (googleLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = Color(0xFF4285F4)
                    )
                    Spacer(Modifier.size(8.dp))
                }
                Text("Sign in with Google")
            }

            if (googleError != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = googleError!!,
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(Modifier.height(8.dp))

            Button(
                onClick = { onRegisterUser() },
                modifier = Modifier.fillMaxWidth(),
                enabled = !loading
            ) {
                Text("Register User")
            }


            Spacer(Modifier.height(10.dp))

            Text(
                text = "Forgot Your Password?",
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = !loading && !forgotLoading) {
                        showForgot = !showForgot
                        forgotError = null
                        forgotStatus = null
                    },
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
                textDecoration = TextDecoration.Underline
            )

            Spacer(Modifier.height(8.dp))

            Text(
                text = "Privacy Policy",
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = !loading && !forgotLoading) { onPrivacyPolicy() },
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
                textDecoration = TextDecoration.Underline
            )


            if (showForgot) {
                Spacer(Modifier.height(8.dp))

                OutlinedTextField(
                    value = forgotQuery,
                    onValueChange = { forgotQuery = it },
                    label = { Text("E-mail or Username") },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !loading && !forgotLoading,
                    singleLine = true
                )

                Spacer(Modifier.height(8.dp))

                Button(
                    onClick = {
                        scope.launch {
                            forgotError = null
                            forgotStatus = null
                            val q = forgotQuery.trim()
                            if (q.isBlank()) {
                                forgotError = "Enter your registered e-mail or username"
                                return@launch
                            }
                            forgotLoading = true
                            try {
                                val res = ForgotPasswordRepository.requestPassword(q)
                                Log.i("ForgotPasswordUI", "result ok=${res.ok} mailSent=${res.mailSent} error=${res.error}")
                                if (res.ok) {
                                    forgotStatus = when {
                                        res.mailSent == true -> "E-mail sent to the registered address."
                                        res.error == "not_found" -> "User / e-mail not found."
                                        else -> "E-mail could not be sent. Please try again later."
                                    }
                                    Toast.makeText(context, forgotStatus, Toast.LENGTH_LONG).show()
                                } else {
                                    forgotError = res.error ?: "Request failed"
                                }
                            } finally {
                                forgotLoading = false
                            }
                        }
                    },
                    enabled = !loading && !forgotLoading,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (forgotLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                    }
                    Text("Send Password")
                }

                if (forgotStatus != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = forgotStatus!!,
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                if (forgotError != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = forgotError!!,
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val v = AuthStore.getAvatarUpdatedAt(context)
                val url = "http://lradio.in/img/users/" + session.username.replace(" ", "%20") + ".jpg?v=" + v
                AsyncImage(
                    model = ImageRequest.Builder(context).data(url).crossfade(true).build(),
                    contentDescription = "avatar",
                    modifier = Modifier.size(72.dp)
                )

                Spacer(Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = session.username,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = session.email,
                        style = MaterialTheme.typography.bodyMedium
                    )

                    // Role, same wording as the site's account page (User / Admin / Pro / Resident DJ).
                    Text(
                        text = "Role: " + lradio.app.auth.UserLevels.label(session.accountType),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold
                    )

                    // Registration date & country
                    val regText = remember(session.registeredAtSec) {
                        val sec = session.registeredAtSec
                        if (sec == null || sec <= 0L) null else {
                            val df = SimpleDateFormat("dd.MM.yyyy", Locale.getDefault())
                            df.format(Date(sec * 1000L))
                        }
                    }
                    if (regText != null) {
                        Text(
                            text = "Registered: " + regText,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    if (session.countryCode.isNotBlank()) {
                        Text(
                            text = countryFlagEmoji(session.countryCode) + " " + session.countryCode,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            val signOutAction: () -> Unit = {
                AuthStore.clear(context)
                lradio.app.playlists.PlaylistStore.clear(context)
                onSessionChanged(null)
            }

            if (isLandscape) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = { onEditUser() },
                        modifier = Modifier.weight(1f)
                    ) { Text("Edit") }

                    Button(
                        onClick = signOutAction,
                        modifier = Modifier.weight(1f)
                    ) { Text("Sign Out") }

                    if (session.accountType == 1) {
                        Button(
                            onClick = { onAdmin() },
                            modifier = Modifier.weight(1f)
                        ) { Text("Admin") }

                        Button(
                            onClick = { onStats() },
                            modifier = Modifier.weight(1f)
                        ) { Text("Stats") }

                        Button(
                            onClick = { onListeners() },
                            modifier = Modifier.weight(1f)
                        ) { Text("Listeners") }
                    } else if (session.accountType == 2) {
                        // Resident DJ (site: "Resident DJ" + "Listeners" pills in the account bar).
                        Button(
                            onClick = { onResidentDj() },
                            modifier = Modifier.weight(1f)
                        ) { Text("Resident DJ") }

                        Button(
                            onClick = { onListeners() },
                            modifier = Modifier.weight(1f)
                        ) { Text("Listeners") }
                    }
                }
            } else {
                // Primary actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = { onEditUser() },
                        modifier = Modifier.weight(1f)
                    ) { Text("Edit") }

                    Button(
                        onClick = signOutAction,
                        modifier = Modifier.weight(1f)
                    ) { Text("Sign Out") }
                }

                // Admin-only actions (under Edit/Sign Out)
                if (session.accountType == 1) {
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Button(
                            onClick = { onAdmin() },
                            modifier = Modifier.weight(1f)
                        ) { Text("Admin") }

                        Button(
                            onClick = { onStats() },
                            modifier = Modifier.weight(1f)
                        ) { Text("Stats") }

                        Button(
                            onClick = { onListeners() },
                            modifier = Modifier.weight(1f)
                        ) { Text("Listeners") }
                    }
                } else if (session.accountType == 2) {
                    // Resident DJ (site: "Resident DJ" + "Listeners" pills in the account bar).
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Button(
                            onClick = { onResidentDj() },
                            modifier = Modifier.weight(1f)
                        ) { Text("Resident DJ") }

                        Button(
                            onClick = { onListeners() },
                            modifier = Modifier.weight(1f)
                        ) { Text("Listeners") }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            HorizontalDivider(modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Keep screen on during playback",
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Text(
                        text = "The screen will stay awake only while audio is playing.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Switch(
                    checked = keepScreenOnDuringPlayback,
                    onCheckedChange = onKeepScreenOnDuringPlaybackChange
                )
            }
        }

        // Fill the remaining height so the footer stays at the bottom of short pages.
        Spacer(Modifier.weight(1f))
        // Copyright strip at the bottom of the page (visible only when scrolled to the end).
        AppFooterBar()
    }

    // Google account picker (Google Identity Services in a WebView) — returns the ID token.
    val flow = googleFlow
    if (flow != null) {
        GoogleSignInDialog(
            clientId = flow.first,
            nonce = flow.second,
            onCredential = { credential -> finishGoogleSignIn(credential, flow.second) },
            onError = { message ->
                googleFlow = null
                googleError = if (message.startsWith("script_")) {
                    "Could not load Google sign-in. Check the internet connection and try again."
                } else {
                    "Google could not verify your account. Please try again."
                }
            },
            onDismiss = { googleFlow = null }
        )
    }
}
