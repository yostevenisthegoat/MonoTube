package com.example.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Junction
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(tableName = "subscriptions")
data class SubscriptionEntity(
    @PrimaryKey val channelId: String,
    val name: String,
    val handle: String = "",
    val avatarUrl: String = "",
    val subscriberCountText: String = "",
    val subscribedAt: Long = System.currentTimeMillis(),
    val lastUploadEpochSec: Long = 0L,
    val lastCheckedEpochSec: Long = 0L
)

@Entity(tableName = "custom_feeds")
data class CustomFeedEntity(
    @PrimaryKey(autoGenerate = true) val feedId: Long = 0L,
    val name: String,
    val keywords: String = "",
    val channelIdsCsv: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "folder_groups")
data class FolderGroupEntity(
    @PrimaryKey(autoGenerate = true) val groupId: Long = 0L,
    val name: String,
    val colorIndex: Int = 0,
    val sortOrder: Int = 0
)

@Entity(
    tableName = "channel_group_cross_ref",
    primaryKeys = ["channelId", "groupId"],
    indices = [Index("groupId")]
)
data class ChannelGroupCrossRef(
    val channelId: String,
    val groupId: Long
)

data class FolderGroupWithChannels(
    @Embedded val group: FolderGroupEntity,
    @Relation(
        parentColumn = "groupId",
        entityColumn = "channelId",
        associateBy = Junction(ChannelGroupCrossRef::class)
    )
    val channels: List<SubscriptionEntity>
)

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val playlistId: Long = 0L,
    val name: String,
    val isSystemFavorites: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "playlist_items",
    foreignKeys = [
        ForeignKey(
            entity = PlaylistEntity::class,
            parentColumns = ["playlistId"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("playlistId"), Index("videoId")]
)
data class PlaylistItemEntity(
    @PrimaryKey(autoGenerate = true) val itemId: Long = 0L,
    val playlistId: Long,
    val videoId: String,
    val title: String,
    val channelId: String,
    val channelName: String,
    val channelHandle: String = "",
    val channelAvatarUrl: String = "",
    val thumbnailUrl: String,
    val durationSeconds: Long = 0L,
    val addedAt: Long = System.currentTimeMillis()
)

data class PlaylistWithItems(
    @Embedded val playlist: PlaylistEntity,
    @Relation(
        parentColumn = "playlistId",
        entityColumn = "playlistId"
    )
    val items: List<PlaylistItemEntity>
)

@Entity(tableName = "watch_history")
data class WatchHistoryEntity(
    @PrimaryKey val videoId: String,
    val title: String,
    val channelId: String,
    val channelName: String,
    val channelHandle: String = "",
    val channelAvatarUrl: String = "",
    val thumbnailUrl: String,
    val durationSeconds: Long = 0L,
    val watchedPositionMs: Long = 0L,
    val lastWatchedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "instances")
data class InstanceEntity(
    @PrimaryKey val baseUrl: String,
    val label: String,
    val backendEngine: String,
    val isCustom: Boolean = false,
    val lastLatencyMs: Long? = null,
    val isHealthy: Boolean? = null
)

@Entity(tableName = "recent_searches")
data class RecentSearchEntity(
    @PrimaryKey val query: String,
    val searchedAt: Long = System.currentTimeMillis()
)
