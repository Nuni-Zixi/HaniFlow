package com.haniglass.app.ui.glass

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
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
import com.kyant.backdrop.shadow.Shadow

/**
 * 真实光学液态玻璃容器（基于 Kyant0/AndroidLiquidGlass Backdrop）：
 * - 当 [backdrop] 可用时，实时采样背后滚动画面并执行 `vibrancy + blur + lens` 物理折射、色散、方向高光与柔和投影；
 * - 当容器处于无背景采集层内部（[backdrop] == null）时，自动回退为干净的 Material You 莫奈表面，避免递归采集。
 */
@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22.dp),
    backdrop: Backdrop? = LocalBackdrop.current,
    elevated: Boolean = true,
    tint: Color? = null,
    refractionHeight: Dp = 14.dp,
    refractionAmount: Dp = 26.dp,
    blurRadius: Dp = 4.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    val config = LocalGlassConfig.current
    val isDark = LocalIsDarkTheme.current
    val cs = MaterialTheme.colorScheme

    val defaultGlassTint = if (isDark) {
        cs.surface.copy(alpha = if (elevated) 0.42f else 0.28f)
    } else {
        Color.White.copy(alpha = if (elevated) 0.48f else 0.34f)
    }
    val surfaceWash = tint ?: defaultGlassTint

    if (backdrop != null) {
        val highlight = if (config.quality == LiquidGlassQuality.ECO) {
            Highlight.Plain
        } else {
            Highlight.Default
        }
        val shadow = if (elevated) Shadow.Default else null

        Box(
            modifier = modifier.drawBackdrop(
                backdrop = backdrop,
                shape = { shape },
                effects = {
                    vibrancy()
                    when (config.quality) {
                        LiquidGlassQuality.FULL -> {
                            blur(blurRadius.toPx())
                            lens(
                                refractionHeight = refractionHeight.toPx(),
                                refractionAmount = refractionAmount.toPx(),
                                depthEffect = true,
                                chromaticAberration = true,
                            )
                        }
                        LiquidGlassQuality.BALANCED -> {
                            blur((blurRadius * 0.85f).toPx())
                            lens(
                                refractionHeight = (refractionHeight * 0.75f).toPx(),
                                refractionAmount = (refractionAmount * 0.7f).toPx(),
                                depthEffect = false,
                                chromaticAberration = false,
                            )
                        }
                        LiquidGlassQuality.ECO -> {
                            blur((blurRadius * 2f).toPx())
                        }
                    }
                },
                highlight = { highlight },
                shadow = shadow?.let { s -> { s } },
                onDrawSurface = {
                    drawRect(surfaceWash)
                },
            ),
            content = content,
        )
    } else {
        val fallbackBg = tint ?: cs.surfaceContainer
        Box(
            modifier = modifier
                .clip(shape)
                .background(fallbackBg)
                .border(
                    width = 0.8.dp,
                    color = cs.outlineVariant.copy(alpha = if (isDark) 0.5f else 0.7f),
                    shape = shape,
                ),
            content = content,
        )
    }
}

/**
 * 列表/网格内的高性能莫奈卡片（位于 layerBackdrop 内部被悬浮玻璃折射采样）。
 */
@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 18.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val shape = RoundedCornerShape(cornerRadius)
    val cs = MaterialTheme.colorScheme
    val isDark = LocalIsDarkTheme.current
    val clickMod = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier

    Box(
        modifier = modifier
            .clip(shape)
            .then(clickMod)
            .background(if (isDark) cs.surfaceContainerLow else cs.surfaceContainerLowest)
            .border(
                width = 0.8.dp,
                color = cs.outlineVariant.copy(alpha = if (isDark) 0.45f else 0.75f),
                shape = shape,
            ),
        content = content,
    )
}

/**
 * 悬浮真实液态玻璃胶囊（顶栏、底部导航、播放器 HUD 控件），带真实折射、色散、光影与按压弹性。
 */
@Composable
fun LiquidGlassCapsule(
    modifier: Modifier = Modifier,
    backdrop: Backdrop? = LocalBackdrop.current,
    elevated: Boolean = true,
    tint: Color? = null,
    refractionHeight: Dp = 12.dp,
    refractionAmount: Dp = 24.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    LiquidGlassSurface(
        modifier = modifier,
        shape = CircleShape,
        backdrop = backdrop,
        elevated = elevated,
        tint = tint,
        refractionHeight = refractionHeight,
        refractionAmount = refractionAmount,
        blurRadius = 3.5.dp,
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
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.93f else 1f,
        animationSpec = spring(stiffness = 500f),
        label = "glass_btn_scale",
    )

    val iconTint = tint ?: when {
        highlighted -> cs.primary
        forceDarkSurface -> Color.White
        else -> cs.onSurface
    }
    val washTint = when {
        highlighted -> cs.primaryContainer.copy(alpha = 0.55f)
        forceDarkSurface -> Color(0x6610141C)
        else -> null
    }

    LiquidGlassSurface(
        modifier = modifier
            .size(size * scale)
            .clip(CircleShape)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        shape = CircleShape,
        backdrop = backdrop,
        elevated = highlighted,
        tint = washTint,
        refractionHeight = 8.dp,
        refractionAmount = 16.dp,
        blurRadius = 2.5.dp,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = iconTint,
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
    backdrop: Backdrop? = LocalBackdrop.current,
    leadingIcon: ImageVector? = null,
    forceDarkSurface: Boolean = false,
) {
    val cs = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val chipTint = when {
        selected -> cs.primaryContainer.copy(alpha = if (backdrop != null) 0.65f else 0.92f)
        forceDarkSurface -> Color(0x55121620)
        else -> null
    }
    val contentColor = when {
        selected -> cs.onPrimaryContainer
        forceDarkSurface -> Color.White
        else -> cs.onSurface
    }

    LiquidGlassSurface(
        modifier = modifier
            .defaultMinSize(minHeight = 34.dp)
            .clip(CircleShape)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        shape = CircleShape,
        backdrop = backdrop,
        elevated = selected,
        tint = chipTint,
        refractionHeight = 8.dp,
        refractionAmount = 16.dp,
        blurRadius = 2.5.dp,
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
            .padding(horizontal = 16.dp, vertical = 8.dp),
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
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onActionClick)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = actionText,
                    style = MaterialTheme.typography.labelMedium,
                    color = cs.primary,
                )
                Spacer(Modifier.width(2.dp))
                Icon(
                    imageVector = GlassIcons.ChevronRight,
                    contentDescription = null,
                    tint = cs.primary,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}
