package com.example

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.example.data.local.FreeTubeDatabase
import com.example.data.local.PreferencesDataStore
import com.example.data.remote.InvidiousApiService
import com.example.data.remote.MediaRepository
import com.example.data.remote.PipedApiService
import com.example.data.remote.SponsorBlockApiService
import com.example.data.remote.SponsorBlockRepository
import com.example.data.remote.YouTubeRssFallback
import com.example.data.repository.LibraryRepository
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit

class AppContainer(application: Application) {
    private val headerInterceptor = Interceptor { chain ->
        val req = chain.request().newBuilder()
            .header(
                "User-Agent",
                "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
            )
            .header("Accept", "application/json, text/plain, */*")
            .header("Accept-Language", "en-US,en;q=0.9")
            .build()
        chain.proceed(req)
    }

    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .addInterceptor(headerInterceptor)
        .connectTimeout(7, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .writeTimeout(10, TimeUnit.SECONDS)
        .callTimeout(14, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    private val pipePipeOkHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .writeTimeout(12, TimeUnit.SECONDS)
        .callTimeout(15, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val baseRetrofit: Retrofit = Retrofit.Builder()
        .baseUrl("https://pipedapi.adminforge.de/")
        .client(okHttpClient)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()

    private val sponsorBlockRetrofit: Retrofit = Retrofit.Builder()
        .baseUrl("https://sponsor.ajay.app/")
        .client(okHttpClient)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()

    val database: FreeTubeDatabase = FreeTubeDatabase.build(application)
    val preferencesDataStore: PreferencesDataStore = PreferencesDataStore(application)

    val libraryRepository: LibraryRepository = LibraryRepository(
        subscriptionDao = database.subscriptionDao(),
        customFeedDao = database.customFeedDao(),
        playlistDao = database.playlistDao(),
        watchHistoryDao = database.watchHistoryDao(),
        instanceDao = database.instanceDao(),
        recentSearchDao = database.recentSearchDao()
    )

    private val rssFallback = YouTubeRssFallback(okHttpClient)
    private val directInnerTube = com.example.data.remote.DirectInnerTubeExtractor(pipePipeOkHttpClient)
    private val pipePipeExtractor = com.example.data.remote.PipePipeDirectExtractor(pipePipeOkHttpClient)

    val mediaRepository: MediaRepository = MediaRepository(
        pipePipeExtractor = pipePipeExtractor,
        directInnerTube = directInnerTube,
        pipedApi = baseRetrofit.create(PipedApiService::class.java),
        invidiousApi = baseRetrofit.create(InvidiousApiService::class.java),
        rssFallback = rssFallback,
        libraryRepository = libraryRepository,
        prefsDataStore = preferencesDataStore,
        probeHttpClient = okHttpClient
    )

    val sponsorBlockRepository: SponsorBlockRepository = SponsorBlockRepository(
        api = sponsorBlockRetrofit.create(SponsorBlockApiService::class.java)
    )
}

class FreeTubeApplication : Application(), ImageLoaderFactory {
    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        appScope.launch {
            container.libraryRepository.seedDefaultsIfNeeded()
        }
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.25)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("coil_thumb_cache"))
                    .maxSizeBytes(64L * 1024L * 1024L)
                    .build()
            }
            .crossfade(160)
            .respectCacheHeaders(false)
            .build()
    }
}
