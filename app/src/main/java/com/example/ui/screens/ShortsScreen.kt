package com.example.ui.screens

import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueuePlayNext
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.example.data.model.VideoItem
import com.example.ui.components.ChannelAvatar
import com.example.ui.components.CopyHelper
import com.example.ui.components.PrivacyEmbedWebView
import com.example.ui.viewmodel.PlayerUiState

@OptIn(UnstableApi::class)
@Composable
fun ShortsScreen(
    exoPlayer: ExoPlayer,
    playerState: PlayerUiState,
    favoriteVideoIds: Set<String>,
    hideShortsEnabled: Boolean,
    onLoadShorts: (Boolean) -> Unit,
    onPlayShort: (VideoItem, List<VideoItem>) -> Unit,
    onPlayPause: () -> Unit,
    onToggleFavorite: (VideoItem) -> Unit,
    onOpenComments: (VideoItem) -> Unit,
    onAddToQueue: (VideoItem) -> Unit,
    onOpenChannel: (String) -> Unit,
    onShare: (VideoItem) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val shorts = playerState.shortsVideos

    LaunchedEffect(Unit) {
        if (shorts.isEmpty()) {
            onLoadShorts(false)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .testTag("shorts_screen")
    ) {
        when {
            hideShortsEnabled -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(28.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Shorts Hidden (Storage Saver On)",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Turn off \"Hide Shorts\" in Settings to browse the vertical Shorts feed.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.72f)
                    )
                    Spacer(Modifier.height(14.dp))
                    Button(onClick = onBack) { Text("Go Back") }
                }
            }

            playerState.isShortsLoading && shorts.isEmpty() -> {
                CircularProgressIndicator(
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.align(Alignment.Center)
                )
            }

            shorts.isEmpty() -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = playerState.shortsError ?: "No Shorts available right now.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = { onLoadShorts(true) }) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Reload Shorts")
                    }
                }
            }

            else -> {
                val pagerState = rememberPagerState(pageCount = { shorts.size })

                LaunchedEffect(pagerState.currentPage, shorts) {
                    val target = shorts.getOrNull(pagerState.currentPage) ?: return@LaunchedEffect
                    if (playerState.activeVideo?.videoId != target.videoId) {
                        onPlayShort(target, shorts)
                    }
                }

                VerticalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize()
                ) { page ->
                    val shortVideo = shorts[page]
                    val isCurrent = page == pagerState.currentPage
                    val isActivePlaying = isCurrent && playerState.activeVideo?.videoId == shortVideo.videoId
                    val isFav = shortVideo.videoId in favoriteVideoIds

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black)
                            .clickable {
                                if (isActivePlaying) onPlayPause() else onPlayShort(shortVideo, shorts)
                            }
                    ) {
                        if (isActivePlaying && playerState.usePrivacyEmbedFallback) {
                            PrivacyEmbedWebView(
                                videoId = shortVideo.videoId,
                                proxyEmbedUrls = playerState.proxyEmbedUrls,
                                onMinimize = onBack
                            )
                        } else if (isActivePlaying && !playerState.isLoading) {
                            AndroidView(
                                factory = { ctx ->
                                    PlayerView(ctx).apply {
                                        useController = false
                                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                                        player = exoPlayer
                                    }
                                },
                                update = { view ->
                                    if (view.player != exoPlayer) view.player = exoPlayer
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            AsyncImage(
                                model = shortVideo.thumbnailUrl,
                                contentDescription = shortVideo.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        // Bottom gradient for legible captions
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(250.dp)
                                .align(Alignment.BottomCenter)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.88f))
                                    )
                                )
                        )

                        if (isActivePlaying && (playerState.isLoading || playerState.isBuffering)) {
                            CircularProgressIndicator(
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.align(Alignment.Center)
                            )
                        } else if (isActivePlaying && !playerState.isPlaying) {
                            Surface(
                                shape = CircleShape,
                                color = Color.Black.copy(alpha = 0.55f),
                                modifier = Modifier
                                    .size(64.dp)
                                    .align(Alignment.Center)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = "Play",
                                        tint = Color.White,
                                        modifier = Modifier.size(36.dp)
                                    )
                                }
                            }
                        }

                        // Right action rail
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .navigationBarsPadding()
                                .padding(end = 12.dp, bottom = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            ShortsRailAction(
                                icon = if (isFav) Icons.Filled.ThumbUp else Icons.Outlined.ThumbUp,
                                label = if (isFav) "Liked" else "Like",
                                tint = if (isFav) MaterialTheme.colorScheme.primary else Color.White,
                                onClick = { onToggleFavorite(shortVideo) }
                            )
                            ShortsRailAction(
                                icon = Icons.Outlined.ChatBubbleOutline,
                                label = "Comments",
                                onClick = { onOpenComments(shortVideo) }
                            )
                            ShortsRailAction(
                                icon = Icons.Rounded.QueuePlayNext,
                                label = "Queue",
                                onClick = { onAddToQueue(shortVideo) }
                            )
                            ShortsRailAction(
                                icon = Icons.Outlined.ContentCopy,
                                label = "Copy",
                                onClick = {
                                    CopyHelper.copyText(
                                        context,
                                        "Short link",
                                        "https://www.youtube.com/shorts/${shortVideo.videoId}"
                                    )
                                }
                            )
                            ShortsRailAction(
                                icon = Icons.Outlined.Share,
                                label = "Share",
                                onClick = { onShare(shortVideo) }
                            )
                        }

                        // Bottom-left metadata with selectable/copyable title
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .navigationBarsPadding()
                                .padding(start = 16.dp, end = 84.dp, bottom = 24.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.clickable {
                                    if (shortVideo.channelId.isNotBlank()) {
                                        onOpenChannel(shortVideo.channelId)
                                    }
                                }
                            ) {
                                ChannelAvatar(
                                    avatarUrl = shortVideo.channelAvatarUrl,
                                    name = shortVideo.channelName,
                                    sizeDp = 34
                                )
                                Text(
                                    text = shortVideo.channelHandle.ifBlank { shortVideo.channelName },
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            SelectionContainer {
                                Text(
                                    text = shortVideo.title,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        color = Color.White,
                                        lineHeight = 20.sp
                                    ),
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // Top floating header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.45f))
                    .testTag("shorts_back_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
            }
            Spacer(Modifier.width(10.dp))
            Text(
                text = "Shorts",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
                modifier = Modifier.weight(1f)
            )
            Surface(
                onClick = { onLoadShorts(true) },
                shape = RoundedCornerShape(18.dp),
                color = Color.Black.copy(alpha = 0.5f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Rounded.RepeatOne, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                    Text("Refresh", style = MaterialTheme.typography.labelMedium, color = Color.White)
                }
            }
        }
    }
}

@Composable
private fun ShortsRailAction(
    icon: ImageVector,
    label: String,
    tint: Color = Color.White,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 4.dp)
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(28.dp))
        Spacer(Modifier.height(2.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White)
    }
}
