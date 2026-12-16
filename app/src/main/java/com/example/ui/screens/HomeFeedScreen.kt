package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.FolderSpecial
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Subscriptions
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.CustomFeedEntity
import com.example.data.local.FolderGroupEntity
import com.example.data.local.SubscriptionEntity
import com.example.data.model.FeedCategory
import com.example.data.model.UserPreferences
import com.example.data.model.VideoItem
import com.example.ui.components.ChannelAvatar
import com.example.ui.components.FilterPillStrip
import com.example.ui.components.FreeTubeTopBar
import com.example.ui.components.VideoFeedCard
import com.example.ui.viewmodel.FeedFilterSelection
import com.example.ui.viewmodel.FeedUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeFeedScreen(
    feedState: FeedUiState,
    preferences: UserPreferences,
    folderGroups: List<FolderGroupEntity>,
    customFeeds: List<CustomFeedEntity> = emptyList(),
    subscriptions: List<SubscriptionEntity>,
    favoriteVideoIds: Set<String>,
    savedVideoIds: Set<String>,
    subsOnlyMode: Boolean,
    onSelectFilter: (FeedFilterSelection) -> Unit,
    onRefresh: () -> Unit,
    onSwitchInstanceAndRetry: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAlertsSheet: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenShorts: () -> Unit = {},
    onOpenCreateCustomFeed: () -> Unit = {},
    onOpenCreateGroup: () -> Unit,
    onVideoClick: (VideoItem) -> Unit,
    onChannelClick: (String) -> Unit,
    onLikeClick: (VideoItem) -> Unit,
    onCommentsClick: (VideoItem) -> Unit,
    onBookmarkClick: (VideoItem) -> Unit,
    onMoreClick: (VideoItem) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        FreeTubeTopBar(
            alertCount = feedState.newUploadsAlertItems.size,
            onSearchClick = onOpenSearch,
            onAlertsClick = onOpenAlertsSheet,
            onSettingsClick = onOpenSettings
        )

        // Circular Channel Stories / Quick-Access row matching Screen 1 of the reference mockup
        ChannelStoriesStrip(
            subscriptions = subscriptions,
            feedVideos = feedState.videos,
            onCreateGroupClick = onOpenCreateGroup,
            onChannelClick = onChannelClick
        )

        FilterPillStrip(
            selectedFilter = feedState.selectedFilter,
            folderGroups = folderGroups,
            customFeeds = customFeeds,
            hideExplore = subsOnlyMode || preferences.hideExploreTab,
            showShortsPill = !subsOnlyMode && !preferences.hideExploreTab && !preferences.hideShorts,
            onSelectFilter = onSelectFilter,
            onOpenShorts = onOpenShorts,
            onOpenCreateCustomFeed = onOpenCreateCustomFeed
        )

        PullToRefreshBox(
            isRefreshing = feedState.isLoading && feedState.videos.isNotEmpty(),
            onRefresh = onRefresh,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            val feedModeKey = when {
                feedState.isLoading && feedState.videos.isEmpty() -> "loading"
                feedState.errorMessage != null && feedState.videos.isEmpty() -> "error"
                feedState.videos.isEmpty() -> "empty"
                else -> "content_${feedState.selectedFilter}"
            }
            AnimatedContent(
                targetState = feedModeKey,
                transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(140)) },
                label = "feed_content_transition"
            ) { mode ->
                when {
                    mode == "loading" -> FeedSkeletonList()
                    mode == "error" -> InstanceErrorState(
                        errorMessage = feedState.errorMessage.orEmpty(),
                        activeInstance = preferences.activeInstanceUrl,
                        onRetry = onRefresh,
                        onSwitchInstance = onSwitchInstanceAndRetry
                    )
                    mode == "empty" -> EmptyFeedState(
                        isSubscriptionsView = subsOnlyMode ||
                            feedState.selectedFilter == FeedFilterSelection.Category(FeedCategory.SUBS) ||
                            feedState.selectedFilter is FeedFilterSelection.FolderGroup,
                        onSearchClick = onOpenSearch,
                        onRefresh = onRefresh
                    )
                    else -> {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("video_feed_list"),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(top = 2.dp, bottom = 24.dp)
                        ) {
                            items(
                                items = feedState.videos,
                                key = { it.videoId },
                                contentType = { "video_card" }
                            ) { video ->
                                VideoFeedCard(
                                    video = video,
                                    isFavorited = video.videoId in favoriteVideoIds,
                                    isSavedToPlaylist = video.videoId in savedVideoIds,
                                    hideCounts = preferences.hideCounts,
                                    hideComments = preferences.hideComments,
                                    onVideoClick = { onVideoClick(video) },
                                    onChannelClick = {
                                        if (video.channelId.isNotBlank()) onChannelClick(video.channelId)
                                    },
                                    onLikeClick = { onLikeClick(video) },
                                    onCommentsClick = { onCommentsClick(video) },
                                    onBookmarkClick = { onBookmarkClick(video) },
                                    onMoreClick = { onMoreClick(video) },
                                    modifier = Modifier.animateItem()
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class StoryChannelItem(
    val channelId: String,
    val name: String,
    val avatarUrl: String
)

@Composable
private fun ChannelStoriesStrip(
    subscriptions: List<SubscriptionEntity>,
    feedVideos: List<VideoItem>,
    onCreateGroupClick: () -> Unit,
    onChannelClick: (String) -> Unit
) {
    val storyChannels = remember(subscriptions, feedVideos) {
        val fromSubs = subscriptions.map {
            StoryChannelItem(it.channelId, it.name, it.avatarUrl)
        }
        val fromFeed = feedVideos
            .filter { it.channelId.isNotBlank() && it.channelName.isNotBlank() }
            .map { StoryChannelItem(it.channelId, it.channelName, it.channelAvatarUrl) }
        (fromSubs + fromFeed).distinctBy { it.channelId }.take(12)
    }

    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .padding(top = 4.dp, bottom = 8.dp),
        contentPadding = PaddingValues(horizontal = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.Top
    ) {
        item(key = "story_add_group") {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(60.dp)
                    .clickable(onClick = onCreateGroupClick)
                    .testTag("story_create_group_button")
            ) {
                Box(modifier = Modifier.size(56.dp)) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.size(54.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.FolderSpecial,
                                contentDescription = "Create folder group",
                                tint = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.size(23.dp)
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(5.dp))
                Text(
                    text = "Groups",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        items(
            items = storyChannels,
            key = { "story_${it.channelId}" }
        ) { ch ->
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(60.dp)
                    .clickable { onChannelClick(ch.channelId) }
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.Transparent,
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.size(56.dp)
                ) {
                    Box(
                        modifier = Modifier.padding(2.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        ChannelAvatar(
                            avatarUrl = ch.avatarUrl,
                            name = ch.name,
                            sizeDp = 50
                        )
                    }
                }
                Spacer(modifier = Modifier.height(5.dp))
                Text(
                    text = ch.name,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun FeedSkeletonList() {
    val transition = rememberInfiniteTransition(label = "skeleton_pulse")
    val pulseAlpha by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.78f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 750),
            repeatMode = RepeatMode.Reverse
        ),
        label = "skeleton_alpha"
    )
    val shimmerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = pulseAlpha)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp)
    ) {
        items(3) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(shimmerColor)
                )
                Column(
                    modifier = Modifier.padding(vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.86f)
                            .height(16.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(shimmerColor)
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(shimmerColor)
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.45f)
                                .height(13.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(shimmerColor)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InstanceErrorState(
    errorMessage: String,
    activeInstance: String,
    onRetry: () -> Unit,
    onSwitchInstance: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.SwapHoriz,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(40.dp)
                )
                Text(
                    text = "Instance Connection Issue",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = stringResource(R.string.msg_instance_error),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Current: $activeInstance\n$errorMessage",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = onSwitchInstance,
                        modifier = Modifier.testTag("switch_instance_retry_button")
                    ) {
                        Text("Switch Instance & Retry")
                    }
                    OutlinedButton(onClick = onRetry) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Retry")
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyFeedState(
    isSubscriptionsView: Boolean,
    onSearchClick: () -> Unit,
    onRefresh: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Subscriptions,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(48.dp)
            )
            Text(
                text = if (isSubscriptionsView) "Your private feed is empty" else "No videos to display",
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = if (isSubscriptionsView) {
                    stringResource(R.string.msg_no_subscriptions)
                } else {
                    "Try refreshing or selecting a different category or instance."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = onSearchClick) {
                    Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Search Channels")
                }
                FilledTonalButton(onClick = onRefresh) {
                    Text("Refresh")
                }
            }
        }
    }
}
