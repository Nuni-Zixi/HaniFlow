package com.haniglass.app.ui.glass

import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import kotlinx.coroutines.launch

/**
 * 全局 Q 弹果冻弹簧物理曲线（iOS 26 / Kyant0 Liquid Glass 质感）：
 * - 低阻尼高回弹，轻点与长按释放都能产生明显的 Q 弹果冻回震。
 */
object LiquidSprings {
    val JellyBounce = spring<Float>(
        dampingRatio = 0.62f,
        stiffness = 460f,
    )
    val JellyPress = spring<Float>(
        dampingRatio = 0.78f,
        stiffness = 860f,
    )
    val SoftJelly = spring<Float>(
        dampingRatio = 0.88f,
        stiffness = 420f,
    )
    val TabSlide = spring<Float>(
        dampingRatio = 0.74f,
        stiffness = 400f,
    )
    val IconPop = spring<Float>(
        dampingRatio = 0.64f,
        stiffness = 480f,
    )
    val NavBarJelly = spring<Float>(
        dampingRatio = 0.68f,
        stiffness = 420f,
    )
    val HeaderSmooth = spring<Float>(
        dampingRatio = 0.90f,
        stiffness = 420f,
    )
}

private const val TOUCH_GLOW_AGSL = """
    uniform float2 size;
    layout(color) uniform half4 color;
    uniform float radius;
    uniform float2 position;

    half4 main(float2 coord) {
        float dist = distance(coord, position);
        float intensity = smoothstep(radius, radius * 0.22, dist);
        return color * (intensity * intensity);
    }
"""

