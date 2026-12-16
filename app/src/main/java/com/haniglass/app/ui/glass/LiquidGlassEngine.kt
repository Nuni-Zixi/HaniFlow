package com.haniglass.app.ui.glass

import android.graphics.Bitmap
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow
import kotlinx.coroutines.delay

/**
 * 纯净无着色真实光学液态玻璃容器（Kyant0/AndroidLiquidGlass）：
 * - 玻璃本体始终为纯净中性晶透材质，不叠加莫奈染色；
 * - 传入真实 [backdrop] 时运行完整光学折射、磨砂与高光；
 * - 滚动列表内部（[backdrop] == null）使用零离屏 Pass 的硬件合成无色晶透玻璃，保持满帧低功耗。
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
    contentAlignment: Alignment = Alignment.TopStart,
    content: @Composable BoxScope.() -> Unit,
) {
    val isDark = LocalIsDarkTheme.current

    val defaultWash = if (isDark) {
        Color(0xFF121418).copy(alpha = if (elevated) 0.34f else 0.26f)
    } else {
        Color.White.copy(alpha = if (elevated) 0.34f else 0.28f)
    }
    val surfaceWash = tint ?: defaultWash

    if (backdrop != null) {
        val inner = if (innerGlow) {
            InnerShadow(
                radius = 8.dp,
                color = Color.Black.copy(alpha = if (isDark) 0.20f else 0.06f),
            )
        } else {
            null
        }

        Box(
            modifier = modifier
                .shadow(
                    elevation = if (elevated) 8.dp else 3.dp,
                    shape = shape,
                    ambientColor = Color.Black.copy(alpha = if (isDark) 0.28f else 0.08f),
                    spotColor = Color.Black.copy(alpha = if (isDark) 0.28f else 0.08f),
                )
                .clip(shape)
                .drawBackdrop(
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
                    shadow = null,
                    innerShadow = inner?.let { s -> { s } },
                    onDrawSurface = {
                        drawOutline(shape.createOutline(size, layoutDirection, this), surfaceWash)
                    },
                ),
            contentAlignment = contentAlignment,
            content = content,
        )
    } else {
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
                        Color.White.copy(alpha = 0.80f),
                        Color.White.copy(alpha = 0.58f),
                        Color.White.copy(alpha = 0.46f),
                    )
                },
            )
        }
        val rimBrush = remember(isDark) {
            Brush.linearGradient(
                colors = if (isDark) {
                    listOf(
                        Color.White.copy(alpha = 0.24f),
                        Color.White.copy(alpha = 0.06f),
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
            contentAlignment = contentAlignment,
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
    val cardShape = RoundedCornerShape(cornerRadius)
    val clickMod = if (onClick != null) {
        Modifier.jellyClickable(isGlassExpand = false, clipShape = cardShape, onClick = onClick)
    } else {
        Modifier
    }

    LiquidGlassSurface(
        modifier = modifier.then(clickMod),
        shape = cardShape,
        backdrop = null,
        elevated = false,
        content = content,
    )
}

/**
 * 悬浮无色真液态玻璃胶囊，按压光斑严格裁切在胶囊轮廓内（无方形闪烁）。
 */
@Composable
fun LiquidGlassCapsule(
    modifier: Modifier = Modifier,
    backdrop: Backdrop? = LocalBackdrop.current,
    elevated: Boolean = true,
    tint: Color? = null,
    border: BorderStroke? = null,
    refractionHeight: Dp = 15.dp,
    refractionAmount: Dp = 24.dp,
    blurRadius: Dp = 7.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val clickMod = if (onClick != null) {
        Modifier.jellyClickable(isGlassExpand = true, clipShape = CircleShape, onClick = onClick)
    } else {
        Modifier.jellyTouchFeedback(isGlassExpand = true)
    }
    val borderMod = if (border != null) {
        Modifier.border(border, CircleShape)
    } else {
        Modifier
    }
    LiquidGlassSurface(
        modifier = modifier
            .then(clickMod)
            .then(borderMod),
        shape = CircleShape,
        backdrop = backdrop,
        elevated = elevated,
        tint = tint,
        refractionHeight = refractionHeight,
        refractionAmount = refractionAmount,
        blurRadius = blurRadius,
        contentAlignment = Alignment.Center,
        content = content,
    )
}

