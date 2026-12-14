package com.haniglass.app

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastCoerceIn
import androidx.compose.ui.util.lerp
import androidx.core.view.WindowCompat
import com.haniglass.app.data.SearchFilter
import com.haniglass.app.ui.glass.GlassIcons
import com.haniglass.app.ui.glass.HaniGlassTheme
import com.haniglass.app.ui.glass.LiquidSprings
import com.haniglass.app.ui.glass.LocalBackdrop
import com.haniglass.app.ui.glass.LocalGlassConfig
import com.haniglass.app.ui.glass.LocalIsDarkTheme
import com.haniglass.app.ui.glass.MonetGlassCanvas
import com.haniglass.app.ui.glass.rememberJellyPulseScale
import com.haniglass.app.ui.screens.HomeScreen
import com.haniglass.app.ui.screens.LibraryScreen
import com.haniglass.app.ui.screens.SearchScreen
import com.haniglass.app.ui.screens.SettingsScreen
import com.haniglass.app.ui.screens.VideoScreen
import com.haniglass.app.util.LocaleHelper
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign

private enum class MainTab(val labelRes: Int, val icon: ImageVector) {
    HOME(R.string.tab_home, GlassIcons.Home),
    SEARCH(R.string.tab_search, GlassIcons.Search),
    LIBRARY(R.string.tab_library, GlassIcons.Library),
    SETTINGS(R.string.tab_settings, GlassIcons.Settings),
}

