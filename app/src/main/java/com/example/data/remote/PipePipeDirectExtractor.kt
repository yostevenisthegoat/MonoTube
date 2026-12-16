package com.example.data.remote

import com.example.data.model.ChannelDetail
import com.example.data.model.ChannelSummary
import com.example.data.model.CommentItem
import com.example.data.model.FeedCategory
import com.example.data.model.SearchFilterType
import com.example.data.model.SearchResultsBundle
import com.example.data.model.StreamSource
import com.example.data.model.VideoDetail
import com.example.data.model.VideoItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import okhttp3.OkHttpClient
import org.schabi.newpipe.extractor.Image
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.StreamingService
import org.schabi.newpipe.extractor.channel.ChannelInfo
import org.schabi.newpipe.extractor.channel.ChannelInfoItem
import org.schabi.newpipe.extractor.channel.ChannelTabInfo
import org.schabi.newpipe.extractor.comments.CommentsInfo
import org.schabi.newpipe.extractor.comments.CommentsInfoItem
import org.schabi.newpipe.extractor.kiosk.KioskInfo
import org.schabi.newpipe.extractor.linkhandler.ChannelTabs
import org.schabi.newpipe.extractor.linkhandler.SearchQueryHandler
import org.schabi.newpipe.extractor.localization.ContentCountry
import org.schabi.newpipe.extractor.localization.Localization
import org.schabi.newpipe.extractor.search.SearchInfo
import org.schabi.newpipe.extractor.search.filter.FilterItem
import org.schabi.newpipe.extractor.services.youtube.search.filter.YoutubeFilters
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import org.schabi.newpipe.extractor.stream.StreamType

class PipePipeDirectExtractor(okHttpClient: OkHttpClient) {

    private val downloader = PipePipeDownloaderImpl(okHttpClient)

    @Volatile
    private var initialized = false

    @Volatile
    private var currentRegionCode = "US"

    fun ensureInitialized(regionCode: String = currentRegionCode) {
        val cleanRegion = regionCode.trim().uppercase().ifBlank { "US" }
        if (!initialized) {
            synchronized(this) {
                if (!initialized) {
                    NewPipe.init(downloader, Localization("en", cleanRegion), ContentCountry(cleanRegion))
                    currentRegionCode = cleanRegion
                    initialized = true
                }
            }
        } else if (currentRegionCode != cleanRegion) {
            synchronized(this) {
                if (currentRegionCode != cleanRegion) {
                    NewPipe.setPreferredLocalization(Localization("en", cleanRegion))
                    NewPipe.setPreferredContentCountry(ContentCountry(cleanRegion))
                    currentRegionCode = cleanRegion
                }
            }
        }
    }

    suspend fun getCategoryFeed(category: FeedCategory, regionCode: String = "US"): List<VideoItem> {
        ensureInitialized(regionCode)
        val yt = ServiceList.YouTube
        return when (category) {
            FeedCategory.HOME -> coroutineScope {
                val queries = listOf(
                    "new tech review 3d blender",
                    "science documentary explained",
                    "interview behind the scenes"
                )
                val batches = queries.map { q ->
                    async(Dispatchers.IO) {
                        runCatching {
                            searchVideosInternal(q, limit = 12)
                                .filter { !it.isLive && it.durationSeconds > 0L }
                        }.getOrDefault(emptyList())
                    }
                }.awaitAll()

                interleaveDistinct(batches).take(30)
            }

            FeedCategory.MUSIC -> searchVideosInternal("official music video", limit = 24)
                .filter { !it.isLive && it.durationSeconds > 0L }

            FeedCategory.LIVE -> {
                val liveKiosk = runCatching {
                    val kioskUrl = yt.kioskList.defaultKioskExtractor.url
                    KioskInfo.getInfo(yt, kioskUrl).relatedItems
                        .filterIsInstance<StreamInfoItem>()
                        .mapNotNull { it.toVideoItem() }
                }.getOrDefault(emptyList())

                if (liveKiosk.isNotEmpty()) {
                    liveKiosk
                } else {
                    searchVideosInternal("live stream 24/7", limit = 20)
                }
            }

            FeedCategory.PODCASTS -> searchVideosInternal("podcast full episode", limit = 24)
                .filter { !it.isLive && it.durationSeconds > 0L }

            FeedCategory.GAMING -> searchVideosInternal("gaming walkthrough showcase", limit = 24)
                .filter { !it.isLive && it.durationSeconds > 0L }

            FeedCategory.SUBS -> emptyList()
        }
    }

