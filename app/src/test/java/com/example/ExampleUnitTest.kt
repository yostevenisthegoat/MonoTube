package com.example

import com.example.data.local.SubscriptionEntity
import com.example.data.model.SubscriptionSortOrder
import com.example.data.model.VideoItem
import com.example.data.remote.Formatters
import com.example.data.remote.StreamHeaderHelper
import com.example.playback.PlaybackQueueUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun formatters_extractVideoAndFormatCountsCorrectly() {
        assertEquals("dQw4w9WgXcQ", Formatters.extractVideoIdFromUrl("https://www.youtube.com/watch?v=dQw4w9WgXcQ"))
        assertEquals("dQw4w9WgXcQ", Formatters.extractVideoIdFromUrl("/shorts/dQw4w9WgXcQ?feature=share"))
        assertEquals("93K", Formatters.formatCompactCount(93_000L))
        assertEquals("10:27", Formatters.formatDuration(627L))
        assertEquals("@ProComfy", Formatters.formatHandle("ProComfy", "UC123"))
    }

    @Test
    fun streamHeaderHelper_matchesGooglevideoClientHeaders() {
        val (iosUa, iosHeaders) = StreamHeaderHelper.resolveHeadersForStream(
            "https://rr1---sn-abc.googlevideo.com/videoplayback?itag=18&c=IOS&expire=123"
        )
        assertEquals(StreamHeaderHelper.UA_IOS, iosUa)
        assertTrue(iosHeaders.isEmpty())

        val (vrUa, vrHeaders) = StreamHeaderHelper.resolveHeadersForStream(
            "https://rr2---sn-abc.googlevideo.com/videoplayback?itag=22&c=ANDROID_VR"
        )
        assertEquals(StreamHeaderHelper.UA_ANDROID_VR, vrUa)
        assertTrue(vrHeaders.isEmpty())

        val (androidUa, androidHeaders) = StreamHeaderHelper.resolveHeadersForStream(
            "https://rr3---sn-abc.googlevideo.com/videoplayback?itag=18&c=ANDROID"
        )
        assertEquals(StreamHeaderHelper.UA_ANDROID, androidUa)
        assertTrue(androidHeaders.isEmpty())

        val (webUa, webHeaders) = StreamHeaderHelper.resolveHeadersForStream(
            "https://rr4---sn-abc.googlevideo.com/videoplayback?itag=18&c=WEB"
        )
        assertEquals(StreamHeaderHelper.UA_WEB, webUa)
        assertEquals("https://www.youtube.com", webHeaders["Origin"])
        assertEquals("https://www.youtube.com/", webHeaders["Referer"])
    }

    @Test
    fun playbackQueueUtils_managesQueueOrderAndDeduplication() {
        val v1 = VideoItem(videoId = "v1", title = "First", channelId = "c1", channelName = "C1", thumbnailUrl = "")
        val v2 = VideoItem(videoId = "v2", title = "Second", channelId = "c2", channelName = "C2", thumbnailUrl = "")
        val v3 = VideoItem(videoId = "v3", title = "Third", channelId = "c3", channelName = "C3", thumbnailUrl = "")

        val base = listOf(v1, v2)
        val afterEnqueue = PlaybackQueueUtils.enqueueLast(base, v3)
        assertEquals(listOf("v1", "v2", "v3"), afterEnqueue.map { it.videoId })

        // Play next inserts immediately after active v1
        val afterPlayNext = PlaybackQueueUtils.insertPlayNext(afterEnqueue, activeVideoId = "v1", video = v3)
        assertEquals(listOf("v1", "v3", "v2"), afterPlayNext.map { it.videoId })

        val moved = PlaybackQueueUtils.moveItem(afterPlayNext, fromIndex = 2, toIndex = 1)
        assertEquals(listOf("v1", "v2", "v3"), moved.map { it.videoId })

        val shuffled = PlaybackQueueUtils.shuffleUpcoming(moved, activeVideoId = "v1")
        assertEquals("v1", shuffled.first().videoId)
        assertEquals(3, shuffled.size)

        val removed = PlaybackQueueUtils.removeItem(moved, "v2")
        assertEquals(listOf("v1", "v3"), removed.map { it.videoId })
    }

    @Test
    fun playbackQueueUtils_sortsAndFiltersInactiveSubscriptions() {
        val now = 1_750_000_000L
        val activeRecent = SubscriptionEntity(
            channelId = "c1",
            name = "Zeta Tech",
            lastUploadEpochSec = now - 3 * 86_400L
        )
        val inactiveOld = SubscriptionEntity(
            channelId = "c2",
            name = "Alpha Archive",
            lastUploadEpochSec = now - 90 * 86_400L
        )
        val unchecked = SubscriptionEntity(
            channelId = "c3",
            name = "Beta Unchecked",
            lastUploadEpochSec = 0L
        )
        val list = listOf(activeRecent, inactiveOld, unchecked)

        val byLatest = PlaybackQueueUtils.sortAndFilterSubscriptions(list, SubscriptionSortOrder.LATEST_UPLOAD, false, now)
        assertEquals(listOf("c1", "c2", "c3"), byLatest.map { it.channelId })

        val byName = PlaybackQueueUtils.sortAndFilterSubscriptions(list, SubscriptionSortOrder.NAME_AZ, false, now)
        assertEquals(listOf("c2", "c3", "c1"), byName.map { it.channelId })

        val inactiveOnly = PlaybackQueueUtils.sortAndFilterSubscriptions(list, SubscriptionSortOrder.OLDEST_UPLOAD, true, now)
        assertEquals(listOf("c3", "c2"), inactiveOnly.map { it.channelId })

        assertEquals("Uploaded 3d ago", PlaybackQueueUtils.formatRelativeUploadAge(activeRecent.lastUploadEpochSec, now))
        assertEquals("Not checked yet", PlaybackQueueUtils.formatRelativeUploadAge(0L, now))
    }
}
