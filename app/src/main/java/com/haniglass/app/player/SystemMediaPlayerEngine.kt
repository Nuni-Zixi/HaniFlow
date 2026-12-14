package com.haniglass.app.player

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.os.Handler
import android.os.Looper
import android.view.Surface
import androidx.core.net.toUri
import com.haniglass.app.data.AppPrefs
import com.haniglass.app.data.PlayerCore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Android 系统原生 MediaPlayer 极简轻量内核：
 * - 零第三方 Native 内存开销，直接调用手机厂商 ROM 硬解管线；
 * - 配合 LocalMediaProxy 兼容 MP4 / HLS 网络流与本地离线文件；
 * - 不支持 Anime4K 着色器与 MPV 高级渲染管线。
 */
class SystemMediaPlayerEngine(
    private val context: Context,
    private val prefs: AppPrefs,
) : VideoPlayerEngine {

    override val core: PlayerCore = PlayerCore.SYSTEM

    private val mainHandler = Handler(Looper.getMainLooper())
    private val _state = MutableStateFlow(PlayerState(activeHwdec = "System MediaPlayer"))
    override val state: StateFlow<PlayerState> = _state.asStateFlow()

    private var player: MediaPlayer? = null
    private var currentSurface: Surface? = null
    private var prepared = false
    private var released = false
    private var pendingSeekMs = 0L

    private val progressPoller = object : Runnable {
        override fun run() {
            val p = player ?: return
            if (released || !prepared) return
            runCatching {
                val pos = p.currentPosition.toLong().coerceAtLeast(0L)
                val dur = p.duration.toLong().coerceAtLeast(0L)
                _state.value = _state.value.copy(
                    positionMs = pos,
                    durationMs = dur,
                    isPlaying = p.isPlaying,
                )
            }
            mainHandler.postDelayed(this, 250L)
        }
    }

    override fun prepare(url: String, headers: Map<String, String>, startPositionMs: Long) {
        mainHandler.post {
            if (released) return@post
            destroyPlayerLocked()
            prepared = false
            pendingSeekMs = startPositionMs
            _state.value = _state.value.copy(
                isPreparing = true,
                isBuffering = true,
                isPlaying = false,
                error = null,
                activeHwdec = "System MediaPlayer",
                activeShaderCount = 0,
            )

            runCatching {
                val mp = MediaPlayer()
                mp.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
                        .build(),
                )
                mp.setOnPreparedListener { readyPlayer ->
                    if (released) return@setOnPreparedListener
                    prepared = true
                    if (pendingSeekMs > 1500L) {
                        runCatching { readyPlayer.seekTo(pendingSeekMs.toInt()) }
                    }
                    runCatching {
                        readyPlayer.playbackParams = PlaybackParams().setSpeed(_state.value.speed)
                    }
                    readyPlayer.start()
                    _state.value = _state.value.copy(
                        isPreparing = false,
                        isBuffering = false,
                        isPlaying = true,
                        durationMs = readyPlayer.duration.toLong().coerceAtLeast(0L),
                        videoWidth = readyPlayer.videoWidth,
                        videoHeight = readyPlayer.videoHeight,
                        error = null,
                    )
                    mainHandler.removeCallbacks(progressPoller)
                    mainHandler.postDelayed(progressPoller, 250L)
                }
                mp.setOnVideoSizeChangedListener { _, w, h ->
                    if (w > 0 && h > 0) {
                        _state.value = _state.value.copy(videoWidth = w, videoHeight = h)
                    }
                }
                mp.setOnBufferingUpdateListener { _, percent ->
                    _state.value = _state.value.copy(bufferedPercent = percent.coerceIn(0, 100))
                }
                mp.setOnInfoListener { _, what, _ ->
                    when (what) {
                        MediaPlayer.MEDIA_INFO_BUFFERING_START -> {
                            _state.value = _state.value.copy(isBuffering = true)
                            true
                        }
                        MediaPlayer.MEDIA_INFO_BUFFERING_END -> {
                            _state.value = _state.value.copy(isBuffering = false)
                            true
                        }
                        else -> false
                    }
                }
                mp.setOnCompletionListener {
                    _state.value = _state.value.copy(isPlaying = false, isBuffering = false)
                }
                mp.setOnErrorListener { _, what, extra ->
                    prepared = false
                    _state.value = _state.value.copy(
                        isPreparing = false,
                        isBuffering = false,
                        isPlaying = false,
                        error = "System MediaPlayer error ($what/$extra). Try switching player core.",
                    )
                    true
                }

                currentSurface?.takeIf { it.isValid }?.let { mp.setSurface(it) }
                if (url.startsWith("http://") || url.startsWith("https://")) {
                    mp.setDataSource(context, url.toUri(), headers)
                } else {
                    mp.setDataSource(context, url.toUri())
                }
                player = mp
                mp.prepareAsync()
            }.onFailure { err ->
                _state.value = _state.value.copy(
                    isPreparing = false,
                    isBuffering = false,
                    error = "System MediaPlayer: ${err.message ?: "failed"}",
                )
            }
        }
    }

    override fun attachSurface(surface: Surface, width: Int, height: Int) {
        currentSurface = surface
        mainHandler.post {
            if (!released && surface.isValid) {
                runCatching { player?.setSurface(surface) }
            }
        }
    }

    override fun onSurfaceSizeChanged(width: Int, height: Int, force: Boolean) = Unit

    override fun detachSurface() {
        currentSurface = null
        mainHandler.post {
            runCatching { player?.setSurface(null) }
        }
    }

    override fun togglePlayPause(): Boolean {
        val nextPlaying = !_state.value.isPlaying
        _state.value = _state.value.copy(isPlaying = nextPlaying)
        mainHandler.post {
            val p = player ?: return@post
            if (!prepared) return@post
            runCatching { if (nextPlaying) p.start() else p.pause() }
        }
        return nextPlaying
    }

    override fun setPaused(paused: Boolean) {
        _state.value = _state.value.copy(isPlaying = !paused)
        mainHandler.post {
            val p = player ?: return@post
            if (!prepared) return@post
            runCatching { if (paused) p.pause() else p.start() }
        }
    }

    override fun seekTo(positionMs: Long) {
        val clamped = positionMs.coerceAtLeast(0L)
        _state.value = _state.value.copy(positionMs = clamped)
        mainHandler.post {
            val p = player ?: return@post
            if (!prepared) return@post
            runCatching { p.seekTo(clamped, MediaPlayer.SEEK_CLOSEST) }
        }
    }

    override fun seekRelative(deltaMs: Long) {
        seekTo((_state.value.positionMs + deltaMs).coerceIn(0L, _state.value.durationMs.coerceAtLeast(1L)))
    }

    override fun setSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 4.0f)
        _state.value = _state.value.copy(speed = clamped)
        mainHandler.post {
            val p = player ?: return@post
            if (!prepared) return@post
            runCatching {
                val wasPlaying = p.isPlaying
                p.playbackParams = PlaybackParams().setSpeed(clamped)
                if (!wasPlaying) p.pause()
            }
        }
    }

    private fun destroyPlayerLocked() {
        mainHandler.removeCallbacks(progressPoller)
        player?.let { p ->
            runCatching { p.setSurface(null) }
            runCatching { p.reset() }
            runCatching { p.release() }
        }
        player = null
    }

    override fun release() {
        released = true
        currentSurface = null
        mainHandler.post {
            destroyPlayerLocked()
        }
    }
}
