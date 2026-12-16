package com.example.ui.viewmodel

import android.app.Application
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.FreeTubeApplication
import com.example.data.local.FolderGroupEntity
import com.example.data.model.ChannelDetail
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class ChannelUiState(
    val detail: ChannelDetail? = null,
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

class ChannelViewModel(application: Application) : AndroidViewModel(application) {
    private val container = (application as FreeTubeApplication).container
    private val mediaRepository = container.mediaRepository
    private val libraryRepository = container.libraryRepository
    private val prefsDataStore = container.preferencesDataStore

    private val _uiState = MutableStateFlow(ChannelUiState())
    val uiState: StateFlow<ChannelUiState> = _uiState.asStateFlow()

    val folderGroups: StateFlow<List<FolderGroupEntity>> = libraryRepository.folderGroupsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun observeIsSubscribed(channelId: String): StateFlow<Boolean> =
        libraryRepository.observeIsSubscribed(channelId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    fun observeAssignedGroups(channelId: String): StateFlow<Set<Long>> =
        libraryRepository.observeGroupIdsForChannel(channelId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    fun loadChannel(channelId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val prefs = prefsDataStore.preferencesFlow.first()
            val result = mediaRepository.getChannelDetail(
                channelId = channelId,
                baseUrl = prefs.activeInstanceUrl,
                engine = prefs.activeBackendEngine
            )
            result.onSuccess { detail ->
                val filteredVideos = if (prefs.hideShorts) detail.videos.filterNot { it.isShort } else detail.videos
                _uiState.update {
                    it.copy(
                        detail = detail.copy(videos = filteredVideos),
                        isLoading = false,
                        errorMessage = null
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = err.localizedMessage ?: "Failed to load channel from active instance."
                    )
                }
            }
        }
    }

    fun toggleSubscription() {
        val detail = _uiState.value.detail ?: return
        viewModelScope.launch {
            libraryRepository.toggleSubscription(
                channelId = detail.channelId,
                name = detail.name,
                handle = detail.handle,
                avatarUrl = detail.avatarUrl,
                subscriberCountText = detail.subscriberCountText
            )
        }
    }

    fun toggleGroupMembership(channelId: String, groupId: Long, assign: Boolean) {
        viewModelScope.launch {
            libraryRepository.toggleChannelGroupMembership(channelId, groupId, assign)
        }
    }
}
