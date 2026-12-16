package com.haniglass.app

import android.Manifest
import android.app.AppOpsManager
import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.drawable.Icon as AndroidIcon
import android.hardware.display.DisplayManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.provider.Settings
import android.util.Rational
import android.view.Display
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import java.io.File
import java.util.Locale
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastCoerceIn
import androidx.compose.ui.util.lerp
import androidx.core.view.WindowCompat
import coil.compose.AsyncImage
import com.haniglass.app.data.AppPrefs
import com.haniglass.app.data.DisplaySettings
import com.haniglass.app.data.DownloadRecord
import com.haniglass.app.data.SearchFilter
import com.haniglass.app.data.SiteSource
import com.haniglass.app.data.UpdateChannel
import com.haniglass.app.data.UpdateCheckInfo
import com.haniglass.app.data.UserProfile
import com.haniglass.app.data.VideoArtist
import com.haniglass.app.data.VideoDownloader
import com.haniglass.app.ui.LoginActivity
import com.haniglass.app.ui.glass.CrispUserAvatar
import com.haniglass.app.ui.glass.GlassIcons
import com.haniglass.app.ui.glass.HaniGlassTheme
import com.haniglass.app.ui.glass.LiquidGlassCapsule
import com.haniglass.app.ui.glass.LiquidGlassChip
import com.haniglass.app.ui.glass.LiquidGlassDialog
import com.haniglass.app.ui.glass.LiquidGlassDialogButton
import com.haniglass.app.ui.glass.LiquidGlassIconButton
import com.haniglass.app.ui.glass.LiquidGlassSurface
import com.haniglass.app.ui.glass.LiquidSprings
import com.haniglass.app.ui.glass.LocalBlurCovers
import com.haniglass.app.ui.glass.LocalIsDarkTheme
import com.haniglass.app.ui.glass.MonetGlassCanvas
import com.haniglass.app.ui.glass.ThemeMode
import com.haniglass.app.ui.glass.jellyClickable
import com.haniglass.app.ui.glass.rememberJellyPulseScale
import com.haniglass.app.ui.screens.ArtistScreen
import com.haniglass.app.ui.screens.ComicReaderScreen
import com.haniglass.app.ui.screens.DownloadsScreen
import com.haniglass.app.ui.screens.GestureSettingsScreen
import com.haniglass.app.ui.screens.HomeScreen
import com.haniglass.app.ui.screens.LibraryScreen
import com.haniglass.app.ui.screens.LibraryTabs
import com.haniglass.app.ui.screens.LocalMediaViewerScreen
import com.haniglass.app.ui.screens.PlayerCoreSettingsScreen
import com.haniglass.app.ui.screens.PreviewsScreen
import com.haniglass.app.ui.screens.ProxySettingsScreen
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

    companion object {
        private const val ACTION_PIP_CONTROL = "com.haniglass.app.action.PIP_CONTROL"
        private const val EXTRA_PIP_CMD = "pip_cmd"
        private const val PIP_CMD_TOGGLE_PLAY = "toggle_play"
        private const val PIP_CMD_REWIND = "rewind"
        private const val PIP_CMD_FORWARD = "forward"
    }

    private val isInPipModeState = mutableStateOf(false)
    private val permissionRefreshNonce = mutableIntStateOf(0)

    private var pipPlaybackCallback: ((String) -> Unit)? = null
    private var pipActiveVideoPlaying: Boolean = false
    private var pipActiveAspectW: Int = 16
    private var pipActiveAspectH: Int = 9

    private val pipReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != ACTION_PIP_CONTROL) return
            val cmd = intent.getStringExtra(EXTRA_PIP_CMD).orEmpty()
            if (cmd.isNotBlank()) {
                pipPlaybackCallback?.invoke(cmd)
            }
        }
    }

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.wrapContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ContextCompat.registerReceiver(
            this,
            pipReceiver,
            IntentFilter(ACTION_PIP_CONTROL),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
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
        applyDisplaySettings(app.prefs.displaySettings.value)
        window.decorView.post { applyDisplaySettings(app.prefs.displaySettings.value) }

        setContent {
            val isInPipMode = isInPipModeState.value
            val permNonce = permissionRefreshNonce.intValue
            val glassConfig by app.prefs.glassConfig.collectAsState()
            val pluginState by app.anime4kManager.state.collectAsState()
            val activeSite by app.prefs.activeSite.collectAsState()
            val userProfile by app.prefs.userProfile.collectAsState()
            val privacySettings by app.prefs.privacySettings.collectAsState()
            val displaySettings by app.prefs.displaySettings.collectAsState()
            val currentCountry by app.network.currentCountry.collectAsState()

            LaunchedEffect(displaySettings) {
                applyDisplaySettings(displaySettings)
            }

            HaniGlassTheme(config = glassConfig) {
                CompositionLocalProvider(LocalBlurCovers provides privacySettings.blurCovers) {
                val isDark = LocalIsDarkTheme.current
                val scope = rememberCoroutineScope()
                val context = LocalContext.current

                SideEffect {
                    val controller = WindowCompat.getInsetsController(window, window.decorView)
                    controller.isAppearanceLightStatusBars = !isDark
                    controller.isAppearanceLightNavigationBars = !isDark
                }

                val pagerState = rememberPagerState(initialPage = 0, pageCount = { MainTab.entries.size })
                // 兜底防卡死：若系统侧滑返回或手势中断导致 Pager 停在半页中间，立即平滑落定至目标页
                LaunchedEffect(pagerState.isScrollInProgress) {
                    if (!pagerState.isScrollInProgress && abs(pagerState.currentPageOffsetFraction) > 0.002f) {
                        pagerState.animateScrollToPage(pagerState.currentPage)
                    }
                }
                val drawerState = rememberDrawerState(DrawerValue.Closed)
                // 提升设置页滚动状态至根层级：从任何子设置页返回时精确还原此前滑到的位置，绝不回顶
                val settingsListState = rememberLazyListState()

                var searchFilter by remember { mutableStateOf(SearchFilter()) }
                var searchNonce by remember { mutableIntStateOf(0) }
                var requestedLibraryTab by remember { mutableIntStateOf(LibraryTabs.FAVORITES) }
                var libraryTabNonce by remember { mutableIntStateOf(0) }

                val videoBackStack = remember { mutableStateListOf<VideoLaunchTarget>() }
                val activeVideo = videoBackStack.lastOrNull()
                var activeArtist by remember { mutableStateOf<Pair<VideoArtist, String>?>(null) }
                var activeLocalMedia by remember { mutableStateOf<DownloadRecord?>(null) }
                var activeDownloadsPage by remember { mutableStateOf(false) }
                var activeGestureSettings by remember { mutableStateOf(false) }
                var activePlayerCoreSettings by remember { mutableStateOf(false) }
                var activeProxySettings by remember { mutableStateOf(false) }
                var activePreviewsPage by remember { mutableStateOf(false) }
                var startupUpdateInfo by remember { mutableStateOf<UpdateCheckInfo?>(null) }
                var showCoverBlurNotice by remember {
                    mutableStateOf(!app.prefs.privacySettings.value.hideCoverBlurNotice)
                }
                var dontShowCoverBlurNotice by remember { mutableStateOf(false) }
                var showCoverBlurConfigDialog by remember { mutableStateOf(false) }
                val updateState by app.updateManager.state.collectAsState()

                // 首次启动权限状态检查（存储 + 通知 + 小窗画中画）
                val storagePerms = remember { requiredStoragePermissions() }
                val notifPerms = remember { requiredNotificationPermissions() }
                val storageGranted = remember(permNonce) {
                    storagePerms.all {
                        ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
                    }
                }
                val notifGranted = remember(permNonce) {
                    notifPerms.all {
                        ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
                    }
                }
                val pipGranted = remember(permNonce) { isPipPermissionAllowed() }
                var showStartupPermissions by remember {
                    mutableStateOf(
                        !app.prefs.initialPermissionsPrompted && (!storageGranted || !notifGranted || !pipGranted),
                    )
                }
                val runtimePermLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestMultiplePermissions(),
                ) {
                    permissionRefreshNonce.intValue++
                }

                // 每次冷启动自动检测在线更新（可在设置 -> 在线更新中手动关闭）
                LaunchedEffect(Unit) {
                    if (app.prefs.updateSettings.value.autoCheckUpdate) {
                        kotlinx.coroutines.delay(1200L)
                        app.updateManager.checkForUpdate()
                            .onSuccess { info ->
                                if (info.hasUpdate) {
                                    startupUpdateInfo = info
                                }
                            }
                    }
                }

                fun mimeForDownload(fileName: String): String {
                    val lower = fileName.lowercase(Locale.US)
                    return when {
                        lower.endsWith(".pdf") -> "application/pdf"
                        lower.endsWith(".zip") -> "application/zip"
                        lower.endsWith(".webp") -> "image/webp"
                        lower.endsWith(".png") -> "image/png"
                        lower.endsWith(".jpg") || lower.endsWith(".jpeg") -> "image/jpeg"
                        lower.endsWith(".gif") -> "image/gif"
                        lower.endsWith(".mp4") -> "video/mp4"
                        lower.endsWith(".ts") -> "video/mp2t"
                        lower.endsWith(".mkv") -> "video/x-matroska"
                        else -> "*/*"
                    }
                }

                fun isBuiltinMediaViewerFile(fileName: String): Boolean {
                    val lower = fileName.lowercase(Locale.US)
                    return lower.endsWith(".pdf") || lower.endsWith(".zip") ||
                        lower.endsWith(".webp") || lower.endsWith(".png") ||
                        lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".gif")
                }

                fun shareableUriFor(savedUri: String): android.net.Uri {
                    return if (savedUri.startsWith("file://")) {
                        val file = File(savedUri.toUri().path.orEmpty())
                        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                    } else {
                        savedUri.toUri()
                    }
                }

                fun openDownloadExternally(rec: DownloadRecord) {
                    runCatching {
                        val uri = shareableUriFor(rec.savedUri)
                        val intent = Intent(Intent.ACTION_VIEW).apply {
                            setDataAndType(uri, mimeForDownload(rec.fileName))
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(intent, rec.fileName))
                    }.onFailure { err ->
                        Toast.makeText(
                            context,
                            context.getString(R.string.comic_open_file_failed, err.message.orEmpty()),
                            Toast.LENGTH_LONG,
                        ).show()
                    }
                }

                fun shareDownloadFile(rec: DownloadRecord) {
                    runCatching {
                        val uri = shareableUriFor(rec.savedUri)
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = mimeForDownload(rec.fileName)
                            putExtra(Intent.EXTRA_STREAM, uri)
                            putExtra(Intent.EXTRA_SUBJECT, rec.title)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(
                            Intent.createChooser(intent, context.getString(R.string.downloads_share_file)),
                        )
                    }.onFailure { err ->
                        Toast.makeText(
                            context,
                            context.getString(R.string.comic_open_file_failed, err.message.orEmpty()),
                            Toast.LENGTH_LONG,
                        ).show()
                    }
                }

                fun navigateToTab(tab: MainTab) {
                    scope.launch {
                        if (drawerState.isOpen) drawerState.close()
                        if (pagerState.currentPage != tab.ordinal || abs(pagerState.currentPageOffsetFraction) > 0.002f) {
                            pagerState.animateScrollToPage(tab.ordinal)
                        }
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

                if (activeLocalMedia != null) {
                    BackHandler { activeLocalMedia = null }
                } else if (activeProxySettings) {
                    BackHandler { activeProxySettings = false }
                } else if (activePlayerCoreSettings) {
                    BackHandler { activePlayerCoreSettings = false }
                } else if (activeGestureSettings) {
                    BackHandler { activeGestureSettings = false }
                } else if (activePreviewsPage && activeVideo == null) {
                    BackHandler { activePreviewsPage = false }
                } else if (activeDownloadsPage && activeVideo == null) {
                    BackHandler { activeDownloadsPage = false }
                } else if (activeArtist != null) {
                    BackHandler { activeArtist = null }
                } else if (activeVideo == null && drawerState.isOpen) {
                    BackHandler { scope.launch { drawerState.close() } }
                } else if (activeVideo == null && pagerState.currentPage != 0) {
                    BackHandler { navigateToTab(MainTab.HOME) }
                }

                // 单一共享内容 Backdrop：每帧仅采集一次供底部放大导航栏实时折射
                val sharedContentBackdrop = rememberLayerBackdrop()

                // 仅在侧边栏已展开时启用抽屉自带全屏手势，彻底杜绝横向切页经过首页时
                // gesturesEnabled 途中跳变抢断 HorizontalPager 导致页面卡死在两页中间；
                // 首页左侧边缘 26dp 专属右滑热区与左上角头像仍可随时呼出侧边栏。
                ModalNavigationDrawer(
                    drawerState = drawerState,
                    gesturesEnabled = drawerState.isOpen,
                    drawerContent = {
                        SideProfileDrawerSheet(
                            activeSite = activeSite,
                            userProfile = userProfile,
                            hideUserId = privacySettings.hideUserId,
                            blurAvatar = privacySettings.blurAvatar,
                            blurCovers = privacySettings.blurCovers,
                            coverBlurTapCount = privacySettings.coverBlurTapCount,
                            coverBlurLongPressSec = privacySettings.coverBlurLongPressSec,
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
                            onOpenDownloads = {
                                scope.launch { drawerState.close() }
                                activeDownloadsPage = true
                            },
                            onOpenCoverBlurConfig = {
                                scope.launch { drawerState.close() }
                                showCoverBlurConfigDialog = true
                            },
                            onOpenSettings = { navigateToTab(MainTab.SETTINGS) },
                            onToggleTheme = {
                                val nextMode = if (isDark) ThemeMode.LIGHT else ThemeMode.DARK
                                app.prefs.updateGlassConfig { it.copy(themeMode = nextMode) }
                            },
                        )
                    },
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        val bgColor = MaterialTheme.colorScheme.background
                        val hasFullOverlay = activeLocalMedia != null ||
                            activeProxySettings ||
                            activePlayerCoreSettings ||
                            activeGestureSettings ||
                            activePreviewsPage ||
                            activeDownloadsPage ||
                            activeArtist != null ||
                            activeVideo != null

                        // 底层常驻 4 页主视图：进入任意子页或播放器时绝不销毁重组，彻底根治从子设置页返回后滚动卡死、回顶与切页掉帧
                        Box(modifier = Modifier.fillMaxSize()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .layerBackdrop(sharedContentBackdrop)
                                    .background(bgColor),
                            ) {
                                MonetGlassCanvas(modifier = Modifier.fillMaxSize())

                                // 保持相邻页预热（beyondViewportPageCount = 1），消除切换页面时的重建掉帧，同时配合 clipToBounds+不透明底色杜绝折射残影
                                HorizontalPager(
                                    state = pagerState,
                                    beyondViewportPageCount = 1,
                                    userScrollEnabled = !hasFullOverlay,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clipToBounds(),
                                ) { page ->
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clipToBounds()
                                            .background(bgColor),
                                    ) {
                                        when (MainTab.entries[page]) {
                                            MainTab.HOME -> HomeScreen(
                                                network = app.network,
                                                prefs = app.prefs,
                                                pageCache = app.pageCache,
                                                sharedBackdrop = sharedContentBackdrop,
                                                activeAnime4KBadge = pluginState.effectivePreset.badge,
                                                userProfile = userProfile,
                                                onOpenDrawer = { scope.launch { drawerState.open() } },
                                                onSwitchSite = { site -> switchSite(site) },
                                                onOpenVideo = { code ->
                                                    videoBackStack.add(VideoLaunchTarget(videoCode = code))
                                                },
                                                onOpenPreviews = { activePreviewsPage = true },
                                                onOpenGenreSearch = { genre ->
                                                    searchFilter = SearchFilter(genre = genre)
                                                    searchNonce++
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
                                                searchNonce = searchNonce,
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
                                                    if (isBuiltinMediaViewerFile(rec.fileName)) {
                                                        activeLocalMedia = rec
                                                    } else {
                                                        videoBackStack.add(
                                                            VideoLaunchTarget(
                                                                videoCode = rec.videoCode,
                                                                localUri = rec.savedUri,
                                                                localTitle = rec.title,
                                                            ),
                                                        )
                                                    }
                                                },
                                                onOpenExternalDownload = { rec -> openDownloadExternally(rec) },
                                                onShareDownload = { rec -> shareDownloadFile(rec) },
                                                onOpenDownloads = { activeDownloadsPage = true },
                                            )
                                            MainTab.SETTINGS -> SettingsScreen(
                                                app = app,
                                                prefs = app.prefs,
                                                anime4kManager = app.anime4kManager,
                                                sharedBackdrop = sharedContentBackdrop,
                                                listState = settingsListState,
                                                onOpenLibraryTab = { tabIdx -> openLibrarySection(tabIdx) },
                                                onOpenDownloads = { activeDownloadsPage = true },
                                                onOpenGestureSettings = { activeGestureSettings = true },
                                                onOpenPlayerCoreSettings = { activePlayerCoreSettings = true },
                                                onOpenProxySettings = { activeProxySettings = true },
                                                onSwitchSite = { site -> switchSite(site) },
                                            )
                                        }
                                    }
                                }
                            }

                            // 底部无色真液态玻璃悬浮导航胶囊（仅主页面可见，覆盖层/画中画开启时暂停渲染省 GPU）
                            if (!hasFullOverlay && !isInPipMode) {
                                FloatingLiquidGlassNavBar(
                                    backdrop = sharedContentBackdrop,
                                    pagerState = pagerState,
                                    onSelectTab = { navigateToTab(it) },
                                    onDragPreviewTab = { tab ->
                                        scope.launch {
                                            if (pagerState.currentPage != tab.ordinal) {
                                                pagerState.animateScrollToPage(tab.ordinal)
                                            }
                                        }
                                    },
                                    homeRapidTapThreshold = privacySettings.coverBlurTapCount,
                                    homeLongPressDurationMs = privacySettings.coverBlurLongPressSec * 1000L,
                                    onHomeRapidMultiTap = {
                                        app.prefs.updatePrivacySettings { it.copy(blurCovers = false) }
                                        Toast.makeText(
                                            context,
                                            context.getString(R.string.cover_blur_disabled_toast),
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                    },
                                    onHomeLongPress = {
                                        app.prefs.updatePrivacySettings { it.copy(blurCovers = true) }
                                        Toast.makeText(
                                            context,
                                            context.getString(R.string.cover_blur_enabled_toast),
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                    },
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .navigationBarsPadding()
                                        .padding(horizontal = 18.dp, vertical = 14.dp),
                                )
                            }
                        }

                        // 独立轻量覆盖层栈：满帧平滑滑入/淡出，绝不销毁底层主页面与设置滚动状态
                        AnimatedVisibility(
                            visible = activeDownloadsPage && activeVideo == null,
                            enter = fadeIn(tween(150)) + slideInHorizontally(tween(190)) { it / 8 },
                            exit = fadeOut(tween(120)) + slideOutHorizontally(tween(150)) { it / 8 },
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                        onClick = {},
                                    ),
                            ) {
                                DownloadsScreen(
                                    downloader = app.downloader,
                                    onBack = { activeDownloadsPage = false },
                                    onOpenBuiltin = { rec ->
                                        if (isBuiltinMediaViewerFile(rec.fileName)) {
                                            activeLocalMedia = rec
                                        } else {
                                            videoBackStack.add(
                                                VideoLaunchTarget(
                                                    videoCode = rec.videoCode,
                                                    localUri = rec.savedUri,
                                                    localTitle = rec.title,
                                                ),
                                            )
                                        }
                                    },
                                    onOpenExternal = { openDownloadExternally(it) },
                                    onShare = { shareDownloadFile(it) },
                                )
                            }
                        }

                        AnimatedVisibility(
                            visible = activePreviewsPage && activeVideo == null,
                            enter = fadeIn(tween(150)) + slideInHorizontally(tween(190)) { it / 8 },
                            exit = fadeOut(tween(120)) + slideOutHorizontally(tween(150)) { it / 8 },
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                        onClick = {},
                                    ),
                            ) {
                                PreviewsScreen(
                                    network = app.network,
                                    onBack = { activePreviewsPage = false },
                                    onOpenVideo = { code ->
                                        videoBackStack.add(VideoLaunchTarget(videoCode = code))
                                    },
                                )
                            }
                        }

                        AnimatedVisibility(
                            visible = activeGestureSettings,
                            enter = fadeIn(tween(150)) + slideInHorizontally(tween(190)) { it / 8 },
                            exit = fadeOut(tween(120)) + slideOutHorizontally(tween(150)) { it / 8 },
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                        onClick = {},
                                    ),
                            ) {
                                GestureSettingsScreen(
                                    prefs = app.prefs,
                                    onBack = { activeGestureSettings = false },
                                )
                            }
                        }

                        AnimatedVisibility(
                            visible = activeProxySettings,
                            enter = fadeIn(tween(150)) + slideInHorizontally(tween(190)) { it / 8 },
                            exit = fadeOut(tween(120)) + slideOutHorizontally(tween(150)) { it / 8 },
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                        onClick = {},
                                    ),
                            ) {
                                ProxySettingsScreen(
                                    app = app,
                                    onBack = { activeProxySettings = false },
                                )
                            }
                        }

                        AnimatedVisibility(
                            visible = activePlayerCoreSettings,
                            enter = fadeIn(tween(150)) + slideInHorizontally(tween(190)) { it / 8 },
                            exit = fadeOut(tween(120)) + slideOutHorizontally(tween(150)) { it / 8 },
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                        onClick = {},
                                    ),
                            ) {
                                PlayerCoreSettingsScreen(
                                    prefs = app.prefs,
                                    onBack = { activePlayerCoreSettings = false },
                                )
                            }
                        }

                        val target = activeVideo
                        if (target != null && target.localUri.isNullOrBlank() && activeSite.isGallerySite) {
                            ComicReaderScreen(
                                itemCode = target.videoCode,
                                network = app.network,
                                prefs = app.prefs,
                                downloader = app.downloader,
                                onBack = {
                                    if (videoBackStack.isNotEmpty()) {
                                        videoBackStack.removeAt(videoBackStack.lastIndex)
                                    }
                                },
                                onOpenItem = { nextCode ->
                                    if (nextCode != target.videoCode) {
                                        videoBackStack.add(VideoLaunchTarget(videoCode = nextCode))
                                    }
                                },
                                onSearchTag = { tag ->
                                    videoBackStack.clear()
                                    searchFilter = SearchFilter(tag = tag)
                                    searchNonce++
                                    navigateToTab(MainTab.SEARCH)
                                },
                            )
                        } else if (target != null) {
                            VideoScreen(
                                launchTarget = target,
                                network = app.network,
                                prefs = app.prefs,
                                anime4kManager = app.anime4kManager,
                                downloader = app.downloader,
                                isInPipMode = isInPipMode,
                                onEnterPip = { w, h, playing ->
                                    enterVideoPipMode(w, h, playing)
                                },
                                onPipStateChanged = { w, h, playing ->
                                    updatePipPlaybackState(w, h, playing)
                                },
                                onRegisterPipController = { controller ->
                                    pipPlaybackCallback = controller
                                    if (controller == null) {
                                        pipActiveVideoPlaying = false
                                    }
                                },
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
                                    searchNonce++
                                    navigateToTab(MainTab.SEARCH)
                                },
                                onOpenPluginSettings = {
                                    videoBackStack.clear()
                                    navigateToTab(MainTab.SETTINGS)
                                },
                            )
                        }

                        val artistEntry = activeArtist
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
                        }

                        val localMedia = activeLocalMedia
                        if (localMedia != null) {
                            LocalMediaViewerScreen(
                                record = localMedia,
                                onBack = { activeLocalMedia = null },
                                onOpenExternal = { openDownloadExternally(it) },
                                onShare = { shareDownloadFile(it) },
                            )
                        }

                        // 首次启动权限引导弹窗（存储权限 + 通知权限 + 小窗画中画权限）
                        if (showStartupPermissions && !isInPipMode) {
                            val csPerm = MaterialTheme.colorScheme
                            val allGranted = storageGranted && notifGranted && pipGranted
                            val closePermDialog = {
                                app.prefs.initialPermissionsPrompted = true
                                showStartupPermissions = false
                            }
                            LiquidGlassDialog(
                                onDismissRequest = closePermDialog,
                                title = {
                                    Text(
                                        text = stringResource(R.string.perm_startup_title),
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = csPerm.onSurface,
                                    )
                                },
                                text = {
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Text(
                                            text = stringResource(R.string.perm_startup_subtitle),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = csPerm.onSurfaceVariant,
                                        )
                                        PermissionItemRow(
                                            icon = GlassIcons.Folder,
                                            title = stringResource(R.string.perm_storage_title),
                                            desc = stringResource(R.string.perm_storage_desc),
                                            granted = storageGranted,
                                            onGrant = {
                                                if (!storageGranted && storagePerms.isNotEmpty()) {
                                                    runtimePermLauncher.launch(storagePerms.toTypedArray())
                                                }
                                            },
                                        )
                                        PermissionItemRow(
                                            icon = GlassIcons.Sparkles,
                                            title = stringResource(R.string.perm_notif_title),
                                            desc = stringResource(R.string.perm_notif_desc),
                                            granted = notifGranted,
                                            onGrant = {
                                                if (!notifGranted && notifPerms.isNotEmpty()) {
                                                    runtimePermLauncher.launch(notifPerms.toTypedArray())
                                                }
                                            },
                                        )
                                        PermissionItemRow(
                                            icon = GlassIcons.PictureInPicture,
                                            title = stringResource(R.string.perm_pip_title),
                                            desc = stringResource(R.string.perm_pip_desc),
                                            granted = pipGranted,
                                            onGrant = {
                                                if (!pipGranted) {
                                                    openPipPermissionSettings()
                                                }
                                            },
                                        )
                                    }
                                },
                                dismissButton = {
                                    LiquidGlassDialogButton(
                                        text = stringResource(R.string.perm_btn_later),
                                        onClick = closePermDialog,
                                    )
                                },
                                confirmButton = {
                                    LiquidGlassDialogButton(
                                        text = stringResource(
                                            if (allGranted) R.string.perm_btn_done else R.string.perm_btn_grant_all,
                                        ),
                                        primary = true,
                                        onClick = {
                                            if (allGranted) {
                                                closePermDialog()
                                            } else {
                                                val missingRuntime = buildList {
                                                    if (!storageGranted) addAll(storagePerms)
                                                    if (!notifGranted) addAll(notifPerms)
                                                }
                                                if (missingRuntime.isNotEmpty()) {
                                                    runtimePermLauncher.launch(missingRuntime.toTypedArray())
                                                } else if (!pipGranted) {
                                                    openPipPermissionSettings()
                                                }
                                            }
                                        },
                                    )
                                },
                            )
                        }

                        // 每次进入软件的全局封面模糊防社死提醒弹窗（支持勾选不再显示该提醒）
                        if (showCoverBlurNotice && !showStartupPermissions && !isInPipMode) {
                            val csNotice = MaterialTheme.colorScheme
                            val dismissNotice = {
                                if (dontShowCoverBlurNotice) {
                                    app.prefs.updatePrivacySettings {
                                        it.copy(dismissedCoverBlurNoticeBuild = AppPrefs.currentBuildKey)
                                    }
                                }
                                showCoverBlurNotice = false
                            }
                            LiquidGlassDialog(
                                onDismissRequest = dismissNotice,
                                title = {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Icon(
                                            imageVector = GlassIcons.EyeOff,
                                            contentDescription = null,
                                            tint = csNotice.primary,
                                            modifier = Modifier.size(22.dp),
                                        )
                                        Text(
                                            text = stringResource(R.string.cover_blur_notice_title),
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = csNotice.onSurface,
                                        )
                                    }
                                },
                                text = {
                                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                        Text(
                                            text = stringResource(
                                                R.string.cover_blur_notice_body,
                                                privacySettings.coverBlurLongPressSec,
                                            ),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = csNotice.onSurface,
                                        )
                                        val checkRowShape = RoundedCornerShape(12.dp)
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .jellyClickable(
                                                    isGlassExpand = false,
                                                    clipShape = checkRowShape,
                                                ) {
                                                    dontShowCoverBlurNotice = !dontShowCoverBlurNotice
                                                }
                                                .clip(checkRowShape)
                                                .padding(vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(20.dp)
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(
                                                        if (dontShowCoverBlurNotice) csNotice.primary else Color.Transparent,
                                                    )
                                                    .border(
                                                        width = 1.5.dp,
                                                        color = if (dontShowCoverBlurNotice) {
                                                            csNotice.primary
                                                        } else {
                                                            csNotice.onSurfaceVariant.copy(alpha = 0.65f)
                                                        },
                                                        shape = RoundedCornerShape(6.dp),
                                                    ),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                if (dontShowCoverBlurNotice) {
                                                    Icon(
                                                        imageVector = GlassIcons.Check,
                                                        contentDescription = null,
                                                        tint = csNotice.onPrimary,
                                                        modifier = Modifier.size(14.dp),
                                                    )
                                                }
                                            }
                                            Text(
                                                text = stringResource(R.string.cover_blur_notice_dont_show),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = csNotice.onSurfaceVariant,
                                            )
                                        }
                                    }
                                },
                                confirmButton = {
                                    LiquidGlassDialogButton(
                                        text = stringResource(R.string.cover_blur_notice_confirm),
                                        primary = true,
                                        onClick = dismissNotice,
                                    )
                                },
                            )
                        }

                        // 侧边栏「封面遮罩手势」设置弹窗：可自定义点击关闭次数、长按开启秒数、实时开关与启动提醒
                        if (showCoverBlurConfigDialog) {
                            CoverBlurGestureConfigDialog(
                                initialBlurCovers = privacySettings.blurCovers,
                                initialTapCount = privacySettings.coverBlurTapCount,
                                initialLongPressSec = privacySettings.coverBlurLongPressSec,
                                initialShowNoticeOnLaunch = !privacySettings.hideCoverBlurNotice,
                                onDismiss = { showCoverBlurConfigDialog = false },
                                onSave = { nextBlur, nextTaps, nextHoldSec, nextShowNotice ->
                                    app.prefs.updatePrivacySettings {
                                        it.copy(
                                            blurCovers = nextBlur,
                                            coverBlurTapCount = nextTaps,
                                            coverBlurLongPressSec = nextHoldSec,
                                            dismissedCoverBlurNoticeBuild = if (nextShowNotice) "" else AppPrefs.currentBuildKey,
                                        )
                                    }
                                    showCoverBlurConfigDialog = false
                                    Toast.makeText(
                                        context,
                                        context.getString(
                                            R.string.cover_blur_config_saved_toast,
                                            nextTaps,
                                            nextHoldSec,
                                        ),
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                },
                            )
                        }

                        // 启动自动检测发现新版本：液态玻璃更新弹窗（支持取消更新、一键在线更新或转入后台下载升级）
                        val popupInfo = startupUpdateInfo
                        if (popupInfo != null && !showStartupPermissions && !showCoverBlurNotice && !showCoverBlurConfigDialog && !isInPipMode) {
                            val csDialog = MaterialTheme.colorScheme
                            val moveUpdateToBg = {
                                app.updateManager.moveDownloadToBackground()
                                startupUpdateInfo = null
                                Toast.makeText(
                                    context,
                                    context.getString(R.string.update_moved_to_bg_toast),
                                    Toast.LENGTH_LONG,
                                ).show()
                            }
                            LiquidGlassDialog(
                                onDismissRequest = {
                                    if (updateState.isDownloading) {
                                        moveUpdateToBg()
                                    } else {
                                        startupUpdateInfo = null
                                    }
                                },
                                title = {
                                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(
                                            text = stringResource(R.string.update_popup_title),
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = csDialog.onSurface,
                                        )
                                        Text(
                                            text = "${
                                                stringResource(
                                                    if (popupInfo.channel == UpdateChannel.CI_BETA) {
                                                        R.string.update_channel_ci
                                                    } else {
                                                        R.string.update_channel_stable
                                                    },
                                                )
                                            } · ${popupInfo.versionLabel}",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = csDialog.primary,
                                        )
                                    }
                                },
                                text = {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        val meta = listOf(
                                            popupInfo.publishedAt,
                                            if (popupInfo.sizeBytes > 0L) VideoDownloader.formatBytes(popupInfo.sizeBytes) else "",
                                        ).filter { it.isNotBlank() }.joinToString(" · ")
                                        if (meta.isNotBlank()) {
                                            Text(
                                                text = meta,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = csDialog.onSurfaceVariant,
                                            )
                                        }
                                        if (popupInfo.notes.isNotBlank()) {
                                            Text(
                                                text = popupInfo.notes,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = csDialog.onSurface,
                                                maxLines = 6,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        if (updateState.isDownloading) {
                                            Spacer(Modifier.height(4.dp))
                                            LinearProgressIndicator(
                                                progress = { updateState.downloadProgress / 100f },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(5.dp)
                                                    .clip(CircleShape),
                                            )
                                            val dlText = VideoDownloader.formatBytes(updateState.downloadedBytes)
                                            val totText = if (updateState.totalBytes > 0L) VideoDownloader.formatBytes(updateState.totalBytes) else "--"
                                            val spdText = VideoDownloader.formatSpeed(updateState.speedBytesPerSec)
                                            Text(
                                                text = "${updateState.downloadProgress}% · $dlText / $totText · $spdText",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = csDialog.primary,
                                            )
                                        } else if (updateState.readyApkPath != null) {
                                            Text(
                                                text = stringResource(R.string.update_ready_install_desc),
                                                style = MaterialTheme.typography.labelMedium,
                                                color = csDialog.primary,
                                            )
                                        } else {
                                            Spacer(Modifier.height(2.dp))
                                            LiquidGlassDialogButton(
                                                text = stringResource(R.string.update_popup_background_btn),
                                                onClick = {
                                                    app.updateManager.startDownloadAndInstall(
                                                        info = popupInfo,
                                                        inBackground = true,
                                                        onNeedPermission = {
                                                            Toast.makeText(
                                                                context,
                                                                context.getString(R.string.update_need_install_perm_toast),
                                                                Toast.LENGTH_LONG,
                                                            ).show()
                                                        },
                                                        onError = { err ->
                                                            Toast.makeText(
                                                                context,
                                                                context.getString(R.string.update_download_failed_toast, err),
                                                                Toast.LENGTH_LONG,
                                                            ).show()
                                                        },
                                                    )
                                                    startupUpdateInfo = null
                                                    Toast.makeText(
                                                        context,
                                                        context.getString(R.string.update_moved_to_bg_toast),
                                                        Toast.LENGTH_LONG,
                                                    ).show()
                                                },
                                            )
                                        }
                                    }
                                },
                                dismissButton = {
                                    LiquidGlassDialogButton(
                                        text = stringResource(R.string.update_popup_cancel_btn),
                                        onClick = {
                                            if (updateState.isDownloading) {
                                                app.updateManager.cancelDownload()
                                            }
                                            startupUpdateInfo = null
                                        },
                                    )
                                },
                                confirmButton = {
                                    LiquidGlassDialogButton(
                                        text = when {
                                            updateState.isDownloading -> stringResource(R.string.update_popup_hide_to_bg_btn)
                                            updateState.readyApkPath != null -> stringResource(R.string.update_tap_install_title)
                                            else -> stringResource(R.string.update_popup_online_btn)
                                        },
                                        primary = true,
                                        onClick = {
                                            if (updateState.isDownloading) {
                                                moveUpdateToBg()
                                                return@LiquidGlassDialogButton
                                            }
                                            if (updateState.readyApkPath != null) {
                                                app.updateManager.installReadyApk {
                                                    Toast.makeText(
                                                        context,
                                                        context.getString(R.string.update_need_install_perm_toast),
                                                        Toast.LENGTH_LONG,
                                                    ).show()
                                                }
                                            } else {
                                                app.updateManager.startDownloadAndInstall(
                                                    info = popupInfo,
                                                    inBackground = false,
                                                    onNeedPermission = {
                                                        Toast.makeText(
                                                            context,
                                                            context.getString(R.string.update_need_install_perm_toast),
                                                            Toast.LENGTH_LONG,
                                                        ).show()
                                                    },
                                                    onError = { err ->
                                                        Toast.makeText(
                                                            context,
                                                            context.getString(R.string.update_download_failed_toast, err),
                                                            Toast.LENGTH_LONG,
                                                        ).show()
                                                    },
                                                )
                                            }
                                        },
                                    )
                                },
                            )
                        }
                    }
                }
                }
            }
        }
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(pipReceiver) }
        pipPlaybackCallback = null
        super.onDestroy()
    }

    override fun onResume() {
        super.onResume()
        permissionRefreshNonce.intValue++
        applyDisplaySettings((application as HaniGlassApp).prefs.displaySettings.value)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            applyDisplaySettings((application as HaniGlassApp).prefs.displaySettings.value)
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration,
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPipModeState.value = isInPictureInPictureMode
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (pipPlaybackCallback != null && pipActiveVideoPlaying && isPipPermissionAllowed()) {
            enterVideoPipMode(pipActiveAspectW, pipActiveAspectH, isPlaying = true)
        }
    }

    private fun requiredStoragePermissions(): List<String> = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> listOf(
            Manifest.permission.READ_MEDIA_VIDEO,
            Manifest.permission.READ_MEDIA_IMAGES,
        )
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> listOf(
            Manifest.permission.READ_EXTERNAL_STORAGE,
        )
        else -> listOf(
            Manifest.permission.READ_EXTERNAL_STORAGE,
            Manifest.permission.WRITE_EXTERNAL_STORAGE,
        )
    }

    private fun requiredNotificationPermissions(): List<String> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            listOf(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            emptyList()
        }

    private fun isPipPermissionAllowed(): Boolean {
        if (!packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)) return false
        return runCatching {
            val appOps = getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
            val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                appOps.unsafeCheckOpNoThrow(
                    AppOpsManager.OPSTR_PICTURE_IN_PICTURE,
                    Process.myUid(),
                    packageName,
                )
            } else {
                @Suppress("DEPRECATION")
                appOps.checkOpNoThrow(
                    AppOpsManager.OPSTR_PICTURE_IN_PICTURE,
                    Process.myUid(),
                    packageName,
                )
            }
            mode == AppOpsManager.MODE_ALLOWED
        }.getOrDefault(true)
    }

    private fun openPipPermissionSettings() {
        val pipIntent = Intent(
            "android.settings.PICTURE_IN_PICTURE_SETTINGS",
            Uri.parse("package:$packageName"),
        )
        runCatching { startActivity(pipIntent) }.onFailure {
            runCatching {
                startActivity(
                    Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:$packageName"),
                    ),
                )
            }
        }
    }

    private fun buildPipRemoteActions(isPlaying: Boolean): List<RemoteAction> {
        fun makeAction(reqCode: Int, cmd: String, iconRes: Int, titleRes: Int): RemoteAction {
            val intent = Intent(ACTION_PIP_CONTROL).apply {
                setPackage(packageName)
                putExtra(EXTRA_PIP_CMD, cmd)
            }
            val pi = PendingIntent.getBroadcast(
                this,
                reqCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val label = getString(titleRes)
            return RemoteAction(AndroidIcon.createWithResource(this, iconRes), label, label, pi)
        }
        return listOf(
            makeAction(3131, PIP_CMD_REWIND, android.R.drawable.ic_media_rew, R.string.player_pip_action_rewind),
            makeAction(
                3132,
                PIP_CMD_TOGGLE_PLAY,
                if (isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
                R.string.player_pip_action_play_pause,
            ),
            makeAction(3133, PIP_CMD_FORWARD, android.R.drawable.ic_media_ff, R.string.player_pip_action_forward),
        )
    }

    private fun buildSafePipParams(aspectW: Int, aspectH: Int, isPlaying: Boolean): PictureInPictureParams {
        val w = aspectW.takeIf { it > 0 } ?: 16
        val h = aspectH.takeIf { it > 0 } ?: 9
        val ratio = (w.toFloat() / h.toFloat()).coerceIn(0.45f, 2.35f)
        val safeRational = Rational((ratio * 1000f).roundToInt().coerceAtLeast(450), 1000)
        val builder = PictureInPictureParams.Builder()
            .setAspectRatio(safeRational)
            .setActions(buildPipRemoteActions(isPlaying))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder.setSeamlessResizeEnabled(true)
        }
        return builder.build()
    }

    private fun enterVideoPipMode(aspectW: Int, aspectH: Int, isPlaying: Boolean) {
        if (!packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)) {
            Toast.makeText(this, getString(R.string.player_pip_unsupported), Toast.LENGTH_SHORT).show()
            return
        }
        if (!isPipPermissionAllowed()) {
            Toast.makeText(this, getString(R.string.player_pip_permission_needed), Toast.LENGTH_LONG).show()
            openPipPermissionSettings()
            return
        }
        pipActiveAspectW = aspectW
        pipActiveAspectH = aspectH
        pipActiveVideoPlaying = isPlaying
        runCatching {
            enterPictureInPictureMode(buildSafePipParams(aspectW, aspectH, isPlaying))
        }.onFailure {
            Toast.makeText(this, getString(R.string.player_pip_unsupported), Toast.LENGTH_SHORT).show()
        }
    }

    private fun updatePipPlaybackState(aspectW: Int, aspectH: Int, isPlaying: Boolean) {
        pipActiveAspectW = aspectW
        pipActiveAspectH = aspectH
        pipActiveVideoPlaying = isPlaying
        if (isInPipModeState.value) {
            runCatching {
                setPictureInPictureParams(buildSafePipParams(aspectW, aspectH, isPlaying))
            }
        }
    }

    /**
     * 自动识别当前设备屏幕支持的最高刷新率（遍历 Display.Mode 与 Android 12+ alternativeRefreshRates）
     * 并动态锁定 preferredDisplayModeId 与 preferredRefreshRate，跑满硬件最高帧率。
     */
    @Suppress("DEPRECATION")
    private fun applyDisplaySettings(ds: DisplaySettings) {
        runCatching {
            val disp = (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) display else null)
                ?: getSystemService(DisplayManager::class.java)?.getDisplay(Display.DEFAULT_DISPLAY)
                ?: windowManager.defaultDisplay
            val modes = disp?.supportedModes?.toList().orEmpty()
            if (modes.isEmpty()) return
            val currentMode = disp?.mode

            val resFiltered = if (ds.preferredWidth > 0 && ds.preferredHeight > 0) {
                modes.filter { it.physicalWidth == ds.preferredWidth && it.physicalHeight == ds.preferredHeight }
                    .ifEmpty { modes }
            } else if (currentMode != null) {
                modes.filter {
                    it.physicalWidth == currentMode.physicalWidth && it.physicalHeight == currentMode.physicalHeight
                }.ifEmpty { modes }
            } else {
                modes
            }

            fun maxRateForMode(mode: Display.Mode): Float {
                val altMax = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    mode.alternativeRefreshRates.maxOrNull() ?: 0f
                } else {
                    0f
                }
                return maxOf(mode.refreshRate, altMax)
            }

            val best = if (ds.preferredRefreshHz > 0) {
                resFiltered.minByOrNull { abs(it.refreshRate - ds.preferredRefreshHz.toFloat()) }
            } else {
                resFiltered.maxByOrNull { maxRateForMode(it) }
            }

            if (best != null) {
                val targetHz = if (ds.preferredRefreshHz > 0) {
                    ds.preferredRefreshHz.toFloat()
                } else {
                    maxRateForMode(best)
                }
                val lp = window.attributes
                val changed = lp.preferredDisplayModeId != best.modeId ||
                    abs(lp.preferredRefreshRate - targetHz) > 0.5f
                if (changed) {
                    lp.preferredDisplayModeId = best.modeId
                    lp.preferredRefreshRate = targetHz
                    window.attributes = lp
                }
            }
            if (Build.VERSION.SDK_INT >= 35) {
                window.setFrameRateBoostOnTouchEnabled(true)
            }
        }
    }

    private fun requestMaxDisplayRefreshRate() {
        applyDisplaySettings(DisplaySettings())
    }
}

