package lradio.app.auth

/**
 * User access levels - the same numeric values the site uses (log_base.txt column 3 / profile.php
 * "level" / the admin "Access level" select):
 *   0 = User, 1 = Admin, 2 = Pro, 3 = Resident DJ.
 */
object UserLevels {
    const val USER = 0
    const val ADMIN = 1
    const val PRO = 2
    const val RESIDENT_DJ = 3

    /** Role label, same wording as the site's account page ("Role: Admin / Pro / User"). */
    fun label(level: Int): String = when (level) {
        ADMIN -> "Admin"
        PRO -> "Pro"
        RESIDENT_DJ -> "Resident DJ"
        else -> "User"
    }

    /** Short suffix for the admin users list ("name  (admin)"). */
    fun adminSuffix(level: Int): String = when (level) {
        ADMIN -> " (admin)"
        PRO -> " (pro)"
        RESIDENT_DJ -> " (resident dj)"
        else -> ""
    }

    fun isAdmin(level: Int): Boolean = level == ADMIN

    fun isResidentDj(level: Int): Boolean = level == RESIDENT_DJ
}
