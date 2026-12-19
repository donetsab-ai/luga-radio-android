package lradio.app.screens

import lradio.app.util.Country
import lradio.app.util.countryFlagEmoji

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.MediaStore
import android.util.Patterns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MenuAnchorType
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import coil.request.ImageRequest
import kotlinx.coroutines.launch
import lradio.app.auth.AuthStore
import lradio.app.auth.AvatarUploadRepository
import lradio.app.auth.EditUserDataRepository
import lradio.app.auth.UserSession
import lradio.app.ui.AppFooterBar
import lradio.app.ui.rememberScrollMemory
import lradio.app.ui.rememberRememberedScrollState
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditUserScreen(
    session: UserSession,
    onDone: (UserSession) -> Unit,
    onCancel: () -> Unit,
    onSignedOut: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val username = session.username
    val storedPassword = remember { AuthStore.getPassword(context).orEmpty() }
    var password by remember { mutableStateOf(storedPassword) }
    val originalPassword = storedPassword
    var email by remember { mutableStateOf(session.email) }

    // Country state (ISO 3166-1 alpha-2), stored locally and sent to server on save
    val countries = remember { buildCountryList() }
    val defaultCountry = remember {
        val loc = Locale.getDefault().country
        if (loc.isNullOrBlank()) "US" else loc.uppercase(Locale.ROOT)
    }
    var countryCode by remember { mutableStateOf(session.countryCode.ifBlank { defaultCountry }) }
    var countryExpanded by remember { mutableStateOf(false) }

    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    var showDeleteConfirm by remember { mutableStateOf(false) }

    // Avatar state
    var avatarJpgFile by remember { mutableStateOf<File?>(null) } // prepared 140x140 jpg
    var avatarPreviewUri by remember { mutableStateOf<Uri?>(null) }
    var cropTempOutputUri by remember { mutableStateOf<Uri?>(null) }


    val cropLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        val out = cropTempOutputUri
        if (res.resultCode == android.app.Activity.RESULT_OK && out != null) {
            // Some croppers write to outUri, others return data; we rely on outUri.
            val prepared = prepareAvatarJpgFromUri(context, out)
            if (prepared != null) {
                avatarJpgFile = prepared.first
                avatarPreviewUri = prepared.second
            } else {
                Toast.makeText(context, "Avatar crop failed", Toast.LENGTH_LONG).show()
            }
        } else {
            // User cancelled -> do nothing
        }
    }

    fun setAvatarFromUri(inputUri: Uri, noteOnFallback: Boolean) {
        val prepared = prepareAvatarJpgFromUri(context, inputUri)
        if (prepared != null) {
            avatarJpgFile = prepared.first
            avatarPreviewUri = prepared.second
            if (noteOnFallback) Toast.makeText(context, "Crop not available, used center crop", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(context, "Avatar selection failed", Toast.LENGTH_LONG).show()
        }
    }

    fun doLaunchCrop(inputUri: Uri) {
        val outUri = try {
            val outFile = createTempCropFile(context)
            FileProvider.getUriForFile(context, context.packageName + ".fileprovider", outFile)
        } catch (t: Throwable) {
            setAvatarFromUri(inputUri, noteOnFallback = true)
            return
        }
        cropTempOutputUri = outUri

        val intent = buildCropIntent(inputUri, outUri)
        if (intent == null) {
            setAvatarFromUri(inputUri, noteOnFallback = true)
            return
        }

        try {
            cropLauncher.launch(intent)
        } catch (_: Throwable) {
            setAvatarFromUri(inputUri, noteOnFallback = true)
        }
    }

    val pickImageLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            doLaunchCrop(uri)
        }
    }

    fun onPickAvatar() {
        pickImageLauncher.launch("image/*")
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberRememberedScrollState(rememberScrollMemory("page.edituser")))
            .padding(start = 16.dp, end = 16.dp, top = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {        Spacer(Modifier.height(12.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val previewModel: Any = when {
                avatarPreviewUri != null -> avatarPreviewUri!!
                else -> {
                    val v = AuthStore.getAvatarUpdatedAt(context)
                    val url = "http://lradio.in/img/users/" + session.username.replace(" ", "%20") + ".jpg?v=" + v
                    ImageRequest.Builder(context).data(url).crossfade(true).build()
                }
            }

            AsyncImage(
                model = previewModel,
                contentDescription = "avatar",
                modifier = Modifier.size(90.dp)
            )

            Button(onClick = { onPickAvatar() }, enabled = !loading) {
                Text("Change avatar")
            }
        }

        Spacer(Modifier.height(12.dp))

        OutlinedTextField(
            value = username,
            onValueChange = { },
            label = { Text("Username") },
            singleLine = true,
            enabled = false,
            readOnly = true,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(10.dp))

        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("Password") },
            singleLine = true,
            enabled = !loading,
            
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(10.dp))

        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            label = { Text("E-mail") },
            singleLine = true,
            enabled = !loading,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            modifier = Modifier.fillMaxWidth()
        )


Spacer(Modifier.height(10.dp))

