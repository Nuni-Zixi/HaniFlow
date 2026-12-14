package com.haniglass.app.ui.glass

import android.graphics.Color as AndroidColor
import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
}

@Immutable
data class MonetSeedPreset(
    val id: String,
    val colorLong: Long,
)

val MONET_SEED_PRESETS = listOf(
    MonetSeedPreset("crimson", 0xFFD91E2AL),
    MonetSeedPreset("ocean", 0xFF2B6CB0L),
    MonetSeedPreset("sakura", 0xFFD84B82L),
    MonetSeedPreset("emerald", 0xFF1F8A65L),
    MonetSeedPreset("iris", 0xFF6E56CFL),
    MonetSeedPreset("amber", 0xFFC87A19L),
    MonetSeedPreset("teal", 0xFF0D8599L),
    MonetSeedPreset("coral", 0xFFD95338L),
    MonetSeedPreset("indigo", 0xFF4355B9L),
    MonetSeedPreset("slate", 0xFF525C6BL),
)

@Immutable
data class GlassConfig(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = true,
    val customSeedColor: Long = 0xFF2B6CB0L,
    val enableFluidMotion: Boolean = true,
)

val LocalGlassConfig = staticCompositionLocalOf { GlassConfig() }
val LocalIsDarkTheme = staticCompositionLocalOf { false }
val LocalBackdrop = staticCompositionLocalOf<Backdrop?> { null }

private fun colorFromHsl(hue: Float, sat: Float, light: Float): Color {
    val h = ((hue % 360f) + 360f) % 360f
    val s = sat.coerceIn(0f, 1f)
    val l = light.coerceIn(0f, 1f)
    val c = (1f - kotlin.math.abs(2f * l - 1f)) * s
    val x = c * (1f - kotlin.math.abs((h / 60f) % 2f - 1f))
    val m = l - c / 2f
    val (r1, g1, b1) = when {
        h < 60f -> Triple(c, x, 0f)
        h < 120f -> Triple(x, c, 0f)
        h < 180f -> Triple(0f, c, x)
        h < 240f -> Triple(0f, x, c)
        h < 300f -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }
    return Color(
        red = (r1 + m).coerceIn(0f, 1f),
        green = (g1 + m).coerceIn(0f, 1f),
        blue = (b1 + m).coerceIn(0f, 1f),
    )
}

fun seedColorToHsl(color: Color): FloatArray {
    val argb = color.toArgb()
    val r = AndroidColor.red(argb) / 255f
    val g = AndroidColor.green(argb) / 255f
    val b = AndroidColor.blue(argb) / 255f
    val max = maxOf(r, g, b)
    val min = minOf(r, g, b)
    val d = max - min
    val l = (max + min) / 2f
    val s = if (d == 0f) 0f else d / (1f - kotlin.math.abs(2f * l - 1f))
    val h = when {
        d == 0f -> 0f
        max == r -> 60f * (((g - b) / d) % 6f)
        max == g -> 60f * (((b - r) / d) + 2f)
        else -> 60f * (((r - g) / d) + 4f)
    }
    return floatArrayOf(((h % 360f) + 360f) % 360f, s.coerceIn(0f, 1f), l.coerceIn(0f, 1f))
}

fun hueToSeedColorLong(hue: Float): Long {
    val c = colorFromHsl(hue, 0.72f, 0.46f)
    return c.toArgb().toLong() and 0xFFFFFFFFL
}

/**
 * 基于种子色动态生成完整的 Material 3 莫奈色调体系（支持浅色/深色模式）。
 * 同时保持背景画布偏中性清透，绝不给无色液态玻璃容器染色。
 */
fun generateCustomMonetScheme(seedColorLong: Long, darkTheme: Boolean): ColorScheme {
    val seed = Color(seedColorLong.toInt())
    val hsl = seedColorToHsl(seed)
    val h = hsl[0]
    val s = hsl[1].coerceIn(0.08f, 0.86f)
    val secS = (s * 0.45f).coerceIn(0.06f, 0.36f)
    val tertH = (h + 48f) % 360f
    val tertS = (s * 0.58f).coerceIn(0.08f, 0.52f)

    return if (darkTheme) {
        darkColorScheme(
            primary = colorFromHsl(h, (s * 0.90f).coerceAtMost(0.85f), 0.76f),
            onPrimary = colorFromHsl(h, s, 0.16f),
            primaryContainer = colorFromHsl(h, (s * 0.65f).coerceAtMost(0.65f), 0.27f),
            onPrimaryContainer = colorFromHsl(h, (s * 0.85f).coerceAtMost(0.90f), 0.91f),
            secondary = colorFromHsl(h, secS, 0.74f),
            onSecondary = colorFromHsl(h, secS, 0.18f),
            secondaryContainer = colorFromHsl(h, secS, 0.26f),
            onSecondaryContainer = colorFromHsl(h, secS, 0.90f),
            tertiary = colorFromHsl(tertH, tertS, 0.78f),
            onTertiary = colorFromHsl(tertH, tertS, 0.18f),
            tertiaryContainer = colorFromHsl(tertH, tertS, 0.28f),
            onTertiaryContainer = colorFromHsl(tertH, tertS, 0.91f),
            background = Color(0xFF0C0E12),
            onBackground = Color(0xFFECEDF0),
            surface = Color(0xFF0C0E12),
            onSurface = Color(0xFFECEDF0),
            surfaceVariant = Color(0xFF1D2028),
            onSurfaceVariant = Color(0xFFB8BDC9),
            surfaceContainerHigh = Color(0xFF1A1D24),
            outline = Color(0xFF848A98),
            outlineVariant = Color(0xFF343844),
        )
    } else {
        lightColorScheme(
            primary = colorFromHsl(h, s, 0.43f),
            onPrimary = Color.White,
            primaryContainer = colorFromHsl(h, (s * 0.85f).coerceAtMost(0.88f), 0.91f),
            onPrimaryContainer = colorFromHsl(h, s, 0.16f),
            secondary = colorFromHsl(h, secS, 0.40f),
            onSecondary = Color.White,
            secondaryContainer = colorFromHsl(h, secS, 0.90f),
            onSecondaryContainer = colorFromHsl(h, secS, 0.16f),
            tertiary = colorFromHsl(tertH, tertS, 0.44f),
            onTertiary = Color.White,
            tertiaryContainer = colorFromHsl(tertH, tertS, 0.91f),
            onTertiaryContainer = colorFromHsl(tertH, tertS, 0.17f),
            background = Color(0xFFF4F5F7),
            onBackground = Color(0xFF15171C),
            surface = Color(0xFFF4F5F7),
            onSurface = Color(0xFF15171C),
            surfaceVariant = Color(0xFFE6E8EE),
            onSurfaceVariant = Color(0xFF4A505C),
            surfaceContainerHigh = Color(0xFFF9FAFC),
            outline = Color(0xFF767C88),
            outlineVariant = Color(0xFFD0D4DC),
        )
    }
}

