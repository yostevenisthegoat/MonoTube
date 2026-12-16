package com.example.playback

import com.example.data.local.SubscriptionEntity
import com.example.data.model.SubscriptionSortOrder
import com.example.data.model.VideoItem

object PlaybackQueueUtils {
    private const val INACTIVE_THRESHOLD_DAYS = 45L
    private const val SECONDS_PER_DAY = 86_400L

    fun enqueueLast(queue: List<VideoItem>, video: VideoItem): List<VideoItem> {
        val filtered = queue.filterNot { it.videoId == video.videoId }
        return filtered + video
    }

    fun insertPlayNext(queue: List<VideoItem>, activeVideoId: String?, video: VideoItem): List<VideoItem> {
        val withoutTarget = queue.filterNot { it.videoId == video.videoId }
        if (activeVideoId.isNullOrBlank()) {
            return listOf(video) + withoutTarget
        }
        val activeIndex = withoutTarget.indexOfFirst { it.videoId == activeVideoId }
        return if (activeIndex >= 0) {
            withoutTarget.toMutableList().apply { add(activeIndex + 1, video) }
        } else {
            listOf(video) + withoutTarget
        }
    }

    fun moveItem(queue: List<VideoItem>, fromIndex: Int, toIndex: Int): List<VideoItem> {
        if (fromIndex !in queue.indices || toIndex !in queue.indices || fromIndex == toIndex) return queue
        return queue.toMutableList().apply {
            val item = removeAt(fromIndex)
            add(toIndex, item)
        }
    }

    fun removeItem(queue: List<VideoItem>, videoId: String): List<VideoItem> =
        queue.filterNot { it.videoId == videoId }

    fun shuffleUpcoming(queue: List<VideoItem>, activeVideoId: String?): List<VideoItem> {
        if (queue.size <= 1) return queue
        val active = activeVideoId?.let { id -> queue.firstOrNull { it.videoId == id } }
        val rest = queue.filterNot { it.videoId == activeVideoId }.shuffled()
        return if (active != null) listOf(active) + rest else rest
    }

    fun sortAndFilterSubscriptions(
        subscriptions: List<SubscriptionEntity>,
        sortOrder: SubscriptionSortOrder,
        inactiveOnly: Boolean,
        nowEpochSec: Long = System.currentTimeMillis() / 1000L
    ): List<SubscriptionEntity> {
        val cutoff = nowEpochSec - INACTIVE_THRESHOLD_DAYS * SECONDS_PER_DAY
        val filtered = if (inactiveOnly) {
            subscriptions.filter { it.lastUploadEpochSec == 0L || it.lastUploadEpochSec < cutoff }
        } else {
            subscriptions
        }
        return when (sortOrder) {
            SubscriptionSortOrder.LATEST_UPLOAD -> filtered.sortedWith(
                compareByDescending<SubscriptionEntity> { it.lastUploadEpochSec }
                    .thenBy { it.name.lowercase() }
            )
            SubscriptionSortOrder.OLDEST_UPLOAD -> filtered.sortedWith(
                compareBy<SubscriptionEntity> { if (it.lastUploadEpochSec == 0L) Long.MIN_VALUE else it.lastUploadEpochSec }
                    .thenBy { it.name.lowercase() }
            )
            SubscriptionSortOrder.NAME_AZ -> filtered.sortedBy { it.name.lowercase() }
        }
    }

    fun formatRelativeUploadAge(lastUploadEpochSec: Long, nowEpochSec: Long = System.currentTimeMillis() / 1000L): String {
        if (lastUploadEpochSec <= 0L) return "Not checked yet"
        val diff = (nowEpochSec - lastUploadEpochSec).coerceAtLeast(0L)
        val hours = diff / 3600L
        val days = diff / SECONDS_PER_DAY
        return when {
            hours < 1L -> "Uploaded <1h ago"
            hours < 24L -> "Uploaded ${hours}h ago"
            days < 30L -> "Uploaded ${days}d ago"
            days < 365L -> "Uploaded ${days / 30L}mo ago"
            else -> "Uploaded ${days / 365L}y ago"
        }
    }
}