/**
 * 大气圆形无色液态玻璃图标按钮（默认 46.dp），点击光斑严格裁切为正圆。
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

    // 视觉尺寸不变，命中区至少 48dp（透明外圈）
    Box(
        modifier = modifier
            .size(maxOf(size, 48.dp))
            .jellyClickable(isGlassExpand = true, clipShape = CircleShape, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        LiquidGlassSurface(
            modifier = Modifier.size(size),
            shape = CircleShape,
            backdrop = backdrop,
            elevated = true,
            tint = washTint,
            refractionHeight = 12.dp,
            refractionAmount = 20.dp,
            blurRadius = 6.dp,
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = iconTint,
                modifier = Modifier
                    .size(iconSize)
                    .graphicsLayer {
                        scaleX = pulseScale
                        scaleY = pulseScale
                    },
            )
        }
    }
}

/**
 * 大气无色液态玻璃分类胶囊按钮：固定高度 42.dp + 绝对几何居中（文字绝不上抬）+ 圆形光斑裁切。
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
    enabled: Boolean = true,
    compact: Boolean = false,
    onLongClick: (() -> Unit)? = null,
) {
    val cs = MaterialTheme.colorScheme
    val isDark = LocalIsDarkTheme.current

    val washTint = when {
        forceDarkSurface -> Color(0x520D1016)
        selected && enabled -> if (isDark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.56f)
        else -> null
    }
    val contentColor by animateColorAsState(
        targetValue = when {
            !enabled -> cs.onSurfaceVariant.copy(alpha = 0.55f)
            selected -> cs.primary
            forceDarkSurface -> Color.White
            else -> cs.onSurface
        },
        animationSpec = spring(stiffness = 400f),
        label = "chip_text",
    )
    val selectedBorder = if (selected && enabled) {
        Modifier.border(1.2.dp, cs.primary.copy(alpha = 0.52f), CircleShape)
    } else {
        Modifier
    }

    LiquidGlassSurface(
        modifier = modifier
            .height(42.dp)
            .graphicsLayer { alpha = if (enabled) 1f else 0.46f }
            .jellyClickable(
                enabled = enabled,
                isGlassExpand = true,
                clipShape = CircleShape,
                onLongClick = onLongClick,
                onClick = onClick,
            )
            .then(selectedBorder),
        shape = CircleShape,
        backdrop = backdrop,
        elevated = enabled,
        tint = washTint,
        refractionHeight = 12.dp,
        refractionAmount = 20.dp,
        blurRadius = 6.dp,
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = if (compact) 10.dp else 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = if (selected && enabled) cs.primary else contentColor.copy(alpha = 0.85f),
                    modifier = Modifier.size(if (compact) 15.dp else 17.dp),
                )
                Spacer(Modifier.width(if (compact) 5.dp else 7.dp))
            }
            Text(
                text = text,
                style = if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge,
                fontWeight = if (selected && enabled) FontWeight.SemiBold else FontWeight.Medium,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * 统一全应用液态玻璃弹窗组件（替代默认不透明灰底 AlertDialog），自带晶透无色玻璃壳体、高光描边与大气按钮。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LiquidGlassDialog(
    onDismissRequest: () -> Unit,
    title: @Composable () -> Unit,
    text: @Composable () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: (@Composable () -> Unit)? = null,
) {
    val isDark = LocalIsDarkTheme.current
    val dialogShape = RoundedCornerShape(28.dp)

    val glassGrad = remember(isDark) {
        Brush.verticalGradient(
            colors = if (isDark) {
                listOf(
                    Color(0xF01C2029),
                    Color(0xE813161D),
                    Color(0xF00F1218),
                )
            } else {
                listOf(
                    Color(0xF6FFFFFF),
                    Color(0xEEF6F8FB),
                    Color(0xF4FFFFFF),
                )
            },
        )
    }
    val rimBrush = remember(isDark) {
        Brush.linearGradient(
            colors = if (isDark) {
                listOf(
                    Color.White.copy(alpha = 0.34f),
                    Color.White.copy(alpha = 0.08f),
                    Color.White.copy(alpha = 0.20f),
                )
            } else {
                listOf(
                    Color.White,
                    Color.Black.copy(alpha = 0.08f),
                    Color.White.copy(alpha = 0.90f),
                )
            },
        )
    }

    // 入场果冻动画（fade + scale，与抽屉同一弹簧规格）；点外部/返回时先退场再真正关闭，
    // 调用方若拒绝关闭（如应用中禁止 dismiss）则自动恢复显示
    var entered by remember { mutableStateOf(false) }
    var exiting by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }
    LaunchedEffect(exiting) {
        if (exiting) {
            delay(170L)
            onDismissRequest()
            delay(60L)
            exiting = false
        }
    }
    val dialogScale by animateFloatAsState(
        targetValue = if (entered && !exiting) 1f else 0.92f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
        label = "dialog_scale",
    )
    val dialogAlpha by animateFloatAsState(
        targetValue = if (entered && !exiting) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 460f),
        label = "dialog_alpha",
    )
    val maxDialogHeight = (LocalConfiguration.current.screenHeightDp * 0.9f).dp

    Dialog(
        onDismissRequest = { if (!exiting) exiting = true },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 480.dp)
                .fillMaxWidth(0.90f)
                .heightIn(max = maxDialogHeight)
                .graphicsLayer {
                    scaleX = dialogScale
                    scaleY = dialogScale
                    alpha = dialogAlpha
                }
                .shadow(
                    elevation = 24.dp,
                    shape = dialogShape,
                    ambientColor = Color.Black.copy(alpha = if (isDark) 0.55f else 0.16f),
                    spotColor = Color.Black.copy(alpha = if (isDark) 0.55f else 0.16f),
                )
                .clip(dialogShape)
                .background(glassGrad)
                .border(1.dp, rimBrush, dialogShape)
                .padding(horizontal = 22.dp, vertical = 22.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateContentSize(
                        animationSpec = spring(dampingRatio = 0.85f, stiffness = 460f),
                    ),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                title()
                // 内容区可收缩（内部列表自行滚动），标题与按钮始终可见
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false),
                ) {
                    text()
                }
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (dismissButton != null) {
                        dismissButton()
                    }
                    confirmButton()
                }
            }
        }
    }
}

/**
 * 弹窗专用大气无色液态玻璃按钮。
 */
