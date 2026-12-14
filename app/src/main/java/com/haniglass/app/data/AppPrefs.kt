package com.haniglass.app.data

import android.content.Context
import android.content.SharedPreferences
import com.haniglass.app.ui.glass.GlassAccent
import com.haniglass.app.ui.glass.GlassConfig
import com.haniglass.app.ui.glass.LiquidGlassQuality
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

object HanimeMirrors {
    val URLS = listOf(
        "https://hanime1.me/",
        "https://hanime1.com/",
        "https://hanimeone.me/",
    )
    const val PRIMARY_MEDIA_CDN = "vdownload.hembed.com"
    const val BACKUP_MEDIA_CDN = "1497203185.rsc.cdn77.org"
    const val USER_AGENT =
        "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/136.0.0.0 Mobile Safari/537.36"
}

data class PlayerSettings(
    val hwdec: String = "mediacodec-copy", // mediacodec-copy 支持 Anime4K GLSL 着色器管线
    val gpuNext: Boolean = false,
    val framedrop: Boolean = true,
    val deband: Boolean = false,
    val cacheSecs: Int = 30,
    val defaultQuality: String = "1080P",
)

data class NetworkSettings(
    val baseUrl: String = HanimeMirrors.URLS.first(),
    val useBackupCdn: Boolean = false,
    val cloudflareCookie: String = "",
    val httpProxyHost: String = "",
    val httpProxyPort: Int = 0,
)

/**
 * 极轻量本地持久化存储（SharedPreferences + org.json），零数据库初始化开销。
 */
class AppPrefs(context: Context) {

    private val sp: SharedPreferences =
        context.applicationContext.getSharedPreferences("haniglass_prefs", Context.MODE_PRIVATE)

    private val _glassConfig = MutableStateFlow(loadGlassConfig())
    val glassConfig: StateFlow<GlassConfig> = _glassConfig.asStateFlow()

    private val _playerSettings = MutableStateFlow(loadPlayerSettings())
    val playerSettings: StateFlow<PlayerSettings> = _playerSettings.asStateFlow()

    private val _networkSettings = MutableStateFlow(loadNetworkSettings())
    val networkSettings: StateFlow<NetworkSettings> = _networkSettings.asStateFlow()

    private val _favorites = MutableStateFlow(loadFavorites())
    val favorites: StateFlow<List<VideoItem>> = _favorites.asStateFlow()

    private val _history = MutableStateFlow(loadHistory())
    val history: StateFlow<List<WatchHistoryEntry>> = _history.asStateFlow()

    // Anime4K 插件配置
    var anime4kPresetId: String
        get() = sp.getString("anime4k_preset", "lite") ?: "lite"
        set(value) = sp.edit().putString("anime4k_preset", value).apply()

    var customShaderChainJson: String
        get() = sp.getString("anime4k_custom_chain", "[]") ?: "[]"
        set(value) = sp.edit().putString("anime4k_custom_chain", value).apply()

    private fun loadGlassConfig(): GlassConfig {
        val qName = sp.getString("glass_quality", LiquidGlassQuality.BALANCED.name)
        val aName = sp.getString("glass_accent", GlassAccent.SAKURA.name)
        return GlassConfig(
            quality = LiquidGlassQuality.entries.firstOrNull { it.name == qName }
                ?: LiquidGlassQuality.BALANCED,
            accent = GlassAccent.entries.firstOrNull { it.name == aName }
                ?: GlassAccent.SAKURA,
            glassAlpha = sp.getFloat("glass_alpha", 0.14f),
            animateBackdrop = sp.getBoolean("glass_animate_bg", false),
        )
    }

    fun updateGlassConfig(transform: (GlassConfig) -> GlassConfig) {
        val next = transform(_glassConfig.value)
        _glassConfig.value = next
        sp.edit()
            .putString("glass_quality", next.quality.name)
            .putString("glass_accent", next.accent.name)
            .putFloat("glass_alpha", next.glassAlpha)
            .putBoolean("glass_animate_bg", next.animateBackdrop)
            .apply()
    }

    private fun loadPlayerSettings(): PlayerSettings = PlayerSettings(
        hwdec = sp.getString("mpv_hwdec", "mediacodec-copy") ?: "mediacodec-copy",
        gpuNext = sp.getBoolean("mpv_gpu_next", false),
        framedrop = sp.getBoolean("mpv_framedrop", true),
        deband = sp.getBoolean("mpv_deband", false),
        cacheSecs = sp.getInt("mpv_cache_secs", 30),
        defaultQuality = sp.getString("default_quality", "1080P") ?: "1080P",
    )

    fun updatePlayerSettings(transform: (PlayerSettings) -> PlayerSettings) {
        val next = transform(_playerSettings.value)
        _playerSettings.value = next
        sp.edit()
            .putString("mpv_hwdec", next.hwdec)
            .putBoolean("mpv_gpu_next", next.gpuNext)
            .putBoolean("mpv_framedrop", next.framedrop)
            .putBoolean("mpv_deband", next.deband)
            .putInt("mpv_cache_secs", next.cacheSecs)
            .putString("default_quality", next.defaultQuality)
            .apply()
    }

