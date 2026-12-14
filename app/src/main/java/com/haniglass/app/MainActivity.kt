package com.haniglass.app

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.haniglass.app.data.SearchFilter
import com.haniglass.app.ui.glass.GlassIcons
import com.haniglass.app.ui.glass.HaniGlassTheme
import com.haniglass.app.ui.glass.LiquidGlassCapsule
import com.haniglass.app.ui.glass.LocalIsDarkTheme
import com.haniglass.app.ui.screens.HomeScreen
import com.haniglass.app.ui.screens.LibraryScreen
import com.haniglass.app.ui.screens.SearchScreen
import com.haniglass.app.ui.screens.SettingsScreen
import com.haniglass.app.ui.screens.VideoScreen
import com.haniglass.app.util.LocaleHelper
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop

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

                // 随浅色/深色主题同步状态栏与导航栏图标亮度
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

                // 根 Backdrop 采集层：捕获整个页面内容供底部悬浮液态玻璃导航胶囊实时折射
                val rootBackdrop = rememberLayerBackdrop()

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(cs.background),
                ) {
                    if (activeVideoCode != null) {
                        VideoScreen(
                            videoCode = activeVideoCode,
                            network = app.network,
                            prefs = app.prefs,
                            anime4kManager = app.anime4kManager,
                            onBack = {
                                if (videoBackStack.isNotEmpty()) {
                                    videoBackStack.removeAt(videoBackStack.lastIndex)
                                }
                            },
                            onOpenVideo = { nextCode ->
                                if (nextCode != activeVideoCode) {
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
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .layerBackdrop(rootBackdrop),
                        ) {
                            when (currentTab) {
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

                        // 底部真液态玻璃悬浮导航胶囊（实时折射下方滑过的卡片与封面）
                        FloatingLiquidGlassNavBar(
                            backdrop = rootBackdrop,
                            currentTab = currentTab,
                            onSelectTab = { currentTab = it },
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .navigationBarsPadding()
                                .padding(horizontal = 24.dp, vertical = 14.dp),
                        )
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
    LiquidGlassCapsule(
        modifier = modifier,
        backdrop = backdrop,
        elevated = true,
        refractionHeight = 16.dp,
        refractionAmount = 32.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MainTab.entries.forEach { tab ->
                val selected = tab == currentTab
                val interaction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .then(
                            if (selected) {
                                Modifier.background(cs.primaryContainer.copy(alpha = 0.72f))
                            } else {
                                Modifier
                            },
                        )
                        .clickable(interactionSource = interaction, indication = null) {
                            onSelectTab(tab)
                        },
                ) {
                    val label = stringResource(tab.labelRes)
                    Column(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 7.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = label,
                            tint = if (selected) cs.onPrimaryContainer else cs.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) cs.onPrimaryContainer else cs.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
