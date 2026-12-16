package lradio.app.util

/**
 * Centralized config for secure endpoints / keys.
 * Keep here so the same key can be reused across forms (Registration, Forgot Password, etc.).
 */
object AppConfig {
    const val SECURE_KEY: String = "QaZwSxEdC1209"

    const val ADD_USER_SECURE_URL: String = "http://lradio.in/add_user_secure.php"
    const val FORGOT_PASSWORD_URL: String = "http://lradio.in/get_password_gmailapi.php"
}
