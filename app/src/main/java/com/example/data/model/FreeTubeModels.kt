package com.example.data.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

enum class BackendEngine(val displayName: String) {
    PIPEPIPE("PipePipe Direct"),
    PIPED("Piped"),
    INVIDIOUS("Invidious")
}

enum class AppThemeMode(val label: String) {
    DARK_CINEMA("Cinema Dark"),
    OLED_BLACK("Pure Black OLED"),
    MIDNIGHT_INDIGO("Midnight Indigo"),
    FOREST_MOSS("Forest Moss"),
    WARM_CREAM("Warm Cream"),
    LIGHT("Crisp Light"),
    SYSTEM("Follow System")
}

enum class CustomPlayMode(val label: String) {
    NORMAL("Normal"),
    LOOP_ONE("Loop Video"),
    LOOP_QUEUE("Loop Queue"),
    SHUFFLE_QUEUE("Shuffle Queue"),
    AUDIO_BG("Audio Loop")
}

enum class SubscriptionSortOrder(val label: String) {
    LATEST_UPLOAD("Latest Upload"),
    OLDEST_UPLOAD("Oldest Upload"),
    NAME_AZ("Name A–Z")
}

enum class RegionPreset(val code: String, val label: String) {
    US("US", "United States"),
    GB("GB", "United Kingdom"),
    JP("JP", "Japan"),
    KR("KR", "South Korea"),
    DE("DE", "Germany"),
    FR("FR", "France"),
    BR("BR", "Brazil"),
    IN("IN", "India"),
    ID("ID", "Indonesia"),
    TW("TW", "Taiwan"),
    CA("CA", "Canada"),
    AU("AU", "Australia"),
    ES("ES", "Spain"),
    TR("TR", "Turkey")
}

enum class SponsorAction(val label: String) {
    AUTO_SKIP("Auto-Skip"),
    MANUAL_BUTTON("Skip Button"),
    OFF("Ignore")
}

enum class SponsorCategory(
    val apiKey: String,
    val displayName: String,
    val defaultAction: SponsorAction
) {
    SPONSOR("sponsor", "Sponsor", SponsorAction.AUTO_SKIP),
    SELF_PROMO("selfpromo", "Self-Promo", SponsorAction.AUTO_SKIP),
    INTERACTION("interaction", "Subscribe / Interaction", SponsorAction.MANUAL_BUTTON),
    INTRO("intro", "Intro", SponsorAction.MANUAL_BUTTON),
    OUTRO("outro", "Outro", SponsorAction.MANUAL_BUTTON),
    PREVIEW("preview", "Preview / Recap", SponsorAction.OFF),
    FILLER("filler", "Filler Tangent", SponsorAction.OFF);

    companion object {
        fun fromApiKey(key: String): SponsorCategory? = entries.firstOrNull { it.apiKey == key }
    }
}

enum class FeedCategory(val label: String) {
    HOME("Home"),
    SUBS("Subs"),
    MUSIC("Music"),
    LIVE("Live"),
    PODCASTS("Podcasts"),
    GAMING("Gaming")
}

enum class SearchFilterType(val label: String, val invidiousType: String, val pipedFilter: String) {
    ALL("All", "all", "all"),
    VIDEOS("Videos", "video", "videos"),
    CHANNELS("Channels", "channel", "channels"),
    PLAYLISTS("Playlists", "playlist", "playlists")
}

@Immutable
data class VideoItem(
    val videoId: String,
    val title: String,
    val channelId: String,
    val channelName: String,
    val channelHandle: String = "",
    val channelAvatarUrl: String = "",
    val thumbnailUrl: String,
    val durationSeconds: Long = 0L,
    val durationFormatted: String = "",
    val viewsCount: Long = 0L,
    val viewsFormatted: String = "",
    val publishedText: String = "",
    val publishedEpochSec: Long = 0L,
    val badgeText: String = "",
    val isLive: Boolean = false,
    val isShort: Boolean = false,
    val watchedPositionMs: Long = 0L
)

@Immutable
data class StreamSource(
    val url: String,
    val qualityLabel: String,
    val height: Int = 0,
    val mimeType: String = "",
    val isAudioOnly: Boolean = false,
    val isAdaptiveManifest: Boolean = false,
    val isVideoOnly: Boolean = false,
    val userAgent: String? = null
)

