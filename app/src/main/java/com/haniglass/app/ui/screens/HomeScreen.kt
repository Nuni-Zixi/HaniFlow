package com.haniglass.app.ui.screens

import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.zIndex
import com.haniglass.app.R
import com.haniglass.app.data.AppPrefs
import com.haniglass.app.data.HanimeNetwork
import com.haniglass.app.data.HomeBanner
import com.haniglass.app.data.PageCacheStore
import com.haniglass.app.data.SiteSource
import com.haniglass.app.data.UserProfile
import com.haniglass.app.data.VideoItem
import com.haniglass.app.ui.CloudflareActivity
import com.haniglass.app.ui.components.GlassErrorPanel
import com.haniglass.app.ui.components.GlassLoadingBox
import com.haniglass.app.ui.components.GlassVideoCard
import com.haniglass.app.ui.components.HeroGlassBanner
import com.haniglass.app.ui.glass.CrispUserAvatar
import com.haniglass.app.ui.glass.GlassIcons
import com.haniglass.app.ui.glass.LiquidGlassCapsule
import com.haniglass.app.ui.glass.LiquidGlassChip
import com.haniglass.app.ui.glass.LiquidGlassIconButton
import com.haniglass.app.ui.glass.LiquidGlassSectionHeader
import com.haniglass.app.ui.glass.LiquidSprings
import com.haniglass.app.ui.glass.LocalIsDarkTheme
import com.haniglass.app.ui.glass.MonetGlassCanvas
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Calendar
import kotlin.random.Random

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    network: HanimeNetwork,
    prefs: AppPrefs,
    pageCache: PageCacheStore,
    sharedBackdrop: Backdrop,
    activeAnime4KBadge: String,
    userProfile: UserProfile?,
    onOpenDrawer: () -> Unit,
    onSwitchSite: (SiteSource) -> Unit,
    onOpenVideo: (String) -> Unit,
    onOpenPreviews: () -> Unit = {},
    onOpenGenreSearch: (String) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenPlugins: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val cs = MaterialTheme.colorScheme
    val pageBackdrop = rememberLayerBackdrop()

    val activeSite by prefs.activeSite.collectAsState()
    val storageSettings by prefs.storageSettings.collectAsState()
    val networkSettings by prefs.networkSettings.collectAsState()
    val privacySettings by prefs.privacySettings.collectAsState()
    val cachedHome by pageCache.homeData.collectAsState()

    val quickGenres = remember(activeSite) { activeSite.quickGenres() }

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
    var isRefreshing by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var hanimePreviewItems by remember { mutableStateOf<List<VideoItem>>(emptyList()) }

    LaunchedEffect(activeSite) {
        if (activeSite == SiteSource.HANIME1 && hanimePreviewItems.isEmpty()) {
            network.fetchHanime1Previews(page = 1).onSuccess { res ->
                hanimePreviewItems = res.items.take(8)
            }
        }
    }

    var categoriesExpanded by remember { mutableStateOf(true) }
    val scrollConnection = remember(listState) {
        object : NestedScrollConnection {
            private var scrollAccum = 0f
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                val dy = available.y
                if ((dy < 0f && scrollAccum > 0f) || (dy > 0f && scrollAccum < 0f)) {
                    scrollAccum = 0f
                }
                scrollAccum += dy
                val pastTop = listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 48
                if (scrollAccum < -42f && pastTop) {
                    if (categoriesExpanded) categoriesExpanded = false
                    scrollAccum = 0f
                } else if (scrollAccum > 42f) {
                    if (!categoriesExpanded) categoriesExpanded = true
                    scrollAccum = 0f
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
        animationSpec = LiquidSprings.HeaderSmooth,
        label = "home_glass_split",
    )

    fun loadHome(force: Boolean = false, showFeedback: Boolean = false) {
        if (!force && storageSettings.keepPageCache && pageCache.homeData.value != null) {
            isLoading = false
            return
        }
        scope.launch {
            if (force) {
                isRefreshing = true
                if (showFeedback) {
                    pageCache.clearAll()
                    listState.scrollToItem(0)
                }
            }
            isLoading = true
            errorMsg = null
            network.fetchHomePage()
                .onSuccess {
                    pageCache.updateHome(it)
                    isLoading = false
                    isRefreshing = false
                    if (showFeedback) {
                        Toast.makeText(
                            context,
                            context.getString(R.string.toast_refreshed, activeSite.displayName),
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                }
                .onFailure { err ->
                    val msg = err.message ?: context.getString(R.string.error_network_default)
                    errorMsg = msg
                    isLoading = false
                    isRefreshing = false
                    if (showFeedback) {
                        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                    }
                }
        }
    }

    val isDark = LocalIsDarkTheme.current
    var siteMenuExpanded by remember { mutableStateOf(false) }
    val siteSplitProgress by animateFloatAsState(
        targetValue = if (siteMenuExpanded) 1f else 0f,
        animationSpec = LiquidSprings.HeaderSmooth,
        label = "home_site_liquid_split",
    )
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val homeContentTopPad by animateDpAsState(
        targetValue = statusBarTop + if (categoriesExpanded) 122.dp else 68.dp,
        animationSpec = spring(dampingRatio = 0.92f, stiffness = 420f),
        label = "home_content_top_pad",
    )

    LaunchedEffect(listState.isScrollInProgress) {
        if (listState.isScrollInProgress && siteMenuExpanded) {
            siteMenuExpanded = false
        }
    }

    LaunchedEffect(activeSite, networkSettings.baseUrl) {
        loadHome(force = pageCache.homeData.value == null, showFeedback = false)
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
                isLoading && cachedHome == null -> GlassLoadingBox(
                    stringResource(R.string.loading_site, activeSite.displayHost),
                )
                errorMsg != null && cachedHome == null -> GlassErrorPanel(
                    message = errorMsg.orEmpty(),
                    onRetry = { loadHome(force = true, showFeedback = true) },
                    onOpenCf = {
                        context.startActivity(
                            Intent(context, CloudflareActivity::class.java)
                                .putExtra(CloudflareActivity.EXTRA_URL, network.currentBaseUrl())
                                .putExtra(CloudflareActivity.EXTRA_SITE_ID, activeSite.id),
                        )
                    },
                )
                else -> {
                    val data = cachedHome
                    // 按站点定制顶部 Hero Banner：
                    // - Hanime1：官方「新番预告」自动轮播，点击进入年/月/日新番预告时间轴；
                    // - JavChu：按当日日期随机洗牌的每日精选连续自动轮播，每天不一样；
                    // - 其余站点：默认单条精选 Banner。
                    val dailySeed = remember {
                        val cal = Calendar.getInstance()
                        cal.get(Calendar.YEAR) * 1000L + cal.get(Calendar.DAY_OF_YEAR)
                    }
                    val carouselBanners: List<Pair<HomeBanner, Boolean>> = remember(activeSite, data, hanimePreviewItems, dailySeed) {
                        when (activeSite) {
                            SiteSource.HANIME1 -> {
                                if (hanimePreviewItems.isNotEmpty()) {
                                    hanimePreviewItems.map { item ->
                                        HomeBanner(
                                            title = item.title,
                                            description = listOf(item.uploadTime, item.artist).filter { it.isNotBlank() }
                                                .joinToString(" · ")
                                                .ifBlank { context.getString(R.string.home_banner_previews_hint) },
                                            picUrl = item.coverUrl,
                                            videoCode = item.videoCode,
                                        ) to true
                                    }
                                } else {
                                    listOfNotNull(data?.banner?.let { it to true })
                                }
                            }
                            SiteSource.JAVCHU -> {
                                val pool = data?.sections?.flatMap { it.items }
                                    ?.filter { it.coverUrl.isNotBlank() }
                                    ?.distinctBy { it.videoCode }
                                    .orEmpty()
                                val picked = if (pool.isNotEmpty()) {
                                    pool.shuffled(Random(dailySeed)).take(8).map { item ->
                                        HomeBanner(
                                            title = item.title,
                                            description = listOf(item.artist, item.duration, item.views)
                                                .filter { it.isNotBlank() }
                                                .joinToString(" · "),
                                            picUrl = item.coverUrl,
                                            videoCode = item.videoCode,
                                        ) to false
                                    }
                                } else {
                                    listOfNotNull(data?.banner?.let { it to false })
                                }
                                picked
                            }
                            else -> listOfNotNull(data?.banner?.let { it to false })
                        }
                    }

                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = homeContentTopPad, bottom = 118.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        if (carouselBanners.isNotEmpty()) {
                            item(key = "hero_banner_${activeSite.id}") {
                                if (carouselBanners.size > 1) {
                                    // 支持左滑/右滑/自动轮播的真无限循环滚动 Banner（Hanime1 新番预告 & JavChu 每日精选）
                                    val count = carouselBanners.size
                                    key(activeSite.id, count) {
                                        val startPage = remember(count) {
                                            val mid = Int.MAX_VALUE / 2
                                            mid - (mid % count)
                                        }
                                        val bannerPagerState = rememberPagerState(
                                            initialPage = startPage,
                                            pageCount = { Int.MAX_VALUE },
                                        )
                                        LaunchedEffect(bannerPagerState) {
                                            while (true) {
                                                delay(4200L)
                                                if (!bannerPagerState.isScrollInProgress) {
                                                    bannerPagerState.animateScrollToPage(bannerPagerState.currentPage + 1)
                                                }
                                            }
                                        }
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            HorizontalPager(
                                                state = bannerPagerState,
                                                beyondViewportPageCount = 1,
                                                modifier = Modifier.fillMaxWidth(),
                                            ) { idx ->
                                                val realIdx = Math.floorMod(idx, count)
                                                val (b, isPreviewEntry) = carouselBanners[realIdx]
                                                val badge = when (activeSite) {
                                                    SiteSource.HANIME1 -> stringResource(R.string.home_banner_previews_badge)
                                                    SiteSource.JAVCHU -> stringResource(R.string.home_banner_daily_pick_badge)
                                                    else -> null
                                                }
                                                HeroGlassBanner(
                                                    banner = b,
                                                    badgeText = badge,
                                                    onClick = {
                                                        if (isPreviewEntry) {
                                                            onOpenPreviews()
                                                        } else {
                                                            b.videoCode?.let(onOpenVideo)
                                                        }
                                                    },
                                                )
                                            }
                                            Spacer(Modifier.height(8.dp))
                                            val activeDot = Math.floorMod(bannerPagerState.currentPage, count)
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                repeat(count) { dotIdx ->
                                                    val active = dotIdx == activeDot
                                                    Box(
                                                        modifier = Modifier
                                                            .height(6.dp)
                                                            .width(if (active) 18.dp else 6.dp)
                                                            .clip(CircleShape)
                                                            .background(
                                                                if (active) cs.primary else cs.onSurfaceVariant.copy(alpha = 0.28f),
                                                            ),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    val (b, isPreviewEntry) = carouselBanners.first()
                                    HeroGlassBanner(
                                        banner = b,
                                        badgeText = if (isPreviewEntry) stringResource(R.string.home_banner_previews_badge) else null,
                                        onClick = {
                                            if (isPreviewEntry) onOpenPreviews() else b.videoCode?.let(onOpenVideo)
                                        },
                                    )
                                }
                            }
                        }

                        data?.sections?.forEach { section ->
                            item(key = "${activeSite.id}_${section.id}") {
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
                                            key = { "${activeSite.id}_${section.id}_${it.videoCode}" },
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

        // 顶部固定分离式液态玻璃顶栏 + 随滚动融合/分裂弹出的液态玻璃分类按钮列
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
                blurAvatar = privacySettings.blurAvatar,
                activeSite = activeSite,
                activeAnime4KBadge = activeAnime4KBadge,
                isRefreshing = isRefreshing,
                siteSplitProgress = siteSplitProgress,
                onOpenDrawer = onOpenDrawer,
                onToggleSiteMenu = { siteMenuExpanded = !siteMenuExpanded },
                onRefresh = { loadHome(force = true, showFeedback = true) },
                onSearchClick = onOpenSearch,
                modifier = Modifier
                    .zIndex(3f)
                    .padding(horizontal = 16.dp),
            )

            // 点击软件名胶囊后：120Hz 液态玻璃向下拉丝分裂出 5 大站点快捷切换胶囊
            if (siteSplitProgress > 0.01f) {
                val p = siteSplitProgress.coerceIn(0f, 1.15f)
                val clampedP = p.coerceIn(0f, 1f)
                val pullDownPx = with(density) { (-44.dp).toPx() }
                Box(
                    modifier = Modifier
                        .zIndex(2f)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                ) {
                    // 液态拉丝连接颈（在展开 0.02..0.82 区间拉丝拉伸并在分裂点收细断开）
                    val bridgeStrength = when {
                        clampedP < 0.45f -> (clampedP / 0.45f)
                        clampedP < 0.86f -> (1f - (clampedP - 0.45f) / 0.41f)
                        else -> 0f
                    }.coerceIn(0f, 1f)
                    if (bridgeStrength > 0.02f) {
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(22.dp)
                                .align(Alignment.TopStart),
                        ) {
                            val cx = (size.width * 0.34f).coerceIn(90.dp.toPx(), size.width * 0.52f)
                            val topHalfW = lerp(36.dp.toPx(), 16.dp.toPx(), clampedP)
                            val waistHalfW = lerp(24.dp.toPx(), 2.5.dp.toPx(), clampedP) * bridgeStrength
                            val h = size.height * lerp(0.35f, 1.0f, clampedP)
                            val neckPath = Path().apply {
                                moveTo(cx - topHalfW, 0f)
                                cubicTo(
                                    cx - topHalfW * 0.7f, h * 0.45f,
                                    cx - waistHalfW, h * 0.55f,
                                    cx - topHalfW * 0.85f, h,
                                )
                                lineTo(cx + topHalfW * 0.85f, h)
                                cubicTo(
                                    cx + waistHalfW, h * 0.55f,
                                    cx + topHalfW * 0.7f, h * 0.45f,
                                    cx + topHalfW, 0f,
                                )
                                close()
                            }
                            val fillBrush = Brush.verticalGradient(
                                colors = if (isDark) {
                                    listOf(
                                        Color.White.copy(alpha = 0.16f * bridgeStrength),
                                        Color.White.copy(alpha = 0.07f * bridgeStrength),
                                        Color.White.copy(alpha = 0.14f * bridgeStrength),
                                    )
                                } else {
                                    listOf(
                                        Color.White.copy(alpha = 0.82f * bridgeStrength),
                                        Color.White.copy(alpha = 0.52f * bridgeStrength),
                                        Color.White.copy(alpha = 0.76f * bridgeStrength),
                                    )
                                },
                            )
                            drawPath(neckPath, brush = fillBrush)
                            drawPath(
                                neckPath,
                                color = Color.White.copy(alpha = (if (isDark) 0.28f else 0.92f) * bridgeStrength),
                                style = Stroke(width = 1.dp.toPx()),
                            )
                        }
                    }

                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp)
                            .graphicsLayer {
                                translationY = lerp(pullDownPx, 0f, clampedP)
                                scaleX = lerp(0.84f, 1f, clampedP)
                                scaleY = lerp(0.76f, 1f, clampedP)
                                transformOrigin = TransformOrigin(0.32f, 0f)
                                alpha = clampedP
                            },
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SiteSource.entries.forEachIndexed { idx, site ->
                            val fanOffsetPx = with(density) { ((idx - 1.5f) * 18.dp.toPx()) }
                            LiquidGlassChip(
                                text = site.displayName,
                                selected = activeSite == site,
                                leadingIcon = GlassIcons.Globe,
                                backdrop = pageBackdrop,
                                modifier = Modifier.graphicsLayer {
                                    translationX = lerp(-fanOffsetPx, 0f, clampedP)
                                },
                                onClick = {
                                    siteMenuExpanded = false
                                    onSwitchSite(site)
                                },
                            )
                        }
                    }
                }
            }

            val clampedAlpha = (splitProgress * (1f - siteSplitProgress.coerceIn(0f, 1f))).coerceIn(0f, 1f)
            if (clampedAlpha > 0.008f) {
                val mergeOffsetPx = with(density) { (-38.dp).toPx() }
                LazyRow(
                    modifier = Modifier
                        .zIndex(1f)
                        .fillMaxWidth()
                        .padding(top = 10.dp)
                        .graphicsLayer {
                            translationY = lerp(mergeOffsetPx, 0f, clampedAlpha)
                            scaleX = lerp(0.92f, 1f, clampedAlpha)
                            scaleY = lerp(0.80f, 1f, clampedAlpha)
                            transformOrigin = TransformOrigin(0.5f, 0f)
                            alpha = clampedAlpha
                        },
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                ) {
                    items(quickGenres, key = { "${activeSite.id}_${it.first}" }) { (genreParam, labelRes) ->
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

@Composable
private fun HomeFloatingGlassTopBar(
    backdrop: Backdrop,
    userProfile: UserProfile?,
    blurAvatar: Boolean,
    activeSite: SiteSource,
    activeAnime4KBadge: String,
    isRefreshing: Boolean,
    siteSplitProgress: Float,
    onOpenDrawer: () -> Unit,
    onToggleSiteMenu: () -> Unit,
    onRefresh: () -> Unit,
    onSearchClick: () -> Unit,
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
            modifier = Modifier.weight(1f),
        ) {
            CrispUserAvatar(
                avatarUrl = if (activeSite.supportsLogin) userProfile?.avatarUrl else null,
                contentDescription = userProfile?.username ?: stringResource(R.string.action_open_drawer),
                size = 48.dp,
                blurred = blurAvatar,
                onClick = onOpenDrawer,
            )

            LiquidGlassCapsule(
                backdrop = backdrop,
                elevated = true,
                refractionHeight = 14.dp,
                refractionAmount = 22.dp,
                blurRadius = 7.dp,
                onClick = onToggleSiteMenu,
            ) {
                Row(
                    modifier = Modifier
                        .height(48.dp)
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (activeSite == SiteSource.HANIME1) {
                            stringResource(R.string.app_name)
                        } else {
                            "${stringResource(R.string.app_name)} · ${activeSite.displayName}"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = cs.onSurface,
                        maxLines = 1,
                    )
                    Spacer(Modifier.width(5.dp))
                    Icon(
                        imageVector = GlassIcons.ChevronDown,
                        contentDescription = stringResource(R.string.home_switch_site_cd),
                        tint = cs.primary,
                        modifier = Modifier
                            .size(16.dp)
                            .graphicsLayer {
                                rotationZ = lerp(0f, 180f, siteSplitProgress.coerceIn(0f, 1f))
                            },
                    )
                    if (activeSite.supportsAnime4K && activeAnime4KBadge != "OFF") {
                        Spacer(Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(cs.primary.copy(alpha = 0.14f))
                                .padding(horizontal = 7.dp, vertical = 3.dp),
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

        Spacer(Modifier.width(8.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            LiquidGlassIconButton(
                icon = GlassIcons.Search,
                contentDescription = stringResource(R.string.action_search),
                onClick = onSearchClick,
                backdrop = backdrop,
                size = 48.dp,
                iconSize = 22.dp,
            )
            if (isRefreshing) {
                LiquidGlassCapsule(
                    backdrop = backdrop,
                    elevated = true,
                ) {
                    Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(
                            color = cs.primary,
                            strokeWidth = 2.2.dp,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            } else {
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
}
