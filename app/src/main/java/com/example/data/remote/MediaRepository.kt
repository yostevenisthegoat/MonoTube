package com.example.data.remote

import com.example.data.local.CustomFeedEntity
import com.example.data.local.PreferencesDataStore
import com.example.data.model.BackendEngine
import com.example.data.model.ChannelDetail
import com.example.data.model.ChannelSummary
import com.example.data.model.CommentItem
import com.example.data.model.FeedCategory
import com.example.data.model.InstanceConfig
import com.example.data.model.SearchFilterType
import com.example.data.model.SearchResultsBundle
import com.example.data.model.StreamSource
import com.example.data.model.VideoDetail
import com.example.data.model.VideoItem
import com.example.data.repository.LibraryRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import java.util.concurrent.ConcurrentHashMap

class MediaRepository(
    private val pipePipeExtractor: PipePipeDirectExtractor,
    private val directInnerTube: DirectInnerTubeExtractor,
    private val pipedApi: PipedApiService,
    private val invidiousApi: InvidiousApiService,
    private val rssFallback: YouTubeRssFallback,
    private val libraryRepository: LibraryRepository,
    private val prefsDataStore: PreferencesDataStore,
    private val probeHttpClient: OkHttpClient
) {
    private data class CacheEntry<T>(val value: T, val expiresAtMs: Long)

    private val feedCache = ConcurrentHashMap<String, CacheEntry<List<VideoItem>>>()
    private val searchCache = ConcurrentHashMap<String, CacheEntry<SearchResultsBundle>>()
    private val detailCache = ConcurrentHashMap<String, CacheEntry<VideoDetail>>()
    private val channelCache = ConcurrentHashMap<String, CacheEntry<ChannelDetail>>()
    private val cooldownUntilMs = ConcurrentHashMap<String, Long>()
    private val channelSemaphore = Semaphore(3)

    @Volatile
    private var hasDiscoveredLiveInstances = false

    private fun <T> ConcurrentHashMap<String, CacheEntry<T>>.getValid(key: String): T? {
        val entry = this[key] ?: return null
        return if (System.currentTimeMillis() < entry.expiresAtMs) entry.value else {
            remove(key)
            null
        }
    }

    private fun <T> ConcurrentHashMap<String, CacheEntry<T>>.putValid(key: String, value: T, ttlMs: Long = 240_000L) {
        this[key] = CacheEntry(value, System.currentTimeMillis() + ttlMs)
    }

    private fun isOnCooldown(baseUrl: String): Boolean {
        val until = cooldownUntilMs[baseUrl.trimEnd('/')] ?: return false
        return System.currentTimeMillis() < until
    }

    private fun markCooldown(baseUrl: String, durationMs: Long = 120_000L) {
        cooldownUntilMs[baseUrl.trimEnd('/')] = System.currentTimeMillis() + durationMs
    }

    private suspend fun <T> executeWithFailover(
        preferredUrl: String,
        preferredEngine: BackendEngine,
        block: suspend (baseUrl: String, engine: BackendEngine) -> T
    ): Result<T> {
        libraryRepository.seedDefaultsIfNeeded()
        var candidates = buildCandidateOrder(preferredUrl, preferredEngine)

        var lastError: Throwable? = null
        var attempts = 0
        for (inst in candidates) {
            if (attempts >= 6) break
            attempts++
            val start = System.currentTimeMillis()
            val result = runCatching { block(inst.baseUrl, inst.backendEngine) }
            if (result.isSuccess) {
                val elapsed = System.currentTimeMillis() - start
                cooldownUntilMs.remove(inst.baseUrl)
                libraryRepository.updateInstanceHealth(inst.baseUrl, healthy = true, latencyMs = elapsed)
                if (inst.baseUrl != preferredUrl.trimEnd('/')) {
                    prefsDataStore.setActiveInstance(inst.baseUrl, inst.backendEngine)
                }
                return result
            } else {
                lastError = result.exceptionOrNull()
                markCooldown(inst.baseUrl)
                libraryRepository.updateInstanceHealth(inst.baseUrl, healthy = false, latencyMs = null)
            }
        }

        // If initial pool all failed/rate-limited, discover fresh live instances once and try those
        if (!hasDiscoveredLiveInstances) {
            hasDiscoveredLiveInstances = true
            val discovered = rssFallback.discoverLiveInstances()
            if (discovered.isNotEmpty()) {
                libraryRepository.mergeDiscoveredInstances(discovered)
                val freshCandidates = discovered.filterNot { isOnCooldown(it.baseUrl) }.take(5)
                for (inst in freshCandidates) {
                    val start = System.currentTimeMillis()
                    val result = runCatching { block(inst.baseUrl, inst.backendEngine) }
                    if (result.isSuccess) {
                        val elapsed = System.currentTimeMillis() - start
                        cooldownUntilMs.remove(inst.baseUrl)
                        libraryRepository.updateInstanceHealth(inst.baseUrl, healthy = true, latencyMs = elapsed)
                        prefsDataStore.setActiveInstance(inst.baseUrl, inst.backendEngine)
                        return result
                    } else {
                        lastError = result.exceptionOrNull()
                        markCooldown(inst.baseUrl)
                    }
                }
            }
        }

        return Result.failure(lastError ?: IllegalStateException("All public instances are temporarily rate-limited."))
    }

    private suspend fun buildCandidateOrder(
        preferredUrl: String,
        preferredEngine: BackendEngine
    ): List<InstanceConfig> {
        val cleanPref = preferredUrl.trimEnd('/')
        val stored = libraryRepository.getInstancesSnapshot()
        val preferredConfig = stored.firstOrNull { it.baseUrl == cleanPref }
            ?: InstanceConfig(cleanPref, cleanPref, preferredEngine)

        val others = stored
            .filter { it.baseUrl != cleanPref }
            .sortedWith(
                compareBy<InstanceConfig> { isOnCooldown(it.baseUrl) }
                    .thenByDescending { it.isHealthy == true }
                    .thenBy { it.lastLatencyMs ?: Long.MAX_VALUE }
            )

        return if (!isOnCooldown(cleanPref)) {
            listOf(preferredConfig) + others
        } else {
            others + preferredConfig
        }
    }

    fun clearCache() {
        feedCache.clear()
        searchCache.clear()
        detailCache.clear()
        channelCache.clear()
    }

    suspend fun getCategoryFeed(
        category: FeedCategory,
        baseUrl: String,
        engine: BackendEngine,
        regionCode: String = "US",
        forceRefresh: Boolean = false
    ): Result<List<VideoItem>> = withContext(Dispatchers.IO) {
        val cleanRegion = regionCode.trim().uppercase().ifBlank { "US" }
        val cacheKey = "cat_${category.name}_$cleanRegion"
        if (!forceRefresh) {
            feedCache.getValid(cacheKey)?.let { return@withContext Result.success(it) }
        }

        if (engine == BackendEngine.PIPEPIPE) {
            val directResult = runCatching { pipePipeExtractor.getCategoryFeed(category, cleanRegion) }
            val items = directResult.getOrNull().orEmpty()
            if (items.isNotEmpty()) {
                feedCache.putValid(cacheKey, items)
                return@withContext Result.success(items)
            }
            val rssItems = rssFallback.fetchCategoryFallback(category, hideShorts = false)
            if (rssItems.isNotEmpty()) {
                feedCache.putValid(cacheKey, rssItems, ttlMs = 180_000L)
                return@withContext Result.success(rssItems)
            }
            return@withContext Result.failure(
                directResult.exceptionOrNull()
                    ?: IllegalStateException("Could not load ${category.label} feed via PipePipe Direct.")
            )
        }

        val apiResult = executeWithFailover(baseUrl, engine) { url, eng ->
            fetchCategoryOnce(category, url.trimEnd('/'), eng, cleanRegion)
        }

        if (apiResult.isSuccess && !apiResult.getOrNull().isNullOrEmpty()) {
            val data = apiResult.getOrThrow()
            feedCache.putValid(cacheKey, data)
            return@withContext Result.success(data)
        }

        // Zero-rate-limit RSS fallback so Home/Music/Live/Podcasts never hits a dead wall
        val rssItems = rssFallback.fetchCategoryFallback(category, hideShorts = false)
        if (rssItems.isNotEmpty()) {
            feedCache.putValid(cacheKey, rssItems, ttlMs = 180_000L)
            return@withContext Result.success(rssItems)
        }

        apiResult
    }

    private suspend fun fetchCategoryOnce(
        category: FeedCategory,
        cleanBase: String,
        engine: BackendEngine,
        regionCode: String
    ): List<VideoItem> {
        val items = when (engine) {
            BackendEngine.PIPEPIPE -> pipePipeExtractor.getCategoryFeed(category, regionCode)
            BackendEngine.PIPED -> when (category) {
                FeedCategory.HOME -> pipedApi.getTrending("$cleanBase/trending", region = regionCode)
                    .mapNotNull { it.toVideoItem(cleanBase) }
                FeedCategory.MUSIC -> pipedApi.search(
                    "$cleanBase/search",
                    query = "official music video",
                    filter = "videos",
                    region = regionCode
                ).items.orEmpty().mapNotNull { it.toVideoItem(cleanBase) }
                FeedCategory.LIVE -> pipedApi.search(
                    "$cleanBase/search",
                    query = "live stream 24/7",
                    filter = "videos",
                    region = regionCode
                ).items.orEmpty().mapNotNull { it.toVideoItem(cleanBase)?.copy(isLive = true) }
                FeedCategory.PODCASTS -> pipedApi.search(
                    "$cleanBase/search",
                    query = "podcast full episode",
                    filter = "videos",
                    region = regionCode
                ).items.orEmpty().mapNotNull { it.toVideoItem(cleanBase) }
                FeedCategory.GAMING -> pipedApi.search(
                    "$cleanBase/search",
                    query = "gaming walkthrough showcase",
                    filter = "videos",
                    region = regionCode
                ).items.orEmpty().mapNotNull { it.toVideoItem(cleanBase) }
                FeedCategory.SUBS -> emptyList()
            }

            BackendEngine.INVIDIOUS -> when (category) {
                FeedCategory.HOME -> invidiousApi.getTrending("$cleanBase/api/v1/trending", region = regionCode)
                    .mapNotNull { it.toVideoItem(cleanBase) }
                FeedCategory.MUSIC -> invidiousApi.getTrending(
                    "$cleanBase/api/v1/trending",
                    type = "Music",
                    region = regionCode
                ).mapNotNull { it.toVideoItem(cleanBase) }
                FeedCategory.GAMING -> invidiousApi.getTrending(
                    "$cleanBase/api/v1/trending",
                    type = "Gaming",
                    region = regionCode
                ).mapNotNull { it.toVideoItem(cleanBase) }
                FeedCategory.LIVE -> invidiousApi.search(
                    "$cleanBase/api/v1/search",
                    query = "live stream",
                    type = "video",
                    region = regionCode
                ).mapNotNull { it.toVideoItem(cleanBase) }
                FeedCategory.PODCASTS -> invidiousApi.search(
                    "$cleanBase/api/v1/search",
                    query = "podcast full episode",
                    type = "video",
                    region = regionCode
                ).mapNotNull { it.toVideoItem(cleanBase) }
                FeedCategory.SUBS -> emptyList()
            }
        }
        if (items.isEmpty() && category != FeedCategory.SUBS) {
            throw IllegalStateException("Empty response from $cleanBase")
        }
        return items
    }

    suspend fun getShortsFeed(
        regionCode: String = "US",
        baseUrl: String,
        engine: BackendEngine,
        forceRefresh: Boolean = false
    ): Result<List<VideoItem>> = withContext(Dispatchers.IO) {
        val cleanRegion = regionCode.trim().uppercase().ifBlank { "US" }
        val cacheKey = "shorts_$cleanRegion"
        if (!forceRefresh) {
            feedCache.getValid(cacheKey)?.let { return@withContext Result.success(it) }
        }

        if (engine == BackendEngine.PIPEPIPE) {
            val direct = runCatching { pipePipeExtractor.getShortsFeed(cleanRegion) }
            val items = direct.getOrNull().orEmpty()
            if (items.isNotEmpty()) {
                feedCache.putValid(cacheKey, items)
                return@withContext Result.success(items)
            }
        }

        val apiResult = executeWithFailover(baseUrl, engine) { url, eng ->
            val cleanBase = url.trimEnd('/')
            when (eng) {
                BackendEngine.PIPEPIPE -> pipePipeExtractor.getShortsFeed(cleanRegion)
                BackendEngine.PIPED -> pipedApi.search(
                    "$cleanBase/search",
                    query = "#shorts",
                    filter = "videos",
                    region = cleanRegion
                ).items.orEmpty()
                    .mapNotNull { it.toVideoItem(cleanBase) }
                    .filter { !it.isLive && (it.isShort || it.durationSeconds in 1L..75L) }
                    .map { it.copy(isShort = true) }
                BackendEngine.INVIDIOUS -> invidiousApi.search(
                    "$cleanBase/api/v1/search",
                    query = "#shorts",
                    type = "video",
                    region = cleanRegion
                ).mapNotNull { it.toVideoItem(cleanBase) }
                    .filter { !it.isLive && (it.isShort || it.durationSeconds in 1L..75L) }
                    .map { it.copy(isShort = true) }
            }
        }
        apiResult.getOrNull()?.takeIf { it.isNotEmpty() }?.let {
            feedCache.putValid(cacheKey, it)
        }
        apiResult
    }

    suspend fun getCustomFeedVideos(
        customFeed: CustomFeedEntity,
        regionCode: String = "US",
        baseUrl: String,
        engine: BackendEngine,
        hideShorts: Boolean = false
    ): Result<List<VideoItem>> = withContext(Dispatchers.IO) {
        val keywordsList = customFeed.keywords
            .split(",")
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .take(4)
        val channelIds = customFeed.channelIdsCsv
            .split(",")
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .take(6)

        if (keywordsList.isEmpty() && channelIds.isEmpty()) {
            return@withContext Result.success(emptyList())
        }

        val batches = coroutineScope {
            val kwJobs = keywordsList.map { kw ->
                async {
                    search(kw, SearchFilterType.VIDEOS, baseUrl, engine, regionCode)
                        .getOrNull()?.videos.orEmpty()
                }
            }
            val chJobs = channelIds.map { chId ->
                async {
                    getChannelUploads(chId, baseUrl, engine, hideShorts)
                }
            }
            (kwJobs + chJobs).awaitAll().flatten()
        }

        val filtered = batches
            .distinctBy { it.videoId }
            .let { list -> if (hideShorts) list.filterNot { it.isShort } else list }
            .sortedByDescending { it.publishedEpochSec }
        Result.success(filtered)
    }

    suspend fun search(
        query: String,
        filter: SearchFilterType,
        baseUrl: String,
        engine: BackendEngine,
        regionCode: String = "US"
    ): Result<SearchResultsBundle> = withContext(Dispatchers.IO) {
        val cleanRegion = regionCode.trim().uppercase().ifBlank { "US" }
        val cacheKey = "q_${cleanRegion}_${filter.name}_${query.lowercase().trim()}"
        searchCache.getValid(cacheKey)?.let { return@withContext Result.success(it) }

        if (engine == BackendEngine.PIPEPIPE) {
            val directResult = runCatching { pipePipeExtractor.search(query, filter, cleanRegion) }
            directResult.getOrNull()?.let { bundle ->
                if (bundle.videos.isNotEmpty() || bundle.channels.isNotEmpty()) {
                    searchCache.putValid(cacheKey, bundle)
                }
                return@withContext Result.success(bundle)
            }
            return@withContext Result.failure(
                directResult.exceptionOrNull()
                    ?: IllegalStateException("Search failed on PipePipe Direct.")
            )
        }

        val result = executeWithFailover(baseUrl, engine) { url, eng ->
            val cleanBase = url.trimEnd('/')
            when (eng) {
                BackendEngine.PIPEPIPE -> pipePipeExtractor.search(query, filter, cleanRegion)
                BackendEngine.PIPED -> {
                    val response = pipedApi.search(
                        "$cleanBase/search",
                        query = query,
                        filter = filter.pipedFilter,
                        region = cleanRegion
                    )
                    val items = response.items.orEmpty()
                    val videos = items.filter { it.type == null || it.type == "stream" }
                        .mapNotNull { it.toVideoItem(cleanBase) }
                    val channels = items.filter { it.type == "channel" }
                        .mapNotNull { it.toChannelSummary(cleanBase) }
                    SearchResultsBundle(videos = videos, channels = channels)
                }

                BackendEngine.INVIDIOUS -> {
                    val items = invidiousApi.search(
                        "$cleanBase/api/v1/search",
                        query = query,
                        type = filter.invidiousType,
                        region = cleanRegion
                    )
                    val videos = items.filter { it.type == null || it.type == "video" }
                        .mapNotNull { it.toVideoItem(cleanBase) }
                    val channels = items.filter { it.type == "channel" }
                        .mapNotNull { it.toChannelSummary(cleanBase) }
                    SearchResultsBundle(videos = videos, channels = channels)
                }
            }
        }

        result.getOrNull()?.let { bundle ->
            if (bundle.videos.isNotEmpty() || bundle.channels.isNotEmpty()) {
                searchCache.putValid(cacheKey, bundle)
            }
        }
        result
    }

    suspend fun getSuggestions(
        query: String,
        baseUrl: String,
        engine: BackendEngine
    ): List<String> = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext emptyList()
        if (engine == BackendEngine.PIPEPIPE) {
            return@withContext runCatching { pipePipeExtractor.getSuggestions(query) }.getOrDefault(emptyList())
        }
        if (isOnCooldown(baseUrl)) return@withContext emptyList()
        val cleanBase = baseUrl.trimEnd('/')
        runCatching {
            when (engine) {
                BackendEngine.PIPEPIPE -> pipePipeExtractor.getSuggestions(query)
                BackendEngine.PIPED -> pipedApi.getSuggestions("$cleanBase/suggestions", query)
                BackendEngine.INVIDIOUS -> invidiousApi.getSuggestions("$cleanBase/api/v1/search/suggestions", query).suggestions.orEmpty()
            }
        }.getOrDefault(emptyList())
    }

    private fun VideoDetail?.hasPlayableStreams(): Boolean {
        if (this == null) return false
        return !hlsUrl.isNullOrBlank() ||
            !dashUrl.isNullOrBlank() ||
            videoStreams.isNotEmpty() ||
            (videoOnlyStreams.isNotEmpty() && audioStreams.isNotEmpty())
    }

    private suspend fun filterReachableDetail(detail: VideoDetail?): VideoDetail? {
        if (detail == null || !detail.hasPlayableStreams()) return null
        return coroutineScope {
            val firstMuxed = detail.videoStreams.firstOrNull()
            val lastMuxed = detail.videoStreams.lastOrNull()?.takeIf { it.url != firstMuxed?.url }
            val firstVideoOnly = detail.videoOnlyStreams.firstOrNull()
            val firstAudio = detail.audioStreams.firstOrNull()
            val hls = detail.hlsUrl
            val dash = detail.dashUrl

            val muxedDeferred = async {
                when {
                    firstMuxed != null && StreamHeaderHelper.isStreamUrlReachable(
                        probeHttpClient, firstMuxed.url, firstMuxed.userAgent ?: detail.userAgent
                    ) -> detail.videoStreams
                    lastMuxed != null && StreamHeaderHelper.isStreamUrlReachable(
                        probeHttpClient, lastMuxed.url, lastMuxed.userAgent ?: detail.userAgent
                    ) -> listOf(lastMuxed)
                    else -> emptyList()
                }
            }
            val adaptiveDeferred = async {
                firstVideoOnly != null && firstAudio != null &&
                    StreamHeaderHelper.isStreamUrlReachable(
                        probeHttpClient, firstVideoOnly.url, firstVideoOnly.userAgent ?: detail.userAgent
                    ) &&
                    StreamHeaderHelper.isStreamUrlReachable(
                        probeHttpClient, firstAudio.url, firstAudio.userAgent ?: detail.userAgent
                    )
            }
            val hlsDeferred = async {
                !hls.isNullOrBlank() && StreamHeaderHelper.isStreamUrlReachable(
                    probeHttpClient, hls, detail.userAgent, isManifest = true
                )
            }
            val dashDeferred = async {
                !dash.isNullOrBlank() && StreamHeaderHelper.isStreamUrlReachable(
                    probeHttpClient, dash, detail.userAgent, isManifest = true
                )
            }

            val verifiedMuxed = muxedDeferred.await()
            val adaptiveOk = adaptiveDeferred.await()
            val hlsOk = hlsDeferred.await()
            val dashOk = dashDeferred.await()

            if (verifiedMuxed.isEmpty() && !adaptiveOk && !hlsOk && !dashOk) {
                null
            } else {
                detail.copy(
                    videoStreams = verifiedMuxed,
                    videoOnlyStreams = if (adaptiveOk) detail.videoOnlyStreams else emptyList(),
                    hlsUrl = if (hlsOk) hls else null,
                    dashUrl = if (dashOk) dash else null
                )
            }
        }
    }

    suspend fun getVideoDetail(
        videoId: String,
        baseUrl: String,
        engine: BackendEngine,
        regionCode: String = "US"
    ): Result<VideoDetail> = withContext(Dispatchers.IO) {
        val cleanRegion = regionCode.trim().uppercase().ifBlank { "US" }
        detailCache.getValid("${videoId}_$cleanRegion")?.let { return@withContext Result.success(it) }

        if (engine == BackendEngine.PIPEPIPE) {
            pipePipeExtractor.ensureInitialized(cleanRegion)
            // 1. Race unauthenticated InnerTube (already pre-flight verified) & PipePipe Direct
            val (innerTubeDetail, pipePipeDetail) = coroutineScope {
                val itDeferred = async { runCatching { directInnerTube.extractPlayableDetail(videoId, cleanRegion) }.getOrNull() }
                val ppDeferred = async { runCatching { pipePipeExtractor.getVideoDetail(videoId) }.getOrNull() }
                itDeferred.await() to ppDeferred.await()
            }

            // Verify PipePipe streams so 403 Forbidden URLs never reach ExoPlayer
            val verifiedPipePipe = filterReachableDetail(pipePipeDetail)

            val bestPlayable = when {
                verifiedPipePipe.hasPlayableStreams() -> verifiedPipePipe!!
                innerTubeDetail.hasPlayableStreams() -> {
                    if (pipePipeDetail != null) {
                        innerTubeDetail!!.copy(
                            channelAvatarUrl = pipePipeDetail.channelAvatarUrl.ifBlank { innerTubeDetail.channelAvatarUrl },
                            subscriberCountText = pipePipeDetail.subscriberCountText.ifBlank { innerTubeDetail.subscriberCountText },
                            relatedVideos = pipePipeDetail.relatedVideos.ifEmpty { innerTubeDetail.relatedVideos },
                            publishedText = pipePipeDetail.publishedText.ifBlank { innerTubeDetail.publishedText },
                            likesCount = if (pipePipeDetail.likesCount > 0L) pipePipeDetail.likesCount else innerTubeDetail.likesCount
                        )
                    } else innerTubeDetail!!
                }
                else -> null
            }

            if (bestPlayable != null) {
                detailCache.putValid("${videoId}_$cleanRegion", bestPlayable, ttlMs = 300_000L)
                return@withContext Result.success(bestPlayable)
            }

            // 2. Device IP challenged on direct InnerTube -> parallel race across healthy Piped & Invidious (local=true) proxies
            val proxyDetail = fetchFromHealthyProxiesParallel(videoId)
            if (proxyDetail != null) {
                val enriched = if (pipePipeDetail != null) {
                    proxyDetail.copy(
                        relatedVideos = proxyDetail.relatedVideos.ifEmpty { pipePipeDetail.relatedVideos },
                        channelAvatarUrl = proxyDetail.channelAvatarUrl.ifBlank { pipePipeDetail.channelAvatarUrl }
                    )
                } else proxyDetail
                detailCache.putValid("${videoId}_$cleanRegion", enriched, ttlMs = 300_000L)
                return@withContext Result.success(enriched)
            }

            return@withContext Result.failure(
                IllegalStateException("Direct & proxy extractors unavailable for $videoId.")
            )
        }

        val result = executeWithFailover(baseUrl, engine) { url, eng ->
            val cleanBase = url.trimEnd('/')
            val rawDetail = fetchDetailFromRemote(videoId, cleanBase, eng)
            filterReachableDetail(rawDetail)
                ?: throw IllegalStateException("No non-403 playable stream returned by $cleanBase")
        }

        if (result.isSuccess) {
            result.getOrNull()?.let { detailCache.putValid("${videoId}_$cleanRegion", it, ttlMs = 300_000L) }
            return@withContext result
        }

        // Last-chance direct InnerTube fallback if chosen Piped/Invidious engine failed
        val innerTubeFallback = runCatching { directInnerTube.extractPlayableDetail(videoId, cleanRegion) }.getOrNull()
        if (innerTubeFallback.hasPlayableStreams()) {
            detailCache.putValid("${videoId}_$cleanRegion", innerTubeFallback!!, ttlMs = 300_000L)
            return@withContext Result.success(innerTubeFallback)
        }

        result
    }

    private suspend fun fetchFromHealthyProxiesParallel(videoId: String): VideoDetail? {
        libraryRepository.seedDefaultsIfNeeded()
        if (!hasDiscoveredLiveInstances) {
            hasDiscoveredLiveInstances = true
            val discovered = withTimeoutOrNull(4_000L) { rssFallback.discoverLiveInstances() }.orEmpty()
            if (discovered.isNotEmpty()) {
                libraryRepository.mergeDiscoveredInstances(discovered)
            }
        }
        val pool = libraryRepository.getInstancesSnapshot()
            .filter { it.backendEngine != BackendEngine.PIPEPIPE && !isOnCooldown(it.baseUrl) }
            .sortedWith(
                compareByDescending<InstanceConfig> { it.isHealthy == true }
                    .thenBy { it.lastLatencyMs ?: Long.MAX_VALUE }
            )
            .take(8)

        return withTimeoutOrNull(9_000L) {
            coroutineScope {
                for (batch in pool.chunked(4)) {
                    val fetchedList = batch.map { inst ->
                        async {
                            val raw = runCatching {
                                fetchDetailFromRemote(videoId, inst.baseUrl.trimEnd('/'), inst.backendEngine)
                            }.getOrNull()
                            filterReachableDetail(raw)
                        }
                    }.awaitAll()
                    val winner = fetchedList.firstOrNull { it != null }
                    if (winner != null) return@coroutineScope winner
                }
                null
            }
        }
    }

    suspend fun getInvidiousProxyEmbedUrls(videoId: String): List<String> = withContext(Dispatchers.IO) {
        libraryRepository.seedDefaultsIfNeeded()
        val stored = libraryRepository.getInstancesSnapshot()
            .filter { it.backendEngine == BackendEngine.INVIDIOUS && !isOnCooldown(it.baseUrl) }
            .map { "${it.baseUrl.trimEnd('/')}/embed/$videoId?autoplay=1&local=true" }
        val defaults = listOf(
            "https://inv.nadeko.net/embed/$videoId?autoplay=1&local=true",
            "https://invidious.nerdvpn.de/embed/$videoId?autoplay=1&local=true",
            "https://invidious.privacydev.net/embed/$videoId?autoplay=1&local=true",
            "https://yewtu.be/embed/$videoId?autoplay=1&local=true"
        )
        val candidates = (stored + defaults).distinct().take(6)

        withTimeoutOrNull(3_500L) {
            coroutineScope {
                candidates.map { url ->
                    async { if (rssFallback.isEmbedPagePlayable(url)) url else null }
                }.awaitAll().filterNotNull()
            }
        }.orEmpty()
    }

    private suspend fun fetchDetailFromRemote(
        videoId: String,
        cleanBase: String,
        eng: BackendEngine
    ): VideoDetail = when (eng) {
        BackendEngine.PIPEPIPE -> pipePipeExtractor.getVideoDetail(videoId)
        BackendEngine.PIPED -> {
            val dto = pipedApi.getStreams("$cleanBase/streams/$videoId")
            val channelId = Formatters.extractChannelIdFromUrl(dto.uploaderUrl)
            val uploader = dto.uploader.orEmpty().ifBlank { "Creator" }
            val durationSec = dto.duration ?: 0L
            val views = dto.views ?: 0L
            val muxedVideoStreams = dto.videoStreams.orEmpty()
                .filter { it.videoOnly != true && !it.url.isNullOrBlank() }
                .map { stream ->
                    StreamSource(
                        url = Formatters.resolveAbsoluteUrl(cleanBase, stream.url),
                        qualityLabel = stream.quality ?: "${stream.height ?: 360}p",
                        height = stream.height ?: 360,
                        mimeType = stream.mimeType.orEmpty(),
                        isAudioOnly = false
                    )
                }
                .sortedByDescending { it.height }

            val audioStreams = dto.audioStreams.orEmpty()
                .filter { !it.url.isNullOrBlank() }
                .map { stream ->
                    StreamSource(
                        url = Formatters.resolveAbsoluteUrl(cleanBase, stream.url),
                        qualityLabel = stream.quality ?: "Audio",
                        height = 0,
                        mimeType = stream.mimeType.orEmpty(),
                        isAudioOnly = true
                    )
                }

            VideoDetail(
                videoId = videoId,
                title = dto.title.orEmpty(),
                channelId = channelId,
                channelName = uploader,
                channelHandle = Formatters.formatHandle(uploader, channelId),
                channelAvatarUrl = Formatters.resolveAbsoluteUrl(cleanBase, dto.uploaderAvatar),
                subscriberCountText = dto.uploaderSubscriberCount?.let {
                    "${Formatters.formatCompactCount(it)} subscribers"
                }.orEmpty(),
                thumbnailUrl = Formatters.resolveAbsoluteUrl(cleanBase, dto.thumbnailUrl)
                    .ifBlank { "https://i.ytimg.com/vi/$videoId/hqdefault.jpg" },
                description = dto.description.orEmpty(),
                durationSeconds = durationSec,
                viewsCount = views,
                viewsFormatted = Formatters.formatCompactCount(views),
                likesCount = dto.likes ?: 0L,
                publishedText = dto.uploadDate.orEmpty(),
                hlsUrl = dto.hls?.let { Formatters.resolveAbsoluteUrl(cleanBase, it) },
                dashUrl = dto.dash?.let { Formatters.resolveAbsoluteUrl(cleanBase, it) },
                videoStreams = muxedVideoStreams,
                audioStreams = audioStreams,
                relatedVideos = dto.relatedStreams.orEmpty().mapNotNull { it.toVideoItem(cleanBase) }
            )
        }

        BackendEngine.INVIDIOUS -> {
            val dto = invidiousApi.getVideoDetail("$cleanBase/api/v1/videos/$videoId", local = true)
            val author = dto.author.orEmpty().ifBlank { "Creator" }
            val channelId = dto.authorId.orEmpty()
            val views = dto.viewCount ?: 0L
            val thumb = dto.videoThumbnails.orEmpty()
                .firstOrNull { it.quality == "high" || it.quality == "sddefault" }?.url
                ?: dto.videoThumbnails?.firstOrNull()?.url
                ?: "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
            val avatar = dto.authorThumbnails.orEmpty().lastOrNull()?.url.orEmpty()

            val muxedFromDto = dto.formatStreams.orEmpty()
                .filter { !it.url.isNullOrBlank() }
                .map { stream ->
                    val rawUrl = Formatters.resolveAbsoluteUrl(cleanBase, stream.url)
                    val proxiedUrl = ensureLocalProxyParam(rawUrl, cleanBase)
                    val height = stream.qualityLabel?.filter { it.isDigit() }?.toIntOrNull() ?: 360
                    StreamSource(
                        url = proxiedUrl,
                        qualityLabel = stream.qualityLabel ?: "${height}p",
                        height = height,
                        mimeType = stream.type.orEmpty(),
                        isAudioOnly = false
                    )
                }
                .sortedByDescending { it.height }

            // Add direct Invidious latest_version proxy stream as an ultra-reliable 360p fallback
            val muxed = muxedFromDto + listOf(
                StreamSource(
                    url = "$cleanBase/latest_version?id=$videoId&itag=18&local=true",
                    qualityLabel = "360p (Proxy)",
                    height = 360,
                    mimeType = "video/mp4",
                    isAudioOnly = false
                )
            )

            val audio = dto.adaptiveFormats.orEmpty()
                .filter { it.type?.startsWith("audio/") == true && !it.url.isNullOrBlank() }
                .map { stream ->
                    StreamSource(
                        url = ensureLocalProxyParam(Formatters.resolveAbsoluteUrl(cleanBase, stream.url), cleanBase),
                        qualityLabel = stream.audioQuality ?: "Audio",
                        height = 0,
                        mimeType = stream.type.orEmpty(),
                        isAudioOnly = true
                    )
                }

            VideoDetail(
                videoId = dto.videoId ?: videoId,
                title = dto.title.orEmpty(),
                channelId = channelId,
                channelName = author,
                channelHandle = Formatters.formatHandle(author, channelId),
                channelAvatarUrl = Formatters.resolveAbsoluteUrl(cleanBase, avatar),
                subscriberCountText = dto.subCountText.orEmpty(),
                thumbnailUrl = Formatters.resolveAbsoluteUrl(cleanBase, thumb),
                description = dto.description.orEmpty(),
                durationSeconds = dto.lengthSeconds ?: 0L,
                viewsCount = views,
                viewsFormatted = Formatters.formatCompactCount(views),
                likesCount = dto.likeCount ?: 0L,
                publishedText = dto.publishedText.orEmpty(),
                hlsUrl = dto.hlsUrl?.let { Formatters.resolveAbsoluteUrl(cleanBase, it) },
                dashUrl = dto.dashUrl?.let { Formatters.resolveAbsoluteUrl(cleanBase, it) },
                videoStreams = muxed,
                audioStreams = audio,
                relatedVideos = dto.recommendedVideos.orEmpty().mapNotNull { it.toVideoItem(cleanBase) },
                sourceInstanceUrl = cleanBase
            )
        }
    }

    private fun ensureLocalProxyParam(url: String, instanceBase: String): String {
        if (!url.startsWith(instanceBase)) return url
        return if (url.contains("local=")) url else if (url.contains("?")) "$url&local=true" else "$url?local=true"
    }

    suspend fun getChannelDetail(
        channelId: String,
        baseUrl: String,
        engine: BackendEngine
    ): Result<ChannelDetail> = withContext(Dispatchers.IO) {
        channelCache.getValid(channelId)?.let { return@withContext Result.success(it) }

        if (engine == BackendEngine.PIPEPIPE) {
            val direct = runCatching { pipePipeExtractor.getChannelDetail(channelId) }
            val detail = direct.getOrNull()
            if (detail != null && (detail.videos.isNotEmpty() || detail.name.isNotBlank())) {
                channelCache.putValid(channelId, detail)
                return@withContext Result.success(detail)
            }
            val rssVideos = rssFallback.fetchChannelFeed(channelId)
            if (rssVideos.isNotEmpty()) {
                val first = rssVideos.first()
                val rssDetail = ChannelDetail(
                    channelId = channelId,
                    name = first.channelName,
                    handle = first.channelHandle,
                    avatarUrl = "",
                    bannerUrl = "",
                    subscriberCountText = "",
                    description = "Loaded via direct channel RSS feed.",
                    videos = rssVideos
                )
                channelCache.putValid(channelId, rssDetail)
                return@withContext Result.success(rssDetail)
            }
            return@withContext Result.failure(
                direct.exceptionOrNull() ?: IllegalStateException("Could not load channel.")
            )
        }

        val result = executeWithFailover(baseUrl, engine) { url, eng ->
            val cleanBase = url.trimEnd('/')
            when (eng) {
                BackendEngine.PIPEPIPE -> pipePipeExtractor.getChannelDetail(channelId)
                BackendEngine.PIPED -> {
                    val dto = pipedApi.getChannel("$cleanBase/channel/$channelId")
                    val name = dto.name.orEmpty().ifBlank { "Channel" }
                    ChannelDetail(
                        channelId = dto.id ?: channelId,
                        name = name,
                        handle = Formatters.formatHandle(name, channelId),
                        avatarUrl = Formatters.resolveAbsoluteUrl(cleanBase, dto.avatarUrl),
                        bannerUrl = Formatters.resolveAbsoluteUrl(cleanBase, dto.bannerUrl),
                        subscriberCountText = dto.subscriberCount?.takeIf { it >= 0 }?.let {
                            "${Formatters.formatCompactCount(it)} subscribers"
                        }.orEmpty(),
                        description = dto.description.orEmpty(),
                        videos = dto.relatedStreams.orEmpty().mapNotNull {
                            it.toVideoItem(cleanBase)?.copy(
                                channelId = channelId,
                                channelName = name,
                                channelAvatarUrl = Formatters.resolveAbsoluteUrl(cleanBase, dto.avatarUrl)
                            )
                        }
                    )
                }

                BackendEngine.INVIDIOUS -> {
                    val dto = invidiousApi.getChannel("$cleanBase/api/v1/channels/$channelId")
                    val name = dto.author.orEmpty().ifBlank { "Channel" }
                    val avatar = dto.authorThumbnails.orEmpty().lastOrNull()?.url.orEmpty()
                    val banner = dto.authorBanners.orEmpty().firstOrNull()?.url.orEmpty()
                    val videos = dto.latestVideos.orEmpty().ifEmpty {
                        runCatching {
                            invidiousApi.getChannelVideos("$cleanBase/api/v1/channels/$channelId/videos").videos.orEmpty()
                        }.getOrDefault(emptyList())
                    }
                    ChannelDetail(
                        channelId = dto.authorId ?: channelId,
                        name = name,
                        handle = Formatters.formatHandle(name, channelId),
                        avatarUrl = Formatters.resolveAbsoluteUrl(cleanBase, avatar),
                        bannerUrl = Formatters.resolveAbsoluteUrl(cleanBase, banner),
                        subscriberCountText = dto.subCount?.takeIf { it >= 0 }?.let {
                            "${Formatters.formatCompactCount(it)} subscribers"
                        }.orEmpty(),
                        description = dto.description.orEmpty(),
                        videos = videos.mapNotNull { it.toVideoItem(cleanBase) }
                    )
                }
            }
        }

        if (result.isSuccess) {
            result.getOrNull()?.let { channelCache.putValid(channelId, it) }
            return@withContext result
        }

        // Fall back to zero-rate-limit YouTube RSS feed for channel uploads
        val rssVideos = rssFallback.fetchChannelFeed(channelId)
        if (rssVideos.isNotEmpty()) {
            val first = rssVideos.first()
            val detail = ChannelDetail(
                channelId = channelId,
                name = first.channelName,
                handle = first.channelHandle,
                avatarUrl = "",
                bannerUrl = "",
                subscriberCountText = "",
                description = "Loaded via direct channel RSS feed.",
                videos = rssVideos
            )
            channelCache.putValid(channelId, detail)
            return@withContext Result.success(detail)
        }

        result
    }

    suspend fun getChannelUploads(
        channelId: String,
        baseUrl: String,
        engine: BackendEngine,
        hideShorts: Boolean = false
    ): List<VideoItem> = withContext(Dispatchers.IO) {
        channelSemaphore.withPermit {
            val rss = rssFallback.fetchChannelFeed(channelId, excludeShorts = hideShorts)
            val videos = if (rss.isNotEmpty()) {
                rss
            } else {
                getChannelDetail(channelId, baseUrl, engine).getOrNull()?.videos.orEmpty()
            }
            val latestEpoch = videos.maxOfOrNull { it.publishedEpochSec } ?: 0L
            runCatching { libraryRepository.updateSubscriptionActivity(channelId, latestEpoch) }
            videos
        }
    }

    suspend fun getComments(
        videoId: String,
        baseUrl: String,
        engine: BackendEngine
    ): Result<List<CommentItem>> = withContext(Dispatchers.IO) {
        if (engine == BackendEngine.PIPEPIPE) {
            return@withContext runCatching { pipePipeExtractor.getComments(videoId) }
        }
        executeWithFailover(baseUrl, engine) { url, eng ->
            val cleanBase = url.trimEnd('/')
            when (eng) {
                BackendEngine.PIPEPIPE -> pipePipeExtractor.getComments(videoId)
                BackendEngine.PIPED -> {
                    pipedApi.getComments("$cleanBase/comments/$videoId").comments.orEmpty()
                        .mapIndexed { index, dto ->
                            CommentItem(
                                commentId = dto.commentId ?: "c_$index",
                                authorName = dto.author ?: "Viewer",
                                authorAvatarUrl = Formatters.resolveAbsoluteUrl(cleanBase, dto.thumbnail),
                                content = dto.commentText.orEmpty(),
                                publishedText = dto.commentedTime.orEmpty(),
                                likeCount = dto.likeCount ?: 0L,
                                isPinned = dto.pinned == true,
                                isHearted = dto.hearted == true,
                                replyCount = dto.replyCount ?: 0
                            )
                        }
                }

                BackendEngine.INVIDIOUS -> {
                    invidiousApi.getComments("$cleanBase/api/v1/comments/$videoId").comments.orEmpty()
                        .mapIndexed { index, dto ->
                            CommentItem(
                                commentId = dto.commentId ?: "c_$index",
                                authorName = dto.author ?: "Viewer",
                                authorAvatarUrl = Formatters.resolveAbsoluteUrl(
                                    cleanBase,
                                    dto.authorThumbnails?.lastOrNull()?.url
                                ),
                                content = dto.content.orEmpty(),
                                publishedText = dto.publishedText.orEmpty(),
                                likeCount = dto.likeCount ?: 0L,
                                isPinned = dto.isPinned == true,
                                isHearted = dto.creatorHeart != null,
                                replyCount = dto.replies?.replyCount ?: 0
                            )
                        }
                }
            }
        }
    }

    suspend fun probeInstance(instance: InstanceConfig): Pair<Boolean, Long?> = withContext(Dispatchers.IO) {
        if (instance.backendEngine == BackendEngine.PIPEPIPE) {
            val start = System.currentTimeMillis()
            val ok = runCatching { pipePipeExtractor.probe() }.isSuccess
            val elapsed = (System.currentTimeMillis() - start).coerceAtLeast(1L)
            return@withContext ok to if (ok) elapsed else null
        }
        val cleanBase = instance.baseUrl.trimEnd('/')
        val start = System.currentTimeMillis()
        val ok = runCatching {
            when (instance.backendEngine) {
                BackendEngine.PIPEPIPE -> pipePipeExtractor.probe()
                BackendEngine.PIPED -> pipedApi.getTrending("$cleanBase/trending")
                BackendEngine.INVIDIOUS -> invidiousApi.pingStats("$cleanBase/api/v1/stats")
            }
        }.isSuccess
        val elapsed = System.currentTimeMillis() - start
        if (ok) cooldownUntilMs.remove(cleanBase)
        ok to if (ok) elapsed else null
    }

    private fun PipedItemDto.toVideoItem(baseUrl: String): VideoItem? {
        val videoId = Formatters.extractVideoIdFromUrl(url)
        if (videoId.isBlank()) return null
        val durationSec = duration ?: 0L
        val titleText = title.orEmpty().ifBlank { return null }
        val channelName = uploaderName.orEmpty().ifBlank { "Creator" }
        val channelId = Formatters.extractChannelIdFromUrl(uploaderUrl)
        val viewsCount = views ?: 0L
        val shortFlag = isShort == true ||
            (durationSec in 1L..60L && titleText.contains("#short", ignoreCase = true)) ||
            (url?.contains("/shorts/") == true)
        return VideoItem(
            videoId = videoId,
            title = titleText,
            channelId = channelId,
            channelName = channelName,
            channelHandle = Formatters.formatHandle(channelName, channelId),
            channelAvatarUrl = Formatters.resolveAbsoluteUrl(baseUrl, uploaderAvatar),
            thumbnailUrl = Formatters.resolveAbsoluteUrl(baseUrl, thumbnail)
                .ifBlank { "https://i.ytimg.com/vi/$videoId/hqdefault.jpg" },
            durationSeconds = durationSec,
            durationFormatted = if (durationSec <= 0L) "LIVE" else Formatters.formatDuration(durationSec),
            viewsCount = viewsCount,
            viewsFormatted = Formatters.formatCompactCount(viewsCount),
            publishedText = uploadedDate.orEmpty(),
            publishedEpochSec = (uploaded ?: 0L) / 1000L,
            badgeText = if (durationSec > 0L) "SponsorBlock" else "LIVE",
            isLive = durationSec <= 0L,
            isShort = shortFlag
        )
    }

    private fun PipedItemDto.toChannelSummary(baseUrl: String): ChannelSummary? {
        val channelId = Formatters.extractChannelIdFromUrl(url)
        if (channelId.isBlank()) return null
        val displayName = name ?: title ?: "Channel"
        return ChannelSummary(
            channelId = channelId,
            name = displayName,
            handle = Formatters.formatHandle(displayName, channelId),
            avatarUrl = Formatters.resolveAbsoluteUrl(baseUrl, thumbnail),
            subscriberCountText = subscribers?.takeIf { it >= 0 }?.let {
                "${Formatters.formatCompactCount(it)} subscribers"
            }.orEmpty(),
            description = description.orEmpty(),
            videoCountText = videos?.takeIf { it >= 0 }?.let { "$it videos" }.orEmpty()
        )
    }

    private fun InvidiousVideoDto.toVideoItem(baseUrl: String): VideoItem? {
        val id = videoId.orEmpty()
        if (id.isBlank()) return null
        val titleText = title.orEmpty().ifBlank { return null }
        val durationSec = lengthSeconds ?: 0L
        val channelName = author.orEmpty().ifBlank { "Creator" }
        val channelId = authorId.orEmpty()
        val viewsCount = viewCount ?: 0L
        val thumb = videoThumbnails.orEmpty()
            .firstOrNull { it.quality == "medium" || it.quality == "high" }?.url
            ?: videoThumbnails?.firstOrNull()?.url
            ?: "https://i.ytimg.com/vi/$id/hqdefault.jpg"
        val avatar = authorThumbnails.orEmpty().lastOrNull()?.url.orEmpty()
        val shortFlag = isShort == true ||
            (durationSec in 1L..60L && titleText.contains("#short", ignoreCase = true))
        return VideoItem(
            videoId = id,
            title = titleText,
            channelId = channelId,
            channelName = channelName,
            channelHandle = Formatters.formatHandle(channelName, channelId),
            channelAvatarUrl = Formatters.resolveAbsoluteUrl(baseUrl, avatar),
            thumbnailUrl = Formatters.resolveAbsoluteUrl(baseUrl, thumb),
            durationSeconds = durationSec,
            durationFormatted = if (liveNow == true || durationSec <= 0L) "LIVE" else Formatters.formatDuration(durationSec),
            viewsCount = viewsCount,
            viewsFormatted = Formatters.formatCompactCount(viewsCount),
            publishedText = publishedText.orEmpty(),
            publishedEpochSec = published ?: 0L,
            badgeText = if (liveNow == true) "LIVE" else "SponsorBlock",
            isLive = liveNow == true || durationSec <= 0L,
            isShort = shortFlag
        )
    }

    private fun InvidiousVideoDto.toChannelSummary(baseUrl: String): ChannelSummary? {
        val id = authorId.orEmpty()
        if (id.isBlank()) return null
        val displayName = author.orEmpty().ifBlank { "Channel" }
        val avatar = authorThumbnails.orEmpty().lastOrNull()?.url.orEmpty()
        return ChannelSummary(
            channelId = id,
            name = displayName,
            handle = Formatters.formatHandle(displayName, id),
            avatarUrl = Formatters.resolveAbsoluteUrl(baseUrl, avatar),
            subscriberCountText = subCount?.takeIf { it >= 0 }?.let {
                "${Formatters.formatCompactCount(it)} subscribers"
            }.orEmpty(),
            description = description.orEmpty(),
            videoCountText = videoCount?.takeIf { it >= 0 }?.let { "$it videos" }.orEmpty()
        )
    }
}