@Composable
fun LiquidGlassDialogButton(
    text: String,
    onClick: () -> Unit,
    primary: Boolean = false,
    destructive: Boolean = false,
) {
    val cs = MaterialTheme.colorScheme
    val textColor = when {
        destructive -> cs.error
        primary -> cs.primary
        else -> cs.onSurface
    }
    val dialogBorder = if (primary || destructive) {
        BorderStroke(1.1.dp, textColor.copy(alpha = 0.45f))
    } else {
        null
    }

    LiquidGlassCapsule(
        backdrop = null,
        elevated = false,
        border = dialogBorder,
        onClick = onClick,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (primary) FontWeight.SemiBold else FontWeight.Medium,
            color = textColor,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 11.dp),
        )
    }
}

/**
 * 设置页单条下拉选项行：无方形点击波纹闪框，弹出晶透无色玻璃选项卡菜单。
 */
@Composable
fun <T> LiquidGlassDropdownRow(
    title: String,
    subtitle: String? = null,
    selectedLabel: String,
    options: List<Pair<T, String>>,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val cs = MaterialTheme.colorScheme
    val isDark = LocalIsDarkTheme.current
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    var expanded by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxWidth().graphicsLayer { alpha = if (enabled) 1f else 0.45f }) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .jellyClickable(enabled = enabled, isGlassExpand = false, clipShape = RoundedCornerShape(16.dp)) {
                    expanded = true
                }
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
                        .widthIn(max = 188.dp)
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
                        modifier = Modifier.weight(1f, fill = false),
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
                    shape = RoundedCornerShape(20.dp),
                    containerColor = if (isDark) Color(0xF0171A22) else Color(0xF6FFFFFF),
                    border = BorderStroke(
                        width = 0.9.dp,
                        color = if (isDark) Color.White.copy(alpha = 0.18f) else Color.Black.copy(alpha = 0.08f),
                    ),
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
                                focusManager.clearFocus()
                                onSelect(value)
                            },
                        )
                    }
                }
            }
        }
    }
}

/**
 * 高清锐利圆形用户头像组件：
 * - 默认完全无雾化、无模糊、不经过 Backdrop 覆盖层（彻底解决片库右上角头像发雾发糊问题）；
 * - 当开启隐私设置「模糊头像」([blurred] == true) 时，统一在全应用所有头像处生效柔焦模糊保护。
 */