@Composable
private fun PermissionItemRow(
    icon: ImageVector,
    title: String,
    desc: String,
    granted: Boolean,
    onGrant: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val rowShape = RoundedCornerShape(16.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .jellyClickable(isGlassExpand = false, clipShape = rowShape) {
                if (!granted) onGrant()
            }
            .clip(rowShape)
            .background(cs.onSurface.copy(alpha = 0.05f))
            .border(
                width = 0.8.dp,
                color = if (granted) cs.primary.copy(alpha = 0.45f) else cs.onSurface.copy(alpha = 0.12f),
                shape = rowShape,
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (granted) cs.primary else cs.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = cs.onSurface,
            )
            Text(
                text = desc,
                style = MaterialTheme.typography.labelSmall,
                color = cs.onSurfaceVariant,
            )
        }
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(
                    if (granted) cs.primary.copy(alpha = 0.16f) else cs.primary,
                )
                .padding(horizontal = 10.dp, vertical = 5.dp),
        ) {
            Text(
                text = stringResource(if (granted) R.string.perm_status_granted else R.string.perm_status_grant),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = if (granted) cs.primary else cs.onPrimary,
            )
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
    blurCovers: Boolean,
    coverBlurTapCount: Int,
    coverBlurLongPressSec: Int,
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
    onOpenCoverBlurConfig: () -> Unit,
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
                // 封面模糊遮罩手势小卡片（点击弹窗自定义点击次数与长按时长）
                CoverBlurDrawerCard(
                    blurCovers = blurCovers,
                    tapCount = coverBlurTapCount,
                    longPressSec = coverBlurLongPressSec,
                    onClick = onOpenCoverBlurConfig,
                )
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
private fun CoverBlurDrawerCard(
    blurCovers: Boolean,
    tapCount: Int,
    longPressSec: Int,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val cardShape = RoundedCornerShape(18.dp)
    LiquidGlassSurface(
        modifier = Modifier
            .fillMaxWidth()
            .jellyClickable(isGlassExpand = false, clipShape = cardShape, onClick = onClick),
        shape = cardShape,
        backdrop = null,
        elevated = false,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(
                        if (blurCovers) cs.primary.copy(alpha = 0.16f)
                        else cs.surfaceVariant.copy(alpha = 0.65f),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (blurCovers) GlassIcons.EyeOff else GlassIcons.Eye,
                    contentDescription = null,
                    tint = if (blurCovers) cs.primary else cs.onSurfaceVariant,
                    modifier = Modifier.size(19.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = stringResource(R.string.cover_blur_drawer_card_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = cs.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(
                                if (blurCovers) cs.primary.copy(alpha = 0.16f)
                                else cs.surfaceVariant.copy(alpha = 0.75f),
                            )
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = stringResource(
                                if (blurCovers) R.string.cover_blur_state_on else R.string.cover_blur_state_off,
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (blurCovers) cs.primary else cs.onSurfaceVariant,
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.cover_blur_drawer_card_desc, tapCount, longPressSec),
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CoverBlurGestureConfigDialog(
    initialBlurCovers: Boolean,
    initialTapCount: Int,
    initialLongPressSec: Int,
    initialShowNoticeOnLaunch: Boolean,
    onDismiss: () -> Unit,
    onSave: (blurCovers: Boolean, tapCount: Int, longPressSec: Int, showNoticeOnLaunch: Boolean) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    var draftBlurCovers by remember { mutableStateOf(initialBlurCovers) }
    var draftTapCount by remember { mutableIntStateOf(initialTapCount.coerceIn(2, 20)) }
    var draftLongPressSec by remember { mutableIntStateOf(initialLongPressSec.coerceIn(1, 15)) }
    var draftShowNotice by remember { mutableStateOf(initialShowNoticeOnLaunch) }

    val tapPresets = remember { listOf(3, 5, 7, 10) }
    val holdPresets = remember { listOf(2, 3, 5, 8, 10) }

    LiquidGlassDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = GlassIcons.EyeOff,
                    contentDescription = null,
                    tint = cs.primary,
                    modifier = Modifier.size(22.dp),
                )
                Text(
                    text = stringResource(R.string.cover_blur_config_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = cs.onSurface,
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // 1. 当前遮罩实时开关
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.cover_blur_config_switch_label),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = cs.onSurface,
                    )
                    LiquidGlassChip(
                        text = stringResource(
                            if (draftBlurCovers) R.string.cover_blur_state_on else R.string.cover_blur_state_off,
                        ),
                        selected = draftBlurCovers,
                        backdrop = null,
                        leadingIcon = if (draftBlurCovers) GlassIcons.EyeOff else GlassIcons.Eye,
                        onClick = { draftBlurCovers = !draftBlurCovers },
                    )
                }

                HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.45f))

                // 2. 快速点击关闭次数（2~20次）
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = stringResource(R.string.cover_blur_config_taps_label),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = cs.onSurface,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            LiquidGlassCapsule(
                                backdrop = null,
                                elevated = false,
                                onClick = { if (draftTapCount > 2) draftTapCount-- },
                            ) {
                                Text(
                                    text = "−",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (draftTapCount > 2) cs.onSurface else cs.onSurfaceVariant.copy(alpha = 0.4f),
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                )
                            }
                            Text(
                                text = stringResource(R.string.cover_blur_taps_fmt, draftTapCount),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = cs.primary,
                            )
                            LiquidGlassCapsule(
                                backdrop = null,
                                elevated = false,
                                onClick = { if (draftTapCount < 20) draftTapCount++ },
                            ) {
                                Text(
                                    text = "+",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (draftTapCount < 20) cs.onSurface else cs.onSurfaceVariant.copy(alpha = 0.4f),
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        tapPresets.forEach { preset ->
                            LiquidGlassChip(
                                text = stringResource(R.string.cover_blur_taps_fmt, preset),
                                selected = draftTapCount == preset,
                                backdrop = null,
                                onClick = { draftTapCount = preset },
                            )
                        }
                    }
                }

                HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.45f))

                // 3. 长按主页开启时长（1~15秒）
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = stringResource(R.string.cover_blur_config_hold_label),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = cs.onSurface,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            LiquidGlassCapsule(
                                backdrop = null,
                                elevated = false,
                                onClick = { if (draftLongPressSec > 1) draftLongPressSec-- },
                            ) {
                                Text(
                                    text = "−",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (draftLongPressSec > 1) cs.onSurface else cs.onSurfaceVariant.copy(alpha = 0.4f),
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                )
                            }
                            Text(
                                text = stringResource(R.string.cover_blur_secs_fmt, draftLongPressSec),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = cs.primary,
                            )
                            LiquidGlassCapsule(
                                backdrop = null,
                                elevated = false,
                                onClick = { if (draftLongPressSec < 15) draftLongPressSec++ },
                            ) {
                                Text(
                                    text = "+",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (draftLongPressSec < 15) cs.onSurface else cs.onSurfaceVariant.copy(alpha = 0.4f),
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        holdPresets.forEach { preset ->
                            LiquidGlassChip(
                                text = stringResource(R.string.cover_blur_secs_fmt, preset),
                                selected = draftLongPressSec == preset,
                                backdrop = null,
                                onClick = { draftLongPressSec = preset },
                            )
                        }
                    }
                }

                HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.45f))

                // 4. 启动防社死提示弹窗开关
                val noticeRowShape = RoundedCornerShape(12.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .jellyClickable(isGlassExpand = false, clipShape = noticeRowShape) {
                            draftShowNotice = !draftShowNotice
                        }
                        .clip(noticeRowShape)
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (draftShowNotice) cs.primary else Color.Transparent)
                            .border(
                                width = 1.5.dp,
                                color = if (draftShowNotice) cs.primary else cs.onSurfaceVariant.copy(alpha = 0.65f),
                                shape = RoundedCornerShape(6.dp),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (draftShowNotice) {
                            Icon(
                                imageVector = GlassIcons.Check,
                                contentDescription = null,
                                tint = cs.onPrimary,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                    Text(
                        text = stringResource(R.string.cover_blur_config_show_notice),
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                    )
                }
            }
        },
        dismissButton = {
            LiquidGlassDialogButton(
                text = stringResource(R.string.action_cancel),
                onClick = onDismiss,
            )
        },
        confirmButton = {
            LiquidGlassDialogButton(
                text = stringResource(R.string.action_save),
                primary = true,
                onClick = { onSave(draftBlurCovers, draftTapCount, draftLongPressSec, draftShowNotice) },
            )
        },
    )
}