ExposedDropdownMenuBox(
    expanded = countryExpanded,
    onExpandedChange = { if (!loading) countryExpanded = !countryExpanded },
) {
    val selectedName = countries.firstOrNull { it.code == countryCode }?.name ?: countryCode
    OutlinedTextField(
        value = countryFlagEmoji(countryCode) + "  " + selectedName,
        onValueChange = {},
        readOnly = true,
        enabled = !loading,
        label = { Text("Country") },
        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = countryExpanded) },
		modifier = Modifier
			.menuAnchor(type = MenuAnchorType.PrimaryNotEditable, enabled = !loading)
            .fillMaxWidth()
    )

    ExposedDropdownMenu(
        expanded = countryExpanded,
        onDismissRequest = { countryExpanded = false },
    ) {
        countries.forEach { c ->
            DropdownMenuItem(
                text = { Text(countryFlagEmoji(c.code) + "  " + c.name) },
                onClick = {
                    countryCode = c.code
                    countryExpanded = false
                }
            )
        }
    }
}

        if (error != null) {
            Spacer(Modifier.height(10.dp))
            Text(error!!, color = MaterialTheme.colorScheme.error)
        }

        Spacer(Modifier.height(14.dp))

        // Save + Cancel — right under user data, in one line
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = {
                    scope.launch {
                        error = null

                        val newUser = username.trim()
                        val newPass = password.trim()
                        val newEmail = email.trim()

                        if (newPass.isBlank() || !isAlphaNumLetters(newPass)) {
                            error = "Password: only letters and digits"
                            return@launch
                        }

                        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(newEmail).matches()) {
                            error = "E-mail is not valid"
                            return@launch
                        }

                        val avatarChanged = avatarJpgFile != null
                        val passwordChanged = newPass != originalPassword
                        val emailChanged = newEmail != session.email
                        val countryChanged = countryCode != session.countryCode

                        // If user only changed avatar, no need to call edit_userdata.php
                        if (!passwordChanged && !emailChanged && !countryChanged && avatarChanged) {
                            loading = true
                            try {
                                val up = AvatarUploadRepository.uploadAvatar(user = newUser, avatarJpg = avatarJpgFile!!)
                                if (!up.ok) {
                                    Toast.makeText(context, "Avatar upload failed", Toast.LENGTH_LONG).show()
                                    error = up.error ?: "Avatar upload failed"
                                    return@launch
                                }
                                // keep session unchanged, but refresh stored password anyway
                                AuthStore.savePassword(context, newUser, originalPassword)
                                AuthStore.setAvatarUpdatedAt(context)
                                Toast.makeText(context, "User updated", Toast.LENGTH_LONG).show()
                                onDone(session)
                            } finally {
                                loading = false
                            }
                            return@launch
                        }

                        loading = true
                        try {
                            val res = EditUserDataRepository.editUser(
                                username = newUser,
                                newPassword = newPass,
                                newEmail = newEmail,
                                newCountryCode = countryCode
                            )

                            if (!res.ok) {
                                Toast.makeText(context, res.error ?: "Edit failed", Toast.LENGTH_LONG).show()
                                error = res.error ?: "Edit failed"
                                return@launch
                            }

                            avatarJpgFile?.let { file ->
                                val up = AvatarUploadRepository.uploadAvatar(
                                    user = newUser,
                                    avatarJpg = file
                                )
                                if (!up.ok) {
                                    Toast.makeText(context, "Avatar upload failed", Toast.LENGTH_LONG).show()
                                    error = up.error ?: "Avatar upload failed"
                                    return@launch
                                }
                            }

                            val newSession = UserSession(
                                username = newUser,
                                accountType = session.accountType,
                                email = newEmail,
                                countryCode = countryCode,
                                registeredAtSec = session.registeredAtSec,
                            )
                            AuthStore.save(context, newSession)
                            AuthStore.savePassword(context, newUser, if (passwordChanged) newPass else originalPassword)
                            Toast.makeText(context, "User updated", Toast.LENGTH_LONG).show()
                            onDone(newSession)
                        } finally {
                            loading = false
                        }
                    }
                },
                enabled = !loading,
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
            ,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = androidx.compose.ui.graphics.Color.White
                )
            ) {
                if (loading) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp))
                } else {
                    Text("Save Changes")
                }
            }

            Button(
                onClick = { onCancel() },
                enabled = !loading,
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = androidx.compose.ui.graphics.Color.White
                )
            ) {
                Text("Cancel")
            }
        }

        Spacer(Modifier.height(12.dp))

        // Delete user (with confirmation) — smaller + darker, left-aligned (half width)
        Row(modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = { showDeleteConfirm = true },
                enabled = !loading,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                modifier = Modifier
                    .fillMaxWidth(0.5f)
                    .height(40.dp)
            ) {
                Text("Delete user")
            }
        }

        Spacer(Modifier.height(6.dp))

