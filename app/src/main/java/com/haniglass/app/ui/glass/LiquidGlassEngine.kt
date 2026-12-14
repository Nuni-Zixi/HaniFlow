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
 * 纯净无着色真实光学液态玻璃容器（Kyant0/AndroidLiquidGlass）：
 * - 玻璃本体始终为纯净中性晶透材质，不叠加重度莫奈底色；
 * - 传入真实 [backdrop] 时（悬浮分离式顶栏、滚动分裂分类胶囊、底部折射放大导航栏、播放器 HUD）运行完整光学折射与高光；
 * - 滚动列表内部（[backdrop] == null）使用零离屏 Pass 的硬件合成中性晶透玻璃，保持 120/144Hz 满帧低功耗。
 */
@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    backdrop: Backdrop? = LocalBackdrop.current,
    elevated: Boolean = true,
    tint: Color? = null,
    refractionHeight: Dp = 15.dp,
    refractionAmount: Dp = 24.dp,
    blurRadius: Dp = 7.dp,
    innerGlow: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    val isDark = LocalIsDarkTheme.current

    // 纯净无色晶透玻璃表面层（仅微弱中性透光，绝不染色）
    val defaultWash = if (isDark) {
        Color(0xFF121418).copy(alpha = if (elevated) 0.34f else 0.26f)
    } else {
        Color.White.copy(alpha = if (elevated) 0.34f else 0.28f)
    }
    val surfaceWash = tint ?: defaultWash

    if (backdrop != null) {
        val shadow = if (elevated) {
            Shadow(
                radius = 16.dp,
                color = Color.Black.copy(alpha = if (isDark) 0.30f else 0.09f),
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
                color = Color.Black.copy(alpha = if (isDark) 0.20f else 0.06f),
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
        // 零离屏 Pass 的高性能无色晶透玻璃（用于滚动列表内部卡片与设置面板）
        val glassGrad = remember(isDark, surfaceWash) {
            Brush.verticalGradient(
                colors = if (isDark) {
                    listOf(
                        Color.White.copy(alpha = 0.08f),
                        surfaceWash,
                        Color(0xFF0E1014).copy(alpha = 0.50f),
                    )
                } else {
                    listOf(
                        Color.White.copy(alpha = 0.78f),
                        Color.White.copy(alpha = 0.56f),
                        Color.White.copy(alpha = 0.44f),
                    )
                },
            )
        }
        val rimBrush = remember(isDark) {
            Brush.linearGradient(
                colors = if (isDark) {
                    listOf(
                        Color.White.copy(alpha = 0.24f),
                        Color.White.copy(alpha = 0.05f),
                        Color.White.copy(alpha = 0.14f),
                    )
                } else {
                    listOf(
                        Color.White.copy(alpha = 0.96f),
                        Color.Black.copy(alpha = 0.06f),
                        Color.White.copy(alpha = 0.80f),
                    )
                },
            )
        }
        Box(
            modifier = modifier
                .shadow(
                    elevation = if (elevated) 6.dp else 2.dp,
                    shape = shape,
                    ambientColor = Color.Black.copy(alpha = if (isDark) 0.32f else 0.08f),
                    spotColor = Color.Black.copy(alpha = if (isDark) 0.32f else 0.08f),
                )
                .clip(shape)
                .background(glassGrad)
                .border(0.85.dp, rimBrush, shape),
            content = content,
        )
    }
}

@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 22.dp,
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
 * 悬浮无色真液态玻璃胶囊，大气圆润，带果冻按压回弹。
 */
@Composable
fun LiquidGlassCapsule(
    modifier: Modifier = Modifier,
    backdrop: Backdrop? = LocalBackdrop.current,
    elevated: Boolean = true,
    tint: Color? = null,
    refractionHeight: Dp = 15.dp,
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

/**
 * 大气圆形液态玻璃图标按钮（默认 46.dp），玻璃本体保持纯净无色。
 */
@Composable
fun LiquidGlassIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    backdrop: Backdrop? = LocalBackdrop.current,
    size: Dp = 46.dp,
    iconSize: Dp = 22.dp,
    tint: Color? = null,
    highlighted: Boolean = false,
    forceDarkSurface: Boolean = false,
) {
    val cs = MaterialTheme.colorScheme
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
    val washTint = if (forceDarkSurface) Color(0x520D1016) else null

    LiquidGlassSurface(
        modifier = modifier
            .size(size)
            .jellyClickable(isGlassExpand = true, onClick = onClick),
        shape = CircleShape,
        backdrop = backdrop,
        elevated = true,
        tint = washTint,
        refractionHeight = 12.dp,
        refractionAmount = 20.dp,
        blurRadius = 6.dp,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = iconTint,
            modifier = Modifier
                .align(Alignment.Center)
                .size(iconSize)
                .graphicsLayer {
                    scaleX = pulseScale
                    scaleY = pulseScale
                },
        )
    }
}

/**
 * 大气无色液态玻璃胶囊标签/按钮（默认最小高度 42.dp），选中时仅点亮文字/图标与细腻高光描边，不对玻璃染色。
 */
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

    val washTint = when {
        forceDarkSurface -> Color(0x520D1016)
        selected -> if (isDark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.56f)
        else -> null
    }
    val contentColor by animateColorAsState(
        targetValue = when {
            selected -> cs.primary
            forceDarkSurface -> Color.White
            else -> cs.onSurface
        },
        animationSpec = spring(stiffness = 400f),
        label = "chip_text",
    )
    val selectedBorder = if (selected) {
        Modifier.border(1.2.dp, cs.primary.copy(alpha = 0.52f), CircleShape)
    } else {
        Modifier
    }

    LiquidGlassSurface(
        modifier = modifier
            .defaultMinSize(minHeight = 42.dp)
            .then(selectedBorder)
            .jellyClickable(isGlassExpand = true, onClick = onClick),
        shape = CircleShape,
        backdrop = backdrop,
        elevated = true,
        tint = washTint,
        refractionHeight = 12.dp,
        refractionAmount = 20.dp,
        blurRadius = 6.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = if (selected) cs.primary else contentColor.copy(alpha = 0.85f),
                    modifier = Modifier.size(17.dp),
                )
                Spacer(Modifier.width(7.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = contentColor,
            )
        }
    }
}

/**
 * 设置页单条下拉选项行：大气无色玻璃触发胶囊，点击后直接在下方弹出紧凑选项卡菜单。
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
    val isDark = LocalIsDarkTheme.current
    var expanded by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .clickable { expanded = true }
                .padding(vertical = 10.dp, horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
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
                        .defaultMinSize(minHeight = 40.dp)
                        .clip(CircleShape)
                        .background(
                            if (isDark) Color.White.copy(alpha = 0.09f) else Color.White.copy(alpha = 0.72f),
                        )
                        .border(
                            0.85.dp,
                            if (isDark) Color.White.copy(alpha = 0.16f) else Color.Black.copy(alpha = 0.08f),
                            CircleShape,
                        )
                        .padding(horizontal = 15.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = selectedLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = cs.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        imageVector = GlassIcons.ChevronDown,
                        contentDescription = null,
                        tint = cs.primary,
                        modifier = Modifier.size(16.dp),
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
                    .size(width = 4.dp, height = 18.dp)
                    .clip(CircleShape)
                    .background(cs.primary),
            )
            Spacer(Modifier.width(9.dp))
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
                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = actionText,
                        style = MaterialTheme.typography.labelMedium,
                        color = cs.primary,
                    )
                    Spacer(Modifier.width(3.dp))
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
}
