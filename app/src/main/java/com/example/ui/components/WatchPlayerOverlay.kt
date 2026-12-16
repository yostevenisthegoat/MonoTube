package com.example.ui.components

import android.app.Activity
import android.content.Intent
import android.content.pm.ActivityInfo
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.QueuePlayNext
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.CustomPlayMode
import com.example.data.model.StreamSource
import com.example.data.model.UserPreferences
import com.example.data.model.VideoItem
import com.example.data.remote.Formatters
import com.example.ui.viewmodel.PlaybackProgress
import com.example.ui.viewmodel.PlayerUiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow

@OptIn(UnstableApi::class)
@Composable
fun WatchPlayerOverlay(
    exoPlayer: ExoPlayer,
    playerState: PlayerUiState,
    progressFlow: StateFlow<PlaybackProgress>,
    preferences: UserPreferences,
    isFavorited: Boolean,
    isSavedToPlaylist: Boolean,
    isInPictureInPicture: Boolean = false,
    onCollapse: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onPlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekBy: (Long) -> Unit,
    onPlayPrevious: () -> Unit,
    onPlayNext: () -> Unit,
    onSelectSource: (StreamSource) -> Unit,
    onSelectSpeed: (Float) -> Unit,
    onSwitchToMirror: () -> Unit,
    onRetry: () -> Unit,
    onSwitchInstanceAndRetry: () -> Unit,
    onSkipManualSegment: () -> Unit,
    onUnskipSegment: () -> Unit,
    onToggleSubscribe: () -> Unit,
    onToggleFavorite: (VideoItem) -> Unit,
    onOpenBookmarkSheet: (VideoItem) -> Unit,
    onOpenCommentsSheet: (VideoItem) -> Unit,
    onAddToQueue: (VideoItem) -> Unit,
    onOpenChannel: (String) -> Unit,
    onPlayQueueItem: (VideoItem) -> Unit,
    onToggleAudioOnly: () -> Unit = {},
    onToggleAmbientMode: () -> Unit = {},
    onToggleDanmaku: () -> Unit = {},
    onToggleLoop: () -> Unit = {},
    onSelectCustomPlayMode: (CustomPlayMode) -> Unit = {},
    onOpenSleepTimer: () -> Unit = {},
    onOpenDanmakuSettings: () -> Unit = {},
    onOpenQueueSheet: () -> Unit = {},
    onOpenFloatingOverlay: () -> Unit = {},
    onSendDanmaku: (String) -> Unit = {}
) {
    val activeVideo = playerState.activeVideo ?: return
    val detail = playerState.videoDetail
    val context = LocalContext.current
    val accent = MaterialTheme.colorScheme.primary
    val onAccent = MaterialTheme.colorScheme.onPrimary

    BackHandler(enabled = !isInPictureInPicture) {
        if (playerState.isFullscreen) {
            onToggleFullscreen()
        } else {
            onCollapse()
        }
    }

    DisposableEffect(playerState.isFullscreen) {
        val activity = context as? Activity
        if (activity != null) {
            val window = activity.window
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            if (playerState.isFullscreen) {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                controller.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose {
            val act = context as? Activity
            if (act != null && playerState.isFullscreen) {
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                WindowCompat.getInsetsController(act.window, act.window.decorView)
                    .show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    var controlsVisible by remember { mutableStateOf(true) }
    var descriptionExpanded by remember(activeVideo.videoId) { mutableStateOf(false) }
    var seekFlashDirection by remember { mutableIntStateOf(0) }

    LaunchedEffect(seekFlashDirection) {
        if (seekFlashDirection != 0) {
            delay(550L)
            seekFlashDirection = 0
        }
    }

    LaunchedEffect(controlsVisible, playerState.isPlaying) {
        if (controlsVisible && playerState.isPlaying) {
            delay(3200L)
            controlsVisible = false
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag("watch_player_overlay"),
        color = MaterialTheme.colorScheme.background
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Ambient Mode glow softly bleeding behind the upper watch page
            if (preferences.ambientModeEnabled && !playerState.isFullscreen && !isInPictureInPicture) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp)
                        .align(Alignment.TopCenter)
                ) {
                    AsyncImage(
                        model = activeVideo.thumbnailUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .blur(48.dp)
                            .alpha(0.32f)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.Transparent,
                                        MaterialTheme.colorScheme.background.copy(alpha = 0.72f),
                                        MaterialTheme.colorScheme.background
                                    )
                                )
                            )
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (!playerState.isFullscreen && !isInPictureInPicture) Modifier.statusBarsPadding()
                        else Modifier
                    )
            ) {
                // Persistent video viewport
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (playerState.isFullscreen || isInPictureInPicture) Modifier.fillMaxSize()
                            else Modifier.aspectRatio(16f / 9f)
                        )
                        .background(Color.Black)
                        .pointerInput(isInPictureInPicture) {
                            if (!isInPictureInPicture) {
                                detectTapGestures(
                                    onTap = { controlsVisible = !controlsVisible },
                                    onDoubleTap = { offset ->
                                        if (offset.x < size.width / 2f) {
                                            onSeekBy(-10_000L)
                                            seekFlashDirection = -1
                                        } else {
                                            onSeekBy(10_000L)
                                            seekFlashDirection = 1
                                        }
                                    }
                                )
                            }
                        }
                ) {
                    if (playerState.usePrivacyEmbedFallback) {
                        PrivacyEmbedWebView(
                            videoId = activeVideo.videoId,
                            proxyEmbedUrls = playerState.proxyEmbedUrls,
                            onMinimize = if (playerState.isFullscreen) onToggleFullscreen else onCollapse
                        )
                    } else {
                        AndroidView(
                            factory = { ctx ->
                                PlayerView(ctx).apply {
                                    useController = false
                                    player = exoPlayer
                                }
                            },
                            update = { view ->
                                if (view.player != exoPlayer) {
                                    view.player = exoPlayer
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )

                        if (preferences.audioOnlyMode) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color(0xFF0B0B0E)),
                                contentAlignment = Alignment.Center
                            ) {
                                AsyncImage(
                                    model = activeVideo.thumbnailUrl,
                                    contentDescription = activeVideo.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .blur(18.dp)
                                        .alpha(0.35f)
                                )
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = Color.Black.copy(alpha = 0.72f),
                                    border = BorderStroke(1.dp, accent.copy(alpha = 0.5f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.GraphicEq,
                                            contentDescription = null,
                                            tint = accent,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Column {
                                            Text(
                                                text = "Audio-Only Battery Saver",
                                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                                color = Color.White
                                            )
                                            Text(
                                                text = "Video decoding paused to save battery",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White.copy(alpha = 0.72f)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Optimistic thumbnail backdrop while initial frame loads
                        androidx.compose.animation.AnimatedVisibility(
                            visible = playerState.isLoading && !playerState.isPlaying && !preferences.audioOnlyMode,
                            enter = fadeIn(tween(120)),
                            exit = fadeOut(tween(260)),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            Box(modifier = Modifier.fillMaxSize()) {
                                AsyncImage(
                                    model = activeVideo.thumbnailUrl,
                                    contentDescription = activeVideo.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Color.Black.copy(alpha = 0.45f))
                                )
                            }
                        }
                    }

                    // Danmaku scrolling comments overlay
                    if (preferences.danmakuEnabled && !isInPictureInPicture) {
                        DanmakuOverlay(
                            messages = playerState.danmakuMessages,
                            isPlaying = playerState.isPlaying,
                            opacity = preferences.danmakuOpacity,
                            speedMultiplier = preferences.danmakuSpeed,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    if ((playerState.isLoading || playerState.isBuffering) && !playerState.usePrivacyEmbedFallback) {
                        CircularProgressIndicator(
                            color = accent,
                            strokeWidth = 3.dp,
                            modifier = Modifier
                                .size(40.dp)
                                .align(Alignment.Center)
                        )
                    }

                    // Double-tap seek feedback
                    androidx.compose.animation.AnimatedVisibility(
                        visible = seekFlashDirection != 0 && !playerState.usePrivacyEmbedFallback && !isInPictureInPicture,
                        enter = fadeIn(tween(120)) + scaleIn(initialScale = 0.8f),
                        exit = fadeOut(tween(220)) + scaleOut(targetScale = 1.08f),
                        modifier = Modifier
                            .align(if (seekFlashDirection < 0) Alignment.CenterStart else Alignment.CenterEnd)
                            .padding(horizontal = 36.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.65f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = if (seekFlashDirection < 0) Icons.Rounded.Replay10 else Icons.Rounded.Forward10,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                                Text(
                                    text = if (seekFlashDirection < 0) "-10s" else "+10s",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White
                                )
                            }
                        }
                    }

                    if (playerState.errorMessage != null && !playerState.usePrivacyEmbedFallback && !isInPictureInPicture) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.82f))
                                .padding(16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = playerState.errorMessage,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = onRetry) {
                                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Retry")
                                    }
                                    OutlinedButton(onClick = onSwitchInstanceAndRetry) {
                                        Text("Switch Instance", color = Color.White)
                                    }
                                }
                            }
                        }
                    }

                    androidx.compose.animation.AnimatedVisibility(
                        visible = controlsVisible && playerState.errorMessage == null && !playerState.usePrivacyEmbedFallback && !isInPictureInPicture,
                        enter = fadeIn(tween(160)),
                        exit = fadeOut(tween(180)),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        PlayerControlsOverlay(
                            playerState = playerState,
                            progressFlow = progressFlow,
                            preferences = preferences,
                            onCollapse = if (playerState.isFullscreen) onToggleFullscreen else onCollapse,
                            onPlayPause = onPlayPause,
                            onSeekTo = onSeekTo,
                            onPlayPrevious = onPlayPrevious,
                            onPlayNext = onPlayNext,
                            onToggleFullscreen = onToggleFullscreen,
                            onSelectSource = onSelectSource,
                            onSelectSpeed = onSelectSpeed,
                            onSwitchToMirror = onSwitchToMirror,
                            onToggleAudioOnly = onToggleAudioOnly,
                            onToggleDanmaku = onToggleDanmaku,
                            onToggleAmbientMode = onToggleAmbientMode,
                            onSelectCustomPlayMode = onSelectCustomPlayMode,
                            onOpenSleepTimer = onOpenSleepTimer,
                            onOpenFloatingOverlay = onOpenFloatingOverlay
                        )
                    }

                    // SponsorBlock Manual Skip Pill
                    androidx.compose.animation.AnimatedVisibility(
                        visible = playerState.activeManualSegment != null && !isInPictureInPicture,
                        enter = fadeIn() + scaleIn(initialScale = 0.9f),
                        exit = fadeOut() + scaleOut(targetScale = 0.9f),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 14.dp, bottom = if (controlsVisible) 62.dp else 14.dp)
                    ) {
                        playerState.activeManualSegment?.let { seg ->
                            FilledTonalButton(
                                onClick = onSkipManualSegment,
                                modifier = Modifier.testTag("sponsorblock_manual_skip_btn"),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = segmentColor(seg.category),
                                    contentColor = Color.Black
                                )
                            ) {
                                Icon(Icons.Rounded.SkipNext, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Skip ${seg.category.displayName}", fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    // SponsorBlock Auto-Skipped Banner
                    androidx.compose.animation.AnimatedVisibility(
                        visible = playerState.lastAutoSkippedSegment != null && !isInPictureInPicture,
                        enter = fadeIn() + scaleIn(initialScale = 0.92f),
                        exit = fadeOut(),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(12.dp)
                    ) {
                        playerState.lastAutoSkippedSegment?.let { skipped ->
                            Surface(
                                color = Color.Black.copy(alpha = 0.85f),
                                shape = RoundedCornerShape(24.dp),
                                modifier = Modifier.testTag("sponsorblock_unskip_banner")
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Shield,
                                        contentDescription = null,
                                        tint = segmentColor(skipped.category),
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Skipped ${skipped.category.displayName}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White
                                    )
                                    Surface(
                                        onClick = onUnskipSegment,
                                        shape = RoundedCornerShape(16.dp),
                                        color = Color.White.copy(alpha = 0.16f)
                                    ) {
                                        Text(
                                            text = stringResource(R.string.action_unskip),
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (!playerState.isFullscreen && !isInPictureInPicture) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .navigationBarsPadding(),
                        contentPadding = PaddingValues(bottom = 28.dp)
                    ) {
                        // Selectable/Copyable Title + Channel + Stats header
                        item(key = "watch_header") {
                            val channelId = detail?.channelId?.ifBlank { activeVideo.channelId } ?: activeVideo.channelId
                            val channelName = detail?.channelName?.ifBlank { activeVideo.channelName } ?: activeVideo.channelName
                            val avatar = detail?.channelAvatarUrl?.ifBlank { activeVideo.channelAvatarUrl } ?: activeVideo.channelAvatarUrl
                            val resolvedTitle = detail?.title?.ifBlank { activeVideo.title } ?: activeVideo.title

                            AnimatedContent(
                                targetState = activeVideo.videoId to resolvedTitle,
                                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
                                label = "watch_title_transition"
                            ) { (_, titleText) ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { descriptionExpanded = !descriptionExpanded }
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .padding(top = 2.dp)
                                            .clip(CircleShape)
                                            .clickable { if (channelId.isNotBlank()) onOpenChannel(channelId) }
                                    ) {
                                        ChannelAvatar(avatarUrl = avatar, name = channelName, sizeDp = 36)
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        SelectionContainer {
                                            Text(
                                                text = titleText,
                                                style = MaterialTheme.typography.titleMedium.copy(
                                                    fontSize = 15.5.sp,
                                                    lineHeight = 21.sp,
                                                    fontWeight = FontWeight.SemiBold
                                                ),
                                                color = MaterialTheme.colorScheme.onBackground,
                                                maxLines = if (descriptionExpanded) 4 else 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        val statsLine = buildList {
                                            if (channelName.isNotBlank()) add(channelName)
                                            if (!preferences.hideCounts) {
                                                val views = detail?.viewsFormatted?.ifBlank { activeVideo.viewsFormatted }
                                                    ?: activeVideo.viewsFormatted
                                                if (views.isNotBlank()) add("$views views")
                                            }
                                            val published = detail?.publishedText?.ifBlank { activeVideo.publishedText }
                                                ?: activeVideo.publishedText
                                            if (published.isNotBlank()) add(published)
                                        }.joinToString(" • ")
                                        SelectionContainer {
                                            Text(
                                                text = statsLine,
                                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    Icon(
                                        imageVector = if (descriptionExpanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                                        contentDescription = "Toggle description",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        }

                        // 5-Column Icon-Above-Label Action Strip
                        item(key = "watch_action_strip") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val likeLabel = if (!preferences.hideCounts && (detail?.likesCount ?: 0L) > 0L) {
                                    Formatters.formatCompactCount(detail!!.likesCount)
                                } else if (isFavorited) "Liked" else "Like"

                                WatchIconAction(
                                    icon = if (isFavorited) Icons.Filled.ThumbUp else Icons.Outlined.ThumbUp,
                                    label = likeLabel,
                                    active = isFavorited,
                                    onClick = { onToggleFavorite(activeVideo) },
                                    modifier = Modifier.weight(1f)
                                )
                                WatchIconAction(
                                    icon = Icons.Outlined.ChatBubbleOutline,
                                    label = "Comments",
                                    active = false,
                                    onClick = { onOpenCommentsSheet(activeVideo) },
                                    modifier = Modifier.weight(1f)
                                )
                                WatchIconAction(
                                    icon = Icons.Outlined.Share,
                                    label = "Share",
                                    active = false,
                                    onClick = {
                                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_SUBJECT, activeVideo.title)
                                            putExtra(Intent.EXTRA_TEXT, "https://www.youtube.com/watch?v=${activeVideo.videoId}")
                                        }
                                        context.startActivity(Intent.createChooser(shareIntent, "Share video"))
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                WatchIconAction(
                                    icon = Icons.Rounded.QueuePlayNext,
                                    label = "Queue",
                                    active = false,
                                    onClick = { onAddToQueue(activeVideo) },
                                    modifier = Modifier.weight(1f)
                                )
                                WatchIconAction(
                                    icon = if (isSavedToPlaylist) Icons.Filled.Bookmark else Icons.AutoMirrored.Rounded.PlaylistAdd,
                                    label = if (isSavedToPlaylist) "Saved" else "Save",
                                    active = isSavedToPlaylist,
                                    onClick = { onOpenBookmarkSheet(activeVideo) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        // Quick Power-Feature Utility Chips (Danmaku, Audio-Only, Loop, Sleep Timer, Ambient, Queue, Copy)
                        item(key = "watch_utility_chips") {
                            WatchUtilityChipsRow(
                                activeVideo = activeVideo,
                                playerState = playerState,
                                preferences = preferences,
                                onToggleDanmaku = onToggleDanmaku,
                                onToggleAudioOnly = onToggleAudioOnly,
                                onToggleLoop = onToggleLoop,
                                onToggleAmbientMode = onToggleAmbientMode,
                                onOpenSleepTimer = onOpenSleepTimer,
                                onOpenQueueSheet = onOpenQueueSheet,
                                onOpenFloatingOverlay = onOpenFloatingOverlay,
                                onOpenDanmakuSettings = onOpenDanmakuSettings
                            )
                        }

                        if (preferences.danmakuEnabled) {
                            item(key = "danmaku_composer") {
                                DanmakuComposerBar(onSendDanmaku = onSendDanmaku)
                            }
                        }

                        // Subscribe Pill Container
                        item(key = "watch_subscribe_card") {
                            val channelId = detail?.channelId?.ifBlank { activeVideo.channelId } ?: activeVideo.channelId
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        onClick = { if (channelId.isNotBlank()) onOpenChannel(channelId) },
                                        shape = CircleShape,
                                        color = Color.Transparent,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                        modifier = Modifier.size(38.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Outlined.Notifications,
                                                contentDescription = "Channel profile",
                                                tint = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.size(19.dp)
                                            )
                                        }
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Button(
                                        onClick = onToggleSubscribe,
                                        shape = RoundedCornerShape(14.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (playerState.isSubscribed) {
                                                MaterialTheme.colorScheme.surfaceContainerHigh
                                            } else {
                                                accent
                                            },
                                            contentColor = if (playerState.isSubscribed) {
                                                MaterialTheme.colorScheme.onSurface
                                            } else {
                                                onAccent
                                            }
                                        ),
                                        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 8.dp),
                                        modifier = Modifier.testTag("watch_subscribe_button")
                                    ) {
                                        Text(
                                            text = if (playerState.isSubscribed) "Subscribed" else "Subscribe",
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 14.sp
                                            )
                                        )
                                    }
                                }
                            }
                        }

                        // Expandable & Copyable Description
                        val descText = detail?.description.orEmpty().replace(Regex("<[^>]*>"), "")
                        if (descriptionExpanded && descText.isNotBlank()) {
                            item(key = "watch_description") {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 4.dp)
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = "Description",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.weight(1f)
                                            )
                                            IconButton(
                                                onClick = { CopyHelper.copyText(context, "description", descText) },
                                                modifier = Modifier.size(34.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.ContentCopy,
                                                    contentDescription = "Copy description",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        SelectionContainer {
                                            Text(
                                                text = descText,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Up Next Split Cards
                        if (!preferences.hideRelatedVideos && playerState.queue.isNotEmpty()) {
                            item(key = "watch_up_next_header") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Videos you might like",
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = MaterialTheme.colorScheme.onBackground,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Surface(
                                        onClick = onOpenQueueSheet,
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainer
                                    ) {
                                        Text(
                                            text = "Edit Queue",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = accent,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }

                            items(
                                items = playerState.queue.filterNot {
                                    it.videoId == activeVideo.videoId || (preferences.hideShorts && it.isShort)
                                }.take(12),
                                key = { "queue_${it.videoId}" }
                            ) { upNext ->
                                SplitVideoRowCard(
                                    video = upNext,
                                    hideCounts = preferences.hideCounts,
                                    onClick = { onPlayQueueItem(upNext) }
                                )
                            }
                        }

                        // Inline Copyable Comments below Up Next
                        if (!preferences.hideComments) {
                            item(key = "watch_comments_header") {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp)
                                ) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    Spacer(Modifier.height(12.dp))
                                    Text(
                                        text = "Comments",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                }
                            }

                            if (playerState.isCommentsLoading) {
                                item(key = "watch_comments_loading") {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(16.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        CircularProgressIndicator(modifier = Modifier.size(24.dp), color = accent)
                                    }
                                }
                            } else if (playerState.comments.isEmpty()) {
                                item(key = "watch_comments_empty") {
                                    Text(
                                        text = "No comments returned for this video.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                    )
                                }
                            } else {
                                items(
                                    items = playerState.comments.take(15),
                                    key = { "comment_${it.commentId}" }
                                ) { comment ->
                                    CommentRow(comment = comment)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
