package lradio.app.auth

/**
 * User access levels - the same three numeric values the site uses (log_base.txt column 3 /
 * profile.php "level" / the admin "Access level" select): 0 = User, 1 = Admin, 2 = Pro.
 *
 * "Resident DJ" is the same role as "Pro" (level 2) - there is no extra level; [RESIDENT_DJ] is
 * only an alias for [PRO] and the label used in the app.
 */
object UserLevels {
    const val USER = 0
    const val ADMIN = 1
    /** Level 2: "Pro" on the site, "Resident DJ" is the same role. */
    const val PRO = 2
    /** Alias: Resident DJ == Pro (one level, no extra value). */
    const val RESIDENT_DJ = PRO

    /** Role label ("Role: User / Admin / Resident DJ"). */
    fun label(level: Int): String = when (level) {
        ADMIN -> "Admin"
        RESIDENT_DJ -> "Resident DJ"
        else -> "User"
    }

    /** Short suffix for the admin users list ("name  (admin)"). */
    fun adminSuffix(level: Int): String = when (level) {
        ADMIN -> " (admin)"
        RESIDENT_DJ -> " (resident dj)"
        else -> ""
    }

    fun isAdmin(level: Int): Boolean = level == ADMIN

    fun isResidentDj(level: Int): Boolean = level == RESIDENT_DJ

    /** The main admin can use the Resident DJ panel too (site: resident_tools.php level 1 or 2). */
    fun canUseResidentPanel(level: Int): Boolean = level == ADMIN || level == RESIDENT_DJ
}
