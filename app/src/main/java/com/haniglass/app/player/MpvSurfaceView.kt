package com.haniglass.app.player

import android.view.SurfaceHolder
import android.view.SurfaceView
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.viewinterop.AndroidView
import com.haniglass.app.data.PlayerCore
import com.haniglass.app.data.VideoLayoutMode

/**
 * 统一多内核原生 SurfaceView 渲染层：
 * - 采用 Android 原生 SurfaceView + SurfaceHolder.Callback，在竖屏/横屏旋转时由硬件合成器原子级更新缓冲尺寸，
 *   并强制同步 libmpv `android-surface-size`，彻底根治竖屏切横屏画面缩在右下角不完整的 bug；
 * - 对 libmpv 使用原生 panscan/keepaspect/video-zoom/video-pan 渲染；
 * - 对 Media3 ExoPlayer 与 System MediaPlayer 使用精准比例布局（适应/裁切/拉伸/16:9/4:3）与双指缩放/平移。
 */
@Composable
fun PlayerSurfaceView(
    engine: VideoPlayerEngine,
    videoWidth: Int,
    videoHeight: Int,
    layoutMode: VideoLayoutMode,
    zoomScale: Float,
    panX: Float,
    panY: Float,
    modifier: Modifier = Modifier,
    onSurfaceViewReady: (SurfaceView?) -> Unit = {},
) {
    val density = LocalDensity.current
    val isMpv = engine.core == PlayerCore.MPV

    LaunchedEffect(engine, layoutMode) {
        if (isMpv) {
            engine.setLayoutMode(layoutMode)
        }
    }

    LaunchedEffect(engine, zoomScale, panX, panY) {
        if (isMpv) {
            engine.setZoomAndPan(zoomScale, panX, panY)
        }
    }

    BoxWithConstraints(
        modifier = modifier.clipToBounds(),
        contentAlignment = Alignment.Center,
    ) {
        val boxW = constraints.maxWidth.coerceAtLeast(1)
        val boxH = constraints.maxHeight.coerceAtLeast(1)

        // MPV 直接铺满容器并由内部 GL/EGL 精准处理比例与缩放；ExoPlayer / System 按比例精准计算 Surface 尺寸
        val surfaceModifier = if (isMpv) {
            Modifier.fillMaxSize()
        } else {
            val naturalRatio = if (videoWidth > 0 && videoHeight > 0) {
                videoWidth.toFloat() / videoHeight.toFloat()
            } else {
                16f / 9f
            }
            val targetRatio = when (layoutMode) {
                VideoLayoutMode.RATIO_16_9 -> 16f / 9f
                VideoLayoutMode.RATIO_4_3 -> 4f / 3f
                else -> naturalRatio
            }
            val boxRatio = boxW.toFloat() / boxH.toFloat()
            val (wPx, hPx) = when (layoutMode) {
                VideoLayoutMode.STRETCH -> boxW.toFloat() to boxH.toFloat()
                VideoLayoutMode.CROP -> {
                    if (targetRatio > boxRatio) {
                        (boxH * targetRatio) to boxH.toFloat()
                    } else {
                        boxW.toFloat() to (boxW / targetRatio)
                    }
                }
                else -> {
                    if (targetRatio > boxRatio) {
                        boxW.toFloat() to (boxW / targetRatio)
                    } else {
                        (boxH * targetRatio) to boxH.toFloat()
                    }
                }
            }
            val wDp = with(density) { (wPx * zoomScale).toDp() }
            val hDp = with(density) { (hPx * zoomScale).toDp() }
            Modifier
                .requiredSize(width = wDp, height = hDp)
                .graphicsLayer {
                    translationX = panX * boxW
                    translationY = panY * boxH
                }
        }

        var attachedSurfaceView by remember(engine) { mutableStateOf<SurfaceView?>(null) }

        // 每次容器尺寸发生显著变化（例如竖屏 <-> 横屏切换），主动推送最新尺寸给 MPV，杜绝尺寸滞后
        LaunchedEffect(engine, boxW, boxH, attachedSurfaceView) {
            val sv = attachedSurfaceView
            if (isMpv && sv != null && sv.holder.surface?.isValid == true) {
                engine.onSurfaceSizeChanged(boxW, boxH, force = true)
            }
        }

        AndroidView(
            modifier = surfaceModifier,
            factory = { ctx ->
                SurfaceView(ctx).apply {
                    holder.addCallback(object : SurfaceHolder.Callback {
                        override fun surfaceCreated(holder: SurfaceHolder) {
                            val w = width.takeIf { it > 0 } ?: boxW
                            val h = height.takeIf { it > 0 } ?: boxH
                            engine.attachSurface(holder.surface, w, h)
                        }

                        override fun surfaceChanged(
                            holder: SurfaceHolder,
                            format: Int,
                            width: Int,
                            height: Int,
                        ) {
                            engine.onSurfaceSizeChanged(width, height, force = true)
                        }

                        override fun surfaceDestroyed(holder: SurfaceHolder) {
                            engine.detachSurface()
                        }
                    })
                    attachedSurfaceView = this
                    onSurfaceViewReady(this)
                }
            },
            update = { view ->
                attachedSurfaceView = view
                onSurfaceViewReady(view)
                if (isMpv && view.width > 0 && view.height > 0 && view.holder.surface?.isValid == true) {
                    engine.onSurfaceSizeChanged(view.width, view.height, force = false)
                }
            },
        )
    }
}
