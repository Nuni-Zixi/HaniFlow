package com.haniglass.app.ui.glass

import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastCoerceIn

/**
 * 全局果冻弹跳弹簧曲线（参考 iOS 26 / Kyant0 Liquid Glass 物理参数）。
 */
object LiquidSprings {
    val JellyBounce = spring<Float>(
        dampingRatio = 0.48f,
        stiffness = 420f,
    )
    val SoftJelly = spring<Float>(
        dampingRatio = 0.56f,
        stiffness = 340f,
    )
    val TabSlide = spring<Float>(
        dampingRatio = 0.62f,
        stiffness = 360f,
    )
    val IconPop = spring<Float>(
        dampingRatio = Spring.DampingRatioMediumBouncy,
        stiffness = 520f,
    )
}

private const val TOUCH_GLOW_AGSL = """
    uniform float2 size;
    layout(color) uniform half4 color;
    uniform float radius;
    uniform float2 position;

    half4 main(float2 coord) {
        float dist = distance(coord, position);
        float intensity = smoothstep(radius, radius * 0.25, dist);
        return color * (intensity * intensity);
    }
"""

/**
 * 通用果冻按压修饰器（适用于卡片、列表项、圆形/胶囊液态玻璃按钮）：
 * - 按下时产生非对称果冻挤压（微缩/微膨），松手时带弹性回弹；
 * - 触控镜面光斑严格按 [clipShape] 裁切，彻底消除点击后外部淡色方框闪一下的问题；
 * - 不消费滚动手势，保证 LazyColumn / LazyVerticalGrid / HorizontalPager 滑动顺滑。
 */
fun Modifier.jellyClickable(
    enabled: Boolean = true,
    isGlassExpand: Boolean = false,
    clipShape: Shape? = null,
    onClick: () -> Unit,
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val effectiveShape = clipShape ?: if (isGlassExpand) CircleShape else RoundedCornerShape(22.dp)

    var touchPos by remember { mutableStateOf(Offset.Unspecified) }
    val glowAlpha = remember { Animatable(0f) }

    LaunchedEffect(pressed, enabled) {
        if (!enabled) {
            glowAlpha.snapTo(0f)
        } else if (pressed) {
            glowAlpha.animateTo(1f, spring(dampingRatio = 0.78f, stiffness = 540f))
        } else {
            glowAlpha.animateTo(0f, spring(dampingRatio = 0.85f, stiffness = 360f))
        }
    }

    val targetScaleX = when {
        !enabled || !pressed -> 1f
        isGlassExpand -> 1.042f
        else -> 0.970f
    }
    val targetScaleY = when {
        !enabled || !pressed -> 1f
        isGlassExpand -> 0.958f
        else -> 0.954f
    }

    val scaleX by animateFloatAsState(
        targetValue = targetScaleX,
        animationSpec = LiquidSprings.JellyBounce,
        label = "jelly_sx",
    )
    val scaleY by animateFloatAsState(
        targetValue = targetScaleY,
        animationSpec = LiquidSprings.JellyBounce,
        label = "jelly_sy",
    )

    val agslShader = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            RuntimeShader(TOUCH_GLOW_AGSL)
        } else {
            null
        }
    }

    val touchTracker = if (enabled) {
        Modifier.pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                touchPos = down.position
                val up = waitForUpOrCancellation(pass = PointerEventPass.Initial)
                if (up != null) {
                    touchPos = up.position
                }
            }
        }
    } else {
        Modifier
    }

    this
        .graphicsLayer {
            this.scaleX = scaleX
            this.scaleY = scaleY
        }
        .then(touchTracker)
        .clickable(
            enabled = enabled,
            interactionSource = interactionSource,
            indication = null,
            onClick = onClick,
        )
        .drawWithContent {
            drawContent()
            val alpha = glowAlpha.value
            if (enabled && alpha > 0.01f) {
                val outline = effectiveShape.createOutline(size, layoutDirection, this)
                val clipPath = Path().apply {
                    when (outline) {
                        is Outline.Rectangle -> addRect(outline.rect)
                        is Outline.Rounded -> addRoundRect(outline.roundRect)
                        is Outline.Generic -> addPath(outline.path)
                    }
                }
                val center = if (touchPos == Offset.Unspecified) {
                    Offset(size.width * 0.5f, size.height * 0.5f)
                } else {
                    Offset(
                        touchPos.x.fastCoerceIn(0f, size.width),
                        touchPos.y.fastCoerceIn(0f, size.height),
                    )
                }
                val radius = (size.maxDimension * 0.72f).coerceAtLeast(44f)
                clipPath(clipPath) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && agslShader != null) {
                        agslShader.setFloatUniform("size", size.width, size.height)
                        agslShader.setColorUniform("color", Color.White.copy(alpha = 0.14f * alpha).toArgb())
                        agslShader.setFloatUniform("radius", radius)
                        agslShader.setFloatUniform("position", center.x, center.y)
                        drawRect(ShaderBrush(agslShader), blendMode = BlendMode.Plus)
                    } else {
                        drawRect(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.14f * alpha),
                                    Color.Transparent,
                                ),
                                center = center,
                                radius = radius,
                            ),
                            blendMode = BlendMode.Plus,
                        )
                    }
                }
            }
        }
}

/**
 * 图标或按钮在状态切换时的果冻弹性弹出动效。
 */
@Composable
fun rememberJellyPulseScale(triggerKey: Any): Float {
    val anim = remember { Animatable(1f) }
    var initialized by remember { mutableStateOf(false) }

    LaunchedEffect(triggerKey) {
        if (!initialized) {
            initialized = true
            return@LaunchedEffect
        }
        anim.snapTo(0.80f)
        anim.animateTo(1f, LiquidSprings.IconPop)
    }
    return anim.value
}
