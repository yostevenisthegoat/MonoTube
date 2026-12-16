package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material.icons.outlined.WbTwilight
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.CommentItem
import com.example.data.model.CustomPlayMode
import com.example.data.model.SponsorCategory
import com.example.data.model.StreamSource
import com.example.data.model.UserPreferences
import com.example.data.model.VideoItem
import com.example.data.remote.Formatters
import com.example.ui.theme.InteractionPurple
import com.example.ui.theme.IntroCyan
import com.example.ui.theme.OutroBlue
import com.example.ui.theme.PreviewOrange
import com.example.ui.theme.SelfPromoYellow
import com.example.ui.theme.SponsorGreen
import com.example.ui.viewmodel.PlaybackProgress
import com.example.ui.viewmodel.PlayerUiState
import kotlinx.coroutines.flow.StateFlow

@Composable
fun WatchIconAction(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = MaterialTheme.colorScheme.primary
    val tint = if (active) accent else MaterialTheme.colorScheme.onSurface
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(21.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
            color = if (active) accent else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

@Composable
fun WatchUtilityChipsRow(
    activeVideo: VideoItem,
    playerState: PlayerUiState,
    preferences: UserPreferences,
    onToggleDanmaku: () -> Unit,
    onToggleAudioOnly: () -> Unit,
    onToggleLoop: () -> Unit,
    onToggleAmbientMode: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenQueueSheet: () -> Unit,
    onOpenFloatingOverlay: () -> Unit,
    onOpenDanmakuSettings: () -> Unit
) {
    val context = LocalContext.current
    val sleepLabel = when {
        playerState.sleepAtEndOfVideo -> "Sleep: End"
        playerState.sleepTimerRemainingSec != null ->
            "Sleep: ${Formatters.formatDuration(playerState.sleepTimerRemainingSec)}"
        else -> "Sleep Timer"
    }

    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        item(key = "util_danmaku") {
            WatchUtilChip(
                icon = Icons.Outlined.Subtitles,
                label = if (preferences.danmakuEnabled) "Danmaku On" else "Danmaku",
                active = preferences.danmakuEnabled,
                testTag = "chip_toggle_danmaku",
                onClick = onToggleDanmaku
            )
        }
        if (preferences.danmakuEnabled) {
            item(key = "util_danmaku_cfg") {
                WatchUtilChip(
                    icon = Icons.Outlined.Settings,
                    label = "Danmaku Style",
                    active = false,
                    onClick = onOpenDanmakuSettings
                )
            }
        }
        item(key = "util_audio_only") {
            WatchUtilChip(
                icon = Icons.Outlined.GraphicEq,
                label = if (preferences.audioOnlyMode) "Audio Saver On" else "Audio Only",
                active = preferences.audioOnlyMode,
                testTag = "chip_audio_only",
                onClick = onToggleAudioOnly
            )
        }
        item(key = "util_play_mode") {
            val modeIcon = when (preferences.customPlayMode) {
                CustomPlayMode.LOOP_ONE, CustomPlayMode.AUDIO_BG -> Icons.Rounded.RepeatOne
                CustomPlayMode.LOOP_QUEUE -> Icons.Rounded.Repeat
                CustomPlayMode.SHUFFLE_QUEUE -> Icons.Rounded.Shuffle
                CustomPlayMode.NORMAL -> Icons.Rounded.RepeatOne
            }
            WatchUtilChip(
                icon = modeIcon,
                label = if (preferences.customPlayMode == CustomPlayMode.NORMAL) "Loop Off" else preferences.customPlayMode.label,
                active = preferences.customPlayMode != CustomPlayMode.NORMAL,
                testTag = "chip_loop_mode",
                onClick = onToggleLoop
            )
        }
        item(key = "util_sleep") {
            WatchUtilChip(
                icon = Icons.Outlined.Bedtime,
                label = sleepLabel,
                active = playerState.sleepAtEndOfVideo || playerState.sleepTimerRemainingSec != null,
                testTag = "chip_sleep_timer",
                onClick = onOpenSleepTimer
            )
        }
        item(key = "util_ambient") {
            WatchUtilChip(
                icon = Icons.Outlined.WbTwilight,
                label = "Ambient",
                active = preferences.ambientModeEnabled,
                testTag = "chip_ambient_mode",
                onClick = onToggleAmbientMode
            )
        }
        item(key = "util_queue") {
            WatchUtilChip(
                icon = Icons.AutoMirrored.Rounded.QueueMusic,
                label = "Queue (${playerState.queue.size})",
                active = playerState.queue.size > 1,
                testTag = "chip_open_queue",
                onClick = onOpenQueueSheet
            )
        }
        if (preferences.floatingOverlayEnabled) {
            item(key = "util_float") {
                WatchUtilChip(
                    icon = Icons.Rounded.PictureInPictureAlt,
                    label = "Float",
                    active = false,
                    testTag = "chip_floating_overlay",
                    onClick = onOpenFloatingOverlay
                )
            }
        }
        item(key = "util_copy_title") {
            WatchUtilChip(
                icon = Icons.Outlined.ContentCopy,
                label = "Copy Title",
                active = false,
                testTag = "chip_copy_title",
                onClick = { CopyHelper.copyText(context, "title", activeVideo.title) }
            )
        }
        item(key = "util_copy_link") {
            WatchUtilChip(
                icon = Icons.Outlined.ContentCopy,
                label = "Copy Link",
                active = false,
                testTag = "chip_copy_link",
                onClick = {
                    CopyHelper.copyText(context, "video link", "https://www.youtube.com/watch?v=${activeVideo.videoId}")
                }
            )
        }
    }
}

@Composable
private fun WatchUtilChip(
    icon: ImageVector,
    label: String,
    active: Boolean,
    testTag: String? = null,
    onClick: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (active) accent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            width = 1.dp,
            color = if (active) accent.copy(alpha = 0.65f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
        ),
        modifier = Modifier
            .height(34.dp)
            .let { if (testTag != null) it.testTag(testTag) else it }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (active) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
                ),
                color = if (active) accent else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
fun DanmakuComposerBar(
    onSendDanmaku: (String) -> Unit
) {
    var draft by remember { mutableStateOf("") }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedTextField(
            value = draft,
            onValueChange = { draft = it },
            placeholder = { Text("Send floating Danmaku comment...") },
            singleLine = true,
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier
                .weight(1f)
                .testTag("danmaku_input_field")
        )
        Surface(
            onClick = {
                if (draft.isNotBlank()) {
                    onSendDanmaku(draft)
                    draft = ""
                }
            },
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .size(48.dp)
                .testTag("danmaku_send_button")
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Send,
                    contentDescription = "Send Danmaku",
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
fun PlayerControlsOverlay(
    playerState: PlayerUiState,
    progressFlow: StateFlow<PlaybackProgress>,
    preferences: UserPreferences,
    onCollapse: () -> Unit,
    onPlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onPlayPrevious: () -> Unit,
    onPlayNext: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onSelectSource: (StreamSource) -> Unit,
    onSelectSpeed: (Float) -> Unit,
    onSwitchToMirror: () -> Unit,
    onToggleAudioOnly: () -> Unit,
    onToggleDanmaku: () -> Unit,
    onToggleAmbientMode: () -> Unit,
    onSelectCustomPlayMode: (CustomPlayMode) -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenFloatingOverlay: () -> Unit
) {
    var showSettingsMenu by remember { mutableStateOf(false) }
    var showQualitySubmenu by remember { mutableStateOf(false) }
    var showSpeedSubmenu by remember { mutableStateOf(false) }
    var showPlayModeSubmenu by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color.Black.copy(alpha = 0.58f),
                        Color.Black.copy(alpha = 0.22f),
                        Color.Black.copy(alpha = 0.78f)
                    )
                )
            )
    ) {
        // Top overlay: Minimize, status badges, quick Floating Overlay & Settings gear
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onCollapse, modifier = Modifier.minimumInteractiveComponentSize()) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = "Minimize player",
                    tint = Color.White,
                    modifier = Modifier.size(28.dp)
                )
            }

            Spacer(Modifier.weight(1f))

            if (playerState.sleepAtEndOfVideo || playerState.sleepTimerRemainingSec != null) {
                Surface(
                    onClick = onOpenSleepTimer,
                    shape = RoundedCornerShape(14.dp),
                    color = Color.Black.copy(alpha = 0.55f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Outlined.Bedtime, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                        Text(
                            text = if (playerState.sleepAtEndOfVideo) "End"
                            else Formatters.formatDuration(playerState.sleepTimerRemainingSec ?: 0L),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White
                        )
                    }
                }
                Spacer(Modifier.width(4.dp))
            }

            if (preferences.floatingOverlayEnabled && !playerState.isFullscreen) {
                IconButton(onClick = onOpenFloatingOverlay, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Icon(
                        imageVector = Icons.Rounded.PictureInPictureAlt,
                        contentDescription = "Floating overlay",
                        tint = Color.White,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }

            Box {
                IconButton(onClick = { showSettingsMenu = true }, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Icon(
                        imageVector = Icons.Outlined.Settings,
                        contentDescription = "Player settings",
                        tint = Color.White,
                        modifier = Modifier.size(23.dp)
                    )
                }
                DropdownMenu(
                    expanded = showSettingsMenu,
                    onDismissRequest = {
                        showSettingsMenu = false
                        showQualitySubmenu = false
                        showSpeedSubmenu = false
                        showPlayModeSubmenu = false
                    }
                ) {
                    when {
                        showQualitySubmenu -> {
                            DropdownMenuItem(
                                text = { Text("← Quality", fontWeight = FontWeight.Bold) },
                                onClick = { showQualitySubmenu = false }
                            )
                            playerState.availableSources.forEach { source ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            source.qualityLabel +
                                                if (source == playerState.selectedSource) " ✓" else ""
                                        )
                                    },
                                    onClick = {
                                        onSelectSource(source)
                                        showSettingsMenu = false
                                        showQualitySubmenu = false
                                    }
                                )
                            }
                        }

                        showSpeedSubmenu -> {
                            DropdownMenuItem(
                                text = { Text("← Playback Speed", fontWeight = FontWeight.Bold) },
                                onClick = { showSpeedSubmenu = false }
                            )
                            listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f).forEach { speed ->
                                DropdownMenuItem(
                                    text = { Text("${speed}x" + if (speed == playerState.playbackSpeed) " ✓" else "") },
                                    onClick = {
                                        onSelectSpeed(speed)
                                        showSettingsMenu = false
                                        showSpeedSubmenu = false
                                    }
                                )
                            }
                        }

                        showPlayModeSubmenu -> {
                            DropdownMenuItem(
                                text = { Text("← Play Mode", fontWeight = FontWeight.Bold) },
                                onClick = { showPlayModeSubmenu = false }
                            )
                            CustomPlayMode.entries.forEach { mode ->
                                DropdownMenuItem(
                                    text = { Text(mode.label + if (mode == preferences.customPlayMode) " ✓" else "") },
                                    onClick = {
                                        onSelectCustomPlayMode(mode)
                                        showSettingsMenu = false
                                        showPlayModeSubmenu = false
                                    }
                                )
                            }
                        }

                        else -> {
                            DropdownMenuItem(
                                text = { Text("Quality: ${playerState.selectedSource?.qualityLabel ?: "Auto"}") },
                                onClick = { showQualitySubmenu = true }
                            )
                            DropdownMenuItem(
                                text = { Text("Speed: ${playerState.playbackSpeed}x") },
                                onClick = { showSpeedSubmenu = true }
                            )
                            DropdownMenuItem(
                                text = { Text("Play Mode: ${preferences.customPlayMode.label}") },
                                onClick = { showPlayModeSubmenu = true }
                            )
                            DropdownMenuItem(
                                text = { Text(if (preferences.audioOnlyMode) "Audio-Only Battery Saver: ON" else "Audio-Only Battery Saver: OFF") },
                                onClick = {
                                    onToggleAudioOnly()
                                    showSettingsMenu = false
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(if (preferences.danmakuEnabled) "Danmaku Overlay: ON" else "Danmaku Overlay: OFF") },
                                onClick = {
                                    onToggleDanmaku()
                                    showSettingsMenu = false
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(if (preferences.ambientModeEnabled) "Ambient Mode: ON" else "Ambient Mode: OFF") },
                                onClick = {
                                    onToggleAmbientMode()
                                    showSettingsMenu = false
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Sleep Timer") },
                                onClick = {
                                    showSettingsMenu = false
                                    onOpenSleepTimer()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Switch to No-Sign-In Mirror") },
                                onClick = {
                                    onSwitchToMirror()
                                    showSettingsMenu = false
                                }
                            )
                        }
                    }
                }
            }
        }

        // Clean centered transport row (Previous |<, Play/Pause, Next >|)
        Row(
            modifier = Modifier.align(Alignment.Center),
            horizontalArrangement = Arrangement.spacedBy(28.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onPlayPrevious,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipPrevious,
                    contentDescription = "Previous video",
                    tint = Color.White,
                    modifier = Modifier.size(30.dp)
                )
            }

            IconButton(
                onClick = onPlayPause,
                modifier = Modifier
                    .size(56.dp)
                    .testTag("watch_play_pause_button")
            ) {
                Icon(
                    imageVector = if (playerState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = stringResource(R.string.action_play_pause),
                    tint = Color.White,
                    modifier = Modifier.size(38.dp)
                )
            }

            IconButton(
                onClick = onPlayNext,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = "Next video",
                    tint = Color.White,
                    modifier = Modifier.size(30.dp)
                )
            }
        }

        // Isolated single-cycle scrub bar
        IsolatedScrubBar(
            progressFlow = progressFlow,
            sponsorSegments = playerState.sponsorSegments,
            selectedSource = playerState.selectedSource,
            isFullscreen = playerState.isFullscreen,
            onSeekTo = onSeekTo,
            onToggleFullscreen = onToggleFullscreen,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}

