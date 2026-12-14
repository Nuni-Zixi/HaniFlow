package com.haniglass.app.data

import android.content.Context
import android.content.SharedPreferences
import com.haniglass.app.ui.glass.GlassConfig
import com.haniglass.app.ui.glass.ThemeMode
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
        "https://javchu.com/",
    )
    const val JAVCHU_URL = "https://javchu.com/"
    const val PRIMARY_MEDIA_CDN = "vdownload.hembed.com"
    const val BACKUP_MEDIA_CDN = "1497203185.rsc.cdn77.org"
    const val USER_AGENT =
        "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/136.0.0.0 Mobile Safari/537.36"

    fun isJavchu(baseUrl: String): Boolean = baseUrl.contains("javchu", ignoreCase = true)
}

data class PrivacySettings(
    val hideUserId: Boolean = false,
    val blurAvatar: Boolean = false,
)

data class PlayerSettings(
    val hwdec: String = "mediacodec-copy", // auto-copy / mediacodec-copy / mediacodec / vulkan-copy / vulkan / no
    val renderer: String = "gpu",          // gpu / gpu-next
    val profile: String = "default",       // default / fast / gpu-hq
    val framedrop: Boolean = true,
    val deband: Boolean = false,
    val cacheSecs: Int = 30,
    val defaultQuality: String = "1080P",
    val longPressSpeed: Float = 2.0f,
)

data class StorageSettings(
    val imageCacheMb: Int = 64,
    val keepPageCache: Boolean = true,
    val downloadTreeUri: String = "",
    val downloadDirLabel: String = "",
)

