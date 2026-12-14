package com.haniglass.app.ui.glass

import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
}

@Immutable
data class GlassConfig(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = true,
    val enableFluidMotion: Boolean = true,
)

val LocalGlassConfig = staticCompositionLocalOf { GlassConfig() }
val LocalIsDarkTheme = staticCompositionLocalOf { false }
val LocalBackdrop = staticCompositionLocalOf<Backdrop?> { null }

private val FallbackLightColors = lightColorScheme(
    primary = Color(0xFF2B6CB0),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD6E6FF),
    onPrimaryContainer = Color(0xFF001C3B),
    secondary = Color(0xFF4F5F78),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD9E3F5),
    onSecondaryContainer = Color(0xFF0E1D33),
    tertiary = Color(0xFF6B558C),
    tertiaryContainer = Color(0xFFEBDCFF),
    background = Color(0xFFF3F6FB),
    onBackground = Color(0xFF171B22),
    surface = Color(0xFFF3F6FB),
    onSurface = Color(0xFF171B22),
    surfaceVariant = Color(0xFFE1E6F0),
    onSurfaceVariant = Color(0xFF464C58),
    outline = Color(0xFF747B89),
    outlineVariant = Color(0xFFC5CCD8),
)

private val FallbackDarkColors = darkColorScheme(
    primary = Color(0xFF9FCAFF),
    onPrimary = Color(0xFF00325B),
    primaryContainer = Color(0xFF1C4878),
    onPrimaryContainer = Color(0xFFD6E6FF),
    secondary = Color(0xFFB7C7DF),
    onSecondary = Color(0xFF213147),
    secondaryContainer = Color(0xFF38475F),
    onSecondaryContainer = Color(0xFFD9E3F5),
    tertiary = Color(0xFFD5BBFA),
    tertiaryContainer = Color(0xFF523D72),
    background = Color(0xFF0D1016),
    onBackground = Color(0xFFE4E8F0),
    surface = Color(0xFF0D1016),
    onSurface = Color(0xFFE4E8F0),
    surfaceVariant = Color(0xFF202531),
    onSurfaceVariant = Color(0xFFBFC6D4),
    outline = Color(0xFF8B92A1),
    outlineVariant = Color(0xFF3B414E),
)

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

/**
 * 纯净莫奈取色光学底布（无花哨霓虹，仅用 Material You 壁纸柔和色阶）：
 * 让页面内每一张液态玻璃卡片与按钮在浅色/深色模式下都能折射出细腻通透的光学高光与层次。
 */
@Composable
fun MonetGlassCanvas(
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val isDark = LocalIsDarkTheme.current
    val base = cs.background
    val tintA = cs.primaryContainer.copy(alpha = if (isDark) 0.28f else 0.42f)
    val tintB = cs.secondaryContainer.copy(alpha = if (isDark) 0.22f else 0.34f)
    val tintC = cs.tertiaryContainer.copy(alpha = if (isDark) 0.20f else 0.30f)

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(base),
    ) {
        val w = size.width
        val h = size.height
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(tintA, Color.Transparent),
                center = Offset(w * 0.14f, h * 0.10f),
                radius = w * 0.95f,
            ),
            radius = w * 0.95f,
            center = Offset(w * 0.14f, h * 0.10f),
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(tintB, Color.Transparent),
                center = Offset(w * 0.88f, h * 0.46f),
                radius = w * 0.90f,
            ),
            radius = w * 0.90f,
            center = Offset(w * 0.88f, h * 0.46f),
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(tintC, Color.Transparent),
                center = Offset(w * 0.26f, h * 0.88f),
                radius = w * 0.85f,
            ),
            radius = w * 0.85f,
            center = Offset(w * 0.26f, h * 0.88f),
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

    val colorScheme = when {
        config.dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> FallbackDarkColors
        else -> FallbackLightColors
    }

    CompositionLocalProvider(
        LocalGlassConfig provides config,
        LocalIsDarkTheme provides darkTheme,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = GlassTypography,
            content = content,
        )
    }
}
