package com.example.ui.viewmodel

import android.app.Application
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.FreeTubeApplication
import com.example.data.local.CustomFeedEntity
import com.example.data.local.FolderGroupEntity
import com.example.data.local.FolderGroupWithChannels
import com.example.data.local.PlaylistWithItems
import com.example.data.local.SubscriptionEntity
import com.example.data.model.CommentItem
import com.example.data.model.FeedCategory
import com.example.data.model.InstanceConfig
import com.example.data.model.UserPreferences
import com.example.data.model.VideoItem
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@Immutable
sealed interface FeedFilterSelection {
    data class Category(val category: FeedCategory) : FeedFilterSelection
    data class FolderGroup(val groupId: Long, val name: String) : FeedFilterSelection
    data class CustomFeed(
        val feedId: Long,
        val name: String,
        val keywords: String,
        val channelIdsCsv: String
    ) : FeedFilterSelection
}

@Immutable
data class FeedUiState(
    val selectedFilter: FeedFilterSelection = FeedFilterSelection.Category(FeedCategory.HOME),
    val videos: List<VideoItem> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val newUploadsAlertItems: List<VideoItem> = emptyList(),
    val commentsSheetVideo: VideoItem? = null,
    val sheetComments: List<CommentItem> = emptyList(),
    val isSheetCommentsLoading: Boolean = false
)

class FeedViewModel(application: Application) : AndroidViewModel(application) {
    private val container = (application as FreeTubeApplication).container
    private val mediaRepository = container.mediaRepository
    private val libraryRepository = container.libraryRepository
    private val prefsDataStore = container.preferencesDataStore

    private val _selectedFilter = MutableStateFlow<FeedFilterSelection>(FeedFilterSelection.Category(FeedCategory.HOME))
    private val _rawVideos = MutableStateFlow<List<VideoItem>>(emptyList())
    private val _isLoading = MutableStateFlow(false)
    private val _errorMessage = MutableStateFlow<String?>(null)
    private val _newUploads = MutableStateFlow<List<VideoItem>>(emptyList())
    private val _commentsSheetVideo = MutableStateFlow<VideoItem?>(null)
    private val _sheetComments = MutableStateFlow<List<CommentItem>>(emptyList())
    private val _isSheetCommentsLoading = MutableStateFlow(false)
    private var feedJob: Job? = null