    suspend fun getShortsFeed(regionCode: String = "US"): List<VideoItem> {
        ensureInitialized(regionCode)
        return coroutineScope {
            val queries = listOf("#shorts trending", "youtube shorts highlights", "#shorts viral")
            val batches = queries.map { q ->
                async(Dispatchers.IO) {
                    runCatching {
                        searchVideosInternal(q, limit = 14)
                            .filter { !it.isLive && (it.isShort || it.durationSeconds in 1L..75L) }
                            .map { it.copy(isShort = true) }
                    }.getOrDefault(emptyList())
                }
            }.awaitAll()
            interleaveDistinct(batches).take(24)
        }
    }

    fun search(query: String, filter: SearchFilterType, regionCode: String = "US"): SearchResultsBundle {
        ensureInitialized(regionCode)
        val yt = ServiceList.YouTube
        val filterName = when (filter) {
            SearchFilterType.ALL -> YoutubeFilters.ALL
            SearchFilterType.VIDEOS -> YoutubeFilters.VIDEOS
            SearchFilterType.CHANNELS -> YoutubeFilters.CHANNELS
            SearchFilterType.PLAYLISTS -> YoutubeFilters.PLAYLISTS
        }
        val handler = buildSearchHandler(yt, query, filterName)
        val info = SearchInfo.getInfo(yt, handler)
        val videos = info.relatedItems
            .filterIsInstance<StreamInfoItem>()
            .mapNotNull { it.toVideoItem() }
        val channels = info.relatedItems
            .filterIsInstance<ChannelInfoItem>()
            .mapNotNull { it.toChannelSummary() }
        return SearchResultsBundle(videos = videos, channels = channels)
    }

    fun getSuggestions(query: String): List<String> {
        ensureInitialized()
        return runCatching {
            ServiceList.YouTube.suggestionExtractor?.suggestionList(query).orEmpty()
        }.getOrDefault(emptyList())
    }

    fun getVideoDetail(videoId: String): VideoDetail {
        ensureInitialized()
        val yt = ServiceList.YouTube
        val info = StreamInfo.getInfo(yt, "https://www.youtube.com/watch?v=$videoId")

        val muxedStreams = info.videoStreams.orEmpty()
            .filter { !it.isVideoOnly && it.isUrl && it.content.isNotBlank() }
            .map { stream ->
                val height = stream.resolution.filter { it.isDigit() }.toIntOrNull() ?: 360
                StreamSource(
                    url = stream.content,
                    qualityLabel = stream.resolution.ifBlank { "${height}p" },
                    height = height,
                    mimeType = stream.format?.mimeType.orEmpty(),
                    isAudioOnly = false
                )
            }
            .sortedByDescending { it.height }

        val videoOnlyStreams = info.videoOnlyStreams.orEmpty()
            .filter { it.isUrl && it.content.isNotBlank() }
            .map { stream ->
                val height = stream.resolution.filter { it.isDigit() }.toIntOrNull() ?: 720
                StreamSource(
                    url = stream.content,
                    qualityLabel = stream.resolution.ifBlank { "${height}p" },
                    height = height,
                    mimeType = stream.format?.mimeType.orEmpty(),
                    isAudioOnly = false,
                    isVideoOnly = true
                )
            }
            .sortedByDescending { it.height }

        val audioStreams = info.audioStreams.orEmpty()
            .filter { it.isUrl && it.content.isNotBlank() }
            .map { stream ->
                val bitrate = if (stream.averageBitrate > 0) "${stream.averageBitrate}kbps" else "Audio"
                StreamSource(
                    url = stream.content,
                    qualityLabel = bitrate,
                    height = 0,
                    mimeType = stream.format?.mimeType.orEmpty(),
                    isAudioOnly = true
                )
            }

        val uploader = info.uploaderName.orEmpty().ifBlank { "Creator" }
        val channelId = Formatters.extractChannelIdFromUrl(info.uploaderUrl)
        val subCount = info.uploaderSubscriberCount
        val views = info.viewCount.coerceAtLeast(0L)

        return VideoDetail(
            videoId = videoId,
            title = info.name.orEmpty(),
            channelId = channelId,
            channelName = uploader,
            channelHandle = Formatters.formatHandle(uploader, channelId),
            channelAvatarUrl = info.uploaderAvatars.bestImageUrl()
                .ifBlank { info.uploaderAvatarUrl.orEmpty() },
            subscriberCountText = if (subCount > 0L) {
                "${Formatters.formatCompactCount(subCount)} subscribers"
            } else "",
            thumbnailUrl = info.thumbnails.bestImageUrl()
                .ifBlank { info.thumbnailUrl.orEmpty() }
                .ifBlank { "https://i.ytimg.com/vi/$videoId/hqdefault.jpg" },
            description = info.description?.content.orEmpty(),
            durationSeconds = info.duration.coerceAtLeast(0L),
            viewsCount = views,
            viewsFormatted = Formatters.formatCompactCount(views),
            likesCount = info.likeCount.coerceAtLeast(0L),
            publishedText = info.textualUploadDate.orEmpty(),
            hlsUrl = info.hlsUrl?.takeIf { it.isNotBlank() },
            dashUrl = info.dashMpdUrl?.takeIf { it.isNotBlank() },
            videoStreams = muxedStreams,
            videoOnlyStreams = videoOnlyStreams,
            audioStreams = audioStreams,
            relatedVideos = info.relatedItems.orEmpty()
                .filterIsInstance<StreamInfoItem>()
                .mapNotNull { it.toVideoItem() }
        )
    }

