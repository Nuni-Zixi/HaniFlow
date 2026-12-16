package com.haniglass.app.data

import android.content.Context
import android.content.SharedPreferences
import com.haniglass.app.BuildConfig
import com.haniglass.app.ui.glass.GlassConfig
import com.haniglass.app.ui.glass.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

object HanimeMirrors {
    val HANIME1_URLS = listOf(
        "https://hanime1.me/",
        "https://hanimeone.me/",
        "https://hanime1.com/",
    )
    val URLS = HANIME1_URLS + listOf(
        SiteSource.JAVCHU.defaultBaseUrl,
        SiteSource.PORNBEST.defaultBaseUrl,
        SiteSource.HENTAICLUB.defaultBaseUrl,
        SiteSource.HENTAICITY.defaultBaseUrl,
    )
    const val JAVCHU_URL = "https://javchu.com/"
    const val PRIMARY_MEDIA_CDN = "vdownload.hembed.com"
    const val BACKUP_MEDIA_CDN = "1497203185.rsc.cdn77.org"
    const val USER_AGENT =
        "Mozilla/5.0 (Linux; Android 13; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/136.0.0.0 Mobile Safari/537.36"

    fun isJavchu(baseUrl: String): Boolean = baseUrl.contains("javchu", ignoreCase = true)
}

data class PrivacySettings(
    val hideUserId: Boolean = false,
    val blurAvatar: Boolean = false,
    val blurCovers: Boolean = true,
    val dismissedCoverBlurNoticeBuild: String = "",
    val coverBlurTapCount: Int = 5,
    val coverBlurLongPressSec: Int = 5,
) {
    val hideCoverBlurNotice: Boolean
        get() = dismissedCoverBlurNoticeBuild == AppPrefs.currentBuildKey
}

enum class PlayerCore(
    val id: String,
    val supportsAnime4K: Boolean,
    val supportsMpvRendering: Boolean,
    val supportsFrameInterpolation: Boolean,
    val supportsDeband: Boolean,
) {
    MPV(
        id = "mpv",
        supportsAnime4K = true,
        supportsMpvRendering = true,
        supportsFrameInterpolation = true,
        supportsDeband = true,
    ),
    EXOPLAYER(
        id = "exoplayer",
        supportsAnime4K = false,
        supportsMpvRendering = false,
        supportsFrameInterpolation = false,
        supportsDeband = false,
    ),
    SYSTEM(
        id = "system",
        supportsAnime4K = false,
        supportsMpvRendering = false,
        supportsFrameInterpolation = false,
        supportsDeband = false,
    );

    companion object {
        fun fromId(id: String?): PlayerCore =
            entries.firstOrNull { it.id == id } ?: MPV
    }
}

enum class FrameSyncMode(val id: String) {
    NATIVE("native"),
    DISPLAY_RESAMPLE("display_resample"),
    INTERPOLATE_OVERSAMPLE("interpolate_oversample"),
    INTERPOLATE_SMOOTH("interpolate_smooth");

    companion object {
        fun fromId(id: String?): FrameSyncMode =
            entries.firstOrNull { it.id == id } ?: NATIVE
    }
}

enum class VideoLayoutMode(val id: String) {
    FIT("fit"),
    CROP("crop"),
    STRETCH("stretch"),
    RATIO_16_9("16_9"),
    RATIO_4_3("4_3");

    companion object {
        fun fromId(id: String?): VideoLayoutMode =
            entries.firstOrNull { it.id == id } ?: FIT
    }
}

data class PlayerSettings(
    val playerCore: String = PlayerCore.MPV.id,
    val hwdec: String = "mediacodec-copy",
    val renderer: String = "gpu",
    val profile: String = "default",
    val framedrop: Boolean = true,
    val deband: Boolean = false,
    val frameSyncMode: String = FrameSyncMode.NATIVE.id,
    val videoLayoutMode: String = VideoLayoutMode.FIT.id,
    val cacheSecs: Int = 30,
    val defaultQuality: String = "1080P",
    val longPressSpeed: Float = 2.0f,
    val defaultSpeed: Float = 1.0f,
) {
    val coreEnum: PlayerCore get() = PlayerCore.fromId(playerCore)
    val frameSyncEnum: FrameSyncMode get() = FrameSyncMode.fromId(frameSyncMode)
    val layoutEnum: VideoLayoutMode get() = VideoLayoutMode.fromId(videoLayoutMode)
}

data class StorageSettings(
    val imageCacheMb: Int = 64,
    val keepPageCache: Boolean = true,
    val downloadTreeUri: String = "",
    val downloadDirLabel: String = "",
    val autoClearCacheHours: Int = 0,
    val lastCacheClearedAtMs: Long = 0L,
)

data class DisplaySettings(
    val preferredWidth: Int = 0,
    val preferredHeight: Int = 0,
    val preferredRefreshHz: Int = 0,
)

data class GestureSettings(
    val doubleTapCenterAction: String = "toggle_play",
    val doubleTapLeftAction: String = "seek_back_10",
    val doubleTapRightAction: String = "seek_fwd_10",
    val longPressEnabled: Boolean = true,
    val horizontalSeekEnabled: Boolean = true,
    val seekSensitivity: String = "medium",
    val leftVerticalAction: String = "brightness",
    val rightVerticalAction: String = "volume",
    val singleTapToggleHud: Boolean = true,
    val pinchZoomEnabled: Boolean = true,
)