class MainActivity : ComponentActivity() {

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.wrapContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT,
            ),
            navigationBarStyle = SystemBarStyle.auto(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT,
            ),
        )

        val app = application as HaniGlassApp

        setContent {
            val glassConfig by app.prefs.glassConfig.collectAsState()
            val pluginState by app.anime4kManager.state.collectAsState()

            HaniGlassTheme(config = glassConfig) {
                val isDark = LocalIsDarkTheme.current
                val motionEnabled = glassConfig.enableFluidMotion

                SideEffect {
                    val controller = WindowCompat.getInsetsController(window, window.decorView)
                    controller.isAppearanceLightStatusBars = !isDark
                    controller.isAppearanceLightNavigationBars = !isDark
                }

                var currentTab by remember { mutableStateOf(MainTab.HOME) }
                var searchFilter by remember { mutableStateOf(SearchFilter()) }
                val videoBackStack = remember { mutableStateListOf<String>() }
                val activeVideoCode = videoBackStack.lastOrNull()

                if (activeVideoCode == null && currentTab != MainTab.HOME) {
                    BackHandler { currentTab = MainTab.HOME }
                }

                // 全局莫奈光学画布层：为页面内每一张卡片、按钮、芯片提供真实液态玻璃采样源
                val canvasBackdrop = rememberLayerBackdrop()
                // 根页面采集层：为底部悬浮液态玻璃导航胶囊 & 折射放大指示液滴提供实时滚动采样源
                val rootBackdrop = rememberLayerBackdrop()

                Box(modifier = Modifier.fillMaxSize()) {
                    // 1. 底层纯净莫奈光学画布（无花哨霓虹，供全 App 卡片与按钮实时光学折射）
                    MonetGlassCanvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .layerBackdrop(canvasBackdrop),
                    )

                    CompositionLocalProvider(LocalBackdrop provides canvasBackdrop) {
                        AnimatedContent(
                            targetState = activeVideoCode,
                            transitionSpec = {
                                if (!motionEnabled) {
                                    fadeIn(tween(80)) togetherWith fadeOut(tween(80))
                                } else if (targetState != null) {
                                    (fadeIn(tween(240)) + scaleIn(initialScale = 0.94f, animationSpec = LiquidSprings.SoftJelly)) togetherWith
                                        (fadeOut(tween(180)) + scaleOut(targetScale = 1.03f, animationSpec = tween(180)))
                                } else {
                                    (fadeIn(tween(220)) + scaleIn(initialScale = 1.03f, animationSpec = LiquidSprings.SoftJelly)) togetherWith
                                        (fadeOut(tween(180)) + scaleOut(targetScale = 0.94f, animationSpec = tween(180)))
                                }
                            },
                            label = "root_video_transition",
                        ) { videoCode ->
                            if (videoCode != null) {
                                VideoScreen(
                                    videoCode = videoCode,
                                    network = app.network,
                                    prefs = app.prefs,
                                    anime4kManager = app.anime4kManager,
                                    onBack = {
                                        if (videoBackStack.isNotEmpty()) {
                                            videoBackStack.removeAt(videoBackStack.lastIndex)
                                        }
                                    },
                                    onOpenVideo = { nextCode ->
                                        if (nextCode != videoCode) {
                                            videoBackStack.add(nextCode)
                                        }
                                    },
                                    onSearchTag = { tag ->
                                        videoBackStack.clear()
                                        searchFilter = SearchFilter(tag = tag)
                                        currentTab = MainTab.SEARCH
                                    },
                                    onOpenPluginSettings = {
                                        videoBackStack.clear()
                                        currentTab = MainTab.SETTINGS
                                    },
                                )
                            } else {
                                Box(modifier = Modifier.fillMaxSize()) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .layerBackdrop(rootBackdrop),
                                    ) {
                                        // 底层画布与内容一起进入 rootBackdrop 供底栏完整采样
                                        MonetGlassCanvas(modifier = Modifier.fillMaxSize())

                                        AnimatedContent(
                                            targetState = currentTab,
                                            transitionSpec = {
                                                if (!motionEnabled) {
                                                    fadeIn(tween(80)) togetherWith fadeOut(tween(80))
                                                } else {
                                                    val forward = targetState.ordinal >= initialState.ordinal
                                                    val enterSlide = slideInHorizontally(
                                                        animationSpec = spring(dampingRatio = 0.82f, stiffness = 420f),
                                                    ) { w -> if (forward) w / 9 else -w / 9 }
                                                    val exitSlide = slideOutHorizontally(
                                                        animationSpec = tween(170),
                                                    ) { w -> if (forward) -w / 12 else w / 12 }
                                                    (enterSlide + fadeIn(tween(220)) + scaleIn(initialScale = 0.985f, animationSpec = tween(220)))
                                                        .togetherWith(exitSlide + fadeOut(tween(150)))
                                                        .using(SizeTransform(clip = false))
                                                }
                                            },
                                            label = "main_tab_transition",
                                        ) { tab ->
                                            when (tab) {
                                                MainTab.HOME -> HomeScreen(
                                                    network = app.network,
                                                    activeAnime4KBadge = pluginState.activePreset.badge,
                                                    onOpenVideo = { code -> videoBackStack.add(code) },
                                                    onOpenGenreSearch = { genre ->
                                                        searchFilter = SearchFilter(genre = genre)
                                                        currentTab = MainTab.SEARCH
                                                    },
                                                    onOpenSearch = { currentTab = MainTab.SEARCH },
                                                    onOpenPlugins = { currentTab = MainTab.SETTINGS },
                                                )
                                                MainTab.SEARCH -> SearchScreen(
                                                    network = app.network,
                                                    initialFilter = searchFilter,
                                                    onOpenVideo = { code -> videoBackStack.add(code) },
                                                )
                                                MainTab.LIBRARY -> LibraryScreen(
                                                    prefs = app.prefs,
                                                    onOpenVideo = { code -> videoBackStack.add(code) },
                                                )
                                                MainTab.SETTINGS -> SettingsScreen(
                                                    prefs = app.prefs,
                                                    anime4kManager = app.anime4kManager,
                                                )
                                            }
                                        }
                                    }

                                    // 视频同款：真液态玻璃悬浮底栏 + 实时光学折射放大液滴指示器
                                    FloatingLiquidGlassNavBar(
                                        backdrop = rootBackdrop,
                                        currentTab = currentTab,
                                        onSelectTab = { currentTab = it },
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .navigationBarsPadding()
                                            .padding(horizontal = 20.dp, vertical = 14.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * 1:1 复刻 Kyant0/AndroidLiquidGlass LiquidBottomTabs 光学架构：
 * - 外壳为晶透液态玻璃胶囊（vibrancy + blur + lens + 自然高光 + 投影，无实色边框）；
 * - 激活滑动指示器本身是一颗真折射放大液态玻璃液滴（rememberCombinedBackdrop），
 *   拖动或切页时液滴膨胀、按速度果冻拉伸，实时光学放大折射下方图标与文字并呈莫奈主色！
 */
@Composable
private fun FloatingLiquidGlassNavBar(
    backdrop: Backdrop,
    currentTab: MainTab,
    onSelectTab: (MainTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val isDark = LocalIsDarkTheme.current
    val motionEnabled = LocalGlassConfig.current.enableFluidMotion
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    val tabs = MainTab.entries
    val tabCount = tabs.size
    val tabsBackdrop = rememberLayerBackdrop()
    val combinedLensBackdrop = rememberCombinedBackdrop(backdrop, tabsBackdrop)

    val containerColor = if (isDark) {
        Color(0xFF141822).copy(alpha = 0.40f)
    } else {
        Color(0xFFFAFAFA).copy(alpha = 0.42f)
    }

    val indicatorPos = remember { Animatable(currentTab.ordinal.toFloat()) }
    val dragPanelOffset = remember { Animatable(0f) }
    var isDragging by remember { mutableStateOf(false) }

    val pressProgress by animateFloatAsState(
        targetValue = if (motionEnabled && isDragging) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.56f, stiffness = 360f),
        label = "nav_lens_press",
    )

    LaunchedEffect(currentTab, motionEnabled) {
        if (!isDragging) {
            if (motionEnabled) {
                indicatorPos.animateTo(currentTab.ordinal.toFloat(), LiquidSprings.TabSlide)
            } else {
                indicatorPos.snapTo(currentTab.ordinal.toFloat())
            }
        }
    }

    BoxWithConstraints(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.CenterStart,
    ) {
        val maxWidthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val tabWidthPx = with(density) { ((maxWidthPx - 8.dp.toPx()) / tabCount).coerceAtLeast(1f) }
        val panelOffset by remember(density, maxWidthPx) {
            derivedStateOf {
                val fraction = (dragPanelOffset.value / maxWidthPx).fastCoerceIn(-1f, 1f)
                with(density) {
                    5.dp.toPx() * fraction.sign * EaseOut.transform(abs(fraction))
                }
            }
        }

        val distToRest = abs(indicatorPos.value - indicatorPos.value.roundToInt())
        val activeMotion = (pressProgress + (distToRest * 1.4f)).fastCoerceIn(0f, 1f)

        // 1. 外层晶透液态玻璃底座 + 常规未选中态图标
        Row(
            modifier = Modifier
                .graphicsLayer {
                    translationX = panelOffset
                }
                .drawBackdrop(
                    backdrop = backdrop,
                    shape = { CircleShape },
                    effects = {
                        vibrancy()
                        blur(8.dp.toPx())
                        lens(
                            refractionHeight = 22.dp.toPx(),
                            refractionAmount = 24.dp.toPx(),
                            depthEffect = true,
                            chromaticAberration = true,
                        )
                    },
                    highlight = { Highlight.Default },
                    shadow = {
                        Shadow(
                            radius = 22.dp,
                            color = Color.Black.copy(alpha = if (isDark) 0.34f else 0.11f),
                        )
                    },
                    layerBlock = {
                        val s = lerp(1f, 1f + 14.dp.toPx() / size.width.coerceAtLeast(1f), pressProgress)
                        scaleX = s
                        scaleY = s
                    },
                    onDrawSurface = { drawRect(containerColor) },
                )
                .height(64.dp)
                .fillMaxWidth()
                .padding(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEach { tab ->
                val selected = tab == currentTab
                val pulse = rememberJellyPulseScale(if (selected) currentTab else Unit)
                val interaction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .clickable(interactionSource = interaction, indication = null) {
                            onSelectTab(tab)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.graphicsLayer {
                            if (selected && motionEnabled) {
                                scaleX = pulse
                                scaleY = pulse
                            }
                        },
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = stringResource(tab.labelRes),
                            tint = if (selected) cs.primary else cs.onSurface.copy(alpha = 0.78f),
                            modifier = Modifier.size(21.dp),
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = stringResource(tab.labelRes),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) cs.primary else cs.onSurface.copy(alpha = 0.76f),
                        )
                    }
                }
            }
        }

        // 2. 隐藏高亮着色副本（写入 tabsBackdrop 供上方液态透镜实时放大折射）
        Row(
            modifier = Modifier
                .clearAndSetSemantics {}
                .alpha(0f)
                .layerBackdrop(tabsBackdrop)
                .graphicsLayer {
                    translationX = panelOffset
                }
                .drawBackdrop(
                    backdrop = backdrop,
                    shape = { CircleShape },
                    effects = {
                        vibrancy()
                        blur(8.dp.toPx())
                        lens(
                            refractionHeight = 20.dp.toPx(),
                            refractionAmount = 22.dp.toPx(),
                            depthEffect = true,
                            chromaticAberration = true,
                        )
                    },
                    highlight = { Highlight.Default },
                    onDrawSurface = { drawRect(containerColor) },
                )
                .height(56.dp)
                .fillMaxWidth()
                .padding(horizontal = 4.dp)
                .graphicsLayer(colorFilter = ColorFilter.tint(cs.primary)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val magnifyScale = lerp(1f, 1.18f, activeMotion)
            tabs.forEach { tab ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.graphicsLayer {
                            scaleX = magnifyScale
                            scaleY = magnifyScale
                        },
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = null,
                            tint = cs.primary,
                            modifier = Modifier.size(21.dp),
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = stringResource(tab.labelRes),
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.primary,
                        )
                    }
                }
            }
        }

        // 3. 悬浮滑动真液态玻璃放大透镜液滴（支持拖曳切页 + 果冻弹性拉伸 + 色散高光）
        Box(
            modifier = Modifier
                .padding(horizontal = 4.dp)
                .graphicsLayer {
                    translationX = indicatorPos.value * tabWidthPx + panelOffset
                }
                .pointerInput(motionEnabled, tabWidthPx) {
                    if (!motionEnabled) return@pointerInput
                    detectHorizontalDragGestures(
                        onDragStart = { isDragging = true },
                        onDragCancel = {
                            isDragging = false
                            scope.launch {
                                launch { indicatorPos.animateTo(currentTab.ordinal.toFloat(), LiquidSprings.TabSlide) }
                                launch { dragPanelOffset.animateTo(0f, spring(1f, 300f)) }
                            }
                        },
                        onDragEnd = {
                            isDragging = false
                            val targetIdx = indicatorPos.value.roundToInt().coerceIn(0, tabCount - 1)
                            onSelectTab(tabs[targetIdx])
                            scope.launch {
                                launch { indicatorPos.animateTo(targetIdx.toFloat(), LiquidSprings.TabSlide) }
                                launch { dragPanelOffset.animateTo(0f, spring(1f, 300f)) }
                            }
                        },
                        onHorizontalDrag = { _, dragAmount ->
                            val next = (indicatorPos.value + dragAmount / tabWidthPx)
                                .coerceIn(0f, (tabCount - 1).toFloat())
                            scope.launch {
                                indicatorPos.snapTo(next)
                                dragPanelOffset.snapTo(dragPanelOffset.value + dragAmount)
                            }
                        },
                    )
                }
                .drawBackdrop(
                    backdrop = combinedLensBackdrop,
                    shape = { CircleShape },
                    effects = {
                        // 静止态保留细腻光学折射，拖曳/滑动时瞬间增强为视频同款放大透镜与色散
                        val lensStrength = lerp(0.55f, 1.0f, activeMotion)
                        lens(
                            refractionHeight = 11.dp.toPx() * lensStrength,
                            refractionAmount = 16.dp.toPx() * lensStrength,
                            depthEffect = true,
                            chromaticAberration = true,
                        )
                    },
                    highlight = {
                        Highlight.Default.copy(alpha = lerp(0.75f, 1.0f, activeMotion))
                    },
                    shadow = {
                        Shadow(
                            radius = lerp(10f, 20f, activeMotion).dp,
                            color = Color.Black.copy(alpha = if (isDark) 0.30f else 0.12f),
                            alpha = lerp(0.45f, 1.0f, activeMotion),
                        )
                    },
                    innerShadow = {
                        InnerShadow(
                            radius = 8.dp * activeMotion,
                            alpha = activeMotion,
                        )
                    },
                    layerBlock = {
                        val popScale = lerp(1f, 1.24f, pressProgress)
                        val velocityStretch = if (motionEnabled) {
                            (distToRest * 0.28f).fastCoerceIn(0f, 0.20f)
                        } else {
                            0f
                        }
                        scaleX = popScale * (1f + velocityStretch)
                        scaleY = popScale * (1f - velocityStretch * 0.35f)
                    },
                    onDrawSurface = {
                        // 极清透液滴洗色：绝不覆盖成实色块，保留下方折射放大后的清晰文字与图标
                        drawRect(
                            if (isDark) Color.White.copy(alpha = lerp(0.10f, 0.04f, activeMotion))
                            else Color.Black.copy(alpha = lerp(0.06f, 0.02f, activeMotion)),
                        )
                    },
                )
                .height(56.dp)
                .fillMaxWidth(1f / tabCount),
        )
    }
}
