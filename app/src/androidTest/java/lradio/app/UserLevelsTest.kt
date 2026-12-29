package lradio.app

import androidx.test.ext.junit.runners.AndroidJUnit4
import lradio.app.auth.UserLevels
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Access levels must stay in sync with the site (log_base.txt col3 / profile.php "level"). */
@RunWith(AndroidJUnit4::class)
class UserLevelsTest {

    @Test
    fun levelLabelsMatchTheSite() {
        // Same three levels as the site: User / Admin / Pro, and "Resident DJ" IS Pro (level 2).
        assertEquals("User", UserLevels.label(UserLevels.USER))
        assertEquals("Admin", UserLevels.label(UserLevels.ADMIN))
        assertEquals("Resident DJ", UserLevels.label(UserLevels.PRO))
        assertEquals(UserLevels.PRO, UserLevels.RESIDENT_DJ)
        assertEquals(0, UserLevels.USER)
        assertEquals(1, UserLevels.ADMIN)
        assertEquals(2, UserLevels.RESIDENT_DJ)
        assertEquals("", UserLevels.adminSuffix(UserLevels.USER))
        assertEquals(" (admin)", UserLevels.adminSuffix(UserLevels.ADMIN))
        assertEquals(" (resident dj)", UserLevels.adminSuffix(UserLevels.RESIDENT_DJ))
        assertTrue(UserLevels.isAdmin(1))
        assertTrue(UserLevels.isResidentDj(2))
        assertFalse(UserLevels.isAdmin(UserLevels.RESIDENT_DJ))
    }
}
