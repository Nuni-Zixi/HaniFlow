package com.haniglass.app.ui.screens

import android.app.Activity
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Dimension
import coil.size.Size
import com.haniglass.app.R
import com.haniglass.app.data.DownloadRecord
import com.haniglass.app.ui.components.GlassErrorPanel
import com.haniglass.app.ui.components.GlassLoadingBox
import com.haniglass.app.ui.glass.GlassIcons
import com.haniglass.app.ui.glass.jellyClickable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.Locale
import java.util.zip.ZipInputStream
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class LocalMediaKind { IMAGE, ZIP, PDF }

private fun detectLocalMediaKind(fileName: String): LocalMediaKind {
    val lower = fileName.lowercase(Locale.US)
    return when {
        lower.endsWith(".pdf") -> LocalMediaKind.PDF
        lower.endsWith(".zip") -> LocalMediaKind.ZIP
        else -> LocalMediaKind.IMAGE
    }
}

/**
 * 全内置离线媒体阅读器（无需跳转第三方即可直接打开已下载的 单图 / ZIP 漫画包 / PDF 文档）：
 * - 单图：支持双指缩放（1x–4x）、双击放大与全屏沉浸查看；
 * - ZIP：流式解压至临时缓存目录并在全屏漫画翻页器中阅读，退出自动释放缓存；
 * - PDF：基于 Android 原生 PdfRenderer 按页懒渲染高清位图，低内存零依赖离线翻阅；
 * - 顶栏内置「分享 / 第三方应用打开」按钮。
 */
