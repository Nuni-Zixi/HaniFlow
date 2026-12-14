package com.haniglass.app.player

import android.content.Context
import android.graphics.SurfaceTexture
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.util.Log
import android.view.Surface
import androidx.compose.runtime.Immutable
import androidx.core.net.toUri
import com.haniglass.app.data.AppPrefs
import com.haniglass.app.data.HanimeMirrors
import `is`.xyz.mpv.MPVLib
import `is`.xyz.mpv.MPVNode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

@Immutable
data class PlayerState(
    val isPreparing: Boolean = false,
    val isBuffering: Boolean = false,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val bufferedPercent: Int = 0,
    val speed: Float = 1.0f,
    val videoWidth: Int = 0,
    val videoHeight: Int = 0,
    val fps: Double = 0.0,
    val activeHwdec: String = "",
    val activeShaderCount: Int = 0,
    val error: String? = null,
)

/**
 * 基于精简 libmpv 的多硬解硬件播放引擎：
 * - 支持多种硬解/渲染方式（auto-copy / mediacodec-copy / mediacodec / vulkan-copy / vulkan / SW + gpu / gpu-next）；
 * - 真正生效的 Anime4K GLSL 实时热注入：启用超分时自动保证 copy 模式硬解以让 GLSL 管线处理每一帧；
 * - 支持网络流（带 Referer/Cookie）及本地离线文件（content:// / file:// 转 fd://）。
 */