@Composable
private fun FloatingLiquidGlassNavBar(
    backdrop: Backdrop,
    pagerState: PagerState,
    onSelectTab: (MainTab) -> Unit,
    onDragPreviewTab: (MainTab) -> Unit = onSelectTab,
    homeRapidTapThreshold: Int = 5,
    homeLongPressDurationMs: Long = 5000L,
    onHomeRapidMultiTap: () -> Unit = {},
    onHomeLongPress: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val isDark = LocalIsDarkTheme.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current

    val latestTapThreshold by rememberUpdatedState(homeRapidTapThreshold.coerceIn(2, 20))
    val latestLongPressMs by rememberUpdatedState(homeLongPressDurationMs.coerceIn(1000L, 15000L))

    var homeRapidTapCount by remember { mutableIntStateOf(0) }
    var lastHomeTapMs by remember { mutableLongStateOf(0L) }
    var homeLongPressConsumed by remember { mutableStateOf(false) }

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

    // 整条底栏与液滴的 Q 弹果冻形变物理（点击 + 滑动均触发明显回弹）
    val barJellyScaleX = remember { Animatable(1f) }
    val barJellyScaleY = remember { Animatable(1f) }
    val barTapNudgeX = remember { Animatable(0f) }
    val dropletJellyScaleX = remember { Animatable(1f) }
    val dropletJellyScaleY = remember { Animatable(1f) }

    fun triggerNavBarJelly(directionSign: Float, strong: Boolean = true) {
        scope.launch {
            val sx = if (strong) 1.022f else 1.014f
            val sy = if (strong) 0.968f else 0.980f
            val dsx = if (strong) 1.075f else 1.045f
            val dsy = if (strong) 0.935f else 0.960f
            val nudge = directionSign * with(density) { (if (strong) 3.dp else 1.8.dp).toPx() }
            launch {
                barJellyScaleX.animateTo(sx, LiquidSprings.JellyPress)
                barJellyScaleX.animateTo(1f, LiquidSprings.NavBarJelly)
            }
            launch {
                barJellyScaleY.animateTo(sy, LiquidSprings.JellyPress)
                barJellyScaleY.animateTo(1f, LiquidSprings.NavBarJelly)
            }
            launch {
                barTapNudgeX.animateTo(nudge, LiquidSprings.JellyPress)
                barTapNudgeX.animateTo(0f, LiquidSprings.NavBarJelly)
            }
            launch {
                dropletJellyScaleX.animateTo(dsx, LiquidSprings.JellyPress)
                dropletJellyScaleX.animateTo(1f, LiquidSprings.NavBarJelly)
            }
            launch {
                dropletJellyScaleY.animateTo(dsy, LiquidSprings.JellyPress)
                dropletJellyScaleY.animateTo(1f, LiquidSprings.NavBarJelly)
            }
        }
    }

    // 页面左右滑动切换落定后，自动给底栏和液滴注入一次 Q 弹果冻着陆回弹
    var lastSettledPage by remember { mutableIntStateOf(pagerState.settledPage) }
    LaunchedEffect(pagerState.settledPage) {
        val prev = lastSettledPage
        if (pagerState.settledPage != prev) {
            val dir = (pagerState.settledPage - prev).toFloat().sign
            lastSettledPage = pagerState.settledPage
            triggerNavBarJelly(directionSign = dir, strong = false)
        }
    }

    val pressProgressState = animateFloatAsState(
        targetValue = if (isDragging) 1f else 0f,
        animationSpec = LiquidSprings.NavBarJelly,
        label = "nav_lens_press",
    )

    // 仅离散页码变化时触发选中高亮重组；连续浮点滑动位置只在 graphicsLayer / drawBackdrop 绘制阶段读取，
    // 彻底消除左右划页时底栏 120Hz 高频重组掉帧
    val activeTabIndex by remember(pagerState) {
        derivedStateOf {
            val pos = if (isDragging) dragIndicatorPos.value else pagerState.currentPage.toFloat()
            pos.roundToInt().coerceIn(0, tabCount - 1)
        }
    }

    BoxWithConstraints(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.CenterStart,
    ) {
        val maxWidthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val tabWidthPx = with(density) { ((maxWidthPx - 8.dp.toPx()) / tabCount).coerceAtLeast(1f) }
        val maxPanelSlidePx = with(density) { 8.dp.toPx() }

        fun readIndicatorPos(): Float {
            return if (isDragging) {
                dragIndicatorPos.value
            } else {
                (pagerState.currentPage + pagerState.currentPageOffsetFraction)
                    .fastCoerceIn(0f, (tabCount - 1).toFloat())
            }
        }

        fun readPanelOffset(): Float {
            val fraction = (dragPanelOffset.value / maxWidthPx).fastCoerceIn(-1f, 1f)
            return maxPanelSlidePx * fraction.sign * EaseOut.transform(abs(fraction))
        }

        fun readDistToRest(pos: Float): Float = abs(pos - pos.roundToInt())

        fun readActiveMotion(pos: Float): Float =
            (pressProgressState.value + (readDistToRest(pos) * 1.55f)).fastCoerceIn(0f, 1f)

        // 1. 外层纯净无色液态玻璃底座（按住滑块拖动经过任意标签位置时，实时切换展示对应页面 + 触发 Q 弹果冻形变）
        val barPadPx = with(density) { 4.dp.toPx() }
        var lastDraggedTabIdx by remember { mutableIntStateOf(pagerState.currentPage) }
        Row(
            modifier = Modifier
                .pointerInput(tabWidthPx, barPadPx) {
                    detectHorizontalDragGestures(
                        onDragStart = { startOffset ->
                            isDragging = true
                            val startPos = ((startOffset.x - barPadPx) / tabWidthPx - 0.5f)
                                .coerceIn(0f, (tabCount - 1).toFloat())
                            val hovered = startPos.roundToInt().coerceIn(0, tabCount - 1)
                            lastDraggedTabIdx = hovered
                            onDragPreviewTab(tabs[hovered])
                            scope.launch { dragIndicatorPos.snapTo(startPos) }
                        },
                        onDragCancel = {
                            isDragging = false
                            triggerNavBarJelly(directionSign = 0f, strong = true)
                            scope.launch {
                                dragPanelOffset.animateTo(0f, LiquidSprings.NavBarJelly)
                            }
                        },
                        onDragEnd = {
                            val targetIdx = dragIndicatorPos.value.roundToInt().coerceIn(0, tabCount - 1)
                            val dir = (dragPanelOffset.value).sign
                            isDragging = false
                            triggerNavBarJelly(directionSign = dir, strong = true)
                            onSelectTab(tabs[targetIdx])
                            scope.launch {
                                dragPanelOffset.animateTo(0f, LiquidSprings.NavBarJelly)
                            }
                        },
                        onHorizontalDrag = { _, dragAmount ->
                            val next = (dragIndicatorPos.value + dragAmount / tabWidthPx)
                                .coerceIn(0f, (tabCount - 1).toFloat())
                            val hovered = next.roundToInt().coerceIn(0, tabCount - 1)
                            if (hovered != lastDraggedTabIdx) {
                                val stepDir = (hovered - lastDraggedTabIdx).toFloat().sign
                                lastDraggedTabIdx = hovered
                                onDragPreviewTab(tabs[hovered])
                                triggerNavBarJelly(directionSign = stepDir, strong = false)
                            }
                            scope.launch {
                                dragIndicatorPos.snapTo(next)
                                dragPanelOffset.snapTo(dragPanelOffset.value + dragAmount)
                            }
                        },
                    )
                }
                .graphicsLayer {
                    val motion = readActiveMotion(readIndicatorPos())
                    translationX = readPanelOffset() + barTapNudgeX.value
                    scaleX = barJellyScaleX.value * (1f + motion * 0.032f)
                    scaleY = barJellyScaleY.value * (1f - motion * 0.045f)
                }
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
                        val pressP = pressProgressState.value
                        val s = lerp(1f, 1f + 14.dp.toPx() / size.width.coerceAtLeast(1f), pressP)
                        scaleX = s
                        scaleY = lerp(1f, 0.94f, pressP)
                    },
                    onDrawSurface = { drawOutline(CircleShape.createOutline(size, layoutDirection, this), containerColor) },
                )
                .height(68.dp)
                .fillMaxWidth()
                .padding(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEachIndexed { idx, tab ->
                val selected = idx == activeTabIndex
                val pulse = rememberJellyPulseScale(if (selected) activeTabIndex else -1)
                val homeHoldModifier = if (tab == MainTab.HOME) {
                    Modifier.pointerInput(Unit) {
                        val slop = viewConfiguration.touchSlop * 2f
                        awaitEachGesture {
                            val down = awaitFirstDown(
                                requireUnconsumed = false,
                                pass = PointerEventPass.Initial,
                            )
                            homeLongPressConsumed = false
                            var triggered = false
                            val holdJob = scope.launch {
                                kotlinx.coroutines.delay(latestLongPressMs)
                                triggered = true
                                homeLongPressConsumed = true
                                homeRapidTapCount = 0
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                triggerNavBarJelly(directionSign = 0f, strong = true)
                                onHomeLongPress()
                            }
                            try {
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                    val change = event.changes.firstOrNull { it.id == down.id }
                                    if (change == null || !change.pressed) {
                                        break
                                    }
                                    if ((change.position - down.position).getDistance() > slop) {
                                        break
                                    }
                                }
                            } finally {
                                holdJob.cancel()
                                if (triggered) {
                                    scope.launch {
                                        kotlinx.coroutines.delay(200L)
                                        homeLongPressConsumed = false
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Modifier
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .then(homeHoldModifier)
                        .jellyClickable(
                            isGlassExpand = true,
                            clipShape = CircleShape,
                        ) {
                            if (tab == MainTab.HOME) {
                                if (homeLongPressConsumed) return@jellyClickable
                                val now = System.currentTimeMillis()
                                if (now - lastHomeTapMs <= 550L) {
                                    homeRapidTapCount++
                                } else {
                                    homeRapidTapCount = 1
                                }
                                lastHomeTapMs = now
                                if (homeRapidTapCount >= latestTapThreshold) {
                                    homeRapidTapCount = 0
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onHomeRapidMultiTap()
                                }
                            } else {
                                homeRapidTapCount = 0
                            }
                            val dir = (idx - activeTabIndex).toFloat().sign
                            triggerNavBarJelly(directionSign = dir, strong = true)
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

        // 2. 高亮着色副本（供放大折射液滴采样，同步外层 Q 弹形变，零逐帧重组）
        Row(
            modifier = Modifier
                .clearAndSetSemantics {}
                .alpha(0f)
                .layerBackdrop(tabsBackdrop)
                .graphicsLayer {
                    val motion = readActiveMotion(readIndicatorPos())
                    translationX = readPanelOffset() + barTapNudgeX.value
                    scaleX = barJellyScaleX.value * (1f + motion * 0.032f)
                    scaleY = barJellyScaleY.value * (1f - motion * 0.045f)
                }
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
                    onDrawSurface = { drawOutline(CircleShape.createOutline(size, layoutDirection, this), containerColor) },
                )
                .height(60.dp)
                .fillMaxWidth()
                .padding(horizontal = 4.dp)
                .graphicsLayer(colorFilter = ColorFilter.tint(cs.primary)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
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
                            val magnifyScale = lerp(1f, 1.22f, readActiveMotion(readIndicatorPos()))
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

        // 3. 悬浮滑动纯净无色真液态玻璃放大透镜液滴（不拦截点击，滑动拉伸 + 落定 Q 弹果冻震动，全绘制阶段更新零重组）
        Box(
            modifier = Modifier
                .padding(horizontal = 4.dp)
                .graphicsLayer {
                    translationX = readIndicatorPos() * tabWidthPx + readPanelOffset() + barTapNudgeX.value
                }
                .drawBackdrop(
                    backdrop = combinedLensBackdrop,
                    shape = { CircleShape },
                    effects = {
                        val motion = readActiveMotion(readIndicatorPos())
                        val lensStrength = lerp(0.58f, 1.0f, motion)
                        lens(
                            refractionHeight = 13.dp.toPx() * lensStrength,
                            refractionAmount = 20.dp.toPx() * lensStrength,
                            depthEffect = true,
                            chromaticAberration = true,
                        )
                    },
                    highlight = {
                        val motion = readActiveMotion(readIndicatorPos())
                        Highlight.Default.copy(alpha = lerp(0.80f, 1.0f, motion))
                    },
                    shadow = {
                        val motion = readActiveMotion(readIndicatorPos())
                        Shadow(
                            radius = lerp(10f, 22f, motion).dp,
                            color = Color.Black.copy(alpha = if (isDark) 0.28f else 0.11f),
                            alpha = lerp(0.45f, 1.0f, motion),
                        )
                    },
                    innerShadow = {
                        val motion = readActiveMotion(readIndicatorPos())
                        InnerShadow(radius = 8.dp * motion, alpha = motion)
                    },
                    layerBlock = {
                        val pos = readIndicatorPos()
                        val popScale = lerp(1f, 1.26f, pressProgressState.value)
                        val velocityStretch = (readDistToRest(pos) * 0.36f).fastCoerceIn(0f, 0.28f)
                        scaleX = popScale * (1f + velocityStretch) * dropletJellyScaleX.value
                        scaleY = popScale * (1f - velocityStretch * 0.40f) * dropletJellyScaleY.value
                    },
                    onDrawSurface = {
                        val motion = readActiveMotion(readIndicatorPos())
                        drawOutline(
                            CircleShape.createOutline(size, layoutDirection, this),
                            if (isDark) Color.White.copy(alpha = lerp(0.09f, 0.03f, motion))
                            else Color.White.copy(alpha = lerp(0.24f, 0.08f, motion)),
                        )
                    },
                )
                .height(60.dp)
                .fillMaxWidth(1f / tabCount),
        )
    }
}
