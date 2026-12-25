package lradio.app

import android.content.ComponentName
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaBrowser
import androidx.media3.session.SessionToken
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.TimeUnit

/**
 * Checks the Android Auto (phone projection) integration the same way a car head unit does:
 * connects to [RadioService] as a media browser (Media3 MediaLibraryService), reads the browse
 * tree from the root and starts the live stream.
 */
@OptIn(UnstableApi::class)
@RunWith(AndroidJUnit4::class)
class AutoBrowseTest {

    /** MediaController/MediaBrowser requires every call to happen on its application looper. */
    private fun <T> onMain(block: () -> T): T {
        val inst = InstrumentationRegistry.getInstrumentation()
        var result: Any? = null
        var error: Throwable? = null
        inst.runOnMainSync {
            try {
                result = block()
            } catch (t: Throwable) {
                error = t
            }
        }
        error?.let { throw it }
        @Suppress("UNCHECKED_CAST")
        return result as T
    }

    @Test
    fun browseTreeAndPlayLiveStream() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val token = SessionToken(context, ComponentName(context, RadioService::class.java))
        val browser = onMain {
            MediaBrowser.Builder(context, token)
                .setApplicationLooper(Looper.getMainLooper())
                .buildAsync()
        }.get(20, TimeUnit.SECONDS)

        try {
            // 1) Library root (what Auto shows as the app entry).
            val rootFuture = onMain { browser.getLibraryRoot(null) }
            val rootResult = rootFuture.get(20, TimeUnit.SECONDS)
            assertEquals(0, rootResult.resultCode)
            val root = rootResult.value
            assertNotNull("library root item is null", root)
            assertEquals("Luga Radio", root!!.mediaMetadata.title?.toString())

            // 2) Root children are folders (browsable): the Android Automotive OS media app only
            //    builds its tabs from browsable children ("Live Radio", "Playlists" when signed in).
            val childrenFuture = onMain { browser.getChildren("root", 0, 50, null) }
            val childrenResult = childrenFuture.get(20, TimeUnit.SECONDS)
            assertEquals(0, childrenResult.resultCode)
            val rootChildren = childrenResult.value ?: emptyList()
            val rootIds = rootChildren.map { it.mediaId }
            assertTrue("Live Radio folder missing in $rootIds", rootIds.contains("stations_root"))
            assertTrue("Mix Shows folder missing in $rootIds", rootIds.contains("mixshows_root"))
            assertTrue("Top 40 folder missing in $rootIds", rootIds.contains("top40_root"))
            assertTrue(
                "root children must be browsable folders, got $rootIds",
                rootChildren.all { it.mediaMetadata.isBrowsable == true }
            )

            // 3) The live streams live inside the "Live Radio" folder.
            val stationsFuture = onMain { browser.getChildren("stations_root", 0, 50, null) }
            val stationsResult = stationsFuture.get(20, TimeUnit.SECONDS)
            assertEquals(0, stationsResult.resultCode)
            val children = stationsResult.value ?: emptyList()
            val ids = children.map { it.mediaId }
            assertTrue("HQ stream missing in $ids", ids.contains("stream_hq"))
            assertTrue("LQ stream missing in $ids", ids.contains("stream_lq"))
            assertTrue(
                "streams must be playable leaves, got $ids",
                children.all { it.mediaMetadata.isPlayable == true }
            )

            // 4) Play the HQ stream and wait for playback to start.
            val hq = children.first { it.mediaId == "stream_hq" }
            onMain {
                browser.setMediaItem(hq)
                browser.prepare()
                browser.play()
            }

            val deadline = System.currentTimeMillis() + 20_000
            while (System.currentTimeMillis() < deadline && !onMain { browser.isPlaying }) {
                Thread.sleep(250)
            }
            assertTrue("stream did not start playing", onMain { browser.isPlaying })
        } finally {
            runCatching { onMain { browser.release() } }
        }
    }
}
