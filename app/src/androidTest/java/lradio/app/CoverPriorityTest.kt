package lradio.app

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import lradio.app.network.CoverRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Cover priority: 1) the site's cover database (track_covers.php), 2) the internet lookup
 * (show artwork + iTunes), 3) null -> the UI shows its placeholder.
 */
@RunWith(AndroidJUnit4::class)
class CoverPriorityTest {

    @Test
    fun siteCoverDatabaseWinsOverInternet() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext

        val manifest = runBlocking { CoverRepository.loadManifest(context, force = true) }
        assertTrue("track_covers.php returned no covers", manifest.isNotEmpty())

        // Any track from the site database must resolve to that exact site cover.
        val (key, expected) = manifest.entries.first()
        val resolved = runBlocking { CoverRepository.resolve(context, key) }
        assertEquals("site cover must win over the internet lookup", expected, resolved)
        assertTrue("expected a site cover url, got $resolved", resolved!!.contains("/img/covers/"))
    }
}