private val CleanPlatformTextStyle = PlatformTextStyle(includeFontPadding = false)
private val CenteredLineHeightStyle = LineHeightStyle(
    alignment = LineHeightStyle.Alignment.Center,
    trim = LineHeightStyle.Trim.None,
)

private val GlassTypography = Typography(
    headlineSmall = TextStyle(
        fontSize = 23.sp,
        lineHeight = 30.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.2).sp,
        platformStyle = CleanPlatformTextStyle,
        lineHeightStyle = CenteredLineHeightStyle,
    ),
    titleLarge = TextStyle(
        fontSize = 19.sp,
        lineHeight = 25.sp,
        fontWeight = FontWeight.SemiBold,
        platformStyle = CleanPlatformTextStyle,
        lineHeightStyle = CenteredLineHeightStyle,
    ),
    titleMedium = TextStyle(
        fontSize = 15.5.sp,
        lineHeight = 21.sp,
        fontWeight = FontWeight.Medium,
        platformStyle = CleanPlatformTextStyle,
        lineHeightStyle = CenteredLineHeightStyle,
    ),
    bodyMedium = TextStyle(
        fontSize = 14.5.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Normal,
        platformStyle = CleanPlatformTextStyle,
        lineHeightStyle = CenteredLineHeightStyle,
    ),
    bodySmall = TextStyle(
        fontSize = 12.5.sp,
        lineHeight = 17.sp,
        fontWeight = FontWeight.Normal,
        platformStyle = CleanPlatformTextStyle,
        lineHeightStyle = CenteredLineHeightStyle,
    ),
    labelLarge = TextStyle(
        fontSize = 14.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Medium,
        platformStyle = CleanPlatformTextStyle,
        lineHeightStyle = CenteredLineHeightStyle,
    ),
    labelMedium = TextStyle(
        fontSize = 13.sp,
        lineHeight = 17.sp,
        fontWeight = FontWeight.Medium,
        platformStyle = CleanPlatformTextStyle,
        lineHeightStyle = CenteredLineHeightStyle,
    ),
    labelSmall = TextStyle(
        fontSize = 11.5.sp,
        lineHeight = 15.sp,
        fontWeight = FontWeight.Medium,
        platformStyle = CleanPlatformTextStyle,
        lineHeightStyle = CenteredLineHeightStyle,
    ),
)

/**
 * 纯净中性底布（轻微层次光感，不给无色液态玻璃强行着色）：
 * 让页面内悬浮的真液态玻璃折射内容画面时保持澄澈透明。
 */
@Composable
fun MonetGlassCanvas(
    modifier: Modifier = Modifier,
) {
    val isDark = LocalIsDarkTheme.current
    val base = if (isDark) Color(0xFF0B0D11) else Color(0xFFF3F4F6)
    val glowA = if (isDark) Color.White.copy(alpha = 0.045f) else Color.White.copy(alpha = 0.72f)
    val glowB = if (isDark) Color.White.copy(alpha = 0.025f) else Color(0xFFE5E7EC).copy(alpha = 0.45f)

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(base),
    ) {
        val w = size.width
        val h = size.height
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(glowA, Color.Transparent),
                center = Offset(w * 0.16f, h * 0.10f),
                radius = w * 0.90f,
            ),
            radius = w * 0.90f,
            center = Offset(w * 0.16f, h * 0.10f),
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(glowB, Color.Transparent),
                center = Offset(w * 0.85f, h * 0.58f),
                radius = w * 0.85f,
            ),
            radius = w * 0.85f,
            center = Offset(w * 0.85f, h * 0.58f),
        )
    }
}

@Composable
fun HaniGlassTheme(
    config: GlassConfig,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val darkTheme = when (config.themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val colorScheme = remember(config.dynamicColor, config.customSeedColor, darkTheme) {
        if (config.dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        } else {
            generateCustomMonetScheme(config.customSeedColor, darkTheme)
        }
    }

    CompositionLocalProvider(
        LocalGlassConfig provides config.copy(enableFluidMotion = true),
        LocalIsDarkTheme provides darkTheme,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = GlassTypography,
            content = content,
        )
    }
}
