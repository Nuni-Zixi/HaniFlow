package com.haniglass.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.haniglass.app.R
import com.haniglass.app.data.DownloadRecord
import com.haniglass.app.data.DownloadStatus
import com.haniglass.app.data.VideoDownloader
import com.haniglass.app.ui.glass.CoverAsyncImage
import com.haniglass.app.ui.glass.CoverBlurOverlay
import com.haniglass.app.ui.glass.GlassIcons
import com.haniglass.app.ui.glass.LiquidGlassCapsule
import com.haniglass.app.ui.glass.LiquidGlassCard
import com.haniglass.app.ui.glass.LiquidGlassChip
import com.haniglass.app.ui.glass.LiquidGlassDialog
import com.haniglass.app.ui.glass.LiquidGlassDialogButton
import com.haniglass.app.ui.glass.LiquidGlassIconButton
import com.haniglass.app.ui.glass.LiquidGlassSurface
import com.haniglass.app.ui.glass.LocalBlurCovers
import com.haniglass.app.ui.glass.MonetGlassCanvas
import com.haniglass.app.ui.glass.coverBlurEffect
import com.haniglass.app.ui.glass.jellyClickable
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop

/**
 * 独立下载管理页面（不占用底部导航栏，从设置/侧边栏/片库直达）：
 * - 支持全选、批量删除、删除二次确认与“同时删除本地文件”勾选项；
 * - 支持软件内置打开（视频 / 单图 / ZIP 漫画包 / PDF 文档）及分享/第三方播放器与图库打开。
 */
