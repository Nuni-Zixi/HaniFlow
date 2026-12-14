package com.haniglass.app.ui.glass

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow

/**
 * 全局完整版真实光学液态玻璃容器（Kyant0/AndroidLiquidGlass）：
 * 无档位阉割、无实色贴图边框，始终运行完整光学管线：
 * `vibrancy + blur + lens(refraction, depthEffect = true, chromaticAberration = true) + Highlight.Default + Shadow.Default`。
 */
@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22.dp),
    backdrop: Backdrop? = LocalBackdrop.current,
    elevated: Boolean = true,
    tint: Color? = null,
    refractionHeight: Dp = 14.dp,
    refractionAmount: Dp = 24.dp,
    blurRadius: Dp = 6.dp,
    innerGlow: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    val isDark = LocalIsDarkTheme.current

    // 通透低不透明度洗色（参考视频中的晶透液态质感，让折射与高光自然显现）
    val defaultWash = if (isDark) {
        Color(0xFF141822).copy(alpha = if (elevated) 0.36f else 0.26f)
    } else {
        Color(0xFFFAFAFA).copy(alpha = if (elevated) 0.42f else 0.32f)
    }
    val surfaceWash = tint ?: defaultWash

    if (backdrop != null) {
        val shadow = if (elevated) {
            Shadow(
                radius = 18.dp,
                color = Color.Black.copy(alpha = if (isDark) 0.28f else 0.09f),
            )
        } else {
            Shadow(
                radius = 10.dp,
                color = Color.Black.copy(alpha = if (isDark) 0.20f else 0.06f),
            )
        }
        val inner = if (innerGlow) {
            InnerShadow(
                radius = 8.dp,
                color = Color.Black.copy(alpha = if (isDark) 0.22f else 0.08f),
            )
        } else {
            null
        }

        Box(
            modifier = modifier.drawBackdrop(
                backdrop = backdrop,
                shape = { shape },
                effects = {
                    vibrancy()
                    if (blurRadius > 0.dp) {
                        blur(blurRadius.toPx())
                    }
                    lens(
                        refractionHeight = refractionHeight.toPx(),
                        refractionAmount = refractionAmount.toPx(),
                        depthEffect = true,
                        chromaticAberration = true,
                    )
                },
                highlight = { Highlight.Default },
                shadow = { shadow },
                innerShadow = inner?.let { s -> { s } },
                onDrawSurface = {
                    drawRect(surfaceWash)
                },
            ),
            content = content,
        )
    } else {
        // 极端兜底（理论上根部 LocalBackdrop 始终存在，不会走这里）
        Box(
            modifier = modifier
                .clip(shape)
                .background(surfaceWash),
            content = content,
        )
    }
}

/**
 * 全局真实液态玻璃卡片：始终采样底层莫奈光学画布（或指定 backdrop），带完整透镜折射、自然高光与柔和投影，无实色贴图。
 */
@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 20.dp,
    backdrop: Backdrop? = LocalBackdrop.current,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val clickMod = if (onClick != null) {
        Modifier.jellyClickable(isGlassExpand = false, onClick = onClick)
    } else {
        Modifier
    }

    LiquidGlassSurface(
        modifier = modifier.then(clickMod),
        shape = RoundedCornerShape(cornerRadius),
        backdrop = backdrop,
        elevated = false,
        refractionHeight = 12.dp,
        refractionAmount = 20.dp,
        blurRadius = 6.dp,
        content = content,
    )
}

/**
 * 悬浮真实液态玻璃胶囊（顶栏、底部导航、播放器 HUD、操作胶囊按钮），完整光学折射 + 按压果冻弹性。
 */
@Composable
fun LiquidGlassCapsule(
    modifier: Modifier = Modifier,
    backdrop: Backdrop? = LocalBackdrop.current,
    elevated: Boolean = true,
    tint: Color? = null,
    refractionHeight: Dp = 14.dp,
    refractionAmount: Dp = 24.dp,
    blurRadius: Dp = 7.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val clickMod = if (onClick != null) {
        Modifier.jellyClickable(isGlassExpand = true, onClick = onClick)
    } else {
        Modifier
    }
    LiquidGlassSurface(
        modifier = modifier.then(clickMod),
        shape = CircleShape,
        backdrop = backdrop,
        elevated = elevated,
        tint = tint,
        refractionHeight = refractionHeight,
        refractionAmount = refractionAmount,
        blurRadius = blurRadius,
        content = content,
    )
}

