package lradio.app.auth

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

object AuthRepository {
    /**
     * Account metadata from the site DB. [accountType] is the access level
     * (0 = User, 1 = Admin, 2 = Pro, 3 = Resident DJ - see [UserLevels]); it is refreshed with the
     * rest of the meta so a level changed by an admin on the site shows up without re-login.
     */
    data class UserMeta(
        val email: String,
        val countryCode: String,
        val registeredAtSec: Long?,
        val accountType: Int = UserLevels.USER
    )

    private const val BASE_URL_HTTP = "http://lradio.in/data/log_base.txt"
    private const val BASE_URL_HTTPS = "https://lradio.in/data/log_base.txt"

    // Optional server endpoint to update last-login time.
    // If you provide one later, we will call it after successful auth.
    // Example: http://lradio.in/api/update_last_login.php?user={user}&ts={unixSec}
    private const val LAST_LOGIN_UPDATE_URL = "http://lradio.in/update_last_login.php?user={user}&ts={ts}"

    
    suspend fun updateLastLogin(username: String) = withContext(Dispatchers.IO) {
        notifyLastLogin(username)
    }

suspend fun authenticate(username: String, password: String): UserSession? = withContext(Dispatchers.IO) {
        val text = downloadText() ?: return@withContext null
        val user = parse(text).firstOrNull { it.username == username && it.password == password } ?: return@withContext null

        // Best-effort notify server about last login (requires an API endpoint).
        notifyLastLogin(user.username)

        UserSession(username = user.username, accountType = user.accountType, email = user.email, countryCode = user.countryCode, registeredAtSec = user.registeredAtSec)
    }

    
    suspend fun fetchUserMeta(username: String): UserMeta? = withContext(Dispatchers.IO) {
        val text = downloadText() ?: return@withContext null
        val acc = parse(text).firstOrNull { it.username == username } ?: return@withContext null
        UserMeta(
            email = acc.email,
            countryCode = acc.countryCode,
            registeredAtSec = acc.registeredAtSec,
            accountType = acc.accountType
        )
    }


    /**
     * Fetch country codes for a set of usernames from the same server DB used for auth (log_base.txt).
     * Returns only entries with a non-empty country code.
     */
    suspend fun fetchUserCountries(usernames: Set<String>): Map<String, String> = withContext(Dispatchers.IO) {
        if (usernames.isEmpty()) return@withContext emptyMap()
        val text = downloadText() ?: return@withContext emptyMap()
        val set = usernames.map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        if (set.isEmpty()) return@withContext emptyMap()
        parse(text)
            .asSequence()
            .filter { set.contains(it.username) }
            .mapNotNull { acc ->
                val code = acc.countryCode.trim()
                if (code.isEmpty()) null else acc.username to code
            }
            .toMap()
    }

private fun downloadText(): String? {
        fun fetch(urlString: String): String? = try {
            val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8000
                readTimeout = 8000
                requestMethod = "GET"
                setRequestProperty("Accept", "text/plain")
            }
            if (conn.responseCode != 200) null else conn.inputStream.use { it.bufferedReader().readText() }
        } catch (_: Exception) {
            null
        }

        // Prefer HTTPS, fallback to HTTP (some hosts work better over HTTP)
        return fetch(BASE_URL_HTTPS) ?: fetch(BASE_URL_HTTP)
    }

    private fun parse(text: String): List<UserAccount> {
        return text.lineSequence()
            .map { it.trim() }
            .filter { it.isNotBlank() && !it.startsWith("#") }
            .mapNotNull { line ->
                val cols = line.split('|')
                val name = cols.getOrNull(0)?.trim().orEmpty()
                val pass = cols.getOrNull(1)?.trim().orEmpty()
                val type = cols.getOrNull(2)?.trim()?.toIntOrNull() ?: UserLevels.USER
                val email = cols.getOrNull(3)?.trim().orEmpty()
                // log_base.txt columns can be inconsistent; spec says:
                // 5th column = registration unix seconds, 7th column = country ISO2.
                // Some rows may have empty columns; fall back by detecting plausible values.
                val regRaw = cols.getOrNull(4)?.trim().orEmpty()
                fun normalizeUnixSec(v: Long): Long? = when {
                    // seconds between 2000-01-01 and 2100-01-01
                    v in 946684800L..4102444800L -> v
                    // milliseconds between 2000-01-01 and 2100-01-01
                    v in 946684800000L..4102444800000L -> v / 1000L
                    else -> null
                }

                val reg = regRaw.toLongOrNull()?.let { normalizeUnixSec(it) }
                    ?: cols.asSequence()
                        .map { it.trim() }
                        .mapNotNull { it.toLongOrNull() }
                        .mapNotNull { normalizeUnixSec(it) }
                        .firstOrNull()


                val last = cols.getOrNull(5)?.trim().orEmpty()

                val countryRaw = cols.getOrNull(6)?.trim().orEmpty()
                val country = if (countryRaw.matches(Regex("^[A-Za-z]{2}$"))) countryRaw.uppercase()
                else cols.asSequence()
                    .map { it.trim() }
                    .firstOrNull { it.matches(Regex("^[A-Za-z]{2}$")) }
                    ?.uppercase()
                    .orEmpty()
                if (name.isBlank() || pass.isBlank()) null
                else UserAccount(
                    username = name,
                    password = pass,
                    accountType = type,
                    email = email,
                    registeredAtSec = reg,
                    lastLoginRaw = last,
                    countryCode = country
                )
            }
            .toList()
    }

    private fun notifyLastLogin(username: String) {
        if (LAST_LOGIN_UPDATE_URL.isBlank()) return
        try {
            val ts = (System.currentTimeMillis() / 1000L).toString()
            val safeUser = username.replace(" ", "%20")
            val url = LAST_LOGIN_UPDATE_URL
                .replace("{user}", safeUser)
                .replace("{unixSec}", ts)
                .replace("{ts}", ts)

            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 6000
                readTimeout = 6000
                requestMethod = "GET"
            }
            conn.inputStream.use { /* fire and forget */ }
        } catch (_: Exception) {
            // ignore
        }
    }
}
