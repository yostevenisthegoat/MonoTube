package com.example.data.repository

import android.content.Context
import com.example.data.local.ChannelGroupCrossRef
import com.example.data.local.CustomFeedDao
import com.example.data.local.CustomFeedEntity
import com.example.data.local.FolderGroupEntity
import com.example.data.local.FolderGroupWithChannels
import com.example.data.local.InstanceDao
import com.example.data.local.InstanceEntity
import com.example.data.local.PlaylistDao
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistItemEntity
import com.example.data.local.PlaylistWithItems
import com.example.data.local.RecentSearchDao
import com.example.data.local.RecentSearchEntity
import com.example.data.local.SubscriptionDao
import com.example.data.local.SubscriptionEntity
import com.example.data.local.WatchHistoryDao
import com.example.data.local.WatchHistoryEntity
import com.example.data.model.BackendEngine
import com.example.data.model.BackupFolderGroup
import com.example.data.model.BackupPayload
import com.example.data.model.BackupPlaylist
import com.example.data.model.BackupPlaylistVideo
import com.example.data.model.BackupSubscription
import com.example.data.model.InstanceConfig
import com.example.data.model.VideoItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

class LibraryRepository(
    private val subscriptionDao: SubscriptionDao,
    private val customFeedDao: CustomFeedDao,
    private val playlistDao: PlaylistDao,
    private val watchHistoryDao: WatchHistoryDao,
    private val instanceDao: InstanceDao,
    private val recentSearchDao: RecentSearchDao
) {
    private val backupJson = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
        encodeDefaults = true
    }

    val subscriptionsFlow: Flow<List<SubscriptionEntity>> = subscriptionDao.observeSubscriptions()
    val customFeedsFlow: Flow<List<CustomFeedEntity>> = customFeedDao.observeCustomFeeds()
    val folderGroupsFlow: Flow<List<FolderGroupEntity>> = subscriptionDao.observeFolderGroups()
    val groupsWithChannelsFlow: Flow<List<FolderGroupWithChannels>> = subscriptionDao.observeGroupsWithChannels()
    val playlistsWithItemsFlow: Flow<List<PlaylistWithItems>> = playlistDao.observePlaylistsWithItems()
    val favoriteVideoIdsFlow: Flow<Set<String>> = playlistDao.observeFavoriteVideoIds().map { it.toSet() }
    val savedVideoIdsFlow: Flow<Set<String>> = playlistDao.observeSavedVideoIds().map { it.toSet() }
    val watchHistoryFlow: Flow<List<WatchHistoryEntity>> = watchHistoryDao.observeWatchHistory()
    val recentSearchesFlow: Flow<List<String>> = recentSearchDao.observeRecentSearches().map { list ->
        list.map { it.query }
    }
    val instancesFlow: Flow<List<InstanceConfig>> = instanceDao.observeInstances().map { entities ->
        entities.map { entity ->
            InstanceConfig(
                baseUrl = entity.baseUrl,
                label = entity.label,
                backendEngine = runCatching { BackendEngine.valueOf(entity.backendEngine) }
                    .getOrDefault(BackendEngine.PIPEPIPE),
                isCustom = entity.isCustom,
                lastLatencyMs = entity.lastLatencyMs,
                isHealthy = entity.isHealthy
            )
        }
    }

    suspend fun seedDefaultsIfNeeded() = withContext(Dispatchers.IO) {
        instanceDao.insertDefaults(
            listOf(
                InstanceEntity(
                    baseUrl = "pipepipe://direct",
                    label = "PipePipe Direct (On-Device)",
                    backendEngine = BackendEngine.PIPEPIPE.name,
                    isHealthy = true
                ),
                InstanceEntity(
                    baseUrl = "https://pipedapi.adminforge.de",
                    label = "Piped AdminForge (DE)",
                    backendEngine = BackendEngine.PIPED.name
                ),
                InstanceEntity(
                    baseUrl = "https://api.piped.private.coffee",
                    label = "Piped Private Coffee",
                    backendEngine = BackendEngine.PIPED.name
                ),
                InstanceEntity(
                    baseUrl = "https://pipedapi.leptons.xyz",
                    label = "Piped Leptons",
                    backendEngine = BackendEngine.PIPED.name
                ),
                InstanceEntity(
                    baseUrl = "https://pipedapi.nosebs.ru",
                    label = "Piped Nosebs",
                    backendEngine = BackendEngine.PIPED.name
                ),
                InstanceEntity(
                    baseUrl = "https://pipedapi.kavin.rocks",
                    label = "Piped Official (kavin.rocks)",
                    backendEngine = BackendEngine.PIPED.name
                ),
                InstanceEntity(
                    baseUrl = "https://inv.nadeko.net",
                    label = "Invidious Nadeko",
                    backendEngine = BackendEngine.INVIDIOUS.name
                ),
                InstanceEntity(
                    baseUrl = "https://invidious.nerdvpn.de",
                    label = "Invidious NerdVPN (DE)",
                    backendEngine = BackendEngine.INVIDIOUS.name
                ),
                InstanceEntity(
                    baseUrl = "https://invidious.privacydev.net",
                    label = "Invidious PrivacyDev",
                    backendEngine = BackendEngine.INVIDIOUS.name
                ),
                InstanceEntity(
                    baseUrl = "https://invidious.private.coffee",
                    label = "Invidious Private Coffee",
                    backendEngine = BackendEngine.INVIDIOUS.name
                ),
                InstanceEntity(
                    baseUrl = "https://yewtu.be",
                    label = "Invidious Yewtu",
                    backendEngine = BackendEngine.INVIDIOUS.name
                )
            )
        )
        ensureFavoritesPlaylist()
    }

    suspend fun getInstancesSnapshot(): List<InstanceConfig> = withContext(Dispatchers.IO) {
        instancesFlow.first()
    }

    suspend fun mergeDiscoveredInstances(discovered: List<InstanceConfig>) = withContext(Dispatchers.IO) {
        if (discovered.isEmpty()) return@withContext
        instanceDao.insertDefaults(
            discovered.map { inst ->
                InstanceEntity(
                    baseUrl = inst.baseUrl.trimEnd('/'),
                    label = inst.label,
                    backendEngine = inst.backendEngine.name,
                    isCustom = false,
                    lastLatencyMs = inst.lastLatencyMs,
                    isHealthy = inst.isHealthy
                )
            }
        )
    }

    private suspend fun ensureFavoritesPlaylist(): Long {
        val existing = playlistDao.getFavoritesPlaylist()
        if (existing != null) return existing.playlistId
        return playlistDao.insertPlaylist(
            PlaylistEntity(name = "Liked Videos", isSystemFavorites = true)
        )
    }

    fun observeIsSubscribed(channelId: String): Flow<Boolean> = subscriptionDao.observeIsSubscribed(channelId)

    fun observeGroupIdsForChannel(channelId: String): Flow<Set<Long>> =
        subscriptionDao.observeGroupIdsForChannel(channelId).map { it.toSet() }

    fun observePlaylistWithItems(playlistId: Long): Flow<PlaylistWithItems?> =
        playlistDao.observePlaylistWithItems(playlistId)

    suspend fun toggleSubscription(
        channelId: String,
        name: String,
        handle: String,
        avatarUrl: String,
        subscriberCountText: String = ""
    ) {
        val currentlySubscribed = subscriptionDao.observeIsSubscribed(channelId).first()
        if (currentlySubscribed) {
            subscriptionDao.deleteChannelGroupRefs(channelId)
            subscriptionDao.deleteSubscription(channelId)
        } else {
            subscriptionDao.upsertSubscription(
                SubscriptionEntity(
                    channelId = channelId,
                    name = name,
                    handle = handle,
                    avatarUrl = avatarUrl,
                    subscriberCountText = subscriberCountText
                )
            )
        }
    }

    suspend fun createFolderGroup(name: String, colorIndex: Int = 0): Long {
        val trimmed = name.trim()
        if (trimmed.isBlank()) return -1L
        val existing = subscriptionDao.getGroupByName(trimmed)
        if (existing != null) return existing.groupId
        return subscriptionDao.insertGroup(
            FolderGroupEntity(name = trimmed, colorIndex = colorIndex)
        )
    }

    suspend fun deleteFolderGroup(groupId: Long) {
        subscriptionDao.deleteGroup(groupId)
    }

    suspend fun toggleChannelGroupMembership(channelId: String, groupId: Long, assign: Boolean) {
        if (assign) {
            subscriptionDao.assignChannelToGroup(ChannelGroupCrossRef(channelId = channelId, groupId = groupId))
        } else {
            subscriptionDao.removeChannelFromGroup(channelId = channelId, groupId = groupId)
        }
    }

    suspend fun updateSubscriptionActivity(channelId: String, lastUploadEpochSec: Long) {
        if (channelId.isBlank()) return
        subscriptionDao.updateLastUpload(
            channelId = channelId,
            lastUploadEpochSec = lastUploadEpochSec,
            checkedAt = System.currentTimeMillis() / 1000L
        )
    }

    suspend fun createCustomFeed(name: String, keywords: String, channelIds: List<String>): Long {
        val trimmed = name.trim()
        if (trimmed.isBlank()) return -1L
        return customFeedDao.upsertCustomFeed(
            CustomFeedEntity(
                name = trimmed,
                keywords = keywords.trim(),
                channelIdsCsv = channelIds.distinct().joinToString(",")
            )
        )
    }

    suspend fun deleteCustomFeed(feedId: Long) {
        customFeedDao.deleteCustomFeed(feedId)
    }

    suspend fun getCacheSizeBytes(context: Context): Long = withContext(Dispatchers.IO) {
        fun dirSize(dir: java.io.File?): Long {
            if (dir == null || !dir.exists()) return 0L
            return dir.walkBottomUp().filter { it.isFile }.sumOf { it.length() }
        }
        dirSize(context.cacheDir)
    }

    suspend fun clearMediaCache(context: Context): Long = withContext(Dispatchers.IO) {
        val before = getCacheSizeBytes(context)
        context.cacheDir?.listFiles()?.forEach { child ->
            runCatching { child.deleteRecursively() }
        }
        val after = getCacheSizeBytes(context)
        (before - after).coerceAtLeast(0L)
    }

    suspend fun toggleFavoriteVideo(video: VideoItem): Boolean {
        val favId = ensureFavoritesPlaylist()
        val exists = playlistDao.isVideoInPlaylist(favId, video.videoId)
        if (exists) {
            playlistDao.deleteItemFromPlaylist(favId, video.videoId)
            return false
        } else {
            playlistDao.insertPlaylistItem(
                PlaylistItemEntity(
                    playlistId = favId,
                    videoId = video.videoId,
                    title = video.title,
                    channelId = video.channelId,
                    channelName = video.channelName,
                    channelHandle = video.channelHandle,
                    channelAvatarUrl = video.channelAvatarUrl,
                    thumbnailUrl = video.thumbnailUrl,
                    durationSeconds = video.durationSeconds
                )
            )
            return true
        }
    }

    suspend fun createPlaylist(name: String): Long {
        val trimmed = name.trim()
        if (trimmed.isBlank()) return -1L
        return playlistDao.insertPlaylist(PlaylistEntity(name = trimmed, isSystemFavorites = false))
    }

    suspend fun renamePlaylist(playlistId: Long, newName: String) {
        if (newName.isNotBlank()) playlistDao.renamePlaylist(playlistId, newName.trim())
    }

    suspend fun deletePlaylist(playlistId: Long) {
        playlistDao.deletePlaylist(playlistId)
    }

    suspend fun toggleVideoInPlaylist(playlistId: Long, video: VideoItem): Boolean {
        val exists = playlistDao.isVideoInPlaylist(playlistId, video.videoId)
        if (exists) {
            playlistDao.deleteItemFromPlaylist(playlistId, video.videoId)
            return false
        } else {
            playlistDao.insertPlaylistItem(
                PlaylistItemEntity(
                    playlistId = playlistId,
                    videoId = video.videoId,
                    title = video.title,
                    channelId = video.channelId,
                    channelName = video.channelName,
                    channelHandle = video.channelHandle,
                    channelAvatarUrl = video.channelAvatarUrl,
                    thumbnailUrl = video.thumbnailUrl,
                    durationSeconds = video.durationSeconds
                )
            )
            return true
        }
    }

    suspend fun recordWatchHistory(video: VideoItem, positionMs: Long = 0L) {
        val existingPos = watchHistoryDao.getWatchedPosition(video.videoId) ?: 0L
        watchHistoryDao.upsertHistory(
            WatchHistoryEntity(
                videoId = video.videoId,
                title = video.title,
                channelId = video.channelId,
                channelName = video.channelName,
                channelHandle = video.channelHandle,
                channelAvatarUrl = video.channelAvatarUrl,
                thumbnailUrl = video.thumbnailUrl,
                durationSeconds = video.durationSeconds,
                watchedPositionMs = if (positionMs > 0L) positionMs else existingPos
            )
        )
    }

    suspend fun updateWatchPosition(videoId: String, positionMs: Long) {
        watchHistoryDao.updateWatchPosition(videoId, positionMs)
    }

    suspend fun getSavedWatchPosition(videoId: String): Long =
        watchHistoryDao.getWatchedPosition(videoId) ?: 0L

    suspend fun removeHistoryItem(videoId: String) = watchHistoryDao.deleteHistoryItem(videoId)

    suspend fun clearWatchHistory() = watchHistoryDao.clearWatchHistory()

    suspend fun recordSearch(query: String) {
        val trimmed = query.trim()
        if (trimmed.isNotBlank()) recentSearchDao.upsertSearch(RecentSearchEntity(query = trimmed))
    }

    suspend fun deleteSearch(query: String) = recentSearchDao.deleteSearch(query)

    suspend fun clearSearchHistory() = recentSearchDao.clearAllSearches()

    suspend fun addCustomInstance(url: String, label: String, engine: BackendEngine) {
        val normalized = url.trim().trimEnd('/').let {
            if (it.startsWith("http://") || it.startsWith("https://")) it else "https://$it"
        }
        instanceDao.upsertInstance(
            InstanceEntity(
                baseUrl = normalized,
                label = label.trim().ifBlank { normalized.removePrefix("https://") },
                backendEngine = engine.name,
                isCustom = true
            )
        )
    }

    suspend fun deleteCustomInstance(baseUrl: String) = instanceDao.deleteCustomInstance(baseUrl)

    suspend fun updateInstanceHealth(baseUrl: String, healthy: Boolean, latencyMs: Long?) =
        instanceDao.updateHealth(baseUrl, latencyMs, healthy)

    suspend fun exportBackupJson(): String = withContext(Dispatchers.IO) {
        val subs = subscriptionDao.getSubscriptionsSnapshot()
        val groups = subscriptionDao.observeFolderGroups().first()
        val crossRefs = subscriptionDao.getAllCrossRefsSnapshot()
        val groupMap = groups.associateBy { it.groupId }
        val playlists = playlistDao.observePlaylistsWithItems().first()

        val payload = BackupPayload(
            subscriptions = subs.map { sub ->
                val groupNames = crossRefs
                    .filter { it.channelId == sub.channelId }
                    .mapNotNull { groupMap[it.groupId]?.name }
                BackupSubscription(
                    channelId = sub.channelId,
                    name = sub.name,
                    handle = sub.handle,
                    avatarUrl = sub.avatarUrl,
                    groupNames = groupNames
                )
            },
            folderGroups = groups.map { BackupFolderGroup(name = it.name, colorIndex = it.colorIndex) },
            playlists = playlists.map { pl ->
                BackupPlaylist(
                    name = pl.playlist.name,
                    items = pl.items.map { item ->
                        BackupPlaylistVideo(
                            videoId = item.videoId,
                            title = item.title,
                            channelId = item.channelId,
                            channelName = item.channelName,
                            thumbnailUrl = item.thumbnailUrl,
                            durationSeconds = item.durationSeconds
                        )
                    }
                )
            }
        )
        backupJson.encodeToString(payload)
    }

    suspend fun importBackupJson(rawJson: String): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = backupJson.decodeFromString<BackupPayload>(rawJson)
            var importedCount = 0

            val groupNameToId = mutableMapOf<String, Long>()
            payload.folderGroups.forEach { group ->
                val gid = createFolderGroup(group.name, group.colorIndex)
                if (gid > 0L) groupNameToId[group.name] = gid
            }

            payload.subscriptions.forEach { sub ->
                subscriptionDao.upsertSubscription(
                    SubscriptionEntity(
                        channelId = sub.channelId,
                        name = sub.name,
                        handle = sub.handle,
                        avatarUrl = sub.avatarUrl
                    )
                )
                sub.groupNames.forEach { gName ->
                    val gid = groupNameToId[gName] ?: createFolderGroup(gName)
                    if (gid > 0L) {
                        subscriptionDao.assignChannelToGroup(
                            ChannelGroupCrossRef(channelId = sub.channelId, groupId = gid)
                        )
                    }
                }
                importedCount++
            }

            payload.playlists.forEach { pl ->
                val pid = if (pl.name == "Liked Videos") {
                    ensureFavoritesPlaylist()
                } else {
                    createPlaylist(pl.name)
                }
                if (pid > 0L) {
                    pl.items.forEach { item ->
                        if (!playlistDao.isVideoInPlaylist(pid, item.videoId)) {
                            playlistDao.insertPlaylistItem(
                                PlaylistItemEntity(
                                    playlistId = pid,
                                    videoId = item.videoId,
                                    title = item.title,
                                    channelId = item.channelId,
                                    channelName = item.channelName,
                                    thumbnailUrl = item.thumbnailUrl,
                                    durationSeconds = item.durationSeconds
                                )
                            )
                        }
                    }
                }
            }
            importedCount
        }
    }
}
