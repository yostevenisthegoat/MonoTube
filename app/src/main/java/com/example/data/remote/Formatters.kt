package com.example.data.remote

import java.util.Locale
import kotlin.math.ln
import kotlin.math.pow

object Formatters {

    fun formatDuration(seconds: Long): String {
        if (seconds <= 0L) return "LIVE"
        val hrs = seconds / 3600
        val mins = (seconds % 3600) / 60
        val secs = seconds % 60
        return if (hrs > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hrs, mins, secs)
        } else {
            String.format(Locale.US, "%d:%02d", mins, secs)
        }
    }

    fun formatMillis(ms: Long): String {
        val totalSec = (ms / 1000L).coerceAtLeast(0L)
        return formatDuration(totalSec)
    }

    fun formatCompactCount(count: Long): String {
        if (count < 0L) return "0"
        if (count < 1_000L) return count.toString()
        val exp = (ln(count.toDouble()) / ln(1000.0)).toInt().coerceAtMost(3)
        val suffixes = charArrayOf('K', 'M', 'B')
        val value = count / 1000.0.pow(exp.toDouble())
        return if (value >= 100 || value % 1.0 < 0.05) {
            String.format(Locale.US, "%.0f%c", value, suffixes[exp - 1])
        } else {
            String.format(Locale.US, "%.1f%c", value, suffixes[exp - 1])
        }
    }

    fun formatHandle(authorName: String, channelId: String = ""): String {
        val cleaned = authorName.trim().replace(Regex("\\s+"), "")
        return if (cleaned.isNotEmpty()) "@$cleaned" else "@${channelId.take(10)}"
    }

    fun extractVideoIdFromUrl(urlOrId: String?): String {
        if (urlOrId.isNullOrBlank()) return ""
        return when {
            urlOrId.contains("v=") -> urlOrId.substringAfter("v=").substringBefore("&")
            urlOrId.contains("shorts/") -> urlOrId.substringAfter("shorts/").substringBefore("?")
            urlOrId.startsWith("/") -> urlOrId.substringAfterLast("/").substringBefore("?")
            else -> urlOrId
        }
    }

    fun extractChannelIdFromUrl(urlOrId: String?): String {
        if (urlOrId.isNullOrBlank()) return ""
        return urlOrId
            .substringAfter("/channel/", urlOrId)
            .substringBefore("?")
            .substringBefore("/")
    }

    fun resolveAbsoluteUrl(baseUrl: String, maybeRelative: String?): String {
        if (maybeRelative.isNullOrBlank()) return ""
        return when {
            maybeRelative.startsWith("http://") || maybeRelative.startsWith("https://") -> maybeRelative
            maybeRelative.startsWith("//") -> "https:$maybeRelative"
            maybeRelative.startsWith("/") -> "${baseUrl.trimEnd('/')}$maybeRelative"
            else -> maybeRelative
        }
    }
}
