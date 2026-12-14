package com.haniglass.app.ui.screens

import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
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
import androidx.compose.material3.CircularProgressIndicator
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
import com.haniglass.app.data.PageCacheStore
import com.haniglass.app.data.SiteSource
import com.haniglass.app.data.UserProfile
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
import com.haniglass.app.ui.glass.MonetGlassCanvas
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlinx.coroutines.launch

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
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = 168.dp, bottom = 118.dp),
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
                onOpenDrawer = onOpenDrawer,
                onRefresh = { loadHome(force = true, showFeedback = true) },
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
                onClick = onPluginClick,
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
                    if (activeSite.supportsAnime4K && activeAnime4KBadge != "OFF") {
                        Spacer(Modifier.width(7.dp))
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
