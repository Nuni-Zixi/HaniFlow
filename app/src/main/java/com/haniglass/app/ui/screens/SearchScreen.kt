package com.haniglass.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import com.haniglass.app.R
import com.haniglass.app.data.AppPrefs
import com.haniglass.app.data.HanimeNetwork
import com.haniglass.app.data.PageCacheStore
import com.haniglass.app.data.SearchFilter
import com.haniglass.app.data.SiteSource
import com.haniglass.app.data.VideoItem
import com.haniglass.app.ui.components.GlassErrorPanel
import com.haniglass.app.ui.components.GlassLoadingBox
import com.haniglass.app.ui.components.GlassVideoCard
import com.haniglass.app.ui.glass.CoverAsyncImage
import com.haniglass.app.ui.glass.CoverBlurOverlay
import com.haniglass.app.ui.glass.GlassIcons
import com.haniglass.app.ui.glass.LiquidGlassCapsule
import com.haniglass.app.ui.glass.LiquidGlassChip
import com.haniglass.app.ui.glass.LiquidGlassIconButton
import com.haniglass.app.ui.glass.LiquidSprings
import com.haniglass.app.ui.glass.LocalBlurCovers
import com.haniglass.app.ui.glass.LocalIsDarkTheme
import com.haniglass.app.ui.glass.MonetGlassCanvas
import com.haniglass.app.ui.glass.coverBlurEffect
import com.haniglass.app.ui.glass.jellyClickable
import com.kyant.backdrop.Backdrop
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val SEARCH_SORT_RES = listOf(
    "" to R.string.sort_default,
    "最新上市" to R.string.sort_latest_release,
    "最新上傳" to R.string.sort_latest_upload,
    "本日排行" to R.string.sort_daily_rank,
    "本週排行" to R.string.sort_weekly_rank,
    "本月排行" to R.string.sort_monthly_rank,
    "觀看次數" to R.string.sort_most_views,
)

