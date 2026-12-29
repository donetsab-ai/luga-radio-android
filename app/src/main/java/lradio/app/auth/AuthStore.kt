package lradio.app.auth

import android.content.Context

object AuthStore {
    private const val PREF = "lradio_auth"
    private const val PREF_USER_COUNTRIES = "lradio_user_countries"
    private const val KEY_USERNAME = "username"
    private const val KEY_TYPE = "type"
    private const val KEY_EMAIL = "email"
    private const val KEY_PASSWORD = "password"
    private const val KEY_AVATAR_TS = "avatar_ts"
    private const val KEY_COUNTRY = "country"
    private const val KEY_REGISTERED_AT = "registered_at"

    fun load(context: Context): UserSession? {
        val sp = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        val u = sp.getString(KEY_USERNAME, null) ?: return null
        val t = sp.getInt(KEY_TYPE, UserLevels.USER)
        val e = sp.getString(KEY_EMAIL, "") ?: ""
        val c = sp.getString(KEY_COUNTRY, "") ?: ""
        val reg = if (sp.contains(KEY_REGISTERED_AT)) sp.getLong(KEY_REGISTERED_AT, 0L) else null
        return UserSession(username = u, accountType = t, email = e, countryCode = c, registeredAtSec = reg?.takeIf { it > 0L })
    }

    fun save(context: Context, session: UserSession) {
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
            .putString(KEY_USERNAME, session.username)
            .putInt(KEY_TYPE, session.accountType)
            .putString(KEY_EMAIL, session.email)
            .putString(KEY_COUNTRY, session.countryCode)
            .putLong(KEY_REGISTERED_AT, session.registeredAtSec ?: 0L)
            .apply()
    }

    fun savePassword(context: Context, username: String, password: String) {
        val prefs = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_PASSWORD, password).apply()
        // username is stored too, but we keep it consistent
        prefs.edit().putString(KEY_USERNAME, username).apply()
    }

    fun getPassword(context: Context): String? {
        val prefs = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        return prefs.getString(KEY_PASSWORD, null)
    }

    fun setAvatarUpdatedAt(context: Context, tsMillis: Long = System.currentTimeMillis()) {
        val prefs = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        prefs.edit().putLong(KEY_AVATAR_TS, tsMillis).apply()
    }

    fun getAvatarUpdatedAt(context: Context): Long {
        val prefs = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        return prefs.getLong(KEY_AVATAR_TS, 0L)
    }



    fun clear(context: Context) {
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().clear().apply()
    }

    /**
     * Store per-username country codes (used e.g. in chat to show a small flag under avatar).
     */
    fun putUserCountry(context: Context, username: String, countryCode: String?) {
        val u = username.trim()
        if (u.isEmpty()) return
        val code = (countryCode ?: "").trim().uppercase()
        val sp = context.getSharedPreferences(PREF_USER_COUNTRIES, Context.MODE_PRIVATE)
        sp.edit().putString(u, code).apply()
    }

    fun getUserCountry(context: Context, username: String): String? {
        val u = username.trim()
        if (u.isEmpty()) return null
        val sp = context.getSharedPreferences(PREF_USER_COUNTRIES, Context.MODE_PRIVATE)
        val code = sp.getString(u, null)?.trim()
        return if (code.isNullOrEmpty()) null else code
    }

}
