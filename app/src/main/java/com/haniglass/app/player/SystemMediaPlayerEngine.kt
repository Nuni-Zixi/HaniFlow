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
    private var pendingPaused = false
    private var ended = false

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
            ended = false
            pendingPaused = false
            pendingSeekMs = startPositionMs.coerceAtLeast(0L)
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
                    ended = false
                    if (pendingSeekMs > 0L) {
                        runCatching { readyPlayer.seekTo(pendingSeekMs.toInt()) }
                    }
                    runCatching {
                        readyPlayer.playbackParams = PlaybackParams().setSpeed(_state.value.speed)
                    }
                    // 准备期间用户已暂停（如切后台）则不自动开播
                    // （setPlaybackParams 在部分机型会顺带开播，故暂停态再补一次 pause）
                    if (!pendingPaused) {
                        readyPlayer.start()
                    } else {
                        runCatching { readyPlayer.pause() }
                    }
                    _state.value = _state.value.copy(
                        isPreparing = false,
                        isBuffering = false,
                        isPlaying = !pendingPaused,
                        positionMs = pendingSeekMs,
                        durationMs = readyPlayer.duration.toLong().coerceAtLeast(0L),
                        videoWidth = readyPlayer.videoWidth,
                        videoHeight = readyPlayer.videoHeight,
                        error = null,
                        isEnded = false,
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
                    ended = true
                    _state.value = _state.value.copy(
                        isPlaying = false,
                        isBuffering = false,
                        isEnded = true,
                        positionMs = if (_state.value.durationMs > 0L) {
                            _state.value.durationMs
                        } else {
                            _state.value.positionMs
                        },
                    )
                }
                mp.setOnErrorListener { _, what, extra ->
                    prepared = false
                    ended = false
                    _state.value = _state.value.copy(
                        isPreparing = false,
                        isBuffering = false,
                        isPlaying = false,
                        isEnded = false,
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
        if (ended) {
            seekTo(0L)
            setPaused(false)
            return true
        }
        if (!prepared) {
            // 准备完成前先记下意图，onPrepared 时兑现
            pendingPaused = !pendingPaused
            _state.value = _state.value.copy(isPlaying = !pendingPaused)
            return !pendingPaused
        }
        val nextPlaying = !_state.value.isPlaying
        pendingPaused = !nextPlaying
        _state.value = _state.value.copy(isPlaying = nextPlaying)
        mainHandler.post {
            val p = player ?: return@post
            if (!prepared) return@post
            runCatching { if (nextPlaying) p.start() else p.pause() }
        }
        return nextPlaying
    }

    override fun setPaused(paused: Boolean) {
        pendingPaused = paused
        _state.value = _state.value.copy(isPlaying = !paused && !ended)
        mainHandler.post {
            val p = player ?: return@post
            if (!prepared) return@post
            runCatching { if (paused) p.pause() else p.start() }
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
            if (!prepared) {
                // 准备完成前 seek 先记下，onPrepared 时兑现
                pendingSeekMs = clamped
                return@post
            }
            val p = player ?: return@post
            runCatching { p.seekTo(clamped, MediaPlayer.SEEK_CLOSEST) }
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
