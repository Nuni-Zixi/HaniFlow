package com.haniglass.app.player

import android.content.Context
import android.view.Surface
import com.haniglass.app.data.AppPrefs
import com.haniglass.app.data.FrameSyncMode
import com.haniglass.app.data.HanimeNetwork
import com.haniglass.app.data.PlayerCore
import com.haniglass.app.data.VideoLayoutMode
import kotlinx.coroutines.flow.StateFlow

/**
 * 统一多内核播放器抽象接口（libmpv / Media3 ExoPlayer / Android 系统 MediaPlayer）。
 */
interface VideoPlayerEngine {
    val core: PlayerCore
    val state: StateFlow<PlayerState>

    fun prepare(url: String, headers: Map<String, String>, startPositionMs: Long = 0L)
    fun attachSurface(surface: Surface, width: Int, height: Int)
    fun onSurfaceSizeChanged(width: Int, height: Int, force: Boolean = false)
    fun detachSurface()

    fun togglePlayPause(): Boolean
    fun setPaused(paused: Boolean)
    fun seekTo(positionMs: Long)
    fun seekRelative(deltaMs: Long)
    fun setSpeed(speed: Float)

    fun setLayoutMode(mode: VideoLayoutMode) {}
    fun setZoomAndPan(zoomScale: Float, panX: Float, panY: Float) {}
    fun applyFrameSyncMode(mode: FrameSyncMode) {}
    fun applyHwdec(hwdecMode: String) {}
    fun injectCurrentAnime4KShaders() {}
    fun captureVideoFrameToFile(destPath: String, onDone: (Boolean) -> Unit) {
        onDone(false)
    }

    fun release()

    companion object {
        fun create(
            core: PlayerCore,
            context: Context,
            prefs: AppPrefs,
            network: HanimeNetwork,
            pluginManager: Anime4KPluginManager,
        ): VideoPlayerEngine = when (core) {
            PlayerCore.MPV -> MpvPlayerEngine(context, prefs, pluginManager)
            PlayerCore.EXOPLAYER -> ExoPlayerEngine(context, prefs, network)
            PlayerCore.SYSTEM -> SystemMediaPlayerEngine(context, prefs)
        }
    }
}
