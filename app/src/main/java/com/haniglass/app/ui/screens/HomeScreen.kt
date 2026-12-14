package com.haniglass.app.ui.screens

import android.content.Intent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import com.haniglass.app.R
import com.haniglass.app.data.AppPrefs
import com.haniglass.app.data.HanimeNetwork
import com.haniglass.app.data.PageCacheStore
import com.haniglass.app.data.UserProfile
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
import com.haniglass.app.ui.glass.LiquidGlassSurface
import com.haniglass.app.ui.glass.MonetGlassCanvas
import com.haniglass.app.ui.glass.jellyClickable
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
    prefs: AppPrefs,
    pageCache: PageCacheStore,
    sharedBackdrop: Backdrop,
    activeAnime4KBadge: String,
    userProfile: UserProfile?,
    onOpenDrawer: () -> Unit,
    onOpenVideo: (String) -> Unit,
    onOpenGenreSearch: (String) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenPlugins: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val pageBackdrop = rememberLayerBackdrop()
    val storageSettings by prefs.storageSettings.collectAsState()
    val cachedHome by pageCache.homeData.collectAsState()

    // 复用上次离开主页时的滚动位置，退出视频返回零抖动、零重载
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = pageCache.homeScrollIndex,
        initialFirstVisibleItemScrollOffset = pageCache.homeScrollOffset,
    )

    DisposableEffect(listState) {
        onDispose {
            pageCache.homeScrollIndex = listState.firstVisibleItemIndex
            pageCache.homeScrollOffset = listState.firstVisibleItemScrollOffset
        }
    }

    var isLoading by remember { mutableStateOf(cachedHome == null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    var categoriesExpanded by remember { mutableStateOf(true) }
    val scrollConnection = remember(listState) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                val dy = available.y
                if (dy < -8f && (listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 32)) {
                    categoriesExpanded = false
                } else if (dy > 8f) {
                    categoriesExpanded = true
                }
                return Offset.Zero
            }
        }
    }

    LaunchedEffect(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset) {
        if (listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset < 24) {
            categoriesExpanded = true
        }
    }

    val splitProgress by animateFloatAsState(
        targetValue = if (categoriesExpanded) 1f else 0f,
        animationSpec = if (categoriesExpanded) {
            spring(dampingRatio = 0.52f, stiffness = 340f)
        } else {
            spring(dampingRatio = 0.85f, stiffness = 420f)
        },
        label = "home_glass_split",
    )

    fun loadHome(force: Boolean = false) {
        if (!force && storageSettings.keepPageCache && pageCache.homeData.value != null) {
            isLoading = false
            return
        }
        scope.launch {
            isLoading = true
            errorMsg = null
            network.fetchHomePage()
                .onSuccess {
                    pageCache.updateHome(it)
                    isLoading = false
                }
                .onFailure { err ->
                    errorMsg = err.message ?: context.getString(R.string.error_network_default)
                    isLoading = false
                }
        }
    }

    LaunchedEffect(Unit) {
        loadHome(force = false)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(scrollConnection),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(pageBackdrop),
        ) {
            MonetGlassCanvas(modifier = Modifier.fillMaxSize())
            when {
            isLoading && cachedHome == null -> GlassLoadingBox(stringResource(R.string.loading_home))
            errorMsg != null && cachedHome == null -> GlassErrorPanel(
                message = errorMsg.orEmpty(),
                onRetry = { loadHome(force = true) },
                onOpenCf = {
                    context.startActivity(
                        Intent(context, CloudflareActivity::class.java)
                            .putExtra(CloudflareActivity.EXTRA_URL, network.currentBaseUrl()),
                    )
                },
            )
            else -> {
                val data = cachedHome
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 166.dp, bottom = 118.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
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
                                            modifier = Modifier.width(178.dp),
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

        // 顶部固定液态玻璃顶栏 + 随滚动融合/分裂弹出的液态玻璃分类按钮列
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(top = 8.dp),
        ) {
            HomeFloatingGlassTopBar(
                backdrop = pageBackdrop,
                userProfile = userProfile,
                activeAnime4KBadge = activeAnime4KBadge,
                onOpenDrawer = onOpenDrawer,
                onRefresh = { loadHome(force = true) },
                onSearchClick = onOpenSearch,
                onPluginClick = onOpenPlugins,
                modifier = Modifier
                    .zIndex(2f)
                    .padding(horizontal = 16.dp),
            )

            val clampedAlpha = splitProgress.coerceIn(0f, 1f)
            if (clampedAlpha > 0.02f) {
                val mergeOffsetPx = with(density) { (-58.dp).toPx() }
                LazyRow(
                    modifier = Modifier
                        .zIndex(1f)
                        .fillMaxWidth()
                        .padding(top = 10.dp)
                        .graphicsLayer {
                            translationY = lerp(mergeOffsetPx, 0f, splitProgress)
                            scaleX = lerp(0.86f, 1f, splitProgress)
                            scaleY = lerp(0.45f, 1f, splitProgress)
                            transformOrigin = TransformOrigin(0.5f, 0f)
                            alpha = clampedAlpha
                        },
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                ) {
                    items(QUICK_GENRE_RES, key = { it.first }) { (genreParam, labelRes) ->
                        LiquidGlassChip(
                            text = stringResource(labelRes),
                            selected = false,
                            backdrop = pageBackdrop,
                            onClick = { onOpenGenreSearch(genreParam) },
                        )
                    }
                }
            }
        }
    }
}

