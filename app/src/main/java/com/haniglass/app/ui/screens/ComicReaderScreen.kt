package com.haniglass.app.ui.screens

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.core.net.toUri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroidSize
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Dimension
import coil.size.Size
import com.haniglass.app.R
import com.haniglass.app.data.AppPrefs
import com.haniglass.app.data.ComicExportFormat
import com.haniglass.app.data.DownloadStatus
import com.haniglass.app.data.HanimeMirrors
import com.haniglass.app.data.HanimeNetwork
import com.haniglass.app.data.VideoDetail
import com.haniglass.app.data.VideoDownloader
import com.haniglass.app.data.VideoItem
import com.haniglass.app.ui.components.GlassErrorPanel
import com.haniglass.app.ui.components.GlassLoadingBox
import com.haniglass.app.ui.components.GlassVideoCard
import com.haniglass.app.ui.glass.CoverAsyncImage
import com.haniglass.app.ui.glass.CoverBlurOverlay
import com.haniglass.app.ui.glass.GlassIcons
import com.haniglass.app.ui.glass.LiquidGlassCapsule
import com.haniglass.app.ui.glass.LiquidGlassChip
import com.haniglass.app.ui.glass.LiquidGlassDialog
import com.haniglass.app.ui.glass.LiquidGlassDialogButton
import com.haniglass.app.ui.glass.LiquidGlassIconButton
import com.haniglass.app.ui.glass.LiquidGlassSectionHeader
import com.haniglass.app.ui.glass.LiquidGlassSurface
import com.haniglass.app.ui.glass.LocalBlurCovers
import com.haniglass.app.ui.glass.MonetGlassCanvas
import com.haniglass.app.ui.glass.coverBlurEffect
import com.haniglass.app.ui.glass.jellyClickable
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class OverviewLayoutMode { WEBTOON, GRID }

private enum class ReaderOrientationMode {
    LTR_PAGED,
    RTL_MANGA,
    VERTICAL_WEBTOON,
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ComicReaderScreen(
    itemCode: String,
    network: HanimeNetwork,
    prefs: AppPrefs,
    downloader: VideoDownloader,
    onBack: () -> Unit,
    onOpenItem: (String) -> Unit,
    onSearchTag: (String) -> Unit,
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val scope = rememberCoroutineScope()
    val cs = MaterialTheme.colorScheme

    val activeSite by prefs.activeSite.collectAsState()
    val favorites by prefs.favorites.collectAsState()
    val storageSettings by prefs.storageSettings.collectAsState()
    val downloads by downloader.downloads.collectAsState()

    var detail by remember(itemCode) { mutableStateOf<VideoDetail?>(null) }
    var isLoading by remember(itemCode) { mutableStateOf(true) }
    var errorMsg by remember(itemCode) { mutableStateOf<String?>(null) }

    var overviewMode by remember(itemCode) { mutableStateOf(OverviewLayoutMode.WEBTOON) }
    var readerOpen by remember(itemCode) { mutableStateOf(false) }
    var readerStartPage by remember(itemCode) { mutableIntStateOf(0) }
    var readerMode by remember { mutableStateOf(ReaderOrientationMode.LTR_PAGED) }
    var showExportDialog by remember { mutableStateOf(false) }
    var showShareDialog by remember { mutableStateOf(false) }
    var activeDownloadPageIdx by remember { mutableIntStateOf(0) }

    fun loadGallery() {
        scope.launch {
            isLoading = true
            errorMsg = null
            network.fetchVideoDetail(itemCode)
                .onSuccess { d ->
                    detail = d
                    isLoading = false
                    if (d.galleryImages.isNotEmpty()) {
                        prefs.recordHistory(
                            videoCode = d.videoCode,
                            title = d.title,
                            coverUrl = d.coverUrl,
                            artist = activeSite.displayName,
                            positionMs = 1000L,
                            durationMs = d.galleryImages.size * 1000L,
                        )
                    }
                }
                .onFailure { err ->
                    errorMsg = err.message ?: context.getString(R.string.error_network_default)
                    isLoading = false
                }
        }
    }

    LaunchedEffect(itemCode) {
        loadGallery()
    }

    fun copyTitle(title: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("comic_title", title))
        Toast.makeText(context, context.getString(R.string.toast_title_copied), Toast.LENGTH_SHORT).show()
    }

    fun triggerSingleImageDownload(pageIdx: Int) {
        val d = detail ?: return
        val url = d.galleryImages.getOrNull(pageIdx) ?: return
        Toast.makeText(
            context,
            context.getString(R.string.comic_downloading_single, pageIdx + 1),
            Toast.LENGTH_SHORT,
        ).show()
        downloader.downloadSingleImage(
            itemCode = d.videoCode,
            title = d.title,
            imageUrl = url,
            pageIndex = pageIdx,
            refererUrl = d.webPageUrl ?: activeSite.defaultBaseUrl,
        ) { res ->
            res.onSuccess { fileName ->
                Toast.makeText(
                    context,
                    context.getString(R.string.comic_saved_single, fileName),
                    Toast.LENGTH_SHORT,
                ).show()
            }.onFailure { err ->
                Toast.makeText(
                    context,
                    context.getString(R.string.download_status_failed, err.message.orEmpty()),
                    Toast.LENGTH_LONG,
                ).show()
            }
        }
    }

    fun triggerBatchExport(format: ComicExportFormat) {
        val d = detail ?: return
        if (d.galleryImages.isEmpty()) return
        showExportDialog = false
        Toast.makeText(
            context,
            context.getString(R.string.comic_export_started, format.badge, d.galleryImages.size),
            Toast.LENGTH_SHORT,
        ).show()
        downloader.downloadComicBatch(
            itemCode = d.videoCode,
            title = d.title,
            coverUrl = d.coverUrl,
            imageUrls = d.galleryImages,
            format = format,
            refererUrl = d.webPageUrl ?: activeSite.defaultBaseUrl,
        ) { res ->
            res.onSuccess { fileName ->
                Toast.makeText(
                    context,
                    context.getString(R.string.comic_export_done, fileName),
                    Toast.LENGTH_LONG,
                ).show()
            }.onFailure { err ->
                Toast.makeText(
                    context,
                    context.getString(R.string.download_status_failed, err.message.orEmpty()),
                    Toast.LENGTH_LONG,
                ).show()
            }
        }
    }

