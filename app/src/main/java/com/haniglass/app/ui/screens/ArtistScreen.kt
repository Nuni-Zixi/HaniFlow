package com.haniglass.app.ui.screens

import android.widget.Toast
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.haniglass.app.R
import com.haniglass.app.data.HanimeNetwork
import com.haniglass.app.data.VideoArtist
import com.haniglass.app.data.VideoItem
import com.haniglass.app.ui.components.GlassErrorPanel
import com.haniglass.app.ui.components.GlassLoadingBox
import com.haniglass.app.ui.components.GlassVideoCard
import com.haniglass.app.ui.glass.CrispUserAvatar
import com.haniglass.app.ui.glass.GlassIcons
import com.haniglass.app.ui.glass.LiquidGlassCapsule
import com.haniglass.app.ui.glass.LiquidGlassChip
import com.haniglass.app.ui.glass.LiquidGlassIconButton
import com.haniglass.app.ui.glass.LiquidGlassSurface
import com.haniglass.app.ui.glass.MonetGlassCanvas
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlinx.coroutines.launch

/**
 * 作者主页：展示作者头像、简介标签、官方关注/取关按钮，以及该作者的全部视频稿件列表。
 */
@Composable
fun ArtistScreen(
    artist: VideoArtist,
    csrfToken: String,
    network: HanimeNetwork,
    onBack: () -> Unit,
    onOpenVideo: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val cs = MaterialTheme.colorScheme
    val pageBackdrop = rememberLayerBackdrop()

    var items by remember(artist.name) { mutableStateOf<List<VideoItem>>(emptyList()) }
    var currentPage by remember(artist.name) { mutableIntStateOf(1) }
    var maxPage by remember(artist.name) { mutableIntStateOf(1) }
    var isLoading by remember(artist.name) { mutableStateOf(true) }
    var isLoadingMore by remember(artist.name) { mutableStateOf(false) }
    var errorMsg by remember(artist.name) { mutableStateOf<String?>(null) }
    var isSubscribed by remember(artist.name) { mutableStateOf(artist.isSubscribed) }
    var subBusy by remember { mutableStateOf(false) }

    fun loadPage(page: Int, append: Boolean) {
        scope.launch {
            if (append) isLoadingMore = true else isLoading = true
            errorMsg = null
            network.fetchArtistVideos(artist.name, page)
                .onSuccess { res ->
                    currentPage = res.currentPage
                    maxPage = res.maxPage
                    items = if (append) (items + res.items).distinctBy { it.videoCode } else res.items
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

    LaunchedEffect(artist.name) {
        loadPage(1, append = false)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(pageBackdrop),
        ) {
            MonetGlassCanvas(modifier = Modifier.fillMaxSize())
            when {
                isLoading && items.isEmpty() -> GlassLoadingBox(stringResource(R.string.loading_artist))
                errorMsg != null && items.isEmpty() -> GlassErrorPanel(
                    message = errorMsg.orEmpty(),
                    onRetry = { loadPage(1, append = false) },
                )
                else -> LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 114.dp, bottom = 36.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item(span = { GridItemSpan(2) }, key = "artist_header") {
                        LiquidGlassSurface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(24.dp),
                            backdrop = null,
                            elevated = false,
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    CrispUserAvatar(
                                        avatarUrl = artist.avatarUrl,
                                        contentDescription = artist.name,
                                        size = 62.dp,
                                    )
                                    Spacer(Modifier.width(14.dp))
                                    Column {
                                        Text(
                                            text = artist.name,
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = cs.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        val subLine = listOfNotNull(
                                            artist.genre.takeIf { it.isNotBlank() },
                                            stringResource(R.string.artist_videos_count, items.size),
                                        ).joinToString("  •  ")
                                        Text(
                                            text = subLine,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = cs.primary,
                                        )
                                    }
                                }
                                if (artist.artistId.isNotBlank()) {
                                    Spacer(Modifier.width(8.dp))
                                    LiquidGlassChip(
                                        text = stringResource(
                                            if (isSubscribed) R.string.video_subscribed else R.string.video_subscribe,
                                        ),
                                        selected = isSubscribed,
                                        backdrop = null,
                                        leadingIcon = GlassIcons.Follow,
                                        onClick = {
                                            if (subBusy) return@LiquidGlassChip
                                            scope.launch {
                                                subBusy = true
                                                network.toggleSubscribeArtist(artist.artistId, isSubscribed, csrfToken)
                                                    .onSuccess { next ->
                                                        isSubscribed = next
                                                        Toast.makeText(
                                                            context,
                                                            context.getString(
                                                                if (next) R.string.toast_subscribed else R.string.toast_unsubscribed,
                                                            ),
                                                            Toast.LENGTH_SHORT,
                                                        ).show()
                                                    }
                                                    .onFailure {
                                                        Toast.makeText(
                                                            context,
                                                            context.getString(R.string.toast_login_required),
                                                            Toast.LENGTH_SHORT,
                                                        ).show()
                                                    }
                                                subBusy = false
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }

                    items(items, key = { "art_${it.videoCode}" }) { item ->
                        GlassVideoCard(
                            item = item,
                            onClick = { onOpenVideo(item.videoCode) },
                        )
                    }

                    if (currentPage < maxPage) {
                        item(span = { GridItemSpan(2) }, key = "artist_more") {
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
                                        onClick = { loadPage(currentPage + 1, append = true) },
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

        // 分离式无色液态玻璃顶栏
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
                iconSize = 22.dp,
            )
            LiquidGlassCapsule(
                backdrop = pageBackdrop,
                elevated = true,
                refractionHeight = 14.dp,
                refractionAmount = 22.dp,
                blurRadius = 7.dp,
            ) {
                Text(
                    text = artist.name,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = cs.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 11.dp),
                )
            }
        }
    }
}
