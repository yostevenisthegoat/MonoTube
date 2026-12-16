package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.model.UserPreferences
import com.example.data.model.VideoItem
import com.example.ui.components.ChannelAvatar
import com.example.ui.components.CopyHelper
import com.example.ui.components.VideoFeedCard
import com.example.ui.viewmodel.ChannelViewModel

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ChannelDetailScreen(
    channelId: String,
    channelViewModel: ChannelViewModel,
    preferences: UserPreferences,
    favoriteVideoIds: Set<String>,
    savedVideoIds: Set<String>,
    onBack: () -> Unit,
    onVideoClick: (VideoItem) -> Unit,
    onLikeClick: (VideoItem) -> Unit,
    onCommentsClick: (VideoItem) -> Unit,
    onBookmarkClick: (VideoItem) -> Unit,
    onMoreClick: (VideoItem) -> Unit
) {
    LaunchedEffect(channelId) {
        channelViewModel.loadChannel(channelId)
    }

    val state by channelViewModel.uiState.collectAsStateWithLifecycle()
    val isSubscribed by channelViewModel.observeIsSubscribed(channelId).collectAsStateWithLifecycle()
    val folderGroups by channelViewModel.folderGroups.collectAsStateWithLifecycle()
    val assignedGroups by channelViewModel.observeAssignedGroups(channelId).collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = state.detail?.name ?: "Channel",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                modifier = Modifier.statusBarsPadding()
            )
        }
    ) { padding ->
        when {
            state.isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }

            state.errorMessage != null -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(state.errorMessage ?: "Error loading channel")
                        Spacer(Modifier.height(10.dp))
                        Button(onClick = { channelViewModel.loadChannel(channelId) }) {
                            Text("Retry")
                        }
                    }
                }
            }

            state.detail != null -> {
                val detail = state.detail!!
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    if (detail.bannerUrl.isNotBlank()) {
                        item(key = "banner") {
                            AsyncImage(
                                model = detail.bannerUrl,
                                contentDescription = detail.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(110.dp)
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            )
                        }
                    }

                    item(key = "channel_header") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                        ) {
                            val context = LocalContext.current
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                ChannelAvatar(avatarUrl = detail.avatarUrl, name = detail.name, sizeDp = 56)
                                Spacer(Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    SelectionContainer {
                                        Text(
                                            text = detail.name,
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        SelectionContainer {
                                            Text(
                                                text = detail.handle,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        if (detail.handle.isNotBlank()) {
                                            IconButton(
                                                onClick = { CopyHelper.copyText(context, "handle", detail.handle) },
                                                modifier = Modifier.size(28.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.ContentCopy,
                                                    contentDescription = "Copy channel handle",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                            }
                                        }
                                    }
                                    if (!preferences.hideCounts && detail.subscriberCountText.isNotBlank()) {
                                        Text(
                                            text = detail.subscriberCountText,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Button(onClick = { channelViewModel.toggleSubscription() }) {
                                    Text(if (isSubscribed) "Subscribed" else "Subscribe")
                                }
                            }
                            if (detail.description.isNotBlank()) {
                                Spacer(Modifier.height(8.dp))
                                SelectionContainer {
                                    Text(
                                        text = detail.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            if (isSubscribed && folderGroups.isNotEmpty()) {
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = "Folder Groups",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    folderGroups.forEach { group ->
                                        val selected = group.groupId in assignedGroups
                                        FilterChip(
                                            selected = selected,
                                            onClick = {
                                                channelViewModel.toggleGroupMembership(
                                                    channelId = detail.channelId,
                                                    groupId = group.groupId,
                                                    assign = !selected
                                                )
                                            },
                                            label = { Text(group.name) }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    items(detail.videos, key = { "cv_${it.videoId}" }) { video ->
                        VideoFeedCard(
                            video = video,
                            isFavorited = video.videoId in favoriteVideoIds,
                            isSavedToPlaylist = video.videoId in savedVideoIds,
                            hideCounts = preferences.hideCounts,
                            hideComments = preferences.hideComments,
                            onVideoClick = { onVideoClick(video) },
                            onChannelClick = {},
                            onLikeClick = { onLikeClick(video) },
                            onCommentsClick = { onCommentsClick(video) },
                            onBookmarkClick = { onBookmarkClick(video) },
                            onMoreClick = { onMoreClick(video) }
                        )
                    }
                }
            }
        }
    }
}