    // 退出阅读器时确保恢复状态栏与导航栏
    DisposableEffect(Unit) {
        onDispose {
            activity?.let { act ->
                WindowCompat.getInsetsController(act.window, act.window.decorView)
                    .show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    BackHandler {
        when {
            showShareDialog -> showShareDialog = false
            showExportDialog -> showExportDialog = false
            readerOpen -> readerOpen = false
            else -> onBack()
        }
    }

    val activeBatchJob = remember(downloads, itemCode) {
        downloads.firstOrNull {
            it.videoCode == itemCode && it.status == DownloadStatus.RUNNING
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        MonetGlassCanvas(modifier = Modifier.fillMaxSize())

        when {
            isLoading -> {
                GlassLoadingBox(text = stringResource(R.string.comic_loading, activeSite.displayName))
            }

            errorMsg != null -> {
                GlassErrorPanel(
                    message = errorMsg!!,
                    onRetry = { loadGallery() },
                )
            }

            detail != null -> {
                val d = detail!!
                val images = d.galleryImages
                val referer = d.webPageUrl ?: activeSite.defaultBaseUrl
                val isFav = favorites.any { it.videoCode == d.videoCode }

                if (images.isEmpty()) {
                    GlassErrorPanel(
                        message = stringResource(R.string.comic_empty_images),
                        onRetry = { loadGallery() },
                    )
                } else if (overviewMode == OverviewLayoutMode.GRID) {
                    // 3 列高清缩略图网格视图：快速预览整本，点击任意页直达漫画阅读器
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 114.dp, bottom = 36.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        item(
                            key = "grid_header",
                            span = { androidx.compose.foundation.lazy.grid.GridItemSpan(3) },
                        ) {
                            ComicOverviewHeaderCard(
                                detail = d,
                                isFav = isFav,
                                overviewMode = overviewMode,
                                rtlMangaEnabled = readerMode == ReaderOrientationMode.RTL_MANGA,
                                activeBatchJob = activeBatchJob,
                                onCopyTitle = { copyTitle(d.title) },
                                onToggleFav = {
                                    prefs.toggleFavorite(
                                        VideoItem(
                                            videoCode = d.videoCode,
                                            title = d.title,
                                            coverUrl = d.coverUrl,
                                            duration = "${images.size}P",
                                            artist = activeSite.displayName,
                                        ),
                                    )
                                },
                                onStartReading = {
                                    readerStartPage = 0
                                    readerOpen = true
                                },
                                onToggleRtlManga = {
                                    readerMode = if (readerMode == ReaderOrientationMode.RTL_MANGA) {
                                        ReaderOrientationMode.LTR_PAGED
                                    } else {
                                        ReaderOrientationMode.RTL_MANGA
                                    }
                                },
                                onSwitchOverview = { overviewMode = it },
                                onOpenExport = {
                                    activeDownloadPageIdx = 0
                                    showExportDialog = true
                                },
                                onSearchTag = onSearchTag,
                            )
                        }

                        items(images.size, key = { "thumb_$it" }) { idx ->
                            val imgUrl = images[idx]
                            val thumbReq = remember(imgUrl, referer) {
                                ImageRequest.Builder(context)
                                    .data(imgUrl)
                                    .addHeader("Referer", referer)
                                    .addHeader("User-Agent", network.browserUserAgent)
                                    .size(480, 680)
                                    .crossfade(true)
                                    .build()
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(0.72f)
                                    .jellyClickable(
                                        isGlassExpand = false,
                                        clipShape = RoundedCornerShape(14.dp),
                                    ) {
                                        readerStartPage = idx
                                        readerOpen = true
                                    }
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(cs.surfaceVariant.copy(alpha = 0.55f)),
                            ) {
                                val blurCovers = LocalBlurCovers.current
                                CoverAsyncImage(
                                    model = thumbReq,
                                    contentDescription = "${d.title} #${idx + 1}",
                                    contentScale = ContentScale.Crop,
                                    maxDecodeWidth = 320,
                                    maxDecodeHeight = 450,
                                    blurEnabled = blurCovers,
                                    modifier = Modifier.fillMaxSize(),
                                )
                                CoverBlurOverlay(enabled = blurCovers)
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(6.dp)
                                        .clip(CircleShape)
                                        .background(Color(0x99000000))
                                        .padding(horizontal = 7.dp, vertical = 2.dp),
                                ) {
                                    Text(
                                        text = "${idx + 1}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(5.dp)
                                        .size(30.dp)
                                        .jellyClickable(isGlassExpand = true, clipShape = CircleShape) {
                                            triggerSingleImageDownload(idx)
                                        }
                                        .clip(CircleShape)
                                        .background(Color(0x8A000000)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = GlassIcons.Download,
                                        contentDescription = stringResource(R.string.comic_save_single_image),
                                        tint = Color.White,
                                        modifier = Modifier.size(15.dp),
                                    )
                                }
                            }
                        }
                    }
                } else {
                    // 条漫滚动浏览视图：修复原图比例加载，点击任意图片可进入全屏可缩放漫画阅读器
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = 114.dp, bottom = 42.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        item(key = "webtoon_header") {
                            Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                                ComicOverviewHeaderCard(
                                    detail = d,
                                    isFav = isFav,
                                    overviewMode = overviewMode,
                                    rtlMangaEnabled = readerMode == ReaderOrientationMode.RTL_MANGA,
                                    activeBatchJob = activeBatchJob,
                                    onCopyTitle = { copyTitle(d.title) },
                                    onToggleFav = {
                                        prefs.toggleFavorite(
                                            VideoItem(
                                                videoCode = d.videoCode,
                                                title = d.title,
                                                coverUrl = d.coverUrl,
                                                duration = "${images.size}P",
                                                artist = activeSite.displayName,
                                            ),
                                        )
                                    },
                                    onStartReading = {
                                        readerStartPage = 0
                                        readerOpen = true
                                    },
                                    onToggleRtlManga = {
                                        readerMode = if (readerMode == ReaderOrientationMode.RTL_MANGA) {
                                            ReaderOrientationMode.LTR_PAGED
                                        } else {
                                            ReaderOrientationMode.RTL_MANGA
                                        }
                                    },
                                    onSwitchOverview = { overviewMode = it },
                                    onOpenExport = {
                                        activeDownloadPageIdx = 0
                                        showExportDialog = true
                                    },
                                    onSearchTag = onSearchTag,
                                )
                            }
                        }

                        items(images.size, key = { "page_$it" }) { idx ->
                            ComicPageCard(
                                imageUrl = images[idx],
                                refererUrl = referer,
                                userAgent = network.browserUserAgent,
                                pageIndex = idx,
                                totalPages = images.size,
                                title = d.title,
                                onOpenReader = {
                                    readerStartPage = idx
                                    readerOpen = true
                                },
                                onDownloadSingle = { triggerSingleImageDownload(idx) },
                            )
                        }

                        if (d.relatedVideos.isNotEmpty()) {
                            item(key = "related_header") {
                                Spacer(Modifier.height(10.dp))
                                LiquidGlassSectionHeader(title = stringResource(R.string.video_related))
                            }
                            item(key = "related_grid") {
                                Column(
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    d.relatedVideos.chunked(2).forEach { pair ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            pair.forEach { rel ->
                                                GlassVideoCard(
                                                    item = rel,
                                                    onClick = { onOpenItem(rel.videoCode) },
                                                    modifier = Modifier.weight(1f),
                                                )
                                            }
                                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 顶部独立分离式液态玻璃导航栏（仅在未打开全屏漫画阅读器时显示）
        if (!readerOpen) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                LiquidGlassIconButton(
                    icon = GlassIcons.Back,
                    contentDescription = stringResource(R.string.action_back),
                    onClick = onBack,
                    backdrop = null,
                    size = 48.dp,
                )
                LiquidGlassCapsule(
                    modifier = Modifier.weight(1f),
                    backdrop = null,
                    elevated = true,
                    onClick = {
                        detail?.let { copyTitle(it.title) }
                    },
                ) {
                    val badgeCount = detail?.galleryImages?.size ?: 0
                    val barLabel = if (badgeCount > 0) {
                        "${activeSite.displayName} · ${badgeCount}P"
                    } else {
                        activeSite.displayName
                    }
                    Text(
                        text = barLabel,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = cs.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    )
                }
                if (detail != null && detail!!.galleryImages.isNotEmpty()) {
                    LiquidGlassIconButton(
                        icon = if (overviewMode == OverviewLayoutMode.GRID) GlassIcons.VerticalScroll else GlassIcons.Grid,
                        contentDescription = stringResource(R.string.comic_switch_view),
                        onClick = {
                            overviewMode = if (overviewMode == OverviewLayoutMode.GRID) {
                                OverviewLayoutMode.WEBTOON
                            } else {
                                OverviewLayoutMode.GRID
                            }
                        },
                        backdrop = null,
                        size = 48.dp,
                    )
                    LiquidGlassIconButton(
                        icon = GlassIcons.Share,
                        contentDescription = stringResource(R.string.player_quick_share),
                        onClick = { showShareDialog = true },
                        backdrop = null,
                        size = 48.dp,
                    )
                    LiquidGlassIconButton(
                        icon = GlassIcons.Download,
                        contentDescription = stringResource(R.string.comic_download_whole),
                        onClick = {
                            activeDownloadPageIdx = 0
                            showExportDialog = true
                        },
                        backdrop = null,
                        size = 48.dp,
                        highlighted = activeBatchJob != null,
                    )
                }
            }
        }

        // 全屏沉浸式漫画阅读器（支持双指缩放、双击放大、条漫 / 左翻 / 日漫右翻、进度条跳页、单图保存与整本导出）
        val loadedDetail = detail
        if (readerOpen && loadedDetail != null && loadedDetail.galleryImages.isNotEmpty()) {
            FullScreenMangaReaderOverlay(
                detail = loadedDetail,
                refererUrl = loadedDetail.webPageUrl ?: activeSite.defaultBaseUrl,
                userAgent = network.browserUserAgent,
                initialPage = readerStartPage,
                mode = readerMode,
                onChangeMode = { readerMode = it },
                onPageChanged = { pageIdx ->
                    activeDownloadPageIdx = pageIdx
                    prefs.recordHistory(
                        videoCode = loadedDetail.videoCode,
                        title = loadedDetail.title,
                        coverUrl = loadedDetail.coverUrl,
                        artist = activeSite.displayName,
                        positionMs = (pageIdx + 1) * 1000L,
                        durationMs = loadedDetail.galleryImages.size * 1000L,
                    )
                },
                onDownloadCurrentImage = { pageIdx ->
                    triggerSingleImageDownload(pageIdx)
                },
                onOpenExportDialog = { pageIdx ->
                    activeDownloadPageIdx = pageIdx
                    showExportDialog = true
                },
                onClose = { readerOpen = false },
            )
        }
    }

    // 漫画/图集分享与图片直链弹窗（官方原页链接 + 单图/全部图片直链，支持外置下载器下载）
    if (showShareDialog && detail != null) {
        val d = detail!!
        val officialUrl = d.webPageUrl.ifBlank { network.currentBaseUrl() }
        val pIdx = activeDownloadPageIdx.coerceIn(0, (d.galleryImages.size - 1).coerceAtLeast(0))
        val directImageUrl = d.galleryImages.getOrNull(pIdx).orEmpty().ifBlank { d.coverUrl }
        val allImageUrlsText = d.galleryImages.joinToString("\n")
        LiquidGlassDialog(
            onDismissRequest = { showShareDialog = false },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = GlassIcons.Share,
                        contentDescription = null,
                        tint = cs.primary,
                        modifier = Modifier.size(22.dp),
                    )
                    Text(
                        text = stringResource(R.string.player_share_title),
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
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = stringResource(R.string.player_share_official_label),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = cs.onSurface,
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(cs.surfaceVariant.copy(alpha = 0.55f))
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                        ) {
                            Text(
                                text = officialUrl,
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            LiquidGlassChip(
                                text = stringResource(R.string.player_share_copy_official),
                                selected = false,
                                backdrop = null,
                                compact = true,
                                leadingIcon = GlassIcons.Copy,
                                onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("official_url", officialUrl))
                                    Toast.makeText(
                                        context,
                                        context.getString(R.string.player_share_official_copied),
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                },
                            )
                            LiquidGlassChip(
                                text = stringResource(R.string.player_share_system),
                                selected = false,
                                backdrop = null,
                                compact = true,
                                leadingIcon = GlassIcons.Share,
                                onClick = {
                                    runCatching {
                                        val intent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_SUBJECT, d.title)
                                            putExtra(Intent.EXTRA_TEXT, "${d.title}\n$officialUrl")
                                        }
                                        context.startActivity(Intent.createChooser(intent, d.title))
                                    }
                                },
                            )
                        }
                    }

                    HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.45f))

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = stringResource(R.string.comic_share_direct_image_label, pIdx + 1),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = cs.onSurface,
                        )
                        if (directImageUrl.isNotBlank()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(cs.surfaceVariant.copy(alpha = 0.55f))
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                            ) {
                                Text(
                                    text = directImageUrl,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = cs.primary,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Text(
                                text = stringResource(R.string.player_share_direct_hint),
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.onSurfaceVariant,
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                LiquidGlassChip(
                                    text = stringResource(R.string.player_share_copy_direct),
                                    selected = true,
                                    backdrop = null,
                                    compact = true,
                                    leadingIcon = GlassIcons.Copy,
                                    onClick = {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cm.setPrimaryClip(ClipData.newPlainText("direct_image_url", directImageUrl))
                                        Toast.makeText(
                                            context,
                                            context.getString(R.string.toast_direct_url_copied),
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                    },
                                )
                                if (d.galleryImages.size > 1) {
                                    LiquidGlassChip(
                                        text = stringResource(R.string.comic_share_copy_all_urls, d.galleryImages.size),
                                        selected = false,
                                        backdrop = null,
                                        compact = true,
                                        leadingIcon = GlassIcons.Copy,
                                        onClick = {
                                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                            cm.setPrimaryClip(ClipData.newPlainText("all_image_urls", allImageUrlsText))
                                            Toast.makeText(
                                                context,
                                                context.getString(R.string.comic_share_all_urls_copied, d.galleryImages.size),
                                                Toast.LENGTH_SHORT,
                                            ).show()
                                        },
                                    )
                                }
                                LiquidGlassChip(
                                    text = stringResource(R.string.player_share_ext_downloader),
                                    selected = false,
                                    backdrop = null,
                                    compact = true,
                                    leadingIcon = GlassIcons.Download,
                                    onClick = {
                                        runCatching {
                                            val intent = Intent(Intent.ACTION_VIEW).apply {
                                                setDataAndType(directImageUrl.toUri(), "image/*")
                                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            }
                                            context.startActivity(
                                                Intent.createChooser(
                                                    intent,
                                                    context.getString(R.string.player_share_ext_dl_chooser, d.title),
                                                ),
                                            )
                                        }.onFailure {
                                            runCatching {
                                                context.startActivity(Intent(Intent.ACTION_VIEW, directImageUrl.toUri()))
                                            }
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                LiquidGlassDialogButton(
                    text = stringResource(R.string.action_close),
                    primary = true,
                    onClick = { showShareDialog = false },
                )
            },
        )
    }

    // 整本下载 / 导出格式选择液态玻璃弹窗（PDF / ZIP / 单图）
    if (showExportDialog && detail != null) {
        val d = detail!!
        val total = d.galleryImages.size
        LiquidGlassDialog(
            onDismissRequest = { showExportDialog = false },
            title = {
                Text(
                    text = stringResource(R.string.comic_export_dialog_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = cs.onSurface,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.comic_export_dialog_summary, d.title, total),
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = stringResource(
                            R.string.download_save_to,
                            storageSettings.downloadDirLabel.ifBlank { stringResource(R.string.download_default_dir) },
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.primary,
                    )

                    // 1. 导出 PDF
                    ExportOptionCard(
                        icon = GlassIcons.BookOpen,
                        title = stringResource(R.string.comic_export_pdf_title),
                        subtitle = stringResource(R.string.comic_export_pdf_desc),
                        badge = "PDF",
                        onClick = { triggerBatchExport(ComicExportFormat.PDF) },
                    )

                    // 2. 导出 ZIP 压缩包
                    ExportOptionCard(
                        icon = GlassIcons.Folder,
                        title = stringResource(R.string.comic_export_zip_title),
                        subtitle = stringResource(R.string.comic_export_zip_desc),
                        badge = "ZIP",
                        onClick = { triggerBatchExport(ComicExportFormat.ZIP) },
                    )

                    // 3. 保存当前单图
                    if (total > 0) {
                        val pIdx = activeDownloadPageIdx.coerceIn(0, total - 1)
                        ExportOptionCard(
                            icon = GlassIcons.Image,
                            title = stringResource(R.string.comic_save_single_page_fmt, pIdx + 1),
                            subtitle = stringResource(R.string.comic_save_single_desc),
                            badge = "IMG",
                            onClick = {
                                showExportDialog = false
                                triggerSingleImageDownload(pIdx)
                            },
                        )
                    }
                }
            },
            confirmButton = {
                LiquidGlassDialogButton(
                    text = stringResource(R.string.action_close),
                    onClick = { showExportDialog = false },
                )
            },
        )
    }
}

@Composable
private fun ExportOptionCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    badge: String,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(18.dp)
    LiquidGlassSurface(
        modifier = Modifier
            .fillMaxWidth()
            .jellyClickable(isGlassExpand = true, clipShape = shape, onClick = onClick),
        shape = shape,
        backdrop = null,
        elevated = false,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(cs.primary.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = cs.primary,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onSurface,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurfaceVariant,
                )
            }
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(cs.primary.copy(alpha = 0.16f))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = cs.primary,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ComicOverviewHeaderCard(
    detail: VideoDetail,
    isFav: Boolean,
    overviewMode: OverviewLayoutMode,
    rtlMangaEnabled: Boolean,
    activeBatchJob: com.haniglass.app.data.DownloadRecord?,
    onCopyTitle: () -> Unit,
    onToggleFav: () -> Unit,
    onStartReading: () -> Unit,
    onToggleRtlManga: () -> Unit,
    onSwitchOverview: (OverviewLayoutMode) -> Unit,
    onOpenExport: () -> Unit,
    onSearchTag: (String) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    LiquidGlassSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        backdrop = null,
        elevated = false,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(11.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = detail.title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = cs.onSurface,
                    modifier = Modifier
                        .weight(1f)
                        .jellyClickable(isGlassExpand = false, clipShape = RoundedCornerShape(10.dp)) { onCopyTitle() },
                )
                Spacer(Modifier.width(10.dp))
                LiquidGlassIconButton(
                    icon = if (isFav) GlassIcons.HeartFilled else GlassIcons.Heart,
                    contentDescription = stringResource(R.string.video_favorite),
                    highlighted = isFav,
                    backdrop = null,
                    size = 44.dp,
                    onClick = onToggleFav,
                )
            }

            Text(
                text = stringResource(R.string.comic_page_count_hint, detail.galleryImages.size),
                style = MaterialTheme.typography.labelMedium,
                color = cs.primary,
            )

            // 正在打包下载的实时进度条
            if (activeBatchJob != null) {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(
                        text = "${activeBatchJob.quality} (${activeBatchJob.progress}%)",
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.primary,
                        fontWeight = FontWeight.SemiBold,
                    )
                    LinearProgressIndicator(
                        progress = { activeBatchJob.progress / 100f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(CircleShape),
                    )
                }
            }

            // 核心快捷操作：进入全屏漫画阅读器 + 整本 PDF/ZIP 导出
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                LiquidGlassChip(
                    text = stringResource(R.string.comic_open_reader),
                    selected = true,
                    leadingIcon = GlassIcons.BookOpen,
                    backdrop = null,
                    modifier = Modifier.weight(1f),
                    onClick = onStartReading,
                )
                LiquidGlassChip(
                    text = stringResource(R.string.comic_download_pdf_zip),
                    selected = false,
                    leadingIcon = GlassIcons.Download,
                    backdrop = null,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenExport,
                )
            }

            // 浏览模式切换：条漫 / 缩略图网格 / 日漫右翻开关（点一次开启右翻，再点关闭切回左翻）
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LiquidGlassChip(
                    text = stringResource(R.string.comic_mode_webtoon),
                    selected = overviewMode == OverviewLayoutMode.WEBTOON,
                    leadingIcon = GlassIcons.VerticalScroll,
                    backdrop = null,
                    onClick = { onSwitchOverview(OverviewLayoutMode.WEBTOON) },
                )
                LiquidGlassChip(
                    text = stringResource(R.string.comic_mode_grid),
                    selected = overviewMode == OverviewLayoutMode.GRID,
                    leadingIcon = GlassIcons.Grid,
                    backdrop = null,
                    onClick = { onSwitchOverview(OverviewLayoutMode.GRID) },
                )
                LiquidGlassChip(
                    text = stringResource(
                        if (rtlMangaEnabled) R.string.comic_mode_rtl_on else R.string.comic_mode_rtl_off,
                    ),
                    selected = rtlMangaEnabled,
                    leadingIcon = GlassIcons.BookOpen,
                    backdrop = null,
                    onClick = onToggleRtlManga,
                )
            }

            if (detail.tags.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    detail.tags.forEach { tag ->
                        LiquidGlassChip(
                            text = "# $tag",
                            selected = false,
                            backdrop = null,
                            onClick = { onSearchTag(tag) },
                        )
                    }
                }
            }
        }
    }
}