    fun getChannelDetail(channelId: String): ChannelDetail {
        ensureInitialized()
        val yt = ServiceList.YouTube
        val channelUrl = when {
            channelId.startsWith("http") -> channelId
            channelId.startsWith("@") -> "https://www.youtube.com/$channelId"
            else -> "https://www.youtube.com/channel/$channelId"
        }
        val info = ChannelInfo.getInfo(yt, channelUrl)
        val resolvedId = Formatters.extractChannelIdFromUrl(info.url).ifBlank { channelId }
        val name = info.name.orEmpty().ifBlank { "Channel" }
        val avatarUrl = info.avatars.bestImageUrl().ifBlank { info.avatarUrl.orEmpty() }
        val bannerUrl = info.banners.bestImageUrl().ifBlank { info.bannerUrl.orEmpty() }

        val videosTab = info.tabs.orEmpty().firstOrNull { tab ->
            tab.contentFilters.any { it.name.equals(ChannelTabs.VIDEOS, ignoreCase = true) }
        } ?: info.tabs.orEmpty().firstOrNull()

        val tabVideos: List<VideoItem> = if (videosTab != null) {
            runCatching<List<VideoItem>> {
                val tabInfo = ChannelTabInfo.getInfo(yt, videosTab)
                tabInfo.relatedItems
                    .filterIsInstance<StreamInfoItem>()
                    .mapNotNull { item ->
                        item.toVideoItem()?.copy(
                            channelId = resolvedId,
                            channelName = name,
                            channelAvatarUrl = avatarUrl
                        )
                    }
            }.getOrElse {
                info.relatedItems.orEmpty().mapNotNull { item ->
                    item.toVideoItem()?.copy(
                        channelId = resolvedId,
                        channelName = name,
                        channelAvatarUrl = avatarUrl
                    )
                }
            }
        } else {
            info.relatedItems.orEmpty().mapNotNull { item ->
                item.toVideoItem()?.copy(
                    channelId = resolvedId,
                    channelName = name,
                    channelAvatarUrl = avatarUrl
                )
            }
        }

        return ChannelDetail(
            channelId = resolvedId,
            name = name,
            handle = Formatters.formatHandle(name, resolvedId),
            avatarUrl = avatarUrl,
            bannerUrl = bannerUrl,
            subscriberCountText = if (info.subscriberCount > 0L) {
                "${Formatters.formatCompactCount(info.subscriberCount)} subscribers"
            } else "",
            description = info.description.orEmpty(),
            videos = tabVideos
        )
    }

    fun getComments(videoId: String): List<CommentItem> {
        ensureInitialized()
        val yt = ServiceList.YouTube
        val info = CommentsInfo.getInfo(yt, "https://www.youtube.com/watch?v=$videoId")
        return info.relatedItems.orEmpty()
            .filterIsInstance<CommentsInfoItem>()
            .mapIndexed { index, item ->
                CommentItem(
                    commentId = item.commentId?.takeIf { it.isNotBlank() } ?: "c_$index",
                    authorName = item.uploaderName.orEmpty().ifBlank { "Viewer" },
                    authorAvatarUrl = item.uploaderAvatarUrl.orEmpty(),
                    content = item.commentText?.content.orEmpty(),
                    publishedText = item.textualUploadDate.orEmpty(),
                    likeCount = item.likeCount.toLong().coerceAtLeast(0L),
                    isPinned = item.isPinned,
                    isHearted = item.isHeartedByUploader,
                    replyCount = item.replyCount.coerceAtLeast(0)
                )
            }
    }

