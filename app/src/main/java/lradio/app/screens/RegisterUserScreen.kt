package lradio.app.screens

import lradio.app.util.COUNTRIES
import lradio.app.util.countryFlagEmoji
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MenuAnchorType

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.MediaStore
import android.util.Patterns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import kotlinx.coroutines.launch
import lradio.app.auth.RegisterRepository
import lradio.app.auth.AvatarUploadRepository
import lradio.app.ui.AppFooterBar
import lradio.app.ui.rememberScrollMemory
import lradio.app.ui.rememberRememberedScrollState
import java.io.File
import java.io.FileOutputStream

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RegisterUserScreen(
    initialUsername: String? = null,
    onBackToSignIn: (registeredUsername: String?) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val countries = remember { COUNTRIES }

    var username by remember { mutableStateOf(initialUsername.orEmpty()) }
    var password by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var countryExpanded by remember { mutableStateOf(false) }
    var countryCode by remember { mutableStateOf("CY") }


    var avatarBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var avatarJpgFile by remember { mutableStateOf<File?>(null) }

    // Internal temp output used by the system crop UI (if available)
    var cropTempOutputUri by remember { mutableStateOf<Uri?>(null) }

    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }


    fun setAvatarFromUri(uri: Uri, noteOnFallback: Boolean) {
        val bmp = decodeBitmap(context, uri)
        if (bmp == null) {
            Toast.makeText(context, "Failed to read image", Toast.LENGTH_SHORT).show()
            return
        }
        val square = centerCropSquare(bmp)
        val scaled = Bitmap.createScaledBitmap(square, 140, 140, true)
        avatarBitmap = scaled
        avatarJpgFile = writeJpgToCache(context, scaled)
        if (noteOnFallback) {
            Toast.makeText(context, "Crop UI not available: used center-crop", Toast.LENGTH_LONG).show()
        }
    }

    val cropLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result: ActivityResult ->
        val out = cropTempOutputUri
        cropTempOutputUri = null

        if (result.resultCode == android.app.Activity.RESULT_OK && out != null) {
            setAvatarFromUri(out, noteOnFallback = false)
        } else {
            // user cancelled crop
        }
    }

    fun launchCropIfPossible(inputUri: Uri) {
        val cropIntent = buildCropIntent(context, inputUri) ?: run {
            // No crop activity on this device, do best-effort fallback
            setAvatarFromUri(inputUri, noteOnFallback = true)
            return
        }

        val outUri = try {
            val outFile = createTempCropFile(context)
            FileProvider.getUriForFile(
            context,
            context.packageName + ".fileprovider",
            outFile
            )
        } catch (t: Throwable) {
            setAvatarFromUri(inputUri, noteOnFallback = true)
            return
        }
        cropTempOutputUri = outUri

        cropIntent.putExtra(MediaStore.EXTRA_OUTPUT, outUri)
        cropIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        cropIntent.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION)

        // Grant permissions to all crop activities
        val resInfoList = context.packageManager.queryIntentActivities(cropIntent, 0)
        for (ri in resInfoList) {
            val pkg = ri.activityInfo.packageName
            context.grantUriPermission(pkg, inputUri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            context.grantUriPermission(pkg, outUri, Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        try {
            cropLauncher.launch(cropIntent)
        } catch (t: Throwable) {
            // Some devices/providers can crash on CROP intent; fallback to center-crop.
            setAvatarFromUri(inputUri, noteOnFallback = true)
        }
    }

    val pickLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri: Uri? ->
        if (uri != null) {
            launchCropIfPossible(uri)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberRememberedScrollState(rememberScrollMemory("page.registeruser")))
            .padding(start = 16.dp, end = 16.dp, top = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Register User",
            style = MaterialTheme.typography.headlineSmall
        )

        // Avatar picker
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(Color(0x22000000))
                    .clickable { pickLauncher.launch("image/*") },
                contentAlignment = Alignment.Center
            ) {
                val bmp = avatarBitmap
                if (bmp != null) {
                    Image(bitmap = bmp.asImageBitmap(), contentDescription = "Avatar")
                } else {
                    Text(text = "+", style = MaterialTheme.typography.headlineSmall)
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(text = "Avatar (square crop)")
                Text(
                    text = if (avatarBitmap == null) "Tap to choose" else "140x140 jpg ready",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        OutlinedTextField(
            value = username,
            onValueChange = { username = it },
            label = { Text("Username") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("Password") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            visualTransformation = PasswordVisualTransformation()
        )

        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            label = { Text("E-mail") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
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
            Text(text = error!!, color = MaterialTheme.colorScheme.error)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(
                onClick = { onBackToSignIn(null) },
                enabled = !loading
            ) {
                Text("Back")
            }

            Button(
                onClick = {
                    scope.launch {
                        error = null

                        val trimmedUser = username.trim()
                        val trimmedPass = password.trim()
                        val trimmedEmail = email.trim()

                        // Validation
                        if (!isAlphaNumLetters(trimmedUser)) {
                            error = "Username: only letters and digits"
                            return@launch
                        }
                        if (!isAlphaNumLetters(trimmedPass)) {
                            error = "Password: only letters and digits"
                            return@launch
                        }
                        if (!Patterns.EMAIL_ADDRESS.matcher(trimmedEmail).matches()) {
                            error = "E-mail is not valid"
                            return@launch
                        }

                        
                        
                        loading = true
                        try {
                            val res = RegisterRepository.registerNewUser(
                                username = trimmedUser,
                                password = trimmedPass,
                                email = trimmedEmail,
                                countryCode = countryCode,
                            )

                            if (res.ok) {
                                // Upload avatar (optional) after successful registration
                                val file = avatarJpgFile
                                if (file != null) {
                                    val up = AvatarUploadRepository.uploadAvatar(
                                        user = trimmedUser,
                                        avatarJpg = file
                                    )
                                    if (!up.ok) {
                                        Toast.makeText(context, "Avatar upload failed", Toast.LENGTH_LONG).show()
                                        // Keep user on this screen with filled fields
                                        error = up.error ?: "Avatar upload failed"
                                        return@launch
                                    }
                                }

                                Toast.makeText(context, "New user Registered", Toast.LENGTH_LONG).show()
                                onBackToSignIn(trimmedUser)
                            } else {
                                val msg = res.message
                                    ?: when (res.code) {
                                        "user_exists" -> "User with this username already exists"
                                        "email_exists" -> "User with this email already exists"
                                        else -> "Registration failed"
                                    }

                                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()

                                // Keep all fields as-is (do nothing)
                                error = msg
                            }
                        } finally {
                            loading = false
                        }
                    }
                },
                enabled = !loading,
                modifier = Modifier.weight(1f)
            ) {
                if (loading) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.size(8.dp))
                }
                Text("Register")
            }
        }


        Spacer(Modifier.height(6.dp))

        // Avatar info (optional)
        if (avatarJpgFile != null) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Avatar file prepared: ${avatarJpgFile!!.name}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Fill the remaining height so the footer stays at the bottom of short pages.
        Spacer(Modifier.weight(1f))
        // Copyright strip at the bottom of the page.
        AppFooterBar()
    }
}

private fun isAlphaNumLetters(s: String): Boolean {
    if (s.isBlank()) return false
    // letters (any language) + digits only
    return Regex("^[\\p{L}0-9]+$").matches(s)
}

private fun decodeBitmap(context: Context, uri: Uri): Bitmap? {
    return try {
        // Decode with sampling to avoid OOM on very large photos.
        val cr = context.contentResolver

        // 1) Bounds
        val optsBounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        cr.openInputStream(uri)?.use { input ->
            BitmapFactory.decodeStream(input, null, optsBounds)
        }

        val (w, h) = optsBounds.outWidth to optsBounds.outHeight
        if (w <= 0 || h <= 0) return null

        // 2) Choose sample size so that max side ~ 1024px (enough for 140x140 output)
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

private fun writeJpgToCache(context: Context, bmp: Bitmap): File {
    val outFile = File(context.cacheDir, "avatar_140.jpg")
    FileOutputStream(outFile).use { fos ->
        bmp.compress(Bitmap.CompressFormat.JPEG, 95, fos)
    }
    return outFile
}

private fun createTempCropFile(context: Context): File {
    val dir = File(context.cacheDir, "crop")
    if (!dir.exists()) dir.mkdirs()
    return File(dir, "avatar_crop_tmp.jpg")
}

/**
 * Builds the standard Android crop intent (com.android.camera.action.CROP).
 * NOTE: not all devices ship a crop activity. If unavailable, returns null.
 */
private fun buildCropIntent(context: Context, inputUri: Uri): Intent? {
    val intent = Intent("com.android.camera.action.CROP")
    intent.setDataAndType(inputUri, "image/*")
    intent.putExtra("crop", "true")
    intent.putExtra("aspectX", 1)
    intent.putExtra("aspectY", 1)
    intent.putExtra("scale", true)
    intent.putExtra("outputX", 140)
    intent.putExtra("outputY", 140)
    intent.putExtra("return-data", false)
    intent.putExtra("outputFormat", Bitmap.CompressFormat.JPEG.toString())

    val activities = context.packageManager.queryIntentActivities(intent, 0)
    return if (activities.isNullOrEmpty()) null else intent
}
