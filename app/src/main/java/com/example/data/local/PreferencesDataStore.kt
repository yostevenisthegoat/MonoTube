package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AppThemeMode
import com.example.data.model.BackendEngine
import com.example.data.model.CustomPlayMode
import com.example.data.model.SponsorAction
import com.example.data.model.SponsorCategory
import com.example.data.model.UserPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.freeTubeDataStore: DataStore<Preferences> by preferencesDataStore(name = "freetube_prefs")

class PreferencesDataStore(private val context: Context) {

    private object Keys {
        val ACTIVE_INSTANCE_URL = stringPreferencesKey("active_instance_url")
        val ACTIVE_BACKEND_ENGINE = stringPreferencesKey("active_backend_engine")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT_COLOR_ARGB = longPreferencesKey("accent_color_argb")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val UI_SCALE = floatPreferencesKey("ui_scale")
        val REGION_CODE = stringPreferencesKey("region_code")
        val HIDE_SHORTS = booleanPreferencesKey("hide_shorts")
        val HIDE_COMMENTS = booleanPreferencesKey("hide_comments")
        val HIDE_RELATED = booleanPreferencesKey("hide_related")
        val HIDE_COUNTS = booleanPreferencesKey("hide_counts")
        val HIDE_EXPLORE = booleanPreferencesKey("hide_explore")
        val PAUSE_HISTORY = booleanPreferencesKey("pause_history")
        val SPONSOR_BLOCK_ENABLED = booleanPreferencesKey("sponsor_block_enabled")
        val PREFERRED_QUALITY = intPreferencesKey("preferred_quality")
        val PLAYBACK_SPEED = floatPreferencesKey("playback_speed")
        val BACKGROUND_PLAY = booleanPreferencesKey("background_play")
        val FLOATING_OVERLAY = booleanPreferencesKey("floating_overlay")
        val AUDIO_ONLY_MODE = booleanPreferencesKey("audio_only_mode")
        val CUSTOM_PLAY_MODE = stringPreferencesKey("custom_play_mode")
        val AMBIENT_MODE = booleanPreferencesKey("ambient_mode")
        val DANMAKU_ENABLED = booleanPreferencesKey("danmaku_enabled")
        val DANMAKU_OPACITY = floatPreferencesKey("danmaku_opacity")
        val DANMAKU_SPEED = floatPreferencesKey("danmaku_speed")

        fun sponsorCategoryKey(category: SponsorCategory) =
            stringPreferencesKey("sb_rule_${category.apiKey}")
    }

    val preferencesFlow: Flow<UserPreferences> = context.freeTubeDataStore.data.map { prefs ->
        val engine = runCatching {
            BackendEngine.valueOf(prefs[Keys.ACTIVE_BACKEND_ENGINE] ?: BackendEngine.PIPEPIPE.name)
        }.getOrDefault(BackendEngine.PIPEPIPE)

        val theme = runCatching {
            AppThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: AppThemeMode.DARK_CINEMA.name)
        }.getOrDefault(AppThemeMode.DARK_CINEMA)

        val playMode = runCatching {
            CustomPlayMode.valueOf(prefs[Keys.CUSTOM_PLAY_MODE] ?: CustomPlayMode.NORMAL.name)
        }.getOrDefault(CustomPlayMode.NORMAL)

        val rules = SponsorCategory.entries.associateWith { category ->
            val saved = prefs[Keys.sponsorCategoryKey(category)]
            runCatching {
                if (saved != null) SponsorAction.valueOf(saved) else category.defaultAction
            }.getOrDefault(category.defaultAction)
        }

