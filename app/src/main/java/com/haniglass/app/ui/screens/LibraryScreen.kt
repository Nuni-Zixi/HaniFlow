package com.haniglass.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import com.haniglass.app.R
import com.haniglass.app.data.AppPrefs
import com.haniglass.app.data.DownloadRecord
import com.haniglass.app.data.DownloadStatus
import com.haniglass.app.data.HanimeNetwork
import com.haniglass.app.data.SiteSource
import com.haniglass.app.data.UserPlaylist
import com.haniglass.app.data.VideoArtist
import com.haniglass.app.data.VideoDownloader
import com.haniglass.app.data.VideoItem
import com.haniglass.app.ui.LoginActivity
import com.haniglass.app.ui.components.GlassVideoCard
import com.haniglass.app.ui.glass.CoverAsyncImage
import com.haniglass.app.ui.glass.CoverBlurOverlay
import com.haniglass.app.ui.glass.CrispUserAvatar
import com.haniglass.app.ui.glass.GlassIcons
import com.haniglass.app.ui.glass.LiquidGlassCapsule
import com.haniglass.app.ui.glass.LiquidGlassCard
import com.haniglass.app.ui.glass.LiquidGlassChip
import com.haniglass.app.ui.glass.LiquidGlassDialog
import com.haniglass.app.ui.glass.LiquidGlassDialogButton
import com.haniglass.app.ui.glass.LiquidGlassIconButton
import com.haniglass.app.ui.glass.LiquidGlassSurface
import com.haniglass.app.ui.glass.LiquidSprings
import com.haniglass.app.ui.glass.LocalBlurCovers
import com.haniglass.app.ui.glass.MonetGlassCanvas
import com.haniglass.app.ui.glass.coverBlurEffect
import com.haniglass.app.ui.glass.jellyClickable
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlinx.coroutines.launch
import java.util.Locale

object LibraryTabs {
    const val FAVORITES = 0
    const val HISTORY = 1
    const val DOWNLOADS = 2
    const val LIKES = 3
    const val SAVES = 4
    const val FOLLOWING = 5
    const val PLAYLISTS = 6
    const val CREATORS = 7
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LibraryScreen(
    prefs: AppPrefs,
    network: HanimeNetwork,
    downloader: VideoDownloader,
    sharedBackdrop: Backdrop,
    requestedTabIndex: Int = LibraryTabs.FAVORITES,
    tabNavNonce: Int = 0,
    onOpenVideo: (String) -> Unit,
    onOpenArtist: (VideoArtist, String) -> Unit = { _, _ -> },
    onPlayLocalDownload: (DownloadRecord) -> Unit,
    onOpenExternalDownload: (DownloadRecord) -> Unit = {},
    onShareDownload: (DownloadRecord) -> Unit = {},
    onOpenDownloads: () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val cs = MaterialTheme.colorScheme
    val pageBackdrop = rememberLayerBackdrop()

    val activeSite by prefs.activeSite.collectAsState()
    val favorites by prefs.favorites.collectAsState()
    val history by prefs.history.collectAsState()
    val downloads by downloader.downloads.collectAsState()
    val userProfile by prefs.userProfile.collectAsState()
    val privacySettings by prefs.privacySettings.collectAsState()
    val currentCountry by network.currentCountry.collectAsState()

    var tabIndex by remember { mutableIntStateOf(requestedTabIndex) }
    var showCookieDialog by remember { mutableStateOf(false) }
    var showAccountDialog by remember { mutableStateOf(false) }
    var cookieInput by remember { mutableStateOf("") }
    var selectedDownloadIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var pendingDeleteDownloads by remember { mutableStateOf<List<DownloadRecord>>(emptyList()) }
    var deleteLocalFilesChecked by remember { mutableStateOf(true) }
    var pendingShareDownload by remember { mutableStateOf<DownloadRecord?>(null) }

    var onlineVideos by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
    var onlinePlaylists by remember { mutableStateOf<List<UserPlaylist>>(emptyList()) }
    var followedCreators by remember { mutableStateOf<List<VideoArtist>>(emptyList()) }
    var activePlaylist by remember { mutableStateOf<UserPlaylist?>(null) }
    var onlineLoading by remember { mutableStateOf(false) }
    var searchExpanded by remember { mutableStateOf(false) }
    var librarySearchQuery by remember { mutableStateOf("") }

    // 顶部分类胶囊栏跟随页面滚动平滑收起/弹出（带滚动滞回防抖，消除任何抽搐；亦支持点击左上角「片库」按钮切换）
    var chipsExpanded by remember { mutableStateOf(true) }
    val scrollConnection = remember {
        object : NestedScrollConnection {
            private var scrollAccum = 0f
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                val dy = available.y
                if ((dy < 0f && scrollAccum > 0f) || (dy > 0f && scrollAccum < 0f)) {
                    scrollAccum = 0f
                }
                scrollAccum += dy
                if (scrollAccum < -42f) {
                    if (chipsExpanded) chipsExpanded = false
                    scrollAccum = 0f
                } else if (scrollAccum > 42f) {
                    if (!chipsExpanded) chipsExpanded = true
                    scrollAccum = 0f
                }
                return Offset.Zero
            }
        }
    }
    val splitProgressState = animateFloatAsState(
        targetValue = if (chipsExpanded && !searchExpanded) 1f else 0f,
        animationSpec = LiquidSprings.HeaderSmooth,
        label = "library_glass_split",
    )
    val showCategoryChips by remember {
        derivedStateOf { splitProgressState.value > 0.01f }
    }

