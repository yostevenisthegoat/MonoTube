package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.annotation.OptIn
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import com.example.FreeTubeApplication
import com.example.data.model.CommentItem
import com.example.data.model.CustomPlayMode
import com.example.data.model.DanmakuMessage
import com.example.data.model.SponsorAction
import com.example.data.model.SponsorSegment
import com.example.data.model.StreamSource
import com.example.data.model.UserPreferences
import com.example.data.model.VideoDetail
import com.example.data.model.VideoItem
import com.example.data.remote.StreamHeaderHelper
import com.example.playback.PlaybackHolder
import com.example.playback.PlaybackQueueUtils
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@Immutable
data class PlaybackProgress(
    val positionMs: Long = 0L,
    val durationMs: Long = 0L
)

@Immutable
data class PlayerUiState(
    val activeVideo: VideoItem? = null,
    val videoDetail: VideoDetail? = null,
    val isExpanded: Boolean = false,
    val isInAppFloatingOverlay: Boolean = false,
    val isFullscreen: Boolean = false,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val playbackSpeed: Float = 1.0f,
    val availableSources: List<StreamSource> = emptyList(),
    val selectedSource: StreamSource? = null,
    val sponsorSegments: List<SponsorSegment> = emptyList(),
    val activeManualSegment: SponsorSegment? = null,
    val lastAutoSkippedSegment: SponsorSegment? = null,
    val queue: List<VideoItem> = emptyList(),
    val comments: List<CommentItem> = emptyList(),
    val isCommentsLoading: Boolean = false,
    val isSubscribed: Boolean = false,
    val usePrivacyEmbedFallback: Boolean = false,
    val proxyEmbedUrls: List<String> = emptyList(),
    val sleepTimerRemainingSec: Long? = null,
    val sleepAtEndOfVideo: Boolean = false,
    val danmakuMessages: List<DanmakuMessage> = emptyList(),
    val shortsVideos: List<VideoItem> = emptyList(),
    val isShortsLoading: Boolean = false,
    val shortsError: String? = null
)

class PlayerViewModel(application: Application) : AndroidViewModel(application) {
    private val container = (application as FreeTubeApplication).container
    private val mediaRepository = container.mediaRepository
    private val sponsorBlockRepository = container.sponsorBlockRepository
    private val libraryRepository = container.libraryRepository
    private val prefsDataStore = container.preferencesDataStore

