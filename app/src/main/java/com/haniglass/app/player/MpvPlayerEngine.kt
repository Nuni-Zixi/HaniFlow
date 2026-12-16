package com.haniglass.app.player

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.util.Log
import android.view.Surface
import androidx.compose.runtime.Immutable
import androidx.core.net.toUri
import com.haniglass.app.data.AppPrefs
import com.haniglass.app.data.FrameSyncMode
import com.haniglass.app.data.HanimeMirrors
import com.haniglass.app.data.PlayerCore
import com.haniglass.app.data.VideoLayoutMode
import `is`.xyz.mpv.MPVLib
import `is`.xyz.mpv.MPVNode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.ln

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
    val isEnded: Boolean = false,
)

/**
 * 基于精简 libmpv 的全能超分播放内核：
 * - 支持多种硬解/渲染方式（auto-copy / mediacodec-copy / mediacodec / vulkan-copy / vulkan / SW + gpu / gpu-next）；
 * - 真正生效的 Anime4K GLSL 实时热注入与平滑补帧（video-sync=display-resample + interpolation）；
 * - 采用原生 SurfaceView + 实时 android-surface-size 同步，彻底根治竖屏切横屏画面偏移截断 bug；
 * - 所有 MPV 命令全部异步执行于独立单线程队列，切换超分/分辨率/布局时 Compose UI 零掉帧。
 */
