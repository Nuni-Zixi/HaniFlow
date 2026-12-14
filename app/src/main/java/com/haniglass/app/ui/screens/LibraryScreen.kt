package com.haniglass.app.ui.screens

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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.haniglass.app.R
import com.haniglass.app.data.AppPrefs
import com.haniglass.app.ui.components.GlassVideoCard
import com.haniglass.app.ui.glass.GlassIcons
import com.haniglass.app.ui.glass.LiquidGlassCapsule
import com.haniglass.app.ui.glass.LiquidGlassCard
import com.haniglass.app.ui.glass.LiquidGlassChip
import com.haniglass.app.ui.glass.LiquidGlassIconButton
import com.haniglass.app.ui.glass.MonetGlassCanvas
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import java.util.Locale

@Composable
fun LibraryScreen(
    prefs: AppPrefs,
    onOpenVideo: (String) -> Unit,
) {
    val favorites by prefs.favorites.collectAsState()
    val history by prefs.history.collectAsState()
    val cs = MaterialTheme.colorScheme
    val pageBackdrop = rememberLayerBackdrop()
    var tabIndex by remember { mutableIntStateOf(0) }

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(pageBackdrop),
        ) {
            MonetGlassCanvas(modifier = Modifier.fillMaxSize())
            if (tabIndex == 0) {
                if (favorites.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = stringResource(R.string.library_favorites_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = cs.onSurfaceVariant,
                        )
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 112.dp, bottom = 112.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(favorites, key = { "fav_${it.videoCode}" }) { item ->
                            GlassVideoCard(
                                item = item,
                                onClick = { onOpenVideo(item.videoCode) },
                            )
                        }
                    }
                }
            } else {
                if (history.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = stringResource(R.string.library_history_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = cs.onSurfaceVariant,
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 112.dp, bottom = 112.dp),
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
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(126.dp)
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
                                            fontWeight = FontWeight.Medium,
                                            color = cs.onSurface,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (entry.artist.isNotBlank()) {
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                text = entry.artist,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = cs.onSurfaceVariant,
                                            )
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        val sec = (entry.positionMs / 1000L).coerceAtLeast(0L)
                                        val timeStr = String.format(Locale.US, "%02d:%02d", sec / 60, sec % 60)
                                        Text(
                                            text = stringResource(R.string.library_resume_at, timeStr),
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
        }

        // 顶部悬浮真液态玻璃分段胶囊
        LiquidGlassCapsule(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            backdrop = pageBackdrop,
            elevated = true,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LiquidGlassChip(
                        text = stringResource(R.string.library_favorites, favorites.size),
                        selected = tabIndex == 0,
                        backdrop = pageBackdrop,
                        leadingIcon = GlassIcons.Heart,
                        onClick = { tabIndex = 0 },
                    )
                    LiquidGlassChip(
                        text = stringResource(R.string.library_history, history.size),
                        selected = tabIndex == 1,
                        backdrop = pageBackdrop,
                        leadingIcon = GlassIcons.History,
                        onClick = { tabIndex = 1 },
                    )
                }
                if (tabIndex == 1 && history.isNotEmpty()) {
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