/**
 * 修复后的高清条漫单页卡片：
 * - 指定 `Size(1440, Dimension.Undefined)` 避免 LazyColumn 无界高度下 Coil 塌陷为 36dp 灰条；
 * - 加载中保留 0.72 纵横比 + 进度指示器，加载完成后按原图真实比例精准展开，失败支持单页点击重试；
 * - 点击图片打开全屏可缩放漫画阅读器，右下角支持单图一键保存。
 */
@Composable
private fun ComicPageCard(
    imageUrl: String,
    refererUrl: String,
    userAgent: String,
    pageIndex: Int,
    totalPages: Int,
    title: String,
    onOpenReader: () -> Unit,
    onDownloadSingle: () -> Unit,
) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    var retryNonce by remember(imageUrl) { mutableIntStateOf(0) }
    var naturalRatio by remember(imageUrl) { mutableFloatStateOf(0.72f) }
    var isLoaded by remember(imageUrl) { mutableStateOf(false) }
    var hasError by remember(imageUrl) { mutableStateOf(false) }

    val imageRequest = remember(imageUrl, refererUrl, userAgent, retryNonce) {
        ImageRequest.Builder(context)
            .data(imageUrl)
            .addHeader("Referer", refererUrl)
            .addHeader("User-Agent", userAgent)
            .size(Size(1440, Dimension.Undefined))
            .crossfade(true)
            .setParameter("retry", retryNonce, memoryCacheKey = null)
            .build()
    }

    val cardShape = RoundedCornerShape(16.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp)
            .aspectRatio(naturalRatio)
            .jellyClickable(isGlassExpand = false, clipShape = cardShape) {
                if (hasError) {
                    hasError = false
                    retryNonce++
                } else {
                    onOpenReader()
                }
            }
            .clip(cardShape)
            .background(cs.surfaceVariant.copy(alpha = 0.55f)),
        contentAlignment = Alignment.Center,
    ) {
        AsyncImage(
            model = imageRequest,
            contentDescription = "$title #${pageIndex + 1}",
            contentScale = ContentScale.FillBounds,
            onSuccess = { state ->
                val d = state.result.drawable
                val w = d.intrinsicWidth
                val h = d.intrinsicHeight
                if (w > 0 && h > 0) {
                    naturalRatio = (w.toFloat() / h.toFloat()).coerceIn(0.28f, 3.2f)
                }
                isLoaded = true
                hasError = false
            },
            onError = {
                isLoaded = false
                hasError = true
            },
            modifier = Modifier.fillMaxSize(),
        )

        if (!isLoaded && !hasError) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CircularProgressIndicator(
                    color = cs.primary,
                    strokeWidth = 2.4.dp,
                    modifier = Modifier.size(28.dp),
                )
                Text(
                    text = "${pageIndex + 1} / $totalPages",
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurfaceVariant,
                )
            }
        }

        if (hasError) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(16.dp),
            ) {
                Icon(
                    imageVector = GlassIcons.Refresh,
                    contentDescription = null,
                    tint = cs.primary,
                    modifier = Modifier.size(28.dp),
                )
                Text(
                    text = stringResource(R.string.comic_image_retry, pageIndex + 1),
                    style = MaterialTheme.typography.labelMedium,
                    color = cs.onSurfaceVariant,
                )
            }
        }

        // 右上角页码胶囊
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(10.dp)
                .clip(CircleShape)
                .background(Color(0x94000000))
                .border(0.6.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                .padding(horizontal = 10.dp, vertical = 4.dp),
        ) {
            Text(
                text = "${pageIndex + 1} / $totalPages",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
            )
        }

        // 右下角单图快捷保存按钮（果冻形变作用于整个描边+背景，确保边框紧贴按钮回弹）
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(10.dp)
                .size(38.dp)
                .jellyClickable(isGlassExpand = true, clipShape = CircleShape) {
                    onDownloadSingle()
                }
                .clip(CircleShape)
                .background(Color(0x8A000000))
                .border(0.7.dp, Color.White.copy(alpha = 0.28f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = GlassIcons.Download,
                contentDescription = stringResource(R.string.comic_save_single_image),
                tint = Color.White,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

/**
 * 全屏沉浸式液态玻璃漫画阅读器：
 * - 支持 左→右翻页、右→左日漫翻页、条漫无接缝滚动；
 * - 支持双指捏合缩放（1x–4x）、双击放大/复原、左右边缘轻点翻页、轻点中央呼出透明玻璃 HUD；
 * - HUD 支持实时滑块跳页、单张原图保存、整本 PDF/ZIP 导出。
 */
@Composable
private fun FullScreenMangaReaderOverlay(
    detail: VideoDetail,
    refererUrl: String,
    userAgent: String,
    initialPage: Int,
    mode: ReaderOrientationMode,
    onChangeMode: (ReaderOrientationMode) -> Unit,
    onPageChanged: (Int) -> Unit,
    onDownloadCurrentImage: (Int) -> Unit,
    onOpenExportDialog: (Int) -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val scope = rememberCoroutineScope()
    val images = detail.galleryImages
    val total = images.size
    val safeInitial = initialPage.coerceIn(0, (total - 1).coerceAtLeast(0))

    var showHud by remember { mutableStateOf(true) }
    var currentPage by remember(detail.videoCode) { mutableIntStateOf(safeInitial) }

    val pagerState = rememberPagerState(initialPage = safeInitial, pageCount = { total })
    val webtoonListState = rememberLazyListState(initialFirstVisibleItemIndex = safeInitial)

    LaunchedEffect(showHud) {
        activity?.let { act ->
            val ctrl = WindowCompat.getInsetsController(act.window, act.window.decorView)
            ctrl.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (showHud) {
                ctrl.show(WindowInsetsCompat.Type.systemBars())
            } else {
                ctrl.hide(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    LaunchedEffect(pagerState.currentPage, mode) {
        if (mode != ReaderOrientationMode.VERTICAL_WEBTOON) {
            currentPage = pagerState.currentPage
            onPageChanged(pagerState.currentPage)
        }
    }

    LaunchedEffect(webtoonListState.firstVisibleItemIndex, mode) {
        if (mode == ReaderOrientationMode.VERTICAL_WEBTOON) {
            val p = webtoonListState.firstVisibleItemIndex.coerceIn(0, (total - 1).coerceAtLeast(0))
            currentPage = p
            onPageChanged(p)
        }
    }

    fun jumpToPage(target: Int) {
        val clamped = target.coerceIn(0, (total - 1).coerceAtLeast(0))
        currentPage = clamped
        scope.launch {
            if (mode == ReaderOrientationMode.VERTICAL_WEBTOON) {
                webtoonListState.scrollToItem(clamped)
            } else {
                pagerState.animateScrollToPage(clamped)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        if (mode == ReaderOrientationMode.VERTICAL_WEBTOON) {
            LazyColumn(
                state = webtoonListState,
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures(onTap = { showHud = !showHud })
                    },
            ) {
                items(total, key = { "fs_wt_$it" }) { idx ->
                    FullscreenWebtoonStripImage(
                        imageUrl = images[idx],
                        refererUrl = refererUrl,
                        userAgent = userAgent,
                        pageIndex = idx,
                        totalPages = total,
                    )
                }
            }
        } else {
            val isRtl = mode == ReaderOrientationMode.RTL_MANGA
            HorizontalPager(
                state = pagerState,
                reverseLayout = isRtl,
                beyondViewportPageCount = 1,
                modifier = Modifier.fillMaxSize(),
            ) { pageIdx ->
                ZoomableComicPage(
                    imageUrl = images[pageIdx],
                    refererUrl = refererUrl,
                    userAgent = userAgent,
                    pageIndex = pageIdx,
                    totalPages = total,
                    isRtl = isRtl,
                    onTapCenter = { showHud = !showHud },
                    onTapLeft = {
                        if (isRtl) {
                            if (pageIdx < total - 1) jumpToPage(pageIdx + 1)
                        } else {
                            if (pageIdx > 0) jumpToPage(pageIdx - 1)
                        }
                    },
                    onTapRight = {
                        if (isRtl) {
                            if (pageIdx > 0) jumpToPage(pageIdx - 1)
                        } else {
                            if (pageIdx < total - 1) jumpToPage(pageIdx + 1)
                        }
                    },
                )
            }
        }

        // 常驻极简页码角标（HUD 隐藏时仍清晰显示当前页数）
        if (!showHud) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(12.dp)
                    .clip(CircleShape)
                    .background(Color(0x66000000))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text(
                    text = "${currentPage + 1} / $total",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.88f),
                )
            }
        }

        // 顶部透明液态玻璃 HUD
        AnimatedVisibility(
            visible = showHud,
            enter = fadeIn() + slideInVertically { -it / 2 },
            exit = fadeOut() + slideOutVertically { -it / 2 },
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0x66000000))
                    .statusBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ReaderGlassCircleButton(
                    icon = GlassIcons.Back,
                    contentDescription = stringResource(R.string.action_back),
                    onClick = onClose,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = detail.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${currentPage + 1} / $total",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.80f),
                    )
                }
                val modeLabel = when (mode) {
                    ReaderOrientationMode.LTR_PAGED -> stringResource(R.string.comic_mode_short_ltr)
                    ReaderOrientationMode.RTL_MANGA -> stringResource(R.string.comic_mode_short_rtl)
                    ReaderOrientationMode.VERTICAL_WEBTOON -> stringResource(R.string.comic_mode_short_webtoon)
                }
                ReaderGlassPillButton(
                    text = modeLabel,
                    onClick = {
                        val next = when (mode) {
                            ReaderOrientationMode.LTR_PAGED -> ReaderOrientationMode.RTL_MANGA
                            ReaderOrientationMode.RTL_MANGA -> ReaderOrientationMode.VERTICAL_WEBTOON
                            ReaderOrientationMode.VERTICAL_WEBTOON -> ReaderOrientationMode.LTR_PAGED
                        }
                        onChangeMode(next)
                        scope.launch {
                            if (next == ReaderOrientationMode.VERTICAL_WEBTOON) {
                                webtoonListState.scrollToItem(currentPage)
                            } else {
                                pagerState.scrollToPage(currentPage)
                            }
                        }
                    },
                )
                ReaderGlassCircleButton(
                    icon = GlassIcons.Image,
                    contentDescription = stringResource(R.string.comic_save_single_image),
                    onClick = { onDownloadCurrentImage(currentPage) },
                )
                ReaderGlassCircleButton(
                    icon = GlassIcons.Download,
                    contentDescription = stringResource(R.string.comic_download_whole),
                    onClick = { onOpenExportDialog(currentPage) },
                )
            }
        }

        // 底部透明液态玻璃进度滑块 HUD
        AnimatedVisibility(
            visible = showHud,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0x66000000))
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ReaderGlassCircleButton(
                        icon = GlassIcons.Back,
                        contentDescription = stringResource(R.string.comic_prev_page),
                        size = 38.dp,
                        onClick = { if (currentPage > 0) jumpToPage(currentPage - 1) },
                    )
                    Slider(
                        value = currentPage.toFloat(),
                        onValueChange = { v -> jumpToPage(v.roundToInt()) },
                        valueRange = 0f..(total - 1).coerceAtLeast(1).toFloat(),
                        colors = SliderDefaults.colors(
                            thumbColor = Color.White,
                            activeTrackColor = Color.White,
                            inactiveTrackColor = Color.White.copy(alpha = 0.28f),
                        ),
                        modifier = Modifier.weight(1f),
                    )
                    ReaderGlassCircleButton(
                        icon = GlassIcons.ChevronRight,
                        contentDescription = stringResource(R.string.comic_next_page),
                        size = 38.dp,
                        onClick = { if (currentPage < total - 1) jumpToPage(currentPage + 1) },
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.comic_reader_gesture_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.72f),
                    )
                    Text(
                        text = "${currentPage + 1} / $total",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                }
            }
        }
    }
}

