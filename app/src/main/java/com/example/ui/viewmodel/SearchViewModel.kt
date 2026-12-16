package com.example.ui.viewmodel

import android.app.Application
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.FreeTubeApplication
import com.example.data.model.ChannelSummary
import com.example.data.model.FeedCategory
import com.example.data.model.SearchFilterType
import com.example.data.model.VideoItem
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class ExploreCategoryTab(val label: String, val feedCategory: FeedCategory) {
    TREND("Trend", FeedCategory.HOME),
    MUSIC("Music", FeedCategory.MUSIC),
    GAMING("Gaming", FeedCategory.GAMING),
    LEARNING("Learning", FeedCategory.PODCASTS)
}

enum class ExploreSortOrder(val label: String) {
    MOST_VIEWS("Most views"),
    NEWEST("Newest"),
    RELEVANCE("Relevance")
}

enum class ExploreDateFilter(val label: String) {
    ANY("All"),
    RECENT("Recent")
}

@Immutable
data class SearchUiState(
    val query: String = "",
    val filter: SearchFilterType = SearchFilterType.ALL,
    val exploreTab: ExploreCategoryTab = ExploreCategoryTab.TREND,
    val sortOrder: ExploreSortOrder = ExploreSortOrder.MOST_VIEWS,
    val dateFilter: ExploreDateFilter = ExploreDateFilter.ANY,
    val suggestions: List<String> = emptyList(),
    val exploreVideos: List<VideoItem> = emptyList(),
    val isExploreLoading: Boolean = false,
    val videos: List<VideoItem> = emptyList(),
    val channels: List<ChannelSummary> = emptyList(),
    val isLoading: Boolean = false,
    val hasSearched: Boolean = false,
    val errorMessage: String? = null
)

class SearchViewModel(application: Application) : AndroidViewModel(application) {
    private val container = (application as FreeTubeApplication).container
    private val mediaRepository = container.mediaRepository
    private val libraryRepository = container.libraryRepository
    private val prefsDataStore = container.preferencesDataStore

    private val _uiState = MutableStateFlow(SearchUiState())
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    val recentSearches: StateFlow<List<String>> = libraryRepository.recentSearchesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val subscribedChannelIds: StateFlow<Set<String>> = libraryRepository.subscriptionsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
        .let { flow ->
            MutableStateFlow<Set<String>>(emptySet()).also { out ->
                viewModelScope.launch {
                    flow.collect { list -> out.value = list.map { it.channelId }.toSet() }
                }
            }
        }

    private var suggestionJob: Job? = null
    private var searchJob: Job? = null
    private var exploreJob: Job? = null

    init {
        loadExploreTab(ExploreCategoryTab.TREND)
        viewModelScope.launch {
            var lastRegion = prefsDataStore.preferencesFlow.first().regionCode
            prefsDataStore.preferencesFlow.collect { prefs ->
                if (prefs.regionCode != lastRegion) {
                    lastRegion = prefs.regionCode
                    if (_uiState.value.hasSearched && _uiState.value.query.isNotBlank()) {
                        executeSearch(_uiState.value.query)
                    } else {
                        loadExploreTab(_uiState.value.exploreTab)
                    }
                }
            }
        }
    }

    fun selectExploreTab(tab: ExploreCategoryTab) {
        if (_uiState.value.exploreTab == tab && _uiState.value.exploreVideos.isNotEmpty()) {
            _uiState.update { it.copy(hasSearched = false, query = "", suggestions = emptyList()) }
            return
        }
        _uiState.update { it.copy(exploreTab = tab, hasSearched = false, query = "", suggestions = emptyList()) }
        loadExploreTab(tab)
    }

    fun loadExploreTab(tab: ExploreCategoryTab = _uiState.value.exploreTab) {
        exploreJob?.cancel()
        exploreJob = viewModelScope.launch {
            _uiState.update { it.copy(isExploreLoading = true) }
            val prefs = prefsDataStore.preferencesFlow.first()
            val result = kotlinx.coroutines.withTimeoutOrNull(14_000L) {
                mediaRepository.getCategoryFeed(
                    category = tab.feedCategory,
                    baseUrl = prefs.activeInstanceUrl,
                    engine = prefs.activeBackendEngine,
                    regionCode = prefs.regionCode
                )
            }
            val raw = result?.getOrNull().orEmpty()
            val filtered = if (prefs.hideShorts) raw.filterNot { it.isShort } else raw
            _uiState.update {
                it.copy(
                    exploreVideos = applySortAndDate(filtered, it.sortOrder, it.dateFilter),
                    isExploreLoading = false
                )
            }
        }
    }

    fun setSortOrder(order: ExploreSortOrder) {
        _uiState.update {
            it.copy(
                sortOrder = order,
                exploreVideos = applySortAndDate(it.exploreVideos, order, it.dateFilter),
                videos = applySortAndDate(it.videos, order, it.dateFilter)
            )
        }
    }