enum class UpdateChannel(val id: String) {
    STABLE("stable"),
    CI_BETA("ci_beta");

    companion object {
        fun fromId(id: String?): UpdateChannel =
            entries.firstOrNull { it.id == id } ?: CI_BETA
    }
}

data class UpdateSettings(
    val channel: String = UpdateChannel.CI_BETA.id,
    val githubToken: String = "",
    val autoCheckUpdate: Boolean = true,
) {
    val channelEnum: UpdateChannel get() = UpdateChannel.fromId(channel)
}

enum class ProxyMode(val id: String) {
    DIRECT("direct"),
    HTTP("http"),
    SOCKS5("socks5"),
    MIHOMO("mihomo"),
    SINGBOX("singbox");

    val isKernelMode: Boolean get() = this == MIHOMO || this == SINGBOX
    val isEnabled: Boolean get() = this != DIRECT

    companion object {
        fun fromId(id: String?): ProxyMode =
            entries.firstOrNull { it.id == id } ?: DIRECT
    }
}

data class ProxyNode(
    val id: String,
    val name: String,
    val protocol: String,
    val server: String,
    val port: Int,
    val rawUri: String = "",
    val clashJson: String = "",
    val singboxJson: String = "",
    /** 节点来源："manual" 手动导入 / "subscription" 订阅拉取；刷新订阅只替换后者，不误删手动节点。 */
    val origin: String = ORIGIN_MANUAL,
) {
    companion object {
        const val ORIGIN_MANUAL = "manual"
        const val ORIGIN_SUBSCRIPTION = "subscription"
    }
}

/**
 * 单个内核（Mihomo / Sing-box）独立的节点与订阅数据。
 * 两内核各存一份，互不影响：节点列表、选中节点、订阅地址、自定义原始配置全部隔离。
 */
data class KernelProxyData(
    val nodes: List<ProxyNode> = emptyList(),
    val selectedNodeId: String = "",
    val subscriptionUrl: String = "",
    val rawCustomConfig: String = "",
) {
    val selectedNode: ProxyNode?
        get() = nodes.firstOrNull { it.id == selectedNodeId } ?: nodes.firstOrNull()
}

data class ProxySettings(
    val enabled: Boolean = false,
    val mode: String = ProxyMode.MIHOMO.id,
    val httpHost: String = "",
    val httpPort: Int = 7890,
    val httpUsername: String = "",
    val httpPassword: String = "",
    val socksHost: String = "",
    val socksPort: Int = 7891,
    val socksUsername: String = "",
    val socksPassword: String = "",
    val kernelLocalPort: Int = 17890,
    val dnsServer: String = "1.1.1.1",
    /** Mihomo 独立节点/订阅数据（与 Sing-box 完全隔离）。 */
    val mihomoData: KernelProxyData = KernelProxyData(),
    /** Sing-box 独立节点/订阅数据（与 Mihomo 完全隔离）。 */
    val singboxData: KernelProxyData = KernelProxyData(),
    val maskStatusInfo: Boolean = false,
) {
    val modeEnum: ProxyMode get() = ProxyMode.fromId(mode)
    val isProxyActive: Boolean get() = enabled && modeEnum != ProxyMode.DIRECT

    /** 指定内核的数据；非内核模式回退 Mihomo（仅供展示/草稿，不参与 HTTP/SOCKS5 运行）。 */
    fun dataFor(kernel: ProxyMode): KernelProxyData =
        if (kernel == ProxyMode.SINGBOX) singboxData else mihomoData

    /** 只改指定内核的数据，另一内核原样保留。 */
    fun withData(kernel: ProxyMode, transform: (KernelProxyData) -> KernelProxyData): ProxySettings =
        if (kernel == ProxyMode.SINGBOX) {
            copy(singboxData = transform(singboxData))
        } else {
            copy(mihomoData = transform(mihomoData))
        }

    // 以下为「当前模式对应内核」的只读视图，供运行期（启动内核/测试/线路标签）直接取用；
    // 写入必须走 withData(kernel) 指明目标内核，避免串数据。
    val activeKernelData: KernelProxyData get() = dataFor(modeEnum)
    val nodes: List<ProxyNode> get() = activeKernelData.nodes
    val selectedNodeId: String get() = activeKernelData.selectedNodeId
    val subscriptionUrl: String get() = activeKernelData.subscriptionUrl
    val rawCustomConfig: String get() = activeKernelData.rawCustomConfig
    val selectedNode: ProxyNode? get() = activeKernelData.selectedNode
}

data class NetworkSettings(
    val baseUrl: String = HanimeMirrors.HANIME1_URLS.first(),
    val hanimeMirrorUrl: String = HanimeMirrors.HANIME1_URLS.first(),
    val useBackupCdn: Boolean = false,
    val directConnectMode: String = DirectConnectMode.AUTO.id,
    val preferredCfIp: String = "",
    val cloudflareCookie: String = "",
    val loginCookie: String = "",
    val httpProxyHost: String = "",
    val httpProxyPort: Int = 0,
)

