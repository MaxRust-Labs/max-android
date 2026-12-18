package dev.maxgram.app

import android.app.Application
import android.util.Log
import coil3.EventListener
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.disk.directory
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.ErrorResult
import coil3.request.ImageRequest
import dev.maxgram.app.core.prefs.AppPreferences
import dev.maxgram.app.core.rust.MaxRepository
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class MaxGramApplication : Application(), SingletonImageLoader.Factory {
    lateinit var preferences: AppPreferences
        private set

    lateinit var repository: MaxRepository
        private set

    override fun onCreate() {
        super.onCreate()
        preferences = AppPreferences(this)
        repository = MaxRepository(this, preferences)
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader {
        val okHttp = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val req = chain.request().newBuilder()
                    .header("User-Agent", "MaxGram/${BuildConfig.VERSION_NAME} (Android)")
                    .build()
                chain.proceed(req)
            }
            .build()

        return ImageLoader.Builder(context)
            .components {
                add(OkHttpNetworkFetcherFactory(callFactory = { okHttp }))
            }
            .memoryCache {
                MemoryCache.Builder()
                    .maxSizePercent(context, 0.25)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(context.cacheDir.resolve("image_cache"))
                    .maxSizeBytes(256L * 1024L * 1024L)
                    .build()
            }
            .eventListener(object : EventListener() {
                override fun onError(request: ImageRequest, result: ErrorResult) {
                    val host = runCatching {
                        android.net.Uri.parse(request.data.toString()).host
                    }.getOrNull() ?: "unknown"
                    Log.w(
                        "MaxImage",
                        "Image load failed host=$host error=${result.throwable.javaClass.simpleName}: ${result.throwable.message}",
                    )
                }
            })
            .build()
    }
}
