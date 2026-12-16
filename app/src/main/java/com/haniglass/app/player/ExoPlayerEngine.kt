package com.haniglass.app.player

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.Surface
import androidx.annotation.OptIn
import androidx.core.net.toUri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.haniglass.app.data.AppPrefs
import com.haniglass.app.data.HanimeNetwork
import com.haniglass.app.data.PlayerCore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.Dns
import okhttp3.OkHttpClient
import java.net.Proxy
import java.util.concurrent.TimeUnit

/**
 * AndroidX Media3 / ExoPlayer 原生低功耗硬解内核：
 * - 直连 Android 零拷贝 MediaCodec 硬件管线，发热与耗电最低；
 * - 极强 HLS (.m3u8) 分片解析与无缝自适应容错，配合 LocalMediaProxy / OkHttpDataSource 极稳拉流；
 * - 不支持 Anime4K GLSL 着色器与 MPV 补帧（切换至此内核时设置页自动置灰对应项目）。
 */
@OptIn(UnstableApi::class)
class ExoPlayerEngine(
    private val context: Context,
    private val prefs: AppPrefs,
    private val network: HanimeNetwork,
) : VideoPlayerEngine {

    override val core: PlayerCore = PlayerCore.EXOPLAYER

    private val mainHandler = Handler(Looper.getMainLooper())
    private val _state = MutableStateFlow(PlayerState(activeHwdec = "Media3 HW"))
    override val state: StateFlow<PlayerState> = _state.asStateFlow()

    private var exoPlayer: ExoPlayer? = null
    private var currentSurface: Surface? = null
    private var released = false
    private var ended = false

    // 专用于连接本地 127.0.0.1 LocalMediaProxy 的零代理纯净客户端，
    // 防止用户开启外部代理或自定义 DNS 时把环回流误转到远端代理导致无限卡在准备中
    private val loopbackClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .proxy(Proxy.NO_PROXY)
            .dns(Dns.SYSTEM)
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }

    private val progressPoller = object : Runnable {
        override fun run() {
            val p = exoPlayer ?: return
            if (released) return
            val pos = p.currentPosition.coerceAtLeast(0L)
            val dur = p.duration.takeIf { it > 0L } ?: _state.value.durationMs
            val bufPct = p.bufferedPercentage.coerceIn(0, 100)
            _state.value = _state.value.copy(
                positionMs = pos,
                durationMs = dur,
                bufferedPercent = bufPct,
                isPlaying = p.isPlaying,
            )
            mainHandler.postDelayed(this, 250L)
        }
    }

    private val listener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            val p = exoPlayer ?: return
            when (playbackState) {
                Player.STATE_BUFFERING -> {
                    _state.value = _state.value.copy(isBuffering = true)
                }
                Player.STATE_READY -> {
                    ended = false
                    _state.value = _state.value.copy(
                        isPreparing = false,
                        isBuffering = false,
                        durationMs = p.duration.takeIf { it > 0L } ?: _state.value.durationMs,
                        isPlaying = p.isPlaying,
                        error = null,
                        isEnded = false,
                    )
                }
                Player.STATE_ENDED -> {
                    ended = true
                    _state.value = _state.value.copy(
                        isPlaying = false,
                        isBuffering = false,
                        isEnded = true,
                    )
                }
                Player.STATE_IDLE -> Unit
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _state.value = _state.value.copy(isPlaying = isPlaying)
        }

        override fun onVideoSizeChanged(videoSize: VideoSize) {
            if (videoSize.width > 0 && videoSize.height > 0) {
                _state.value = _state.value.copy(
                    videoWidth = videoSize.width,
                    videoHeight = videoSize.height,
                )
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            ended = false
            _state.value = _state.value.copy(
                isPreparing = false,
                isBuffering = false,
                isPlaying = false,
                isEnded = false,
                error = "Media3: ${error.errorCodeName} (${error.cause?.message ?: error.message ?: "stream failed"})",
            )
        }
    }

    private fun ensurePlayer(url: String, headers: Map<String, String>): ExoPlayer {
        exoPlayer?.let {
            it.removeListener(listener)
            it.release()
            exoPlayer = null
        }
        val cacheMs = (prefs.playerSettings.value.cacheSecs.coerceIn(10, 120) * 1000)
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                12_000,
                cacheMs.coerceAtLeast(20_000),
                1_500,
                3_000,
            )
            .build()

        val isLoopback = url.startsWith("http://127.0.0.1") || url.startsWith("http://localhost")
        val okHttpFactory = OkHttpDataSource.Factory(
            if (isLoopback) loopbackClient else network.imageOkHttpClient(),
        )
            .setUserAgent(headers["User-Agent"] ?: network.browserUserAgent)
            .setDefaultRequestProperties(headers.filterKeys { !it.equals("User-Agent", ignoreCase = true) })
        val dataSourceFactory = DefaultDataSource.Factory(context, okHttpFactory)
        val mediaSourceFactory = DefaultMediaSourceFactory(dataSourceFactory)

        return ExoPlayer.Builder(context)
            .setLoadControl(loadControl)
            .setMediaSourceFactory(mediaSourceFactory)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                    .build(),
                // 交给 ExoPlayer 处理音频焦点（来电/其他 App 抢占时自动暂停或压低）
                true,
            )
            .build()
            .also { p ->
                p.addListener(listener)
                currentSurface?.takeIf { it.isValid }?.let { p.setVideoSurface(it) }
                p.playbackParameters = PlaybackParameters(_state.value.speed)
                exoPlayer = p
            }
    }

    override fun prepare(url: String, headers: Map<String, String>, startPositionMs: Long) {
        mainHandler.post {
            if (released) return@post
            ended = false
            _state.value = _state.value.copy(
                isPreparing = true,
                isBuffering = true,
                isPlaying = false,
                positionMs = startPositionMs.coerceAtLeast(0L),
                durationMs = 0L,
                videoWidth = 0,
                videoHeight = 0,
                bufferedPercent = 0,
                fps = 0.0,
                speed = prefs.playerSettings.value.defaultSpeed.coerceIn(0.5f, 4.0f),
                error = null,
                isEnded = false,
                activeHwdec = "Media3 HW",
                activeShaderCount = 0,
            )
            val p = ensurePlayer(url, headers)
            val item = MediaItem.fromUri(url.toUri())
            p.setMediaItem(item, startPositionMs.coerceAtLeast(0L))
            p.playWhenReady = true
            p.prepare()
            mainHandler.removeCallbacks(progressPoller)
            mainHandler.postDelayed(progressPoller, 250L)
        }
    }

    override fun attachSurface(surface: Surface, width: Int, height: Int) {
        currentSurface = surface
        mainHandler.post {
            if (!released && surface.isValid) {
                exoPlayer?.setVideoSurface(surface)
            }
        }
    }

    override fun onSurfaceSizeChanged(width: Int, height: Int, force: Boolean) = Unit

    override fun detachSurface() {
        currentSurface = null
        mainHandler.post {
            exoPlayer?.clearVideoSurface()
        }
    }

    override fun togglePlayPause(): Boolean {
        if (ended) {
            seekTo(0L)
            setPaused(false)
            return true
        }
        val nextPlaying = !_state.value.isPlaying
        _state.value = _state.value.copy(isPlaying = nextPlaying)
        mainHandler.post {
            val p = exoPlayer ?: return@post
            if (nextPlaying) p.play() else p.pause()
        }
        return nextPlaying
    }

    override fun setPaused(paused: Boolean) {
        _state.value = _state.value.copy(isPlaying = !paused && !ended)
        mainHandler.post {
            val p = exoPlayer ?: return@post
            if (paused) p.pause() else p.play()
        }
    }

    override fun seekTo(positionMs: Long) {
        val durationMs = _state.value.durationMs
        val clamped = if (durationMs > 0L) {
            positionMs.coerceIn(0L, durationMs)
        } else {
            positionMs.coerceAtLeast(0L)
        }
        ended = false
        _state.value = _state.value.copy(positionMs = clamped, isEnded = false)
        mainHandler.post {
            exoPlayer?.seekTo(clamped)
        }
    }

    override fun seekRelative(deltaMs: Long) {
        val durationMs = _state.value.durationMs
        val target = _state.value.positionMs + deltaMs
        seekTo(if (durationMs > 0L) target.coerceIn(0L, durationMs) else target.coerceAtLeast(0L))
    }

    override fun setSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 4.0f)
        _state.value = _state.value.copy(speed = clamped)
        mainHandler.post {
            exoPlayer?.playbackParameters = PlaybackParameters(clamped)
        }
    }

    override fun release() {
        released = true
        currentSurface = null
        mainHandler.post {
            mainHandler.removeCallbacks(progressPoller)
            exoPlayer?.let { p ->
                p.removeListener(listener)
                p.clearVideoSurface()
                p.release()
            }
            exoPlayer = null
        }
    }
}
