package com.example.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.VideoItem
import com.example.data.remote.Formatters
import com.example.ui.components.CompactVideoRow
import com.example.ui.viewmodel.LibraryViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistDetailScreen(
    playlistId: Long,
    libraryViewModel: LibraryViewModel,
    hideCounts: Boolean,
    onBack: () -> Unit,
    onPlayVideos: (VideoItem, List<VideoItem>) -> Unit
) {
    val playlistWithItems by libraryViewModel.observePlaylist(playlistId).collectAsStateWithLifecycle(initialValue = null)
    val itemsList = playlistWithItems?.items.orEmpty().map { item ->
        VideoItem(
            videoId = item.videoId,
            title = item.title,
            channelId = item.channelId,
            channelName = item.channelName,
            channelHandle = item.channelHandle,
            channelAvatarUrl = item.channelAvatarUrl,
            thumbnailUrl = item.thumbnailUrl,
            durationSeconds = item.durationSeconds,
            durationFormatted = Formatters.formatDuration(item.durationSeconds)
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(playlistWithItems?.playlist?.name ?: "Playlist") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (itemsList.isNotEmpty()) {
                        Button(
                            onClick = { onPlayVideos(itemsList.first(), itemsList) },
                            modifier = Modifier.padding(end = 8.dp)
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("Play All")
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                modifier = Modifier.statusBarsPadding()
            )
        }
    ) { padding ->
        if (itemsList.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "This playlist is empty. Tap the bookmark icon on any video to add it.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(24.dp)
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(vertical = 8.dp)
            ) {
                items(itemsList, key = { "pli_${it.videoId}" }) { video ->
                    CompactVideoRow(
                        video = video,
                        hideCounts = hideCounts,
                        onClick = { onPlayVideos(video, itemsList) },
                        trailingContent = {
                            IconButton(onClick = { libraryViewModel.removeFromPlaylist(playlistId, video) }) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Remove from playlist",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    )
                }
            }
        }
    }
}