    val userPreferences: StateFlow<UserPreferences> = prefsDataStore.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, UserPreferences())

    private val _uiState = MutableStateFlow(PlayerUiState())
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    private val _progressState = MutableStateFlow(PlaybackProgress())
    val progressState: StateFlow<PlaybackProgress> = _progressState.asStateFlow()

    val favoriteVideoIds: StateFlow<Set<String>> = libraryRepository.favoriteVideoIdsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    val savedVideoIds: StateFlow<Set<String>> = libraryRepository.savedVideoIdsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    private val suppressedSegmentUuids = mutableSetOf<String>()
    private val failedSourceUrls = mutableSetOf<String>()
    private var loadJob: Job? = null
    private var commentsJob: Job? = null
    private var subscriptionObserveJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var shortsJob: Job? = null
    private var lastHistorySaveMs = 0L

    val exoPlayer: ExoPlayer = PlaybackHolder.getOrCreatePlayer(application)

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _uiState.update { it.copy(isPlaying = isPlaying) }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val buffering = playbackState == Player.STATE_BUFFERING
            val duration = exoPlayer.duration.takeIf { it > 0L }
                ?: (_uiState.value.activeVideo?.durationSeconds?.times(1000L) ?: 0L)

            if (duration > 0L) {
                _progressState.update { it.copy(durationMs = duration) }
            }
            _uiState.update {
                it.copy(
                    isBuffering = buffering,
                    isLoading = if (playbackState == Player.STATE_READY) false else it.isLoading
                )
            }
            if (playbackState == Player.STATE_ENDED) {
                if (_uiState.value.sleepAtEndOfVideo) {
                    _uiState.update { it.copy(sleepAtEndOfVideo = false, sleepTimerRemainingSec = null) }
                    exoPlayer.pause()
                } else {
                    val mode = userPreferences.value.customPlayMode
                    when (mode) {
                        CustomPlayMode.LOOP_ONE, CustomPlayMode.AUDIO_BG -> {
                            exoPlayer.seekTo(0L)
                            exoPlayer.playWhenReady = true
                        }
                        else -> advanceToNextInQueue()
                    }
                }
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            val currentSource = _uiState.value.selectedSource
            if (currentSource != null) {
                failedSourceUrls.add(currentSource.url)
            }

            val nextCandidate = _uiState.value.availableSources.firstOrNull { candidate ->
                candidate.url !in failedSourceUrls && !candidate.isAudioOnly
            } ?: _uiState.value.availableSources.firstOrNull { it.url !in failedSourceUrls }

            if (nextCandidate != null) {
                val resumeMs = _progressState.value.positionMs.coerceAtLeast(0L)
                _uiState.update { it.copy(selectedSource = nextCandidate, errorMessage = null, isBuffering = true) }
                startPlayback(nextCandidate, resumeMs, _uiState.value.playbackSpeed)
            } else {
                switchToEmbedFallback()
            }
        }
    }

    init {
        exoPlayer.addListener(playerListener)
        startPositionAndSponsorBlockLoop()
        viewModelScope.launch {
            prefsDataStore.preferencesFlow.collect { prefs ->
                applyAudioOnlyParameters(prefs.audioOnlyMode)
                applyPlayModeToPlayer(prefs.customPlayMode)
            }
        }
    }

    private fun applyAudioOnlyParameters(audioOnly: Boolean) {
        val currentDisabled = exoPlayer.trackSelectionParameters.disabledTrackTypes.contains(C.TRACK_TYPE_VIDEO)
        if (currentDisabled != audioOnly) {
            exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                .buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, audioOnly)
                .build()
        }
    }

    private fun applyPlayModeToPlayer(mode: CustomPlayMode) {
        exoPlayer.repeatMode = when (mode) {
            CustomPlayMode.LOOP_ONE, CustomPlayMode.AUDIO_BG -> Player.REPEAT_MODE_ONE
            CustomPlayMode.LOOP_QUEUE -> Player.REPEAT_MODE_OFF
            CustomPlayMode.SHUFFLE_QUEUE -> Player.REPEAT_MODE_OFF
            CustomPlayMode.NORMAL -> Player.REPEAT_MODE_OFF
        }
        exoPlayer.shuffleModeEnabled = mode == CustomPlayMode.SHUFFLE_QUEUE
    }

    private fun startPositionAndSponsorBlockLoop() {
        viewModelScope.launch {
            while (isActive) {
                val active = _uiState.value.activeVideo
                if (active != null &&
                    !_uiState.value.usePrivacyEmbedFallback &&
                    exoPlayer.playbackState != Player.STATE_IDLE
                ) {
                    val posMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                    val durMs = exoPlayer.duration.takeIf { it > 0L } ?: _progressState.value.durationMs
                    _progressState.value = PlaybackProgress(positionMs = posMs, durationMs = durMs)

                    if (exoPlayer.isPlaying) {
                        evaluateSponsorBlock(posMs)
                        if (!userPreferences.value.pauseWatchHistory && kotlin.math.abs(posMs - lastHistorySaveMs) >= 5_000L) {
                            lastHistorySaveMs = posMs
                            libraryRepository.updateWatchPosition(active.videoId, posMs)
                        }
                    }
                }
                delay(250L)
            }
        }
    }

    private fun evaluateSponsorBlock(posMs: Long) {
        val prefs = userPreferences.value
        if (!prefs.sponsorBlockEnabled) {
            if (_uiState.value.activeManualSegment != null) {
                _uiState.update { it.copy(activeManualSegment = null) }
            }
            return
        }
        val posSec = posMs / 1000f
        val segments = _uiState.value.sponsorSegments
        val hit = segments.firstOrNull { seg ->
            posSec >= seg.startSec && posSec < (seg.endSec - 0.35f) && seg.uuid !in suppressedSegmentUuids
        }

        if (hit == null) {
            if (_uiState.value.activeManualSegment != null) {
                _uiState.update { it.copy(activeManualSegment = null) }
            }
            return
        }

        val action = prefs.sponsorCategoryRules[hit.category] ?: hit.category.defaultAction
        when (action) {
            SponsorAction.AUTO_SKIP -> {
                suppressedSegmentUuids.add(hit.uuid)
                val targetMs = (hit.endSec * 1000L).toLong()
                exoPlayer.seekTo(targetMs)
                _progressState.update { it.copy(positionMs = targetMs) }
                _uiState.update {
                    it.copy(
                        lastAutoSkippedSegment = hit,
                        activeManualSegment = null
                    )
                }
                viewModelScope.launch {
                    delay(4500L)
                    _uiState.update { state ->
                        if (state.lastAutoSkippedSegment?.uuid == hit.uuid) {
                            state.copy(lastAutoSkippedSegment = null)
                        } else state
                    }
                }
            }
            SponsorAction.MANUAL_BUTTON -> {
                if (_uiState.value.activeManualSegment?.uuid != hit.uuid) {
                    _uiState.update { it.copy(activeManualSegment = hit) }
                }
            }
            SponsorAction.OFF -> Unit
        }
    }

    fun skipManualSegment() {
        val seg = _uiState.value.activeManualSegment ?: return
        suppressedSegmentUuids.add(seg.uuid)
        val targetMs = (seg.endSec * 1000L).toLong()
        exoPlayer.seekTo(targetMs)
        _progressState.update { it.copy(positionMs = targetMs) }
        _uiState.update { it.copy(activeManualSegment = null, lastAutoSkippedSegment = seg) }
    }

    fun unskipLastSegment() {
        val seg = _uiState.value.lastAutoSkippedSegment ?: return
        suppressedSegmentUuids.add(seg.uuid)
        val targetMs = (seg.startSec * 1000L).toLong()
        exoPlayer.seekTo(targetMs)
        _progressState.update { it.copy(positionMs = targetMs) }
        _uiState.update { it.copy(lastAutoSkippedSegment = null) }
    }

    fun playVideo(
        video: VideoItem,
        newQueue: List<VideoItem> = emptyList(),
        openExpanded: Boolean = true
    ) {
        suppressedSegmentUuids.clear()
        failedSourceUrls.clear()
        lastHistorySaveMs = 0L
        exoPlayer.stop()
        exoPlayer.clearMediaItems()

        val initialQueue = if (newQueue.isNotEmpty()) {
            newQueue
        } else {
            val currentQ = _uiState.value.queue
            if (currentQ.any { it.videoId == video.videoId }) currentQ else listOf(video) + currentQ
        }
        _progressState.value = PlaybackProgress(
            positionMs = video.watchedPositionMs,
            durationMs = video.durationSeconds * 1000L
        )

        _uiState.update {
            it.copy(
                activeVideo = video,
                videoDetail = null,
                isExpanded = openExpanded,
                isInAppFloatingOverlay = if (openExpanded) false else it.isInAppFloatingOverlay,
                isLoading = true,
                isBuffering = false,
                errorMessage = null,
                availableSources = emptyList(),
                selectedSource = null,
                sponsorSegments = emptyList(),
                activeManualSegment = null,
                lastAutoSkippedSegment = null,
                queue = initialQueue,
                comments = emptyList(),
                danmakuMessages = emptyList(),
                usePrivacyEmbedFallback = false,
                proxyEmbedUrls = emptyList()
            )
        }

        observeChannelSubscription(video.channelId)

        loadJob?.cancel()
        commentsJob?.cancel()
        loadJob = viewModelScope.launch {
            val prefs = prefsDataStore.preferencesFlow.first()
            if (prefs.backgroundPlayEnabled) {
                PlaybackHolder.startServiceIfNeeded(getApplication())
            }
            if (!prefs.pauseWatchHistory) {
                libraryRepository.recordWatchHistory(video)
            }
            val savedPosition = libraryRepository.getSavedWatchPosition(video.videoId)

            val detailDeferred = async {
                mediaRepository.getVideoDetail(
                    videoId = video.videoId,
                    baseUrl = prefs.activeInstanceUrl,
                    engine = prefs.activeBackendEngine,
                    regionCode = prefs.regionCode
                )
            }
            val sponsorDeferred = async {
                if (prefs.sponsorBlockEnabled) {
                    sponsorBlockRepository.fetchSegments(video.videoId)
                } else emptyList()
            }

            val detailResult = detailDeferred.await()
            val segments = sponsorDeferred.await()

            detailResult.onSuccess { detail ->
                val sources = buildList {
                    addAll(detail.videoStreams)
                    if (!detail.hlsUrl.isNullOrBlank()) {
                        add(
                            StreamSource(
                                url = detail.hlsUrl,
                                qualityLabel = "Auto (HLS)",
                                height = 1080,
                                mimeType = "application/x-mpegURL",
                                isAdaptiveManifest = true,
                                userAgent = detail.userAgent
                            )
                        )
                    }
                    if (detail.audioStreams.isNotEmpty()) {
                        addAll(detail.videoOnlyStreams)
                    }
                    if (!detail.dashUrl.isNullOrBlank()) {
                        add(
                            StreamSource(
                                url = detail.dashUrl,
                                qualityLabel = "Auto (DASH)",
                                height = 1080,
                                mimeType = "application/dash+xml",
                                isAdaptiveManifest = true,
                                userAgent = detail.userAgent
                            )
                        )
                    }
                    detail.audioStreams.forEach { audio ->
                        add(audio.copy(qualityLabel = "Audio Only (${audio.qualityLabel})"))
                    }
                }

                val preferred = if (prefs.audioOnlyMode) {
                    sources.firstOrNull { it.isAudioOnly }
                        ?: sources.firstOrNull { !it.isVideoOnly && !it.isAdaptiveManifest }
                        ?: sources.firstOrNull()
                } else {
                    sources.firstOrNull { !it.isAudioOnly && !it.isVideoOnly && !it.isAdaptiveManifest && it.height <= prefs.preferredQualityHeight }
                        ?: sources.firstOrNull { !it.isAudioOnly && it.height <= prefs.preferredQualityHeight }
                        ?: sources.firstOrNull { it.isAdaptiveManifest }
                        ?: sources.firstOrNull { !it.isAudioOnly }
                        ?: sources.firstOrNull()
                }

                val mergedQueue = if (newQueue.isEmpty() && _uiState.value.queue.size <= 1 && detail.relatedVideos.isNotEmpty()) {
                    (listOf(video) + detail.relatedVideos).distinctBy { it.videoId }
                } else _uiState.value.queue

                if (detail.durationSeconds > 0L) {
                    _progressState.update { it.copy(durationMs = detail.durationSeconds * 1000L) }
                }

                if (preferred == null) {
                    val embeds = mediaRepository.getInvidiousProxyEmbedUrls(video.videoId)
                    _uiState.update {
                        it.copy(
                            videoDetail = detail,
                            sponsorSegments = segments,
                            queue = mergedQueue,
                            isLoading = false,
                            errorMessage = null,
                            proxyEmbedUrls = embeds,
                            usePrivacyEmbedFallback = true
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            videoDetail = detail,
                            availableSources = sources,
                            selectedSource = preferred,
                            sponsorSegments = segments,
                            queue = mergedQueue,
                            isLoading = false,
                            errorMessage = null,
                            usePrivacyEmbedFallback = false
                        )
                    }

                    val resumeMs = if (savedPosition > 3_000L &&
                        detail.durationSeconds > 15L &&
                        savedPosition < (detail.durationSeconds * 1000L - 10_000L)
                    ) {
                        savedPosition
                    } else 0L

                    startPlayback(preferred, resumeMs, prefs.defaultPlaybackSpeed)
                }

                if (!prefs.hideComments || prefs.danmakuEnabled) {
                    loadComments(video.videoId)
                }
            }.onFailure {
                val embeds = mediaRepository.getInvidiousProxyEmbedUrls(video.videoId)
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        sponsorSegments = segments,
                        errorMessage = null,
                        proxyEmbedUrls = embeds,
                        usePrivacyEmbedFallback = true
                    )
                }
                if (!prefs.hideComments || prefs.danmakuEnabled) {
                    loadComments(video.videoId)
                }
            }
        }
    }

    private fun createHttpDataSourceFactory(url: String, explicitUa: String?): DefaultHttpDataSource.Factory {
        val (ua, extraHeaders) = StreamHeaderHelper.resolveHeadersForStream(url, explicitUa)
        return DefaultHttpDataSource.Factory()
            .setUserAgent(ua)
            .setDefaultRequestProperties(extraHeaders)
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(10_000)
            .setReadTimeoutMs(15_000)
    }

    @OptIn(UnstableApi::class)
    private fun startPlayback(source: StreamSource, seekMs: Long, speed: Float) {
        val active = _uiState.value.activeVideo
        val detail = _uiState.value.videoDetail
        val metadata = MediaMetadata.Builder()
            .setTitle(detail?.title?.ifBlank { active?.title } ?: active?.title ?: "Monotube")
            .setArtist(detail?.channelName?.ifBlank { active?.channelName } ?: active?.channelName ?: "")
            .apply {
                val art = detail?.thumbnailUrl?.ifBlank { active?.thumbnailUrl } ?: active?.thumbnailUrl
                if (!art.isNullOrBlank()) {
                    setArtworkUri(Uri.parse(art))
                }
            }
            .build()

        val mediaItem = MediaItem.Builder()
            .setUri(source.url)
            .setMediaMetadata(metadata)
            .build()

        val videoDsFactory = createHttpDataSourceFactory(source.url, source.userAgent)
        val bestAudio = detail?.audioStreams?.firstOrNull()
        if (source.isVideoOnly && bestAudio != null && !userPreferences.value.audioOnlyMode) {
            val audioDsFactory = createHttpDataSourceFactory(bestAudio.url, bestAudio.userAgent)
            val videoSource = ProgressiveMediaSource.Factory(videoDsFactory).createMediaSource(mediaItem)
            val audioSource = ProgressiveMediaSource.Factory(audioDsFactory)
                .createMediaSource(MediaItem.fromUri(bestAudio.url))
            exoPlayer.setMediaSource(MergingMediaSource(videoSource, audioSource))
        } else {
            val mediaSource = DefaultMediaSourceFactory(videoDsFactory).createMediaSource(mediaItem)
            exoPlayer.setMediaSource(mediaSource)
        }

        val prefs = userPreferences.value
        applyAudioOnlyParameters(prefs.audioOnlyMode)
        applyPlayModeToPlayer(prefs.customPlayMode)
        exoPlayer.setPlaybackSpeed(speed)
        exoPlayer.prepare()
        if (seekMs > 0L) {
            exoPlayer.seekTo(seekMs)
        }
        exoPlayer.playWhenReady = true
        _uiState.update { it.copy(playbackSpeed = speed) }
    }

    fun selectStreamSource(source: StreamSource) {
        failedSourceUrls.remove(source.url)
        val currentPos = exoPlayer.currentPosition.coerceAtLeast(0L)
        _uiState.update {
            it.copy(
                selectedSource = source,
                errorMessage = null,
                usePrivacyEmbedFallback = false
            )
        }
        startPlayback(source, currentPos, _uiState.value.playbackSpeed)
    }

    fun toggleAudioOnlyMode() {
        viewModelScope.launch {
            val next = !userPreferences.value.audioOnlyMode
            prefsDataStore.setAudioOnlyMode(next)
            applyAudioOnlyParameters(next)
            val sources = _uiState.value.availableSources
            val target = if (next) {
                sources.firstOrNull { it.isAudioOnly } ?: _uiState.value.selectedSource
            } else {
                val qHeight = userPreferences.value.preferredQualityHeight
                sources.firstOrNull { !it.isAudioOnly && !it.isVideoOnly && !it.isAdaptiveManifest && it.height <= qHeight }
                    ?: sources.firstOrNull { !it.isAudioOnly }
                    ?: _uiState.value.selectedSource
            }
            if (target != null && target != _uiState.value.selectedSource) {
                selectStreamSource(target)
            }
        }
    }

    fun setCustomPlayMode(mode: CustomPlayMode) {
        viewModelScope.launch {
            prefsDataStore.setCustomPlayMode(mode)
            applyPlayModeToPlayer(mode)
            if (mode == CustomPlayMode.SHUFFLE_QUEUE) {
                shuffleQueue()
            } else if (mode == CustomPlayMode.AUDIO_BG) {
                prefsDataStore.setBackgroundPlayEnabled(true)
                prefsDataStore.setAudioOnlyMode(true)
                PlaybackHolder.startServiceIfNeeded(getApplication())
            }
        }
    }

    fun toggleLoopCurrent() {
        val current = userPreferences.value.customPlayMode
        val next = if (current == CustomPlayMode.LOOP_ONE) CustomPlayMode.NORMAL else CustomPlayMode.LOOP_ONE
        setCustomPlayMode(next)
    }

    fun toggleAmbientMode() {
        viewModelScope.launch {
            prefsDataStore.setAmbientModeEnabled(!userPreferences.value.ambientModeEnabled)
        }
    }

    fun toggleDanmaku() {
        viewModelScope.launch {
            val next = !userPreferences.value.danmakuEnabled
            prefsDataStore.setDanmakuEnabled(next)
            if (next && _uiState.value.comments.isEmpty()) {
                _uiState.value.activeVideo?.videoId?.let { loadComments(it) }
            }
        }
    }

    fun setDanmakuOpacity(opacity: Float) {
        viewModelScope.launch { prefsDataStore.setDanmakuOpacity(opacity) }
    }

    fun setDanmakuSpeed(speed: Float) {
        viewModelScope.launch { prefsDataStore.setDanmakuSpeed(speed) }
    }

    fun postLocalDanmaku(text: String) {
        val clean = text.trim()
        if (clean.isBlank()) return
        val accent = userPreferences.value.accentColorArgb
        val msg = DanmakuMessage(
            id = "local_${System.currentTimeMillis()}",
            author = "You",
            text = clean,
            timestampMs = _progressState.value.positionMs,
            colorArgb = accent,
            isUserSent = true
        )
        _uiState.update { it.copy(danmakuMessages = listOf(msg) + it.danmakuMessages) }
    }

    fun setSleepTimerMinutes(minutes: Int?) {
        sleepTimerJob?.cancel()
        if (minutes == null || minutes <= 0) {
            _uiState.update { it.copy(sleepTimerRemainingSec = null, sleepAtEndOfVideo = false) }
            return
        }
        val totalSec = minutes * 60L
        _uiState.update { it.copy(sleepTimerRemainingSec = totalSec, sleepAtEndOfVideo = false) }
        sleepTimerJob = viewModelScope.launch {
            var remaining = totalSec
            while (remaining > 0L && isActive) {
                delay(1_000L)
                remaining--
                _uiState.update { it.copy(sleepTimerRemainingSec = remaining) }
            }
            if (isActive && remaining <= 0L) {
                exoPlayer.pause()
                _uiState.update { it.copy(sleepTimerRemainingSec = null) }
            }
        }
    }

    fun setSleepAtEndOfVideo(enabled: Boolean) {
        sleepTimerJob?.cancel()
        _uiState.update { it.copy(sleepAtEndOfVideo = enabled, sleepTimerRemainingSec = null) }
    }

    fun openInAppFloatingOverlay() {
        _uiState.update { it.copy(isExpanded = false, isFullscreen = false, isInAppFloatingOverlay = true) }
    }

    fun dismissInAppFloatingOverlay() {
        _uiState.update { it.copy(isInAppFloatingOverlay = false) }
    }

    fun loadShortsFeed(forceRefresh: Boolean = false) {
        shortsJob?.cancel()
        shortsJob = viewModelScope.launch {
            _uiState.update { it.copy(isShortsLoading = true, shortsError = null) }
            val prefs = prefsDataStore.preferencesFlow.first()
            val result = mediaRepository.getShortsFeed(
                regionCode = prefs.regionCode,
                baseUrl = prefs.activeInstanceUrl,
                engine = prefs.activeBackendEngine,
                forceRefresh = forceRefresh
            )
            result.onSuccess { items ->
                _uiState.update {
                    it.copy(
                        shortsVideos = items,
                        isShortsLoading = false,
                        shortsError = if (items.isEmpty()) "No Shorts found for region ${prefs.regionCode}." else null
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isShortsLoading = false,
                        shortsError = err.localizedMessage ?: "Failed to load Shorts feed."
                    )
                }
            }
        }
    }

    fun switchToEmbedFallback() {
        exoPlayer.stop()
        val videoId = _uiState.value.activeVideo?.videoId.orEmpty()
        viewModelScope.launch {
            val embeds = if (videoId.isNotBlank()) mediaRepository.getInvidiousProxyEmbedUrls(videoId) else emptyList()
            _uiState.update {
                it.copy(
                    isLoading = false,
                    isBuffering = false,
                    errorMessage = null,
                    proxyEmbedUrls = embeds,
                    usePrivacyEmbedFallback = true
                )
            }
        }
    }

    fun setPlaybackSpeed(speed: Float) {
        exoPlayer.setPlaybackSpeed(speed)
        _uiState.update { it.copy(playbackSpeed = speed) }
        viewModelScope.launch {
            prefsDataStore.setDefaultPlaybackSpeed(speed)
        }
    }

    fun retryActiveVideo() {
        val video = _uiState.value.activeVideo ?: return
        playVideo(video, _uiState.value.queue)
    }

    private fun loadComments(videoId: String) {
        commentsJob?.cancel()
        commentsJob = viewModelScope.launch {
            _uiState.update { it.copy(isCommentsLoading = true) }
            val prefs = userPreferences.value
            val result = mediaRepository.getComments(videoId, prefs.activeInstanceUrl, prefs.activeBackendEngine)
            val loadedComments = result.getOrDefault(emptyList())
            val danmakuSeed = buildDanmakuFromComments(loadedComments)
            _uiState.update { state ->
                val userSent = state.danmakuMessages.filter { it.isUserSent }
                state.copy(
                    comments = loadedComments,
                    danmakuMessages = userSent + danmakuSeed,
                    isCommentsLoading = false
                )
            }
        }
    }

    private fun buildDanmakuFromComments(comments: List<CommentItem>): List<DanmakuMessage> {
        val palette = listOf(0xFFFFFFFFL, 0xFF80D8FFL, 0xFFFFE57FL, 0xFFA7FFEBFL, 0xFFFF9E80L)
        return comments
            .mapNotNull { c ->
                val clean = c.content.replace(Regex("<[^>]*>"), "").replace("\n", " ").trim()
                if (clean.isBlank()) null else c to clean.take(72)
            }
            .take(36)
            .mapIndexed { idx, (c, text) ->
                DanmakuMessage(
                    id = "dm_${c.commentId}_$idx",
                    author = c.authorName,
                    text = text,
                    timestampMs = (idx * 2_200L),
                    colorArgb = palette[idx % palette.size],
                    isUserSent = false
                )
            }
    }

    private fun observeChannelSubscription(channelId: String) {
        subscriptionObserveJob?.cancel()
        if (channelId.isBlank()) return
        subscriptionObserveJob = viewModelScope.launch {
            libraryRepository.observeIsSubscribed(channelId).collect { subscribed ->
                _uiState.update { it.copy(isSubscribed = subscribed) }
            }
        }
    }

    fun toggleSubscriptionForActiveChannel() {
        val detail = _uiState.value.videoDetail
        val active = _uiState.value.activeVideo ?: return
        val channelId = detail?.channelId ?: active.channelId
        if (channelId.isBlank()) return
        viewModelScope.launch {
            libraryRepository.toggleSubscription(
                channelId = channelId,
                name = detail?.channelName ?: active.channelName,
                handle = detail?.channelHandle ?: active.channelHandle,
                avatarUrl = detail?.channelAvatarUrl ?: active.channelAvatarUrl,
                subscriberCountText = detail?.subscriberCountText.orEmpty()
            )
        }
    }

    fun togglePlayPause() {
        if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
    }

    fun seekTo(ms: Long) {
        val clamped = ms.coerceAtLeast(0L)
        exoPlayer.seekTo(clamped)
        _progressState.update { it.copy(positionMs = clamped) }
    }

    fun seekBy(deltaMs: Long) {
        val dur = _progressState.value.durationMs.takeIf { it > 0L } ?: Long.MAX_VALUE
        val target = (exoPlayer.currentPosition + deltaMs).coerceIn(0L, dur)
        seekTo(target)
    }

    private fun advanceToNextInQueue() {
        val activeId = _uiState.value.activeVideo?.videoId ?: return
        val queue = _uiState.value.queue
        if (queue.isEmpty()) return
        val idx = queue.indexOfFirst { it.videoId == activeId }
        val mode = userPreferences.value.customPlayMode
        val next = when {
            mode == CustomPlayMode.SHUFFLE_QUEUE && queue.size > 1 ->
                queue.filterNot { it.videoId == activeId }.randomOrNull()
            idx >= 0 && idx + 1 < queue.size -> queue[idx + 1]
            mode == CustomPlayMode.LOOP_QUEUE && queue.isNotEmpty() -> queue.first()
            idx == -1 && queue.isNotEmpty() -> queue.first()
            else -> null
        }
        if (next != null) {
            playVideo(next, queue, openExpanded = _uiState.value.isExpanded)
        }
    }

    fun playNextInQueue() {
        advanceToNextInQueue()
    }

    fun playPreviousInQueue() {
        val activeId = _uiState.value.activeVideo?.videoId ?: return
        val queue = _uiState.value.queue
        val idx = queue.indexOfFirst { it.videoId == activeId }
        if (idx > 0) {
            playVideo(queue[idx - 1], queue, openExpanded = _uiState.value.isExpanded)
        } else {
            seekTo(0L)
        }
    }

    fun insertPlayNext(video: VideoItem) {
        val activeId = _uiState.value.activeVideo?.videoId
        _uiState.update { state ->
            state.copy(queue = PlaybackQueueUtils.insertPlayNext(state.queue, activeId, video))
        }
    }

    fun addToQueue(video: VideoItem) {
        _uiState.update { state ->
            state.copy(queue = PlaybackQueueUtils.enqueueLast(state.queue, video))
        }
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        _uiState.update { state ->
            state.copy(queue = PlaybackQueueUtils.moveItem(state.queue, fromIndex, toIndex))
        }
    }

    fun removeFromQueue(videoId: String) {
        _uiState.update { state ->
            state.copy(queue = PlaybackQueueUtils.removeItem(state.queue, videoId))
        }
    }

    fun shuffleQueue() {
        val activeId = _uiState.value.activeVideo?.videoId
        _uiState.update { state ->
            state.copy(queue = PlaybackQueueUtils.shuffleUpcoming(state.queue, activeId))
        }
    }

    fun clearQueue() {
        val active = _uiState.value.activeVideo
        _uiState.update { state ->
            state.copy(queue = if (active != null) listOf(active) else emptyList())
        }
    }

    fun expandPlayer() {
        _uiState.update { it.copy(isExpanded = true, isInAppFloatingOverlay = false) }
    }

    fun collapseToMiniPlayer() {
        _uiState.update { it.copy(isExpanded = false, isFullscreen = false) }
    }

    fun toggleFullscreen() {
        _uiState.update { it.copy(isFullscreen = !it.isFullscreen) }
    }

    fun closePlayer() {
        loadJob?.cancel()
        commentsJob?.cancel()
        sleepTimerJob?.cancel()
        exoPlayer.stop()
        exoPlayer.clearMediaItems()
        PlaybackHolder.stopService(getApplication())
        _progressState.value = PlaybackProgress()
        _uiState.update { state ->
            PlayerUiState(shortsVideos = state.shortsVideos)
        }
    }

    override fun onCleared() {
        exoPlayer.removeListener(playerListener)
        super.onCleared()
    }
}