/**
 * 分离式无色真液态玻璃顶栏：
 * 左上角圆形头像（点击打开侧边栏） | 独立软件名胶囊 | 独立 A4K 状态胶囊 | 右侧独立圆形搜索与刷新按钮
 */
@Composable
private fun HomeFloatingGlassTopBar(
    backdrop: Backdrop,
    userProfile: UserProfile?,
    activeAnime4KBadge: String,
    onOpenDrawer: () -> Unit,
    onRefresh: () -> Unit,
    onSearchClick: () -> Unit,
    onPluginClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // 1. 左上角独立圆形头像玻璃岛（点击打开侧边栏）
            LiquidGlassSurface(
                modifier = Modifier
                    .size(48.dp)
                    .jellyClickable(isGlassExpand = true, onClick = onOpenDrawer),
                shape = CircleShape,
                backdrop = backdrop,
                elevated = true,
                refractionHeight = 12.dp,
                refractionAmount = 20.dp,
                blurRadius = 6.dp,
            ) {
                if (userProfile != null && userProfile.avatarUrl.isNotBlank()) {
                    AsyncImage(
                        model = userProfile.avatarUrl,
                        contentDescription = userProfile.username,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(40.dp)
                            .clip(CircleShape)
                            .border(1.dp, cs.primary.copy(alpha = 0.45f), CircleShape),
                    )
                } else {
                    Icon(
                        imageVector = GlassIcons.Account,
                        contentDescription = stringResource(R.string.action_open_drawer),
                        tint = cs.primary,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(23.dp),
                    )
                }
            }

            // 2. 独立分离式软件名胶囊
            LiquidGlassCapsule(
                backdrop = backdrop,
                elevated = true,
                refractionHeight = 14.dp,
                refractionAmount = 22.dp,
                blurRadius = 7.dp,
                onClick = onPluginClick,
            ) {
                Row(
                    modifier = Modifier
                        .height(48.dp)
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = cs.onSurface,
                    )
                    if (activeAnime4KBadge != "OFF") {
                        Spacer(Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(cs.primary.copy(alpha = 0.14f))
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                        ) {
                            Text(
                                text = "A4K:$activeAnime4KBadge",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = cs.primary,
                            )
                        }
                    }
                }
            }
        }

        // 3. 右侧独立分离圆形搜索与刷新按钮
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            LiquidGlassIconButton(
                icon = GlassIcons.Search,
                contentDescription = stringResource(R.string.action_search),
                onClick = onSearchClick,
                backdrop = backdrop,
                size = 48.dp,
                iconSize = 22.dp,
            )
            LiquidGlassIconButton(
                icon = GlassIcons.Refresh,
                contentDescription = stringResource(R.string.action_refresh),
                onClick = onRefresh,
                backdrop = backdrop,
                size = 48.dp,
                iconSize = 22.dp,
            )
        }
    }
}