@Composable
fun LocalMediaViewerScreen(
    record: DownloadRecord,
    onBack: () -> Unit,
    onOpenExternal: (DownloadRecord) -> Unit,
    onShare: (DownloadRecord) -> Unit,
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val scope = rememberCoroutineScope()
    val kind = remember(record.fileName) { detectLocalMediaKind(record.fileName) }

    var showHud by remember { mutableStateOf(true) }
    var isLoading by remember(record.id) { mutableStateOf(kind != LocalMediaKind.IMAGE) }
    var errorMsg by remember(record.id) { mutableStateOf<String?>(null) }

    // ZIP 解压后的本地图片列表
    var zipPages by remember(record.id) { mutableStateOf<List<File>>(emptyList()) }
    var zipTempDir by remember(record.id) { mutableStateOf<File?>(null) }

    // PDF 渲染器状态
    var pdfPfd by remember(record.id) { mutableStateOf<ParcelFileDescriptor?>(null) }
    var pdfRenderer by remember(record.id) { mutableStateOf<PdfRenderer?>(null) }
    var pdfPageCount by remember(record.id) { mutableIntStateOf(0) }
    val pdfMutex = remember(record.id) { Mutex() }

    LaunchedEffect(record.id, kind) {
        if (kind == LocalMediaKind.IMAGE) {
            isLoading = false
            return@LaunchedEffect
        }
        isLoading = true
        errorMsg = null
        withContext(Dispatchers.IO) {
            runCatching {
                when (kind) {
                    LocalMediaKind.ZIP -> {
                        val dir = File(context.cacheDir, "zip_view_${record.id.hashCode()}").apply {
                            deleteRecursively()
                            mkdirs()
                        }
                        zipTempDir = dir
                        val extracted = extractZipImages(context, record.savedUri, dir)
                        if (extracted.isEmpty()) error("ZIP archive contains no readable images")
                        zipPages = extracted
                    }

                    LocalMediaKind.PDF -> {
                        val pfd = openParcelFileDescriptor(context, record.savedUri)
                            ?: error("Cannot open PDF file")
                        val renderer = PdfRenderer(pfd)
                        if (renderer.pageCount <= 0) {
                            renderer.close()
                            pfd.close()
                            error("PDF has 0 pages")
                        }
                        pdfPfd = pfd
                        pdfRenderer = renderer
                        pdfPageCount = renderer.pageCount
                    }

                    LocalMediaKind.IMAGE -> Unit
                }
            }.onFailure { err ->
                errorMsg = err.message ?: "Failed to open local file"
            }
        }
        isLoading = false
    }

    DisposableEffect(record.id) {
        onDispose {
            runCatching { pdfRenderer?.close() }
            runCatching { pdfPfd?.close() }
            runCatching { zipTempDir?.deleteRecursively() }
            activity?.let { act ->
                WindowCompat.getInsetsController(act.window, act.window.decorView)
                    .show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    LaunchedEffect(showHud) {
        activity?.let { act ->
            val ctrl = WindowCompat.getInsetsController(act.window, act.window.decorView)
            ctrl.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (showHud) ctrl.show(WindowInsetsCompat.Type.systemBars())
            else ctrl.hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    BackHandler { onBack() }

    val totalPages = when (kind) {
        LocalMediaKind.IMAGE -> 1
        LocalMediaKind.ZIP -> zipPages.size
        LocalMediaKind.PDF -> pdfPageCount
    }
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { totalPages.coerceAtLeast(1) })

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        when {
            isLoading -> {
                GlassLoadingBox(text = stringResource(R.string.local_viewer_loading, record.fileName))
            }

            errorMsg != null -> {
                GlassErrorPanel(
                    message = errorMsg!!,
                    onRetry = { onOpenExternal(record) },
                )
            }

            else -> {
                HorizontalPager(
                    state = pagerState,
                    beyondViewportPageCount = 1,
                    modifier = Modifier.fillMaxSize(),
                ) { pageIdx ->
                    when (kind) {
                        LocalMediaKind.IMAGE -> {
                            ZoomableLocalImageContent(
                                modelData = record.savedUri.toUri(),
                                onToggleHud = { showHud = !showHud },
                            )
                        }

                        LocalMediaKind.ZIP -> {
                            val file = zipPages.getOrNull(pageIdx)
                            if (file != null) {
                                ZoomableLocalImageContent(
                                    modelData = file,
                                    onToggleHud = { showHud = !showHud },
                                )
                            }
                        }

                        LocalMediaKind.PDF -> {
                            val renderer = pdfRenderer
                            if (renderer != null) {
                                ZoomablePdfPageContent(
                                    renderer = renderer,
                                    pdfMutex = pdfMutex,
                                    pageIndex = pageIdx,
                                    onToggleHud = { showHud = !showHud },
                                )
                            }
                        }
                    }
                }
            }
        }

        // 顶部统一通透液态玻璃 HUD
        AnimatedVisibility(
            visible = showHud,
            enter = fadeIn() + slideInVertically { -it / 2 },
            exit = fadeOut() + slideOutVertically { -it / 2 },
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0x52000000))
                    .statusBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LocalHudCircleButton(
                    icon = GlassIcons.Back,
                    contentDescription = stringResource(R.string.action_back),
                    onClick = onBack,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = record.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val pageSub = if (totalPages > 1) {
                        "${record.quality}  •  ${pagerState.currentPage + 1} / $totalPages"
                    } else {
                        record.fileName
                    }
                    Text(
                        text = pageSub,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.78f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                LocalHudCircleButton(
                    icon = GlassIcons.Share,
                    contentDescription = stringResource(R.string.downloads_share_open),
                    onClick = { onShare(record) },
                )
            }
        }

        // 底部翻页进度条（多页 ZIP / PDF 显示）
        if (totalPages > 1) {
            AnimatedVisibility(
                visible = showHud,
                enter = fadeIn() + slideInVertically { it / 2 },
                exit = fadeOut() + slideOutVertically { it / 2 },
                modifier = Modifier.align(Alignment.BottomCenter),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0x52000000))
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    LocalHudCircleButton(
                        icon = GlassIcons.Back,
                        contentDescription = stringResource(R.string.comic_prev_page),
                        onClick = {
                            if (pagerState.currentPage > 0) {
                                scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
                            }
                        },
                    )
                    Slider(
                        value = pagerState.currentPage.toFloat(),
                        onValueChange = { v ->
                            val idx = v.roundToInt().coerceIn(0, totalPages - 1)
                            scope.launch { pagerState.scrollToPage(idx) }
                        },
                        valueRange = 0f..(totalPages - 1).coerceAtLeast(1).toFloat(),
                        colors = SliderDefaults.colors(
                            thumbColor = Color.White,
                            activeTrackColor = Color.White,
                            inactiveTrackColor = Color.White.copy(alpha = 0.28f),
                        ),
                        modifier = Modifier.weight(1f),
                    )
                    LocalHudCircleButton(
                        icon = GlassIcons.ChevronRight,
                        contentDescription = stringResource(R.string.comic_next_page),
                        onClick = {
                            if (pagerState.currentPage < totalPages - 1) {
                                scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun ZoomableLocalImageContent(
    modelData: Any,
    onToggleHud: () -> Unit,
) {
    val context = LocalContext.current
    var scale by remember(modelData) { mutableFloatStateOf(1f) }
    var offset by remember(modelData) { mutableStateOf(Offset.Zero) }
    val req = remember(modelData) {
        ImageRequest.Builder(context)
            .data(modelData)
            .size(Size(1800, Dimension.Undefined))
            .crossfade(true)
            .build()
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .zoomPanGesture(
                key = modelData,
                scale = scale,
                offset = offset,
                onScaleChange = { scale = it },
                onOffsetChange = { offset = it },
                onTap = onToggleHud,
            ),
        contentAlignment = Alignment.Center,
    ) {
        AsyncImage(
            model = req,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                    translationY = offset.y
                },
        )
    }
}

@Composable
private fun ZoomablePdfPageContent(
    renderer: PdfRenderer,
    pdfMutex: Mutex,
    pageIndex: Int,
    onToggleHud: () -> Unit,
) {
    var bitmap by remember(renderer, pageIndex) { mutableStateOf<Bitmap?>(null) }
    var scale by remember(pageIndex) { mutableFloatStateOf(1f) }
    var offset by remember(pageIndex) { mutableStateOf(Offset.Zero) }

    LaunchedEffect(renderer, pageIndex) {
        val rendered = withContext(Dispatchers.IO) {
            pdfMutex.withLock {
                runCatching {
                    renderer.openPage(pageIndex).use { page ->
                        val targetW = 1440
                        val ratio = targetW.toFloat() / page.width.coerceAtLeast(1).toFloat()
                        val w = targetW.coerceAtMost(2000)
                        val h = (page.height * ratio).roundToInt().coerceIn(1, 3200)
                        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        Canvas(bmp).drawColor(android.graphics.Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bmp
                    }
                }.getOrNull()
            }
        }
        bitmap = rendered
    }

    DisposableEffect(renderer, pageIndex) {
        onDispose {
            bitmap?.recycle()
            bitmap = null
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .zoomPanGesture(
                key = pageIndex,
                scale = scale,
                offset = offset,
                onScaleChange = { scale = it },
                onOffsetChange = { offset = it },
                onTap = onToggleHud,
            ),
        contentAlignment = Alignment.Center,
    ) {
        val bmp = bitmap
        if (bmp != null && !bmp.isRecycled) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = "PDF Page ${pageIndex + 1}",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offset.x
                        translationY = offset.y
                    },
            )
        } else {
            CircularProgressIndicator(
                color = Color.White,
                strokeWidth = 2.4.dp,
                modifier = Modifier.size(32.dp),
            )
        }
    }
}

private fun Modifier.zoomPanGesture(
    key: Any,
    scale: Float,
    offset: Offset,
    onScaleChange: (Float) -> Unit,
    onOffsetChange: (Offset) -> Unit,
    onTap: () -> Unit,
): Modifier = this
    .pointerInput(key) {
        detectTapGestures(
            onDoubleTap = {
                if (scale > 1.15f) {
                    onScaleChange(1f)
                    onOffsetChange(Offset.Zero)
                } else {
                    onScaleChange(2.3f)
                }
            },
            onTap = { onTap() },
        )
    }
    .pointerInput(key, scale, offset) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false)
            var curScale = scale
            var curOffset = offset
            do {
                val event = awaitPointerEvent()
                val pointers = event.changes.count { it.pressed }
                if (pointers >= 2 || curScale > 1.02f) {
                    val zoom = event.calculateZoom()
                    val pan = event.calculatePan()
                    val cSize = event.calculateCentroidSize(useCurrent = false)
                    if (pointers >= 2 || (curScale > 1.02f && abs(pan.x) + abs(pan.y) > 0.5f)) {
                        curScale = (curScale * zoom).coerceIn(1f, 4f)
                        val maxX = (size.width * (curScale - 1f)) / 2f
                        val maxY = (size.height * (curScale - 1f)) / 2f
                        curOffset = if (curScale <= 1.02f) {
                            Offset.Zero
                        } else {
                            Offset(
                                x = (curOffset.x + pan.x).coerceIn(-maxX, maxX),
                                y = (curOffset.y + pan.y).coerceIn(-maxY, maxY),
                            )
                        }
                        onScaleChange(curScale)
                        onOffsetChange(curOffset)
                        if (pointers >= 2 || cSize > 0f || curScale > 1.02f) {
                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                        }
                    }
                }
            } while (event.changes.any { it.pressed })
        }
    }

@Composable
private fun LocalHudCircleButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .jellyClickable(isGlassExpand = true, clipShape = CircleShape, onClick = onClick)
            .clip(CircleShape)
            .background(Color(0x2EFFFFFF))
            .border(0.8.dp, Color.White.copy(alpha = 0.30f), CircleShape),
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

private fun openParcelFileDescriptor(context: Context, uriStr: String): ParcelFileDescriptor? {
    return if (uriStr.startsWith("file://")) {
        val file = File(uriStr.toUri().path.orEmpty())
        if (file.exists()) ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY) else null
    } else {
        context.contentResolver.openFileDescriptor(uriStr.toUri(), "r")
    }
}

private fun extractZipImages(context: Context, uriStr: String, outDir: File): List<File> {
    val input = if (uriStr.startsWith("file://")) {
        FileInputStream(File(uriStr.toUri().path.orEmpty()))
    } else {
        context.contentResolver.openInputStream(uriStr.toUri())
            ?: error("Cannot open ZIP input stream")
    }
    val files = mutableListOf<File>()
    input.use { raw ->
        ZipInputStream(raw).use { zip ->
            var idx = 0
            while (true) {
                val entry = zip.nextEntry ?: break
                if (!entry.isDirectory) {
                    val lower = entry.name.lowercase(Locale.US)
                    if (lower.endsWith(".webp") || lower.endsWith(".jpg") || lower.endsWith(".jpeg") ||
                        lower.endsWith(".png") || lower.endsWith(".gif")
                    ) {
                        val ext = lower.substringAfterLast('.', "webp")
                        val safeName = String.format(Locale.US, "%04d_%s.%s", idx++, entry.name.substringAfterLast('/').take(24).replace(Regex("[^a-zA-Z0-9._-]"), "_"), ext)
                        val dest = File(outDir, safeName)
                        FileOutputStream(dest).use { out -> zip.copyTo(out) }
                        files.add(dest)
                    }
                }
                zip.closeEntry()
            }
        }
    }
    return files.sortedBy { it.name }
}