/**
 * 极轻量多站点隔离本地持久化存储：
 * 每个站点拥有独立的登录 Cookie、CF Cookie、账号资料、下载目录、Anime4K 档位、片库收藏与观看历史。
 */
class AppPrefs(context: Context) {

    private val sp: SharedPreferences =
        context.applicationContext.getSharedPreferences("haniglass_prefs", Context.MODE_PRIVATE)

    private val _activeSite = MutableStateFlow(loadActiveSite())
    val activeSite: StateFlow<SiteSource> = _activeSite.asStateFlow()

    private val _glassConfig = MutableStateFlow(loadGlassConfig())
    val glassConfig: StateFlow<GlassConfig> = _glassConfig.asStateFlow()

    private val _playerSettings = MutableStateFlow(loadPlayerSettings())
    val playerSettings: StateFlow<PlayerSettings> = _playerSettings.asStateFlow()

    private val _storageSettings = MutableStateFlow(loadStorageSettings(_activeSite.value))
    val storageSettings: StateFlow<StorageSettings> = _storageSettings.asStateFlow()

    private val _networkSettings = MutableStateFlow(loadNetworkSettings(_activeSite.value))
    val networkSettings: StateFlow<NetworkSettings> = _networkSettings.asStateFlow()

    // 播放页临时覆盖态（纯内存，不写入 SharedPreferences，退出当前播放视频即刻清除恢复全局设置）
    private val _tempNetworkOverride = MutableStateFlow<NetworkSettings?>(null)
    val tempNetworkOverride: StateFlow<NetworkSettings?> = _tempNetworkOverride.asStateFlow()
    val effectiveNetworkSettings: NetworkSettings
        get() = _tempNetworkOverride.value ?: _networkSettings.value

    private val _tempProxyOverride = MutableStateFlow<ProxySettings?>(null)
    val tempProxyOverride: StateFlow<ProxySettings?> = _tempProxyOverride.asStateFlow()
    val effectiveProxySettings: ProxySettings
        get() = _tempProxyOverride.value ?: _proxySettings.value

    fun setTempNetworkOverride(settings: NetworkSettings?) {
        _tempNetworkOverride.value = settings
    }

    fun clearTempNetworkOverride() {
        _tempNetworkOverride.value = null
    }

    fun setTempProxyOverride(settings: ProxySettings?) {
        _tempProxyOverride.value = settings
    }

    fun clearTempProxyOverride() {
        _tempProxyOverride.value = null
    }

    companion object {
        val currentBuildKey: String
            get() = "${BuildConfig.VERSION_CODE}_${BuildConfig.GIT_SHA}"
    }

    private val _privacySettings = MutableStateFlow(loadPrivacySettings())
    val privacySettings: StateFlow<PrivacySettings> = _privacySettings.asStateFlow()

    var initialPermissionsPrompted: Boolean
        get() = sp.getBoolean("initial_permissions_prompted", false)
        set(value) {
            sp.edit().putBoolean("initial_permissions_prompted", value).apply()
        }

    private val _displaySettings = MutableStateFlow(loadDisplaySettings())
    val displaySettings: StateFlow<DisplaySettings> = _displaySettings.asStateFlow()

    private val _gestureSettings = MutableStateFlow(loadGestureSettings())
    val gestureSettings: StateFlow<GestureSettings> = _gestureSettings.asStateFlow()

    private val _proxySettings = MutableStateFlow(loadProxySettings())
    val proxySettings: StateFlow<ProxySettings> = _proxySettings.asStateFlow()

    private val _updateSettings = MutableStateFlow(loadUpdateSettings())
    val updateSettings: StateFlow<UpdateSettings> = _updateSettings.asStateFlow()

    private val _userProfile = MutableStateFlow(loadUserProfile(_activeSite.value))
    val userProfile: StateFlow<UserProfile?> = _userProfile.asStateFlow()

    private val _favorites = MutableStateFlow(loadFavorites(_activeSite.value))
    val favorites: StateFlow<List<VideoItem>> = _favorites.asStateFlow()

    private val _history = MutableStateFlow(loadHistory(_activeSite.value))
    val history: StateFlow<List<WatchHistoryEntry>> = _history.asStateFlow()

    /**
     * 当前站点的 Anime4K 档位：若当前站点不支持超分（如真人 AV / 图集站），始终返回 "off"。
     */
    var anime4kPresetId: String
        get() {
            val site = _activeSite.value
            if (!site.supportsAnime4K) return "off"
            val siteKey = "site_${site.id}_anime4k_preset"
            // 无存档选择时默认 AUTO（按源分辨率选链）；用户手动选过（含关闭）则尊重存档
            return if (sp.contains(siteKey)) {
                sp.getString(siteKey, "auto") ?: "auto"
            } else if (site == SiteSource.HANIME1 && sp.contains("anime4k_preset_v2")) {
                sp.getString("anime4k_preset_v2", "auto") ?: "auto"
            } else {
                "auto"
            }
        }
        set(value) {
            val site = _activeSite.value
            if (!site.supportsAnime4K) return
            sp.edit().putString("site_${site.id}_anime4k_preset", value).apply()
        }

