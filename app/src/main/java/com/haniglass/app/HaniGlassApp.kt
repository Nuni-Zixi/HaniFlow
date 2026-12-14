package com.haniglass.app

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.haniglass.app.data.AppPrefs
import com.haniglass.app.data.HanimeNetwork
import com.haniglass.app.player.Anime4KPluginManager
import com.haniglass.app.player.MpvPlayerEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class HaniGlassApp : Application(), ImageLoaderFactory {

    lateinit var prefs: AppPrefs
        private set
    lateinit var network: HanimeNetwork
        private set
    lateinit var anime4kManager: Anime4KPluginManager
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        prefs = AppPrefs(this)
        network = HanimeNetwork(this, prefs)
        anime4kManager = Anime4KPluginManager(this, prefs)

        // 后台异步解压内置 Anime4K 着色器与根证书，保证零冷启动卡顿
        appScope.launch {
            anime4kManager.ensureAssetsExtracted()
        }
        MpvPlayerEngine.initGlobalMpv(this)
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .okHttpClient { network.okHttpClient() }
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizeBytes(28 * 1024 * 1024) // 严格限制 28MB，避免叠加 MPV 缓冲区 OOM
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizeBytes(64L * 1024 * 1024)
                    .build()
            }
            .crossfade(180)
            .respectCacheHeaders(false)
            .build()
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= TRIM_MEMORY_UI_HIDDEN) {
            coil.Coil.imageLoader(this).memoryCache?.clear()
        }
    }
}
