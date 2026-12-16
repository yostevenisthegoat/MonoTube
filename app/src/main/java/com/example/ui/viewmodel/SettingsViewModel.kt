package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.FreeTubeApplication
import com.example.data.model.AppThemeMode
import com.example.data.model.BackendEngine
import com.example.data.model.CustomPlayMode
import com.example.data.model.InstanceConfig
import com.example.data.model.RegionPreset
import com.example.data.model.SponsorAction
import com.example.data.model.SponsorCategory
import com.example.data.model.UserPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

class SettingsViewModel(application: Application) : AndroidViewModel(application) {
    private val container = (application as FreeTubeApplication).container
    private val prefsDataStore = container.preferencesDataStore
    private val libraryRepository = container.libraryRepository
    private val mediaRepository = container.mediaRepository

    val preferences: StateFlow<UserPreferences> = prefsDataStore.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, UserPreferences())

    val instances: StateFlow<List<InstanceConfig>> = libraryRepository.instancesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _isProbingInstances = MutableStateFlow(false)
    val isProbingInstances: StateFlow<Boolean> = _isProbingInstances.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _cacheSizeLabel = MutableStateFlow("Calculating...")
    val cacheSizeLabel: StateFlow<String> = _cacheSizeLabel.asStateFlow()

    init {
        refreshCacheSize()
    }

    fun refreshCacheSize() {
        viewModelScope.launch {
            val bytes = libraryRepository.getCacheSizeBytes(getApplication())
            val mb = bytes / (1024.0 * 1024.0)
            _cacheSizeLabel.value = String.format(Locale.US, "%.1f MB", mb)
        }
    }

    fun clearStorageCache(enableHideShorts: Boolean = false) {
        viewModelScope.launch {
            mediaRepository.clearCache()
            val freed = libraryRepository.clearMediaCache(getApplication())
            if (enableHideShorts) {
                prefsDataStore.setHideShorts(true)
            }
            val freedMb = String.format(Locale.US, "%.1f MB", freed / (1024.0 * 1024.0))
            _statusBanner.value = if (enableHideShorts) {
                "Shorts hidden & cleared $freedMb cache"
            } else {
                "Cleared $freedMb cached thumbnails & media"
            }
            refreshCacheSize()
        }
    }

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    fun selectInstance(instance: InstanceConfig) {
        viewModelScope.launch {
            prefsDataStore.setActiveInstance(instance.baseUrl, instance.backendEngine)
            _statusBanner.value = "Switched to ${instance.label} (${instance.backendEngine.displayName})"
        }
    }

    fun addCustomInstance(url: String, label: String, engine: BackendEngine) {
        if (url.isBlank()) return
        viewModelScope.launch {
            libraryRepository.addCustomInstance(url, label, engine)
            _statusBanner.value = "Custom ${engine.displayName} instance added"
        }
    }

    fun deleteCustomInstance(baseUrl: String) {
        viewModelScope.launch {
            libraryRepository.deleteCustomInstance(baseUrl)
        }
    }

    fun probeAllInstances() {
        viewModelScope.launch {
            _isProbingInstances.value = true
            val list = instances.value.ifEmpty { libraryRepository.instancesFlow.first() }
            list.map { instance ->
                async {
                    val (ok, latency) = mediaRepository.probeInstance(instance)
                    libraryRepository.updateInstanceHealth(instance.baseUrl, ok, latency)
                }
            }.awaitAll()
            _isProbingInstances.value = false
            _statusBanner.value = "Instance latency check complete"
        }
    }

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch { prefsDataStore.setThemeMode(mode) }
    }

    fun setAccentColorArgb(argb: Long) {
        viewModelScope.launch { prefsDataStore.setAccentColorArgb(argb) }
    }

    fun setDynamicColor(enabled: Boolean) {
        viewModelScope.launch { prefsDataStore.setDynamicColor(enabled) }
    }

    fun setUiScale(scale: Float) {
        viewModelScope.launch { prefsDataStore.setUiScale(scale) }
    }

    fun setRegionCode(regionCode: String) {
        viewModelScope.launch {
            mediaRepository.clearCache()
            prefsDataStore.setRegionCode(regionCode)
            val label = RegionPreset.entries.firstOrNull { it.code == regionCode.uppercase() }?.label ?: regionCode
            _statusBanner.value = "Content region spoofed to $label ($regionCode)"
        }
    }

    fun setHideShorts(hide: Boolean) {
        viewModelScope.launch { prefsDataStore.setHideShorts(hide) }
    }

    fun setHideComments(hide: Boolean) {
        viewModelScope.launch { prefsDataStore.setHideComments(hide) }
    }

    fun setHideRelatedVideos(hide: Boolean) {
        viewModelScope.launch { prefsDataStore.setHideRelatedVideos(hide) }
    }

    fun setHideCounts(hide: Boolean) {
        viewModelScope.launch { prefsDataStore.setHideCounts(hide) }
    }

    fun setHideExploreTab(hide: Boolean) {
        viewModelScope.launch { prefsDataStore.setHideExploreTab(hide) }
    }

    fun setPauseWatchHistory(pause: Boolean) {
        viewModelScope.launch { prefsDataStore.setPauseWatchHistory(pause) }
    }

    fun setSponsorBlockEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsDataStore.setSponsorBlockEnabled(enabled) }
    }

    fun setSponsorCategoryRule(category: SponsorCategory, action: SponsorAction) {
        viewModelScope.launch { prefsDataStore.setSponsorCategoryRule(category, action) }
    }

    fun setPreferredQuality(height: Int) {
        viewModelScope.launch { prefsDataStore.setPreferredQuality(height) }
    }

    fun setBackgroundPlayEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsDataStore.setBackgroundPlayEnabled(enabled) }
    }

    fun setFloatingOverlayEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsDataStore.setFloatingOverlayEnabled(enabled) }
    }

    fun setAudioOnlyMode(enabled: Boolean) {
        viewModelScope.launch { prefsDataStore.setAudioOnlyMode(enabled) }
    }

    fun setCustomPlayMode(mode: CustomPlayMode) {
        viewModelScope.launch { prefsDataStore.setCustomPlayMode(mode) }
    }

    fun setAmbientModeEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsDataStore.setAmbientModeEnabled(enabled) }
    }

    fun setDanmakuEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsDataStore.setDanmakuEnabled(enabled) }
    }

    fun setDanmakuOpacity(opacity: Float) {
        viewModelScope.launch { prefsDataStore.setDanmakuOpacity(opacity) }
    }

    fun setDanmakuSpeed(speed: Float) {
        viewModelScope.launch { prefsDataStore.setDanmakuSpeed(speed) }
    }

    fun exportBackupToUri(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val json = libraryRepository.exportBackupJson()
                withContext(Dispatchers.IO) {
                    getApplication<Application>().contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    }
                }
            }.onSuccess {
                _statusBanner.value = "Exported Monotube backup JSON"
            }.onFailure { err ->
                _statusBanner.value = "Export failed: ${err.localizedMessage}"
            }
        }
    }

    fun importBackupFromUri(uri: Uri) {
        viewModelScope.launch {
            val content = withContext(Dispatchers.IO) {
                runCatching {
                    getApplication<Application>().contentResolver.openInputStream(uri)?.bufferedReader()?.use {
                        it.readText()
                    }.orEmpty()
                }.getOrNull()
            }
            if (content.isNullOrBlank()) {
                _statusBanner.value = "Could not read backup file"
                return@launch
            }
            libraryRepository.importBackupJson(content).onSuccess { count ->
                _statusBanner.value = "Imported $count subscriptions and playlists"
            }.onFailure {
                _statusBanner.value = "Invalid backup JSON format"
            }
        }
    }
}