    val qFilter = librarySearchQuery.trim()
    val filteredFavorites = remember(favorites, qFilter) {
        if (qFilter.isEmpty()) favorites
        else favorites.filter {
            it.title.contains(qFilter, ignoreCase = true) || it.artist.contains(qFilter, ignoreCase = true)
        }
    }
    val filteredHistory = remember(history, qFilter) {
        if (qFilter.isEmpty()) history
        else history.filter {
            it.title.contains(qFilter, ignoreCase = true) || it.artist.contains(qFilter, ignoreCase = true)
        }
    }
    val filteredOnlineVideos = remember(onlineVideos, qFilter) {
        if (qFilter.isEmpty()) onlineVideos
        else onlineVideos.filter {
            it.title.contains(qFilter, ignoreCase = true) || it.artist.contains(qFilter, ignoreCase = true)
        }
    }
    val filteredCreators = remember(followedCreators, qFilter) {
        if (qFilter.isEmpty()) followedCreators
        else followedCreators.filter { it.name.contains(qFilter, ignoreCase = true) }
    }
    val filteredPlaylists = remember(onlinePlaylists, qFilter) {
        if (qFilter.isEmpty()) onlinePlaylists
        else onlinePlaylists.filter { it.title.contains(qFilter, ignoreCase = true) }
    }
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    // 固定顶部留白（避免动画逐帧修改 contentPadding 引发 LazyVerticalGrid 全量 relayout 掉帧，并确保不与第2行分类重叠）
    val contentTopPad = statusBarTop + when {
        searchExpanded -> 122.dp
        activeSite.supportsCloudLists -> 174.dp
        else -> 120.dp
    }

    LaunchedEffect(tabNavNonce) {
        if (tabNavNonce > 0) {
            tabIndex = if (!activeSite.supportsCloudLists && requestedTabIndex >= LibraryTabs.LIKES) {
                LibraryTabs.FAVORITES
            } else {
                requestedTabIndex
            }
            activePlaylist = null
            chipsExpanded = true
        }
    }

    LaunchedEffect(activeSite) {
        activePlaylist = null
        onlineVideos = emptyList()
        onlinePlaylists = emptyList()
        followedCreators = emptyList()
        if (!activeSite.supportsCloudLists && tabIndex >= LibraryTabs.LIKES) {
            tabIndex = LibraryTabs.FAVORITES
        }
        if (activeSite.supportsLogin && userProfile == null && prefs.getSiteLoginCookie(activeSite).isNotBlank()) {
            network.fetchHomePage()
        }
    }

    fun refreshProfileFromHome() {
        if (!activeSite.supportsLogin) return
        scope.launch {
            network.fetchHomePage()
        }
    }

    fun loadOnlineTab(idx: Int) {
        if (!activeSite.supportsCloudLists) return
        val uid = userProfile?.userId ?: return
        scope.launch {
            onlineLoading = true
            activePlaylist = null
            when (idx) {
                LibraryTabs.LIKES -> network.fetchUserList(uid, "likes").onSuccess { onlineVideos = it }
                LibraryTabs.SAVES -> network.fetchUserList(uid, "saves").onSuccess { onlineVideos = it }
                LibraryTabs.FOLLOWING -> network.fetchUserSubscriptions(uid).onSuccess { onlineVideos = it }
                LibraryTabs.PLAYLISTS -> network.fetchUserPlaylists(uid).onSuccess { onlinePlaylists = it }
                LibraryTabs.CREATORS -> network.fetchSubscribedArtists(uid).onSuccess { followedCreators = it }
            }
            onlineLoading = false
        }
    }