if (showDeleteConfirm) {
            AlertDialog(
                onDismissRequest = { showDeleteConfirm = false },
                title = { Text("User will be deleted") },
                text = { Text("Are you shure?") },
                confirmButton = {
                    TextButton(
                        onClick = {
                            showDeleteConfirm = false
                            scope.launch {
                                loading = true
                                error = null
                                try {
                                    val res = EditUserDataRepository.deleteUser(username = username.trim())
                                    if (!res.ok) {
                                        Toast.makeText(context, res.error ?: "Delete failed", Toast.LENGTH_LONG).show()
                                        error = res.error ?: "Delete failed"
                                        return@launch
                                    }
                                    Toast.makeText(context, "User deleted", Toast.LENGTH_LONG).show()
                                    // After delete: force sign out to avoid stale session
                                    AuthStore.clear(context)
                                    onSignedOut()
                                } finally {
                                    loading = false
                                }
                            }
                        }
                    ) { Text("Delete") }
                },
                dismissButton = {
                    TextButton(onClick = { showDeleteConfirm = false }) {
                        Text("Cancel")
                    }
                }
            )
        }

        // Fill the remaining height so the footer stays at the bottom of short pages.
        Spacer(Modifier.weight(1f))
        // Copyright strip at the bottom of the page.
        AppFooterBar()
    }
}

/** Validation: only letters and digits (no special symbols). */
private fun isAlphaNumLetters(s: String): Boolean {
    if (s.isBlank()) return false
    return s.all { it.isLetterOrDigit() }
}

private fun createTempCropFile(context: Context): File {
    val dir = File(context.cacheDir, "crop").apply { mkdirs() }
    return File.createTempFile("crop_", ".jpg", dir)
}

private fun buildCropIntent(inputUri: Uri, outputUri: Uri): Intent? {
    // Standard Android crop intent (may not be supported on all devices)
    return Intent("com.android.camera.action.CROP").apply {
        setDataAndType(inputUri, "image/*")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        putExtra("crop", "true")
        putExtra("aspectX", 1)
        putExtra("aspectY", 1)
        putExtra("outputX", 140)
        putExtra("outputY", 140)
        putExtra("scale", true)
        putExtra("return-data", false)
        putExtra(MediaStore.EXTRA_OUTPUT, outputUri)
        putExtra("outputFormat", Bitmap.CompressFormat.JPEG.toString())
    }
}

private fun prepareAvatarJpgFromUri(context: Context, uri: Uri): Pair<File, Uri>? {
    val bmp = decodeBitmap(context, uri) ?: return null
    val square = centerCropSquare(bmp)
    val scaled = Bitmap.createScaledBitmap(square, 140, 140, true)

    val out = File(context.cacheDir, "avatar_140.jpg")
    FileOutputStream(out).use { fos ->
        scaled.compress(Bitmap.CompressFormat.JPEG, 92, fos)
    }
    return out to Uri.fromFile(out)
}

private fun decodeBitmap(context: Context, uri: Uri): Bitmap? {
    return try {
        val cr = context.contentResolver

        // 1) Bounds
        val optsBounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        cr.openInputStream(uri)?.use { input ->
            BitmapFactory.decodeStream(input, null, optsBounds)
        }

        val w = optsBounds.outWidth
        val h = optsBounds.outHeight
        if (w <= 0 || h <= 0) return null

        // 2) Sampling: keep max side about 1024px
        val maxSide = 1024
        var sample = 1
        var tmpW = w
        var tmpH = h
        while (tmpW / 2 >= maxSide || tmpH / 2 >= maxSide) {
            sample *= 2
            tmpW /= 2
            tmpH /= 2
        }

        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        cr.openInputStream(uri)?.use { input ->
            BitmapFactory.decodeStream(input, null, opts)
        }
    } catch (_: Throwable) {
        null
    }
}

private fun centerCropSquare(src: Bitmap): Bitmap {
    val size = minOf(src.width, src.height)
    val x = (src.width - size) / 2
    val y = (src.height - size) / 2
    return Bitmap.createBitmap(src, x, y, size, size)
}

data class CountryOption(
    val code: String,
    val name: String,
)

private fun buildCountryList(): List<CountryOption> {
    // ISO 3166-1 alpha-2 codes
    return Locale.getISOCountries()
        .asSequence()
        .mapNotNull { code ->
            try {
                // `Locale(String, String)` is deprecated in API 37 (Android 17); the builder is API 21+.
                val name = Locale.Builder().setRegion(code).build().getDisplayCountry(Locale.ENGLISH).trim()
                if (name.isBlank()) null else CountryOption(code = code.uppercase(Locale.ROOT), name = name)
            } catch (_: Exception) {
                null
            }
        }
        .distinctBy { it.code }
        .sortedBy { it.name }
        .toList()
}

/**
 * Convert ISO 3166-1 alpha-2 country code to a flag emoji.
 * Example: "CY" -> 🇨🇾
 */
private fun countryFlagEmoji(countryCode: String): String {
    val code = countryCode.trim().uppercase(Locale.ROOT)
    if (code.length != 2) return ""
    val first = code[0]
    val second = code[1]
    if (first !in 'A'..'Z' || second !in 'A'..'Z') return ""
    val base = 0x1F1E6
    val a = 'A'.code
    return String(
        intArrayOf(base + (first.code - a), base + (second.code - a)),
        0,
        2
    )
}