@Composable
fun SearchScreen(
    network: HanimeNetwork,
    prefs: AppPrefs,
    pageCache: PageCacheStore,
    sharedBackdrop: Backdrop,
    initialFilter: SearchFilter,
    onOpenVideo: (String) -> Unit,
    // 同一 genre/tag 重复点入时 initialFilter 相等、remember 不会重置，
    // 入口处递增 nonce 强制按新筛选重新进入
    searchNonce: Int = 0,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val keyboard = LocalSoftwareKeyboardController.current
    val cs = MaterialTheme.colorScheme
    val activeSite by prefs.activeSite.collectAsState()
    val storageSettings by prefs.storageSettings.collectAsState()
    val networkSettings by prefs.networkSettings.collectAsState()
    val genreOptions = remember(activeSite) { activeSite.searchGenres() }
    // 排序词表为 Hanime1 专用；JavChu 是否接受未验证，先隐藏避免点排序把列表打空
    val showSortBar = activeSite == SiteSource.HANIME1
    val gridState = rememberLazyGridState()

    var queryText by remember(initialFilter, activeSite, searchNonce) { mutableStateOf(initialFilter.query) }
    var selectedGenre by remember(initialFilter, activeSite, searchNonce) { mutableStateOf(initialFilter.genre) }
    var selectedSort by remember(initialFilter, activeSite, searchNonce) { mutableStateOf(initialFilter.sort) }
    var selectedTag by remember(initialFilter, activeSite, searchNonce) { mutableStateOf(initialFilter.tag) }

    // 缓存必须同站同镜像才可复用，切站/换镜像后旧结果不得冒充当前搜索
    fun cacheValidFor(filter: SearchFilter): Boolean =
        storageSettings.keepPageCache &&
            pageCache.lastSearchFilter == filter &&
            pageCache.lastSearchSiteId == activeSite.id &&
            pageCache.lastSearchBaseUrl == network.currentBaseUrl() &&
            pageCache.lastSearchItems.isNotEmpty()

    val cacheHit = cacheValidFor(initialFilter)

    var items by remember { mutableStateOf(if (cacheHit) pageCache.lastSearchItems else emptyList()) }
    var currentPage by remember { mutableIntStateOf(if (cacheHit) pageCache.lastSearchPage else 1) }
    var maxPage by remember { mutableIntStateOf(if (cacheHit) pageCache.lastSearchMaxPage else 1) }
    var isLoading by remember { mutableStateOf(!cacheHit) }
    var isLoadingMore by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    // 当前列表实际对应的筛选（加载更多/重试以它为准，不受输入框未提交文字影响）
    var displayedFilter by remember {
        mutableStateOf<SearchFilter?>(if (cacheHit) initialFilter else null)
    }
    var displayedSiteId by remember { mutableStateOf<String?>(if (cacheHit) activeSite.id else null) }
    // 失败请求留档，页脚/错误面板重试时原样重发
    var failedRequest by remember { mutableStateOf<Triple<SearchFilter, Int, Boolean>?>(null) }
    // 请求代次 + Job 取消：快速改词/连点/切站后，过期结果绝不覆盖新结果
    var requestSeq by remember { mutableIntStateOf(0) }
    var searchJob by remember { mutableStateOf<Job?>(null) }
    var inFlightKey by remember { mutableStateOf<String?>(null) }
    var lastSuccessKey by remember { mutableStateOf<String?>(null) }

    // 实时联想匹配（输入关键词即时显示当前站点最多 10 条带封面与标题的直达结果）
    var suggestions by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
    var suggestionsLoading by remember { mutableStateOf(false) }
    var suggestionsFailed by remember { mutableStateOf(false) }
    var showSuggestions by remember { mutableStateOf(false) }
    // 同词同站联想结果缓存：删字回退/重开下拉不重复发整页搜索请求
    var suggestionCacheKey by remember { mutableStateOf<String?>(null) }
    var suggestionCacheItems by remember { mutableStateOf<List<VideoItem>>(emptyList()) }

    LaunchedEffect(queryText, activeSite, showSuggestions) {
        val q = queryText.trim()
        if (!showSuggestions || q.isEmpty()) {
            suggestions = emptyList()
            suggestionsLoading = false
            suggestionsFailed = false
            return@LaunchedEffect
        }
        val cacheKey = "${activeSite.id}|$q"
        if (suggestionCacheKey == cacheKey) {
            suggestions = suggestionCacheItems
            suggestionsLoading = false
            suggestionsFailed = false
            return@LaunchedEffect
        }
        // 先秒级匹配本地首页缓存，消除输入等待感
        val localMatches = pageCache.homeData.value?.sections
            ?.flatMap { it.items }
            ?.distinctBy { it.videoCode }
            ?.filter { it.title.contains(q, ignoreCase = true) || it.artist.contains(q, ignoreCase = true) }
            ?.take(10)
            .orEmpty()
        if (localMatches.isNotEmpty()) {
            suggestions = localMatches
        }
        suggestionsLoading = true
        suggestionsFailed = false
        // 防抖：连续输入只在停顿后发一次请求；query 变化时本 effect 被取消，
        // 过期联想结果不会回填（阻塞式 OkHttp 完成后协程取消点会丢弃结果）
        delay(320L)
        network.fetchSearchSuggestions(q, limit = 10, site = activeSite)
            .onSuccess { remote ->
                val combined = (remote + localMatches).distinctBy { it.videoCode }.take(10)
                suggestions = combined
                suggestionCacheKey = cacheKey
                suggestionCacheItems = combined
            }
            .onFailure {
                // 区分「无匹配」与「网络失败」，本地匹配仍保留展示
                suggestionsFailed = localMatches.isEmpty()
                if (localMatches.isNotEmpty()) suggestions = localMatches
            }
        suggestionsLoading = false
    }

    var filtersExpanded by remember { mutableStateOf(true) }
    val scrollConnection = remember(gridState) {
        object : NestedScrollConnection {
            private var scrollAccum = 0f
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                val dy = available.y
                if ((dy < 0f && scrollAccum > 0f) || (dy > 0f && scrollAccum < 0f)) {
                    scrollAccum = 0f
                }
                scrollAccum += dy
                val pastTop = gridState.firstVisibleItemIndex > 0 || gridState.firstVisibleItemScrollOffset > 48
                if (scrollAccum < -42f && pastTop) {
                    if (filtersExpanded) filtersExpanded = false
                    scrollAccum = 0f
                } else if (scrollAccum > 42f) {
                    if (!filtersExpanded) filtersExpanded = true
                    scrollAccum = 0f
                }
                return Offset.Zero
            }
        }
    }
    LaunchedEffect(gridState.firstVisibleItemIndex, gridState.firstVisibleItemScrollOffset) {
        if (gridState.firstVisibleItemIndex == 0 && gridState.firstVisibleItemScrollOffset < 24) {
            filtersExpanded = true
        }
    }

    val splitProgress by animateFloatAsState(
        targetValue = if (filtersExpanded) 1f else 0f,
        animationSpec = LiquidSprings.HeaderSmooth,
        label = "search_glass_split",
    )
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val hasSortRow = activeSite == SiteSource.HANIME1
    val animatedTopPad by animateDpAsState(
        // 按实际行高计算：顶栏 8+50，筛选区上距 6，chip 行 42+8，标签行 42+4，底部呼吸 8
        targetValue = statusBarTop + when {
            !filtersExpanded -> 68.dp
            hasSortRow && selectedTag.isNotBlank() -> 218.dp
            hasSortRow -> 172.dp
            selectedTag.isNotBlank() -> 168.dp
            else -> 122.dp
        },
        animationSpec = spring(dampingRatio = 0.92f, stiffness = 420f),
        label = "search_content_top_pad",
    )

    fun currentFilter(): SearchFilter = SearchFilter(
        query = queryText.trim(),
        genre = selectedGenre,
        sort = selectedSort,
        tag = selectedTag,
    )

    /**
     * 按站点能力规范化筛选，并同步回 UI 选中态，保证胶囊显示与实际请求一致：
     * 路径式站点（PornBest/HentaiClub/HentaiCity）query > tag > genre 互斥，
     * 排序仅 Hanime1 支持。
     */
    fun normalizeFilter(raw: SearchFilter): SearchFilter {
        val pathSite = activeSite == SiteSource.PORNBEST ||
            activeSite == SiteSource.HENTAICLUB ||
            activeSite == SiteSource.HENTAICITY
        val normalized = when {
            pathSite && raw.query.isNotBlank() -> raw.copy(genre = "", tag = "", sort = "")
            pathSite && raw.tag.isNotBlank() -> raw.copy(genre = "", sort = "")
            pathSite -> raw.copy(sort = "")
            activeSite != SiteSource.HANIME1 -> raw.copy(sort = "")
            else -> raw
        }
        if (normalized.genre != selectedGenre) selectedGenre = normalized.genre
        if (normalized.tag != selectedTag) selectedTag = normalized.tag
        if (normalized.sort != selectedSort) selectedSort = normalized.sort
        return normalized
    }

    fun requestKey(filter: SearchFilter, page: Int): String =
        "${activeSite.id}|${network.currentBaseUrl()}|$page|${filter.query}|${filter.genre}|${filter.sort}|${filter.tag}"

    fun executeSearch(
        filter: SearchFilter,
        page: Int,
        append: Boolean,
        force: Boolean = false,
    ) {
        val normalized = normalizeFilter(filter)
        val key = requestKey(normalized, page)
        // 随机图集每次点击都要换一批，不参与相同请求去重
        val isRandomGenre = normalized.genre == "r15rand" || normalized.genre == "r18rand"
        if (!force && !isRandomGenre) {
            if (inFlightKey == key) return
            if (!append && lastSuccessKey == key && displayedFilter == normalized &&
                displayedSiteId == activeSite.id
            ) {
                return
            }
        }
        if (append && (isLoading || isLoadingMore)) return

        val siteAtSubmit = activeSite
        val seq = ++requestSeq
        searchJob?.cancel()
        inFlightKey = key
        errorMsg = null
        failedRequest = null
        if (append) {
            isLoadingMore = true
        } else {
            isLoading = true
            isLoadingMore = false
            // 筛选/站点已变：立即清掉旧列表，避免旧站卡片在新站下展示甚至被点开；
            // 同筛选刷新则保留列表不闪烁
            if (displayedFilter != normalized || displayedSiteId != siteAtSubmit.id) {
                items = emptyList()
                currentPage = 1
                maxPage = 1
            }
        }
        val previousDisplayed = displayedFilter
        searchJob = scope.launch {
            network.searchVideos(normalized, page, site = siteAtSubmit)
                .onSuccess { res ->
                    if (seq != requestSeq) return@onSuccess
                    inFlightKey = null
                    if (!append) lastSuccessKey = key
                    displayedFilter = normalized
                    displayedSiteId = siteAtSubmit.id
                    if (append) {
                        val merged = (items + res.items).distinctBy { it.videoCode }
                        currentPage = res.currentPage
                        // 本页没有带来任何新条目（空页/站点忽略分页参数回同一页）：
                        // 判定已到末尾，杜绝无限加载更多
                        maxPage = if (merged.size == items.size) {
                            res.currentPage
                        } else {
                            maxOf(res.maxPage, res.currentPage)
                        }
                        items = merged
                    } else {
                        currentPage = res.currentPage
                        items = res.items.distinctBy { it.videoCode }
                        maxPage = if (items.isEmpty()) 1 else maxOf(res.maxPage, res.currentPage)
                        if (previousDisplayed != normalized) {
                            scope.launch { runCatching { gridState.scrollToItem(0) } }
                        }
                    }
                    pageCache.lastSearchFilter = normalized
                    pageCache.lastSearchItems = items
                    pageCache.lastSearchPage = currentPage
                    pageCache.lastSearchMaxPage = maxPage
                    pageCache.lastSearchSiteId = siteAtSubmit.id
                    pageCache.lastSearchBaseUrl = network.currentBaseUrl()
                    isLoading = false
                    isLoadingMore = false
                }
                .onFailure { err ->
                    if (seq != requestSeq) return@onFailure
                    inFlightKey = null
                    errorMsg = err.message ?: context.getString(R.string.error_network_default)
                    failedRequest = Triple(normalized, page, append)
                    isLoading = false
                    isLoadingMore = false
                }
        }
    }

    fun submitSearch(force: Boolean = false) {
        executeSearch(currentFilter(), page = 1, append = false, force = force)
    }

    fun loadNextPage() {
        val filter = displayedFilter ?: return
        if (isLoading || isLoadingMore || errorMsg != null) return
        if (currentPage >= maxPage) return
        executeSearch(filter, page = currentPage + 1, append = true)
    }

    LaunchedEffect(initialFilter, activeSite, networkSettings.baseUrl, searchNonce) {
        if (cacheValidFor(initialFilter)) {
            // 恢复缓存列表（含同筛选重复点入时清掉页内改动）
            items = pageCache.lastSearchItems
            currentPage = pageCache.lastSearchPage
            maxPage = pageCache.lastSearchMaxPage
            displayedFilter = initialFilter
            displayedSiteId = activeSite.id
            lastSuccessKey = requestKey(normalizeFilter(initialFilter), 1)
            errorMsg = null
            failedRequest = null
            isLoading = false
            isLoadingMore = false
        } else {
            executeSearch(initialFilter, page = 1, append = false, force = true)
        }
    }

    // 滚动接近底部自动加载下一页（页脚按钮保留为手动兜底）
    LaunchedEffect(gridState, items.size, currentPage, maxPage, isLoading, isLoadingMore, errorMsg) {
        snapshotFlow { gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1 }
            .collect { lastVisible ->
                if (lastVisible >= items.size - 4 && items.isNotEmpty()) {
                    loadNextPage()
                }
            }
    }

    // 选中胶囊自动滚入可见区（深位分类如 HentaiCity 的 voyeur 初始在屏外）
    val genreRowState = rememberLazyListState()
    val sortRowState = rememberLazyListState()
    LaunchedEffect(selectedGenre, genreOptions) {
        val idx = genreOptions.indexOfFirst { it.first == selectedGenre }
        if (idx > 0) runCatching { genreRowState.animateScrollToItem(idx) }
    }
    LaunchedEffect(selectedSort) {
        val idx = SEARCH_SORT_RES.indexOfFirst { it.first == selectedSort }
        if (idx > 0) runCatching { sortRowState.animateScrollToItem(idx) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(scrollConnection),
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
        ) {
            MonetGlassCanvas(modifier = Modifier.fillMaxSize())
            when {
            isLoading && items.isEmpty() -> GlassLoadingBox(
                stringResource(R.string.loading_site, activeSite.displayHost),
                modifier = Modifier.padding(top = animatedTopPad, bottom = 118.dp),
            )
            errorMsg != null && items.isEmpty() -> GlassErrorPanel(
                message = errorMsg.orEmpty(),
                onRetry = {
                    val failed = failedRequest
                    if (failed != null) {
                        executeSearch(failed.first, failed.second, failed.third, force = true)
                    } else {
                        submitSearch(force = true)
                    }
                },
                modifier = Modifier.padding(top = animatedTopPad, bottom = 118.dp),
            )
            items.isEmpty() -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = animatedTopPad, bottom = 118.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = stringResource(R.string.search_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = cs.onSurfaceVariant,
                    )
                    if (queryText.isNotBlank() || selectedTag.isNotBlank() ||
                        selectedGenre.isNotBlank() || selectedSort.isNotBlank()
                    ) {
                        Spacer(Modifier.height(14.dp))
                        LiquidGlassCapsule(
                            onClick = {
                                queryText = ""
                                selectedTag = ""
                                selectedGenre = ""
                                selectedSort = ""
                                showSuggestions = false
                                executeSearch(SearchFilter(), page = 1, append = false)
                            },
                            backdrop = null,
                            elevated = false,
                        ) {
                            Text(
                                text = stringResource(R.string.search_clear_filters),
                                style = MaterialTheme.typography.labelLarge,
                                color = cs.primary,
                                modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                            )
                        }
                    }
                }
            }
            else -> {
                LazyVerticalGrid(
                    state = gridState,
                    columns = GridCells.Fixed(2),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = animatedTopPad,
                        bottom = 118.dp,
                    ),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(items, key = { it.videoCode }) { item ->
                        GlassVideoCard(
                            item = item,
                            onClick = { onOpenVideo(item.videoCode) },
                        )
                    }

                    item(span = { GridItemSpan(2) }, key = "search_footer") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            when {
                                isLoadingMore -> CircularProgressIndicator(
                                    color = cs.primary,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(26.dp),
                                )
                                // 加载更多/刷新失败但列表还在：页脚明示错误并可原样重试，
                                // 不再静默保留旧列表装作无事发生
                                errorMsg != null -> Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Text(
                                        text = errorMsg.orEmpty(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = cs.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 16.dp),
                                    )
                                    Spacer(Modifier.height(10.dp))
                                    LiquidGlassCapsule(
                                        onClick = {
                                            val failed = failedRequest
                                            if (failed != null) {
                                                executeSearch(
                                                    failed.first, failed.second, failed.third,
                                                    force = true,
                                                )
                                            } else {
                                                submitSearch(force = true)
                                            }
                                        },
                                        backdrop = null,
                                        elevated = false,
                                    ) {
                                        Text(
                                            text = stringResource(R.string.action_retry),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = cs.primary,
                                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                                        )
                                    }
                                }
                                currentPage < maxPage -> LiquidGlassCapsule(
                                    onClick = { loadNextPage() },
                                    backdrop = null,
                                    elevated = false,
                                ) {
                                    Text(
                                        text = stringResource(R.string.search_load_more, currentPage, maxPage),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = cs.primary,
                                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                                    )
                                }
                                else -> Text(
                                    text = stringResource(R.string.search_no_more),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
        }

        // 同筛选刷新时保留列表，顶部悬浮小胶囊提示加载中（不占布局、不跳动）
        AnimatedVisibility(
            visible = isLoading && items.isNotEmpty(),
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .zIndex(1f)
                .padding(top = animatedTopPad + 10.dp),
        ) {
            LiquidGlassCapsule(backdrop = null, elevated = true) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CircularProgressIndicator(
                        color = cs.primary,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = stringResource(R.string.loading_default),
                        style = MaterialTheme.typography.labelMedium,
                        color = cs.onSurface,
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(top = 8.dp),
        ) {
            // 分离式搜索顶栏：独立输入胶囊 + 独立圆形搜索按钮
            Row(
                modifier = Modifier
                    .zIndex(2f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                LiquidGlassCapsule(
                    modifier = Modifier.weight(1f),
                    backdrop = null,
                    elevated = true,
                    refractionHeight = 15.dp,
                    refractionAmount = 24.dp,
                    blurRadius = 8.dp,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = GlassIcons.Search,
                            contentDescription = null,
                            tint = cs.primary,
                            modifier = Modifier.size(21.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Box(modifier = Modifier.weight(1f)) {
                            if (queryText.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.search_placeholder),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = cs.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            BasicTextField(
                                value = queryText,
                                onValueChange = { next ->
                                    queryText = next
                                    showSuggestions = next.isNotBlank()
                                },
                                singleLine = true,
                                textStyle = TextStyle(color = cs.onSurface, fontSize = 15.5.sp),
                                cursorBrush = SolidColor(cs.primary),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(
                                    onSearch = {
                                        showSuggestions = false
                                        keyboard?.hide()
                                        submitSearch(force = true)
                                    },
                                ),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        if (queryText.isNotEmpty() || selectedTag.isNotEmpty()) {
                            LiquidGlassIconButton(
                                icon = GlassIcons.Close,
                                contentDescription = stringResource(R.string.action_clear),
                                onClick = {
                                    queryText = ""
                                    selectedTag = ""
                                    showSuggestions = false
                                    suggestions = emptyList()
                                    executeSearch(
                                        currentFilter().copy(query = "", tag = ""),
                                        page = 1,
                                        append = false,
                                    )
                                },
                                backdrop = null,
                                size = 34.dp,
                                iconSize = 18.dp,
                            )
                        }
                    }
                }

                LiquidGlassIconButton(
                    icon = GlassIcons.Search,
                    contentDescription = stringResource(R.string.action_search),
                    onClick = {
                        showSuggestions = false
                        keyboard?.hide()
                        submitSearch(force = true)
                    },
                    backdrop = null,
                    size = 50.dp,
                    iconSize = 23.dp,
                    highlighted = true,
                )
            }

            // 联想下拉与分类筛选栏共用同一锚点 Box，关闭联想时分类栏直接原地平滑渐显，绝不跳动
            val suggestionsActive = showSuggestions && queryText.isNotBlank()
            val clampedAlpha = splitProgress.coerceIn(0f, 1f)
            Box(
                modifier = Modifier
                    .zIndex(2f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.TopStart,
            ) {
                if (clampedAlpha > 0.008f && !suggestionsActive) {
                    val mergeOffsetPx = with(density) { (-26.dp).toPx() }
                    Column(
                        modifier = Modifier
                            .zIndex(1f)
                            .fillMaxWidth()
                            .padding(top = 6.dp)
                            .graphicsLayer {
                                translationY = lerp(mergeOffsetPx, 0f, clampedAlpha)
                                scaleX = lerp(0.94f, 1f, clampedAlpha)
                                scaleY = lerp(0.86f, 1f, clampedAlpha)
                                transformOrigin = TransformOrigin(0.5f, 0f)
                                alpha = clampedAlpha
                            },
                    ) {
                        if (selectedTag.isNotBlank()) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                LiquidGlassChip(
                                    text = "# $selectedTag  ×",
                                    selected = true,
                                    backdrop = null,
                                    onClick = {
                                        selectedTag = ""
                                        executeSearch(
                                            currentFilter().copy(tag = ""),
                                            page = 1,
                                            append = false,
                                        )
                                    },
                                )
                            }
                        }

                        LazyRow(
                            state = genreRowState,
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(genreOptions, key = { "g_${it.first}" }) { (param, labelRes) ->
                                LiquidGlassChip(
                                    text = stringResource(labelRes),
                                    // 首页分区 all-popular/all-recent 归到「全部」选中态
                                    selected = selectedGenre == param ||
                                        (param.isEmpty() && selectedGenre.startsWith("all-")),
                                    backdrop = null,
                                    onClick = {
                                        selectedGenre = param
                                        // 路径式站点 query/tag 优先级高于 genre，不清会让胶囊静默失效
                                        val pathSite = activeSite == SiteSource.PORNBEST ||
                                            activeSite == SiteSource.HENTAICLUB ||
                                            activeSite == SiteSource.HENTAICITY
                                        if (pathSite) {
                                            queryText = ""
                                            selectedTag = ""
                                            showSuggestions = false
                                        }
                                        executeSearch(
                                            currentFilter().copy(
                                                genre = param,
                                                query = if (pathSite) "" else queryText.trim(),
                                                tag = if (pathSite) "" else selectedTag,
                                            ),
                                            page = 1,
                                            append = false,
                                        )
                                    },
                                )
                            }
                        }

                        if (showSortBar) {
                            LazyRow(
                                state = sortRowState,
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                items(SEARCH_SORT_RES, key = { "s_${it.first}" }) { (param, labelRes) ->
                                    LiquidGlassChip(
                                        text = stringResource(labelRes),
                                        selected = selectedSort == param,
                                        backdrop = null,
                                        onClick = {
                                            selectedSort = param
                                            executeSearch(
                                                currentFilter().copy(sort = param),
                                                page = 1,
                                                append = false,
                                            )
                                        },
                                    )
                                }
                            }
                        }
                    }
                }

                // 实时站点匹配联想下拉列表（最多 10 条带缩略图封面与标题，点击直达播放页；响应优先级高于分类筛选栏）
                androidx.compose.animation.AnimatedVisibility(
                    visible = suggestionsActive,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .zIndex(3f)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    val isDark = LocalIsDarkTheme.current
                    val panelShape = RoundedCornerShape(22.dp)
                    val panelBg = if (isDark) Color(0xFF141820).copy(alpha = 0.90f) else Color(0xFFF7F9FC).copy(alpha = 0.94f)
                    val panelBorder = if (isDark) Color.White.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.85f)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 420.dp)
                            .clip(panelShape)
                            .background(panelBg)
                            .border(1.dp, panelBorder, panelShape)
                            .padding(vertical = 8.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.search_suggestions_header, activeSite.displayName, suggestions.size),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = cs.primary,
                            )
                            if (suggestionsLoading) {
                                CircularProgressIndicator(
                                    color = cs.primary,
                                    strokeWidth = 1.8.dp,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                        }

                        if (suggestions.isEmpty() && !suggestionsLoading) {
                            Text(
                                text = stringResource(
                                    if (suggestionsFailed) {
                                        R.string.search_suggestions_failed
                                    } else {
                                        R.string.search_suggestions_empty
                                    },
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            )
                        } else {
                            LazyColumn(
                                // weight 让下拉在键盘挤压窗口高度时收缩滚动，不被键盘盖住
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f, fill = false),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                items(suggestions.take(10), key = { "sug_${it.videoCode}" }) { item ->
                                    val rowShape = RoundedCornerShape(14.dp)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .jellyClickable(isGlassExpand = false, clipShape = rowShape) {
                                                showSuggestions = false
                                                keyboard?.hide()
                                                onOpenVideo(item.videoCode)
                                            }
                                            .clip(rowShape)
                                            .padding(horizontal = 8.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .width(68.dp)
                                                .aspectRatio(16f / 10f)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(cs.surfaceVariant),
                                        ) {
                                            val blurCovers = LocalBlurCovers.current
                                            CoverAsyncImage(
                                                model = item.coverUrl,
                                                contentDescription = item.title,
                                                contentScale = ContentScale.Crop,
                                                maxDecodeWidth = 240,
                                                maxDecodeHeight = 160,
                                                blurEnabled = blurCovers,
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                            CoverBlurOverlay(enabled = blurCovers)
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = item.title,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Medium,
                                                color = cs.onSurface,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            val meta = listOf(item.artist, item.duration, item.views)
                                                .filter { it.isNotBlank() }
                                                .joinToString(" · ")
                                            if (meta.isNotBlank()) {
                                                Text(
                                                    text = meta,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = cs.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                        Icon(
                                            imageVector = GlassIcons.ChevronRight,
                                            contentDescription = null,
                                            tint = cs.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp),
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
}
