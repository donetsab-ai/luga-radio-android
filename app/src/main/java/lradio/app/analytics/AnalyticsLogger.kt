package lradio.app.analytics

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import lradio.app.BuildConfig
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

/**
 * Minimal analytics logger (file-based backend on lradio.in).
 *
 * Sends:
 * - app_open
 * - session_start
 * - session_end (with duration)
 *
 * Also can "link" install_id with user_id after login.
 */
class AnalyticsLogger private constructor(private val context: Context) {

    companion object {
        @SuppressLint("StaticFieldLeak")
        @Volatile private var instance: AnalyticsLogger? = null

        fun get(context: Context): AnalyticsLogger {
            return instance ?: synchronized(this) {
                instance ?: AnalyticsLogger(context.applicationContext).also { instance = it }
            }
        }
    }

        private val TAG = "Analytics"

// IMPORTANT: keep in sync with server-side API key
    private val apiKey = "QaZwSxEdC1209"

    private val ingestUrl = "http://lradio.in/api/ingest.php?api_key=${apiKey}"
    private val linkUrl = "http://lradio.in/api/link.php?api_key=${apiKey}"

    private val prefs = context.getSharedPreferences("lradio_analytics", Context.MODE_PRIVATE)

    private var sessionId: String? = null
    private var sessionStartMs: Long = 0L

    fun installId(): String {
        val key = "install_id"
        val existing = prefs.getString(key, null)
        if (!existing.isNullOrBlank()) return existing
        val created = UUID.randomUUID().toString()
        prefs.edit().putString(key, created).apply()
        return created
    }

    /** Call when app goes to foreground (e.g. ON_START). */
    suspend fun onForeground(userId: String?) {
        val nowSec = System.currentTimeMillis() / 1000
        val sid = UUID.randomUUID().toString()
        sessionId = sid
        sessionStartMs = System.currentTimeMillis()

        val events = JSONArray()
        events.put(JSONObject().apply {
            put("name", "app_open")
            put("ts", nowSec)
        })
        events.put(JSONObject().apply {
            put("name", "session_start")
            put("ts", nowSec)
            put("session_id", sid)
        })

        sendBatch(events = events, userId = userId)
    }

    /** Call when app goes to background (e.g. ON_STOP). */
    suspend fun onBackground(userId: String?) {
        val sid = sessionId ?: return
        val durSec = ((System.currentTimeMillis() - sessionStartMs) / 1000).toInt().coerceAtLeast(0)
        val nowSec = System.currentTimeMillis() / 1000

        val events = JSONArray()
        events.put(JSONObject().apply {
            put("name", "session_end")
            put("ts", nowSec)
            put("session_id", sid)
            put("duration", durSec)
        })

        // reset locally even if request fails
        sessionId = null
        sessionStartMs = 0L

        sendBatch(events = events, userId = userId)
    }

    /** Call after successful login to link anonymous install_id -> user_id. */
    suspend fun linkUserIfNeeded(userId: String) {
        val last = prefs.getString("last_linked_user", "") ?: ""
        if (last == userId) return

        val payload = JSONObject().apply {
            put("install_id", installId())
            put("user_id", userId)
        }

        val ok = postJson(url = linkUrl, json = payload)
        if (ok) {
            prefs.edit().putString("last_linked_user", userId).apply()
        }
    }

    private suspend fun sendBatch(events: JSONArray, userId: String?) {
        val payload = JSONObject().apply {
            put("install_id", installId())
            put("user_id", (userId ?: "").trim())
            put("app_version", BuildConfig.VERSION_NAME)
            put("os", Build.VERSION.RELEASE ?: "")
            put("device", "${Build.MANUFACTURER} ${Build.MODEL}".trim())
            put("events", events)
        }

        postJson(url = ingestUrl, json = payload)
    }

    private suspend fun postJson(url: String, json: JSONObject): Boolean {
                Log.d(TAG, "Analytics POST to $url (apiKeyLen=${apiKey.length})")

        return withContext(Dispatchers.IO) {
            var conn: HttpURLConnection? = null
            try {
                conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 8000
                    readTimeout = 12000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    setRequestProperty("X-API-KEY", apiKey)
                setRequestProperty("x-api-key", apiKey)
                }

                OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { w ->
                    w.write(json.toString())
                }

                val code = conn.responseCode
                val ok = code in 200..299
                if (!ok) {
                    // best-effort read error body
                    val errBody: String? = try {
                        conn.errorStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                    } catch (_: Throwable) {
                        null
                    }
                    Log.w(TAG, "POST $url failed: HTTP $code body=$errBody")
                } else {
                    Log.d(TAG, "POST $url ok: HTTP $code")
                }
                ok
            } catch (t: Throwable) {
                Log.w(TAG, "POST $url error: ${t.message}", t)
                false
            } finally {
                try { conn?.disconnect() } catch (_: Throwable) {}
            }
        }
    }
}