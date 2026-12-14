package com.haniglass.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.haniglass.app.R
import com.haniglass.app.data.HomeBanner
import com.haniglass.app.data.VideoItem
import com.haniglass.app.ui.glass.GlassIcons
import com.haniglass.app.ui.glass.LiquidGlassCapsule
import com.haniglass.app.ui.glass.LiquidGlassCard
import com.haniglass.app.ui.glass.LiquidGlassSurface
import com.haniglass.app.ui.glass.LocalIsDarkTheme
import com.haniglass.app.ui.glass.jellyClickable
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop

@Composable
fun HeroGlassBanner(
    banner: HomeBanner,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bannerBackdrop = rememberLayerBackdrop()
    val cs = MaterialTheme.colorScheme

    LiquidGlassCard(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .aspectRatio(16f / 9.5f),
        cornerRadius = 26.dp,
        onClick = if (banner.videoCode != null) onClick else null,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // 供卡片内液态玻璃角标与底栏实时折射的封面层
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .layerBackdrop(bannerBackdrop),
            ) {
                AsyncImage(
                    model = banner.picUrl,
                    contentDescription = banner.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color.Transparent,
                                0.55f to Color(0x22000000),
                                1.0f to Color(0x99000000),
                            ),
                        ),
                )
            }

            // 左上角液态玻璃精选胶囊（实时折射封面画面）
            LiquidGlassCapsule(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(12.dp),
                backdrop = bannerBackdrop,
                elevated = false,
                tint = cs.primary.copy(alpha = 0.24f),
                refractionHeight = 9.dp,
                refractionAmount = 18.dp,
                blurRadius = 5.dp,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = GlassIcons.Sparkles,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(12.dp),
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = stringResource(R.string.featured_badge),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                    )
                }
            }

            // 底部悬浮液态玻璃标题栏（直接折射封面底部的画面色彩与边缘高光）
            LiquidGlassSurface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(10.dp),
                shape = RoundedCornerShape(18.dp),
                backdrop = bannerBackdrop,
                elevated = false,
                tint = Color(0x550C1018),
                refractionHeight = 12.dp,
                refractionAmount = 22.dp,
                blurRadius = 8.dp,
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                    Text(
                        text = banner.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (banner.description.isNotBlank()) {
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = banner.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.84f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

/**
 * 全局真液态玻璃视频流卡片：
 * - 外壳使用真实液态玻璃折射（采样莫奈底布 + 方向性高光 + 投影）；
 * - 封面图延展至卡片底部并在底部由真液态玻璃信息层覆盖折射，封面上的播放量/时长也采用液态玻璃胶囊，零实色贴图。
 */
@Composable
fun GlassVideoCard(
    item: VideoItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val isDark = LocalIsDarkTheme.current
    val coverBackdrop = rememberLayerBackdrop()

    LiquidGlassCard(
        modifier = modifier,
        cornerRadius = 20.dp,
        onClick = onClick,
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(if (item.isSimplified) 0.72f else 16f / 10f)
                    .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .layerBackdrop(coverBackdrop),
                ) {
                    AsyncImage(
                        model = item.coverUrl,
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                if (item.duration.isNotBlank()) {
                    LiquidGlassCapsule(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(7.dp),
                        backdrop = coverBackdrop,
                        elevated = false,
                        tint = Color(0x52090D16),
                        refractionHeight = 7.dp,
                        refractionAmount = 14.dp,
                        blurRadius = 5.dp,
                    ) {
                        Text(
                            text = item.duration,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        )
                    }
                }

                if (item.views.isNotBlank()) {
                    LiquidGlassCapsule(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(7.dp),
                        backdrop = coverBackdrop,
                        elevated = false,
                        tint = Color(0x47090D16),
                        refractionHeight = 7.dp,
                        refractionAmount = 14.dp,
                        blurRadius = 5.dp,
                    ) {
                        Text(
                            text = item.views,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.94f),
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        )
                    }
                }
            }

            // 透明液态玻璃标题区（透出卡片外层的真实液态玻璃折射底与莫奈微光）
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        if (isDark) Color(0xFF141822).copy(alpha = 0.22f)
                        else Color.White.copy(alpha = 0.26f),
                    )
                    .padding(horizontal = 11.dp, vertical = 10.dp),
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = cs.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    minLines = 2,
                )
                val meta = listOf(item.artist, item.uploadTime)
                    .filter { it.isNotBlank() }
                    .joinToString(" • ")
                if (meta.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
fun GlassLoadingBox(
    text: String = stringResource(R.string.loading_default),
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        LiquidGlassSurface(
            shape = RoundedCornerShape(24.dp),
            elevated = true,
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 28.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                CircularProgressIndicator(
                    color = cs.primary,
                    strokeWidth = 2.5.dp,
                    modifier = Modifier.size(30.dp),
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurface,
                )
            }
        }
    }
}

@Composable
fun GlassErrorPanel(
    message: String,
    onRetry: () -> Unit,
    onOpenCf: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        LiquidGlassSurface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            elevated = true,
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    imageVector = GlassIcons.Shield,
                    contentDescription = null,
                    tint = cs.primary,
                    modifier = Modifier.size(36.dp),
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.error_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = cs.onSurface,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                )
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    LiquidGlassCapsule(
                        onClick = onRetry,
                        tint = cs.primaryContainer.copy(alpha = 0.56f),
                    ) {
                        Text(
                            text = stringResource(R.string.action_retry),
                            style = MaterialTheme.typography.labelMedium,
                            color = cs.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                        )
                    }
                    if (onOpenCf != null) {
                        LiquidGlassCapsule(
                            onClick = onOpenCf,
                            tint = cs.secondaryContainer.copy(alpha = 0.52f),
                        ) {
                            Text(
                                text = stringResource(R.string.action_cf_verify),
                                style = MaterialTheme.typography.labelMedium,
                                color = cs.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
