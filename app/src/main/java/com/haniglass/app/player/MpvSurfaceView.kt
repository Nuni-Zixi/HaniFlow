package com.haniglass.app.player

import android.graphics.SurfaceTexture
import android.view.TextureView
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView

/**
 * 可移动的 MPV TextureView 渲染层：
 * 保留底层 [SurfaceTexture]，在竖屏内嵌与横屏全屏之间切换时零重建、不中断播放。
 */
@Composable
fun rememberMovableMpvSurface(
    engine: MpvPlayerEngine,
): @Composable (Modifier) -> Unit {
    return remember(engine) {
        var savedTexture: SurfaceTexture? = null
        movableContentOf { modifier: Modifier ->
            Box(modifier = modifier) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        TextureView(ctx).apply {
                            isOpaque = true
                            surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                                override fun onSurfaceTextureAvailable(
                                    surface: SurfaceTexture,
                                    width: Int,
                                    height: Int,
                                ) {
                                    val cached = savedTexture
                                    if (cached == null) {
                                        savedTexture = surface
                                        engine.attachSurfaceTexture(surface)
                                    } else if (cached !== surface) {
                                        setSurfaceTexture(cached)
                                    }
                                    engine.onSurfaceSizeChanged(width, height)
                                }

                                override fun onSurfaceTextureSizeChanged(
                                    surface: SurfaceTexture,
                                    width: Int,
                                    height: Int,
                                ) {
                                    engine.onSurfaceSizeChanged(width, height)
                                }

                                override fun onSurfaceTextureDestroyed(
                                    surface: SurfaceTexture,
                                ): Boolean {
                                    // 返回 false 保留纹理，避免全屏切换重建
                                    return false
                                }

                                override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit
                            }
                        }
                    },
                )
            }
        }
    }
}