    LaunchedEffect(tabIndex, userProfile?.userId, activeSite) {
        if (tabIndex >= LibraryTabs.LIKES && userProfile != null && activeSite.supportsCloudLists) {
            loadOnlineTab(tabIndex)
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
            when (tabIndex) {
                LibraryTabs.FAVORITES -> {
                    if (filteredFavorites.isEmpty()) {
                        EmptyHintBox(
                            if (qFilter.isNotEmpty()) stringResource(R.string.search_empty)
                            else stringResource(R.string.library_favorites_empty),
                        )
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = contentTopPad, bottom = 118.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(filteredFavorites, key = { "fav_${activeSite.id}_${it.videoCode}" }) { item ->
                                GlassVideoCard(item = item, onClick = { onOpenVideo(item.videoCode) })
                            }
                        }
                    }
                }
                LibraryTabs.HISTORY -> {
                    if (filteredHistory.isEmpty()) {
                        EmptyHintBox(
                            if (qFilter.isNotEmpty()) stringResource(R.string.search_empty)
                            else stringResource(R.string.library_history_empty),
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = contentTopPad, bottom = 118.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(filteredHistory, key = { "his_${activeSite.id}_${it.videoCode}" }) { entry ->
                                val progress = if (entry.durationMs > 0L) {
                                    (entry.positionMs.toFloat() / entry.durationMs.toFloat()).coerceIn(0f, 1f)
                                } else {
                                    0f
                                }
                                LiquidGlassCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = { onOpenVideo(entry.videoCode) },
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .width(124.dp)
                                                .aspectRatio(16f / 10f)
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(cs.surfaceVariant),
                                        ) {
                                            val blurCovers = LocalBlurCovers.current
                                            CoverAsyncImage(
                                                model = entry.coverUrl,
                                                contentDescription = entry.title,
                                                contentScale = ContentScale.Crop,
                                                maxDecodeWidth = 360,
                                                maxDecodeHeight = 240,
                                                blurEnabled = blurCovers,
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                            CoverBlurOverlay(enabled = blurCovers)
                                            LinearProgressIndicator(
                                                progress = { progress },
                                                color = cs.primary,
                                                trackColor = Color.White.copy(alpha = 0.25f),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(3.dp)
                                                    .align(Alignment.BottomCenter),
                                            )
                                        }
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = entry.title,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = cs.onSurface,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            if (entry.artist.isNotBlank()) {
                                                Spacer(Modifier.height(3.dp))
                                                Text(
                                                    text = entry.artist,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = cs.onSurfaceVariant,
                                                )
                                            }
                                            Spacer(Modifier.height(5.dp))
                                            val sec = (entry.positionMs / 1000L).coerceAtLeast(0L)
                                            val t = String.format(Locale.US, "%02d:%02d", sec / 60, sec % 60)
                                            Text(
                                                text = stringResource(R.string.library_resume_at, t),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = cs.primary,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                LibraryTabs.DOWNLOADS -> {
                    if (downloads.isEmpty()) {
                        EmptyHintBox(stringResource(R.string.library_downloads_empty))
                    } else {
                        val validIds = remember(downloads) { downloads.map { it.id }.toSet() }
                        val activeSelectedIds = remember(selectedDownloadIds, validIds) {
                            selectedDownloadIds.intersect(validIds)
                        }
                        val allSelected = activeSelectedIds.size == downloads.size && downloads.isNotEmpty()

                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 148.dp, bottom = 118.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            // 批量管理栏：全选按钮 + 紧邻其旁的删除记录按钮
                            item(key = "downloads_batch_bar") {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    LiquidGlassChip(
                                        text = if (allSelected) {
                                            stringResource(R.string.downloads_deselect_all)
                                        } else {
                                            stringResource(R.string.downloads_select_all)
                                        },
                                        selected = allSelected,
                                        leadingIcon = GlassIcons.Check,
                                        backdrop = null,
                                        onClick = {
                                            selectedDownloadIds = if (allSelected) emptySet() else validIds
                                        },
                                    )
                                    val deleteBtnLabel = if (activeSelectedIds.isNotEmpty()) {
                                        stringResource(R.string.downloads_delete_selected_fmt, activeSelectedIds.size)
                                    } else {
                                        stringResource(R.string.downloads_delete_records)
                                    }
                                    LiquidGlassChip(
                                        text = deleteBtnLabel,
                                        selected = activeSelectedIds.isNotEmpty(),
                                        leadingIcon = GlassIcons.Delete,
                                        backdrop = null,
                                        onClick = {
                                            val targets = if (activeSelectedIds.isNotEmpty()) {
                                                downloads.filter { it.id in activeSelectedIds }
                                            } else {
                                                downloads
                                            }
                                            if (targets.isNotEmpty()) {
                                                deleteLocalFilesChecked = true
                                                pendingDeleteDownloads = targets
                                            }
                                        },
                                    )
                                }
                            }

                            items(downloads, key = { it.id }) { rec ->
                                val isChecked = rec.id in activeSelectedIds
                                LiquidGlassCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = {
                                        if (activeSelectedIds.isNotEmpty()) {
                                            selectedDownloadIds = if (isChecked) {
                                                activeSelectedIds - rec.id
                                            } else {
                                                activeSelectedIds + rec.id
                                            }
                                        } else if (rec.status == DownloadStatus.COMPLETED && rec.savedUri.isNotBlank()) {
                                            onPlayLocalDownload(rec)
                                        }
                                    },
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        // 勾选圆环（果冻缩放作用于边框与底色整体，贴合无分离）
                                        Box(
                                            modifier = Modifier
                                                .size(26.dp)
                                                .jellyClickable(isGlassExpand = true, clipShape = CircleShape) {
                                                    selectedDownloadIds = if (isChecked) {
                                                        activeSelectedIds - rec.id
                                                    } else {
                                                        activeSelectedIds + rec.id
                                                    }
                                                }
                                                .clip(CircleShape)
                                                .background(if (isChecked) cs.primary else Color.Transparent)
                                                .border(
                                                    width = 1.6.dp,
                                                    color = if (isChecked) cs.primary else cs.outline.copy(alpha = 0.65f),
                                                    shape = CircleShape,
                                                ),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            if (isChecked) {
                                                Icon(
                                                    imageVector = GlassIcons.Check,
                                                    contentDescription = null,
                                                    tint = cs.onPrimary,
                                                    modifier = Modifier.size(15.dp),
                                                )
                                            }
                                        }
                                        Spacer(Modifier.width(10.dp))
                                        Box(
                                            modifier = Modifier
                                                .width(104.dp)
                                                .aspectRatio(16f / 10f)
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(cs.surfaceVariant),
                                        ) {
                                            val blurCovers = LocalBlurCovers.current
                                            CoverAsyncImage(
                                                model = rec.coverUrl,
                                                contentDescription = rec.title,
                                                contentScale = ContentScale.Crop,
                                                maxDecodeWidth = 320,
                                                maxDecodeHeight = 220,
                                                blurEnabled = blurCovers,
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                            CoverBlurOverlay(enabled = blurCovers)
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.BottomEnd)
                                                    .padding(4.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(0xA6000000))
                                                    .padding(horizontal = 7.dp, vertical = 2.dp),
                                            ) {
                                                Text(rec.quality, style = MaterialTheme.typography.labelSmall, color = Color.White)
                                            }
                                        }
                                        Spacer(Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = rec.title,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Medium,
                                                color = cs.onSurface,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Spacer(Modifier.height(4.dp))
                                            val statusText = when (rec.status) {
                                                DownloadStatus.RUNNING -> stringResource(R.string.download_status_running, rec.progress)
                                                DownloadStatus.COMPLETED -> stringResource(R.string.download_status_done)
                                                DownloadStatus.FAILED -> stringResource(R.string.download_status_failed, rec.error.orEmpty())
                                                DownloadStatus.CANCELED -> stringResource(R.string.download_status_canceled)
                                            }
                                            Text(
                                                text = statusText,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (rec.status == DownloadStatus.FAILED) cs.error else cs.primary,
                                            )
                                            if (rec.status == DownloadStatus.RUNNING) {
                                                Spacer(Modifier.height(5.dp))
                                                LinearProgressIndicator(
                                                    progress = { rec.progress / 100f },
                                                    modifier = Modifier.fillMaxWidth().height(4.dp).clip(CircleShape),
                                                )
                                                Spacer(Modifier.height(4.dp))
                                                Text(
                                                    text = VideoDownloader.formatProgressMetrics(rec),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = cs.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                        Spacer(Modifier.width(6.dp))
                                        if (rec.sourceUrl.isNotBlank()) {
                                            LiquidGlassIconButton(
                                                icon = GlassIcons.Copy,
                                                contentDescription = stringResource(R.string.downloads_copy_link),
                                                backdrop = null,
                                                size = 38.dp,
                                                iconSize = 18.dp,
                                                onClick = {
                                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                                    cm?.setPrimaryClip(ClipData.newPlainText("download_url", rec.sourceUrl))
                                                    Toast.makeText(
                                                        context,
                                                        context.getString(R.string.toast_download_link_copied),
                                                        Toast.LENGTH_SHORT,
                                                    ).show()
                                                },
                                            )
                                            Spacer(Modifier.width(5.dp))
                                        }
                                        if (rec.status == DownloadStatus.COMPLETED && rec.savedUri.isNotBlank()) {
                                            LiquidGlassIconButton(
                                                icon = GlassIcons.Share,
                                                contentDescription = stringResource(R.string.downloads_share_open),
                                                backdrop = null,
                                                size = 38.dp,
                                                iconSize = 18.dp,
                                                onClick = { pendingShareDownload = rec },
                                            )
                                            Spacer(Modifier.width(5.dp))
                                        }
                                        LiquidGlassIconButton(
                                            icon = if (rec.status == DownloadStatus.RUNNING) GlassIcons.Close else GlassIcons.Delete,
                                            contentDescription = stringResource(R.string.action_delete),
                                            backdrop = null,
                                            size = 38.dp,
                                            iconSize = 18.dp,
                                            onClick = {
                                                if (rec.status == DownloadStatus.RUNNING) {
                                                    downloader.cancelDownload(rec.id)
                                                } else {
                                                    deleteLocalFilesChecked = true
                                                    pendingDeleteDownloads = listOf(rec)
                                                }
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                LibraryTabs.LIKES, LibraryTabs.SAVES, LibraryTabs.FOLLOWING -> {
                    when {
                        !activeSite.supportsCloudLists -> EmptyHintBox(stringResource(R.string.site_feature_unsupported))
                        userProfile == null -> SignInPromptBox(
                            siteName = activeSite.displayName,
                            onSignIn = {
                                LoginActivity.onLoginSuccess = { refreshProfileFromHome() }
                                context.startActivity(
                                    Intent(context, LoginActivity::class.java)
                                        .putExtra(LoginActivity.EXTRA_SITE_ID, activeSite.id),
                                )
                            },
                            onImportCookie = { showCookieDialog = true },
                        )
                        onlineLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = cs.primary)
                        }
                        filteredOnlineVideos.isEmpty() -> EmptyHintBox(
                            if (qFilter.isNotEmpty()) stringResource(R.string.search_empty)
                            else stringResource(R.string.library_online_empty),
                        )
                        else -> LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = contentTopPad, bottom = 118.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(filteredOnlineVideos, key = { "ol_${activeSite.id}_${tabIndex}_${it.videoCode}" }) { item ->
                                GlassVideoCard(item = item, onClick = { onOpenVideo(item.videoCode) })
                            }
                        }
                    }
                }
                LibraryTabs.CREATORS -> {
                    when {
                        !activeSite.supportsCloudLists -> EmptyHintBox(stringResource(R.string.site_feature_unsupported))
                        userProfile == null -> SignInPromptBox(
                            siteName = activeSite.displayName,
                            onSignIn = {
                                LoginActivity.onLoginSuccess = { refreshProfileFromHome() }
                                context.startActivity(
                                    Intent(context, LoginActivity::class.java)
                                        .putExtra(LoginActivity.EXTRA_SITE_ID, activeSite.id),
                                )
                            },
                            onImportCookie = { showCookieDialog = true },
                        )
                        onlineLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = cs.primary)
                        }
                        filteredCreators.isEmpty() -> EmptyHintBox(
                            if (qFilter.isNotEmpty()) stringResource(R.string.search_empty)
                            else stringResource(R.string.library_online_empty),
                        )
                        else -> LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = contentTopPad, bottom = 118.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(filteredCreators, key = { "cr_${activeSite.id}_${it.name}" }) { creator ->
                                LiquidGlassCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = { onOpenArtist(creator, "") },
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.weight(1f),
                                        ) {
                                            CrispUserAvatar(
                                                avatarUrl = creator.avatarUrl,
                                                contentDescription = creator.name,
                                                size = 48.dp,
                                            )
                                            Spacer(Modifier.width(12.dp))
                                            Column {
                                                Text(
                                                    text = creator.name,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = cs.onSurface,
                                                )
                                                Text(
                                                    text = stringResource(R.string.artist_view_home),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = cs.primary,
                                                )
                                            }
                                        }
                                        Icon(
                                            imageVector = GlassIcons.ChevronRight,
                                            contentDescription = null,
                                            tint = cs.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                LibraryTabs.PLAYLISTS -> {
                    val opened = activePlaylist
                    when {
                        !activeSite.supportsCloudLists -> EmptyHintBox(stringResource(R.string.site_feature_unsupported))
                        userProfile == null -> SignInPromptBox(
                            siteName = activeSite.displayName,
                            onSignIn = {
                                LoginActivity.onLoginSuccess = { refreshProfileFromHome() }
                                context.startActivity(
                                    Intent(context, LoginActivity::class.java)
                                        .putExtra(LoginActivity.EXTRA_SITE_ID, activeSite.id),
                                )
                            },
                            onImportCookie = { showCookieDialog = true },
                        )
                        onlineLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = cs.primary)
                        }
                        opened != null -> {
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(2),
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = contentTopPad, bottom = 118.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                items(filteredOnlineVideos, key = { "plv_${it.videoCode}" }) { item ->
                                    GlassVideoCard(item = item, onClick = { onOpenVideo(item.videoCode) })
                                }
                            }
                        }
                        filteredPlaylists.isEmpty() -> EmptyHintBox(
                            if (qFilter.isNotEmpty()) stringResource(R.string.search_empty)
                            else stringResource(R.string.library_online_empty),
                        )
                        else -> LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = contentTopPad, bottom = 118.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(filteredPlaylists, key = { it.listCode }) { pl ->
                                LiquidGlassCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = {
                                        activePlaylist = pl
                                        scope.launch {
                                            onlineLoading = true
                                            network.fetchPlaylistVideos(pl.listCode).onSuccess { onlineVideos = it }
                                            onlineLoading = false
                                        }
                                    },
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .width(108.dp)
                                                .aspectRatio(16f / 10f)
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(cs.surfaceVariant),
                                        ) {
                                            val blurCovers = LocalBlurCovers.current
                                            CoverAsyncImage(
                                                model = pl.coverUrl,
                                                contentDescription = pl.title,
                                                contentScale = ContentScale.Crop,
                                                maxDecodeWidth = 320,
                                                maxDecodeHeight = 220,
                                                blurEnabled = blurCovers,
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                            CoverBlurOverlay(enabled = blurCovers)
                                        }
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(pl.title, style = MaterialTheme.typography.titleMedium, color = cs.onSurface)
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                text = stringResource(R.string.library_playlist_count, pl.count),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = cs.primary,
                                            )
                                        }
                                        Icon(
                                            imageVector = GlassIcons.ChevronRight,
                                            contentDescription = null,
                                            tint = cs.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 分离式无色真液态玻璃顶栏 + 随页面滚动隐藏/分裂弹出的片库分类胶囊栏
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(top = 10.dp),
        ) {
            Row(
                modifier = Modifier
                    .zIndex(2f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                // 左上角「片库」胶囊：点击即可自由收起/弹出下方多行分类按钮（与主页站点切换统一拉丝动效）
                LiquidGlassCapsule(
                    backdrop = pageBackdrop,
                    elevated = true,
                    refractionHeight = 15.dp,
                    refractionAmount = 24.dp,
                    blurRadius = 8.dp,
                    onClick = {
                        if (activePlaylist != null) {
                            activePlaylist = null
                        } else {
                            searchExpanded = false
                            chipsExpanded = !chipsExpanded
                        }
                    },
                    modifier = Modifier.weight(1f, fill = false),
                ) {
                    Row(
                        modifier = Modifier
                            .height(44.dp)
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = if (activePlaylist != null) GlassIcons.Back else GlassIcons.Library,
                            contentDescription = null,
                            tint = cs.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        val titleBase = activePlaylist?.title ?: stringResource(R.string.tab_library)
                        Text(
                            text = if (activeSite == SiteSource.HANIME1 || activePlaylist != null) {
                                titleBase
                            } else {
                                "$titleBase · ${activeSite.displayName}"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = cs.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (activePlaylist == null) {
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                imageVector = GlassIcons.ChevronDown,
                                contentDescription = null,
                                tint = cs.onSurfaceVariant,
                                modifier = Modifier
                                    .size(16.dp)
                                    .graphicsLayer {
                                        rotationZ = lerp(0f, 180f, splitProgressState.value.coerceIn(0f, 1f))
                                    },
                            )
                        }
                    }
                }

                Spacer(Modifier.width(8.dp))

                // 右侧等大圆形按钮组（统一 44.dp，与头像严丝合缝等大）：搜索 + 收藏 + 下载管理 + 清晰头像
                Row(
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LiquidGlassIconButton(
                        icon = if (searchExpanded) GlassIcons.Close else GlassIcons.Search,
                        contentDescription = stringResource(R.string.library_search_hint),
                        backdrop = pageBackdrop,
                        size = 44.dp,
                        iconSize = 19.dp,
                        highlighted = searchExpanded || qFilter.isNotEmpty(),
                        onClick = {
                            if (searchExpanded) {
                                searchExpanded = false
                                librarySearchQuery = ""
                            } else {
                                searchExpanded = true
                            }
                        },
                    )
                    LiquidGlassIconButton(
                        icon = GlassIcons.Heart,
                        contentDescription = stringResource(R.string.library_favorites, favorites.size),
                        backdrop = pageBackdrop,
                        size = 44.dp,
                        iconSize = 19.dp,
                        highlighted = tabIndex == LibraryTabs.FAVORITES,
                        onClick = {
                            activePlaylist = null
                            searchExpanded = false
                            tabIndex = LibraryTabs.FAVORITES
                        },
                    )
                    LiquidGlassIconButton(
                        icon = GlassIcons.Download,
                        contentDescription = stringResource(R.string.settings_download_manager),
                        backdrop = pageBackdrop,
                        size = 44.dp,
                        iconSize = 19.dp,
                        onClick = onOpenDownloads,
                    )
                    CrispUserAvatar(
                        avatarUrl = if (activeSite.supportsLogin) userProfile?.avatarUrl else null,
                        contentDescription = userProfile?.username ?: stringResource(R.string.account_sign_in),
                        size = 44.dp,
                        blurred = privacySettings.blurAvatar,
                        onClick = { showAccountDialog = true },
                    )
                }
            }

            // 搜索栏与 2×3 分类栏共用同一锚点 Box，切换时平滑渐隐渐显且绝不相互顶挤跳变
            Box(
                modifier = Modifier
                    .zIndex(2f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.TopStart,
            ) {
                // 2 行 × 3 列均匀对称分类栏（进度仅在 graphicsLayer 绘制阶段读取，零重组满帧；无浅色方形底框）
                if (showCategoryChips) {
                    val mergeOffsetPx = with(density) { (-26.dp).toPx() }
                    Column(
                        modifier = Modifier
                            .zIndex(1f)
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, top = 10.dp)
                            .graphicsLayer {
                                val p = splitProgressState.value.coerceIn(0f, 1f)
                                translationY = lerp(mergeOffsetPx, 0f, p)
                                scaleX = lerp(0.95f, 1f, p)
                                scaleY = lerp(0.88f, 1f, p)
                                transformOrigin = TransformOrigin(0.5f, 0f)
                                alpha = p
                            },
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (activeSite.supportsCloudLists) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                LiquidGlassChip(
                                    text = stringResource(R.string.library_history, history.size),
                                    selected = tabIndex == LibraryTabs.HISTORY,
                                    backdrop = null,
                                    leadingIcon = GlassIcons.History,
                                    compact = true,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        activePlaylist = null
                                        tabIndex = LibraryTabs.HISTORY
                                    },
                                )
                                LiquidGlassChip(
                                    text = stringResource(R.string.library_online_likes),
                                    selected = tabIndex == LibraryTabs.LIKES,
                                    backdrop = null,
                                    leadingIcon = GlassIcons.ThumbUp,
                                    compact = true,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        activePlaylist = null
                                        tabIndex = LibraryTabs.LIKES
                                    },
                                )
                                LiquidGlassChip(
                                    text = stringResource(R.string.library_online_later),
                                    selected = tabIndex == LibraryTabs.SAVES,
                                    backdrop = null,
                                    leadingIcon = GlassIcons.WatchLater,
                                    compact = true,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        activePlaylist = null
                                        tabIndex = LibraryTabs.SAVES
                                    },
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                LiquidGlassChip(
                                    text = stringResource(R.string.library_online_following),
                                    selected = tabIndex == LibraryTabs.FOLLOWING,
                                    backdrop = null,
                                    leadingIcon = GlassIcons.Follow,
                                    compact = true,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        activePlaylist = null
                                        tabIndex = LibraryTabs.FOLLOWING
                                    },
                                )
                                LiquidGlassChip(
                                    text = stringResource(R.string.profile_btn_creators),
                                    selected = tabIndex == LibraryTabs.CREATORS,
                                    backdrop = null,
                                    leadingIcon = GlassIcons.Account,
                                    compact = true,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        activePlaylist = null
                                        tabIndex = LibraryTabs.CREATORS
                                    },
                                )
                                LiquidGlassChip(
                                    text = stringResource(R.string.library_online_playlists),
                                    selected = tabIndex == LibraryTabs.PLAYLISTS,
                                    backdrop = null,
                                    leadingIcon = GlassIcons.Playlist,
                                    compact = true,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        activePlaylist = null
                                        tabIndex = LibraryTabs.PLAYLISTS
                                    },
                                )
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                LiquidGlassChip(
                                    text = stringResource(R.string.library_history, history.size),
                                    selected = tabIndex == LibraryTabs.HISTORY,
                                    backdrop = null,
                                    leadingIcon = GlassIcons.History,
                                    onClick = {
                                        activePlaylist = null
                                        tabIndex = LibraryTabs.HISTORY
                                    },
                                )
                            }
                        }
                    }
                }

                // 当前分类内实时搜索胶囊（响应优先级高于分类胶囊栏，共用同锚点平滑渐隐渐显）
                androidx.compose.animation.AnimatedVisibility(
                    visible = searchExpanded,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .zIndex(2f)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    LiquidGlassCapsule(
                        modifier = Modifier.fillMaxWidth(),
                        backdrop = pageBackdrop,
                        elevated = true,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = GlassIcons.Search,
                                contentDescription = null,
                                tint = cs.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Box(modifier = Modifier.weight(1f)) {
                                if (librarySearchQuery.isEmpty()) {
                                    Text(
                                        text = stringResource(R.string.library_search_hint),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = cs.onSurfaceVariant,
                                    )
                                }
                                BasicTextField(
                                    value = librarySearchQuery,
                                    onValueChange = { librarySearchQuery = it },
                                    singleLine = true,
                                    textStyle = TextStyle(color = cs.onSurface, fontSize = 14.5.sp),
                                    cursorBrush = SolidColor(cs.primary),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                            if (librarySearchQuery.isNotEmpty()) {
                                LiquidGlassIconButton(
                                    icon = GlassIcons.Close,
                                    contentDescription = stringResource(R.string.action_clear),
                                    onClick = { librarySearchQuery = "" },
                                    backdrop = null,
                                    size = 30.dp,
                                    iconSize = 15.dp,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // 片库液态玻璃账号弹窗（同步当前站点、隐藏名字+ID+国家、模糊头像、无登录站置灰红字标注）
    if (showAccountDialog) {
        val profile = if (activeSite.supportsLogin) userProfile else null
        LiquidGlassDialog(
            onDismissRequest = { showAccountDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CrispUserAvatar(
                        avatarUrl = profile?.avatarUrl,
                        contentDescription = profile?.username,
                        size = 54.dp,
                        blurred = privacySettings.blurAvatar,
                    )
                    Spacer(Modifier.width(12.dp))
                    Column {
                        val nameDisplay = when {
                            !activeSite.supportsLogin -> "${activeSite.displayName}"
                            profile == null -> stringResource(R.string.account_not_logged_in)
                            privacySettings.hideUserId -> stringResource(R.string.privacy_name_hidden)
                            else -> profile.username
                        }
                        Text(
                            text = nameDisplay,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = cs.onSurface,
                        )
                        if (!activeSite.supportsLogin) {
                            Text(
                                text = stringResource(R.string.site_login_unsupported),
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.error,
                            )
                        } else {
                            val idText = when {
                                profile == null -> stringResource(R.string.account_sign_in_hint)
                                privacySettings.hideUserId -> stringResource(R.string.privacy_id_hidden)
                                else -> stringResource(R.string.account_id_fmt, profile.userId)
                            }
                            Text(
                                text = idText,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (profile != null) cs.primary else cs.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = if (privacySettings.hideUserId) {
                                stringResource(R.string.privacy_country_hidden)
                            } else {
                                stringResource(R.string.account_country_fmt, currentCountry)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.onSurfaceVariant,
                        )
                    }
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        LiquidGlassChip(
                            text = stringResource(R.string.privacy_hide_id),
                            selected = privacySettings.hideUserId,
                            backdrop = null,
                            leadingIcon = if (privacySettings.hideUserId) GlassIcons.EyeOff else GlassIcons.Eye,
                            onClick = { prefs.updatePrivacySettings { it.copy(hideUserId = !it.hideUserId) } },
                            modifier = Modifier.weight(1f),
                        )
                        LiquidGlassChip(
                            text = stringResource(R.string.privacy_blur_avatar),
                            selected = privacySettings.blurAvatar,
                            backdrop = null,
                            leadingIcon = if (privacySettings.blurAvatar) GlassIcons.EyeOff else GlassIcons.Eye,
                            onClick = { prefs.updatePrivacySettings { it.copy(blurAvatar = !it.blurAvatar) } },
                            modifier = Modifier.weight(1f),
                        )
                    }

                    if (!activeSite.supportsLogin) {
                        LiquidGlassChip(
                            text = stringResource(R.string.account_sign_in),
                            selected = false,
                            enabled = false,
                            backdrop = null,
                            leadingIcon = GlassIcons.Account,
                            onClick = {},
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else if (profile == null) {
                        LiquidGlassChip(
                            text = "${activeSite.displayName} · ${stringResource(R.string.account_sign_in)}",
                            selected = true,
                            backdrop = null,
                            leadingIcon = GlassIcons.Account,
                            onClick = {
                                showAccountDialog = false
                                LoginActivity.onLoginSuccess = { refreshProfileFromHome() }
                                context.startActivity(
                                    Intent(context, LoginActivity::class.java)
                                        .putExtra(LoginActivity.EXTRA_SITE_ID, activeSite.id),
                                )
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        LiquidGlassChip(
                            text = stringResource(R.string.account_cookie_login),
                            selected = false,
                            backdrop = null,
                            onClick = {
                                showAccountDialog = false
                                showCookieDialog = true
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        LiquidGlassChip(
                            text = stringResource(R.string.action_refresh),
                            selected = true,
                            backdrop = null,
                            leadingIcon = GlassIcons.Refresh,
                            onClick = {
                                showAccountDialog = false
                                refreshProfileFromHome()
                                if (tabIndex >= LibraryTabs.LIKES) loadOnlineTab(tabIndex)
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        LiquidGlassChip(
                            text = stringResource(R.string.account_cookie_login),
                            selected = false,
                            backdrop = null,
                            onClick = {
                                showAccountDialog = false
                                showCookieDialog = true
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        LiquidGlassChip(
                            text = stringResource(R.string.account_logout),
                            selected = false,
                            backdrop = null,
                            onClick = {
                                showAccountDialog = false
                                network.clearSessionCookies(activeSite)
                                if (tabIndex >= LibraryTabs.LIKES) tabIndex = LibraryTabs.FAVORITES
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            },
            confirmButton = {
                LiquidGlassDialogButton(
                    text = stringResource(R.string.action_close),
                    onClick = { showAccountDialog = false },
                    primary = true,
                )
            },
        )
    }

    if (showCookieDialog) {
        LiquidGlassDialog(
            onDismissRequest = { showCookieDialog = false },
            title = {
                Text(
                    text = "${activeSite.displayName} · ${stringResource(R.string.cookie_dialog_title)}",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = cs.onSurface,
                )
            },
            text = {
                OutlinedTextField(
                    value = cookieInput,
                    onValueChange = { cookieInput = it },
                    placeholder = { Text(stringResource(R.string.cookie_dialog_hint)) },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                LiquidGlassDialogButton(
                    text = stringResource(R.string.action_confirm),
                    primary = true,
                    onClick = {
                        if (cookieInput.isNotBlank()) {
                            prefs.setSiteLoginCookie(activeSite, cookieInput.trim())
                            refreshProfileFromHome()
                        }
                        showCookieDialog = false
                    },
                )
            },
            dismissButton = {
                LiquidGlassDialogButton(
                    text = stringResource(R.string.action_cancel),
                    onClick = { showCookieDialog = false },
                )
            },
        )
    }

    // 下载删除二次确认液态玻璃弹窗（支持单条/批量删除，并提供“同时删除本地文件”勾选项）
    if (pendingDeleteDownloads.isNotEmpty()) {
        val targets = pendingDeleteDownloads
        val singleItem = targets.singleOrNull()
        LiquidGlassDialog(
            onDismissRequest = { pendingDeleteDownloads = emptyList() },
            title = {
                Text(
                    text = stringResource(R.string.downloads_delete_confirm_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = cs.onSurface,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = if (singleItem != null) {
                            stringResource(R.string.downloads_delete_single_msg, singleItem.title)
                        } else {
                            stringResource(R.string.downloads_delete_batch_msg, targets.size)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = cs.onSurfaceVariant,
                    )

                    val optShape = RoundedCornerShape(16.dp)
                    LiquidGlassSurface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .jellyClickable(isGlassExpand = false, clipShape = optShape) {
                                deleteLocalFilesChecked = !deleteLocalFilesChecked
                            },
                        shape = optShape,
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
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(if (deleteLocalFilesChecked) cs.error else Color.Transparent)
                                    .border(
                                        width = 1.6.dp,
                                        color = if (deleteLocalFilesChecked) cs.error else cs.outline.copy(alpha = 0.7f),
                                        shape = CircleShape,
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (deleteLocalFilesChecked) {
                                    Icon(
                                        imageVector = GlassIcons.Check,
                                        contentDescription = null,
                                        tint = cs.onError,
                                        modifier = Modifier.size(14.dp),
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.downloads_delete_local_files),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (deleteLocalFilesChecked) cs.error else cs.onSurface,
                                )
                                Text(
                                    text = stringResource(
                                        if (deleteLocalFilesChecked) {
                                            R.string.downloads_delete_local_files_on
                                        } else {
                                            R.string.downloads_delete_local_files_off
                                        },
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = cs.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            },
            dismissButton = {
                LiquidGlassDialogButton(
                    text = stringResource(R.string.action_cancel),
                    onClick = { pendingDeleteDownloads = emptyList() },
                )
            },
            confirmButton = {
                LiquidGlassDialogButton(
                    text = stringResource(R.string.action_delete),
                    destructive = true,
                    onClick = {
                        val removeIds = targets.map { it.id }.toSet()
                        downloader.deleteRecords(targets, deleteLocalFile = deleteLocalFilesChecked)
                        selectedDownloadIds = selectedDownloadIds - removeIds
                        pendingDeleteDownloads = emptyList()
                        Toast.makeText(
                            context,
                            context.getString(R.string.downloads_deleted_toast, targets.size),
                            Toast.LENGTH_SHORT,
                        ).show()
                    },
                )
            },
        )
    }

    // 下载文件分享 / 第三方播放器或图库打开液态玻璃弹窗
    pendingShareDownload?.let { rec ->
        LiquidGlassDialog(
            onDismissRequest = { pendingShareDownload = null },
            title = {
                Text(
                    text = stringResource(R.string.downloads_share_dialog_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = cs.onSurface,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = rec.fileName,
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    LiquidGlassChip(
                        text = stringResource(R.string.downloads_open_builtin),
                        selected = true,
                        leadingIcon = GlassIcons.Play,
                        backdrop = null,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            pendingShareDownload = null
                            onPlayLocalDownload(rec)
                        },
                    )
                    LiquidGlassChip(
                        text = stringResource(R.string.downloads_open_third_party),
                        selected = false,
                        leadingIcon = GlassIcons.Globe,
                        backdrop = null,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            pendingShareDownload = null
                            onOpenExternalDownload(rec)
                        },
                    )
                    LiquidGlassChip(
                        text = stringResource(R.string.downloads_share_file),
                        selected = false,
                        leadingIcon = GlassIcons.Share,
                        backdrop = null,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            pendingShareDownload = null
                            onShareDownload(rec)
                        },
                    )
                }
            },
            confirmButton = {
                LiquidGlassDialogButton(
                    text = stringResource(R.string.action_close),
                    onClick = { pendingShareDownload = null },
                )
            },
        )
    }
}

@Composable
private fun SignInPromptBox(
    siteName: String,
    onSignIn: () -> Unit,
    onImportCookie: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp),
        contentAlignment = Alignment.Center,
    ) {
        LiquidGlassSurface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(26.dp),
            backdrop = null,
            elevated = false,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 26.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    imageVector = GlassIcons.Account,
                    contentDescription = null,
                    tint = cs.primary,
                    modifier = Modifier.size(44.dp),
                )
                Text(
                    text = "$siteName · ${stringResource(R.string.account_not_logged_in)}",
                    style = MaterialTheme.typography.titleLarge,
                    color = cs.onSurface,
                )
                Text(
                    text = stringResource(R.string.account_sign_in_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    LiquidGlassChip(
                        text = stringResource(R.string.account_sign_in),
                        selected = true,
                        backdrop = null,
                        onClick = onSignIn,
                        modifier = Modifier.weight(1f),
                    )
                    LiquidGlassChip(
                        text = stringResource(R.string.account_cookie_login),
                        selected = false,
                        backdrop = null,
                        onClick = onImportCookie,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyHintBox(text: String) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
