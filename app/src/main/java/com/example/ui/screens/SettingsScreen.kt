package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AppThemeMode
import com.example.data.model.BackendEngine
import com.example.data.model.CustomPlayMode
import com.example.data.model.InstanceConfig
import com.example.data.model.SponsorAction
import com.example.data.model.SponsorCategory
import com.example.data.model.UserPreferences
import com.example.ui.theme.SponsorGreen

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    preferences: UserPreferences,
    instances: List<InstanceConfig>,
    isProbingInstances: Boolean,
    cacheSizeLabel: String = "0.0 MB",
    statusBanner: String?,
    onDismissBanner: () -> Unit,
    onSelectInstance: (InstanceConfig) -> Unit,
    onAddCustomInstance: (String, String, BackendEngine) -> Unit,
    onDeleteCustomInstance: (String) -> Unit,
    onProbeAllInstances: () -> Unit,
    onSetThemeMode: (AppThemeMode) -> Unit,
    onSetAccentColorArgb: (Long) -> Unit = {},
    onSetDynamicColor: (Boolean) -> Unit,
    onSetUiScale: (Float) -> Unit = {},
    onSetRegionCode: (String) -> Unit = {},
    onSetBackgroundPlay: (Boolean) -> Unit = {},
    onSetFloatingOverlay: (Boolean) -> Unit = {},
    onSetAudioOnly: (Boolean) -> Unit = {},
    onSetAmbientMode: (Boolean) -> Unit = {},
    onSetDanmakuEnabled: (Boolean) -> Unit = {},
    onSetDanmakuOpacity: (Float) -> Unit = {},
    onSetDanmakuSpeed: (Float) -> Unit = {},
    onSetCustomPlayMode: (CustomPlayMode) -> Unit = {},
    onClearCache: (Boolean) -> Unit = {},
    onSetHideShorts: (Boolean) -> Unit,
    onSetHideComments: (Boolean) -> Unit,
    onSetHideRelated: (Boolean) -> Unit,
    onSetHideCounts: (Boolean) -> Unit,
    onSetHideExplore: (Boolean) -> Unit,
    onSetPauseHistory: (Boolean) -> Unit,
    onSetSponsorBlockEnabled: (Boolean) -> Unit,
    onSetSponsorCategoryRule: (SponsorCategory, SponsorAction) -> Unit,
    onSetPreferredQuality: (Int) -> Unit,
    onExportBackupUri: (android.net.Uri) -> Unit,
    onImportBackupUri: (android.net.Uri) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showAddInstanceDialog by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) onExportBackupUri(uri)
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onImportBackupUri(uri)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("settings_back_button")) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
            Text(
                text = "Settings",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f)
            )
        }

        if (statusBanner != null) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                shape = RoundedCornerShape(12.dp),
                onClick = onDismissBanner
            ) {
                Text(
                    text = statusBanner,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }

        val navBottomPad = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .testTag("settings_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = navBottomPad + 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Themes, Custom Accents & UI Scale
            item(key = "sec_theme") {
                AppearanceCustomizationCard(
                    preferences = preferences,
                    onSetDynamicColor = onSetDynamicColor,
                    onSetThemeMode = onSetThemeMode,
                    onSetAccentColorArgb = onSetAccentColorArgb,
                    onSetUiScale = onSetUiScale
                )
            }

            // Custom Region Spoofing (No VPN)
            item(key = "sec_region") {
                RegionSpoofingCard(
                    regionCode = preferences.regionCode,
                    onSelectRegion = onSetRegionCode
                )
            }

            // Background Audio, Overlay, Audio-Only, Play Modes, Ambient & Danmaku
            item(key = "sec_playback_modes") {
                BackgroundAndPlaybackModesCard(
                    preferences = preferences,
                    onSetBackgroundPlay = onSetBackgroundPlay,
                    onSetFloatingOverlay = onSetFloatingOverlay,
                    onSetAudioOnly = onSetAudioOnly,
                    onSetAmbientMode = onSetAmbientMode,
                    onSetDanmakuEnabled = onSetDanmakuEnabled,
                    onSetDanmakuOpacity = onSetDanmakuOpacity,
                    onSetDanmakuSpeed = onSetDanmakuSpeed,
                    onSetCustomPlayMode = onSetCustomPlayMode
                )
            }

            // Storage & Shorts Cleaner
            item(key = "sec_storage") {
                StorageAndShortsSaverCard(
                    hideShorts = preferences.hideShorts,
                    cacheSizeLabel = cacheSizeLabel,
                    onClearCache = { onClearCache(false) },
                    onHideShortsAndClearCache = { onClearCache(true) }
                )
            }

            // PipePipe Direct & Fallback Instances
            item(key = "sec_instances") {
                SettingsSectionCard(title = "Extraction Engine & Instances", icon = Icons.Rounded.Speed) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onProbeAllInstances,
                            enabled = !isProbingInstances,
                            modifier = Modifier.weight(1f)
                        ) {
                            if (isProbingInstances) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(6.dp))
                            }
                            Text(if (isProbingInstances) "Testing..." else "Test Latency")
                        }
                        OutlinedButton(
                            onClick = { showAddInstanceDialog = true },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("add_custom_instance_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Custom URL")
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    instances.forEach { inst ->
                        val isActive = inst.baseUrl == preferences.activeInstanceUrl
                        Surface(
                            onClick = { onSelectInstance(inst) },
                            shape = RoundedCornerShape(10.dp),
                            color = if (isActive) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                            else MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.55f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val dotColor = when (inst.isHealthy) {
                                    true -> SponsorGreen
                                    false -> MaterialTheme.colorScheme.error
                                    null -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                }
                                Box(
                                    modifier = Modifier
                                        .size(9.dp)
                                        .clip(CircleShape)
                                        .background(dotColor)
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = inst.label,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium
                                    )
                                    val latency = inst.lastLatencyMs?.let { " · ${it}ms" }.orEmpty()
                                    Text(
                                        text = "${inst.backendEngine.displayName} · ${inst.baseUrl}$latency",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (isActive) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = "Active", tint = MaterialTheme.colorScheme.primary)
                                }
                                if (inst.isCustom) {
                                    IconButton(onClick = { onDeleteCustomInstance(inst.baseUrl) }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete custom instance")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Distraction-Free Controls
            item(key = "sec_distraction_free") {
                SettingsSectionCard(title = "Distraction-Free Mode", icon = Icons.Rounded.VisibilityOff) {
                    SettingsSwitchRow(
                        title = "Hide Shorts",
                        subtitle = "Remove Shorts tab and short-form clips to save storage & focus",
                        checked = preferences.hideShorts,
                        onCheckedChange = onSetHideShorts,
                        tag = "toggle_hide_shorts"
                    )
                    SettingsSwitchRow(
                        title = "Hide Comments",
                        subtitle = "Remove comment icons and watch screen comment threads",
                        checked = preferences.hideComments,
                        onCheckedChange = onSetHideComments,
                        tag = "toggle_hide_comments"
                    )
                    SettingsSwitchRow(
                        title = "Hide Related Videos",
                        subtitle = "Remove Up Next recommendations below the player",
                        checked = preferences.hideRelatedVideos,
                        onCheckedChange = onSetHideRelated
                    )
                    SettingsSwitchRow(
                        title = "Hide View & Subscriber Counts",
                        subtitle = "Browse channels without engagement metrics",
                        checked = preferences.hideCounts,
                        onCheckedChange = onSetHideCounts,
                        tag = "toggle_hide_counts"
                    )
                    SettingsSwitchRow(
                        title = "Hide Trending & Explore Tabs",
                        subtitle = "Restrict home feed pills strictly to your subscriptions",
                        checked = preferences.hideExploreTab,
                        onCheckedChange = onSetHideExplore
                    )
                    SettingsSwitchRow(
                        title = "Pause Local Watch History",
                        subtitle = "Stop saving watched videos and playback positions",
                        checked = preferences.pauseWatchHistory,
                        onCheckedChange = onSetPauseHistory
                    )
                }
            }

            // SponsorBlock Settings
            item(key = "sec_sponsorblock") {
                SettingsSectionCard(title = "SponsorBlock Integration", icon = Icons.Rounded.Shield) {
                    SettingsSwitchRow(
                        title = "Enable SponsorBlock",
                        subtitle = "Fetch crowd-sourced segment markers from sponsor.ajay.app",
                        checked = preferences.sponsorBlockEnabled,
                        onCheckedChange = onSetSponsorBlockEnabled
                    )
                    if (preferences.sponsorBlockEnabled) {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                        SponsorCategory.entries.forEach { category ->
                            val currentAction = preferences.sponsorCategoryRules[category] ?: category.defaultAction
                            Column(modifier = Modifier.padding(vertical = 6.dp)) {
                                Text(category.displayName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                Spacer(Modifier.height(4.dp))
                                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                    SponsorAction.entries.forEachIndexed { idx, action ->
                                        SegmentedButton(
                                            selected = currentAction == action,
                                            onClick = { onSetSponsorCategoryRule(category, action) },
                                            shape = SegmentedButtonDefaults.itemShape(
                                                index = idx,
                                                count = SponsorAction.entries.size
                                            ),
                                            label = {
                                                Text(action.label, style = MaterialTheme.typography.labelSmall)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Playback Quality & Local Backup
            item(key = "sec_backup") {
                SettingsSectionCard(title = "Resolution & Local Backup", icon = Icons.Rounded.Download) {
                    Text("Preferred Stream Resolution", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(1080, 720, 480, 360).forEach { height ->
                            FilterChip(
                                selected = preferences.preferredQualityHeight == height,
                                onClick = { onSetPreferredQuality(height) },
                                label = { Text("${height}p") }
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { exportLauncher.launch("monotube_backup.json") },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Upload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Export JSON")
                        }
                        OutlinedButton(
                            onClick = { importLauncher.launch(arrayOf("application/json", "*/*")) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Import JSON")
                        }
                    }
                }
            }
        }
    }

    if (showAddInstanceDialog) {
        var url by remember { mutableStateOf("") }
        var label by remember { mutableStateOf("") }
        var engine by remember { mutableStateOf(BackendEngine.PIPED) }

        val remoteEngines = remember { listOf(BackendEngine.PIPED, BackendEngine.INVIDIOUS) }
        AlertDialog(
            onDismissRequest = { showAddInstanceDialog = false },
            title = { Text("Add Custom Instance") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        remoteEngines.forEachIndexed { idx, item ->
                            SegmentedButton(
                                selected = engine == item,
                                onClick = { engine = item },
                                shape = SegmentedButtonDefaults.itemShape(idx, remoteEngines.size),
                                label = { Text(item.displayName) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = url,
                        onValueChange = { url = it },
                        label = { Text("Instance URL (e.g. https://pipedapi.kavin.rocks)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = label,
                        onValueChange = { label = it },
                        label = { Text("Display label (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (url.isNotBlank()) {
                            onAddCustomInstance(url, label, engine)
                            showAddInstanceDialog = false
                        }
                    }
                ) { Text("Add") }
            },
            dismissButton = {
                TextButton(onClick = { showAddInstanceDialog = false }) { Text("Cancel") }
            }
        )
    }
}