@Immutable
data class VideoDetail(
    val videoId: String,
    val title: String,
    val channelId: String,
    val channelName: String,
    val channelHandle: String,
    val channelAvatarUrl: String,
    val subscriberCountText: String,
    val thumbnailUrl: String,
    val description: String,
    val durationSeconds: Long,
    val viewsCount: Long,
    val viewsFormatted: String,
    val likesCount: Long,
    val publishedText: String,
    val hlsUrl: String? = null,
    val dashUrl: String? = null,
    val videoStreams: List<StreamSource> = emptyList(),
    val videoOnlyStreams: List<StreamSource> = emptyList(),
    val audioStreams: List<StreamSource> = emptyList(),
    val relatedVideos: List<VideoItem> = emptyList(),
    val userAgent: String? = null,
    val sourceInstanceUrl: String? = null
)

@Immutable
data class ChannelSummary(
    val channelId: String,
    val name: String,
    val handle: String,
    val avatarUrl: String,
    val subscriberCountText: String,
    val description: String = "",
    val videoCountText: String = ""
)

@Immutable
data class ChannelDetail(
    val channelId: String,
    val name: String,
    val handle: String,
    val avatarUrl: String,
    val bannerUrl: String,
    val subscriberCountText: String,
    val description: String,
    val videos: List<VideoItem> = emptyList(),
    val streams: List<VideoItem> = emptyList()
)

@Immutable
data class CommentItem(
    val commentId: String,
    val authorName: String,
    val authorAvatarUrl: String,
    val content: String,
    val publishedText: String,
    val likeCount: Long,
    val isPinned: Boolean = false,
    val isHearted: Boolean = false,
    val replyCount: Int = 0
)

@Immutable
data class SponsorSegment(
    val uuid: String,
    val category: SponsorCategory,
    val startSec: Float,
    val endSec: Float
)

@Immutable
data class InstanceConfig(
    val baseUrl: String,
    val label: String,
    val backendEngine: BackendEngine,
    val isCustom: Boolean = false,
    val lastLatencyMs: Long? = null,
    val isHealthy: Boolean? = null
)

@Immutable
data class UserPreferences(
    val activeInstanceUrl: String = "pipepipe://direct",
    val activeBackendEngine: BackendEngine = BackendEngine.PIPEPIPE,
    val themeMode: AppThemeMode = AppThemeMode.DARK_CINEMA,
    val accentColorArgb: Long = 0xFFFF0033L,
    val dynamicColor: Boolean = false,
    val uiScale: Float = 1.0f,
    val regionCode: String = "US",
    val hideShorts: Boolean = false,
    val hideComments: Boolean = false,
    val hideRelatedVideos: Boolean = false,
    val hideCounts: Boolean = false,
    val hideExploreTab: Boolean = false,
    val pauseWatchHistory: Boolean = false,
    val sponsorBlockEnabled: Boolean = true,
    val sponsorCategoryRules: Map<SponsorCategory, SponsorAction> = SponsorCategory.entries.associateWith { it.defaultAction },
    val preferredQualityHeight: Int = 720,
    val defaultPlaybackSpeed: Float = 1.0f,
    val backgroundPlayEnabled: Boolean = true,
    val floatingOverlayEnabled: Boolean = true,
    val audioOnlyMode: Boolean = false,
    val customPlayMode: CustomPlayMode = CustomPlayMode.NORMAL,
    val ambientModeEnabled: Boolean = true,
    val danmakuEnabled: Boolean = false,
    val danmakuOpacity: Float = 0.85f,
    val danmakuSpeed: Float = 1.0f
)

@Immutable
data class SearchResultsBundle(
    val videos: List<VideoItem> = emptyList(),
    val channels: List<ChannelSummary> = emptyList()
)

@Immutable
data class DanmakuMessage(
    val id: String,
    val author: String,
    val text: String,
    val timestampMs: Long,
    val colorArgb: Long = 0xFFFFFFFFL,
    val isUserSent: Boolean = false
)

@Serializable
data class BackupPayload(
    val app: String = "MonotubeAndroid",
    val exportedAt: Long = System.currentTimeMillis(),
    val subscriptions: List<BackupSubscription> = emptyList(),
    val folderGroups: List<BackupFolderGroup> = emptyList(),
    val playlists: List<BackupPlaylist> = emptyList()
)

@Serializable
data class BackupSubscription(
    val channelId: String,
    val name: String,
    val handle: String = "",
    val avatarUrl: String = "",
    val groupNames: List<String> = emptyList()
)

@Serializable
data class BackupFolderGroup(
    val name: String,
    val colorIndex: Int = 0
)

@Serializable
data class BackupPlaylist(
    val name: String,
    val items: List<BackupPlaylistVideo> = emptyList()
)

@Serializable
data class BackupPlaylistVideo(
    val videoId: String,
    val title: String,
    val channelId: String,
    val channelName: String,
    val thumbnailUrl: String = "",
    val durationSeconds: Long = 0L
)
