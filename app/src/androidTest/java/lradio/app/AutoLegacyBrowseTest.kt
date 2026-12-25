package lradio.app

import android.content.ComponentName
import android.support.v4.media.MediaBrowserCompat
import android.support.v4.media.session.MediaControllerCompat
import android.support.v4.media.session.PlaybackStateCompat
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * Same path Android Auto (phone projection) uses: the legacy `android.media.browse.MediaBrowserService`
 * / `androidx.media` protocol, i.e. MediaBrowserCompat for browsing and
 * MediaControllerCompat.transportControls().playFromMediaId() for starting playback.
 *
 * [AutoBrowseTest] covers the new Media3 MediaBrowser session protocol, which Auto does NOT use.
 */
@OptIn(UnstableApi::class)
@RunWith(AndroidJUnit4::class)
class AutoLegacyBrowseTest {

    /** MediaBrowserCompat needs a Looper thread (it creates a Handler in its constructor). */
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
    fun legacyBrowseAndPlayFromMediaId() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val serviceComponent = ComponentName(context, RadioService::class.java)

        val connectLatch = CountDownLatch(1)
        var connectError: String? = null
        val connectionCallbacks = object : MediaBrowserCompat.ConnectionCallback() {
            override fun onConnected() {
                connectLatch.countDown()
            }

            override fun onConnectionFailed() {
                connectError = "onConnectionFailed"
                connectLatch.countDown()
            }

            override fun onConnectionSuspended() {
                connectError = "onConnectionSuspended"
                connectLatch.countDown()
            }
        }
        val browser = onMain {
            MediaBrowserCompat(context, serviceComponent, connectionCallbacks, null)
        }
        onMain { browser.connect() }
        assertTrue(
            "legacy MediaBrowserCompat did not connect ($connectError)",
            connectLatch.await(20, TimeUnit.SECONDS)
        )

        try {
            val rootId = onMain { browser.root }
            assertNotNull("legacy root id is null", rootId)

            val childrenLatch = CountDownLatch(1)
            val children = mutableListOf<MediaBrowserCompat.MediaItem>()
            val subscriptionCallback = object : MediaBrowserCompat.SubscriptionCallback() {
                override fun onChildrenLoaded(
                    parentId: String,
                    childrenList: MutableList<MediaBrowserCompat.MediaItem>
                ) {
                    children += childrenList
                    childrenLatch.countDown()
                }

                override fun onError(parentId: String) {
                    childrenLatch.countDown()
                }
            }
            onMain { browser.subscribe(rootId!!, subscriptionCallback) }
            assertTrue("legacy onChildrenLoaded not called", childrenLatch.await(20, TimeUnit.SECONDS))

            // Root children are browsable folders (the Android Automotive OS media app builds its
            // tabs from browsable children only - playable leaves there mean "nothing to play").
            val rootIds = children.map { it.mediaId }
            assertTrue("Live Radio folder missing in legacy root $rootIds", rootIds.contains("stations_root"))
            assertTrue(
                "legacy root children must be browsable, got $rootIds",
                children.all { it.isBrowsable }
            )
            val stations = children.first { it.mediaId == "stations_root" }
            assertTrue("Live Radio folder must not be playable", !stations.isPlayable)

            // The live streams are the playable children of that folder.
            val stationsLatch = CountDownLatch(1)
            val stationsChildren = mutableListOf<MediaBrowserCompat.MediaItem>()
            val stationsCallback = object : MediaBrowserCompat.SubscriptionCallback() {
                override fun onChildrenLoaded(
                    parentId: String,
                    childrenList: MutableList<MediaBrowserCompat.MediaItem>
                ) {
                    stationsChildren += childrenList
                    stationsLatch.countDown()
                }

                override fun onError(parentId: String) {
                    stationsLatch.countDown()
                }
            }
            onMain { browser.subscribe("stations_root", stationsCallback) }
            assertTrue("legacy stations children not loaded", stationsLatch.await(20, TimeUnit.SECONDS))

            val ids = stationsChildren.map { it.mediaId }
            assertTrue("HQ stream missing in legacy tree $ids", ids.contains("stream_hq"))
            assertTrue("LQ stream missing in legacy tree $ids", ids.contains("stream_lq"))
            val hq = stationsChildren.first { it.mediaId == "stream_hq" }
            assertTrue("HQ stream is not playable in the legacy tree", hq.isPlayable)
            assertTrue("HQ stream must not be browsable", !hq.isBrowsable)

            // What the head unit does when the user taps the item: playFromMediaId().
            val controller = onMain { MediaControllerCompat(context, browser.sessionToken) }
            onMain { controller.transportControls.playFromMediaId("stream_hq", null) }
            val playDeadline = System.currentTimeMillis() + 25_000
            while (System.currentTimeMillis() < playDeadline) {
                if (controller.playbackState?.state == PlaybackStateCompat.STATE_PLAYING) break
                Thread.sleep(250)
            }
            assertEquals(
                "legacy playFromMediaId did not start playback",
                PlaybackStateCompat.STATE_PLAYING,
                controller.playbackState?.state
            )
            assertEquals("legacy playFromMediaId selected the wrong item", "stream_hq", controller.metadata?.description?.mediaId)

            // Car UI search: MediaBrowserCompat.search() -> MediaLibrarySession.Callback onSearch /
            // onGetSearchResult; without those the car's search box shows no results.
            val searchLatch = CountDownLatch(1)
            val searchResults = mutableListOf<MediaBrowserCompat.MediaItem>()
            var searchError: String? = null
            val searchCallback = object : MediaBrowserCompat.SearchCallback() {
                override fun onSearchResult(
                    query: String,
                    extras: android.os.Bundle?,
                    items: MutableList<MediaBrowserCompat.MediaItem>
                ) {
                    searchResults += items
                    searchLatch.countDown()
                }

                override fun onError(query: String, extras: android.os.Bundle?) {
                    searchError = "onError"
                    searchLatch.countDown()
                }
            }
            onMain { browser.search("luga radio", null, searchCallback) }
            assertTrue("legacy search callback not called", searchLatch.await(20, TimeUnit.SECONDS))
            assertTrue(
                "legacy search returned no items ($searchError)",
                searchResults.any { it.mediaId == "stream_hq" }
            )

            // Assistant: "play luga lq on Luga Radio" -> TransportControls.playFromSearch().
            // Media3 delivers that as a MediaItem with an empty mediaId + searchQuery and no URI,
            // so the service has to map the query to a stream itself (it used to play nothing).
            onMain { controller.transportControls.stop() }
            Thread.sleep(500)
            onMain { controller.transportControls.playFromSearch("luga lq", null) }
            val voiceDeadline = System.currentTimeMillis() + 25_000
            while (System.currentTimeMillis() < voiceDeadline) {
                if (controller.playbackState?.state == PlaybackStateCompat.STATE_PLAYING) break
                Thread.sleep(250)
            }
            assertEquals(
                "voice playFromSearch did not start playback",
                PlaybackStateCompat.STATE_PLAYING,
                controller.playbackState?.state
            )
            assertEquals(
                "voice playFromSearch did not select the LQ stream",
                "stream_lq",
                controller.metadata?.description?.mediaId
            )
        } finally {
            runCatching { onMain { browser.disconnect() } }
        }
    }
}
