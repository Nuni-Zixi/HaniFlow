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
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val SEARCH_GENRE_RES = listOf(
    "" to R.string.genre_all,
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

private val JAVCHU_SEARCH_GENRE_RES = listOf(
    "" to R.string.genre_all,
    "日本AV" to R.string.genre_jav_jp,
    "素人業餘" to R.string.genre_jav_amateur,
    "高清無碼" to R.string.genre_jav_uncensored,
    "AI解碼" to R.string.genre_jav_ai_decensor,
    "國產AV" to R.string.genre_jav_cn,
    "國產素人" to R.string.genre_jav_cn_amateur,
)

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
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val keyboard = LocalSoftwareKeyboardController.current
    val cs = MaterialTheme.colorScheme
    val pageBackdrop = rememberLayerBackdrop()
    val activeSite by prefs.activeSite.collectAsState()
    val storageSettings by prefs.storageSettings.collectAsState()
    val networkSettings by prefs.networkSettings.collectAsState()
    val genreOptions = remember(activeSite) { activeSite.searchGenres() }
    val showSortBar = activeSite == SiteSource.HANIME1 || activeSite == SiteSource.JAVCHU
    val gridState = rememberLazyGridState()

    var queryText by remember(initialFilter) { mutableStateOf(initialFilter.query) }
    var selectedGenre by remember(initialFilter) { mutableStateOf(initialFilter.genre) }
    var selectedSort by remember(initialFilter) { mutableStateOf(initialFilter.sort) }
    var selectedTag by remember(initialFilter) { mutableStateOf(initialFilter.tag) }

    val cacheHit = storageSettings.keepPageCache &&
        pageCache.lastSearchFilter == initialFilter &&
        pageCache.lastSearchItems.isNotEmpty()

    var items by remember { mutableStateOf(if (cacheHit) pageCache.lastSearchItems else emptyList()) }
    var currentPage by remember { mutableIntStateOf(if (cacheHit) pageCache.lastSearchPage else 1) }
    var maxPage by remember { mutableIntStateOf(if (cacheHit) pageCache.lastSearchMaxPage else 1) }
    var isLoading by remember { mutableStateOf(!cacheHit) }
    var isLoadingMore by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    // 实时联想匹配（输入关键词即时显示当前站点最多 10 条带封面与标题的直达结果）
    var suggestions by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
    var suggestionsLoading by remember { mutableStateOf(false) }
    var showSuggestions by remember { mutableStateOf(false) }

    LaunchedEffect(queryText, activeSite, showSuggestions) {
        val q = queryText.trim()
        if (!showSuggestions || q.isEmpty()) {
            suggestions = emptyList()
            suggestionsLoading = false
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
        delay(320L)
        network.fetchSearchSuggestions(q, limit = 10)
            .onSuccess { remote ->
                val combined = (remote + localMatches).distinctBy { it.videoCode }.take(10)
                suggestions = combined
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
    val hasSortRow = activeSite == SiteSource.HANIME1 || activeSite == SiteSource.JAVCHU
    val animatedTopPad by animateDpAsState(
        targetValue = statusBarTop + when {
            !filtersExpanded -> 68.dp
            hasSortRow && selectedTag.isNotBlank() -> 212.dp
            hasSortRow -> 168.dp
            selectedTag.isNotBlank() -> 164.dp
            else -> 122.dp
        },
        animationSpec = spring(dampingRatio = 0.92f, stiffness = 420f),
        label = "search_content_top_pad",
    )

    fun executeSearch(page: Int, append: Boolean) {
        scope.launch {
            if (append) isLoadingMore = true else isLoading = true
            errorMsg = null
            val filter = SearchFilter(
                query = queryText.trim(),
                genre = selectedGenre,
                sort = selectedSort,
                tag = selectedTag,
            )
            network.searchVideos(filter, page)
                .onSuccess { res ->
                    currentPage = res.currentPage
                    maxPage = res.maxPage
                    val merged = if (append) {
                        (items + res.items).distinctBy { it.videoCode }
                    } else {
                        res.items
                    }
                    items = merged
                    pageCache.lastSearchFilter = filter
                    pageCache.lastSearchItems = merged
                    pageCache.lastSearchPage = res.currentPage
                    pageCache.lastSearchMaxPage = res.maxPage
                    isLoading = false
                    isLoadingMore = false
                }
                .onFailure { err ->
                    errorMsg = err.message ?: context.getString(R.string.error_network_default)
                    isLoading = false
                    isLoadingMore = false
                }
        }
    }

    LaunchedEffect(initialFilter, activeSite, networkSettings.baseUrl) {
        if (!(storageSettings.keepPageCache && pageCache.lastSearchFilter == initialFilter && pageCache.lastSearchItems.isNotEmpty())) {
            executeSearch(page = 1, append = false)
        }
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
            isLoading && items.isEmpty() -> GlassLoadingBox(
                stringResource(R.string.loading_site, activeSite.displayHost),
            )
            errorMsg != null && items.isEmpty() -> GlassErrorPanel(
                message = errorMsg.orEmpty(),
                onRetry = { executeSearch(1, append = false) },
            )
            items.isEmpty() -> Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.search_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onSurfaceVariant,
                )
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

                    if (currentPage < maxPage) {
                        item(span = { GridItemSpan(2) }) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (isLoadingMore) {
                                    CircularProgressIndicator(
                                        color = cs.primary,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(26.dp),
                                    )
                                } else {
                                    LiquidGlassCapsule(
                                        onClick = {
                                            executeSearch(currentPage + 1, append = true)
                                        },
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
                                }
                            }
                        }
                    }
                }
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
                    backdrop = pageBackdrop,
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
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(
                                    onSearch = {
                                        showSuggestions = false
                                        keyboard?.hide()
                                        executeSearch(1, append = false)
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
                                    executeSearch(1, append = false)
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
                        executeSearch(1, append = false)
                    },
                    backdrop = pageBackdrop,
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
                                    backdrop = pageBackdrop,
                                    onClick = {
                                        selectedTag = ""
                                        executeSearch(1, append = false)
                                    },
                                )
                            }
                        }

                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(genreOptions, key = { "g_${it.first}" }) { (param, labelRes) ->
                                LiquidGlassChip(
                                    text = stringResource(labelRes),
                                    selected = selectedGenre == param,
                                    backdrop = pageBackdrop,
                                    onClick = {
                                        selectedGenre = param
                                        executeSearch(1, append = false)
                                    },
                                )
                            }
                        }

                        if (showSortBar) {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                items(SEARCH_SORT_RES, key = { "s_${it.first}" }) { (param, labelRes) ->
                                    LiquidGlassChip(
                                        text = stringResource(labelRes),
                                        selected = selectedSort == param,
                                        backdrop = pageBackdrop,
                                        onClick = {
                                            selectedSort = param
                                            executeSearch(1, append = false)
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
                                text = stringResource(R.string.search_suggestions_empty),
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            )
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxWidth(),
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