@Composable
private fun ZoomableComicPage(
    imageUrl: String,
    refererUrl: String,
    userAgent: String,
    pageIndex: Int,
    totalPages: Int,
    isRtl: Boolean = false,
    onTapCenter: () -> Unit,
    onTapLeft: () -> Unit,
    onTapRight: () -> Unit,
) {
    val context = LocalContext.current
    var scale by remember(imageUrl) { mutableFloatStateOf(1f) }
    var offset by remember(imageUrl) { mutableStateOf(Offset.Zero) }
    var isLoaded by remember(imageUrl) { mutableStateOf(false) }
    var hasError by remember(imageUrl) { mutableStateOf(false) }
    var retryNonce by remember(imageUrl) { mutableIntStateOf(0) }

    val req = remember(imageUrl, refererUrl, userAgent, retryNonce) {
        ImageRequest.Builder(context)
            .data(imageUrl)
            .addHeader("Referer", refererUrl)
            .addHeader("User-Agent", userAgent)
            .size(Size(1800, Dimension.Undefined))
            .crossfade(true)
            .setParameter("retry", retryNonce, memoryCacheKey = null)
            .build()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(imageUrl, isRtl) {
                detectTapGestures(
                    onDoubleTap = {
                        if (scale > 1.15f) {
                            scale = 1f
                            offset = Offset.Zero
                        } else {
                            scale = 2.3f
                        }
                    },
                    onTap = { tap ->
                        if (hasError) {
                            hasError = false
                            retryNonce++
                            return@detectTapGestures
                        }
                        if (scale > 1.05f) {
                            onTapCenter()
                        } else {
                            val w = size.width.toFloat().coerceAtLeast(1f)
                            when {
                                tap.x < w * 0.26f -> onTapLeft()
                                tap.x > w * 0.74f -> onTapRight()
                                else -> onTapCenter()
                            }
                        }
                    },
                )
            }
            .pointerInput(imageUrl) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val pointerCount = event.changes.count { it.pressed }
                        if (pointerCount >= 2 || scale > 1.02f) {
                            val zoomChange = event.calculateZoom()
                            val panChange = event.calculatePan()
                            val centroidSize = event.calculateCentroidSize(useCurrent = false)
                            if (pointerCount >= 2 || (scale > 1.02f && abs(panChange.x) + abs(panChange.y) > 0.5f)) {
                                val nextScale = (scale * zoomChange).coerceIn(1f, 4f)
                                val maxOffsetX = (size.width * (nextScale - 1f)) / 2f
                                val maxOffsetY = (size.height * (nextScale - 1f)) / 2f
                                val nextOffset = if (nextScale <= 1.02f) {
                                    Offset.Zero
                                } else {
                                    Offset(
                                        x = (offset.x + panChange.x).coerceIn(-maxOffsetX, maxOffsetX),
                                        y = (offset.y + panChange.y).coerceIn(-maxOffsetY, maxOffsetY),
                                    )
                                }
                                scale = nextScale
                                offset = nextOffset
                                if (pointerCount >= 2 || centroidSize > 0f || scale > 1.02f) {
                                    event.changes.forEach { change ->
                                        if (change.positionChanged()) change.consume()
                                    }
                                }
                            }
                        }
                    } while (event.changes.any { it.pressed })
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        AsyncImage(
            model = req,
            contentDescription = "Page ${pageIndex + 1}",
            contentScale = ContentScale.Fit,
            onSuccess = {
                isLoaded = true
                hasError = false
            },
            onError = {
                isLoaded = false
                hasError = true
            },
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                    translationY = offset.y
                },
        )

        if (!isLoaded && !hasError) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CircularProgressIndicator(
                    color = Color.White,
                    strokeWidth = 2.4.dp,
                    modifier = Modifier.size(32.dp),
                )
                Text(
                    text = "${pageIndex + 1} / $totalPages",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.80f),
                )
            }
        }

        if (hasError) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = GlassIcons.Refresh,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(34.dp),
                )
                Text(
                    text = stringResource(R.string.comic_image_retry, pageIndex + 1),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.85f),
                )
            }
        }
    }
}

