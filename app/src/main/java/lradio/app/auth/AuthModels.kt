package lradio.app.auth

data class UserAccount(
    val username: String,
    val password: String,
    val accountType: Int,
    val email: String,
    val registeredAtSec: Long?,
    val lastLoginRaw: String,
    val countryCode: String,

)

data class UserSession(
    val username: String,
    val accountType: Int,
    val email: String,
    val countryCode: String = "",
    val registeredAtSec: Long? = null,
)