    private fun loadNetworkSettings(): NetworkSettings = NetworkSettings(
        baseUrl = sp.getString("net_base_url", HanimeMirrors.URLS.first())
            ?: HanimeMirrors.URLS.first(),
        useBackupCdn = sp.getBoolean("net_backup_cdn", false),
        cloudflareCookie = sp.getString("net_cf_cookie", "") ?: "",
        httpProxyHost = sp.getString("net_proxy_host", "") ?: "",
        httpProxyPort = sp.getInt("net_proxy_port", 0),
    )

    fun updateNetworkSettings(transform: (NetworkSettings) -> NetworkSettings) {
        val next = transform(_networkSettings.value)
        _networkSettings.value = next
        sp.edit()
            .putString("net_base_url", next.baseUrl)
            .putBoolean("net_backup_cdn", next.useBackupCdn)
            .putString("net_cf_cookie", next.cloudflareCookie)
            .putString("net_proxy_host", next.httpProxyHost)
            .putInt("net_proxy_port", next.httpProxyPort)
            .apply()
    }

    fun toggleFavorite(item: VideoItem): Boolean {
        val current = _favorites.value.toMutableList()
        val idx = current.indexOfFirst { it.videoCode == item.videoCode }
        val added = if (idx >= 0) {
            current.removeAt(idx)
            false
        } else {
            current.add(0, item)
            true
        }
        _favorites.value = current
        saveFavorites(current)
        return added
    }

    fun isFavorite(videoCode: String): Boolean =
        _favorites.value.any { it.videoCode == videoCode }

    private fun loadFavorites(): List<VideoItem> {
        val raw = sp.getString("local_favorites", "[]") ?: "[]"
        return runCatching {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        VideoItem(
                            videoCode = o.optString("code"),
                            title = o.optString("title"),
                            coverUrl = o.optString("cover"),
                            duration = o.optString("duration"),
                            views = o.optString("views"),
                            artist = o.optString("artist"),
                            uploadTime = o.optString("uploadTime"),
                        ),
                    )
                }
            }.filter { it.videoCode.isNotBlank() }
        }.getOrDefault(emptyList())
    }

    private fun saveFavorites(list: List<VideoItem>) {
        val arr = JSONArray()
        list.take(200).forEach {
            arr.put(
                JSONObject().apply {
                    put("code", it.videoCode)
                    put("title", it.title)
                    put("cover", it.coverUrl)
                    put("duration", it.duration)
                    put("views", it.views)
                    put("artist", it.artist)
                    put("uploadTime", it.uploadTime)
                },
            )
        }
        sp.edit().putString("local_favorites", arr.toString()).apply()
    }

    fun recordHistory(
        videoCode: String,
        title: String,
        coverUrl: String,
        artist: String,
        positionMs: Long,
        durationMs: Long,
    ) {
        val current = _history.value.toMutableList()
        current.removeAll { it.videoCode == videoCode }
        current.add(
            0,
            WatchHistoryEntry(
                videoCode = videoCode,
                title = title,
                coverUrl = coverUrl,
                artist = artist,
                positionMs = positionMs,
                durationMs = durationMs,
                watchedAt = System.currentTimeMillis(),
            ),
        )
        val trimmed = current.take(100)
        _history.value = trimmed
        saveHistory(trimmed)
    }

    fun clearHistory() {
        _history.value = emptyList()
        sp.edit().putString("local_history", "[]").apply()
    }

    fun getLastPositionMs(videoCode: String): Long =
        _history.value.firstOrNull { it.videoCode == videoCode }?.positionMs ?: 0L

    private fun loadHistory(): List<WatchHistoryEntry> {
        val raw = sp.getString("local_history", "[]") ?: "[]"
        return runCatching {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        WatchHistoryEntry(
                            videoCode = o.optString("code"),
                            title = o.optString("title"),
                            coverUrl = o.optString("cover"),
                            artist = o.optString("artist"),
                            positionMs = o.optLong("pos", 0L),
                            durationMs = o.optLong("dur", 0L),
                            watchedAt = o.optLong("at", 0L),
                        ),
                    )
                }
            }.filter { it.videoCode.isNotBlank() }
        }.getOrDefault(emptyList())
    }

    private fun saveHistory(list: List<WatchHistoryEntry>) {
        val arr = JSONArray()
        list.forEach {
            arr.put(
                JSONObject().apply {
                    put("code", it.videoCode)
                    put("title", it.title)
                    put("cover", it.coverUrl)
                    put("artist", it.artist)
                    put("pos", it.positionMs)
                    put("dur", it.durationMs)
                    put("at", it.watchedAt)
                },
            )
        }
        sp.edit().putString("local_history", arr.toString()).apply()
    }
}
