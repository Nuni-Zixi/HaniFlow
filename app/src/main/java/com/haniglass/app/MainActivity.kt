package com.haniglass.app

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastCoerceIn
import androidx.compose.ui.util.lerp
import androidx.core.view.WindowCompat
import coil.compose.AsyncImage
import com.haniglass.app.data.SearchFilter
import com.haniglass.app.data.SiteSource
import com.haniglass.app.data.UserProfile
import com.haniglass.app.data.VideoArtist
import com.haniglass.app.ui.LoginActivity
import com.haniglass.app.ui.glass.CrispUserAvatar
import com.haniglass.app.ui.glass.GlassIcons
import com.haniglass.app.ui.glass.HaniGlassTheme
import com.haniglass.app.ui.glass.LiquidGlassCapsule
import com.haniglass.app.ui.glass.LiquidGlassChip
import com.haniglass.app.ui.glass.LiquidGlassIconButton
import com.haniglass.app.ui.glass.LiquidGlassSurface
import com.haniglass.app.ui.glass.LiquidSprings
import com.haniglass.app.ui.glass.LocalIsDarkTheme
import com.haniglass.app.ui.glass.MonetGlassCanvas
import com.haniglass.app.ui.glass.ThemeMode
import com.haniglass.app.ui.glass.jellyClickable
import com.haniglass.app.ui.glass.rememberJellyPulseScale
import com.haniglass.app.ui.screens.ArtistScreen
import com.haniglass.app.ui.screens.HomeScreen
import com.haniglass.app.ui.screens.LibraryScreen
import com.haniglass.app.ui.screens.LibraryTabs
import com.haniglass.app.ui.screens.SearchScreen
import com.haniglass.app.ui.screens.SettingsScreen
import com.haniglass.app.ui.screens.VideoLaunchTarget
import com.haniglass.app.ui.screens.VideoScreen
import com.haniglass.app.util.LocaleHelper
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign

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
        requestMaxDisplayRefreshRate()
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
            val activeSite by app.prefs.activeSite.collectAsState()
            val userProfile by app.prefs.userProfile.collectAsState()
            val privacySettings by app.prefs.privacySettings.collectAsState()
            val currentCountry by app.network.currentCountry.collectAsState()

            HaniGlassTheme(config = glassConfig) {
                val isDark = LocalIsDarkTheme.current
                val scope = rememberCoroutineScope()
                val context = LocalContext.current

                SideEffect {
                    val controller = WindowCompat.getInsetsController(window, window.decorView)
                    controller.isAppearanceLightStatusBars = !isDark
                    controller.isAppearanceLightNavigationBars = !isDark
                }

                val pagerState = rememberPagerState(initialPage = 0, pageCount = { MainTab.entries.size })
                val drawerState = rememberDrawerState(DrawerValue.Closed)

                var searchFilter by remember { mutableStateOf(SearchFilter()) }
                var requestedLibraryTab by remember { mutableIntStateOf(LibraryTabs.FAVORITES) }
                var libraryTabNonce by remember { mutableIntStateOf(0) }

                val videoBackStack = remember { mutableStateListOf<VideoLaunchTarget>() }
                val activeVideo = videoBackStack.lastOrNull()
                var activeArtist by remember { mutableStateOf<Pair<VideoArtist, String>?>(null) }

                fun navigateToTab(tab: MainTab) {
                    scope.launch {
                        if (drawerState.isOpen) drawerState.close()
                        pagerState.animateScrollToPage(tab.ordinal)
                    }
                }

                fun openLibrarySection(tabIdx: Int) {
                    requestedLibraryTab = tabIdx
                    libraryTabNonce++
                    navigateToTab(MainTab.LIBRARY)
                }

                fun switchSite(site: SiteSource) {
                    if (activeSite == site) return
                    app.prefs.switchSite(site)
                    app.pageCache.clearAll()
                    app.anime4kManager.syncWithActiveSite()
                    searchFilter = SearchFilter()
                }

                if (activeArtist != null) {
                    BackHandler { activeArtist = null }
                } else if (activeVideo == null && drawerState.isOpen) {
                    BackHandler { scope.launch { drawerState.close() } }
                } else if (activeVideo == null && pagerState.currentPage != 0) {
                    BackHandler { navigateToTab(MainTab.HOME) }
                }

                // 单一共享内容 Backdrop：每帧仅采集一次供底部放大导航栏实时折射
                val sharedContentBackdrop = rememberLayerBackdrop()

                ModalNavigationDrawer(
                    drawerState = drawerState,
                    gesturesEnabled = activeArtist == null && activeVideo == null && pagerState.currentPage == 0,
                    drawerContent = {
                        SideProfileDrawerSheet(
                            activeSite = activeSite,
                            userProfile = userProfile,
                            hideUserId = privacySettings.hideUserId,
                            blurAvatar = privacySettings.blurAvatar,
                            currentCountry = currentCountry,
                            isDark = isDark,
                            onLoginClick = {
                                if (!activeSite.supportsLogin) return@SideProfileDrawerSheet
                                scope.launch { drawerState.close() }
                                LoginActivity.onLoginSuccess = {
                                    scope.launch { app.network.fetchHomePage() }
                                }
                                context.startActivity(
                                    Intent(context, LoginActivity::class.java)
                                        .putExtra(LoginActivity.EXTRA_SITE_ID, activeSite.id),
                                )
                            },
                            onLogoutClick = {
                                app.network.clearSessionCookies(activeSite)
                            },
                            onToggleHideId = {
                                app.prefs.updatePrivacySettings { it.copy(hideUserId = !it.hideUserId) }
                            },
                            onToggleBlurAvatar = {
                                app.prefs.updatePrivacySettings { it.copy(blurAvatar = !it.blurAvatar) }
                            },
                            onSwitchSite = { site ->
                                switchSite(site)
                                scope.launch { drawerState.close() }
                            },
                            onOpenHistory = { openLibrarySection(LibraryTabs.HISTORY) },
                            onOpenFavorites = {
                                openLibrarySection(
                                    if (activeSite.supportsCloudLists && userProfile != null) LibraryTabs.SAVES else LibraryTabs.FAVORITES,
                                )
                            },
                            onOpenLikes = { openLibrarySection(LibraryTabs.LIKES) },
                            onOpenFollowing = { openLibrarySection(LibraryTabs.FOLLOWING) },
                            onOpenCreators = { openLibrarySection(LibraryTabs.CREATORS) },
                            onOpenPlaylists = { openLibrarySection(LibraryTabs.PLAYLISTS) },
                            onOpenDownloads = { openLibrarySection(LibraryTabs.DOWNLOADS) },
                            onOpenSettings = { navigateToTab(MainTab.SETTINGS) },
                            onToggleTheme = {
                                val nextMode = if (isDark) ThemeMode.LIGHT else ThemeMode.DARK
                                app.prefs.updateGlassConfig { it.copy(themeMode = nextMode) }
                            },
                        )
                    },
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        AnimatedContent(
                            targetState = activeArtist to activeVideo,
                            transitionSpec = {
                                (fadeIn(tween(200)) + scaleIn(initialScale = 0.96f, animationSpec = LiquidSprings.SoftJelly)) togetherWith
                                    fadeOut(tween(140))
                            },
                            label = "root_screen_transition",
                        ) { (artistEntry, target) ->
                            if (artistEntry != null) {
                                ArtistScreen(
                                    artist = artistEntry.first,
                                    csrfToken = artistEntry.second,
                                    network = app.network,
                                    onBack = { activeArtist = null },
                                    onOpenVideo = { nextCode ->
                                        activeArtist = null
                                        videoBackStack.add(VideoLaunchTarget(videoCode = nextCode))
                                    },
                                )
                            } else if (target != null) {
                                VideoScreen(
                                    launchTarget = target,
                                    network = app.network,
                                    prefs = app.prefs,
                                    anime4kManager = app.anime4kManager,
                                    downloader = app.downloader,
                                    onBack = {
                                        if (videoBackStack.isNotEmpty()) {
                                            videoBackStack.removeAt(videoBackStack.lastIndex)
                                        }
                                    },
                                    onOpenVideo = { nextCode ->
                                        if (nextCode != target.videoCode) {
                                            videoBackStack.add(VideoLaunchTarget(videoCode = nextCode))
                                        }
                                    },
                                    onOpenArtist = { artist, csrf ->
                                        activeArtist = artist to csrf
                                    },
                                    onSearchTag = { tag ->
                                        videoBackStack.clear()
                                        searchFilter = SearchFilter(tag = tag)
                                        navigateToTab(MainTab.SEARCH)
                                    },
                                    onOpenPluginSettings = {
                                        videoBackStack.clear()
                                        navigateToTab(MainTab.SETTINGS)
                                    },
                                )
                            } else {
                                Box(modifier = Modifier.fillMaxSize()) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .layerBackdrop(sharedContentBackdrop),
                                    ) {
                                        MonetGlassCanvas(modifier = Modifier.fillMaxSize())

                                        // LSPosed 风格支持左右滑动切换的 4 页 HorizontalPager，并与底栏液滴 1:1 联动
                                        HorizontalPager(
                                            state = pagerState,
                                            beyondViewportPageCount = 1,
                                            modifier = Modifier.fillMaxSize(),
                                        ) { page ->
                                            when (MainTab.entries[page]) {
                                                MainTab.HOME -> HomeScreen(
                                                    network = app.network,
                                                    prefs = app.prefs,
                                                    pageCache = app.pageCache,
                                                    sharedBackdrop = sharedContentBackdrop,
                                                    activeAnime4KBadge = pluginState.activePreset.badge,
                                                    userProfile = userProfile,
                                                    onOpenDrawer = { scope.launch { drawerState.open() } },
                                                    onOpenVideo = { code ->
                                                        videoBackStack.add(VideoLaunchTarget(videoCode = code))
                                                    },
                                                    onOpenGenreSearch = { genre ->
                                                        searchFilter = SearchFilter(genre = genre)
                                                        navigateToTab(MainTab.SEARCH)
                                                    },
                                                    onOpenSearch = { navigateToTab(MainTab.SEARCH) },
                                                    onOpenPlugins = { navigateToTab(MainTab.SETTINGS) },
                                                )
                                                MainTab.SEARCH -> SearchScreen(
                                                    network = app.network,
                                                    prefs = app.prefs,
                                                    pageCache = app.pageCache,
                                                    sharedBackdrop = sharedContentBackdrop,
                                                    initialFilter = searchFilter,
                                                    onOpenVideo = { code ->
                                                        videoBackStack.add(VideoLaunchTarget(videoCode = code))
                                                    },
                                                )
                                                MainTab.LIBRARY -> LibraryScreen(
                                                    prefs = app.prefs,
                                                    network = app.network,
                                                    downloader = app.downloader,
                                                    sharedBackdrop = sharedContentBackdrop,
                                                    requestedTabIndex = requestedLibraryTab,
                                                    tabNavNonce = libraryTabNonce,
                                                    onOpenVideo = { code ->
                                                        videoBackStack.add(VideoLaunchTarget(videoCode = code))
                                                    },
                                                    onOpenArtist = { artist, csrf ->
                                                        activeArtist = artist to csrf
                                                    },
                                                    onPlayLocalDownload = { rec ->
                                                        videoBackStack.add(
                                                            VideoLaunchTarget(
                                                                videoCode = rec.videoCode,
                                                                localUri = rec.savedUri,
                                                                localTitle = rec.title,
                                                            ),
                                                        )
                                                    },
                                                )
                                                MainTab.SETTINGS -> SettingsScreen(
                                                    app = app,
                                                    prefs = app.prefs,
                                                    anime4kManager = app.anime4kManager,
                                                    sharedBackdrop = sharedContentBackdrop,
                                                    onOpenLibraryTab = { tabIdx -> openLibrarySection(tabIdx) },
                                                    onSwitchSite = { site -> switchSite(site) },
                                                )
                                            }
                                        }
                                    }

                                    // 底部无色真液态玻璃悬浮导航胶囊 + 随页面滑动实时跟手折射液滴（LSPosed 风格）
                                    FloatingLiquidGlassNavBar(
                                        backdrop = sharedContentBackdrop,
                                        pagerState = pagerState,
                                        onSelectTab = { navigateToTab(it) },
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .navigationBarsPadding()
                                            .padding(horizontal = 18.dp, vertical = 14.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    /**
     * 主动请求当前屏幕物理分辨率下的最高刷新率（90/120/144Hz）。
     */
    private fun requestMaxDisplayRefreshRate() {
        runCatching {
            val disp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) display else null
            val currentMode = disp?.mode ?: return
            val best = disp.supportedModes
                .filter { it.physicalWidth == currentMode.physicalWidth && it.physicalHeight == currentMode.physicalHeight }
                .maxByOrNull { it.refreshRate }
            if (best != null && best.modeId != currentMode.modeId) {
                window.attributes = window.attributes.apply {
                    preferredDisplayModeId = best.modeId
                }
            }
        }
    }
}

/**
 * 主页左上角头像点击 / 左侧边栏滑出：个人资料、官方列表快捷入口、设置入口与圆形浅色/暗色主题切换按钮。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SideProfileDrawerSheet(
    activeSite: SiteSource,
    userProfile: UserProfile?,
    hideUserId: Boolean,
    blurAvatar: Boolean,
    currentCountry: String,
    isDark: Boolean,
    onLoginClick: () -> Unit,
    onLogoutClick: () -> Unit,
    onToggleHideId: () -> Unit,
    onToggleBlurAvatar: () -> Unit,
    onSwitchSite: (SiteSource) -> Unit,
    onOpenHistory: () -> Unit,
    onOpenFavorites: () -> Unit,
    onOpenLikes: () -> Unit,
    onOpenFollowing: () -> Unit,
    onOpenCreators: () -> Unit,
    onOpenPlaylists: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenSettings: () -> Unit,
    onToggleTheme: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val sheetBg = if (isDark) Color(0xF0111318) else Color(0xF5F6F7FA)

    ModalDrawerSheet(
        modifier = Modifier.width(308.dp),
        drawerContainerColor = sheetBg,
        drawerShape = RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 14.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                CrispUserAvatar(
                    avatarUrl = if (activeSite.supportsLogin) userProfile?.avatarUrl else null,
                    contentDescription = userProfile?.username,
                    size = 68.dp,
                    blurred = blurAvatar,
                    onClick = if (activeSite.supportsLogin) onLoginClick else null,
                )

                Spacer(Modifier.height(8.dp))

                val nameLine = when {
                    !activeSite.supportsLogin -> activeSite.displayName
                    userProfile == null -> stringResource(R.string.account_not_logged_in)
                    hideUserId -> stringResource(R.string.privacy_name_hidden)
                    else -> userProfile.username
                }
                Text(
                    text = nameLine,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = cs.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                if (!activeSite.supportsLogin) {
                    Text(
                        text = stringResource(R.string.site_login_unsupported),
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.error,
                    )
                } else {
                    val idLine = when {
                        userProfile == null -> stringResource(R.string.account_sign_in_hint)
                        hideUserId -> stringResource(R.string.privacy_id_hidden)
                        else -> stringResource(R.string.account_id_fmt, userProfile.userId)
                    }
                    Text(
                        text = idLine,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (userProfile != null) cs.primary else cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = if (hideUserId) {
                        stringResource(R.string.privacy_country_hidden)
                    } else {
                        stringResource(R.string.account_country_fmt, currentCountry)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                Spacer(Modifier.height(10.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!activeSite.supportsLogin) {
                        LiquidGlassChip(
                            text = stringResource(R.string.account_sign_in),
                            selected = false,
                            enabled = false,
                            backdrop = null,
                            leadingIcon = GlassIcons.Account,
                            onClick = {},
                        )
                    } else if (userProfile == null) {
                        LiquidGlassChip(
                            text = stringResource(R.string.account_sign_in),
                            selected = true,
                            backdrop = null,
                            leadingIcon = GlassIcons.Account,
                            onClick = onLoginClick,
                        )
                    } else {
                        LiquidGlassChip(
                            text = stringResource(R.string.account_logout),
                            selected = false,
                            backdrop = null,
                            onClick = onLogoutClick,
                        )
                    }
                    LiquidGlassIconButton(
                        icon = if (hideUserId) GlassIcons.EyeOff else GlassIcons.Eye,
                        contentDescription = stringResource(R.string.privacy_hide_id),
                        onClick = onToggleHideId,
                        backdrop = null,
                        size = 42.dp,
                        iconSize = 19.dp,
                        highlighted = hideUserId,
                    )
                    LiquidGlassIconButton(
                        icon = GlassIcons.Account,
                        contentDescription = stringResource(R.string.privacy_blur_avatar),
                        onClick = onToggleBlurAvatar,
                        backdrop = null,
                        size = 42.dp,
                        iconSize = 19.dp,
                        highlighted = blurAvatar,
                    )
                }

                Spacer(Modifier.height(10.dp))

                // 5 站点一键切换
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    SiteSource.entries.forEach { site ->
                        LiquidGlassChip(
                            text = site.displayName,
                            selected = activeSite == site,
                            backdrop = null,
                            onClick = { onSwitchSite(site) },
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.45f))
            Spacer(Modifier.height(10.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DrawerShortcutItem(
                    icon = GlassIcons.History,
                    label = stringResource(R.string.profile_btn_history),
                    onClick = onOpenHistory,
                )
                DrawerShortcutItem(
                    icon = GlassIcons.Heart,
                    label = stringResource(R.string.profile_btn_favorites),
                    onClick = onOpenFavorites,
                )
                DrawerShortcutItem(
                    icon = GlassIcons.ThumbUp,
                    label = stringResource(R.string.profile_btn_likes),
                    enabled = activeSite.supportsCloudLists,
                    onClick = onOpenLikes,
                )
                DrawerShortcutItem(
                    icon = GlassIcons.Follow,
                    label = stringResource(R.string.profile_btn_following),
                    enabled = activeSite.supportsCloudLists,
                    onClick = onOpenFollowing,
                )
                DrawerShortcutItem(
                    icon = GlassIcons.Account,
                    label = stringResource(R.string.profile_btn_creators),
                    enabled = activeSite.supportsCloudLists,
                    onClick = onOpenCreators,
                )
                DrawerShortcutItem(
                    icon = GlassIcons.Playlist,
                    label = stringResource(R.string.profile_btn_playlists),
                    enabled = activeSite.supportsCloudLists,
                    onClick = onOpenPlaylists,
                )
                DrawerShortcutItem(
                    icon = GlassIcons.Download,
                    label = stringResource(R.string.profile_btn_downloads),
                    onClick = onOpenDownloads,
                )
            }

            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.45f))
            Spacer(Modifier.height(12.dp))

            // 底部栏：设置入口 + 小的圆形浅色/暗色主题切换按钮
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                LiquidGlassCapsule(
                    modifier = Modifier.weight(1f),
                    backdrop = null,
                    elevated = false,
                    onClick = onOpenSettings,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = GlassIcons.Settings,
                            contentDescription = null,
                            tint = cs.primary,
                            modifier = Modifier.size(21.dp),
                        )
                        Spacer(Modifier.width(9.dp))
                        Text(
                            text = stringResource(R.string.tab_settings),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = cs.onSurface,
                        )
                    }
                }

                // 圆形浅色/暗色主题快捷切换按钮
                LiquidGlassIconButton(
                    icon = if (isDark) GlassIcons.Sun else GlassIcons.Moon,
                    contentDescription = stringResource(R.string.action_toggle_theme),
                    onClick = onToggleTheme,
                    backdrop = null,
                    size = 48.dp,
                    iconSize = 22.dp,
                    highlighted = true,
                )
            }
        }
    }
}

@Composable
private fun DrawerShortcutItem(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
) {
    val cs = MaterialTheme.colorScheme
    val itemShape = RoundedCornerShape(18.dp)
    LiquidGlassSurface(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { alpha = if (enabled) 1f else 0.42f }
            .jellyClickable(enabled = enabled, isGlassExpand = false, clipShape = itemShape, onClick = onClick),
        shape = itemShape,
        backdrop = null,
        elevated = false,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = cs.primary,
                    modifier = Modifier.size(21.dp),
                )
                Spacer(Modifier.width(14.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleMedium,
                    color = cs.onSurface,
                )
            }
            Icon(
                imageVector = GlassIcons.ChevronRight,
                contentDescription = null,
                tint = cs.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun FloatingLiquidGlassNavBar(
    backdrop: Backdrop,
    pagerState: PagerState,
    onSelectTab: (MainTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val isDark = LocalIsDarkTheme.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    val tabs = MainTab.entries
    val tabCount = tabs.size
    val tabsBackdrop = rememberLayerBackdrop()
    val combinedLensBackdrop = rememberCombinedBackdrop(backdrop, tabsBackdrop)

    // 纯净无色液态玻璃底座
    val containerColor = if (isDark) {
        Color(0xFF101216).copy(alpha = 0.36f)
    } else {
        Color.White.copy(alpha = 0.30f)
    }

    val dragIndicatorPos = remember { Animatable(0f) }
    val dragPanelOffset = remember { Animatable(0f) }
    var isDragging by remember { mutableStateOf(false) }

    val pressProgress by animateFloatAsState(
        targetValue = if (isDragging) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.56f, stiffness = 360f),
        label = "nav_lens_press",
    )

    // LSPosed 风格核心：未拖拽底栏时 1:1 实时同步 HorizontalPager 的连续浮点位置
    val livePagePosition by remember(pagerState) {
        derivedStateOf {
            (pagerState.currentPage + pagerState.currentPageOffsetFraction)
                .fastCoerceIn(0f, (tabCount - 1).toFloat())
        }
    }
    val activeIndicatorPos = if (isDragging) dragIndicatorPos.value else livePagePosition
    val activeTabIndex = activeIndicatorPos.roundToInt().coerceIn(0, tabCount - 1)

    BoxWithConstraints(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.CenterStart,
    ) {
        val maxWidthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val tabWidthPx = with(density) { ((maxWidthPx - 8.dp.toPx()) / tabCount).coerceAtLeast(1f) }
        val panelOffset by remember(density, maxWidthPx) {
            derivedStateOf {
                val fraction = (dragPanelOffset.value / maxWidthPx).fastCoerceIn(-1f, 1f)
                with(density) {
                    5.dp.toPx() * fraction.sign * EaseOut.transform(abs(fraction))
                }
            }
        }

        val distToRest = abs(activeIndicatorPos - activeIndicatorPos.roundToInt())
        val activeMotion = (pressProgress + (distToRest * 1.45f)).fastCoerceIn(0f, 1f)

        // 1. 外层纯净无色液态玻璃底座
        Row(
            modifier = Modifier
                .graphicsLayer { translationX = panelOffset }
                .drawBackdrop(
                    backdrop = backdrop,
                    shape = { CircleShape },
                    effects = {
                        vibrancy()
                        blur(8.dp.toPx())
                        lens(
                            refractionHeight = 20.dp.toPx(),
                            refractionAmount = 24.dp.toPx(),
                            depthEffect = true,
                            chromaticAberration = true,
                        )
                    },
                    highlight = { Highlight.Default },
                    shadow = {
                        Shadow(
                            radius = 20.dp,
                            color = Color.Black.copy(alpha = if (isDark) 0.34f else 0.10f),
                        )
                    },
                    layerBlock = {
                        val s = lerp(1f, 1f + 12.dp.toPx() / size.width.coerceAtLeast(1f), pressProgress)
                        scaleX = s
                        scaleY = s
                    },
                    onDrawSurface = { drawRect(containerColor) },
                )
                .height(68.dp)
                .fillMaxWidth()
                .padding(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEachIndexed { idx, tab ->
                val selected = idx == activeTabIndex
                val pulse = rememberJellyPulseScale(if (selected) activeTabIndex else -1)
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
                            if (selected) {
                                scaleX = pulse
                                scaleY = pulse
                            }
                        },
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = stringResource(tab.labelRes),
                            tint = if (selected) cs.primary else cs.onSurface.copy(alpha = 0.78f),
                            modifier = Modifier.size(23.dp),
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = stringResource(tab.labelRes),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (selected) cs.primary else cs.onSurface.copy(alpha = 0.76f),
                        )
                    }
                }
            }
        }

        // 2. 高亮着色副本（供放大折射液滴采样）
        Row(
            modifier = Modifier
                .clearAndSetSemantics {}
                .alpha(0f)
                .layerBackdrop(tabsBackdrop)
                .graphicsLayer { translationX = panelOffset }
                .drawBackdrop(
                    backdrop = backdrop,
                    shape = { CircleShape },
                    effects = {
                        vibrancy()
                        blur(8.dp.toPx())
                        lens(
                            refractionHeight = 18.dp.toPx(),
                            refractionAmount = 22.dp.toPx(),
                            depthEffect = true,
                            chromaticAberration = true,
                        )
                    },
                    highlight = { Highlight.Default },
                    onDrawSurface = { drawRect(containerColor) },
                )
                .height(60.dp)
                .fillMaxWidth()
                .padding(horizontal = 4.dp)
                .graphicsLayer(colorFilter = ColorFilter.tint(cs.primary)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val magnifyScale = lerp(1f, 1.18f, activeMotion)
            tabs.forEach { tab ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.graphicsLayer {
                            scaleX = magnifyScale
                            scaleY = magnifyScale
                        },
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = null,
                            tint = cs.primary,
                            modifier = Modifier.size(23.dp),
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = stringResource(tab.labelRes),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = cs.primary,
                        )
                    }
                }
            }
        }

        // 3. 悬浮滑动纯净无色真液态玻璃放大透镜液滴
        Box(
            modifier = Modifier
                .padding(horizontal = 4.dp)
                .graphicsLayer {
                    translationX = activeIndicatorPos * tabWidthPx + panelOffset
                }
                .pointerInput(tabWidthPx) {
                    detectHorizontalDragGestures(
                        onDragStart = {
                            isDragging = true
                            scope.launch { dragIndicatorPos.snapTo(livePagePosition) }
                        },
                        onDragCancel = {
                            isDragging = false
                            scope.launch {
                                launch { dragPanelOffset.animateTo(0f, spring(1f, 300f)) }
                            }
                        },
                        onDragEnd = {
                            val targetIdx = dragIndicatorPos.value.roundToInt().coerceIn(0, tabCount - 1)
                            isDragging = false
                            onSelectTab(tabs[targetIdx])
                            scope.launch {
                                dragPanelOffset.animateTo(0f, spring(1f, 300f))
                            }
                        },
                        onHorizontalDrag = { _, dragAmount ->
                            val next = (dragIndicatorPos.value + dragAmount / tabWidthPx)
                                .coerceIn(0f, (tabCount - 1).toFloat())
                            scope.launch {
                                dragIndicatorPos.snapTo(next)
                                dragPanelOffset.snapTo(dragPanelOffset.value + dragAmount)
                            }
                        },
                    )
                }
                .drawBackdrop(
                    backdrop = combinedLensBackdrop,
                    shape = { CircleShape },
                    effects = {
                        val lensStrength = lerp(0.55f, 1.0f, activeMotion)
                        lens(
                            refractionHeight = 12.dp.toPx() * lensStrength,
                            refractionAmount = 18.dp.toPx() * lensStrength,
                            depthEffect = true,
                            chromaticAberration = true,
                        )
                    },
                    highlight = { Highlight.Default.copy(alpha = lerp(0.78f, 1.0f, activeMotion)) },
                    shadow = {
                        Shadow(
                            radius = lerp(10f, 20f, activeMotion).dp,
                            color = Color.Black.copy(alpha = if (isDark) 0.28f else 0.11f),
                            alpha = lerp(0.45f, 1.0f, activeMotion),
                        )
                    },
                    innerShadow = {
                        InnerShadow(radius = 8.dp * activeMotion, alpha = activeMotion)
                    },
                    layerBlock = {
                        val popScale = lerp(1f, 1.24f, pressProgress)
                        val velocityStretch = (distToRest * 0.28f).fastCoerceIn(0f, 0.22f)
                        scaleX = popScale * (1f + velocityStretch)
                        scaleY = popScale * (1f - velocityStretch * 0.35f)
                    },
                    onDrawSurface = {
                        drawRect(
                            if (isDark) Color.White.copy(alpha = lerp(0.09f, 0.03f, activeMotion))
                            else Color.White.copy(alpha = lerp(0.24f, 0.08f, activeMotion)),
                        )
                    },
                )
                .height(60.dp)
                .fillMaxWidth(1f / tabCount),
        )
    }
}