@Composable
fun DownloadsScreen(
    downloader: VideoDownloader,
    onBack: () -> Unit,
    onOpenBuiltin: (DownloadRecord) -> Unit,
    onOpenExternal: (DownloadRecord) -> Unit,
    onShare: (DownloadRecord) -> Unit,
) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val pageBackdrop = rememberLayerBackdrop()
    val downloads by downloader.downloads.collectAsState()

    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var pendingDelete by remember { mutableStateOf<List<DownloadRecord>>(emptyList()) }
    var deleteLocalChecked by remember { mutableStateOf(true) }
    var pendingShare by remember { mutableStateOf<DownloadRecord?>(null) }

    val validIds = remember(downloads) { downloads.map { it.id }.toSet() }
    val activeSelected = remember(selectedIds, validIds) { selectedIds.intersect(validIds) }
    val allSelected = activeSelected.size == downloads.size && downloads.isNotEmpty()

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(pageBackdrop),
        ) {
            MonetGlassCanvas(modifier = Modifier.fillMaxSize())

            if (downloads.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = stringResource(R.string.library_downloads_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = cs.onSurfaceVariant,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .navigationBarsPadding(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 112.dp, bottom = 36.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item(key = "dl_batch_toolbar") {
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
                                    selectedIds = if (allSelected) emptySet() else validIds
                                },
                            )
                            val delLabel = if (activeSelected.isNotEmpty()) {
                                stringResource(R.string.downloads_delete_selected_fmt, activeSelected.size)
                            } else {
                                stringResource(R.string.downloads_delete_records)
                            }
                            LiquidGlassChip(
                                text = delLabel,
                                selected = activeSelected.isNotEmpty(),
                                leadingIcon = GlassIcons.Delete,
                                backdrop = null,
                                onClick = {
                                    val targets = if (activeSelected.isNotEmpty()) {
                                        downloads.filter { it.id in activeSelected }
                                    } else {
                                        downloads
                                    }
                                    if (targets.isNotEmpty()) {
                                        deleteLocalChecked = true
                                        pendingDelete = targets
                                    }
                                },
                            )
                        }
                    }

                    items(downloads, key = { it.id }) { rec ->
                        val isChecked = rec.id in activeSelected
                        LiquidGlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                if (activeSelected.isNotEmpty()) {
                                    selectedIds = if (isChecked) activeSelected - rec.id else activeSelected + rec.id
                                } else if (rec.status == DownloadStatus.COMPLETED && rec.savedUri.isNotBlank()) {
                                    onOpenBuiltin(rec)
                                }
                            },
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .jellyClickable(isGlassExpand = true, clipShape = CircleShape) {
                                            selectedIds = if (isChecked) activeSelected - rec.id else activeSelected + rec.id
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
                                        .width(102.dp)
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
                                        Text(
                                            text = rec.quality,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                        )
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
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(4.dp)
                                                .clip(CircleShape),
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = VideoDownloader.formatProgressMetrics(rec),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = cs.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    } else if (rec.status == DownloadStatus.COMPLETED && rec.totalBytes > 0L) {
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = VideoDownloader.formatBytes(rec.totalBytes),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = cs.onSurfaceVariant,
                                            maxLines = 1,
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
                                        onClick = { pendingShare = rec },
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
                                            deleteLocalChecked = true
                                            pendingDelete = listOf(rec)
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }

        // 顶部独立分离式液态玻璃导航栏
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
                backdrop = pageBackdrop,
                size = 48.dp,
            )
            LiquidGlassCapsule(
                backdrop = pageBackdrop,
                elevated = true,
            ) {
                Row(
                    modifier = Modifier
                        .height(48.dp)
                        .padding(horizontal = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = GlassIcons.Download,
                        contentDescription = null,
                        tint = cs.primary,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "${stringResource(R.string.settings_download_manager)} (${downloads.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = cs.onSurface,
                    )
                }
            }
        }
    }

    // 删除确认液态玻璃弹窗（含“同时删除本地文件”选项）
    if (pendingDelete.isNotEmpty()) {
        val targets = pendingDelete
        val singleItem = targets.singleOrNull()
        LiquidGlassDialog(
            onDismissRequest = { pendingDelete = emptyList() },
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
                                deleteLocalChecked = !deleteLocalChecked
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
                                    .background(if (deleteLocalChecked) cs.error else Color.Transparent)
                                    .border(
                                        width = 1.6.dp,
                                        color = if (deleteLocalChecked) cs.error else cs.outline.copy(alpha = 0.7f),
                                        shape = CircleShape,
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (deleteLocalChecked) {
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
                                    color = if (deleteLocalChecked) cs.error else cs.onSurface,
                                )
                                Text(
                                    text = stringResource(
                                        if (deleteLocalChecked) {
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
                    onClick = { pendingDelete = emptyList() },
                )
            },
            confirmButton = {
                LiquidGlassDialogButton(
                    text = stringResource(R.string.action_delete),
                    destructive = true,
                    onClick = {
                        val removeIds = targets.map { it.id }.toSet()
                        downloader.deleteRecords(targets, deleteLocalFile = deleteLocalChecked)
                        selectedIds = selectedIds - removeIds
                        pendingDelete = emptyList()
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

    // 分享 / 第三方播放器或图库打开弹窗
    pendingShare?.let { rec ->
        LiquidGlassDialog(
            onDismissRequest = { pendingShare = null },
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
                            pendingShare = null
                            onOpenBuiltin(rec)
                        },
                    )
                    LiquidGlassChip(
                        text = stringResource(R.string.downloads_open_third_party),
                        selected = false,
                        leadingIcon = GlassIcons.Globe,
                        backdrop = null,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            pendingShare = null
                            onOpenExternal(rec)
                        },
                    )
                    LiquidGlassChip(
                        text = stringResource(R.string.downloads_share_file),
                        selected = false,
                        leadingIcon = GlassIcons.Share,
                        backdrop = null,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            pendingShare = null
                            onShare(rec)
                        },
                    )
                }
            },
            confirmButton = {
                LiquidGlassDialogButton(
                    text = stringResource(R.string.action_close),
                    onClick = { pendingShare = null },
                )
            },
        )
    }
}