    val preferences: StateFlow<UserPreferences> = prefsDataStore.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, UserPreferences())

    val customFeeds: StateFlow<List<CustomFeedEntity>> = libraryRepository.customFeedsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val folderGroups: StateFlow<List<FolderGroupEntity>> = libraryRepository.folderGroupsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val groupsWithChannels: StateFlow<List<FolderGroupWithChannels>> = libraryRepository.groupsWithChannelsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val subscriptions: StateFlow<List<SubscriptionEntity>> = libraryRepository.subscriptionsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val playlistsWithItems: StateFlow<List<PlaylistWithItems>> = libraryRepository.playlistsWithItemsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val favoriteVideoIds: StateFlow<Set<String>> = libraryRepository.favoriteVideoIdsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    val savedVideoIds: StateFlow<Set<String>> = libraryRepository.savedVideoIdsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    val instances: StateFlow<List<InstanceConfig>> = libraryRepository.instancesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val uiState: StateFlow<FeedUiState> = combine(
        _selectedFilter,
        _rawVideos,
        _isLoading,
        _errorMessage,
        preferences,
        _newUploads,
        _commentsSheetVideo,
        _sheetComments,
        _isSheetCommentsLoading
    ) { values ->
        val filter = values[0] as FeedFilterSelection
        @Suppress("UNCHECKED_CAST")
        val raw = values[1] as List<VideoItem>
        val loading = values[2] as Boolean
        val error = values[3] as String?
        val prefs = values[4] as UserPreferences
        @Suppress("UNCHECKED_CAST")
        val alerts = values[5] as List<VideoItem>
        val sheetVideo = values[6] as VideoItem?
        @Suppress("UNCHECKED_CAST")
        val comments = values[7] as List<CommentItem>
        val commentsLoading = values[8] as Boolean

        val filteredVideos = if (prefs.hideShorts) raw.filterNot { it.isShort } else raw

        FeedUiState(
            selectedFilter = filter,
            videos = filteredVideos,
            isLoading = loading,
            errorMessage = error,
            newUploadsAlertItems = alerts,
            commentsSheetVideo = sheetVideo,
            sheetComments = comments,
            isSheetCommentsLoading = commentsLoading
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), FeedUiState(isLoading = true))

    init {
        refreshFeed()
        viewModelScope.launch {
            var lastInstance = preferences.value.activeInstanceUrl
            var lastRegion = preferences.value.regionCode
            prefsDataStore.preferencesFlow.collect { prefs ->
                if (prefs.activeInstanceUrl != lastInstance || prefs.regionCode != lastRegion) {
                    lastInstance = prefs.activeInstanceUrl
                    lastRegion = prefs.regionCode
                    refreshFeed(forceRefresh = true)
                }
            }
        }
    }

    fun selectFilter(selection: FeedFilterSelection) {
        if (_selectedFilter.value == selection) return
        _selectedFilter.value = selection
        _rawVideos.value = emptyList()
        _errorMessage.value = null
        refreshFeed()
    }

    fun refreshFeed(forceRefresh: Boolean = false) {
        feedJob?.cancel()
        feedJob = viewModelScope.launch {
            _isLoading.value = true
            _errorMessage.value = null
            val prefs = prefsDataStore.preferencesFlow.first()

            when (val filter = _selectedFilter.value) {
                is FeedFilterSelection.Category -> {
                    if (filter.category == FeedCategory.SUBS) {
                        loadSubscriptionsFeed(channelIds = null, prefs = prefs)
                    } else {
                        val result = mediaRepository.getCategoryFeed(
                            category = filter.category,
                            baseUrl = prefs.activeInstanceUrl,
                            engine = prefs.activeBackendEngine,
                            regionCode = prefs.regionCode,
                            forceRefresh = forceRefresh
                        )
                        result.onSuccess { list ->
                            _rawVideos.value = list
                            _isLoading.value = false
                        }.onFailure { err ->
                            _rawVideos.value = emptyList()
                            _errorMessage.value = err.localizedMessage ?: "Failed to fetch feed from instance."
                            _isLoading.value = false
                        }
                    }
                }

                is FeedFilterSelection.FolderGroup -> {
                    val groups = libraryRepository.groupsWithChannelsFlow.first()
                    val targetIds = groups.firstOrNull { it.group.groupId == filter.groupId }
                        ?.channels?.map { it.channelId }.orEmpty()
                    loadSubscriptionsFeed(channelIds = targetIds, prefs = prefs)
                }

                is FeedFilterSelection.CustomFeed -> {
                    val entity = CustomFeedEntity(
                        feedId = filter.feedId,
                        name = filter.name,
                        keywords = filter.keywords,
                        channelIdsCsv = filter.channelIdsCsv
                    )
                    val result = mediaRepository.getCustomFeedVideos(
                        customFeed = entity,
                        regionCode = prefs.regionCode,
                        baseUrl = prefs.activeInstanceUrl,
                        engine = prefs.activeBackendEngine,
                        hideShorts = prefs.hideShorts
                    )
                    result.onSuccess { list ->
                        _rawVideos.value = list
                        _isLoading.value = false
                    }.onFailure { err ->
                        _rawVideos.value = emptyList()
                        _errorMessage.value = err.localizedMessage ?: "Could not load custom feed."
                        _isLoading.value = false
                    }
                }
            }
        }
    }

    suspend fun loadSubscriptionsFeed(channelIds: List<String>?, prefs: UserPreferences) {
        val allSubs = libraryRepository.subscriptionsFlow.first()
        val targetSubs = if (channelIds == null) allSubs else allSubs.filter { it.channelId in channelIds }

        if (targetSubs.isEmpty()) {
            _rawVideos.value = emptyList()
            _isLoading.value = false
            return
        }

        val fetched = coroutineScope {
            targetSubs.take(16).map { sub ->
                async {
                    mediaRepository.getChannelUploads(
                        channelId = sub.channelId,
                        baseUrl = prefs.activeInstanceUrl,
                        engine = prefs.activeBackendEngine,
                        hideShorts = prefs.hideShorts
                    ).map { item ->
                        if (item.channelAvatarUrl.isBlank() && sub.avatarUrl.isNotBlank()) {
                            item.copy(channelAvatarUrl = sub.avatarUrl)
                        } else item
                    }
                }
            }.awaitAll().flatten()
        }

        val sorted = fetched
            .distinctBy { it.videoId }
            .sortedByDescending { it.publishedEpochSec }
        _rawVideos.value = sorted
        _newUploads.value = sorted.take(5)
        _isLoading.value = false
        if (sorted.isEmpty()) {
            _errorMessage.value = "No videos could be loaded from subscribed channels on this instance."
        }
    }

    fun createCustomFeed(name: String, keywords: String, channelIds: List<String>) {
        viewModelScope.launch {
            val id = libraryRepository.createCustomFeed(name, keywords, channelIds)
            if (id > 0L) {
                selectFilter(
                    FeedFilterSelection.CustomFeed(
                        feedId = id,
                        name = name.trim(),
                        keywords = keywords.trim(),
                        channelIdsCsv = channelIds.joinToString(",")
                    )
                )
            }
        }
    }

    fun deleteCustomFeed(feedId: Long) {
        viewModelScope.launch {
            libraryRepository.deleteCustomFeed(feedId)
            val current = _selectedFilter.value
            if (current is FeedFilterSelection.CustomFeed && current.feedId == feedId) {
                selectFilter(FeedFilterSelection.Category(FeedCategory.HOME))
            }
        }
    }

    fun switchToNextHealthyInstanceAndRetry() {
        viewModelScope.launch {
            mediaRepository.clearCache()
            val currentUrl = preferences.value.activeInstanceUrl
            val list = instances.value
            val currentIndex = list.indexOfFirst { it.baseUrl == currentUrl }
            val next = if (list.isNotEmpty()) {
                list[(currentIndex + 1).coerceAtLeast(0) % list.size]
            } else null
            if (next != null) {
                prefsDataStore.setActiveInstance(next.baseUrl, next.backendEngine)
            }
            refreshFeed(forceRefresh = true)
        }
    }

    fun switchInstance(instance: InstanceConfig) {
        viewModelScope.launch {
            mediaRepository.clearCache()
            prefsDataStore.setActiveInstance(instance.baseUrl, instance.backendEngine)
        }
    }

    fun toggleFavorite(video: VideoItem) {
        viewModelScope.launch { libraryRepository.toggleFavoriteVideo(video) }
    }

    fun toggleVideoInPlaylist(playlistId: Long, video: VideoItem) {
        viewModelScope.launch { libraryRepository.toggleVideoInPlaylist(playlistId, video) }
    }

    fun createPlaylist(name: String) {
        viewModelScope.launch { libraryRepository.createPlaylist(name) }
    }

    fun createFolderGroup(name: String) {
        viewModelScope.launch { libraryRepository.createFolderGroup(name) }
    }

    fun toggleSubscriptionForVideo(video: VideoItem) {
        if (video.channelId.isBlank()) return
        viewModelScope.launch {
            libraryRepository.toggleSubscription(
                channelId = video.channelId,
                name = video.channelName,
                handle = video.channelHandle,
                avatarUrl = video.channelAvatarUrl
            )
        }
    }

    fun openCommentsSheet(video: VideoItem) {
        _commentsSheetVideo.value = video
        _sheetComments.value = emptyList()
        viewModelScope.launch {
            _isSheetCommentsLoading.value = true
            val prefs = preferences.value
            val result = mediaRepository.getComments(video.videoId, prefs.activeInstanceUrl, prefs.activeBackendEngine)
            _sheetComments.value = result.getOrDefault(emptyList())
            _isSheetCommentsLoading.value = false
        }
    }

    fun closeCommentsSheet() {
        _commentsSheetVideo.value = null
        _sheetComments.value = emptyList()
    }
}