data class NetworkSettings(
    val baseUrl: String = HanimeMirrors.URLS.first(),
    val useBackupCdn: Boolean = false,
    val cloudflareCookie: String = "",
    val loginCookie: String = "",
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

    private val _storageSettings = MutableStateFlow(loadStorageSettings())
    val storageSettings: StateFlow<StorageSettings> = _storageSettings.asStateFlow()

    private val _networkSettings = MutableStateFlow(loadNetworkSettings())
    val networkSettings: StateFlow<NetworkSettings> = _networkSettings.asStateFlow()

    private val _privacySettings = MutableStateFlow(loadPrivacySettings())
    val privacySettings: StateFlow<PrivacySettings> = _privacySettings.asStateFlow()

    private val _userProfile = MutableStateFlow(loadUserProfile())
    val userProfile: StateFlow<UserProfile?> = _userProfile.asStateFlow()

    private val _favorites = MutableStateFlow(loadFavorites())
    val favorites: StateFlow<List<VideoItem>> = _favorites.asStateFlow()

    private val _history = MutableStateFlow(loadHistory())
    val history: StateFlow<List<WatchHistoryEntry>> = _history.asStateFlow()

    // Anime4K 默认关闭，按需开启，避免默认额外 GPU 负载
    var anime4kPresetId: String
        get() = sp.getString("anime4k_preset_v2", "off") ?: "off"
        set(value) = sp.edit().putString("anime4k_preset_v2", value).apply()

    var customShaderChainJson: String
        get() = sp.getString("anime4k_custom_chain", "[]") ?: "[]"
        set(value) = sp.edit().putString("anime4k_custom_chain", value).apply()

    var downloadsJson: String
        get() = sp.getString("local_downloads", "[]") ?: "[]"
        set(value) = sp.edit().putString("local_downloads", value).apply()

    private fun loadGlassConfig(): GlassConfig {
        val tmName = sp.getString("theme_mode", ThemeMode.SYSTEM.name)
        return GlassConfig(
            themeMode = ThemeMode.entries.firstOrNull { it.name == tmName } ?: ThemeMode.SYSTEM,
            dynamicColor = sp.getBoolean("dynamic_color", true),
            customSeedColor = sp.getLong("custom_seed_color", 0xFF2B6CB0L),
            enableFluidMotion = true,
        )
    }

    fun updateGlassConfig(transform: (GlassConfig) -> GlassConfig) {
        val next = transform(_glassConfig.value).copy(enableFluidMotion = true)
        _glassConfig.value = next
        sp.edit()
            .putString("theme_mode", next.themeMode.name)
            .putBoolean("dynamic_color", next.dynamicColor)
            .putLong("custom_seed_color", next.customSeedColor)
            .apply()
    }

    private fun loadPlayerSettings(): PlayerSettings = PlayerSettings(
        hwdec = sp.getString("mpv_hwdec", "mediacodec-copy") ?: "mediacodec-copy",
        renderer = sp.getString("mpv_vo", "gpu") ?: "gpu",
        profile = sp.getString("mpv_profile", "default") ?: "default",
        framedrop = sp.getBoolean("mpv_framedrop", true),
        deband = sp.getBoolean("mpv_deband", false),
        cacheSecs = sp.getInt("mpv_cache_secs", 30),
        defaultQuality = sp.getString("default_quality", "1080P") ?: "1080P",
        longPressSpeed = sp.getFloat("long_press_speed", 2.0f),
    )

    fun updatePlayerSettings(transform: (PlayerSettings) -> PlayerSettings) {
        val next = transform(_playerSettings.value)
        _playerSettings.value = next
        sp.edit()
            .putString("mpv_hwdec", next.hwdec)
            .putString("mpv_vo", next.renderer)
            .putString("mpv_profile", next.profile)
            .putBoolean("mpv_framedrop", next.framedrop)
            .putBoolean("mpv_deband", next.deband)
            .putInt("mpv_cache_secs", next.cacheSecs)
            .putString("default_quality", next.defaultQuality)
            .putFloat("long_press_speed", next.longPressSpeed)
            .apply()
    }

    private fun loadStorageSettings(): StorageSettings = StorageSettings(
        imageCacheMb = sp.getInt("storage_img_cache_mb", 64),
        keepPageCache = sp.getBoolean("storage_keep_page_cache", true),
        downloadTreeUri = sp.getString("storage_dl_tree_uri", "") ?: "",
        downloadDirLabel = sp.getString("storage_dl_dir_label", "") ?: "",
    )

    fun updateStorageSettings(transform: (StorageSettings) -> StorageSettings) {
        val next = transform(_storageSettings.value)
        _storageSettings.value = next
        sp.edit()
            .putInt("storage_img_cache_mb", next.imageCacheMb)
            .putBoolean("storage_keep_page_cache", next.keepPageCache)
            .putString("storage_dl_tree_uri", next.downloadTreeUri)
            .putString("storage_dl_dir_label", next.downloadDirLabel)
            .apply()
    }

    private fun loadNetworkSettings(): NetworkSettings = NetworkSettings(
        baseUrl = sp.getString("net_base_url", HanimeMirrors.URLS.first())
            ?: HanimeMirrors.URLS.first(),
        useBackupCdn = sp.getBoolean("net_backup_cdn", false),
        cloudflareCookie = sp.getString("net_cf_cookie", "") ?: "",
        loginCookie = sp.getString("net_login_cookie", "") ?: "",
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
            .putString("net_login_cookie", next.loginCookie)
            .putString("net_proxy_host", next.httpProxyHost)
            .putInt("net_proxy_port", next.httpProxyPort)
            .apply()
    }

    private fun loadPrivacySettings(): PrivacySettings = PrivacySettings(
        hideUserId = sp.getBoolean("privacy_hide_uid", false),
        blurAvatar = sp.getBoolean("privacy_blur_avatar", false),
    )

    fun updatePrivacySettings(transform: (PrivacySettings) -> PrivacySettings) {
        val next = transform(_privacySettings.value)
        _privacySettings.value = next
        sp.edit()
            .putBoolean("privacy_hide_uid", next.hideUserId)
            .putBoolean("privacy_blur_avatar", next.blurAvatar)
            .apply()
    }

    private fun loadUserProfile(): UserProfile? {
        val uid = sp.getString("user_id", "") ?: ""
        val name = sp.getString("user_name", "") ?: ""
        val avatar = sp.getString("user_avatar", "") ?: ""
        return if (uid.isNotBlank() && name.isNotBlank()) UserProfile(uid, name, avatar) else null
    }

    fun updateUserProfile(profile: UserProfile?) {
        _userProfile.value = profile
        sp.edit()
            .putString("user_id", profile?.userId.orEmpty())
            .putString("user_name", profile?.username.orEmpty())
            .putString("user_avatar", profile?.avatarUrl.orEmpty())
            .apply()
    }

    fun clearLoginSession() {
        updateUserProfile(null)
        updateNetworkSettings { it.copy(loginCookie = "") }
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