    var customShaderChainJson: String
        get() = sp.getString("anime4k_custom_chain", "[]") ?: "[]"
        set(value) = sp.edit().putString("anime4k_custom_chain", value).apply()

    var downloadsJson: String
        get() = sp.getString("local_downloads", "[]") ?: "[]"
        set(value) = sp.edit().putString("local_downloads", value).apply()

    private fun loadActiveSite(): SiteSource {
        val savedId = sp.getString("active_site_id", null)
        if (!savedId.isNullOrBlank()) return SiteSource.fromId(savedId)
        val legacyUrl = sp.getString("net_base_url", "") ?: ""
        return when {
            legacyUrl.contains("javchu", ignoreCase = true) -> SiteSource.JAVCHU
            legacyUrl.contains("pornbest", ignoreCase = true) -> SiteSource.PORNBEST
            legacyUrl.contains("hentaiclub", ignoreCase = true) -> SiteSource.HENTAICLUB
            legacyUrl.contains("hentaicity", ignoreCase = true) -> SiteSource.HENTAICITY
            else -> SiteSource.HANIME1
        }
    }

    /**
     * 切换站点并原子同步该站点独立的账号、Cookie、下载目录、收藏与历史记录。
     */
    fun switchSite(site: SiteSource) {
        if (_activeSite.value == site) return
        _activeSite.value = site
        sp.edit().putString("active_site_id", site.id).apply()
        _networkSettings.value = loadNetworkSettings(site)
        _storageSettings.value = loadStorageSettings(site)
        _userProfile.value = loadUserProfile(site)
        _favorites.value = loadFavorites(site)
        _history.value = loadHistory(site)
    }

    fun getSiteBaseUrl(site: SiteSource): String = when (site) {
        SiteSource.HANIME1 -> sp.getString("hanime1_mirror_url", HanimeMirrors.HANIME1_URLS.first())
            ?.takeIf { it.startsWith("http") } ?: HanimeMirrors.HANIME1_URLS.first()
        else -> site.defaultBaseUrl
    }

    fun getSiteLoginCookie(site: SiteSource): String {
        val key = "site_${site.id}_login_cookie"
        return if (sp.contains(key)) {
            sp.getString(key, "") ?: ""
        } else if (site == SiteSource.HANIME1) {
            sp.getString("net_login_cookie", "") ?: ""
        } else {
            ""
        }
    }

    fun setSiteLoginCookie(site: SiteSource, cookie: String) {
        sp.edit().putString("site_${site.id}_login_cookie", cookie).apply()
        if (_activeSite.value == site) {
            _networkSettings.value = _networkSettings.value.copy(loginCookie = cookie)
        }
    }

    fun getSiteCfCookie(site: SiteSource): String {
        val key = "site_${site.id}_cf_cookie"
        return if (sp.contains(key)) {
            sp.getString(key, "") ?: ""
        } else if (site == SiteSource.HANIME1) {
            sp.getString("net_cf_cookie", "") ?: ""
        } else {
            ""
        }
    }

