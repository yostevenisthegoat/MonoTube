package com.example.playback

import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory

object PlaybackHolder {
    private const val DEFAULT_UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:140.0) Gecko/20100101 Firefox/140.0"

    @Volatile
    private var sharedPlayer: ExoPlayer? = null

    @OptIn(UnstableApi::class)
    fun getOrCreatePlayer(context: Context): ExoPlayer {
        val existing = sharedPlayer
        if (existing != null) return existing
        return synchronized(this) {
            sharedPlayer ?: run {
                val httpFactory = DefaultHttpDataSource.Factory()
                    .setUserAgent(DEFAULT_UA)
                    .setAllowCrossProtocolRedirects(true)
                    .setConnectTimeoutMs(10_000)
                    .setReadTimeoutMs(15_000)

                ExoPlayer.Builder(context.applicationContext)
                    .setMediaSourceFactory(DefaultMediaSourceFactory(httpFactory))
                    .setLoadControl(
                        DefaultLoadControl.Builder()
                            .setBufferDurationsMs(15_000, 45_000, 1_500, 3_000)
                            .build()
                    )
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                            .setUsage(C.USAGE_MEDIA)
                            .build(),
                        true
                    )
                    .setHandleAudioBecomingNoisy(true)
                    .build()
                    .also { sharedPlayer = it }
            }
        }
    }

    fun startServiceIfNeeded(context: Context) {
        val appCtx = context.applicationContext
        val intent = Intent(appCtx, MonotubePlaybackService::class.java)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                appCtx.startForegroundService(intent)
            } else {
                appCtx.startService(intent)
            }
        }
    }

    fun stopService(context: Context) {
        val appCtx = context.applicationContext
        runCatching {
            appCtx.stopService(Intent(appCtx, MonotubePlaybackService::class.java))
        }
    }
}