@Composable
fun CommentRow(comment: CommentItem) {
    val context = LocalContext.current
    val cleanContent = remember(comment.content) {
        comment.content.replace(Regex("<[^>]*>"), "")
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top
    ) {
        ChannelAvatar(avatarUrl = comment.authorAvatarUrl, name = comment.authorName, sizeDp = 30)
        Column(modifier = Modifier.weight(1f)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SelectionContainer {
                    Text(
                        text = comment.authorName,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                if (comment.publishedText.isNotBlank()) {
                    Text(
                        text = comment.publishedText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.height(3.dp))
            SelectionContainer {
                Text(
                    text = cleanContent,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.92f)
                )
            }
        }
        IconButton(
            onClick = { CopyHelper.copyText(context, "comment", cleanContent) },
            modifier = Modifier.size(36.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.ContentCopy,
                contentDescription = "Copy comment",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
fun CompactVideoRow(
    video: VideoItem,
    hideCounts: Boolean,
    onClick: () -> Unit,
    trailingContent: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.weight(1f)) {
            SplitVideoRowCard(
                video = video,
                hideCounts = hideCounts,
                onClick = onClick,
                onMoreClick = null
            )
        }
        if (trailingContent != null) {
            trailingContent()
        }
    }
}

fun segmentColor(category: SponsorCategory): Color = when (category) {
    SponsorCategory.SPONSOR -> SponsorGreen
    SponsorCategory.SELF_PROMO -> SelfPromoYellow
    SponsorCategory.INTERACTION -> InteractionPurple
    SponsorCategory.INTRO -> IntroCyan
    SponsorCategory.OUTRO -> OutroBlue
    SponsorCategory.PREVIEW -> PreviewOrange
    SponsorCategory.FILLER -> Color(0xFF9C7BFA)
}
