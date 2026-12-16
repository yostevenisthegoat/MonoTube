package com.example.ui.components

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Subscriptions
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.QueuePlayNext
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Subscriptions
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.PlaylistWithItems
import com.example.data.local.SubscriptionEntity
import com.example.data.model.CommentItem
import com.example.data.model.InstanceConfig
import com.example.data.model.VideoItem
import com.example.data.remote.Formatters
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommentsBottomSheet(
    video: VideoItem,
    comments: List<CommentItem>,
    isLoading: Boolean,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 260.dp, max = 540.dp)
        ) {
            Text(
                text = "Comments",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
            SelectionContainer {
                Text(
                    text = video.title,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
            Spacer(Modifier.height(8.dp))
            HorizontalDivider()
            if (isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            } else if (comments.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No comments returned by this instance.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(modifier = Modifier.fillMaxWidth()) {
                    items(comments, key = { it.commentId }) { item ->
                        CommentRow(comment = item)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SaveToPlaylistSheet(
    video: VideoItem,
    playlists: List<PlaylistWithItems>,
    onTogglePlaylist: (Long, VideoItem) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var newName by remember { mutableStateOf("") }
    var showCreate by remember { mutableStateOf(false) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Save video to...",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = { showCreate = !showCreate }) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("New playlist")
                }
            }

            if (showCreate) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        label = { Text("Playlist name") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = {
                            if (newName.isNotBlank()) {
                                onCreatePlaylist(newName)
                                newName = ""
                                showCreate = false
                            }
                        }
                    ) {
                        Text("Create")
                    }
                }
            }

            HorizontalDivider()

            playlists.forEach { pl ->
                val isChecked = pl.items.any { it.videoId == video.videoId }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onTogglePlaylist(pl.playlist.playlistId, video) }
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = isChecked,
                        onCheckedChange = { onTogglePlaylist(pl.playlist.playlistId, video) }
                    )
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = pl.playlist.name,
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Text(
                            text = "${pl.items.size} videos",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoMoreOptionsSheet(
    video: VideoItem,
    isSubscribed: Boolean,
    onPlayNext: () -> Unit = {},
    onAddToQueue: () -> Unit,
    onSaveToPlaylist: () -> Unit,
    onOpenChannel: () -> Unit,
    onToggleSubscribe: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp)
        ) {
            SelectionContainer {
                Text(
                    text = video.title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
            HorizontalDivider()
            ListItem(
                headlineContent = { Text("Play next (top of queue)") },
                leadingContent = { Icon(Icons.Rounded.QueuePlayNext, contentDescription = null) },
                modifier = Modifier.clickable {
                    onPlayNext()
                    onDismiss()
                }
            )
            ListItem(
                headlineContent = { Text("Add to queue (play later)") },
                leadingContent = { Icon(Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = null) },
                modifier = Modifier.clickable {
                    onAddToQueue()
                    onDismiss()
                }
            )
            ListItem(
                headlineContent = { Text("Copy title") },
                leadingContent = { Icon(Icons.Outlined.ContentCopy, contentDescription = null) },
                modifier = Modifier.clickable {
                    CopyHelper.copyText(context, "title", video.title)
                    onDismiss()
                }
            )
            ListItem(
                headlineContent = { Text("Copy video link") },
                leadingContent = { Icon(Icons.Outlined.ContentCopy, contentDescription = null) },
                modifier = Modifier.clickable {
                    CopyHelper.copyText(context, "video link", "https://www.youtube.com/watch?v=${video.videoId}")
                    onDismiss()
                }
            )
            ListItem(
                headlineContent = { Text("Save to playlist") },
                leadingContent = { Icon(Icons.Rounded.PlaylistAdd, contentDescription = null) },
                modifier = Modifier.clickable {
                    onDismiss()
                    onSaveToPlaylist()
                }
            )
            if (video.channelId.isNotBlank()) {
                ListItem(
                    headlineContent = { Text("Go to ${video.channelName}") },
                    leadingContent = { Icon(Icons.Rounded.Person, contentDescription = null) },
                    modifier = Modifier.clickable {
                        onDismiss()
                        onOpenChannel()
                    }
                )
                ListItem(
                    headlineContent = {
                        Text(if (isSubscribed) "Unsubscribe from ${video.channelName}" else "Subscribe locally to ${video.channelName}")
                    },
                    leadingContent = { Icon(Icons.Rounded.Subscriptions, contentDescription = null) },
                    modifier = Modifier.clickable {
                        onToggleSubscribe()
                        onDismiss()
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaybackQueueSheet(
    queue: List<VideoItem>,
    activeVideoId: String?,
    onPlayItem: (VideoItem) -> Unit,
    onMoveItem: (Int, Int) -> Unit,
    onRemoveItem: (String) -> Unit,
    onShuffleQueue: () -> Unit,
    onClearQueue: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 240.dp, max = 560.dp)
                .padding(bottom = 20.dp)
                .testTag("playback_queue_sheet")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Playback Queue (${queue.size})",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "Temporary Up Next queue — no playlist clutter",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onShuffleQueue) {
                    Icon(Icons.Rounded.Shuffle, contentDescription = "Shuffle upcoming")
                }
                IconButton(onClick = onClearQueue) {
                    Icon(Icons.Rounded.DeleteSweep, contentDescription = "Clear upcoming")
                }
            }
            HorizontalDivider()
            if (queue.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Queue is empty. Tap \"Add to queue\" on any video.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(modifier = Modifier.fillMaxWidth()) {
                    itemsIndexed(queue, key = { _, item -> "qsheet_${item.videoId}" }) { idx, item ->
                        val isPlaying = item.videoId == activeVideoId
                        Surface(
                            color = if (isPlaying) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                            else MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onPlayItem(item)
                                        onDismiss()
                                    }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (isPlaying) "▶" else "${idx + 1}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isPlaying) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.width(22.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontWeight = if (isPlaying) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = item.channelName,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                                IconButton(
                                    onClick = { onMoveItem(idx, idx - 1) },
                                    enabled = idx > 0,
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Move up", modifier = Modifier.size(18.dp))
                                }
                                IconButton(
                                    onClick = { onMoveItem(idx, idx + 1) },
                                    enabled = idx < queue.lastIndex,
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Move down", modifier = Modifier.size(18.dp))
                                }
                                if (!isPlaying) {
                                    IconButton(
                                        onClick = { onRemoveItem(item.videoId) },
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Remove from queue", modifier = Modifier.size(17.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CreateCustomFeedDialog(
    subscriptions: List<SubscriptionEntity>,
    onConfirm: (name: String, keywords: String, channelIds: List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var keywords by remember { mutableStateOf("") }
    val selectedChannelIds = remember { mutableStateListOf<String>() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Custom Feed") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Feed name (e.g. Dev & Retro)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = keywords,
                    onValueChange = { keywords = it },
                    label = { Text("Keywords (comma separated)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (subscriptions.isNotEmpty()) {
                    Text(
                        text = "Include subscribed channels (optional)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        subscriptions.take(12).forEach { sub ->
                            val selected = sub.channelId in selectedChannelIds
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    if (selected) selectedChannelIds.remove(sub.channelId)
                                    else selectedChannelIds.add(sub.channelId)
                                },
                                label = { Text(sub.name, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (name.isNotBlank()) {
                        onConfirm(name.trim(), keywords.trim(), selectedChannelIds.toList())
                        onDismiss()
                    }
                }
            ) { Text("Create") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun SleepTimerDialog(
    remainingSec: Long?,
    sleepAtEndOfVideo: Boolean,
    onSelectMinutes: (Int?) -> Unit,
    onToggleEndOfVideo: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Outlined.Bedtime, contentDescription = null) },
        title = { Text("Sleep Timer") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val statusText = when {
                    sleepAtEndOfVideo -> "Will pause at end of current video"
                    remainingSec != null -> "Remaining: ${Formatters.formatDuration(remainingSec)}"
                    else -> "Automatically pause playback after a set duration"
                }
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(4.dp))
                listOf(10, 15, 30, 45, 60).forEach { mins ->
                    Surface(
                        onClick = {
                            onSelectMinutes(mins)
                            onDismiss()
                        },
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "$mins minutes",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                }
                Surface(
                    onClick = {
                        onToggleEndOfVideo(true)
                        onDismiss()
                    },
                    shape = RoundedCornerShape(10.dp),
                    color = if (sleepAtEndOfVideo) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "End of current video",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }
        },
        confirmButton = {
            if (remainingSec != null || sleepAtEndOfVideo) {
                TextButton(
                    onClick = {
                        onSelectMinutes(null)
                        onDismiss()
                    }
                ) { Text("Turn Off") }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
fun DanmakuSettingsDialog(
    enabled: Boolean,
    opacity: Float,
    speed: Float,
    onToggleEnabled: () -> Unit,
    onOpacityChange: (Float) -> Unit,
    onSpeedChange: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Danmaku Overlay Settings") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Show Danmaku comments", modifier = Modifier.weight(1f))
                    Switch(checked = enabled, onCheckedChange = { onToggleEnabled() })
                }
                Text(
                    text = "Opacity: ${(opacity * 100).toInt()}%",
                    style = MaterialTheme.typography.labelLarge
                )
                Slider(
                    value = opacity,
                    onValueChange = onOpacityChange,
                    valueRange = 0.3f..1.0f
                )
                Text(
                    text = String.format(Locale.US, "Scroll Speed: %.1fx", speed),
                    style = MaterialTheme.typography.labelLarge
                )
                Slider(
                    value = speed,
                    onValueChange = onSpeedChange,
                    valueRange = 0.6f..1.8f
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickInstanceSwitcherSheet(
    instances: List<InstanceConfig>,
    activeUrl: String,
    onSelectInstance: (InstanceConfig) -> Unit,
    onOpenFullSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Switch Instance",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = {
                        onDismiss()
                        onOpenFullSettings()
                    }
                ) {
                    Text("Manage")
                }
            }
            HorizontalDivider()
            instances.forEach { inst ->
                val isSelected = inst.baseUrl == activeUrl
                ListItem(
                    headlineContent = {
                        Text(inst.label, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal)
                    },
                    supportingContent = {
                        val latencyText = inst.lastLatencyMs?.let { " · ${it}ms" }.orEmpty()
                        Text("${inst.backendEngine.displayName} · ${inst.baseUrl}$latencyText")
                    },
                    leadingContent = {
                        Icon(
                            imageVector = if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.Dns,
                            contentDescription = null,
                            tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    trailingContent = {
                        if (isSelected) {
                            Icon(Icons.Rounded.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        }
                    },
                    modifier = Modifier.clickable {
                        onSelectInstance(inst)
                        onDismiss()
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UploadAlertsSheet(
    alerts: List<VideoItem>,
    onVideoClick: (VideoItem) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp)
        ) {
            Text(
                text = "Recent Subscription Uploads",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
            )
            HorizontalDivider()
            if (alerts.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Subscribe to channels and refresh the Subs feed to see new upload alerts here.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(modifier = Modifier.heightIn(max = 420.dp)) {
                    items(alerts, key = { "alert_${it.videoId}" }) { video ->
                        CompactVideoRow(
                            video = video,
                            hideCounts = false,
                            onClick = {
                                onDismiss()
                                onVideoClick(video)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CreateFolderGroupDialog(
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Folder Group") },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Group name (e.g. Tech, Music)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (name.isNotBlank()) {
                        onConfirm(name.trim())
                        onDismiss()
                    }
                }
            ) {
                Text("Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoreMenuBottomSheet(
    hideExplore: Boolean,
    hideShorts: Boolean = false,
    queueCount: Int = 0,
    onOpenShorts: () -> Unit = {},
    onOpenQueue: () -> Unit = {},
    onCreateCustomFeed: () -> Unit = {},
    onCreateGroup: () -> Unit,
    onSwitchInstance: () -> Unit,
    onOpenSubscriptions: () -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 28.dp)
        ) {
            Text(
                text = "Monotube Quick Actions",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
            )
            HorizontalDivider()
            if (!hideExplore && !hideShorts) {
                ListItem(
                    headlineContent = { Text("Watch YouTube Shorts") },
                    supportingContent = { Text("Full-screen vertical swipe feed") },
                    leadingContent = {
                        Icon(
                            Icons.Rounded.Bolt,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    modifier = Modifier.clickable {
                        onDismiss()
                        onOpenShorts()
                    }
                )
            }
            ListItem(
                headlineContent = { Text("Playback Queue ($queueCount)") },
                supportingContent = { Text("Reorder or shuffle Up Next videos without saving playlists") },
                leadingContent = { Icon(Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = null) },
                modifier = Modifier.clickable {
                    onDismiss()
                    onOpenQueue()
                }
            )
            ListItem(
                headlineContent = { Text("Create Custom Feed") },
                supportingContent = { Text("Mix keywords & channels into a home feed pill") },
                leadingContent = { Icon(Icons.Rounded.Tune, contentDescription = null) },
                modifier = Modifier.clickable {
                    onDismiss()
                    onCreateCustomFeed()
                }
            )
            ListItem(
                headlineContent = { Text("Create Folder Group") },
                supportingContent = { Text("Organize subscribed channels into custom feeds") },
                leadingContent = { Icon(Icons.Rounded.Add, contentDescription = null) },
                modifier = Modifier.clickable {
                    onDismiss()
                    onCreateGroup()
                }
            )
            ListItem(
                headlineContent = { Text("Switch Engine / Mirror") },
                supportingContent = { Text("PipePipe Direct, Invidious & Piped proxies") },
                leadingContent = { Icon(Icons.Rounded.Dns, contentDescription = null) },
                modifier = Modifier.clickable {
                    onDismiss()
                    onSwitchInstance()
                }
            )
            ListItem(
                headlineContent = { Text("Library & Watch History") },
                supportingContent = { Text("Local playlists, watch history & channel sorting") },
                leadingContent = { Icon(Icons.Outlined.VideoLibrary, contentDescription = null) },
                modifier = Modifier.clickable {
                    onDismiss()
                    onOpenLibrary()
                }
            )
            ListItem(
                headlineContent = { Text("Subscriptions") },
                supportingContent = { Text("Latest uploads from your subscribed channels") },
                leadingContent = { Icon(Icons.Outlined.Subscriptions, contentDescription = null) },
                modifier = Modifier.clickable {
                    onDismiss()
                    onOpenSubscriptions()
                }
            )
            ListItem(
                headlineContent = { Text("Settings, Themes & Region") },
                supportingContent = { Text("Custom accents, UI scale, region spoof, SponsorBlock") },
                leadingContent = { Icon(Icons.Outlined.Settings, contentDescription = null) },
                modifier = Modifier.clickable {
                    onDismiss()
                    onOpenSettings()
                }
            )
        }
    }
}
