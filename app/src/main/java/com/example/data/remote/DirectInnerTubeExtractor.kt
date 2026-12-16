package com.example.data.remote

import com.example.data.model.StreamSource
import com.example.data.model.VideoDetail
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

/**
 * Direct unauthenticated InnerTube extractor using mobile/VR/TV-embedded clients
 * and pre-flight Range checks to guarantee returned stream URLs are playable (no HTTP 403).
 */
class DirectInnerTubeExtractor(
    private val okHttpClient: OkHttpClient
) {
    private data class ClientProfile(
        val name: String,
        val version: String,
        val userAgent: String,
        val contextBody: (String) -> JSONObject
    )

    private val clientProfiles = listOf(
        ClientProfile(
            name = "ANDROID_VR",
            version = "1.60.19",
            userAgent = StreamHeaderHelper.UA_ANDROID_VR,
            contextBody = { region ->
                JSONObject().apply {
                    put("clientName", "ANDROID_VR")
                    put("clientVersion", "1.60.19")
                    put("deviceMake", "Oculus")
                    put("deviceModel", "Quest 3")
                    put("osName", "Android")
                    put("osVersion", "12L")
                    put("androidSdkVersion", 32)
                    put("hl", "en")
                    put("gl", region)
                }
            }
        ),
        ClientProfile(
            name = "IOS",
            version = "20.10.4",
            userAgent = StreamHeaderHelper.UA_IOS,
            contextBody = { region ->
                JSONObject().apply {
                    put("clientName", "IOS")
                    put("clientVersion", "20.10.4")
                    put("deviceMake", "Apple")
                    put("deviceModel", "iPhone16,2")
                    put("osName", "iPhone")
                    put("osVersion", "18.3.2.22D82")
                    put("hl", "en")
                    put("gl", region)
                }
            }
        ),
        ClientProfile(
            name = "ANDROID_TESTSUITE",
            version = "1.9",
            userAgent = StreamHeaderHelper.UA_ANDROID,
            contextBody = { region ->
                JSONObject().apply {
                    put("clientName", "ANDROID_TESTSUITE")
                    put("clientVersion", "1.9")
                    put("osName", "Android")
                    put("osVersion", "14")
                    put("androidSdkVersion", 34)
                    put("hl", "en")
                    put("gl", region)
                }
            }
        ),
        ClientProfile(
            name = "TVHTML5_SIMPLY_EMBEDDED_PLAYER",
            version = "2.0",
            userAgent = StreamHeaderHelper.UA_TV,
            contextBody = { region ->
                JSONObject().apply {
                    put("clientName", "TVHTML5_SIMPLY_EMBEDDED_PLAYER")
                    put("clientVersion", "2.0")
                    put("hl", "en")
                    put("gl", region)
                }
            }
        )
    )

    suspend fun extractPlayableDetail(
        videoId: String,
        regionCode: String = "US"
    ): VideoDetail? = withContext(Dispatchers.IO) {
        val cleanId = videoId.trim()
        val cleanRegion = regionCode.trim().uppercase().ifBlank { "US" }
        if (cleanId.isBlank()) return@withContext null

        for (profile in clientProfiles) {
            val detail = runCatching { fetchWithProfile(cleanId, profile, cleanRegion) }.getOrNull() ?: continue
            val verified = filterVerifiedStreams(detail)
            if (verified != null) {
                return@withContext verified
            }
        }
        null
    }

    private fun filterVerifiedStreams(detail: VideoDetail): VideoDetail? {
        val firstMuxed = detail.videoStreams.firstOrNull()
        val firstVideoOnly = detail.videoOnlyStreams.firstOrNull()
        val firstAudio = detail.audioStreams.firstOrNull()
        val hls = detail.hlsUrl

        val muxedOk = firstMuxed != null &&
            StreamHeaderHelper.isStreamUrlReachable(okHttpClient, firstMuxed.url, firstMuxed.userAgent)
        val adaptiveOk = !muxedOk && firstVideoOnly != null && firstAudio != null &&
            StreamHeaderHelper.isStreamUrlReachable(okHttpClient, firstVideoOnly.url, firstVideoOnly.userAgent) &&
            StreamHeaderHelper.isStreamUrlReachable(okHttpClient, firstAudio.url, firstAudio.userAgent)
        val hlsOk = !hls.isNullOrBlank() &&
            StreamHeaderHelper.isStreamUrlReachable(okHttpClient, hls, detail.userAgent, isManifest = true)

        if (!muxedOk && !adaptiveOk && !hlsOk) {
            return null
        }

        return detail.copy(
            videoStreams = if (muxedOk) detail.videoStreams else emptyList(),
            videoOnlyStreams = if (adaptiveOk) detail.videoOnlyStreams else emptyList(),
            hlsUrl = if (hlsOk) hls else null
        )
    }

    private fun fetchWithProfile(videoId: String, profile: ClientProfile, regionCode: String): VideoDetail? {
        val payload = JSONObject().apply {
            put("videoId", videoId)
            put("context", JSONObject().apply {
                put("client", profile.contextBody(regionCode))
                if (profile.name == "TVHTML5_SIMPLY_EMBEDDED_PLAYER") {
                    put("thirdParty", JSONObject().put("embedUrl", "https://www.youtube.com/"))
                }
            })
            put("playbackContext", JSONObject().apply {
                put("contentPlaybackContext", JSONObject().apply {
                    put("html5Preference", "HTML5_PREF_WANTS")
                })
            })
            put("racyCheckOk", true)
            put("contentCheckOk", true)
        }

        val req = Request.Builder()
            .url("https://www.youtubei.com/youtubei/v1/player?prettyPrint=false")
            .header("User-Agent", profile.userAgent)
            .header("Content-Type", "application/json")
            .header("X-YouTube-Client-Name", clientHeaderId(profile.name))
            .header("X-YouTube-Client-Version", profile.version)
            .header("Origin", "https://www.youtube.com")
            .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        val root = okHttpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return null
            val body = resp.body?.string().orEmpty()
            if (body.isBlank()) return null
            JSONObject(body)
        }

        val playability = root.optJSONObject("playabilityStatus")
        val status = playability?.optString("status").orEmpty()
        if (!status.equals("OK", ignoreCase = true)) {
            return null
        }

        val streamingData = root.optJSONObject("streamingData") ?: return null
        val muxedStreams = mutableListOf<StreamSource>()
        val videoOnlyStreams = mutableListOf<StreamSource>()
        val audioStreams = mutableListOf<StreamSource>()

        parseFormatsArray(streamingData.optJSONArray("formats"), profile.userAgent, muxedStreams, videoOnlyStreams, audioStreams, muxedDefault = true)
        parseFormatsArray(streamingData.optJSONArray("adaptiveFormats"), profile.userAgent, muxedStreams, videoOnlyStreams, audioStreams, muxedDefault = false)

        val hlsUrl = streamingData.optString("hlsManifestUrl").takeIf { it.startsWith("http") }
        val dashUrl = streamingData.optString("dashManifestUrl").takeIf { it.startsWith("http") }

        val details = root.optJSONObject("videoDetails")
        val title = details?.optString("title").orEmpty()
        val channelId = details?.optString("channelId").orEmpty()
        val author = details?.optString("author").orEmpty().ifBlank { "Creator" }
        val lengthSec = details?.optString("lengthSeconds")?.toLongOrNull() ?: 0L
        val views = details?.optString("viewCount")?.toLongOrNull() ?: 0L
        val description = details?.optString("shortDescription").orEmpty()
        val thumb = details?.optJSONObject("thumbnail")?.optJSONArray("thumbnails")?.let { arr ->
            if (arr.length() > 0) arr.optJSONObject(arr.length() - 1)?.optString("url").orEmpty() else ""
        }.orEmpty().ifBlank { "https://i.ytimg.com/vi/$videoId/hqdefault.jpg" }

        return VideoDetail(
            videoId = videoId,
            title = title,
            channelId = channelId,
            channelName = author,
            channelHandle = Formatters.formatHandle(author, channelId),
            channelAvatarUrl = "",
            subscriberCountText = "",
            thumbnailUrl = thumb,
            description = description,
            durationSeconds = lengthSec,
            viewsCount = views,
            viewsFormatted = if (views > 0L) Formatters.formatCompactCount(views) else "",
            likesCount = 0L,
            publishedText = "",
            hlsUrl = hlsUrl,
            dashUrl = dashUrl,
            videoStreams = muxedStreams.sortedByDescending { it.height },
            videoOnlyStreams = videoOnlyStreams.sortedByDescending { it.height },
            audioStreams = audioStreams,
            relatedVideos = emptyList(),
            userAgent = profile.userAgent
        )
    }

    private fun parseFormatsArray(
        array: JSONArray?,
        userAgent: String,
        muxedOut: MutableList<StreamSource>,
        videoOnlyOut: MutableList<StreamSource>,
        audioOut: MutableList<StreamSource>,
        muxedDefault: Boolean
    ) {
        if (array == null) return
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val directUrl = obj.optString("url")
            if (directUrl.isBlank() || !directUrl.startsWith("http")) continue

            val mimeType = obj.optString("mimeType")
            val height = obj.optInt("height", 0)
            val qualityLabel = obj.optString("qualityLabel")
                .ifBlank { if (height > 0) "${height}p" else obj.optString("audioQuality", "Audio") }
            val bitrate = obj.optInt("averageBitrate", obj.optInt("bitrate", 0))

            when {
                mimeType.startsWith("audio/", ignoreCase = true) -> {
                    val label = if (bitrate > 0) "${bitrate / 1000}kbps" else qualityLabel
                    audioOut.add(
                        StreamSource(
                            url = directUrl,
                            qualityLabel = label,
                            height = 0,
                            mimeType = mimeType,
                            isAudioOnly = true,
                            userAgent = userAgent
                        )
                    )
                }
                muxedDefault -> {
                    muxedOut.add(
                        StreamSource(
                            url = directUrl,
                            qualityLabel = qualityLabel,
                            height = if (height > 0) height else 360,
                            mimeType = mimeType,
                            isAudioOnly = false,
                            userAgent = userAgent
                        )
                    )
                }
                mimeType.startsWith("video/", ignoreCase = true) -> {
                    videoOnlyOut.add(
                        StreamSource(
                            url = directUrl,
                            qualityLabel = qualityLabel,
                            height = if (height > 0) height else 720,
                            mimeType = mimeType,
                            isAudioOnly = false,
                            isVideoOnly = true,
                            userAgent = userAgent
                        )
                    )
                }
            }
        }
    }

    private fun clientHeaderId(clientName: String): String = when (clientName) {
        "ANDROID_VR" -> "28"
        "IOS" -> "5"
        "ANDROID_TESTSUITE" -> "30"
        "TVHTML5_SIMPLY_EMBEDDED_PLAYER" -> "85"
        else -> "1"
    }
}