    fun setDateFilter(dateFilter: ExploreDateFilter) {
        _uiState.update { it.copy(dateFilter = dateFilter) }
        if (_uiState.value.hasSearched && _uiState.value.query.isNotBlank()) {
            executeSearch(_uiState.value.query)
        } else {
            loadExploreTab(_uiState.value.exploreTab)
        }
    }

    private fun applySortAndDate(
        list: List<VideoItem>,
        sort: ExploreSortOrder,
        dateFilter: ExploreDateFilter
    ): List<VideoItem> {
        val dateFiltered = if (dateFilter == ExploreDateFilter.RECENT) {
            list.filter {
                it.publishedText.contains("hour", ignoreCase = true) ||
                    it.publishedText.contains("day", ignoreCase = true) ||
                    it.publishedText.contains("h ago", ignoreCase = true) ||
                    it.publishedText.contains("d ago", ignoreCase = true) ||
                    it.publishedText.contains("week", ignoreCase = true) ||
                    it.publishedText.isBlank()
            }.ifEmpty { list }
        } else list

        return when (sort) {
            ExploreSortOrder.MOST_VIEWS -> dateFiltered.sortedByDescending { it.viewsCount }
            ExploreSortOrder.NEWEST -> dateFiltered.sortedByDescending { it.publishedEpochSec }
            ExploreSortOrder.RELEVANCE -> dateFiltered
        }
    }

    fun onQueryChange(newQuery: String) {
        if (newQuery == _uiState.value.query) return
        _uiState.update { it.copy(query = newQuery, hasSearched = false, errorMessage = null) }
        suggestionJob?.cancel()
        if (newQuery.isBlank()) {
            _uiState.update { it.copy(suggestions = emptyList()) }
            return
        }
        suggestionJob = viewModelScope.launch {
            delay(250L)
            val prefs = prefsDataStore.preferencesFlow.first()
            val list = kotlinx.coroutines.withTimeoutOrNull(6_000L) {
                mediaRepository.getSuggestions(
                    query = newQuery,
                    baseUrl = prefs.activeInstanceUrl,
                    engine = prefs.activeBackendEngine
                )
            }.orEmpty()
            _uiState.update { it.copy(suggestions = list.take(8)) }
        }
    }

    fun selectFilter(filter: SearchFilterType) {
        _uiState.update { it.copy(filter = filter) }
        if (_uiState.value.query.isNotBlank() && _uiState.value.hasSearched) {
            executeSearch(_uiState.value.query)
        }
    }

    fun executeSearch(queryOverride: String? = null) {
        val target = (queryOverride ?: _uiState.value.query).trim()
        if (target.isBlank()) return
        suggestionJob?.cancel()
        searchJob?.cancel()
        _uiState.update {
            it.copy(
                query = target,
                isLoading = true,
                hasSearched = true,
                suggestions = emptyList(),
                errorMessage = null
            )
        }

        searchJob = viewModelScope.launch {
            try {
                val prefs = prefsDataStore.preferencesFlow.first()
                libraryRepository.recordSearch(target)
                val result = kotlinx.coroutines.withTimeoutOrNull(18_000L) {
                    mediaRepository.search(
                        query = target,
                        filter = _uiState.value.filter,
                        baseUrl = prefs.activeInstanceUrl,
                        engine = prefs.activeBackendEngine,
                        regionCode = prefs.regionCode
                    )
                }

                if (result == null) {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = "Search timed out. Check connection or switch engine."
                        )
                    }
                    return@launch
                }

                result.onSuccess { bundle ->
                    val filteredVideos = if (prefs.hideShorts) {
                        bundle.videos.filterNot { it.isShort }
                    } else bundle.videos
                    val sortedVideos = applySortAndDate(
                        filteredVideos,
                        _uiState.value.sortOrder,
                        _uiState.value.dateFilter
                    )
                    _uiState.update {
                        it.copy(
                            videos = sortedVideos,
                            channels = bundle.channels,
                            isLoading = false,
                            errorMessage = null
                        )
                    }
                }.onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = err.localizedMessage ?: "Search failed on active engine."
                        )
                    }
                }
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = e.localizedMessage ?: "Search failed unexpectedly."
                    )
                }
            } finally {
                if (_uiState.value.isLoading) {
                    _uiState.update { it.copy(isLoading = false) }
                }
            }
        }
    }

    fun toggleChannelSubscription(channel: ChannelSummary) {
        viewModelScope.launch {
            libraryRepository.toggleSubscription(
                channelId = channel.channelId,
                name = channel.name,
                handle = channel.handle,
                avatarUrl = channel.avatarUrl,
                subscriberCountText = channel.subscriberCountText
            )
        }
    }

    fun deleteRecentSearch(query: String) {
        viewModelScope.launch { libraryRepository.deleteSearch(query) }
    }

    fun clearRecentSearches() {
        viewModelScope.launch { libraryRepository.clearSearchHistory() }
    }
}
