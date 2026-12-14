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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.haniglass.app.R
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
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlinx.coroutines.launch

private val QUICK_GENRE_RES = listOf(
    "裏番" to R.string.genre_hentai,
    "泡麵番" to R.string.genre_short,
    "Motion Anime" to R.string.genre_motion,
    "3DCG" to R.string.genre_3dcg,
    "2.5D" to R.string.genre_25d,
    "2D動畫" to R.string.genre_2d,
    "AI生成" to R.string.genre_ai,
    "MMD" to R.string.genre_mmd,
    "Cosplay" to R.string.genre_cosplay,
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
    val pageBackdrop = rememberLayerBackdrop()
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
                    errorMsg = err.message ?: context.getString(R.string.error_network_default)
                    isLoading = false
                }
        }
    }

    LaunchedEffect(Unit) {
        if (homeData == null) loadHome()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // 底层滚动内容层：供悬浮液态玻璃顶栏实时光学采样折射
        Box(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(pageBackdrop),
        ) {
            when {
                isLoading && homeData == null -> GlassLoadingBox(stringResource(R.string.loading_home))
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
                        contentPadding = PaddingValues(top = 104.dp, bottom = 112.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        item(key = "quick_genres") {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                items(QUICK_GENRE_RES, key = { it.first }) { (genreParam, labelRes) ->
                                    LiquidGlassChip(
                                        text = stringResource(labelRes),
                                        selected = false,
                                        backdrop = null,
                                        onClick = { onOpenGenreSearch(genreParam) },
                                    )
                                }
                            }
                        }

                        data?.banner?.let { banner ->
                            item(key = "hero_banner") {
                                HeroGlassBanner(
                                    banner = banner,
                                    onClick = { banner.videoCode?.let(onOpenVideo) },
                                )
                            }
                        }

                        data?.sections?.forEach { section ->
                            item(key = section.id) {
                                Column {
                                    LiquidGlassSectionHeader(
                                        title = section.title,
                                        actionText = if (section.genreQuery != null) stringResource(R.string.action_more) else null,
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
        }

        // 悬浮真液态玻璃顶栏：实时折射下方滑过的视频封面与文字
        HomeFloatingGlassTopBar(
            backdrop = pageBackdrop,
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
    backdrop: Backdrop,
    activeAnime4KBadge: String,
    onRefresh: () -> Unit,
    onSearchClick: () -> Unit,
    onPluginClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    LiquidGlassCapsule(
        modifier = modifier.fillMaxWidth(),
        backdrop = backdrop,
        elevated = true,
        refractionHeight = 14.dp,
        refractionAmount = 26.dp,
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
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = cs.onSurface,
                )
                Spacer(Modifier.width(8.dp))
                LiquidGlassCapsule(
                    modifier = Modifier.clickable(onClick = onPluginClick),
                    backdrop = null,
                    elevated = false,
                    tint = cs.primaryContainer.copy(alpha = 0.85f),
                ) {
                    Text(
                        text = "A4K:$activeAnime4KBadge",
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LiquidGlassIconButton(
                    icon = GlassIcons.Search,
                    contentDescription = stringResource(R.string.action_search),
                    onClick = onSearchClick,
                    backdrop = null,
                    size = 36.dp,
                )
                LiquidGlassIconButton(
                    icon = GlassIcons.Refresh,
                    contentDescription = stringResource(R.string.action_refresh),
                    onClick = onRefresh,
                    backdrop = null,
                    size = 36.dp,
                )
            }
        }
    }
}