/**
 * 通用 Q 弹果冻按压修饰器（适用于全应用所有液态玻璃胶囊、按钮、芯片、卡片与列表行）：
 * - 按下时产生明显的各向异性液态挤压（横展纵压 / 立体回缩）；
 * - 即便是 40ms 的极速轻点，也会在点击瞬间补足一个果冻脉冲再以低阻尼弹簧回弹（Q 弹震动感）；
 * - 触控镜面光斑严格按 [clipShape] 裁切，彻底避免方形闪框；
 * - 不消费滚动手势，保证列表与横向翻页丝滑满帧。
 */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.jellyClickable(
    enabled: Boolean = true,
    isGlassExpand: Boolean = false,
    clipShape: Shape? = null,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit,
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val effectiveShape = clipShape ?: if (isGlassExpand) CircleShape else RoundedCornerShape(22.dp)
    val scope = rememberCoroutineScope()

    var touchPos by remember { mutableStateOf(Offset.Unspecified) }
    var tapBounceNonce by remember { mutableIntStateOf(0) }
    val glowAlpha = remember { Animatable(0f) }
    val animScaleX = remember { Animatable(1f) }
    val animScaleY = remember { Animatable(1f) }

    val pressScaleX = if (isGlassExpand) 1.045f else 0.97f
    val pressScaleY = if (isGlassExpand) 0.945f else 0.96f

    LaunchedEffect(pressed, enabled) {
        if (!enabled) {
            glowAlpha.snapTo(0f)
            animScaleX.snapTo(1f)
            animScaleY.snapTo(1f)
        } else if (pressed) {
            launch { glowAlpha.animateTo(1f, spring(dampingRatio = 0.78f, stiffness = 560f)) }
            launch { animScaleX.animateTo(pressScaleX, LiquidSprings.JellyPress) }
            launch { animScaleY.animateTo(pressScaleY, LiquidSprings.JellyPress) }
        } else {
            launch { glowAlpha.animateTo(0f, spring(dampingRatio = 0.85f, stiffness = 360f)) }
            launch { animScaleX.animateTo(1f, LiquidSprings.JellyBounce) }
            launch { animScaleY.animateTo(1f, LiquidSprings.JellyBounce) }
        }
    }

    // 极速轻点补偿：确保快速点击同样触发清晰可见的 Q 弹果冻回弹
    LaunchedEffect(tapBounceNonce) {
        if (tapBounceNonce == 0 || !enabled) return@LaunchedEffect
        val impulseX = if (isGlassExpand) 1.048f else 0.968f
        val impulseY = if (isGlassExpand) 0.945f else 0.962f
        launch {
            animScaleX.snapTo(impulseX)
            animScaleX.animateTo(1f, LiquidSprings.JellyBounce)
        }
        launch {
            animScaleY.snapTo(impulseY)
            animScaleY.animateTo(1f, LiquidSprings.JellyBounce)
        }
    }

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

    val clickModifier = if (onLongClick != null) {
        Modifier.combinedClickable(
            enabled = enabled,
            interactionSource = interactionSource,
            indication = null,
            onLongClick = {
                tapBounceNonce++
                scope.launch {
                    glowAlpha.snapTo(0.85f)
                    glowAlpha.animateTo(0f, spring(dampingRatio = 0.85f, stiffness = 340f))
                }
                onLongClick()
            },
            onClick = {
                tapBounceNonce++
                scope.launch {
                    glowAlpha.snapTo(0.85f)
                    glowAlpha.animateTo(0f, spring(dampingRatio = 0.85f, stiffness = 340f))
                }
                onClick()
            },
        )
    } else {
        Modifier.clickable(
            enabled = enabled,
            interactionSource = interactionSource,
            indication = null,
            onClick = {
                tapBounceNonce++
                scope.launch {
                    glowAlpha.snapTo(0.85f)
                    glowAlpha.animateTo(0f, spring(dampingRatio = 0.85f, stiffness = 340f))
                }
                onClick()
            },
        )
    }

    this
        .graphicsLayer {
            this.scaleX = animScaleX.value
            this.scaleY = animScaleY.value
        }
        .then(touchTracker)
        .then(clickModifier)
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
                val radius = (size.maxDimension * 0.78f).coerceAtLeast(48f)
                clipPath(clipPath) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && agslShader != null) {
                        agslShader.setFloatUniform("size", size.width, size.height)
                        agslShader.setColorUniform("color", Color.White.copy(alpha = 0.16f * alpha).toArgb())
                        agslShader.setFloatUniform("radius", radius)
                        agslShader.setFloatUniform("position", center.x, center.y)
                        drawRect(ShaderBrush(agslShader), blendMode = BlendMode.Plus)
                    } else {
                        drawRect(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.16f * alpha),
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
 * 纯展示型液态玻璃胶囊（无 onClick 跳转逻辑）的轻触 Q 弹果冻反馈：
 * 不消费点击或滚动事件，用户点按任何顶栏标题胶囊也能获得一致的 Q 弹回震。
 */
fun Modifier.jellyTouchFeedback(
    enabled: Boolean = true,
    isGlassExpand: Boolean = true,
): Modifier = composed {
    if (!enabled) return@composed this
    val scope = rememberCoroutineScope()
    val animScaleX = remember { Animatable(1f) }
    val animScaleY = remember { Animatable(1f) }
    val pressX = if (isGlassExpand) 1.075f else 0.96f
    val pressY = if (isGlassExpand) 0.90f else 0.94f

    this
        .graphicsLayer {
            scaleX = animScaleX.value
            scaleY = animScaleY.value
        }
        .pointerInput(Unit) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                scope.launch {
                    launch { animScaleX.animateTo(pressX, LiquidSprings.JellyPress) }
                    launch { animScaleY.animateTo(pressY, LiquidSprings.JellyPress) }
                }
                waitForUpOrCancellation(pass = PointerEventPass.Initial)
                scope.launch {
                    launch { animScaleX.animateTo(1f, LiquidSprings.JellyBounce) }
                    launch { animScaleY.animateTo(1f, LiquidSprings.JellyBounce) }
                }
            }
        }
}

/**
 * 图标或按钮在状态切换时的 Q 弹果冻弹出动效。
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
        anim.snapTo(0.74f)
        anim.animateTo(1f, LiquidSprings.IconPop)
    }
    return anim.value
}