@Composable
fun CrispUserAvatar(
    avatarUrl: String?,
    contentDescription: String?,
    size: Dp = 48.dp,
    blurred: Boolean = false,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val isDark = LocalIsDarkTheme.current
    val clickMod = if (onClick != null) {
        Modifier.jellyClickable(isGlassExpand = true, clipShape = CircleShape, onClick = onClick)
    } else {
        Modifier.jellyTouchFeedback(isGlassExpand = true)
    }

    Box(
        modifier = modifier
            .size(size)
            .then(clickMod)
            .shadow(
                elevation = 5.dp,
                shape = CircleShape,
                ambientColor = Color.Black.copy(alpha = if (isDark) 0.36f else 0.12f),
                spotColor = Color.Black.copy(alpha = if (isDark) 0.36f else 0.12f),
            )
            .clip(CircleShape)
            .background(
                if (!avatarUrl.isNullOrBlank()) Color.Transparent
                else if (isDark) Color(0xFF1A1D24) else Color.White,
            )
            .border(
                width = 1.4.dp,
                color = if (!avatarUrl.isNullOrBlank()) cs.primary.copy(alpha = 0.55f)
                else if (isDark) Color.White.copy(alpha = 0.22f) else Color.Black.copy(alpha = 0.10f),
                shape = CircleShape,
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (!avatarUrl.isNullOrBlank()) {
            val ctx = androidx.compose.ui.platform.LocalContext.current
            val crispRequest = remember(avatarUrl) {
                coil.request.ImageRequest.Builder(ctx)
                    .data(avatarUrl)
                    .crossfade(false)
                    .build()
            }
            val blurMod = if (blurred && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Modifier.blur(12.dp)
            } else {
                Modifier
            }
            AsyncImage(
                model = crispRequest,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                filterQuality = androidx.compose.ui.graphics.FilterQuality.High,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .then(blurMod),
            )
            if (blurred && Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(if (isDark) Color(0xCC121418) else Color(0xCCF2F4F8)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = GlassIcons.EyeOff,
                        contentDescription = null,
                        tint = cs.primary,
                        modifier = Modifier.size(size * 0.42f),
                    )
                }
            }
        } else {
            Icon(
                imageVector = GlassIcons.Account,
                contentDescription = contentDescription,
                tint = cs.primary,
                modifier = Modifier.size(size * 0.50f),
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
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f),
        ) {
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
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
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

/**
 * 全局封面模糊遮罩状态（默认开启，防止社死）：
 * 由 MainActivity 通过 CompositionLocalProvider 注入，所有页面封面实时响应开关切换。
 */
val LocalBlurCovers = staticCompositionLocalOf { true }

/**
 * 零逐帧 GPU 开销的预缓存封面高斯模糊变换（Coil MemoryCache 缓存）：
 * - 在后台线程将封面降采样至 <=72px 并执行 3 遍可分离盒式模糊（约 0.2ms 一次性完成），
 * - 滚动时 GPU 仅做一次纯纹理双线性采样（0.02ms），彻底消除滚动掉帧卡顿，且在 Android 8~16 全版本效果一致。
 */
object CoverBlurTransformation : coil.transform.Transformation {
    override val cacheKey: String = "haniflow_cover_blur_r5_v2"

    override suspend fun transform(input: Bitmap, size: coil.size.Size): Bitmap {
        val srcW = input.width.coerceAtLeast(1)
        val srcH = input.height.coerceAtLeast(1)
        val maxSide = 72f
        val scale = (maxSide / maxOf(srcW, srcH)).coerceAtMost(1f)
        val w = (srcW * scale).toInt().coerceAtLeast(8)
        val h = (srcH * scale).toInt().coerceAtLeast(8)

        val softSrc = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && input.config == Bitmap.Config.HARDWARE) {
            input.copy(Bitmap.Config.ARGB_8888, false)
        } else {
            input
        }
        val scaled = Bitmap.createScaledBitmap(softSrc, w, h, true)
        val argb = if (scaled.config != Bitmap.Config.ARGB_8888) {
            scaled.copy(Bitmap.Config.ARGB_8888, true).also {
                if (scaled !== softSrc) scaled.recycle()
            }
        } else {
            scaled
        }
        if (softSrc !== input && softSrc !== argb) softSrc.recycle()

        val pixels = IntArray(w * h)
        val temp = IntArray(w * h)
        argb.getPixels(pixels, 0, w, 0, 0, w, h)

        val radius = 5
        repeat(3) {
            // Horizontal pass
            for (y in 0 until h) {
                val rowOff = y * w
                var rSum = 0
                var gSum = 0
                var bSum = 0
                val win = radius * 2 + 1
                for (dx in -radius..radius) {
                    val px = pixels[rowOff + dx.coerceIn(0, w - 1)]
                    rSum += (px shr 16) and 0xFF
                    gSum += (px shr 8) and 0xFF
                    bSum += px and 0xFF
                }
                for (x in 0 until w) {
                    temp[rowOff + x] = (0xFF shl 24) or ((rSum / win) shl 16) or ((gSum / win) shl 8) or (bSum / win)
                    val outPx = pixels[rowOff + (x - radius).coerceIn(0, w - 1)]
                    val inPx = pixels[rowOff + (x + radius + 1).coerceIn(0, w - 1)]
                    rSum += ((inPx shr 16) and 0xFF) - ((outPx shr 16) and 0xFF)
                    gSum += ((inPx shr 8) and 0xFF) - ((outPx shr 8) and 0xFF)
                    bSum += (inPx and 0xFF) - (outPx and 0xFF)
                }
            }
            // Vertical pass
            for (x in 0 until w) {
                var rSum = 0
                var gSum = 0
                var bSum = 0
                val win = radius * 2 + 1
                for (dy in -radius..radius) {
                    val px = temp[dy.coerceIn(0, h - 1) * w + x]
                    rSum += (px shr 16) and 0xFF
                    gSum += (px shr 8) and 0xFF
                    bSum += px and 0xFF
                }
                for (y in 0 until h) {
                    pixels[y * w + x] = (0xFF shl 24) or ((rSum / win) shl 16) or ((gSum / win) shl 8) or (bSum / win)
                    val outPx = temp[(y - radius).coerceIn(0, h - 1) * w + x]
                    val inPx = temp[(y + radius + 1).coerceIn(0, h - 1) * w + x]
                    rSum += ((inPx shr 16) and 0xFF) - ((outPx shr 16) and 0xFF)
                    gSum += ((inPx shr 8) and 0xFF) - ((outPx shr 8) and 0xFF)
                    bSum += (inPx and 0xFF) - (outPx and 0xFF)
                }
            }
        }

        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(pixels, 0, w, 0, 0, w, h)
        if (argb !== input) argb.recycle()
        return out
    }
}

/**
 * 120/144Hz 满帧封面图组件：
 * - 开启全局封面模糊时使用预缓存 [CoverBlurTransformation]（零逐帧 RenderEffect 开销，全版本生效）；
 * - 关闭模糊时按卡片尺寸上限解码原图并禁用 crossfade 混合开销，保证瀑布流滑动丝滑满帧。
 */
@Composable
fun CoverAsyncImage(
    model: Any?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    maxDecodeWidth: Int = 540,
    maxDecodeHeight: Int = 360,
    blurEnabled: Boolean = LocalBlurCovers.current,
) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val request = remember(model, blurEnabled, maxDecodeWidth, maxDecodeHeight) {
        val builder = if (model is coil.request.ImageRequest) {
            model.newBuilder(ctx)
        } else {
            coil.request.ImageRequest.Builder(ctx).data(model)
        }
        if (blurEnabled) {
            builder
                .size(120, 120)
                .allowHardware(false)
                .transformations(CoverBlurTransformation)
                .crossfade(false)
                .build()
        } else {
            builder
                .size(maxDecodeWidth, maxDecodeHeight)
                .crossfade(false)
                .build()
        }
    }
    AsyncImage(
        model = request,
        contentDescription = contentDescription,
        contentScale = contentScale,
        modifier = modifier,
    )
}

/**
 * 保留兼容签名：封面模糊已迁移至零开销预缓存 [CoverAsyncImage]，不再产生逐帧 GPU RenderEffect 开销。
 */
fun Modifier.coverBlurEffect(
    enabled: Boolean,
    radius: Dp = 24.dp,
): Modifier = this

/**
 * 封面隐私遮罩层（叠在预模糊封面之上、角标与标题之下，极轻量单次纯色柔雾合成）。
 */
@Composable
fun CoverBlurOverlay(
    modifier: Modifier = Modifier,
    enabled: Boolean = LocalBlurCovers.current,
    showWatermarkIcon: Boolean = false,
) {
    if (!enabled) return
    val isDark = LocalIsDarkTheme.current
    val cs = MaterialTheme.colorScheme
    val scrimColor = if (isDark) {
        Color(0xFF0E1117).copy(alpha = 0.18f)
    } else {
        Color(0xFFF4F6FA).copy(alpha = 0.16f)
    }
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(scrimColor),
        contentAlignment = Alignment.Center,
    ) {
        if (showWatermarkIcon) {
            Icon(
                imageVector = GlassIcons.EyeOff,
                contentDescription = null,
                tint = if (isDark) Color.White.copy(alpha = 0.36f) else cs.onSurface.copy(alpha = 0.30f),
                modifier = Modifier.size(22.dp),
            )
        }
    }
}
