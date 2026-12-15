package com.haniglass.app

import android.app.Application
import coil.Coil
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.haniglass.app.data.AppPrefs
import com.haniglass.app.data.HanimeNetwork
import com.haniglass.app.data.PageCacheStore
import com.haniglass.app.data.ProxyManager
import com.haniglass.app.data.UpdateManager
import com.haniglass.app.data.VideoDownloader
import com.haniglass.app.player.Anime4KPluginManager
import com.haniglass.app.player.MpvPlayerEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File

class HaniGlassApp : Application(), ImageLoaderFactory {

    lateinit var prefs: AppPrefs
        private set
    lateinit var proxyManager: ProxyManager
        private set
    lateinit var network: HanimeNetwork
        private set
    lateinit var anime4kManager: Anime4KPluginManager
        private set
    lateinit var pageCache: PageCacheStore
        private set
    lateinit var downloader: VideoDownloader
        private set
    lateinit var updateManager: UpdateManager
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        prefs = AppPrefs(this)
        proxyManager = ProxyManager(this, prefs)
        network = HanimeNetwork(this, prefs, proxyManager)
        anime4kManager = Anime4KPluginManager(this, prefs)
        pageCache = PageCacheStore()
        downloader = VideoDownloader(this, prefs, network)
        updateManager = UpdateManager(this, prefs, network)

        appScope.launch {
            if (prefs.proxySettings.value.modeEnum.isEnabled) {
                proxyManager.applyCurrentProxy()
            }
            network.refreshCurrentCountry()
        }
        appScope.launch {
            anime4kManager.ensureAssetsExtracted()
        }
        appScope.launch {
            checkAndRunAutoCacheCleanup()
        }
        MpvPlayerEngine.initGlobalMpv(this)
    }

    private fun checkAndRunAutoCacheCleanup() {
        val st = prefs.storageSettings.value
        val hours = st.autoClearCacheHours
        if (hours <= 0) return
        val now = System.currentTimeMillis()
        if (st.lastCacheClearedAtMs <= 0L) {
            prefs.updateStorageSettings { it.copy(lastCacheClearedAtMs = now) }
            return
        }
        val intervalMs = hours.toLong() * 3_600_000L
        if (now - st.lastCacheClearedAtMs >= intervalMs) {
            clearAllCaches()
        }
    }

    override fun newImageLoader(): ImageLoader {
        val diskMb = prefs.storageSettings.value.imageCacheMb.coerceIn(16, 512).toLong()
        return ImageLoader.Builder(this)
            .okHttpClient { network.imageOkHttpClient() }
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizeBytes(28 * 1024 * 1024)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizeBytes(diskMb * 1024L * 1024L)
                    .build()
            }
            .crossfade(160)
            .respectCacheHeaders(false)
            .build()
    }

    fun computeCacheBytes(): Long {
        fun dirSize(f: File): Long {
            if (!f.exists()) return 0L
            if (f.isFile) return f.length()
            return f.listFiles()?.sumOf { dirSize(it) } ?: 0L
        }
        return dirSize(cacheDir)
    }

    fun clearAllCaches() {
        pageCache.clearAll()
        runCatching {
            val loader = Coil.imageLoader(this)
            loader.memoryCache?.clear()
            loader.diskCache?.clear()
        }
        runCatching {
            cacheDir.resolve("image_cache").deleteRecursively()
        }
        prefs.updateStorageSettings { it.copy(lastCacheClearedAtMs = System.currentTimeMillis()) }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= TRIM_MEMORY_UI_HIDDEN) {
            Coil.imageLoader(this).memoryCache?.clear()
        }
    }
}
