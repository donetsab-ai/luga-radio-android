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
        assertEquals("User", UserLevels.label(UserLevels.USER))
        assertEquals("Admin", UserLevels.label(UserLevels.ADMIN))
        assertEquals("Pro", UserLevels.label(UserLevels.PRO))
        assertEquals("Resident DJ", UserLevels.label(UserLevels.RESIDENT_DJ))
        assertEquals("", UserLevels.adminSuffix(UserLevels.USER))
        assertEquals(" (resident dj)", UserLevels.adminSuffix(UserLevels.RESIDENT_DJ))
        assertTrue(UserLevels.isAdmin(1))
        assertTrue(UserLevels.isResidentDj(3))
        assertFalse(UserLevels.isAdmin(UserLevels.RESIDENT_DJ))
    }
}
