package lradio.app.auth

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.DataOutputStream
import java.io.File
import java.io.FileInputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

data class UploadAvatarResult(
    val ok: Boolean,
    val error: String? = null,
)

object AvatarUploadRepository {
    // Use HTTP as requested
    private const val UPLOAD_URL = "http://lradio.in/api/upload_avatar.php"

    suspend fun uploadAvatar(user: String, avatarJpg: File): UploadAvatarResult = withContext(Dispatchers.IO) {
        if (!avatarJpg.exists() || avatarJpg.length() <= 0L) {
            return@withContext UploadAvatarResult(ok = false, error = "file_missing")
        }

        val boundary = "----LRadioBoundary${UUID.randomUUID()}"
        val lineEnd = "\r\n"
        val twoHyphens = "--"

        val url = URL(UPLOAD_URL)
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doInput = true
            doOutput = true
            useCaches = false
            setRequestProperty("Connection", "Keep-Alive")
            setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
            connectTimeout = 15000
            readTimeout = 20000
        }

        try {
            DataOutputStream(conn.outputStream).use { out ->
                // field: user
                out.writeBytes(twoHyphens + boundary + lineEnd)
                out.writeBytes("Content-Disposition: form-data; name=\"user\"$lineEnd")
                out.writeBytes(lineEnd)
                out.writeBytes(user)
                out.writeBytes(lineEnd)

                // field: avatar (file)
                out.writeBytes(twoHyphens + boundary + lineEnd)
                out.writeBytes("Content-Disposition: form-data; name=\"avatar\"; filename=\"$user.jpg\"$lineEnd")
                out.writeBytes("Content-Type: image/jpeg$lineEnd")
                out.writeBytes(lineEnd)

                FileInputStream(avatarJpg).use { fis ->
                    val buffer = ByteArray(8 * 1024)
                    while (true) {
                        val count = fis.read(buffer)
                        if (count == -1) break
                        out.write(buffer, 0, count)
                    }
                }
                out.writeBytes(lineEnd)

                out.writeBytes(twoHyphens + boundary + twoHyphens + lineEnd)
                out.flush()
            }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()

            // Expect JSON; be tolerant.
            return@withContext try {
                val json = JSONObject(body)
                val ok = when {
                    json.has("ok") -> json.optBoolean("ok", code in 200..299)
                    json.has("success") -> json.optBoolean("success", code in 200..299)
                    else -> code in 200..299
                }
                // org.json's optString defaultValue is non-null; treat blank as "no error"
                val err = json.optString("error").takeIf { it.isNotBlank() }
                    ?: json.optString("message").takeIf { it.isNotBlank() }
                UploadAvatarResult(ok = ok, error = if (ok) null else (err ?: "upload_failed"))
            } catch (_: Exception) {
                UploadAvatarResult(ok = code in 200..299, error = if (code in 200..299) null else "upload_failed")
            }
        } catch (e: Exception) {
            UploadAvatarResult(ok = false, error = e.javaClass.simpleName)
        } finally {
            conn.disconnect()
        }
    }
}
