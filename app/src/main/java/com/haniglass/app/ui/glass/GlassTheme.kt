package com.haniglass.app.ui.glass

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * 液态玻璃渲染性能档位：
 * - [ECO]：零实时模糊，纯多层高光边框 + 半透明折射渐变（极低 GPU 占用，120fps 无压力）
 * - [BALANCED]：浮动导航/顶栏/弹层启用轻量毛玻璃，滚动列表卡片保持零模糊晶透玻璃
 * - [ULTRA_AGSL]：Android 13+ 启用 AGSL RuntimeShader 液态折射高光 + 浮动层实时柔光
 */
enum class LiquidGlassQuality(val label: String, val desc: String) {
    ECO("省电晶体", "零模糊高光玻璃，最低 GPU/电量开销"),
    BALANCED("轻量液态", "浮动栏柔光 + 列表零模糊，流畅均衡"),
    ULTRA_AGSL("极致液态 (AGSL)", "Android 13+ 硬件着色器折射高光"),
}

enum class GlassAccent(
    val label: String,
    val primary: Color,
    val secondary: Color,
    val orbA: Color,
    val orbB: Color,
    val orbC: Color,
    val baseBg: Color,
) {
    SAKURA(
        label = "樱雾粉晶",
        primary = Color(0xFFFF7EB6),
        secondary = Color(0xFF7DD3FC),
        orbA = Color(0xFF831843),
        orbB = Color(0xFF1E3A8A),
        orbC = Color(0xFF4C1D95),
        baseBg = Color(0xFF070812),
    ),
    AURORA(
        label = "极光冰蓝",
        primary = Color(0xFF60A5FA),
        secondary = Color(0xFF34D399),
        orbA = Color(0xFF0C4A6E),
        orbB = Color(0xFF312E81),
        orbC = Color(0xFF064E3B),
        baseBg = Color(0xFF050A14),
    ),
    AMETHYST(
        label = "紫晶霓光",
        primary = Color(0xFFC084FC),
        secondary = Color(0xFFF472B6),
        orbA = Color(0xFF581C87),
        orbB = Color(0xFF1E1B4B),
        orbC = Color(0xFF701A75),
        baseBg = Color(0xFF080614),
    ),
    OBSIDIAN(
        label = "曜石清透",
        primary = Color(0xFFE2E8F0),
        secondary = Color(0xFF94A3B8),
        orbA = Color(0xFF1E293B),
        orbB = Color(0xFF0F172A),
        orbC = Color(0xFF334155),
        baseBg = Color(0xFF05070B),
    ),
}

@Immutable
data class GlassConfig(
    val quality: LiquidGlassQuality = LiquidGlassQuality.BALANCED,
    val accent: GlassAccent = GlassAccent.SAKURA,
    val glassAlpha: Float = 0.14f,
    val animateBackdrop: Boolean = false, // 默认静态环境光，减少空闲帧 GPU 唤醒
)

val LocalGlassConfig = staticCompositionLocalOf { GlassConfig() }

private val GlassTypography = Typography(
    headlineSmall = TextStyle(
        fontSize = 22.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.2).sp,
    ),
    titleLarge = TextStyle(
        fontSize = 18.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    titleMedium = TextStyle(
        fontSize = 15.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Medium,
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Normal,
    ),
    bodySmall = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Normal,
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium,
    ),
    labelSmall = TextStyle(
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontWeight = FontWeight.Medium,
    ),
)

@Composable
fun HaniGlassTheme(
    config: GlassConfig,
    content: @Composable () -> Unit,
) {
    val scheme = darkColorScheme(
        primary = config.accent.primary,
        onPrimary = Color(0xFF0A0D16),
        secondary = config.accent.secondary,
        onSecondary = Color(0xFF0A0D16),
        background = config.accent.baseBg,
        onBackground = Color(0xFFF8FAFC),
        surface = Color(0xFF0E1322),
        onSurface = Color(0xFFF1F5F9),
        surfaceVariant = Color(0xFF1A2236),
        onSurfaceVariant = Color(0xFFB6C2D9),
        outline = Color(0x40FFFFFF),
        error = Color(0xFFFB7185),
    )

    CompositionLocalProvider(LocalGlassConfig provides config) {
        MaterialTheme(
            colorScheme = scheme,
            typography = GlassTypography,
            content = content,
        )
    }
}