    fun setSiteCfCookie(site: SiteSource, cookie: String) {
        sp.edit().putString("site_${site.id}_cf_cookie", cookie).apply()
        if (_activeSite.value == site) {
            _networkSettings.value = _networkSettings.value.copy(cloudflareCookie = cookie)
        }
    }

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
        playerCore = sp.getString("player_core", PlayerCore.MPV.id) ?: PlayerCore.MPV.id,
        hwdec = sp.getString("mpv_hwdec", "mediacodec-copy") ?: "mediacodec-copy",
        renderer = sp.getString("mpv_vo", "gpu") ?: "gpu",
        profile = sp.getString("mpv_profile", "default") ?: "default",
        framedrop = sp.getBoolean("mpv_framedrop", true),
        deband = sp.getBoolean("mpv_deband", false),
        frameSyncMode = sp.getString("mpv_frame_sync", FrameSyncMode.NATIVE.id) ?: FrameSyncMode.NATIVE.id,
        videoLayoutMode = sp.getString("video_layout_mode", VideoLayoutMode.FIT.id) ?: VideoLayoutMode.FIT.id,
        cacheSecs = sp.getInt("mpv_cache_secs", 30),
        defaultQuality = sp.getString("default_quality", "1080P") ?: "1080P",
        longPressSpeed = sp.getFloat("long_press_speed", 2.0f),
        defaultSpeed = sp.getFloat("default_speed", 1.0f),
    )

    fun updatePlayerSettings(transform: (PlayerSettings) -> PlayerSettings) {
        val next = transform(_playerSettings.value)
        _playerSettings.value = next
        sp.edit()
            .putString("player_core", next.playerCore)
            .putString("mpv_hwdec", next.hwdec)
            .putString("mpv_vo", next.renderer)
            .putString("mpv_profile", next.profile)
            .putBoolean("mpv_framedrop", next.framedrop)
            .putBoolean("mpv_deband", next.deband)
            .putString("mpv_frame_sync", next.frameSyncMode)
            .putString("video_layout_mode", next.videoLayoutMode)
            .putInt("mpv_cache_secs", next.cacheSecs)
            .putString("default_quality", next.defaultQuality)
            .putFloat("long_press_speed", next.longPressSpeed)
            .putFloat("default_speed", next.defaultSpeed)
            .apply()
    }

    private fun loadStorageSettings(site: SiteSource): StorageSettings {
        val treeKey = "site_${site.id}_dl_tree_uri"
        val labelKey = "site_${site.id}_dl_dir_label"
        val tree = if (sp.contains(treeKey)) {
            sp.getString(treeKey, "") ?: ""
        } else if (site == SiteSource.HANIME1) {
            sp.getString("storage_dl_tree_uri", "") ?: ""
        } else {
            ""
        }
        val label = if (sp.contains(labelKey)) {
            sp.getString(labelKey, "") ?: ""
        } else if (site == SiteSource.HANIME1) {
            sp.getString("storage_dl_dir_label", "") ?: ""
        } else {
            ""
        }
        return StorageSettings(
            imageCacheMb = sp.getInt("storage_img_cache_mb", 64),
            keepPageCache = sp.getBoolean("storage_keep_page_cache", true),
            downloadTreeUri = tree,
            downloadDirLabel = label,
            autoClearCacheHours = sp.getInt("storage_auto_clear_hours", 0),
            lastCacheClearedAtMs = sp.getLong("storage_last_clear_ms", 0L),
        )
    }

    fun updateStorageSettings(transform: (StorageSettings) -> StorageSettings) {
        val site = _activeSite.value
        val next = transform(_storageSettings.value)
        _storageSettings.value = next
        sp.edit()
            .putInt("storage_img_cache_mb", next.imageCacheMb)
            .putBoolean("storage_keep_page_cache", next.keepPageCache)
            .putString("site_${site.id}_dl_tree_uri", next.downloadTreeUri)
            .putString("site_${site.id}_dl_dir_label", next.downloadDirLabel)
            .putInt("storage_auto_clear_hours", next.autoClearCacheHours)
            .putLong("storage_last_clear_ms", next.lastCacheClearedAtMs)
            .apply()
    }

    private fun loadDisplaySettings(): DisplaySettings = DisplaySettings(
        preferredWidth = sp.getInt("display_pref_w", 0),
        preferredHeight = sp.getInt("display_pref_h", 0),
        preferredRefreshHz = sp.getInt("display_pref_hz", 0),
    )

    fun updateDisplaySettings(transform: (DisplaySettings) -> DisplaySettings) {
        val next = transform(_displaySettings.value)
        _displaySettings.value = next
        sp.edit()
            .putInt("display_pref_w", next.preferredWidth)
            .putInt("display_pref_h", next.preferredHeight)
            .putInt("display_pref_hz", next.preferredRefreshHz)
            .apply()
    }

    private fun loadGestureSettings(): GestureSettings = GestureSettings(
        doubleTapCenterAction = sp.getString("gesture_dt_center", "toggle_play") ?: "toggle_play",
        doubleTapLeftAction = sp.getString("gesture_dt_left", "seek_back_10") ?: "seek_back_10",
        doubleTapRightAction = sp.getString("gesture_dt_right", "seek_fwd_10") ?: "seek_fwd_10",
        longPressEnabled = sp.getBoolean("gesture_long_press_en", true),
        horizontalSeekEnabled = sp.getBoolean("gesture_h_seek_en", true),
        seekSensitivity = sp.getString("gesture_seek_sens", "medium") ?: "medium",
        leftVerticalAction = sp.getString("gesture_left_v", "brightness") ?: "brightness",
        rightVerticalAction = sp.getString("gesture_right_v", "volume") ?: "volume",
        singleTapToggleHud = sp.getBoolean("gesture_single_tap_hud", true),
        pinchZoomEnabled = sp.getBoolean("gesture_pinch_zoom", true),
    )

    fun updateGestureSettings(transform: (GestureSettings) -> GestureSettings) {
        val next = transform(_gestureSettings.value)
        _gestureSettings.value = next
        sp.edit()
            .putString("gesture_dt_center", next.doubleTapCenterAction)
            .putString("gesture_dt_left", next.doubleTapLeftAction)
            .putString("gesture_dt_right", next.doubleTapRightAction)
            .putBoolean("gesture_long_press_en", next.longPressEnabled)
            .putBoolean("gesture_h_seek_en", next.horizontalSeekEnabled)
            .putString("gesture_seek_sens", next.seekSensitivity)
            .putString("gesture_left_v", next.leftVerticalAction)
            .putString("gesture_right_v", next.rightVerticalAction)
            .putBoolean("gesture_single_tap_hud", next.singleTapToggleHud)
            .putBoolean("gesture_pinch_zoom", next.pinchZoomEnabled)
            .apply()
    }

    private fun loadUpdateSettings(): UpdateSettings = UpdateSettings(
        channel = sp.getString("update_channel", UpdateChannel.CI_BETA.id) ?: UpdateChannel.CI_BETA.id,
        githubToken = sp.getString("update_github_token", "") ?: "",
        autoCheckUpdate = sp.getBoolean("update_auto_check", true),
    )

    fun updateUpdateSettings(transform: (UpdateSettings) -> UpdateSettings) {
        val next = transform(_updateSettings.value)
        _updateSettings.value = next
        sp.edit()
            .putString("update_channel", next.channel)
            .putString("update_github_token", next.githubToken)
            .putBoolean("update_auto_check", next.autoCheckUpdate)
            .apply()
    }

    private fun parseProxyNodesJson(nodesRaw: String): List<ProxyNode> = runCatching {
        val arr = JSONArray(nodesRaw)
        buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id")
                val server = o.optString("server")
                if (id.isBlank() || server.isBlank()) continue
                add(
                    ProxyNode(
                        id = id,
                        name = o.optString("name", server),
                        protocol = o.optString("protocol", "vless"),
                        server = server,
                        port = o.optInt("port", 443),
                        rawUri = o.optString("rawUri", ""),
                        clashJson = o.optString("clashJson", ""),
                        singboxJson = o.optString("singboxJson", ""),
                        origin = o.optString("origin", ProxyNode.ORIGIN_MANUAL)
                            .takeIf { it == ProxyNode.ORIGIN_SUBSCRIPTION }
                            ?: ProxyNode.ORIGIN_MANUAL,
                    ),
                )
            }
        }
    }.getOrDefault(emptyList())

    private fun proxyNodesToJson(nodes: List<ProxyNode>): String {
        val arr = JSONArray()
        nodes.take(150).forEach { n ->
            arr.put(
                JSONObject().apply {
                    put("id", n.id)
                    put("name", n.name)
                    put("protocol", n.protocol)
                    put("server", n.server)
                    put("port", n.port)
                    put("rawUri", n.rawUri)
                    put("origin", n.origin)
                    if (n.clashJson.isNotBlank()) put("clashJson", n.clashJson)
                    if (n.singboxJson.isNotBlank()) put("singboxJson", n.singboxJson)
                },
            )
        }
        return arr.toString()
    }

    /**
     * 读取单个内核的独立数据。首次升级（尚无分内核键且未迁移）时，
     * 把旧版共享数据（proxy_nodes_json 等）整份复制进两个内核各一份，
     * 保证无论用户切到哪个内核都不丢节点/订阅/选中/自定义配置；
     * 之后两份数据独立演进。迁移只跑一次（proxy_split_migrated_v1 标记），
     * 旧键保留不删，作为回退备份。
     */
    private fun loadKernelProxyData(kernel: ProxyMode): KernelProxyData {
        val prefix = if (kernel == ProxyMode.SINGBOX) "proxy_singbox" else "proxy_mihomo"
        if (sp.contains("${prefix}_nodes_json")) {
            return KernelProxyData(
                nodes = parseProxyNodesJson(sp.getString("${prefix}_nodes_json", "[]") ?: "[]"),
                selectedNodeId = sp.getString("${prefix}_selected_node", "") ?: "",
                subscriptionUrl = sp.getString("${prefix}_sub_url", "") ?: "",
                rawCustomConfig = sp.getString("${prefix}_raw_config", "") ?: "",
            )
        }
        if (sp.getBoolean("proxy_split_migrated_v1", false)) {
            return KernelProxyData()
        }
        // 旧版共享数据整份复制（两内核各一份）；无旧数据时为空。
        return KernelProxyData(
            nodes = parseProxyNodesJson(sp.getString("proxy_nodes_json", "[]") ?: "[]"),
            selectedNodeId = sp.getString("proxy_selected_node", "") ?: "",
            subscriptionUrl = sp.getString("proxy_sub_url", "") ?: "",
            rawCustomConfig = sp.getString("proxy_raw_config", "") ?: "",
        )
    }

    private fun loadProxySettings(): ProxySettings {
        val legacyHost = sp.getString("net_proxy_host", "") ?: ""
        val legacyPort = sp.getInt("net_proxy_port", 0)
        val savedMode = sp.getString("proxy_mode", null)
        val rawMode = when {
            !savedMode.isNullOrBlank() -> savedMode
            legacyHost.isNotBlank() && legacyPort in 1..65535 -> ProxyMode.HTTP.id
            else -> ProxyMode.MIHOMO.id
        }
        val enabled = if (sp.contains("proxy_enabled")) {
            sp.getBoolean("proxy_enabled", false)
        } else {
            rawMode != ProxyMode.DIRECT.id && (
                (rawMode == ProxyMode.HTTP.id && legacyHost.isNotBlank()) ||
                    rawMode != ProxyMode.HTTP.id
                )
        }
        val normalizedMode = if (rawMode == ProxyMode.DIRECT.id) ProxyMode.MIHOMO.id else rawMode
        return ProxySettings(
            enabled = enabled,
            mode = normalizedMode,
            httpHost = sp.getString("proxy_http_host", legacyHost) ?: legacyHost,
            httpPort = sp.getInt("proxy_http_port", if (legacyPort in 1..65535) legacyPort else 7890),
            httpUsername = sp.getString("proxy_http_user", "") ?: "",
            httpPassword = sp.getString("proxy_http_pass", "") ?: "",
            socksHost = sp.getString("proxy_socks_host", "") ?: "",
            socksPort = sp.getInt("proxy_socks_port", 7891),
            socksUsername = sp.getString("proxy_socks_user", "") ?: "",
            socksPassword = sp.getString("proxy_socks_pass", "") ?: "",
            kernelLocalPort = sp.getInt("proxy_kernel_port", 17890).coerceIn(1024, 65000),
            dnsServer = sp.getString("proxy_dns", "1.1.1.1") ?: "1.1.1.1",
            mihomoData = loadKernelProxyData(ProxyMode.MIHOMO),
            singboxData = loadKernelProxyData(ProxyMode.SINGBOX),
            maskStatusInfo = sp.getBoolean("proxy_mask_status", false),
        )
    }

    fun updateProxySettings(transform: (ProxySettings) -> ProxySettings) {
        val next = transform(_proxySettings.value)
        _proxySettings.value = next
        sp.edit()
            .putBoolean("proxy_enabled", next.enabled)
            .putString("proxy_mode", next.mode)
            .putString("proxy_http_host", next.httpHost)
            .putInt("proxy_http_port", next.httpPort)
            .putString("proxy_http_user", next.httpUsername)
            .putString("proxy_http_pass", next.httpPassword)
            .putString("proxy_socks_host", next.socksHost)
            .putInt("proxy_socks_port", next.socksPort)
            .putString("proxy_socks_user", next.socksUsername)
            .putString("proxy_socks_pass", next.socksPassword)
            .putInt("proxy_kernel_port", next.kernelLocalPort)
            .putString("proxy_dns", next.dnsServer)
            // 两内核独立持久化；写入即视为迁移完成，旧共享键保留作备份不再读取。
            .putString("proxy_mihomo_nodes_json", proxyNodesToJson(next.mihomoData.nodes))
            .putString("proxy_mihomo_selected_node", next.mihomoData.selectedNodeId)
            .putString("proxy_mihomo_sub_url", next.mihomoData.subscriptionUrl)
            .putString("proxy_mihomo_raw_config", next.mihomoData.rawCustomConfig)
            .putString("proxy_singbox_nodes_json", proxyNodesToJson(next.singboxData.nodes))
            .putString("proxy_singbox_selected_node", next.singboxData.selectedNodeId)
            .putString("proxy_singbox_sub_url", next.singboxData.subscriptionUrl)
            .putString("proxy_singbox_raw_config", next.singboxData.rawCustomConfig)
            .putBoolean("proxy_split_migrated_v1", true)
            .putBoolean("proxy_mask_status", next.maskStatusInfo)
            .apply()
    }

    private fun loadNetworkSettings(site: SiteSource): NetworkSettings {
        val mirror = sp.getString("hanime1_mirror_url", HanimeMirrors.HANIME1_URLS.first())
            ?: HanimeMirrors.HANIME1_URLS.first()
        return NetworkSettings(
            baseUrl = getSiteBaseUrl(site),
            hanimeMirrorUrl = mirror,
            useBackupCdn = sp.getBoolean("net_backup_cdn", false),
            directConnectMode = sp.getString("net_direct_mode", DirectConnectMode.AUTO.id)
                ?: DirectConnectMode.AUTO.id,
            preferredCfIp = sp.getString("net_preferred_cf_ip", "") ?: "",
            cloudflareCookie = getSiteCfCookie(site),
            loginCookie = getSiteLoginCookie(site),
            httpProxyHost = sp.getString("net_proxy_host", "") ?: "",
            httpProxyPort = sp.getInt("net_proxy_port", 0),
        )
    }

    fun updateNetworkSettings(transform: (NetworkSettings) -> NetworkSettings) {
        val site = _activeSite.value
        val next = transform(_networkSettings.value)
        _networkSettings.value = next
        val ed = sp.edit()
            .putBoolean("net_backup_cdn", next.useBackupCdn)
            .putString("net_direct_mode", next.directConnectMode)
            .putString("net_preferred_cf_ip", next.preferredCfIp)
            .putString("site_${site.id}_cf_cookie", next.cloudflareCookie)
            .putString("site_${site.id}_login_cookie", next.loginCookie)
            .putString("net_proxy_host", next.httpProxyHost)
            .putInt("net_proxy_port", next.httpProxyPort)
        if (site == SiteSource.HANIME1) {
            ed.putString("hanime1_mirror_url", next.baseUrl)
        }
        // 使用 commit() 同步落盘：防止紧随其后的「应用并重启」立即退出进程导致修改丢失、切换回旧选项
        ed.commit()
    }

    private fun loadPrivacySettings(): PrivacySettings = PrivacySettings(
        hideUserId = sp.getBoolean("privacy_hide_uid", false),
        blurAvatar = sp.getBoolean("privacy_blur_avatar", false),
        blurCovers = sp.getBoolean("privacy_blur_covers", true),
        dismissedCoverBlurNoticeBuild = sp.getString("privacy_cover_blur_notice_build", "") ?: "",
        coverBlurTapCount = sp.getInt("privacy_cover_blur_taps", 5).coerceIn(2, 20),
        coverBlurLongPressSec = sp.getInt("privacy_cover_blur_hold_sec", 5).coerceIn(1, 15),
    )

    fun updatePrivacySettings(transform: (PrivacySettings) -> PrivacySettings) {
        val raw = transform(_privacySettings.value)
        val next = raw.copy(
            coverBlurTapCount = raw.coverBlurTapCount.coerceIn(2, 20),
            coverBlurLongPressSec = raw.coverBlurLongPressSec.coerceIn(1, 15),
        )
        _privacySettings.value = next
        sp.edit()
            .putBoolean("privacy_hide_uid", next.hideUserId)
            .putBoolean("privacy_blur_avatar", next.blurAvatar)
            .putBoolean("privacy_blur_covers", next.blurCovers)
            .putString("privacy_cover_blur_notice_build", next.dismissedCoverBlurNoticeBuild)
            .putInt("privacy_cover_blur_taps", next.coverBlurTapCount)
            .putInt("privacy_cover_blur_hold_sec", next.coverBlurLongPressSec)
            .apply()
    }

    private fun loadUserProfile(site: SiteSource): UserProfile? {
        if (!site.supportsLogin) return null
        val uidKey = "site_${site.id}_user_id"
        val uid = if (sp.contains(uidKey)) {
            sp.getString(uidKey, "") ?: ""
        } else if (site == SiteSource.HANIME1) {
            sp.getString("user_id", "") ?: ""
        } else {
            ""
        }
        val name = if (sp.contains("site_${site.id}_user_name")) {
            sp.getString("site_${site.id}_user_name", "") ?: ""
        } else if (site == SiteSource.HANIME1) {
            sp.getString("user_name", "") ?: ""
        } else {
            ""
        }
        val avatar = if (sp.contains("site_${site.id}_user_avatar")) {
            sp.getString("site_${site.id}_user_avatar", "") ?: ""
        } else if (site == SiteSource.HANIME1) {
            sp.getString("user_avatar", "") ?: ""
        } else {
            ""
        }
        return if (uid.isNotBlank() && name.isNotBlank()) UserProfile(uid, name, avatar) else null
    }

    fun updateUserProfile(profile: UserProfile?, site: SiteSource = _activeSite.value) {
        if (!site.supportsLogin) return
        sp.edit()
            .putString("site_${site.id}_user_id", profile?.userId.orEmpty())
            .putString("site_${site.id}_user_name", profile?.username.orEmpty())
            .putString("site_${site.id}_user_avatar", profile?.avatarUrl.orEmpty())
            .apply()
        if (_activeSite.value == site) {
            _userProfile.value = profile
        }
    }

    fun clearLoginSession(site: SiteSource = _activeSite.value) {
        updateUserProfile(null, site)
        setSiteLoginCookie(site, "")
    }

    fun toggleFavorite(item: VideoItem): Boolean {
        val site = _activeSite.value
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
        saveFavorites(site, current)
        return added
    }

    private fun loadFavorites(site: SiteSource): List<VideoItem> {
        val key = "site_${site.id}_favorites"
        val raw = if (sp.contains(key)) {
            sp.getString(key, "[]") ?: "[]"
        } else if (site == SiteSource.HANIME1) {
            sp.getString("local_favorites", "[]") ?: "[]"
        } else {
            "[]"
        }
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

    private fun saveFavorites(site: SiteSource, list: List<VideoItem>) {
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
        sp.edit().putString("site_${site.id}_favorites", arr.toString()).apply()
    }

    fun recordHistory(
        videoCode: String,
        title: String,
        coverUrl: String,
        artist: String,
        positionMs: Long,
        durationMs: Long,
    ) {
        val site = _activeSite.value
        val current = _history.value.toMutableList()
        val previous = current.firstOrNull { it.videoCode == videoCode }
        // 刚打开就退出（<2s）不要覆盖已有续播点；接近片尾则下次从头播
        val effectivePositionMs = when {
            durationMs > 0L && positionMs > durationMs - 10_000L -> 0L
            positionMs < 2_000L -> previous?.positionMs ?: 0L
            else -> positionMs
        }
        val effectiveDurationMs = if (durationMs > 0L) durationMs else previous?.durationMs ?: 0L
        current.removeAll { it.videoCode == videoCode }
        current.add(
            0,
            WatchHistoryEntry(
                videoCode = videoCode,
                title = title,
                coverUrl = coverUrl,
                artist = artist,
                positionMs = effectivePositionMs,
                durationMs = effectiveDurationMs,
                watchedAt = System.currentTimeMillis(),
            ),
        )
        val trimmed = current.take(100)
        _history.value = trimmed
        saveHistory(site, trimmed)
    }

    fun clearHistory() {
        val site = _activeSite.value
        _history.value = emptyList()
        sp.edit().putString("site_${site.id}_history", "[]").apply()
    }

    fun getLastPositionMs(videoCode: String): Long =
        _history.value.firstOrNull { it.videoCode == videoCode }?.positionMs ?: 0L

    private fun loadHistory(site: SiteSource): List<WatchHistoryEntry> {
        val key = "site_${site.id}_history"
        val raw = if (sp.contains(key)) {
            sp.getString(key, "[]") ?: "[]"
        } else if (site == SiteSource.HANIME1) {
            sp.getString("local_history", "[]") ?: "[]"
        } else {
            "[]"
        }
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

    private fun saveHistory(site: SiteSource, list: List<WatchHistoryEntry>) {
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
        sp.edit().putString("site_${site.id}_history", arr.toString()).apply()
    }
}
