package com.example.data.remote

import android.util.Xml
import com.example.data.model.BackendEngine
import com.example.data.model.FeedCategory
import com.example.data.model.InstanceConfig
import com.example.data.model.VideoItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

class YouTubeRssFallback(private val okHttpClient: OkHttpClient) {

    private val isoFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }

    private val categoryChannelSeeds: Map<FeedCategory, List<String>> = mapOf(
        FeedCategory.HOME to listOf(
            "UCBJycsmduvYEL83R_U4JriQ", // Marques Brownlee
            "UCXuqSBlHAE6Xw-yeJA0Tunw", // Linus Tech Tips
            "UC2C_jShtL725hvbm1arSV9w", // CGP Grey
            "UCsooa4yRKGN_zEE8iknghZA", // TED-Ed
            "UC6nSFpj9HTCZ5t-N3Rm3-HA"  // Vsauce
        ),
        FeedCategory.MUSIC to listOf(
            "UC-9-kyTW8ZkZNDHQJ6FgpwQ",
            "UCq-Fj5jknLsUf-MWSy4_brA",
            "UCJ0-OtVpF0wOKEqT2Z1HEtA"
        ),
        FeedCategory.GAMING to listOf(
            "UC-lHJZR3Gqxm24_Vd_AJ5Yw",
            "UCX6OQ3DkcsbYNE6H8uQQuVA"
        ),
        FeedCategory.PODCASTS to listOf(
            "UCSHZKyawb77ixDdsGog4iWA",
            "UCGq-a57w-aPwyi3pW7XLiHw"
        ),
        FeedCategory.LIVE to listOf(
            "UCSJ4gkVC6NrvII8umztf0Ow" // Lofi Girl
        )
    )

    suspend fun fetchCategoryFallback(category: FeedCategory, hideShorts: Boolean): List<VideoItem> =
        withContext(Dispatchers.IO) {
            val seeds = categoryChannelSeeds[category] ?: categoryChannelSeeds[FeedCategory.HOME].orEmpty()
            coroutineScope {
                seeds.map { cid ->
                    async { fetchChannelFeed(cid, hideShorts) }
                }.awaitAll().flatten()
            }.distinctBy { it.videoId }.sortedByDescending { it.publishedEpochSec }
        }

    suspend fun fetchChannelFeed(channelId: String, excludeShorts: Boolean = false): List<VideoItem> =
        withContext(Dispatchers.IO) {
            if (!channelId.startsWith("UC") || channelId.length < 10) return@withContext emptyList()
            val url = if (excludeShorts) {
                "https://www.youtube.com/feeds/videos.xml?playlist_id=UULF${channelId.drop(2)}"
            } else {
                "https://www.youtube.com/feeds/videos.xml?channel_id=$channelId"
            }

            val xml = fetchText(url) ?: run {
                if (excludeShorts) {
                    fetchText("https://www.youtube.com/feeds/videos.xml?channel_id=$channelId")
                } else null
            } ?: return@withContext emptyList()

            parseAtomFeed(xml)
        }

    suspend fun discoverLiveInstances(): List<InstanceConfig> = withContext(Dispatchers.IO) {
        val discovered = mutableListOf<InstanceConfig>()

        // 1. Discover healthy Invidious instances
        runCatching {
            val jsonText = fetchText("https://api.invidious.io/instances.json?sort_by=health")
            if (!jsonText.isNullOrBlank()) {
                val arr = JSONArray(jsonText)
                for (i in 0 until arr.length()) {
                    val pair = arr.optJSONArray(i) ?: continue
                    val domain = pair.optString(0)
                    val meta = pair.optJSONObject(1) ?: continue
                    val type = meta.optString("type")
                    val apiEnabled = meta.optBoolean("api", false)
                    val uri = meta.optString("uri").ifBlank { "https://$domain" }
                    if (type == "https" && apiEnabled && uri.startsWith("https://")) {
                        discovered.add(
                            InstanceConfig(
                                baseUrl = uri.trimEnd('/'),
                                label = "Invidious ($domain)",
                                backendEngine = BackendEngine.INVIDIOUS,
                                isHealthy = true
                            )
                        )
                    }
                    if (discovered.size >= 8) break
                }
            }
        }

        // 2. Discover active Piped instances from piped-instances JSON & TeamPiped docs
        runCatching {
            val jsonText = fetchText("https://piped-instances.kavin.rocks/")
            if (!jsonText.isNullOrBlank()) {
                val arr = JSONArray(jsonText)
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val apiUrl = obj.optString("api_url").trimEnd('/')
                    val name = obj.optString("name").ifBlank { apiUrl.removePrefix("https://") }
                    if (apiUrl.startsWith("https://")) {
                        discovered.add(
                            InstanceConfig(
                                baseUrl = apiUrl,
                                label = "Piped ($name)",
                                backendEngine = BackendEngine.PIPED,
                                isHealthy = true
                            )
                        )
                    }
                    if (discovered.size >= 16) break
                }
            }
        }

        runCatching {
            val mdText = fetchText("https://raw.githubusercontent.com/TeamPiped/documentation/main/content/docs/public-instances/index.md")
            if (!mdText.isNullOrBlank()) {
                val regex = Regex("""https://[a-zA-Z0-9.-]*piped[a-zA-Z0-9.-]*""")
                regex.findAll(mdText)
                    .map { it.value.trimEnd('/') }
                    .distinct()
                    .filter { it.contains("api", ignoreCase = true) || it.startsWith("https://api.") }
                    .take(8)
                    .forEach { apiUrl ->
                        val host = apiUrl.removePrefix("https://")
                        discovered.add(
                            InstanceConfig(
                                baseUrl = apiUrl,
                                label = "Piped ($host)",
                                backendEngine = BackendEngine.PIPED
                            )
                        )
                    }
            }
        }

        discovered.distinctBy { it.baseUrl }
    }

    fun isEmbedPagePlayable(url: String): Boolean {
        return runCatching {
            val req = Request.Builder().url(url).get().build()
            okHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use false
                val snippet = resp.body?.string()?.take(2048).orEmpty()
                !snippet.contains("403 Forbidden", ignoreCase = true) &&
                    !snippet.contains("Just a moment", ignoreCase = true) &&
                    !snippet.contains("Access denied", ignoreCase = true)
            }
        }.getOrDefault(false)
    }

    private fun fetchText(url: String): String? {
        return runCatching {
            val req = Request.Builder().url(url).get().build()
            okHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                resp.body?.string()
            }
        }.getOrNull()
    }

    private fun parseAtomFeed(xml: String): List<VideoItem> {
        val items = mutableListOf<VideoItem>()
        runCatching {
            val parser = Xml.newPullParser()
            parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            parser.setInput(StringReader(xml))

            var inEntry = false
            var videoId = ""
            var channelId = ""
            var title = ""
            var author = ""
            var published = ""
            var thumb = ""
            var views = 0L

            var eventType = parser.eventType
            while (eventType != XmlPullParser.END_DOCUMENT) {
                val tag = parser.name.orEmpty()
                when (eventType) {
                    XmlPullParser.START_TAG -> {
                        when (tag) {
                            "entry" -> {
                                inEntry = true
                                videoId = ""
                                channelId = ""
                                title = ""
                                author = ""
                                published = ""
                                thumb = ""
                                views = 0L
                            }
                            "yt:videoId" -> if (inEntry) videoId = parser.nextText().trim()
                            "yt:channelId" -> if (inEntry) channelId = parser.nextText().trim()
                            "title" -> if (inEntry && title.isBlank()) title = parser.nextText().trim()
                            "name" -> if (inEntry) author = parser.nextText().trim()
                            "published" -> if (inEntry) published = parser.nextText().trim()
                            "media:thumbnail" -> if (inEntry) {
                                thumb = parser.getAttributeValue(null, "url").orEmpty()
                            }
                            "media:statistics" -> if (inEntry) {
                                views = parser.getAttributeValue(null, "views")?.toLongOrNull() ?: 0L
                            }
                        }
                    }

                    XmlPullParser.END_TAG -> {
                        if (tag == "entry" && inEntry) {
                            inEntry = false
                            if (videoId.isNotBlank() && title.isNotBlank()) {
                                val epoch = parseIsoEpoch(published)
                                items.add(
                                    VideoItem(
                                        videoId = videoId,
                                        title = title,
                                        channelId = channelId,
                                        channelName = author.ifBlank { "Creator" },
                                        channelHandle = Formatters.formatHandle(author, channelId),
                                        thumbnailUrl = thumb.ifBlank { "https://i.ytimg.com/vi/$videoId/hqdefault.jpg" },
                                        durationSeconds = 0L,
                                        durationFormatted = "",
                                        viewsCount = views,
                                        viewsFormatted = if (views > 0) Formatters.formatCompactCount(views) else "",
                                        publishedText = formatRelativeDate(epoch),
                                        publishedEpochSec = epoch,
                                        badgeText = "RSS Direct"
                                    )
                                )
                            }
                        }
                    }
                }
                eventType = parser.next()
            }
        }
        return items
    }

    private fun parseIsoEpoch(raw: String): Long {
        if (raw.isBlank()) return 0L
        return runCatching {
            val clean = raw.substringBefore("+").substringBefore("Z")
            (isoFormat.parse(clean)?.time ?: 0L) / 1000L
        }.getOrDefault(0L)
    }

    private fun formatRelativeDate(epochSec: Long): String {
        if (epochSec <= 0L) return ""
        val diff = (System.currentTimeMillis() / 1000L) - epochSec
        return when {
            diff < 3600L -> "${(diff / 60L).coerceAtLeast(1)}m ago"
            diff < 86_400L -> "${diff / 3600L}h ago"
            diff < 604_800L -> "${diff / 86_400L}d ago"
            else -> "${diff / 604_800L}w ago"
        }
    }
}
