package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.FreeTubeApplication
import com.example.data.local.CustomFeedEntity
import com.example.data.local.FolderGroupWithChannels
import com.example.data.local.PlaylistWithItems
import com.example.data.local.SubscriptionEntity
import com.example.data.local.WatchHistoryEntity
import com.example.data.model.SubscriptionSortOrder
import com.example.data.model.VideoItem
import com.example.data.remote.Formatters
import com.example.playback.PlaybackQueueUtils
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class LibraryViewModel(application: Application) : AndroidViewModel(application) {
    private val container = (application as FreeTubeApplication).container
    private val libraryRepository = container.libraryRepository
    private val mediaRepository = container.mediaRepository
    private val prefsDataStore = container.preferencesDataStore

    private val _subscriptionSortOrder = MutableStateFlow(SubscriptionSortOrder.LATEST_UPLOAD)
    val subscriptionSortOrder: StateFlow<SubscriptionSortOrder> = _subscriptionSortOrder.asStateFlow()

    private val _showInactiveOnly = MutableStateFlow(false)
    val showInactiveOnly: StateFlow<Boolean> = _showInactiveOnly.asStateFlow()

    private val _isRefreshingSubsActivity = MutableStateFlow(false)
    val isRefreshingSubsActivity: StateFlow<Boolean> = _isRefreshingSubsActivity.asStateFlow()

    val playlistsWithItems: StateFlow<List<PlaylistWithItems>> = libraryRepository.playlistsWithItemsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val watchHistory: StateFlow<List<WatchHistoryEntity>> = libraryRepository.watchHistoryFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val subscriptions: StateFlow<List<SubscriptionEntity>> = libraryRepository.subscriptionsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val sortedSubscriptions: StateFlow<List<SubscriptionEntity>> = combine(
        subscriptions,
        _subscriptionSortOrder,
        _showInactiveOnly
    ) { subs, order, inactiveOnly ->
        PlaybackQueueUtils.sortAndFilterSubscriptions(subs, order, inactiveOnly)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val customFeeds: StateFlow<List<CustomFeedEntity>> = libraryRepository.customFeedsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val groupsWithChannels: StateFlow<List<FolderGroupWithChannels>> = libraryRepository.groupsWithChannelsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun setSubscriptionSortOrder(order: SubscriptionSortOrder) {
        _subscriptionSortOrder.value = order
    }

    fun setShowInactiveOnly(inactiveOnly: Boolean) {
        _showInactiveOnly.value = inactiveOnly
    }

    fun refreshSubscriptionsActivity() {
        if (_isRefreshingSubsActivity.value) return
        viewModelScope.launch {
            _isRefreshingSubsActivity.value = true
            runCatching {
                val prefs = prefsDataStore.preferencesFlow.first()
                val subs = libraryRepository.subscriptionsFlow.first()
                coroutineScope {
                    subs.take(24).map { sub ->
                        async {
                            mediaRepository.getChannelUploads(
                                channelId = sub.channelId,
                                baseUrl = prefs.activeInstanceUrl,
                                engine = prefs.activeBackendEngine,
                                hideShorts = false
                            )
                        }
                    }.awaitAll()
                }
            }
            _isRefreshingSubsActivity.value = false
        }
    }

    fun createCustomFeed(name: String, keywords: String, channelIds: List<String>) {
        viewModelScope.launch { libraryRepository.createCustomFeed(name, keywords, channelIds) }
    }

    fun deleteCustomFeed(feedId: Long) {
        viewModelScope.launch { libraryRepository.deleteCustomFeed(feedId) }
    }

    fun observePlaylist(playlistId: Long): Flow<PlaylistWithItems?> =
        libraryRepository.observePlaylistWithItems(playlistId)

    fun createPlaylist(name: String) {
        viewModelScope.launch { libraryRepository.createPlaylist(name) }
    }

    fun renamePlaylist(playlistId: Long, newName: String) {
        viewModelScope.launch { libraryRepository.renamePlaylist(playlistId, newName) }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch { libraryRepository.deletePlaylist(playlistId) }
    }

    fun removeFromPlaylist(playlistId: Long, video: VideoItem) {
        viewModelScope.launch { libraryRepository.toggleVideoInPlaylist(playlistId, video) }
    }

    fun removeHistoryItem(videoId: String) {
        viewModelScope.launch { libraryRepository.removeHistoryItem(videoId) }
    }

    fun clearWatchHistory() {
        viewModelScope.launch { libraryRepository.clearWatchHistory() }
    }

    fun createFolderGroup(name: String) {
        viewModelScope.launch { libraryRepository.createFolderGroup(name) }
    }

    fun deleteFolderGroup(groupId: Long) {
        viewModelScope.launch { libraryRepository.deleteFolderGroup(groupId) }
    }

    fun assignChannelToGroup(channelId: String, groupId: Long, assign: Boolean) {
        viewModelScope.launch { libraryRepository.toggleChannelGroupMembership(channelId, groupId, assign) }
    }

    fun unsubscribe(sub: SubscriptionEntity) {
        viewModelScope.launch {
            libraryRepository.toggleSubscription(
                channelId = sub.channelId,
                name = sub.name,
                handle = sub.handle,
                avatarUrl = sub.avatarUrl
            )
        }
    }

    fun historyEntityToVideoItem(entry: WatchHistoryEntity): VideoItem = VideoItem(
        videoId = entry.videoId,
        title = entry.title,
        channelId = entry.channelId,
        channelName = entry.channelName,
        channelHandle = entry.channelHandle.ifBlank { Formatters.formatHandle(entry.channelName, entry.channelId) },
        channelAvatarUrl = entry.channelAvatarUrl,
        thumbnailUrl = entry.thumbnailUrl,
        durationSeconds = entry.durationSeconds,
        durationFormatted = Formatters.formatDuration(entry.durationSeconds),
        watchedPositionMs = entry.watchedPositionMs
    )
}