        UserPreferences(
            activeInstanceUrl = prefs[Keys.ACTIVE_INSTANCE_URL] ?: "pipepipe://direct",
            activeBackendEngine = engine,
            themeMode = theme,
            accentColorArgb = prefs[Keys.ACCENT_COLOR_ARGB] ?: 0xFFFF0033L,
            dynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: false,
            uiScale = (prefs[Keys.UI_SCALE] ?: 1.0f).coerceIn(0.85f, 1.20f),
            regionCode = (prefs[Keys.REGION_CODE] ?: "US").uppercase(),
            hideShorts = prefs[Keys.HIDE_SHORTS] ?: false,
            hideComments = prefs[Keys.HIDE_COMMENTS] ?: false,
            hideRelatedVideos = prefs[Keys.HIDE_RELATED] ?: false,
            hideCounts = prefs[Keys.HIDE_COUNTS] ?: false,
            hideExploreTab = prefs[Keys.HIDE_EXPLORE] ?: false,
            pauseWatchHistory = prefs[Keys.PAUSE_HISTORY] ?: false,
            sponsorBlockEnabled = prefs[Keys.SPONSOR_BLOCK_ENABLED] ?: true,
            sponsorCategoryRules = rules,
            preferredQualityHeight = prefs[Keys.PREFERRED_QUALITY] ?: 720,
            defaultPlaybackSpeed = prefs[Keys.PLAYBACK_SPEED] ?: 1.0f,
            backgroundPlayEnabled = prefs[Keys.BACKGROUND_PLAY] ?: true,
            floatingOverlayEnabled = prefs[Keys.FLOATING_OVERLAY] ?: true,
            audioOnlyMode = prefs[Keys.AUDIO_ONLY_MODE] ?: false,
            customPlayMode = playMode,
            ambientModeEnabled = prefs[Keys.AMBIENT_MODE] ?: true,
            danmakuEnabled = prefs[Keys.DANMAKU_ENABLED] ?: false,
            danmakuOpacity = (prefs[Keys.DANMAKU_OPACITY] ?: 0.85f).coerceIn(0.3f, 1.0f),
            danmakuSpeed = (prefs[Keys.DANMAKU_SPEED] ?: 1.0f).coerceIn(0.6f, 1.8f)
        )
    }

    suspend fun setActiveInstance(baseUrl: String, engine: BackendEngine) {
        context.freeTubeDataStore.edit {
            it[Keys.ACTIVE_INSTANCE_URL] = baseUrl.trimEnd('/')
            it[Keys.ACTIVE_BACKEND_ENGINE] = engine.name
        }
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.freeTubeDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setAccentColorArgb(argb: Long) {
        context.freeTubeDataStore.edit { it[Keys.ACCENT_COLOR_ARGB] = argb }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        context.freeTubeDataStore.edit { it[Keys.DYNAMIC_COLOR] = enabled }
    }

    suspend fun setUiScale(scale: Float) {
        context.freeTubeDataStore.edit { it[Keys.UI_SCALE] = scale.coerceIn(0.85f, 1.20f) }
    }

    suspend fun setRegionCode(regionCode: String) {
        context.freeTubeDataStore.edit { it[Keys.REGION_CODE] = regionCode.trim().uppercase().ifBlank { "US" } }
    }

    suspend fun setHideShorts(hide: Boolean) {
        context.freeTubeDataStore.edit { it[Keys.HIDE_SHORTS] = hide }
    }

    suspend fun setHideComments(hide: Boolean) {
        context.freeTubeDataStore.edit { it[Keys.HIDE_COMMENTS] = hide }
    }

    suspend fun setHideRelatedVideos(hide: Boolean) {
        context.freeTubeDataStore.edit { it[Keys.HIDE_RELATED] = hide }
    }

    suspend fun setHideCounts(hide: Boolean) {
        context.freeTubeDataStore.edit { it[Keys.HIDE_COUNTS] = hide }
    }

    suspend fun setHideExploreTab(hide: Boolean) {
        context.freeTubeDataStore.edit { it[Keys.HIDE_EXPLORE] = hide }
    }

    suspend fun setPauseWatchHistory(pause: Boolean) {
        context.freeTubeDataStore.edit { it[Keys.PAUSE_HISTORY] = pause }
    }

    suspend fun setSponsorBlockEnabled(enabled: Boolean) {
        context.freeTubeDataStore.edit { it[Keys.SPONSOR_BLOCK_ENABLED] = enabled }
    }

    suspend fun setSponsorCategoryRule(category: SponsorCategory, action: SponsorAction) {
        context.freeTubeDataStore.edit { it[Keys.sponsorCategoryKey(category)] = action.name }
    }

    suspend fun setPreferredQuality(height: Int) {
        context.freeTubeDataStore.edit { it[Keys.PREFERRED_QUALITY] = height }
    }

    suspend fun setDefaultPlaybackSpeed(speed: Float) {
        context.freeTubeDataStore.edit { it[Keys.PLAYBACK_SPEED] = speed }
    }

    suspend fun setBackgroundPlayEnabled(enabled: Boolean) {
        context.freeTubeDataStore.edit { it[Keys.BACKGROUND_PLAY] = enabled }
    }

    suspend fun setFloatingOverlayEnabled(enabled: Boolean) {
        context.freeTubeDataStore.edit { it[Keys.FLOATING_OVERLAY] = enabled }
    }

    suspend fun setAudioOnlyMode(enabled: Boolean) {
        context.freeTubeDataStore.edit { it[Keys.AUDIO_ONLY_MODE] = enabled }
    }

    suspend fun setCustomPlayMode(mode: CustomPlayMode) {
        context.freeTubeDataStore.edit { it[Keys.CUSTOM_PLAY_MODE] = mode.name }
    }

    suspend fun setAmbientModeEnabled(enabled: Boolean) {
        context.freeTubeDataStore.edit { it[Keys.AMBIENT_MODE] = enabled }
    }

    suspend fun setDanmakuEnabled(enabled: Boolean) {
        context.freeTubeDataStore.edit { it[Keys.DANMAKU_ENABLED] = enabled }
    }

    suspend fun setDanmakuOpacity(opacity: Float) {
        context.freeTubeDataStore.edit { it[Keys.DANMAKU_OPACITY] = opacity.coerceIn(0.3f, 1.0f) }
    }

    suspend fun setDanmakuSpeed(speed: Float) {
        context.freeTubeDataStore.edit { it[Keys.DANMAKU_SPEED] = speed.coerceIn(0.6f, 1.8f) }
    }
}
