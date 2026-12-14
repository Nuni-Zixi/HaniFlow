package com.haniglass.app.ui.glass

import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

/**
 * 单 Pass AGSL 液态玻璃折射/菲涅尔高光着色器（Android 13+ / API 33+）。
 * 不依赖高成本逐帧后处理模糊，仅用极低开销的解析几何折射与边缘色散模拟 iOS 26 / VisionOS 液态玻璃质感。
 */
private const val LIQUID_GLASS_AGSL = """
    uniform float2 resolution;
    uniform float4 tintColor;
    uniform float4 accentColor;
    uniform float intensity;

    half4 main(float2 fragCoord) {
        float2 uv = fragCoord / max(resolution, float2(1.0, 1.0));
        // 顶部柔和焦散带
        float topSheen = smoothstep(0.45, 0.0, uv.y) * 0.14 * intensity;
        // 对角液态反射光泽
        float diag = abs((uv.x * 0.72 + uv.y * 0.28) - 0.32);
        float streak = smoothstep(0.28, 0.0, diag) * 0.09 * intensity;
        // 边缘菲涅尔折射亮边
        float edgeX = min(uv.x, 1.0 - uv.x);
        float edgeY = min(uv.y, 1.0 - uv.y);
        float edge = 1.0 - smoothstep(0.0, 0.14, min(edgeX, edgeY));
        float3 col = tintColor.rgb + accentColor.rgb * (edge * 0.22 + streak * 0.5) + float3(1.0) * (topSheen + streak);
        float alpha = clamp(tintColor.a + topSheen * 0.55 + edge * 0.12, 0.0, 0.92);
        return half4(col, alpha);
    }
"""

/**
 * 全局液态玻璃环境光背景。
 * 仅在根布局绘制一次，所有滚动界面共享同一背景，极大降低 GPU 过度绘制。
 */
@Composable
fun LiquidGlassBackdrop(
    modifier: Modifier = Modifier,
) {
    val config = LocalGlassConfig.current
    val accent = config.accent

    val phase: Float = if (config.animateBackdrop && config.quality != LiquidGlassQuality.ECO) {
        val transition = rememberInfiniteTransition(label = "glass_ambient")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = (Math.PI * 2.0).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 22000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "phase",
        )
        value
    } else {
        0.35f
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(accent.baseBg),
    ) {
        val w = size.width
        val h = size.height
        val dx = cos(phase) * w * 0.05f
        val dy = sin(phase) * h * 0.04f

        // 顶部主光球
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(accent.orbA.copy(alpha = 0.62f), Color.Transparent),
                center = Offset(w * 0.18f + dx, h * 0.12f + dy),
                radius = w * 0.85f,
            ),
            radius = w * 0.85f,
            center = Offset(w * 0.18f + dx, h * 0.12f + dy),
        )

        // 右中辅光球
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(accent.orbB.copy(alpha = 0.55f), Color.Transparent),
                center = Offset(w * 0.86f - dx, h * 0.44f - dy),
                radius = w * 0.80f,
            ),
            radius = w * 0.80f,
            center = Offset(w * 0.86f - dx, h * 0.44f - dy),
        )

        // 底部微光球
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(accent.orbC.copy(alpha = 0.50f), Color.Transparent),
                center = Offset(w * 0.35f + dy, h * 0.88f),
                radius = w * 0.78f,
            ),
            radius = w * 0.78f,
            center = Offset(w * 0.35f + dy, h * 0.88f),
        )
    }
}

/**
 * 核心液态玻璃容器：
 * - 自动按 [GlassConfig.quality] 选择 AGSL 液态着色器 / 轻量多层高光玻璃
 * - 包含顶部内反光焦散与 45° 菲涅尔高光边框
 */