    fun probe(): Long {
        ensureInitialized()
        val start = System.currentTimeMillis()
        ServiceList.YouTube.suggestionExtractor?.suggestionList("music")
        return (System.currentTimeMillis() - start).coerceAtLeast(1L)
    }

    fun buildSearchHandler(
        service: StreamingService,
        query: String,
        filterName: String
    ): SearchQueryHandler {
        val factory = service.searchQHFactory
        return synchronized(factory) {
            val allItems = factory.availableContentFilter
                ?.filterGroups
                ?.flatMap { it.filterItems.toList() }
                .orEmpty()
            val selectedItem = allItems.firstOrNull { it.name.equals(filterName, ignoreCase = true) }
                ?: allItems.firstOrNull { it.name.equals(YoutubeFilters.ALL, ignoreCase = true) }
                ?: allItems.firstOrNull()
                ?: throw IllegalStateException("No search content filter available")
            factory.fromQuery(query, listOf(selectedItem), emptyList<FilterItem>())
        }
    }

    private fun searchVideosInternal(query: String, limit: Int): List<VideoItem> {
        val yt = ServiceList.YouTube
        val handler = buildSearchHandler(yt, query, YoutubeFilters.VIDEOS)
        val info = SearchInfo.getInfo(yt, handler)
        return info.relatedItems
            .filterIsInstance<StreamInfoItem>()
            .mapNotNull { it.toVideoItem() }
            .take(limit)
    }

    private fun interleaveDistinct(batches: List<List<VideoItem>>): List<VideoItem> {
        val maxLen = batches.maxOfOrNull { it.size } ?: 0
        val seen = HashSet<String>()
        val result = ArrayList<VideoItem>()
        for (i in 0 until maxLen) {
            for (batch in batches) {
                val item = batch.getOrNull(i) ?: continue
                if (seen.add(item.videoId)) {
                    result.add(item)
                }
            }
        }
        return result
    }

    private fun StreamInfoItem.toVideoItem(): VideoItem? {
        val videoId = Formatters.extractVideoIdFromUrl(url)
        if (videoId.isBlank()) return null
        val titleText = name.orEmpty().ifBlank { return null }
        val durationSec = duration.coerceAtLeast(0L)
        val uploader = uploaderName.orEmpty().ifBlank { "Creator" }
        val chId = Formatters.extractChannelIdFromUrl(uploaderUrl)
        val views = viewCount.coerceAtLeast(0L)
        val liveFlag = streamType == StreamType.LIVE_STREAM ||
            streamType == StreamType.AUDIO_LIVE_STREAM ||
            durationSec <= 0L
        val shortFlag = isShortFormContent ||
            (durationSec in 1L..60L && titleText.contains("#short", ignoreCase = true)) ||
            url.orEmpty().contains("/shorts/")

        return VideoItem(
            videoId = videoId,
            title = titleText,
            channelId = chId,
            channelName = uploader,
            channelHandle = Formatters.formatHandle(uploader, chId),
            channelAvatarUrl = uploaderAvatarUrl.orEmpty(),
            thumbnailUrl = thumbnailUrl.orEmpty()
                .ifBlank { "https://i.ytimg.com/vi/$videoId/hqdefault.jpg" },
            durationSeconds = durationSec,
            durationFormatted = if (liveFlag) "LIVE" else Formatters.formatDuration(durationSec),
            viewsCount = views,
            viewsFormatted = if (views > 0L) Formatters.formatCompactCount(views) else "",
            publishedText = textualUploadDate.orEmpty(),
            publishedEpochSec = uploadDate?.offsetDateTime()?.toEpochSecond() ?: 0L,
            badgeText = if (liveFlag) "LIVE" else "",
            isLive = liveFlag,
            isShort = shortFlag
        )
    }

    private fun ChannelInfoItem.toChannelSummary(): ChannelSummary? {
        val chId = Formatters.extractChannelIdFromUrl(url)
        if (chId.isBlank()) return null
        val displayName = name.orEmpty().ifBlank { "Channel" }
        return ChannelSummary(
            channelId = chId,
            name = displayName,
            handle = Formatters.formatHandle(displayName, chId),
            avatarUrl = thumbnailUrl.orEmpty(),
            subscriberCountText = if (subscriberCount > 0L) {
                "${Formatters.formatCompactCount(subscriberCount)} subscribers"
            } else "",
            description = description.orEmpty(),
            videoCountText = if (streamCount > 0L) "$streamCount videos" else ""
        )
    }

    private fun List<Image>?.bestImageUrl(): String {
        if (this.isNullOrEmpty()) return ""
        return (maxByOrNull { it.width } ?: last()).url.orEmpty()
    }
}
