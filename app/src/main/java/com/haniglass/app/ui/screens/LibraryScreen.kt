package com.haniglass.app.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.haniglass.app.R
import com.haniglass.app.data.AppPrefs
import com.haniglass.app.data.DownloadRecord
import com.haniglass.app.data.DownloadStatus
import com.haniglass.app.data.HanimeNetwork
import com.haniglass.app.data.UserPlaylist
import com.haniglass.app.data.VideoDownloader
import com.haniglass.app.data.VideoItem
import com.haniglass.app.ui.LoginActivity
import com.haniglass.app.ui.components.GlassVideoCard
import com.haniglass.app.ui.glass.GlassIcons
import com.haniglass.app.ui.glass.LiquidGlassCapsule
import com.haniglass.app.ui.glass.LiquidGlassCard
import com.haniglass.app.ui.glass.LiquidGlassChip
import com.haniglass.app.ui.glass.LiquidGlassIconButton
import com.haniglass.app.ui.glass.LiquidGlassSurface
import com.haniglass.app.ui.glass.MonetGlassCanvas
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun LibraryScreen(
    prefs: AppPrefs,
    network: HanimeNetwork,
    downloader: VideoDownloader,
    sharedBackdrop: Backdrop,
    onOpenVideo: (String) -> Unit,
    onPlayLocalDownload: (DownloadRecord) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val cs = MaterialTheme.colorScheme
    val pageBackdrop = rememberLayerBackdrop()

    val favorites by prefs.favorites.collectAsState()
    val history by prefs.history.collectAsState()
    val downloads by downloader.downloads.collectAsState()
    val userProfile by prefs.userProfile.collectAsState()

    // 0=收藏 1=历史 2=下载 3=云端喜欢 4=稍后观看 5=播放列表
    var tabIndex by remember { mutableIntStateOf(0) }
    var showCookieDialog by remember { mutableStateOf(false) }
    var cookieInput by remember { mutableStateOf("") }

    var onlineVideos by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
    var onlinePlaylists by remember { mutableStateOf<List<UserPlaylist>>(emptyList()) }
    var activePlaylist by remember { mutableStateOf<UserPlaylist?>(null) }
    var onlineLoading by remember { mutableStateOf(false) }

    fun refreshProfileFromHome() {
        scope.launch {
            network.fetchHomePage()
        }
    }

    fun loadOnlineTab(idx: Int) {
        val uid = userProfile?.userId ?: return
        scope.launch {
            onlineLoading = true
            activePlaylist = null
            when (idx) {
                3 -> network.fetchUserList(uid, "likes").onSuccess { onlineVideos = it }
                4 -> network.fetchUserList(uid, "saves").onSuccess { onlineVideos = it }
                5 -> network.fetchUserPlaylists(uid).onSuccess { onlinePlaylists = it }
            }
            onlineLoading = false
        }
    }

    LaunchedEffect(tabIndex, userProfile?.userId) {
        if (tabIndex in 3..5 && userProfile != null) {
            loadOnlineTab(tabIndex)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(pageBackdrop),
        ) {
            MonetGlassCanvas(modifier = Modifier.fillMaxSize())
            when (tabIndex) {
                0 -> {
                    if (favorites.isEmpty()) {
                        EmptyHintBox(stringResource(R.string.library_favorites_empty))
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 196.dp, bottom = 114.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(favorites, key = { "fav_${it.videoCode}" }) { item ->
                                GlassVideoCard(item = item, onClick = { onOpenVideo(item.videoCode) })
                            }
                        }
                    }
                }
                1 -> {
                    if (history.isEmpty()) {
                        EmptyHintBox(stringResource(R.string.library_history_empty))
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 196.dp, bottom = 114.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(history, key = { "his_${it.videoCode}" }) { entry ->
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
                                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .width(122.dp)
                                                .aspectRatio(16f / 10f)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(cs.surfaceVariant),
                                        ) {
                                            AsyncImage(
                                                model = entry.coverUrl,
                                                contentDescription = entry.title,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize(),
                                            )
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
                2 -> {
                    if (downloads.isEmpty()) {
                        EmptyHintBox(stringResource(R.string.library_downloads_empty))
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 196.dp, bottom = 114.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(downloads, key = { it.id }) { rec ->
                                LiquidGlassCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = if (rec.status == DownloadStatus.COMPLETED && rec.savedUri.isNotBlank()) {
                                        { onPlayLocalDownload(rec) }
                                    } else {
                                        null
                                    },
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .width(114.dp)
                                                .aspectRatio(16f / 10f)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(cs.surfaceVariant),
                                        ) {
                                            AsyncImage(
                                                model = rec.coverUrl,
                                                contentDescription = rec.title,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.BottomEnd)
                                                    .padding(4.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(0xA6000000))
                                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                                            ) {
                                                Text(rec.quality, style = MaterialTheme.typography.labelSmall, color = Color.White)
                                            }
                                        }
                                        Spacer(Modifier.width(12.dp))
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
                                            }
                                        }
                                        Spacer(Modifier.width(6.dp))
                                        LiquidGlassIconButton(
                                            icon = if (rec.status == DownloadStatus.RUNNING) GlassIcons.Close else GlassIcons.Delete,
                                            contentDescription = stringResource(R.string.action_delete),
                                            backdrop = null,
                                            size = 34.dp,
                                            onClick = {
                                                if (rec.status == DownloadStatus.RUNNING) {
                                                    downloader.cancelDownload(rec.id)
                                                } else {
                                                    downloader.deleteRecord(rec)
                                                }
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                3, 4 -> {
                    when {
                        onlineLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = cs.primary)
                        }
                        onlineVideos.isEmpty() -> EmptyHintBox(stringResource(R.string.library_online_empty))
                        else -> LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 196.dp, bottom = 114.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(onlineVideos, key = { "ol_${it.videoCode}" }) { item ->
                                GlassVideoCard(item = item, onClick = { onOpenVideo(item.videoCode) })
                            }
                        }
                    }
                }
                5 -> {
                    val opened = activePlaylist
                    when {
                        onlineLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = cs.primary)
                        }
                        opened != null -> {
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(2),
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 196.dp, bottom = 114.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                items(onlineVideos, key = { "plv_${it.videoCode}" }) { item ->
                                    GlassVideoCard(item = item, onClick = { onOpenVideo(item.videoCode) })
                                }
                            }
                        }
                        onlinePlaylists.isEmpty() -> EmptyHintBox(stringResource(R.string.library_online_empty))
                        else -> LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 196.dp, bottom = 114.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(onlinePlaylists, key = { it.listCode }) { pl ->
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
                                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        AsyncImage(
                                            model = pl.coverUrl,
                                            contentDescription = pl.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .width(104.dp)
                                                .aspectRatio(16f / 10f)
                                                .clip(RoundedCornerShape(12.dp)),
                                        )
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
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 顶部悬浮官方账号卡片 + 片库分类胶囊栏
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(top = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LiquidGlassSurface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                shape = RoundedCornerShape(22.dp),
                backdrop = pageBackdrop,
                elevated = true,
                refractionHeight = 14.dp,
                refractionAmount = 22.dp,
                blurRadius = 8.dp,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    val profile = userProfile
                    if (profile != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f),
                        ) {
                            if (profile.avatarUrl.isNotBlank()) {
                                AsyncImage(
                                    model = profile.avatarUrl,
                                    contentDescription = profile.username,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(38.dp).clip(CircleShape),
                                )
                            } else {
                                Icon(
                                    imageVector = GlassIcons.Account,
                                    contentDescription = null,
                                    tint = cs.primary,
                                    modifier = Modifier.size(32.dp),
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = profile.username,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = cs.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = stringResource(R.string.account_id_fmt, profile.userId),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = cs.primary,
                                )
                            }
                        }
                        LiquidGlassChip(
                            text = stringResource(R.string.account_logout),
                            selected = false,
                            backdrop = null,
                            onClick = {
                                network.clearSessionCookies()
                                if (tabIndex >= 3) tabIndex = 0
                            },
                        )
                    } else {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.account_not_logged_in),
                                style = MaterialTheme.typography.titleMedium,
                                color = cs.onSurface,
                            )
                            Text(
                                text = stringResource(R.string.account_sign_in_hint),
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            LiquidGlassChip(
                                text = stringResource(R.string.account_sign_in),
                                selected = true,
                                backdrop = null,
                                onClick = {
                                    LoginActivity.onLoginSuccess = { refreshProfileFromHome() }
                                    context.startActivity(Intent(context, LoginActivity::class.java))
                                },
                            )
                            LiquidGlassIconButton(
                                icon = GlassIcons.Account,
                                contentDescription = stringResource(R.string.account_cookie_login),
                                backdrop = null,
                                size = 34.dp,
                                onClick = { showCookieDialog = true },
                            )
                        }
                    }
                }
            }

            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                item {
                    LiquidGlassChip(
                        text = stringResource(R.string.library_favorites, favorites.size),
                        selected = tabIndex == 0,
                        backdrop = pageBackdrop,
                        leadingIcon = GlassIcons.Heart,
                        onClick = { tabIndex = 0 },
                    )
                }
                item {
                    LiquidGlassChip(
                        text = stringResource(R.string.library_history, history.size),
                        selected = tabIndex == 1,
                        backdrop = pageBackdrop,
                        leadingIcon = GlassIcons.History,
                        onClick = { tabIndex = 1 },
                    )
                }
                item {
                    LiquidGlassChip(
                        text = stringResource(R.string.library_downloads, downloads.size),
                        selected = tabIndex == 2,
                        backdrop = pageBackdrop,
                        leadingIcon = GlassIcons.Download,
                        onClick = { tabIndex = 2 },
                    )
                }
                if (userProfile != null) {
                    item {
                        LiquidGlassChip(
                            text = stringResource(R.string.library_online_likes),
                            selected = tabIndex == 3,
                            backdrop = pageBackdrop,
                            onClick = { tabIndex = 3 },
                        )
                    }
                    item {
                        LiquidGlassChip(
                            text = stringResource(R.string.library_online_later),
                            selected = tabIndex == 4,
                            backdrop = pageBackdrop,
                            onClick = { tabIndex = 4 },
                        )
                    }
                    item {
                        LiquidGlassChip(
                            text = stringResource(R.string.library_online_playlists),
                            selected = tabIndex == 5,
                            backdrop = pageBackdrop,
                            onClick = {
                                activePlaylist = null
                                tabIndex = 5
                            },
                        )
                    }
                }
                if (tabIndex == 1 && history.isNotEmpty()) {
                    item {
                        LiquidGlassIconButton(
                            icon = GlassIcons.Delete,
                            contentDescription = stringResource(R.string.action_delete),
                            onClick = { prefs.clearHistory() },
                            backdrop = pageBackdrop,
                            size = 34.dp,
                        )
                    }
                }
            }
        }
    }

    if (showCookieDialog) {
        AlertDialog(
            onDismissRequest = { showCookieDialog = false },
            title = { Text(stringResource(R.string.cookie_dialog_title)) },
            text = {
                OutlinedTextField(
                    value = cookieInput,
                    onValueChange = { cookieInput = it },
                    placeholder = { Text(stringResource(R.string.cookie_dialog_hint)) },
                    minLines = 3,
                    maxLines = 5,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (cookieInput.isNotBlank()) {
                            prefs.updateNetworkSettings { it.copy(loginCookie = cookieInput.trim()) }
                            refreshProfileFromHome()
                        }
                        showCookieDialog = false
                    },
                ) {
                    Text(stringResource(R.string.action_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showCookieDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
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