@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22.dp),
    elevated: Boolean = false,
    tint: Color? = null,
    borderAlpha: Float = 0.34f,
    useShader: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    val config = LocalGlassConfig.current
    val baseAlpha = if (elevated) (config.glassAlpha + 0.10f).coerceAtMost(0.46f) else config.glassAlpha
    val surfaceTint = tint ?: Color(0xFF141C30).copy(alpha = if (elevated) 0.68f else 0.44f)
    val accentColor = config.accent.primary
    val useAgsl = useShader &&
        config.quality == LiquidGlassQuality.ULTRA_AGSL &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    val rimBrush = remember(borderAlpha, accentColor) {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = borderAlpha * 1.35f),
                accentColor.copy(alpha = borderAlpha * 0.55f),
                Color.White.copy(alpha = borderAlpha * 0.22f),
                Color.White.copy(alpha = borderAlpha * 0.75f),
            ),
        )
    }

    val sheenBrush = remember(baseAlpha) {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = baseAlpha * 1.25f),
                Color.White.copy(alpha = baseAlpha * 0.28f),
                Color.Transparent,
                Color.Black.copy(alpha = 0.12f),
            ),
        )
    }

    val glassModifier = if (useAgsl && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Modifier.drawWithCache {
            val shader = RuntimeShader(LIQUID_GLASS_AGSL)
            shader.setFloatUniform("resolution", size.width, size.height)
            shader.setFloatUniform(
                "tintColor",
                surfaceTint.red,
                surfaceTint.green,
                surfaceTint.blue,
                surfaceTint.alpha,
            )
            shader.setFloatUniform(
                "accentColor",
                accentColor.red,
                accentColor.green,
                accentColor.blue,
                1f,
            )
            shader.setFloatUniform("intensity", if (elevated) 1.15f else 0.85f)
            val brush = ShaderBrush(shader)
            onDrawBehind {
                drawRect(brush = brush)
            }
        }
    } else {
        Modifier
            .background(surfaceTint)
            .background(sheenBrush)
    }

    Box(
        modifier = modifier
            .clip(shape)
            .then(glassModifier)
            .border(width = 1.dp, brush = rimBrush, shape = shape),
        content = content,
    )
}

/**
 * 面向 LazyGrid / LazyColumn 优化的零模糊晶透玻璃卡片：
 * 无 RuntimeShader 切换开销，保证高刷列表满帧滚动。
 */
@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 18.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val shape = RoundedCornerShape(cornerRadius)
    val config = LocalGlassConfig.current
    val clickMod = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier

    val borderBrush = remember(config.accent) {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.34f),
                config.accent.primary.copy(alpha = 0.18f),
                Color.White.copy(alpha = 0.08f),
                Color.White.copy(alpha = 0.22f),
            ),
        )
    }

    Box(
        modifier = modifier
            .clip(shape)
            .then(clickMod)
            .drawBehind {
                drawRoundRect(
                    color = Color(0x66121A2E),
                    cornerRadius = CornerRadius(cornerRadius.toPx(), cornerRadius.toPx()),
                )
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = config.glassAlpha * 0.9f),
                            Color.Transparent,
                        ),
                    ),
                    cornerRadius = CornerRadius(cornerRadius.toPx(), cornerRadius.toPx()),
                )
            }
            .border(1.dp, borderBrush, shape),
        content = content,
    )
}

/**
 * 悬浮液态胶囊（用于底部导航栏、顶栏搜索胶囊、播放器悬浮栏）。
 */
@Composable
fun LiquidGlassCapsule(
    modifier: Modifier = Modifier,
    elevated: Boolean = true,
    tint: Color? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    LiquidGlassSurface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        elevated = elevated,
        tint = tint ?: Color(0xB80E1526),
        borderAlpha = 0.42f,
        useShader = true,
        content = content,
    )
}

@Composable
fun LiquidGlassIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    tint: Color = Color.White,
    highlighted: Boolean = false,
) {
    val accent = LocalGlassConfig.current.accent.primary
    LiquidGlassSurface(
        modifier = modifier
            .size(size)
            .clickable(onClick = onClick),
        shape = CircleShape,
        elevated = highlighted,
        tint = if (highlighted) accent.copy(alpha = 0.28f) else Color(0x66121A2E),
        borderAlpha = if (highlighted) 0.55f else 0.32f,
        useShader = false,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (highlighted) accent else tint,
            modifier = Modifier
                .align(Alignment.Center)
                .size(20.dp),
        )
    }
}

@Composable
fun LiquidGlassChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
) {
    val accent = LocalGlassConfig.current.accent.primary
    val interaction = remember { MutableInteractionSource() }
    LiquidGlassSurface(
        modifier = modifier
            .defaultMinSize(minHeight = 34.dp)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        shape = RoundedCornerShape(999.dp),
        elevated = selected,
        tint = if (selected) accent.copy(alpha = 0.28f) else Color(0x52121A2E),
        borderAlpha = if (selected) 0.65f else 0.28f,
        useShader = false,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = if (selected) accent else Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(15.dp),
                )
                Spacer(Modifier.width(6.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (selected) Color.White else Color.White.copy(alpha = 0.85f),
            )
        }
    }
}

@Composable
fun LiquidGlassSectionHeader(
    title: String,
    actionText: String? = null,
    onActionClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val accent = LocalGlassConfig.current.accent.primary
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(width = 4.dp, height = 16.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.verticalGradient(
                            listOf(accent, LocalGlassConfig.current.accent.secondary),
                        ),
                    ),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
            )
        }
        if (actionText != null && onActionClick != null) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .clickable(onClick = onActionClick)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = actionText,
                    style = MaterialTheme.typography.labelMedium,
                    color = accent,
                )
                Spacer(Modifier.width(2.dp))
                Icon(
                    imageVector = GlassIcons.ChevronRight,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}
