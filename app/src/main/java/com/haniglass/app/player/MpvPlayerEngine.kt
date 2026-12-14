package com.haniglass.app.player

import android.content.Context
import android.graphics.SurfaceTexture
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Surface
import androidx.compose.runtime.Immutable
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
    val error: String? = null,
)

/**
 * 基于精简 libmpv 的轻量级硬件播放引擎，支持实时 Anime4K GLSL 着色器热注入。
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
            Thread(r, "haniglass-mpv").apply { priority = Thread.NORM_PRIORITY + 1 }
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
    private var pendingUrl: String? = null

    @Volatile
    private var pendingHeaders: Map<String, String> = emptyMap()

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

        override fun eventProperty(property: String, value: String) = Unit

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
                            it.copy(
                                isPreparing = true,
                                isBuffering = true,
                                error = null,
                            )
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
                        // 文件加载完成后注入当前激活的 Anime4K 着色器链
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
                                    error = "视频流加载失败，请切换画质或镜像站点重试",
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
            updateState { it.copy(error = "MPV 内核初始化失败") }
            return
        }

        val gen = generationCounter.incrementAndGet()
        myGeneration = gen
        pendingUrl = url
        pendingHeaders = headers
        pendingStartPosMs = startPositionMs
        lastSurfaceSize = null

        updateState {
            it.copy(
                isPreparing = true,
                isBuffering = true,
                error = null,
            )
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
                issueLoadFile(url, startPositionMs)
                pendingUrl = null
            }
        }
    }

    private fun configureMpvOptions(headers: Map<String, String>) {
        val ps = prefs.playerSettings.value
        val net = prefs.networkSettings.value

        MPVLib.setOptionString("vo", if (ps.gpuNext) "gpu-next" else "gpu")
        MPVLib.setOptionString("profile", "fast")
        MPVLib.setOptionString("hwdec", ps.hwdec)
        MPVLib.setOptionString("gpu-context", "android")
        MPVLib.setOptionString("opengl-es", "yes")
        MPVLib.setOptionString("force-window", "yes")
        MPVLib.setOptionString("cache", "yes")
        MPVLib.setOptionString("cache-secs", ps.cacheSecs.coerceIn(10, 120).toString())
        MPVLib.setOptionString("cache-pause", "yes")
        MPVLib.setOptionString("framedrop", if (ps.framedrop) "vo" else "no")
        MPVLib.setOptionString("deband", if (ps.deband) "yes" else "no")
        MPVLib.setOptionString(
            "vd-lavc-threads",
            Runtime.getRuntime().availableProcessors().coerceAtMost(8).toString(),
        )
        MPVLib.setOptionString("network-timeout", "20")
        MPVLib.setOptionString("user-agent", HanimeMirrors.USER_AGENT)

        if (pluginManager.certFile.exists()) {
            MPVLib.setOptionString("tls-ca-file", pluginManager.certFile.absolutePath)
            MPVLib.setOptionString("tls-verify", "yes")
        }

        val headerFields = headers.entries
            .filterNot { it.key.equals("User-Agent", ignoreCase = true) }
            .joinToString(",") { "${it.key}: ${it.value}" }
        if (headerFields.isNotBlank()) {
            MPVLib.setOptionString("http-header-fields", headerFields)
        }

        if (net.httpProxyHost.isNotBlank() && net.httpProxyPort in 1..65535) {
            MPVLib.setOptionString("http-proxy", "http://${net.httpProxyHost}:${net.httpProxyPort}")
        } else {
            MPVLib.setOptionString("http-proxy", "")
        }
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
    }

    private fun issueLoadFile(url: String, startPositionMs: Long) {
        MPVLib.setPropertyBoolean("pause", false)
        if (startPositionMs > 1500L) {
            MPVLib.setOptionString("start", (startPositionMs / 1000.0).toString())
        } else {
            MPVLib.setOptionString("start", "none")
        }
        MPVLib.setPropertyDouble("speed", _state.value.speed.toDouble())
        MPVLib.command(arrayOf("loadfile", url, "replace"))
    }

    fun attachSurfaceTexture(surfaceTexture: SurfaceTexture) {
        val surface = Surface(surfaceTexture)
        currentSurface = surface
        val gen = myGeneration
        controlExecutor.execute {
            if (gen == 0L || gen != generationCounter.get()) return@execute
            MPVLib.attachSurface(surface)
            val url = pendingUrl
            if (url != null) {
                pendingUrl = null
                issueLoadFile(url, pendingStartPosMs)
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

    fun togglePlayPause() {
        val nextPause = !corePaused
        corePaused = nextPause
        updateState { it.copy(isPlaying = !nextPause) }
        controlExecutor.execute {
            if (myGeneration != generationCounter.get()) return@execute
            MPVLib.setPropertyBoolean("pause", nextPause)
        }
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
        val clamped = speed.coerceIn(0.5f, 3.0f)
        updateState { it.copy(speed = clamped) }
        controlExecutor.execute {
            if (myGeneration != generationCounter.get()) return@execute
            MPVLib.setPropertyDouble("speed", clamped.toDouble())
        }
    }

    /**
     * 实时热注入 Anime4K GLSL 插件链（无需重载视频，即刻生效）。
     */
    fun injectCurrentAnime4KShaders() {
        val shaderPaths = pluginManager.resolveActiveShaderPaths()
        val gen = myGeneration
        controlExecutor.execute {
            if (gen == 0L || gen != generationCounter.get()) return@execute
            if (shaderPaths.isBlank()) {
                MPVLib.command(arrayOf("change-list", "glsl-shaders", "clr", ""))
                Log.i(TAG, "Anime4K shaders cleared")
            } else {
                MPVLib.command(arrayOf("change-list", "glsl-shaders", "set", shaderPaths))
                Log.i(TAG, "Anime4K shaders injected: $shaderPaths")
            }
        }
    }

    fun release() {
        val gen = myGeneration
        myGeneration = 0L
        pendingUrl = null
        fileActive = false
        pendingLoad = false
        val surfaceToRelease = currentSurface
        currentSurface = null

        controlExecutor.execute {
            MPVLib.removeObserver(observer)
            if (gen > 0L && gen == generationCounter.get()) {
                MPVLib.command(arrayOf("change-list", "glsl-shaders", "clr", ""))
                MPVLib.setPropertyBoolean("pause", true)
                MPVLib.command(arrayOf("loadfile", "", "replace"))
                MPVLib.setPropertyString("vo", "null")
                MPVLib.setOptionString("force-window", "no")
                MPVLib.detachSurface()
            }
            surfaceToRelease?.release()
        }
    }

    private fun updateState(transform: (PlayerState) -> PlayerState) {
        mainHandler.post {
            _state.value = transform(_state.value)
        }
    }
}