@Composable
private fun FullscreenWebtoonStripImage(
    imageUrl: String,
    refererUrl: String,
    userAgent: String,
    pageIndex: Int,
    totalPages: Int,
) {
    val context = LocalContext.current
    var naturalRatio by remember(imageUrl) { mutableFloatStateOf(0.72f) }
    var isLoaded by remember(imageUrl) { mutableStateOf(false) }

    val req = remember(imageUrl, refererUrl, userAgent) {
        ImageRequest.Builder(context)
            .data(imageUrl)
            .addHeader("Referer", refererUrl)
            .addHeader("User-Agent", userAgent)
            .size(Size(1600, Dimension.Undefined))
            .crossfade(true)
            .build()
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(naturalRatio)
            .background(Color(0xFF0E0E10)),
        contentAlignment = Alignment.Center,
    ) {
        AsyncImage(
            model = req,
            contentDescription = "Page ${pageIndex + 1}",
            contentScale = ContentScale.FillBounds,
            onSuccess = { state ->
                val d = state.result.drawable
                if (d.intrinsicWidth > 0 && d.intrinsicHeight > 0) {
                    naturalRatio = (d.intrinsicWidth.toFloat() / d.intrinsicHeight.toFloat()).coerceIn(0.28f, 3.2f)
                }
                isLoaded = true
            },
            modifier = Modifier.fillMaxSize(),
        )
        if (!isLoaded) {
            Text(
                text = "${pageIndex + 1} / $totalPages",
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.65f),
            )
        }
    }
}

@Composable
private fun ReaderGlassCircleButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    size: androidx.compose.ui.unit.Dp = 42.dp,
) {
    Box(
        modifier = Modifier
            .size(size)
            .jellyClickable(isGlassExpand = true, clipShape = CircleShape, onClick = onClick)
            .clip(CircleShape)
            .background(Color(0x33FFFFFF))
            .border(0.8.dp, Color.White.copy(alpha = 0.34f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun ReaderGlassPillButton(
    text: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .jellyClickable(isGlassExpand = true, clipShape = CircleShape, onClick = onClick)
            .clip(CircleShape)
            .background(Color(0x33FFFFFF))
            .border(0.8.dp, Color.White.copy(alpha = 0.34f), CircleShape)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
        )
    }
}