@Composable
fun LiquidGlassIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    backdrop: Backdrop? = LocalBackdrop.current,
    size: Dp = 40.dp,
    tint: Color? = null,
    highlighted: Boolean = false,
    forceDarkSurface: Boolean = false,
) {
    val cs = MaterialTheme.colorScheme
    val isDark = LocalIsDarkTheme.current
    val pulseScale = rememberJellyPulseScale(highlighted)

    val iconTint by animateColorAsState(
        targetValue = tint ?: when {
            highlighted -> cs.primary
            forceDarkSurface -> Color.White
            else -> cs.onSurface
        },
        animationSpec = spring(stiffness = 400f),
        label = "icon_tint",
    )
    val washTint = when {
        highlighted -> cs.primaryContainer.copy(alpha = if (isDark) 0.42f else 0.50f)
        forceDarkSurface -> Color(0x4D0D111A)
        else -> null
    }

    LiquidGlassSurface(
        modifier = modifier
            .size(size)
            .jellyClickable(isGlassExpand = true, onClick = onClick),
        shape = CircleShape,
        backdrop = backdrop,
        elevated = highlighted,
        tint = washTint,
        refractionHeight = 10.dp,
        refractionAmount = 18.dp,
        blurRadius = 5.dp,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = iconTint,
            modifier = Modifier
                .align(Alignment.Center)
                .size(20.dp)
                .graphicsLayer {
                    scaleX = pulseScale
                    scaleY = pulseScale
                },
        )
    }
}

@Composable
fun LiquidGlassChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    backdrop: Backdrop? = LocalBackdrop.current,
    leadingIcon: ImageVector? = null,
    forceDarkSurface: Boolean = false,
) {
    val cs = MaterialTheme.colorScheme
    val isDark = LocalIsDarkTheme.current

    val targetTint = when {
        selected -> cs.primaryContainer.copy(alpha = if (isDark) 0.46f else 0.56f)
        forceDarkSurface -> Color(0x4D0D111A)
        else -> if (isDark) Color(0xFF161B26).copy(alpha = 0.34f) else Color(0xFFFAFAFA).copy(alpha = 0.38f)
    }
    val animatedTint by animateColorAsState(
        targetValue = targetTint,
        animationSpec = spring(stiffness = 400f),
        label = "chip_tint",
    )
    val contentColor by animateColorAsState(
        targetValue = when {
            selected -> cs.onPrimaryContainer
            forceDarkSurface -> Color.White
            else -> cs.onSurface
        },
        animationSpec = spring(stiffness = 400f),
        label = "chip_text",
    )

    LiquidGlassSurface(
        modifier = modifier
            .defaultMinSize(minHeight = 36.dp)
            .jellyClickable(isGlassExpand = true, onClick = onClick),
        shape = CircleShape,
        backdrop = backdrop,
        elevated = selected,
        tint = animatedTint,
        refractionHeight = 10.dp,
        refractionAmount = 18.dp,
        blurRadius = 5.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 15.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = if (selected) cs.primary else contentColor.copy(alpha = 0.85f),
                    modifier = Modifier.size(15.dp),
                )
                Spacer(Modifier.width(6.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = contentColor,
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
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(width = 4.dp, height = 16.dp)
                    .clip(CircleShape)
                    .background(cs.primary),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = cs.onBackground,
            )
        }
        if (actionText != null && onActionClick != null) {
            LiquidGlassCapsule(
                onClick = onActionClick,
                elevated = false,
                refractionHeight = 7.dp,
                refractionAmount = 12.dp,
                blurRadius = 4.dp,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = actionText,
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.primary,
                    )
                    Spacer(Modifier.width(2.dp))
                    Icon(
                        imageVector = GlassIcons.ChevronRight,
                        contentDescription = null,
                        tint = cs.primary,
                        modifier = Modifier.size(13.dp),
                    )
                }
            }
        }
    }
}
