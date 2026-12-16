package com.example.data.remote

import okhttp3.OkHttpClient
import okhttp3.Request

object StreamHeaderHelper {
    const val UA_ANDROID_VR =
        "com.google.android.apps.youtube.vr.oculus/1.60.19 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip"
    const val UA_IOS =
        "com.google.ios.youtube/20.10.4 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X;)"
    const val UA_ANDROID =
        "com.google.android.youtube/19.45.38 (Linux; U; Android 14; en_US) gzip"
    const val UA_ANDROID_MUSIC =
        "com.google.android.apps.youtube.music/7.29.52 (Linux; U; Android 14) gzip"
    const val UA_TV =
        "Mozilla/5.0 (SMART-TV; LINUX; Tizen 6.5) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/108.0.5359.125 TV Safari/537.36"
    const val UA_WEB =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/133.0.0.0 Mobile Safari/537.36"

    private val clientParamRegex = Regex("""[?&]c=([A-Za-z0-9_]+)""")

    fun resolveHeadersForStream(url: String, explicitUa: String? = null): Pair<String, Map<String, String>> {
        val clientParam = clientParamRegex.find(url)?.groupValues?.getOrNull(1)?.uppercase()
        val isGoogleVideo = url.contains("googlevideo.com", ignoreCase = true)

        val userAgent = when {
            clientParam == "IOS" -> UA_IOS
            clientParam == "ANDROID_VR" -> UA_ANDROID_VR
            clientParam == "ANDROID" -> UA_ANDROID
            clientParam == "ANDROID_MUSIC" -> UA_ANDROID_MUSIC
            clientParam == "TVHTML5" || clientParam == "TVHTML5_SIMPLY_EMBEDDED_PLAYER" -> UA_TV
            !explicitUa.isNullOrBlank() -> explicitUa
            else -> UA_WEB
        }

        val extraHeaders = if (isGoogleVideo && (clientParam == null || clientParam.startsWith("WEB") || clientParam.startsWith("TV"))) {
            mapOf(
                "Origin" to "https://www.youtube.com",
                "Referer" to "https://www.youtube.com/"
            )
        } else {
            emptyMap()
        }

        return userAgent to extraHeaders
    }

    fun isStreamUrlReachable(
        client: OkHttpClient,
        url: String,
        explicitUa: String? = null,
        isManifest: Boolean = false
    ): Boolean {
        if (url.isBlank() || !url.startsWith("http")) return false
        val (ua, headers) = resolveHeadersForStream(url, explicitUa)
        return runCatching {
            val builder = Request.Builder()
                .url(url)
                .header("User-Agent", ua)
            if (!isManifest && !url.contains(".m3u8", ignoreCase = true) && !url.contains(".mpd", ignoreCase = true)) {
                builder.header("Range", "bytes=0-1")
            }
            headers.forEach { (k, v) -> builder.header(k, v) }

            client.newCall(builder.get().build()).execute().use { resp ->
                resp.code in 200..299 || resp.code == 206
            }
        }.getOrDefault(false)
    }
}
