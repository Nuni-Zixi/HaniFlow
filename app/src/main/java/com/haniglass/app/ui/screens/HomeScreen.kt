package com.haniglass.app.ui.screens

import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.haniglass.app.data.HanimeNetwork
import com.haniglass.app.data.HomePageData
import com.haniglass.app.ui.CloudflareActivity
import com.haniglass.app.ui.components.GlassErrorPanel
import com.haniglass.app.ui.components.GlassLoadingBox
import com.haniglass.app.ui.components.GlassVideoCard
import com.haniglass.app.ui.components.HeroGlassBanner
import com.haniglass.app.ui.glass.GlassIcons
import com.haniglass.app.ui.glass.LiquidGlassCapsule
import com.haniglass.app.ui.glass.LiquidGlassChip
import com.haniglass.app.ui.glass.LiquidGlassIconButton
import com.haniglass.app.ui.glass.LiquidGlassSectionHeader
import com.haniglass.app.ui.glass.LocalGlassConfig
import kotlinx.coroutines.launch

private val QUICK_GENRES = listOf(
    "裏番" to "里番",
    "泡麵番" to "泡面番",
    "Motion Anime" to "Motion",
    "3DCG" to "3DCG",
    "2.5D" to "2.5D",
    "2D動畫" to "2D动画",
    "AI生成" to "AI生成",
    "MMD" to "MMD",
    "Cosplay" to "Cosplay",
)

@Composable
fun HomeScreen(
    network: HanimeNetwork,
    activeAnime4KBadge: String,
    onOpenVideo: (String) -> Unit,
    onOpenGenreSearch: (String) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenPlugins: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var homeData by remember { mutableStateOf<HomePageData?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    fun loadHome() {
        scope.launch {
            isLoading = true
            errorMsg = null
            network.fetchHomePage()
                .onSuccess {
                    homeData = it
                    isLoading = false
                }
                .onFailure { err ->
                    errorMsg = err.message ?: "网络连接失败，请检查代理或切换镜像站"
                    isLoading = false
                }
        }
    }

    LaunchedEffect(Unit) {
        if (homeData == null) loadHome()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        when {
            isLoading && homeData == null -> GlassLoadingBox("正在连接 hanime1.me...")
            errorMsg != null && homeData == null -> GlassErrorPanel(
                message = errorMsg.orEmpty(),
                onRetry = ::loadHome,
                onOpenCf = {
                    context.startActivity(
                        Intent(context, CloudflareActivity::class.java)
                            .putExtra(CloudflareActivity.EXTRA_URL, network.currentBaseUrl()),
                    )
                },
            )
            else -> {
                val data = homeData
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 96.dp, bottom = 112.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    // 快捷分类胶囊
                    item(key = "quick_genres") {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(QUICK_GENRES, key = { it.first }) { (genreParam, label) ->
                                LiquidGlassChip(
                                    text = label,
                                    selected = false,
                                    onClick = { onOpenGenreSearch(genreParam) },
                                )
                            }
                        }
                    }

                    // 精选头图
                    data?.banner?.let { banner ->
                        item(key = "hero_banner") {
                            HeroGlassBanner(
                                banner = banner,
                                onClick = { banner.videoCode?.let(onOpenVideo) },
                            )
                        }
                    }

                    // 各分区视频横滑列
                    data?.sections?.forEach { section ->
                        item(key = section.id) {
                            Column {
                                LiquidGlassSectionHeader(
                                    title = section.title,
                                    actionText = if (section.genreQuery != null) "更多" else null,
                                    onActionClick = section.genreQuery?.let { g -> { onOpenGenreSearch(g) } },
                                )
                                Spacer(Modifier.height(6.dp))
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    items(
                                        items = section.items,
                                        key = { "${section.id}_${it.videoCode}" },
                                    ) { item ->
                                        GlassVideoCard(
                                            item = item,
                                            onClick = { onOpenVideo(item.videoCode) },
                                            modifier = Modifier.width(176.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 悬浮液态玻璃顶栏
        HomeFloatingGlassTopBar(
            activeAnime4KBadge = activeAnime4KBadge,
            onRefresh = ::loadHome,
            onSearchClick = onOpenSearch,
            onPluginClick = onOpenPlugins,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
        )
    }
}

@Composable
private fun HomeFloatingGlassTopBar(
    activeAnime4KBadge: String,
    onRefresh: () -> Unit,
    onSearchClick: () -> Unit,
    onPluginClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = LocalGlassConfig.current.accent.primary
    LiquidGlassCapsule(
        modifier = modifier.fillMaxWidth(),
        elevated = true,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "HaniGlass",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
                Spacer(Modifier.width(8.dp))
                LiquidGlassCapsule(
                    modifier = Modifier.clickable(onClick = onPluginClick),
                    elevated = false,
                    tint = accent.copy(alpha = 0.24f),
                ) {
                    Text(
                        text = "A4K:$activeAnime4KBadge",
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LiquidGlassIconButton(
                    icon = GlassIcons.Search,
                    contentDescription = "搜索",
                    onClick = onSearchClick,
                    size = 36.dp,
                )
                LiquidGlassIconButton(
                    icon = GlassIcons.Refresh,
                    contentDescription = "刷新",
                    onClick = onRefresh,
                    size = 36.dp,
                )
            }
        }
    }
}
