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
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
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
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.haniglass.app.data.SearchFilter
import com.haniglass.app.ui.glass.GlassIcons
import com.haniglass.app.ui.glass.HaniGlassTheme
import com.haniglass.app.ui.glass.LiquidGlassCapsule
import com.haniglass.app.ui.glass.LiquidGlassSurface
import com.haniglass.app.ui.glass.LiquidSprings
import com.haniglass.app.ui.glass.LocalGlassConfig
import com.haniglass.app.ui.glass.LocalIsDarkTheme
import com.haniglass.app.ui.glass.rememberJellyPulseScale
import com.haniglass.app.ui.screens.HomeScreen
import com.haniglass.app.ui.screens.LibraryScreen
import com.haniglass.app.ui.screens.SearchScreen
import com.haniglass.app.ui.screens.SettingsScreen
import com.haniglass.app.ui.screens.VideoScreen
import com.haniglass.app.util.LocaleHelper
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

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
                val cs = MaterialTheme.colorScheme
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

                val rootBackdrop = rememberLayerBackdrop()

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(cs.background),
                ) {
                    // 全局页面级灵动过渡（主浏览态 ↔ 视频详情播放态）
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
                                    // Tab 间方向感知灵动滑入与弹性缩放过渡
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

                                // 底部真液态玻璃滑动果冻导航胶囊（支持点击弹跳 + 横滑拖曳切 Tab）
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

@Composable
private fun FloatingLiquidGlassNavBar(
    backdrop: Backdrop,
    currentTab: MainTab,
    onSelectTab: (MainTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val motionEnabled = LocalGlassConfig.current.enableFluidMotion
    val scope = rememberCoroutineScope()
    val tabs = MainTab.entries
    val tabCount = tabs.size

    val indicatorPos = remember { Animatable(currentTab.ordinal.toFloat()) }
    var isDragging by remember { mutableStateOf(false) }

    LaunchedEffect(currentTab, motionEnabled) {
        if (!isDragging) {
            if (motionEnabled) {
                indicatorPos.animateTo(currentTab.ordinal.toFloat(), LiquidSprings.TabSlide)
            } else {
                indicatorPos.snapTo(currentTab.ordinal.toFloat())
            }
        }
    }

    // 拖动或高速滑动时整体微膨胀果冻感
    val barScale by animateFloatAsState(
        targetValue = if (motionEnabled && isDragging) 1.03f else 1f,
        animationSpec = LiquidSprings.JellyBounce,
        label = "nav_bar_jelly",
    )

    LiquidGlassCapsule(
        modifier = modifier
            .fillMaxWidth()
            .height(64.dp)
            .graphicsLayer {
                scaleX = barScale
                scaleY = if (motionEnabled && isDragging) 0.97f else 1f
            },
        backdrop = backdrop,
        elevated = true,
        refractionHeight = 16.dp,
        refractionAmount = 32.dp,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(5.dp)
                .pointerInput(motionEnabled) {
                    if (!motionEnabled) return@pointerInput
                    detectHorizontalDragGestures(
                        onDragStart = { isDragging = true },
                        onDragCancel = {
                            isDragging = false
                            scope.launch {
                                indicatorPos.animateTo(currentTab.ordinal.toFloat(), LiquidSprings.TabSlide)
                            }
                        },
                        onDragEnd = {
                            isDragging = false
                            val targetIdx = indicatorPos.value.roundToInt().coerceIn(0, tabCount - 1)
                            onSelectTab(tabs[targetIdx])
                            scope.launch {
                                indicatorPos.animateTo(targetIdx.toFloat(), LiquidSprings.TabSlide)
                            }
                        },
                        onHorizontalDrag = { _, dragAmount ->
                            val tabWidthPx = (size.width.toFloat() / tabCount).coerceAtLeast(1f)
                            val next = (indicatorPos.value + dragAmount / tabWidthPx)
                                .coerceIn(0f, (tabCount - 1).toFloat())
                            scope.launch { indicatorPos.snapTo(next) }
                        },
                    )
                },
        ) {
            val density = LocalDensity.current
            val tabWidthDp = maxWidth / tabCount
            val tabWidthPx = with(density) { tabWidthDp.toPx() }

            // 滑动速度驱动的液态果冻拉伸形变（滑行中水平拉长、垂直轻压，落位弹性回弹）
            val distToRest = abs(indicatorPos.value - indicatorPos.value.roundToInt())
            val velocityStretch = if (motionEnabled) {
                (distToRest * 0.32f + if (isDragging) 0.08f else 0f).coerceAtMost(0.22f)
            } else {
                0f
            }

            // 滑动液态指示胶囊
            LiquidGlassSurface(
                modifier = Modifier
                    .width(tabWidthDp)
                    .fillMaxHeight()
                    .graphicsLayer {
                        translationX = indicatorPos.value * tabWidthPx
                        scaleX = 1f + velocityStretch
                        scaleY = 1f - velocityStretch * 0.42f
                    },
                shape = CircleShape,
                backdrop = null,
                elevated = false,
                tint = cs.primaryContainer.copy(alpha = 0.80f),
            ) {}

            // 四个导航项
            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                tabs.forEach { tab ->
                    val selected = tab == currentTab
                    val pulse = rememberJellyPulseScale(if (selected) currentTab else Unit)
                    val iconColor by animateColorAsState(
                        targetValue = if (selected) cs.onPrimaryContainer else cs.onSurfaceVariant,
                        animationSpec = spring(stiffness = 400f),
                        label = "tab_color",
                    )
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
                                tint = iconColor,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = stringResource(tab.labelRes),
                                style = MaterialTheme.typography.labelSmall,
                                color = iconColor,
                            )
                        }
                    }
                }
            }
        }
    }
}