class MpvPlayerEngine(
    private val context: Context,
    private val prefs: AppPrefs,
    private val pluginManager: Anime4KPluginManager,
) : VideoPlayerEngine {

    override val core: PlayerCore = PlayerCore.MPV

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
    override val state: StateFlow<PlayerState> = _state.asStateFlow()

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
    private var released = false

    @Volatile
    private var ended = false

    // prepare 后旧文件 END_FILE 先到、START_FILE 后到，期间的 END_FILE 不是加载失败
    @Volatile
    private var awaitingStartFile = false

    @Volatile
    private var currentSpeed = 1.0f

    // time-pos UI 节流：内部精度保留在 mpvTimePosSec，状态最多约 5 次/秒
    @Volatile
    private var lastTimePosUiMs = 0L

    @Volatile
    private var lastTimePosUiSec = -1.0

    @Volatile
    private var lastFpsUi = 0.0

    @Volatile
    private var openPfd: ParcelFileDescriptor? = null

    private val observer = object : MPVLib.EventObserver {
        override fun eventProperty(property: String) = Unit

        override fun eventProperty(property: String, value: Long) {
            when (property) {
                "video-params/w", "dwidth" -> if (value > 0) updateState { it.copy(videoWidth = value.toInt()) }
                "video-params/h", "dheight" -> if (value > 0) {
                    updateState { it.copy(videoHeight = value.toInt()) }
                    // AUTO 档按真实源高度选链；档位变了就热重注入（切画质/本地文件都走这里）
                    if (pluginManager.updateSourceHeight(value.toInt())) {
                        injectCurrentAnime4KShaders()
                    }
                }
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
                "eof-reached" -> {
                    // keep-open 时播完停在片尾，以此标记 ended（与 END_FILE 互为兜底，先到者生效）
                    if (value && fileActive && !pendingLoad) {
                        fileActive = false
                        ended = true
                        val endedEarly = mpvDurationSec > 0.0 &&
                            mpvTimePosSec < mpvDurationSec - 2.0
                        updateState {
                            it.copy(
                                isPlaying = false,
                                isBuffering = false,
                                isEnded = true,
                                error = if (endedEarly) {
                                    "Stream ended unexpectedly. Try switching quality, mirror, or player core."
                                } else {
                                    it.error
                                },
                            )
                        }
                    }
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
                    val nowMs = System.currentTimeMillis()
                    val secondChanged = value.toLong() != lastTimePosUiSec.toLong()
                    if (secondChanged || nowMs - lastTimePosUiMs >= 200L) {
                        lastTimePosUiMs = nowMs
                        lastTimePosUiSec = value
                        updateState { it.copy(positionMs = (value * 1000.0).toLong().coerceAtLeast(0L)) }
                    }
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
                    if (kotlin.math.abs(value - lastFpsUi) >= 1.0) {
                        lastFpsUi = value
                        updateState { it.copy(fps = value) }
                    }
                }
            }
        }

        override fun event(eventId: Int) {
            mainHandler.post {
                if (myGeneration != generationCounter.get()) return@post
                when (eventId) {
                    MPVLib.mpvEventId.MPV_EVENT_START_FILE -> {
                        awaitingStartFile = false
                        pendingLoad = true
                        ended = false
                        fileActive = false
                        mpvTimePosSec = 0.0
                        mpvDurationSec = 0.0
                        updateState {
                            it.copy(isPreparing = true, isBuffering = true, error = null, isEnded = false)
                        }
                    }
                    MPVLib.mpvEventId.MPV_EVENT_FILE_LOADED -> {
                        pendingLoad = false
                        ended = false
                        fileActive = true
                        updateState {
                            it.copy(
                                isPreparing = false,
                                isBuffering = false,
                                isPlaying = !corePaused,
                                error = null,
                                isEnded = false,
                            )
                        }
                        injectCurrentAnime4KShaders()
                        setLayoutMode(prefs.playerSettings.value.layoutEnum)
                        applyFrameSyncMode(prefs.playerSettings.value.frameSyncEnum)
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
                        if (awaitingStartFile) {
                            // 切换流时旧文件的结束事件，忽略，等新文件 START_FILE
                            Unit
                        } else if (pendingLoad) {
                            pendingLoad = false
                            ended = false
                            updateState {
                                it.copy(
                                    isPreparing = false,
                                    isBuffering = false,
                                    isPlaying = false,
                                    isEnded = false,
                                    error = "Stream failed. Try switching quality, mirror, or player core.",
                                )
                            }
                        } else if (fileActive) {
                            fileActive = false
                            ended = true
                            // 中途断流（远未播完就结束）走现有错误卡，而不是假装正常播完
                            val endedEarly = mpvDurationSec > 0.0 &&
                                mpvTimePosSec < mpvDurationSec - 2.0
                            updateState {
                                it.copy(
                                    isPlaying = false,
                                    isBuffering = false,
                                    isEnded = true,
                                    error = if (endedEarly) {
                                        "Stream ended unexpectedly. Try switching quality, mirror, or player core."
                                    } else {
                                        it.error
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    override fun prepare(url: String, headers: Map<String, String>, startPositionMs: Long) {
        if (released) return
        val gen = generationCounter.incrementAndGet()
        myGeneration = gen
        pendingStartPosMs = startPositionMs
        lastSurfaceSize = null
        ended = false
        corePaused = false
        awaitingStartFile = true
        currentSpeed = prefs.playerSettings.value.defaultSpeed.coerceIn(0.5f, 4.0f)
        lastTimePosUiSec = -1.0

        updateState {
            it.copy(
                isPreparing = true,
                isBuffering = true,
                isPlaying = false,
                positionMs = startPositionMs.coerceAtLeast(0L),
                durationMs = 0L,
                videoWidth = 0,
                videoHeight = 0,
                bufferedPercent = 0,
                fps = 0.0,
                speed = currentSpeed,
                error = null,
                isEnded = false,
            )
        }

        controlExecutor.execute {
            if (gen != generationCounter.get()) return@execute
            initGlobalMpv(context)
            if (!mpvInitialized.get()) {
                updateState { it.copy(isPreparing = false, isBuffering = false, error = "MPV core failed to initialize") }
                return@execute
            }

            val resolvedSource = resolvePlayableUri(url)
            if (resolvedSource == null) {
                updateState { it.copy(isPreparing = false, isBuffering = false, error = "Unable to open media source") }
                return@execute
            }
            pendingSource = resolvedSource

            configureMpvOptions(headers)
            MPVLib.removeObserver(observer)
            MPVLib.addObserver(observer)
            observeCoreProperties()

            val surface = currentSurface
            if (surface != null && surface.isValid) {
                runCatching { MPVLib.attachSurface(surface) }
                lastSurfaceSize?.let { safePropString("android-surface-size", it) }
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

    private fun safePropDouble(key: String, value: Double) {
        runCatching { MPVLib.setPropertyDouble(key, value) }
            .onFailure { Log.w(TAG, "setPropertyDouble($key=$value) failed: ${it.message}") }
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
        // 播完停留在片尾而非卸载文件，点播放可 seek 回开头重播
        safeOption("keep-open", "yes")
        safeOption("ytdl", "no")
        safeOption("hls-bitrate", "max")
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
        safeOption("user-agent", headers["User-Agent"] ?: HanimeMirrors.USER_AGENT)
        safeOption("glsl-shaders", shaderPaths)
        applyFrameSyncOptionsLocked(ps.frameSyncEnum)
        applyLayoutOptionsLocked(ps.layoutEnum)

        if (site == com.haniglass.app.data.SiteSource.HANIME1 && pluginManager.certFile.exists()) {
            safeOption("tls-ca-file", pluginManager.certFile.absolutePath)
            safeOption("tls-verify", "no")
        } else {
            safeOption("tls-verify", "no")
        }

        val headerFields = headers.entries
            .filterNot { it.key.equals("User-Agent", ignoreCase = true) }
            .joinToString(",") { "${it.key}: ${it.value}" }
        safeOption("http-header-fields", headerFields)

        if (net.httpProxyHost.isNotBlank() && net.httpProxyPort in 1..65535) {
            safeOption("http-proxy", "http://${net.httpProxyHost}:${net.httpProxyPort}")
        } else {
            safeOption("http-proxy", "")
        }

        val count = if (shadersActive) shaderPaths.split(":").count { it.isNotBlank() } else 0
        updateState { it.copy(activeShaderCount = count) }
    }

    private fun applyFrameSyncOptionsLocked(mode: FrameSyncMode) {
        when (mode) {
            FrameSyncMode.NATIVE -> {
                safePropString("video-sync", "audio")
                safePropString("interpolation", "no")
            }
            FrameSyncMode.DISPLAY_RESAMPLE -> {
                safePropString("video-sync", "display-resample")
                safePropString("interpolation", "no")
            }
            FrameSyncMode.INTERPOLATE_OVERSAMPLE -> {
                safePropString("video-sync", "display-resample")
                safePropString("interpolation", "yes")
                safePropString("tscale", "oversample")
            }
            FrameSyncMode.INTERPOLATE_SMOOTH -> {
                safePropString("video-sync", "display-resample")
                safePropString("interpolation", "yes")
                safePropString("tscale", "mitchell")
            }
        }
    }

    private fun applyLayoutOptionsLocked(mode: VideoLayoutMode) {
        when (mode) {
            VideoLayoutMode.FIT -> {
                safePropDouble("panscan", 0.0)
                safePropString("keepaspect", "yes")
                safePropString("video-aspect-override", "-1")
            }
            VideoLayoutMode.CROP -> {
                safePropDouble("panscan", 1.0)
                safePropString("keepaspect", "yes")
                safePropString("video-aspect-override", "-1")
            }
            VideoLayoutMode.STRETCH -> {
                safePropDouble("panscan", 0.0)
                safePropString("keepaspect", "no")
                safePropString("video-aspect-override", "-1")
            }
            VideoLayoutMode.RATIO_16_9 -> {
                safePropDouble("panscan", 0.0)
                safePropString("keepaspect", "yes")
                safePropString("video-aspect-override", "16:9")
            }
            VideoLayoutMode.RATIO_4_3 -> {
                safePropDouble("panscan", 0.0)
                safePropString("keepaspect", "yes")
                safePropString("video-aspect-override", "4:3")
            }
        }
    }

    private fun observeCoreProperties() {
        MPVLib.observeProperty("time-pos", MPVLib.mpvFormat.MPV_FORMAT_DOUBLE)
        MPVLib.observeProperty("duration", MPVLib.mpvFormat.MPV_FORMAT_DOUBLE)
        MPVLib.observeProperty("pause", MPVLib.mpvFormat.MPV_FORMAT_FLAG)
        MPVLib.observeProperty("paused-for-cache", MPVLib.mpvFormat.MPV_FORMAT_FLAG)
        MPVLib.observeProperty("eof-reached", MPVLib.mpvFormat.MPV_FORMAT_FLAG)
        MPVLib.observeProperty("demuxer-cache-duration", MPVLib.mpvFormat.MPV_FORMAT_DOUBLE)
        MPVLib.observeProperty("video-params/w", MPVLib.mpvFormat.MPV_FORMAT_INT64)
        MPVLib.observeProperty("video-params/h", MPVLib.mpvFormat.MPV_FORMAT_INT64)
        MPVLib.observeProperty("dwidth", MPVLib.mpvFormat.MPV_FORMAT_INT64)
        MPVLib.observeProperty("dheight", MPVLib.mpvFormat.MPV_FORMAT_INT64)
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
            MPVLib.setPropertyDouble("speed", currentSpeed.toDouble())
            safeCommand(arrayOf("loadfile", source, "replace"))
        }.onFailure { err ->
            Log.e(TAG, "issueLoadFile failed", err)
            updateState { it.copy(isPreparing = false, isBuffering = false, error = "Play failed: ${err.message}") }
        }
    }

    override fun attachSurface(surface: Surface, width: Int, height: Int) {
        currentSurface = surface
        val sizeStr = if (width > 0 && height > 0) "${width}x$height" else null
        if (sizeStr != null) lastSurfaceSize = sizeStr
        val gen = myGeneration
        controlExecutor.execute {
            if (!mpvInitialized.get()) return@execute
            if (gen > 0L && gen != generationCounter.get()) return@execute
            if (!surface.isValid) return@execute
            val targetVo = prefs.playerSettings.value.renderer.ifBlank { "gpu" }
            runCatching { MPVLib.attachSurface(surface) }
            if (sizeStr != null) {
                safePropString("android-surface-size", sizeStr)
            }
            safeOption("force-window", "yes")
            safePropString("vo", targetVo)
            val src = pendingSource
            if (src != null) {
                pendingSource = null
                issueLoadFile(src, pendingStartPosMs)
            } else if (fileActive || pendingLoad) {
                // 旋转或切全屏时视频仍在加载/播放：重新同步视频轨与暂停状态并再次刷入新 Surface 尺寸，杜绝卡画面/黑屏
                safePropString("vid", "auto")
                if (sizeStr != null) {
                    safePropString("android-surface-size", sizeStr)
                }
                runCatching { MPVLib.setPropertyBoolean("pause", corePaused) }
            }
        }
    }

    override fun onSurfaceSizeChanged(width: Int, height: Int, force: Boolean) {
        if (width <= 0 || height <= 0) return
        val size = "${width}x$height"
        if (!force && lastSurfaceSize == size) return
        lastSurfaceSize = size
        val gen = myGeneration
        controlExecutor.execute {
            if (!mpvInitialized.get()) return@execute
            if (gen > 0L && gen != generationCounter.get()) return@execute
            safePropString("android-surface-size", size)
        }
    }

    override fun detachSurface() {
        currentSurface = null
        val gen = myGeneration
        controlExecutor.execute {
            if (!mpvInitialized.get()) return@execute
            if (gen > 0L && gen != generationCounter.get()) return@execute
            // 仅在非加载中时临时关闭 vo，避免视频未加载完成时旋转切屏导致渲染上下文丢失卡死画面
            if (!pendingLoad) {
                safePropString("vo", "null")
            }
            runCatching { MPVLib.detachSurface() }
        }
    }

    override fun togglePlayPause(): Boolean {
        if (ended) {
            // 播完后点播放：回到开头重播
            seekTo(0L)
            setPaused(false)
            return true
        }
        val nextPause = !corePaused
        corePaused = nextPause
        updateState { it.copy(isPlaying = !nextPause) }
        controlExecutor.execute {
            if (myGeneration != generationCounter.get()) return@execute
            runCatching { MPVLib.setPropertyBoolean("pause", nextPause) }
        }
        return !nextPause
    }

    override fun setPaused(paused: Boolean) {
        corePaused = paused
        updateState { it.copy(isPlaying = !paused && !ended) }
        controlExecutor.execute {
            if (myGeneration != generationCounter.get()) return@execute
            runCatching { MPVLib.setPropertyBoolean("pause", paused) }
        }
    }

    override fun seekTo(positionMs: Long) {
        val durationMs = _state.value.durationMs
        val clamped = if (durationMs > 0L) {
            positionMs.coerceIn(0L, durationMs)
        } else {
            positionMs.coerceAtLeast(0L)
        }
        if (ended) fileActive = true
        ended = false
        mpvTimePosSec = clamped / 1000.0
        lastTimePosUiSec = mpvTimePosSec
        updateState { it.copy(positionMs = clamped, isEnded = false) }
        controlExecutor.execute {
            if (myGeneration != generationCounter.get()) return@execute
            safeCommand(arrayOf("seek", (clamped / 1000.0).toString(), "absolute", "exact"))
        }
    }

    override fun seekRelative(deltaMs: Long) {
        val durationMs = _state.value.durationMs
        val target = _state.value.positionMs + deltaMs
        seekTo(if (durationMs > 0L) target.coerceIn(0L, durationMs) else target.coerceAtLeast(0L))
    }

    override fun setSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 4.0f)
        currentSpeed = clamped
        updateState { it.copy(speed = clamped) }
        controlExecutor.execute {
            if (myGeneration != generationCounter.get()) return@execute
            safePropDouble("speed", clamped.toDouble())
        }
    }

    override fun setLayoutMode(mode: VideoLayoutMode) {
        val gen = myGeneration
        controlExecutor.execute {
            if (gen == 0L || gen != generationCounter.get()) return@execute
            applyLayoutOptionsLocked(mode)
        }
    }

    override fun setZoomAndPan(zoomScale: Float, panX: Float, panY: Float) {
        val gen = myGeneration
        val safeScale = zoomScale.coerceIn(0.5f, 4.0f)
        val mpvZoom = ln(safeScale.toDouble()) / ln(2.0)
        val safePanX = panX.coerceIn(-0.6f, 0.6f).toDouble()
        val safePanY = panY.coerceIn(-0.6f, 0.6f).toDouble()
        controlExecutor.execute {
            if (gen == 0L || gen != generationCounter.get()) return@execute
            safePropDouble("video-zoom", mpvZoom)
            safePropDouble("video-pan-x", safePanX)
            safePropDouble("video-pan-y", safePanY)
        }
    }

    override fun applyFrameSyncMode(mode: FrameSyncMode) {
        val gen = myGeneration
        controlExecutor.execute {
            if (gen == 0L || gen != generationCounter.get()) return@execute
            applyFrameSyncOptionsLocked(mode)
        }
    }

    override fun applyHwdec(hwdecMode: String) {
        val gen = myGeneration
        controlExecutor.execute {
            if (gen == 0L || gen != generationCounter.get()) return@execute
            val shadersActive = prefs.activeSite.value.supportsAnime4K &&
                pluginManager.resolveActiveShaderPaths().isNotBlank()
            val effective = resolveEffectiveHwdec(hwdecMode, prefs.playerSettings.value.renderer, shadersActive)
            safePropString("hwdec", effective)
        }
    }

    override fun injectCurrentAnime4KShaders() {
        val gen = myGeneration
        controlExecutor.execute {
            if (gen == 0L || gen != generationCounter.get()) return@execute
            val siteAllows = prefs.activeSite.value.supportsAnime4K
            val shaderPaths = if (siteAllows) pluginManager.resolveActiveShaderPaths() else ""
            val shadersActive = shaderPaths.isNotBlank()
            val count = if (shadersActive) shaderPaths.split(":").count { it.isNotBlank() } else 0
            val desiredHwdec = resolveEffectiveHwdec(
                prefs.playerSettings.value.hwdec,
                prefs.playerSettings.value.renderer,
                shadersActive,
            )
            updateState { it.copy(activeShaderCount = count) }
            safePropString("hwdec", desiredHwdec)
            safeCommand(arrayOf("change-list", "glsl-shaders", "clr", ""))
            if (shadersActive) {
                safeCommand(arrayOf("change-list", "glsl-shaders", "set", shaderPaths))
                Log.i(TAG, "Anime4K injected ($count shaders, hwdec=$desiredHwdec)")
            } else {
                Log.i(TAG, "Anime4K cleared (hwdec=$desiredHwdec)")
            }
        }
    }

    override fun captureVideoFrameToFile(destPath: String, onDone: (Boolean) -> Unit) {
        val gen = myGeneration
        controlExecutor.execute {
            val ok = if (gen > 0L && gen == generationCounter.get() && mpvInitialized.get()) {
                runCatching {
                    MPVLib.command(arrayOf("screenshot-to-file", destPath, "video"))
                    java.io.File(destPath).let { it.exists() && it.length() > 0L }
                }.getOrDefault(false)
            } else {
                false
            }
            mainHandler.post { onDone(ok) }
        }
    }

    override fun release() {
        released = true
        val gen = myGeneration
        myGeneration = 0L
        pendingSource = null
        fileActive = false
        pendingLoad = false
        ended = false
        awaitingStartFile = false
        currentSurface = null

        controlExecutor.execute {
            if (!mpvInitialized.get()) return@execute
            runCatching { MPVLib.removeObserver(observer) }
            if (gen > 0L && gen == generationCounter.get()) {
                safeCommand(arrayOf("change-list", "glsl-shaders", "clr", ""))
                safePropDouble("video-zoom", 0.0)
                safePropDouble("video-pan-x", 0.0)
                safePropDouble("video-pan-y", 0.0)
                runCatching { MPVLib.setPropertyBoolean("pause", true) }
                safeCommand(arrayOf("loadfile", "", "replace"))
                safePropString("vo", "null")
                safeOption("force-window", "no")
                runCatching { MPVLib.detachSurface() }
            }
            closeOpenPfd()
        }
    }

    private fun updateState(transform: (PlayerState) -> PlayerState) {
        mainHandler.post {
            _state.value = transform(_state.value)
        }
    }
}
