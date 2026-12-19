package lradio.app.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.KeyboardOptions
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import lradio.app.network.GuestDjForm
import lradio.app.network.GuestDjRepository
import lradio.app.util.COUNTRIES
import lradio.app.util.countryFlagEmoji
import lradio.app.ui.AppFooterBar
import lradio.app.ui.rememberScrollMemory
import lradio.app.ui.rememberRememberedScrollState

/** Guest DJ submission form (site 7.13 / ?page=submit). */
@Composable
fun GuestDjScreen(onBack: () -> Unit = {}) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var countryCode by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var genre by remember { mutableStateOf("") }
    var duration by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var tracklist by remember { mutableStateOf("") }
    var mixUrl by remember { mutableStateOf("") }
    var socials by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var consentRules by remember { mutableStateOf(false) }
    var consentRights by remember { mutableStateOf(false) }

    var imageBytes by remember { mutableStateOf<ByteArray?>(null) }
    var imageName by remember { mutableStateOf<String?>(null) }
    var imageMime by remember { mutableStateOf<String?>(null) }
    var imageLabel by remember { mutableStateOf("") }

    var token by remember { mutableStateOf<String?>(null) }
    var tokenAtMs by remember { mutableStateOf(0L) }
    var submitting by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf<String?>(null) }
    var statusOk by remember { mutableStateOf(false) }
    var fieldErrors by remember { mutableStateOf<Map<String, String>>(emptyMap()) }

    var countryMenu by remember { mutableStateOf(false) }
    var genreMenu by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val t = runCatching { GuestDjRepository.token(context) }.getOrNull()
        if (!t.isNullOrBlank()) {
            token = t
            tokenAtMs = System.currentTimeMillis()
        }
    }

    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            val bytes = runCatching {
                context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            }.getOrNull()
            when {
                bytes == null -> Toast.makeText(context, "Failed to read image", Toast.LENGTH_SHORT).show()
                bytes.size > 3 * 1024 * 1024 ->
                    Toast.makeText(context, "Image is larger than 3 MB", Toast.LENGTH_SHORT).show()
                else -> {
                    val mime = context.contentResolver.getType(uri) ?: "image/jpeg"
                    imageBytes = bytes
                    imageMime = mime
                    imageName = if (mime.contains("png")) "photo.png" else "photo.jpg"
                    imageLabel = imageName ?: "image"
                    Toast.makeText(context, "Image selected", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    fun doSubmit() {
        if (submitting) return
        val errs = LinkedHashMap<String, String>()
        if (name.isBlank()) errs["name"] = "Enter your DJ / artist name."
        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()) {
            errs["email"] = "Enter a valid email address."
        }
        if (title.isBlank()) errs["title"] = "Enter the mix title."
        if (genre.isBlank()) errs["genre"] = "Choose a music genre."
        if (duration.isNotBlank() && (duration.toIntOrNull() == null || duration.toInt() !in 1..600)) {
            errs["duration"] = "Enter the duration in minutes (1-600)."
        }
        val urlOk = mixUrl.trim().startsWith("http://") || mixUrl.trim().startsWith("https://")
        if (mixUrl.isBlank() || !urlOk) errs["mix_url"] = "Enter a valid link (http or https) to your mix."
        if (!consentRules) errs["consent_rules"] = "Please accept the submission rules."
        if (!consentRights) errs["consent_rights"] = "Please confirm that you hold the rights."
        fieldErrors = errs
        if (errs.isNotEmpty()) {
            statusOk = false
            statusText = errs.values.first()
            return
        }

        submitting = true
        statusText = null
        scope.launch {
            var tk = token
            if (tk.isNullOrBlank()) {
                tk = runCatching { GuestDjRepository.token(context) }.getOrNull()
                token = tk
                tokenAtMs = System.currentTimeMillis()
            }
            if (tk.isNullOrBlank()) {
                submitting = false
                statusOk = false
                statusText = "Could not start the form session, try again"
                return@launch
            }
            // Server requires the token to be at least 4 seconds old.
            val elapsed = System.currentTimeMillis() - tokenAtMs
            if (elapsed < 4400L) delay(4400L - elapsed)

            val form = GuestDjForm(
                name = name,
                email = email,
                country = countryCode,
                title = title,
                genre = genre,
                duration = duration,
                description = description,
                tracklist = tracklist,
                mixUrl = mixUrl,
                socials = socials,
                consentRules = consentRules,
                consentRights = consentRights
            )
            val res = runCatching {
                GuestDjRepository.submit(
                    context = context,
                    form = form,
                    token = tk,
                    imageBytes = imageBytes,
                    imageName = imageName,
                    imageMime = imageMime
                )
            }.getOrNull()
            submitting = false
            token = null
            tokenAtMs = 0L
            if (res == null) {
                statusOk = false
                statusText = "Network error, please try again"
            } else if (res.ok) {
                statusOk = true
                fieldErrors = emptyMap()
                val ref = res.reference?.let { " Reference: $it." } ?: ""
                statusText = (res.message ?: "Thank you! Your mix was received.") + ref
                Toast.makeText(context, "Mix submitted", Toast.LENGTH_SHORT).show()
            } else {
                statusOk = false
                fieldErrors = res.errors
                statusText = res.message ?: res.errors.values.firstOrNull() ?: "Submission failed"
            }
        }
    }

    val countryLabel = if (countryCode.isBlank()) "" else {
        COUNTRIES.firstOrNull { it.code == countryCode }?.let { "${countryFlagEmoji(it.code)} ${it.name}" }
            ?: countryCode
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onBack() }
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back",
                tint = Color.White
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "Guest DJ",
                color = Color.White,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberRememberedScrollState(rememberScrollMemory("page.guestdj")))
                // No bottom padding: the copyright footer is the last element of the page.
                .padding(start = 16.dp, end = 16.dp, top = 6.dp)
        ) {
            Text(
                text = "Get Your Mix Heard on LUGA RADIO",
                color = Color.White,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Approved guests get their own public page, a share link and a place in the programme. " +
                    "Every submission is moderated before publishing.",
                color = Color.White.copy(alpha = 0.8f),
                fontSize = 12.sp
            )
            Spacer(Modifier.height(10.dp))

            FormField(
                label = "DJ / Artist Name *",
                value = name,
                onChange = { name = it },
                error = fieldErrors["name"]
            )
            FormField(
                label = "Email *",
                value = email,
                onChange = { email = it },
                error = fieldErrors["email"],
                keyboardType = KeyboardType.Email
            )

            Box {
                FormField(label = "Country", value = countryLabel, onChange = {}, readOnly = true)
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .clickable { countryMenu = true }
                )
                DropdownMenu(expanded = countryMenu, onDismissRequest = { countryMenu = false }) {
                    COUNTRIES.forEach { c ->
                        DropdownMenuItem(
                            text = { Text("${countryFlagEmoji(c.code)} ${c.name}") },
                            onClick = {
                                countryCode = c.code
                                countryMenu = false
                            }
                        )
                    }
                }
            }

            FormField(
                label = "Mix Title *",
                value = title,
                onChange = { title = it },
                error = fieldErrors["title"]
            )

            Box {
                FormField(label = "Music Genre *", value = genre, onChange = {}, readOnly = true)
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .clickable { genreMenu = true }
                )
                DropdownMenu(expanded = genreMenu, onDismissRequest = { genreMenu = false }) {
                    GuestDjRepository.GENRES.forEach { g ->
                        DropdownMenuItem(
                            text = { Text(g) },
                            onClick = {
                                genre = g
                                genreMenu = false
                            }
                        )
                    }
                }
            }
            val genreErr = fieldErrors["genre"]
            if (!genreErr.isNullOrBlank()) {
                Text(
                    text = genreErr,
                    color = Color(0xFFFFCDD2),
                    fontSize = 11.sp,
                    modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)
                )
            }

            FormField(
                label = "Duration (minutes)",
                value = duration,
                onChange = { v -> duration = v.filter { it.isDigit() }.take(3) },
                error = fieldErrors["duration"],
                keyboardType = KeyboardType.Number
            )
            FormField(
                label = "Mix URL *",
                value = mixUrl,
                onChange = { mixUrl = it },
                error = fieldErrors["mix_url"],
                keyboardType = KeyboardType.Uri
            )
            FormField(
                label = "Mix Description",
                value = description,
                onChange = { description = it },
                singleLine = false,
                minLines = 3
            )
            FormField(
                label = "Tracklist",
                value = tracklist,
                onChange = { tracklist = it },
                singleLine = false,
                minLines = 3
            )

            Spacer(Modifier.height(4.dp))
            Text(
                text = "Social Links (optional)",
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(4.dp))
            GuestDjRepository.SOCIAL_FIELDS.forEach { (key, label) ->
                FormField(
                    label = label,
                    value = socials[key].orEmpty(),
                    onChange = { v ->
                        socials = if (v.isBlank()) socials - key else socials + (key to v)
                    },
                    keyboardType = KeyboardType.Uri
                )
            }

            Spacer(Modifier.height(4.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { consentRules = !consentRules },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = consentRules,
                    onCheckedChange = { consentRules = it },
                    colors = CheckboxDefaults.colors(checkedColor = Color(0xFFFFC107))
                )
                Text(
                    text = "I accept the submission rules and agree that LUGA RADIO processes my data " +
                        "to review this submission. My email will not be published.",
                    color = Color.White,
                    fontSize = 12.sp
                )
            }
            val consentErr = fieldErrors["consent_rules"]
            if (!consentErr.isNullOrBlank()) {
                Text(
                    text = consentErr,
                    color = Color(0xFFFFCDD2),
                    fontSize = 11.sp,
                    modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { consentRights = !consentRights },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = consentRights,
                    onCheckedChange = { consentRights = it },
                    colors = CheckboxDefaults.colors(checkedColor = Color(0xFFFFC107))
                )
                Text(
                    text = "I confirm that I hold the rights and permissions for the recording, tracklist " +
                        "and images, and that LUGA RADIO may review them.",
                    color = Color.White,
                    fontSize = 12.sp
                )
            }
            val rightsErr = fieldErrors["consent_rights"]
            if (!rightsErr.isNullOrBlank()) {
                Text(
                    text = rightsErr,
                    color = Color(0xFFFFCDD2),
                    fontSize = 11.sp,
                    modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)
                )
            }

            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(onClick = { pickImage.launch("image/*") }) {
                    Text("Choose image", color = Color.White)
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    text = if (imageLabel.isBlank()) "Optional \u2022 JPG/PNG up to 3 MB" else imageLabel,
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = 12.sp
                )
            }

            Spacer(Modifier.height(12.dp))
            Button(
                onClick = { doSubmit() },
                enabled = !submitting,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFC107)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (submitting) "Sending\u2026" else "Submit your mix",
                    color = Color.Black
                )
            }

            val st = statusText
            if (!st.isNullOrBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = st,
                    color = if (statusOk) Color(0xFF7BD88F) else Color(0xFFFFCDD2),
                    fontSize = 12.sp
                )
            }

            TextButton(onClick = {
                val intent = android.content.Intent(
                    android.content.Intent.ACTION_VIEW,
                    android.net.Uri.parse("https://lradio.in/new/index.php?page=submit")
                )
                runCatching { context.startActivity(intent) }
            }) {
                Text("Open Guest DJ page on the site", color = Color(0xFFFFC107))
            }

            Spacer(Modifier.height(16.dp))

            // Fill the remaining height so the footer stays at the bottom of short pages.
            Spacer(Modifier.weight(1f))
            // Copyright strip at the bottom of the page (visible only when scrolled to the end).
            AppFooterBar()
        }
    }
}

@Composable
private fun FormField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    error: String? = null,
    singleLine: Boolean = true,
    minLines: Int = 1,
    readOnly: Boolean = false,
    keyboardType: KeyboardType = KeyboardType.Text
) {
    Column(modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
        OutlinedTextField(
            value = value,
            onValueChange = onChange,
            label = { Text(label) },
            singleLine = singleLine,
            minLines = minLines,
            readOnly = readOnly,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                cursorColor = Color.White,
                focusedLabelColor = Color(0xFFFFC107),
                unfocusedLabelColor = Color.White.copy(alpha = 0.7f),
                focusedBorderColor = Color(0xFFFFC107),
                unfocusedBorderColor = Color.White.copy(alpha = 0.5f)
            ),
            modifier = modifier.fillMaxWidth()
        )
        val e = error
        if (!e.isNullOrBlank()) {
            Text(
                text = e,
                color = Color(0xFFFFCDD2),
                fontSize = 11.sp,
                modifier = Modifier.padding(start = 4.dp, top = 2.dp)
            )
        }
    }
}

