package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface SubscriptionDao {
    @Query("SELECT * FROM subscriptions ORDER BY name COLLATE NOCASE ASC")
    fun observeSubscriptions(): Flow<List<SubscriptionEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM subscriptions WHERE channelId = :channelId)")
    fun observeIsSubscribed(channelId: String): Flow<Boolean>

    @Query("SELECT * FROM subscriptions")
    suspend fun getSubscriptionsSnapshot(): List<SubscriptionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSubscription(subscription: SubscriptionEntity)

    @Query("UPDATE subscriptions SET lastUploadEpochSec = :lastUploadEpochSec, lastCheckedEpochSec = :checkedAt WHERE channelId = :channelId")
    suspend fun updateLastUpload(channelId: String, lastUploadEpochSec: Long, checkedAt: Long)

    @Query("DELETE FROM subscriptions WHERE channelId = :channelId")
    suspend fun deleteSubscription(channelId: String)

    @Query("DELETE FROM channel_group_cross_ref WHERE channelId = :channelId")
    suspend fun deleteChannelGroupRefs(channelId: String)

    @Query("SELECT * FROM folder_groups ORDER BY sortOrder ASC, name COLLATE NOCASE ASC")
    fun observeFolderGroups(): Flow<List<FolderGroupEntity>>

    @Transaction
    @Query("SELECT * FROM folder_groups ORDER BY sortOrder ASC, name COLLATE NOCASE ASC")
    fun observeGroupsWithChannels(): Flow<List<FolderGroupWithChannels>>

    @Query("SELECT groupId FROM channel_group_cross_ref WHERE channelId = :channelId")
    fun observeGroupIdsForChannel(channelId: String): Flow<List<Long>>

    @Query("SELECT * FROM channel_group_cross_ref")
    suspend fun getAllCrossRefsSnapshot(): List<ChannelGroupCrossRef>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertGroup(group: FolderGroupEntity): Long

    @Query("SELECT * FROM folder_groups WHERE name = :name LIMIT 1")
    suspend fun getGroupByName(name: String): FolderGroupEntity?

    @Query("DELETE FROM folder_groups WHERE groupId = :groupId")
    suspend fun deleteGroup(groupId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun assignChannelToGroup(ref: ChannelGroupCrossRef)

    @Query("DELETE FROM channel_group_cross_ref WHERE channelId = :channelId AND groupId = :groupId")
    suspend fun removeChannelFromGroup(channelId: String, groupId: Long)
}

@Dao
interface CustomFeedDao {
    @Query("SELECT * FROM custom_feeds ORDER BY createdAt DESC")
    fun observeCustomFeeds(): Flow<List<CustomFeedEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCustomFeed(feed: CustomFeedEntity): Long

    @Query("DELETE FROM custom_feeds WHERE feedId = :feedId")
    suspend fun deleteCustomFeed(feedId: Long)
}

@Dao
interface PlaylistDao {
    @Transaction
    @Query("SELECT * FROM playlists ORDER BY isSystemFavorites DESC, createdAt DESC")
    fun observePlaylistsWithItems(): Flow<List<PlaylistWithItems>>

    @Query("SELECT * FROM playlists ORDER BY isSystemFavorites DESC, createdAt DESC")
    fun observePlaylists(): Flow<List<PlaylistEntity>>

    @Transaction
    @Query("SELECT * FROM playlists WHERE playlistId = :playlistId LIMIT 1")
    fun observePlaylistWithItems(playlistId: Long): Flow<PlaylistWithItems?>

    @Query("SELECT * FROM playlists WHERE isSystemFavorites = 1 LIMIT 1")
    suspend fun getFavoritesPlaylist(): PlaylistEntity?

    @Query("SELECT videoId FROM playlist_items WHERE playlistId = :playlistId")
    fun observeVideoIdsInPlaylist(playlistId: Long): Flow<List<String>>

    @Query(
        """
        SELECT pi.videoId FROM playlist_items pi
        INNER JOIN playlists p ON p.playlistId = pi.playlistId
        WHERE p.isSystemFavorites = 1
        """
    )
    fun observeFavoriteVideoIds(): Flow<List<String>>

    @Query(
        """
        SELECT DISTINCT pi.videoId FROM playlist_items pi
        INNER JOIN playlists p ON p.playlistId = pi.playlistId
        WHERE p.isSystemFavorites = 0
        """
    )
    fun observeSavedVideoIds(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylist(playlist: PlaylistEntity): Long

    @Query("UPDATE playlists SET name = :newName WHERE playlistId = :playlistId")
    suspend fun renamePlaylist(playlistId: Long, newName: String)

    @Query("DELETE FROM playlists WHERE playlistId = :playlistId AND isSystemFavorites = 0")
    suspend fun deletePlaylist(playlistId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylistItem(item: PlaylistItemEntity)

    @Query("DELETE FROM playlist_items WHERE playlistId = :playlistId AND videoId = :videoId")
    suspend fun deleteItemFromPlaylist(playlistId: Long, videoId: String)

    @Query("SELECT EXISTS(SELECT 1 FROM playlist_items WHERE playlistId = :playlistId AND videoId = :videoId)")
    suspend fun isVideoInPlaylist(playlistId: Long, videoId: String): Boolean
}

@Dao
interface WatchHistoryDao {
    @Query("SELECT * FROM watch_history ORDER BY lastWatchedAt DESC")
    fun observeWatchHistory(): Flow<List<WatchHistoryEntity>>

    @Query("SELECT watchedPositionMs FROM watch_history WHERE videoId = :videoId LIMIT 1")
    suspend fun getWatchedPosition(videoId: String): Long?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHistory(entry: WatchHistoryEntity)

    @Query("UPDATE watch_history SET watchedPositionMs = :positionMs, lastWatchedAt = :timestamp WHERE videoId = :videoId")
    suspend fun updateWatchPosition(videoId: String, positionMs: Long, timestamp: Long = System.currentTimeMillis())

    @Query("DELETE FROM watch_history WHERE videoId = :videoId")
    suspend fun deleteHistoryItem(videoId: String)

    @Query("DELETE FROM watch_history")
    suspend fun clearWatchHistory()
}

@Dao
interface InstanceDao {
    @Query("SELECT * FROM instances ORDER BY isCustom DESC, label ASC")
    fun observeInstances(): Flow<List<InstanceEntity>>

    @Query("SELECT COUNT(*) FROM instances")
    suspend fun getInstanceCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertInstance(instance: InstanceEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertDefaults(instances: List<InstanceEntity>)

    @Query("UPDATE instances SET lastLatencyMs = :latencyMs, isHealthy = :healthy WHERE baseUrl = :baseUrl")
    suspend fun updateHealth(baseUrl: String, latencyMs: Long?, healthy: Boolean)

    @Query("DELETE FROM instances WHERE baseUrl = :baseUrl AND isCustom = 1")
    suspend fun deleteCustomInstance(baseUrl: String)
}

@Dao
interface RecentSearchDao {
    @Query("SELECT * FROM recent_searches ORDER BY searchedAt DESC LIMIT 15")
    fun observeRecentSearches(): Flow<List<RecentSearchEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSearch(search: RecentSearchEntity)

    @Query("DELETE FROM recent_searches WHERE query = :query")
    suspend fun deleteSearch(query: String)

    @Query("DELETE FROM recent_searches")
    suspend fun clearAllSearches()
}
