package com.haniglass.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.haniglass.app.data.SearchFilter
import com.haniglass.app.ui.glass.GlassIcons
import com.haniglass.app.ui.glass.HaniGlassTheme
import com.haniglass.app.ui.glass.LiquidGlassBackdrop
import com.haniglass.app.ui.glass.LiquidGlassCapsule
import com.haniglass.app.ui.glass.LiquidGlassSurface
import com.haniglass.app.ui.glass.LocalGlassConfig
import com.haniglass.app.ui.screens.HomeScreen
import com.haniglass.app.ui.screens.LibraryScreen
import com.haniglass.app.ui.screens.SearchScreen
import com.haniglass.app.ui.screens.SettingsScreen
import com.haniglass.app.ui.screens.VideoScreen

private enum class MainTab(val label: String, val icon: ImageVector) {
    HOME("首页", GlassIcons.Home),
    SEARCH("发现", GlassIcons.Search),
    LIBRARY("片库", GlassIcons.Library),
    SETTINGS("插件", GlassIcons.Sparkles),
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )

        val app = application as HaniGlassApp

        setContent {
            val glassConfig by app.prefs.glassConfig.collectAsState()
            val pluginState by app.anime4kManager.state.collectAsState()

            HaniGlassTheme(config = glassConfig) {
                var currentTab by remember { mutableStateOf(MainTab.HOME) }
                var searchFilter by remember { mutableStateOf(SearchFilter()) }
                val videoBackStack = remember { mutableStateListOf<String>() }

                val activeVideoCode = videoBackStack.lastOrNull()

                if (activeVideoCode == null && currentTab != MainTab.HOME) {
                    BackHandler { currentTab = MainTab.HOME }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    // 全局统一液态玻璃环境光背景（只绘制一次，零额外 GPU 重绘）
                    LiquidGlassBackdrop()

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

                        // 悬浮液态玻璃底部导航胶囊
                        FloatingLiquidGlassNavBar(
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
    currentTab: MainTab,
    onSelectTab: (MainTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = LocalGlassConfig.current.accent.primary
    LiquidGlassCapsule(
        modifier = modifier,
        elevated = true,
        tint = Color(0xCC0D1426),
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
                        .clip(RoundedCornerShape(999.dp))
                        .clickable(interactionSource = interaction, indication = null) {
                            onSelectTab(tab)
                        },
                ) {
                    if (selected) {
                        LiquidGlassSurface(
                            shape = RoundedCornerShape(999.dp),
                            elevated = false,
                            tint = accent.copy(alpha = 0.28f),
                            borderAlpha = 0.60f,
                            useShader = false,
                        ) {
                            NavTabContent(tab = tab, selected = true, accent = accent)
                        }
                    } else {
                        NavTabContent(tab = tab, selected = false, accent = accent)
                    }
                }
            }
        }
    }
}

@Composable
private fun NavTabContent(
    tab: MainTab,
    selected: Boolean,
    accent: Color,
) {
    Column(
        modifier = Modifier.padding(horizontal = 18.dp, vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = tab.icon,
            contentDescription = tab.label,
            tint = if (selected) accent else Color.White.copy(alpha = 0.72f),
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = tab.label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) Color.White else Color.White.copy(alpha = 0.68f),
        )
    }
}
