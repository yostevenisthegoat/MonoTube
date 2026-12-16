package com.example.ui.screens

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AppThemeMode
import com.example.data.model.CustomPlayMode
import com.example.data.model.RegionPreset
import com.example.data.model.UserPreferences
import com.example.ui.theme.AccentSwatches
import java.util.Locale

@Composable
fun SettingsSectionCard(
    title: String,
    icon: ImageVector,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(title, style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    tag: String? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 6.dp)
            .let { if (tag != null) it.testTag(tag) else it },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppearanceCustomizationCard(
    preferences: UserPreferences,
    onSetDynamicColor: (Boolean) -> Unit,
    onSetThemeMode: (AppThemeMode) -> Unit,
    onSetAccentColorArgb: (Long) -> Unit,
    onSetUiScale: (Float) -> Unit
) {
    val hsv = remember(preferences.accentColorArgb) {
        val arr = FloatArray(3)
        android.graphics.Color.colorToHSV(preferences.accentColorArgb.toInt(), arr)
        arr
    }
    var hueSlider by remember(preferences.accentColorArgb) { mutableFloatStateOf(hsv[0]) }

    SettingsSectionCard(title = "Themes, Accents & UI Scale", icon = Icons.Rounded.Palette) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            SettingsSwitchRow(
                title = "Material 3 Dynamic Color",
                subtitle = "Blend system wallpaper tones with your theme",
                checked = preferences.dynamicColor,
                onCheckedChange = onSetDynamicColor
            )
            Spacer(Modifier.height(6.dp))
        }

        Text("Theme Palette", style = MaterialTheme.typography.labelLarge)
        Spacer(Modifier.height(6.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AppThemeMode.entries.forEach { mode ->
                FilterChip(
                    selected = preferences.themeMode == mode,
                    onClick = { onSetThemeMode(mode) },
                    label = { Text(mode.label) }
                )
            }
        }

        Spacer(Modifier.height(14.dp))
        Text("Custom Accent Color", style = MaterialTheme.typography.labelLarge)
        Spacer(Modifier.height(8.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AccentSwatches.forEach { (argb, name) ->
                val isSelected = preferences.accentColorArgb == argb
                Surface(
                    onClick = { onSetAccentColorArgb(argb) },
                    shape = CircleShape,
                    color = Color(argb.toInt()),
                    border = if (isSelected) BorderStroke(2.5.dp, MaterialTheme.colorScheme.onBackground) else null,
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("accent_swatch_${name.lowercase().replace(" ", "_")}")
                ) {
                    if (isSelected) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = name,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        Text(
            text = "Custom Accent Hue (${hueSlider.toInt()}°)",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Slider(
            value = hueSlider,
            onValueChange = { hue ->
                hueSlider = hue
                val colorInt = android.graphics.Color.HSVToColor(floatArrayOf(hue, 0.85f, 0.96f))
                onSetAccentColorArgb(colorInt.toLong() and 0xFFFFFFFFL)
            },
            valueRange = 0f..360f
        )

        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "UI Scale: ${(preferences.uiScale * 100).toInt()}%",
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = { onSetUiScale(1.0f) }) {
                Text("Reset 100%")
            }
        }
        Slider(
            value = preferences.uiScale,
            onValueChange = onSetUiScale,
            valueRange = 0.85f..1.20f,
            steps = 6,
            modifier = Modifier.testTag("ui_scale_slider")
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RegionSpoofingCard(
    regionCode: String,
    onSelectRegion: (String) -> Unit
) {
    SettingsSectionCard(title = "Region Spoofing (No VPN)", icon = Icons.Rounded.Public) {
        Text(
            text = "Browse trending feeds, Shorts, and search results from another country without a VPN.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(10.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RegionPreset.entries.forEach { preset ->
                FilterChip(
                    selected = regionCode.equals(preset.code, ignoreCase = true),
                    onClick = { onSelectRegion(preset.code) },
                    label = { Text("${preset.code} · ${preset.label}") },
                    modifier = Modifier.testTag("region_chip_${preset.code}")
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BackgroundAndPlaybackModesCard(
    preferences: UserPreferences,
    onSetBackgroundPlay: (Boolean) -> Unit,
    onSetFloatingOverlay: (Boolean) -> Unit,
    onSetAudioOnly: (Boolean) -> Unit,
    onSetAmbientMode: (Boolean) -> Unit,
    onSetDanmakuEnabled: (Boolean) -> Unit,
    onSetDanmakuOpacity: (Float) -> Unit,
    onSetDanmakuSpeed: (Float) -> Unit,
    onSetCustomPlayMode: (CustomPlayMode) -> Unit
) {
    SettingsSectionCard(title = "Background Audio, Overlay & Modes", icon = Icons.Rounded.Headphones) {
        SettingsSwitchRow(
            title = "Background Audio Playback",
            subtitle = "Keep audio playing with notification controls when leaving Monotube",
            checked = preferences.backgroundPlayEnabled,
            onCheckedChange = onSetBackgroundPlay,
            tag = "toggle_background_play"
        )
        SettingsSwitchRow(
            title = "Floating Overlay & Picture-in-Picture",
            subtitle = "Auto-enter PiP on Home or use draggable in-app floating window",
            checked = preferences.floatingOverlayEnabled,
            onCheckedChange = onSetFloatingOverlay,
            tag = "toggle_floating_overlay"
        )
        SettingsSwitchRow(
            title = "Audio-Only Battery Saver",
            subtitle = "Disable video track decoding and stream audio only",
            checked = preferences.audioOnlyMode,
            onCheckedChange = onSetAudioOnly,
            tag = "toggle_audio_only"
        )
        SettingsSwitchRow(
            title = "Ambient Mode",
            subtitle = "Soft color glow behind the watch player matching video artwork",
            checked = preferences.ambientModeEnabled,
            onCheckedChange = onSetAmbientMode
        )
        SettingsSwitchRow(
            title = "Danmaku Live Comment Overlay",
            subtitle = "Bilibili-style scrolling comments floating over video playback",
            checked = preferences.danmakuEnabled,
            onCheckedChange = onSetDanmakuEnabled,
            tag = "toggle_danmaku"
        )

        if (preferences.danmakuEnabled) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Danmaku Opacity: ${(preferences.danmakuOpacity * 100).toInt()}%",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Slider(
                value = preferences.danmakuOpacity,
                onValueChange = onSetDanmakuOpacity,
                valueRange = 0.3f..1.0f
            )
            Text(
                text = String.format(Locale.US, "Danmaku Speed: %.1fx", preferences.danmakuSpeed),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Slider(
                value = preferences.danmakuSpeed,
                onValueChange = onSetDanmakuSpeed,
                valueRange = 0.6f..1.8f
            )
        }

        Spacer(Modifier.height(10.dp))
        Text("Default Custom Play Mode", style = MaterialTheme.typography.labelLarge)
        Spacer(Modifier.height(6.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CustomPlayMode.entries.forEach { mode ->
                FilterChip(
                    selected = preferences.customPlayMode == mode,
                    onClick = { onSetCustomPlayMode(mode) },
                    label = { Text(mode.label) }
                )
            }
        }
    }
}

@Composable
fun StorageAndShortsSaverCard(
    hideShorts: Boolean,
    cacheSizeLabel: String,
    onClearCache: () -> Unit,
    onHideShortsAndClearCache: () -> Unit
) {
    SettingsSectionCard(title = "Storage & Shorts Saver", icon = Icons.Rounded.CleaningServices) {
        Text(
            text = "Current cached thumbnails & media cache: $cacheSizeLabel",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Hiding YouTube Shorts stops preloading short-form feeds and thumbnails to save device storage.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onClearCache,
                modifier = Modifier.weight(1f)
            ) {
                Text("Clear Cache")
            }
            if (!hideShorts) {
                Button(
                    onClick = onHideShortsAndClearCache,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Hide Shorts & Clean")
                }
            }
        }
    }
}