class MpvPlayerEngine(
    private val context: Context,
    private val prefs: AppPrefs,
    private val pluginManager: Anime4KPluginManager,
) {
    companion object {
        private const val TAG = "MpvPlayerEngine"
        private val mpvInitialized = AtomicBoolean(false)
        private val generationCounter = AtomicLong(0L)
        private val controlExecutor = Executors.newSingleThreadExecutor { r ->
            Thread(r, "haniflow-mpv").apply { priority = Thread.NORM_PRIORITY + 1 }
        }

        fun initGlobalMpv(appContext: Context) {
            if (mpvInitialized.compareAndSet(false, true)) {
                runCatching {
                    MPVLib.create(appContext.applicationContext)
                    MPVLib.init()
                }.onFailure {
                    Log.e(TAG, "MPVLib init failed", it)
                    mpvInitialized.set(false)
                }
            }
        }
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private val _state = MutableStateFlow(PlayerState())
    val state: StateFlow<PlayerState> = _state.asStateFlow()

    @Volatile
    private var myGeneration = 0L

    @Volatile
    private var currentSurface: Surface? = null

    @Volatile
    private var pendingSource: String? = null

    @Volatile
    private var pendingStartPosMs: Long = 0L

    @Volatile
    private var lastSurfaceSize: String? = null

    @Volatile
    private var mpvTimePosSec = 0.0

    @Volatile
    private var mpvDurationSec = 0.0

    @Volatile
    private var mpvCacheSec = 0.0

    @Volatile
    private var corePaused = false

    @Volatile
    private var fileActive = false

    @Volatile
    private var pendingLoad = false

    @Volatile
    private var openPfd: ParcelFileDescriptor? = null

    private val observer = object : MPVLib.EventObserver {
        override fun eventProperty(property: String) = Unit

        override fun eventProperty(property: String, value: Long) {
            when (property) {
                "video-params/w" -> updateState { it.copy(videoWidth = value.toInt()) }
                "video-params/h" -> updateState { it.copy(videoHeight = value.toInt()) }
            }
        }

        override fun eventProperty(property: String, value: Boolean) {
            when (property) {
                "pause" -> {
                    corePaused = value
                    updateState { it.copy(isPlaying = !value && fileActive) }
                }
                "paused-for-cache" -> {
                    updateState { it.copy(isBuffering = value) }
                }
            }
        }

        override fun eventProperty(property: String, value: String) {
            when (property) {
                "hwdec-current" -> updateState { it.copy(activeHwdec = value) }
            }
        }

        override fun eventProperty(property: String, value: MPVNode) = Unit

        override fun eventProperty(property: String, value: Double) {
            when (property) {
                "time-pos" -> {
                    mpvTimePosSec = value
                    updateState { it.copy(positionMs = (value * 1000.0).toLong().coerceAtLeast(0L)) }
                }
                "duration" -> {
                    mpvDurationSec = value
                    updateState { it.copy(durationMs = (value * 1000.0).toLong().coerceAtLeast(0L)) }
                }
                "demuxer-cache-duration" -> {
                    mpvCacheSec = value
                    if (mpvDurationSec > 0.0) {
                        val pct = (((mpvTimePosSec + mpvCacheSec) / mpvDurationSec) * 100.0)
                            .toInt().coerceIn(0, 100)
                        updateState { it.copy(bufferedPercent = pct) }
                    }
                }
                "estimated-vf-fps" -> {
                    updateState { it.copy(fps = value) }
                }
            }
        }

        override fun event(eventId: Int) {
            mainHandler.post {
                if (myGeneration != generationCounter.get()) return@post
                when (eventId) {
                    MPVLib.mpvEventId.MPV_EVENT_START_FILE -> {
                        pendingLoad = true
                        fileActive = false
                        mpvTimePosSec = 0.0
                        mpvDurationSec = 0.0
                        updateState {
                            it.copy(isPreparing = true, isBuffering = true, error = null)
                        }
                    }
                    MPVLib.mpvEventId.MPV_EVENT_FILE_LOADED -> {
                        pendingLoad = false
                        fileActive = true
                        updateState {
                            it.copy(
                                isPreparing = false,
                                isBuffering = false,
                                isPlaying = !corePaused,
                                error = null,
                            )
                        }
                        injectCurrentAnime4KShaders()
                    }
                    MPVLib.mpvEventId.MPV_EVENT_PLAYBACK_RESTART -> {
                        updateState {
                            it.copy(
                                isPreparing = false,
                                isBuffering = false,
                                isPlaying = !corePaused && fileActive,
                            )
                        }
                    }
                    MPVLib.mpvEventId.MPV_EVENT_END_FILE -> {
                        if (pendingLoad) {
                            pendingLoad = false
                            updateState {
                                it.copy(
                                    isPreparing = false,
                                    isBuffering = false,
                                    isPlaying = false,
                                    error = "Stream failed. Try switching quality or mirror.",
                                )
                            }
                        } else if (fileActive) {
                            fileActive = false
                            updateState { it.copy(isPlaying = false, isBuffering = false) }
                        }
                    }
                }
            }
        }
    }

    fun prepare(url: String, headers: Map<String, String>, startPositionMs: Long = 0L) {
        initGlobalMpv(context)
        if (!mpvInitialized.get()) {
            updateState { it.copy(error = "MPV core failed to initialize") }
            return
        }

        val resolvedSource = resolvePlayableUri(url) ?: run {
            updateState { it.copy(error = "Unable to open media source") }
            return
        }

        val gen = generationCounter.incrementAndGet()
        myGeneration = gen
        pendingSource = resolvedSource
        pendingStartPosMs = startPositionMs
        lastSurfaceSize = null

        updateState {
            it.copy(isPreparing = true, isBuffering = true, error = null)
        }

        controlExecutor.execute {
            if (gen != generationCounter.get()) return@execute
            configureMpvOptions(headers)
            MPVLib.removeObserver(observer)
            MPVLib.addObserver(observer)
            observeCoreProperties()

            val surface = currentSurface
            if (surface != null) {
                MPVLib.attachSurface(surface)
                issueLoadFile(resolvedSource, startPositionMs)
                pendingSource = null
            }
        }
    }

    private fun resolvePlayableUri(raw: String): String? {
        closeOpenPfd()
        val uri: Uri = raw.toUri()
        return when (uri.scheme?.lowercase()) {
            "http", "https" -> raw
            "file" -> uri.path ?: raw
            "content" -> runCatching {
                val pfd = context.contentResolver.openFileDescriptor(uri, "r") ?: return null
                openPfd = pfd
                "fd://${pfd.fd}"
            }.getOrNull()
            else -> raw
        }
    }

    private fun closeOpenPfd() {
        runCatching { openPfd?.close() }
        openPfd = null
    }

    private fun resolveEffectiveHwdec(requestedHwdec: String, vo: String, shadersActive: Boolean): String {
        // OpenGL ES (vo=gpu) 不支持 vulkan 硬解后端，强制映射为对应的 mediacodec 避免 libmpv 原生崩溃
        var hw = if (vo == "gpu") {
            when (requestedHwdec) {
                "vulkan" -> "mediacodec"
                "vulkan-copy" -> "mediacodec-copy"
                else -> requestedHwdec
            }
        } else {
            requestedHwdec
        }
        if (!shadersActive) return hw
        // Zero-copy 直出硬解无法经过 GLSL 着色器钩子，开启超分时自动升级为 copy 硬解模式
        return when (hw) {
            "mediacodec" -> "mediacodec-copy"
            "vulkan" -> "vulkan-copy"
            "auto" -> "auto-copy"
            else -> hw
        }
    }

    private fun safeOption(key: String, value: String) {
        runCatching { MPVLib.setOptionString(key, value) }
            .onFailure { Log.w(TAG, "setOptionString($key=$value) failed: ${it.message}") }
    }

    private fun safePropString(key: String, value: String) {
        runCatching { MPVLib.setPropertyString(key, value) }
            .onFailure { Log.w(TAG, "setPropertyString($key=$value) failed: ${it.message}") }
    }

    private fun safeCommand(args: Array<String>) {
        runCatching { MPVLib.command(args) }
            .onFailure { Log.w(TAG, "command(${args.joinToString()}) failed: ${it.message}") }
    }

    private fun configureMpvOptions(headers: Map<String, String>) {
        val ps = prefs.playerSettings.value
        val net = prefs.networkSettings.value
        val site = prefs.activeSite.value
        val shaderPaths = if (site.supportsAnime4K) pluginManager.resolveActiveShaderPaths() else ""
        val shadersActive = shaderPaths.isNotBlank()
        val effectiveVo = ps.renderer.ifBlank { "gpu" }
        val effectiveHwdec = resolveEffectiveHwdec(ps.hwdec, effectiveVo, shadersActive)

        safeOption("vo", effectiveVo)
        safePropString("vo", effectiveVo)
        val effectiveProfile = if (shadersActive && ps.profile == "fast") "default" else ps.profile
        safeOption("profile", effectiveProfile)
        safeOption("hwdec", effectiveHwdec)
        safePropString("hwdec", effectiveHwdec)
        safeOption("force-window", "yes")
        safeOption("ytdl", "no")
        safeOption("hls-bitrate", "max")
        safeOption("demuxer-lavf-o", "reconnect=1,reconnect_streamed=1,reconnect_delay_max=5")
        safeOption("cache", "yes")
        safeOption("cache-secs", ps.cacheSecs.coerceIn(10, 120).toString())
        safeOption("cache-pause", "yes")
        safeOption("framedrop", if (ps.framedrop) "vo" else "no")
        safeOption("deband", if (ps.deband) "yes" else "no")
        safeOption(
            "vd-lavc-threads",
            Runtime.getRuntime().availableProcessors().coerceAtMost(8).toString(),
        )
        safeOption("network-timeout", "25")
        safeOption("user-agent", HanimeMirrors.USER_AGENT)
        safeOption("glsl-shaders", shaderPaths)

        // 第三方 HLS CDN（如 JavChu / PornBest）常含中间证书或自签证书，关闭严格 TLS 校避免拉流闪退/失败
        if (site == com.haniglass.app.data.SiteSource.HANIME1 && pluginManager.certFile.exists()) {
            safeOption("tls-ca-file", pluginManager.certFile.absolutePath)
            safeOption("tls-verify", "yes")
        } else {
            safeOption("tls-verify", "no")
        }

        val headerFields = headers.entries
            .filterNot { it.key.equals("User-Agent", ignoreCase = true) }
            .joinToString(",") { "${it.key}: ${it.value}" }
        if (headerFields.isNotBlank()) {
            safeOption("http-header-fields", headerFields)
        }

        if (net.httpProxyHost.isNotBlank() && net.httpProxyPort in 1..65535) {
            safeOption("http-proxy", "http://${net.httpProxyHost}:${net.httpProxyPort}")
        } else {
            safeOption("http-proxy", "")
        }

        val count = if (shadersActive) shaderPaths.split(":").count { it.isNotBlank() } else 0
        updateState { it.copy(activeShaderCount = count) }
    }

    private fun observeCoreProperties() {
        MPVLib.observeProperty("time-pos", MPVLib.mpvFormat.MPV_FORMAT_DOUBLE)
        MPVLib.observeProperty("duration", MPVLib.mpvFormat.MPV_FORMAT_DOUBLE)
        MPVLib.observeProperty("pause", MPVLib.mpvFormat.MPV_FORMAT_FLAG)
        MPVLib.observeProperty("paused-for-cache", MPVLib.mpvFormat.MPV_FORMAT_FLAG)
        MPVLib.observeProperty("demuxer-cache-duration", MPVLib.mpvFormat.MPV_FORMAT_DOUBLE)
        MPVLib.observeProperty("video-params/w", MPVLib.mpvFormat.MPV_FORMAT_INT64)
        MPVLib.observeProperty("video-params/h", MPVLib.mpvFormat.MPV_FORMAT_INT64)
        MPVLib.observeProperty("estimated-vf-fps", MPVLib.mpvFormat.MPV_FORMAT_DOUBLE)
        MPVLib.observeProperty("hwdec-current", MPVLib.mpvFormat.MPV_FORMAT_STRING)
    }

    private fun issueLoadFile(source: String, startPositionMs: Long) {
        runCatching {
            MPVLib.setPropertyBoolean("pause", false)
            if (startPositionMs > 1500L) {
                safeOption("start", (startPositionMs / 1000.0).toString())
            } else {
                safeOption("start", "none")
            }
            MPVLib.setPropertyDouble("speed", _state.value.speed.toDouble())
            safeCommand(arrayOf("loadfile", source, "replace"))
        }.onFailure { err ->
            Log.e(TAG, "issueLoadFile failed", err)
            updateState { it.copy(isPreparing = false, isBuffering = false, error = "Play failed: ${err.message}") }
        }
    }

    fun attachSurfaceTexture(surfaceTexture: SurfaceTexture) {
        val surface = runCatching { Surface(surfaceTexture) }.getOrNull() ?: return
        currentSurface = surface
        val gen = myGeneration
        controlExecutor.execute {
            if (gen == 0L || gen != generationCounter.get()) return@execute
            runCatching { MPVLib.attachSurface(surface) }
            val src = pendingSource
            if (src != null) {
                pendingSource = null
                issueLoadFile(src, pendingStartPosMs)
            }
        }
    }

    fun onSurfaceSizeChanged(width: Int, height: Int) {
        if (width <= 0 || height <= 0) return
        val size = "${width}x$height"
        if (lastSurfaceSize == size) return
        lastSurfaceSize = size
        val gen = myGeneration
        controlExecutor.execute {
            if (gen == 0L || gen != generationCounter.get()) return@execute
            MPVLib.setPropertyString("android-surface-size", size)
        }
    }

    fun togglePlayPause(): Boolean {
        val nextPause = !corePaused
        corePaused = nextPause
        updateState { it.copy(isPlaying = !nextPause) }
        controlExecutor.execute {
            if (myGeneration != generationCounter.get()) return@execute
            MPVLib.setPropertyBoolean("pause", nextPause)
        }
        return !nextPause
    }

    fun setPaused(paused: Boolean) {
        corePaused = paused
        updateState { it.copy(isPlaying = !paused) }
        controlExecutor.execute {
            if (myGeneration != generationCounter.get()) return@execute
            MPVLib.setPropertyBoolean("pause", paused)
        }
    }

    fun seekTo(positionMs: Long) {
        val clamped = positionMs.coerceAtLeast(0L)
        updateState { it.copy(positionMs = clamped) }
        controlExecutor.execute {
            if (myGeneration != generationCounter.get()) return@execute
            MPVLib.command(arrayOf("seek", (clamped / 1000.0).toString(), "absolute", "exact"))
        }
    }

    fun seekRelative(deltaMs: Long) {
        seekTo((_state.value.positionMs + deltaMs).coerceIn(0L, _state.value.durationMs.coerceAtLeast(1L)))
    }

    fun setSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 4.0f)
        updateState { it.copy(speed = clamped) }
        controlExecutor.execute {
            if (myGeneration != generationCounter.get()) return@execute
            MPVLib.setPropertyDouble("speed", clamped.toDouble())
        }
    }

    /**
     * 实时热切换硬解方式（播放中无需重载即可切换）。
     */
    fun applyHwdec(hwdecMode: String) {
        val gen = myGeneration
        controlExecutor.execute {
            if (gen == 0L || gen != generationCounter.get()) return@execute
            val shadersActive = prefs.activeSite.value.supportsAnime4K &&
                pluginManager.resolveActiveShaderPaths().isNotBlank()
            val effective = resolveEffectiveHwdec(hwdecMode, prefs.playerSettings.value.renderer, shadersActive)
            safePropString("hwdec", effective)
        }
    }

    fun injectCurrentAnime4KShaders() {
        val siteAllows = prefs.activeSite.value.supportsAnime4K
        val shaderPaths = if (siteAllows) pluginManager.resolveActiveShaderPaths() else ""
        val shadersActive = shaderPaths.isNotBlank()
        val count = if (shadersActive) shaderPaths.split(":").count { it.isNotBlank() } else 0
        val desiredHwdec = resolveEffectiveHwdec(
            prefs.playerSettings.value.hwdec,
            prefs.playerSettings.value.renderer,
            shadersActive,
        )
        val gen = myGeneration

        updateState { it.copy(activeShaderCount = count) }

        controlExecutor.execute {
            if (gen == 0L || gen != generationCounter.get()) return@execute
            safePropString("hwdec", desiredHwdec)
            safeCommand(arrayOf("change-list", "glsl-shaders", "clr", ""))
            if (shadersActive) {
                safeCommand(arrayOf("change-list", "glsl-shaders", "set", shaderPaths))
                Log.i(TAG, "Anime4K injected ($count shaders, hwdec=$desiredHwdec): $shaderPaths")
            } else {
                Log.i(TAG, "Anime4K cleared (hwdec=$desiredHwdec)")
            }
        }
    }

    fun release() {
        val gen = myGeneration
        myGeneration = 0L
        pendingSource = null
        fileActive = false
        pendingLoad = false
        val surfaceToRelease = currentSurface
        currentSurface = null

        controlExecutor.execute {
            runCatching { MPVLib.removeObserver(observer) }
            if (gen > 0L && gen == generationCounter.get()) {
                safeCommand(arrayOf("change-list", "glsl-shaders", "clr", ""))
                runCatching { MPVLib.setPropertyBoolean("pause", true) }
                safeCommand(arrayOf("loadfile", "", "replace"))
                safePropString("vo", "null")
                safeOption("force-window", "no")
                runCatching { MPVLib.detachSurface() }
            }
            runCatching { surfaceToRelease?.release() }
            closeOpenPfd()
        }
    }

    private fun updateState(transform: (PlayerState) -> PlayerState) {
        mainHandler.post {
            _state.value = transform(_state.value)
        }
    }
}
