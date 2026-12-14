package com.haniglass.app.ui.glass

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
 * 真实光学液态玻璃容器（Kyant0/AndroidLiquidGlass）：
 * - 当传入真实 [backdrop] 时（悬浮顶栏、固定分类分裂胶囊、底部折射放大导航栏、播放器 HUD 等），
 *   运行完整 `vibrancy + blur + lens(depthEffect, chromaticAberration) + Highlight.Default + Shadow`；
 * - 当在滚动列表内部使用（[backdrop] == null）时，使用零离屏 Pass 的硬件合成晶透玻璃层，
 *   兼顾视觉统一与 120/144Hz 满帧低功耗运行。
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

    val defaultWash = if (isDark) {
        Color(0xFF151923).copy(alpha = if (elevated) 0.42f else 0.30f)
    } else {
        Color(0xFFFAFAFA).copy(alpha = if (elevated) 0.48f else 0.36f)
    }
    val surfaceWash = tint ?: defaultWash

    if (backdrop != null) {
        val shadow = if (elevated) {
            Shadow(
                radius = 16.dp,
                color = Color.Black.copy(alpha = if (isDark) 0.28f else 0.09f),
            )
        } else {
            Shadow(
                radius = 8.dp,
                color = Color.Black.copy(alpha = if (isDark) 0.18f else 0.05f),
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
        // 零离屏 Pass 的高性能晶透玻璃（用于滚动列表内部面板与卡片，避免 60+ 嵌套离屏渲染掉帧耗电）
        val glassGrad = remember(isDark, surfaceWash) {
            Brush.verticalGradient(
                colors = if (isDark) {
                    listOf(
                        Color.White.copy(alpha = 0.09f),
                        surfaceWash,
                        Color(0xFF0E121B).copy(alpha = 0.56f),
                    )
                } else {
                    listOf(
                        Color.White.copy(alpha = 0.72f),
                        surfaceWash,
                        Color.White.copy(alpha = 0.46f),
                    )
                },
            )
        }
        val rimBrush = remember(isDark) {
            Brush.linearGradient(
                colors = if (isDark) {
                    listOf(
                        Color.White.copy(alpha = 0.26f),
                        Color.White.copy(alpha = 0.06f),
                        Color.White.copy(alpha = 0.14f),
                    )
                } else {
                    listOf(
                        Color.White.copy(alpha = 0.92f),
                        Color.Black.copy(alpha = 0.06f),
                        Color.White.copy(alpha = 0.75f),
                    )
                },
            )
        }
        Box(
            modifier = modifier
                .shadow(
                    elevation = if (elevated) 6.dp else 2.dp,
                    shape = shape,
                    ambientColor = Color.Black.copy(alpha = if (isDark) 0.35f else 0.10f),
                    spotColor = Color.Black.copy(alpha = if (isDark) 0.35f else 0.10f),
                )
                .clip(shape)
                .background(glassGrad)
                .border(0.85.dp, rimBrush, shape),
            content = content,
        )
    }
}

/**
 * 面向 120/144Hz 满帧滚动优化的晶透玻璃卡片：
 * 无逐卡片离屏 Backdrop 渲染，彻底根治滑动掉帧与发热，同时保持高光边缘、通透感与果冻按压回弹。
 */
@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 20.dp,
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
        backdrop = null,
        elevated = false,
        content = content,
    )
}

/**
 * 悬浮真实液态玻璃胶囊（顶栏、底部导航、播放器 HUD、操作胶囊按钮），带按压果冻弹性。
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
        highlighted -> cs.primaryContainer.copy(alpha = if (isDark) 0.44f else 0.56f)
        forceDarkSurface -> Color(0x520D111A)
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
        selected -> cs.primaryContainer.copy(alpha = if (isDark) 0.52f else 0.64f)
        forceDarkSurface -> Color(0x520D111A)
        else -> if (isDark) Color(0xFF161B26).copy(alpha = 0.36f) else Color(0xFFFAFAFA).copy(alpha = 0.42f)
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

/**
 * 设置页单条下拉选项行：点击后直接在当前项下方弹出精致小选项卡菜单。
 */
@Composable
fun <T> LiquidGlassDropdownRow(
    title: String,
    subtitle: String? = null,
    selectedLabel: String,
    options: List<Pair<T, String>>,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    var expanded by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .clickable { expanded = true }
                .padding(vertical = 8.dp, horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onSurface,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant,
                    )
                }
            }

            Box {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(cs.primaryContainer.copy(alpha = 0.55f))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = selectedLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = cs.onPrimaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        imageVector = GlassIcons.ChevronDown,
                        contentDescription = null,
                        tint = cs.onPrimaryContainer,
                        modifier = Modifier.size(15.dp),
                    )
                }

                DropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false },
                    shape = RoundedCornerShape(18.dp),
                    containerColor = cs.surfaceContainerHigh,
                ) {
                    options.forEach { (value, label) ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (label == selectedLabel) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (label == selectedLabel) cs.primary else cs.onSurface,
                                )
                            },
                            onClick = {
                                expanded = false
                                onSelect(value)
                            },
                        )
                    }
                }
            }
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
                backdrop = null,
                elevated = false,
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
