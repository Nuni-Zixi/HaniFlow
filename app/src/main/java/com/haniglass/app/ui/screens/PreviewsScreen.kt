package com.haniglass.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import androidx.compose.ui.unit.dp
import com.haniglass.app.R
import com.haniglass.app.data.HanimeNetwork
import com.haniglass.app.data.VideoItem
import com.haniglass.app.ui.components.GlassErrorPanel
import com.haniglass.app.ui.components.GlassLoadingBox
import com.haniglass.app.ui.components.GlassVideoCard
import com.haniglass.app.ui.glass.GlassIcons
import com.haniglass.app.ui.glass.LiquidGlassCapsule
import com.haniglass.app.ui.glass.LiquidGlassChip
import com.haniglass.app.ui.glass.LiquidGlassIconButton
import com.haniglass.app.ui.glass.MonetGlassCanvas
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlinx.coroutines.launch
import java.util.Calendar

/**
 * Hanime1 官方「新番预告」时间轴页面：
 * 支持按 年份 / 月份 / 日期 时间轴筛选查看当期新番预告，点击任意作品直接进入对应视频播放页。
 */
@Composable
fun PreviewsScreen(
    network: HanimeNetwork,
    onBack: () -> Unit,
    onOpenVideo: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val cs = MaterialTheme.colorScheme
    val pageBackdrop = rememberLayerBackdrop()

    val currentYear = remember { Calendar.getInstance().get(Calendar.YEAR).coerceIn(2024, 2027) }
    val yearOptions = remember(currentYear) {
        listOf<Int?>(null) + (currentYear downTo 2019).toList()
    }
    val monthOptions = remember { listOf<Int?>(null) + (1..12).toList() }

    var selectedYear by remember { mutableStateOf<Int?>(null) }
    var selectedMonth by remember { mutableStateOf<Int?>(null) }
    var selectedDay by remember { mutableStateOf<String?>(null) }

    var allItems by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
    var currentPage by remember { mutableIntStateOf(1) }
    var maxPage by remember { mutableIntStateOf(1) }
    var isLoading by remember { mutableStateOf(true) }
    var isLoadingMore by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var activeRequestId by remember { mutableIntStateOf(0) }
    val gridState = rememberLazyGridState()

    fun loadPreviews(page: Int, append: Boolean) {
        val reqId = ++activeRequestId
        scope.launch {
            if (append) {
                isLoadingMore = true
            } else {
                isLoading = true
                allItems = emptyList()
                selectedDay = null
            }
            errorMsg = null
            network.fetchHanime1Previews(
                year = selectedYear,
                month = selectedMonth,
                page = page,
            ).onSuccess { res ->
                if (reqId != activeRequestId) return@onSuccess
                currentPage = res.currentPage
                maxPage = res.maxPage
                allItems = if (append) {
                    (allItems + res.items).distinctBy { it.videoCode }
                } else {
                    res.items
                }
                if (!append) {
                    selectedDay = null
                    gridState.scrollToItem(0)
                }
                isLoading = false
                isLoadingMore = false
            }.onFailure { err ->
                if (reqId != activeRequestId) return@onFailure
                errorMsg = err.message ?: context.getString(R.string.error_network_default)
                isLoading = false
                isLoadingMore = false
            }
        }
    }

    LaunchedEffect(selectedYear, selectedMonth) {
        loadPreviews(page = 1, append = false)
    }

    // 从加载出的预告条目中提取所有「日」节点（如 12月25日 / 01月30日）供日级时间轴筛选
    val availableDays = remember(allItems) {
        val dayRegex = Regex("""(\d{1,2}月\d{1,2}日)""")
        allItems.mapNotNull { item ->
            dayRegex.find(item.uploadTime)?.groupValues?.getOrNull(1)
                ?: dayRegex.find(item.title)?.groupValues?.getOrNull(1)
                ?: dayRegex.find(item.duration)?.groupValues?.getOrNull(1)
        }.distinct()
    }

    val filteredItems = remember(allItems, selectedDay) {
        val day = selectedDay
        if (day.isNullOrBlank()) {
            allItems
        } else {
            allItems.filter {
                it.uploadTime.contains(day) || it.title.contains(day) || it.duration.contains(day)
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(pageBackdrop),
        ) {
            MonetGlassCanvas(modifier = Modifier.fillMaxSize())

            when {
                isLoading && allItems.isEmpty() -> GlassLoadingBox(stringResource(R.string.previews_loading))
                errorMsg != null && allItems.isEmpty() -> GlassErrorPanel(
                    message = errorMsg.orEmpty(),
                    onRetry = { loadPreviews(1, append = false) },
                )
                filteredItems.isEmpty() -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.previews_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = cs.onSurfaceVariant,
                    )
                }
                else -> {
                    val topPad = if (availableDays.isNotEmpty()) 248.dp else 204.dp
                    LazyVerticalGrid(
                        state = gridState,
                        columns = GridCells.Fixed(2),
                        modifier = Modifier
                            .fillMaxSize()
                            .navigationBarsPadding(),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = topPad,
                            bottom = 36.dp,
                        ),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(filteredItems, key = { it.videoCode }) { item ->
                            GlassVideoCard(
                                item = item,
                                onClick = { onOpenVideo(item.videoCode) },
                            )
                        }

                        if (currentPage < maxPage) {
                            item(span = { GridItemSpan(2) }) {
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
                                            onClick = { loadPreviews(currentPage + 1, append = true) },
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
        }

        // 顶部固定导航 + 年/月/日 三级时间轴胶囊栏
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(top = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                LiquidGlassIconButton(
                    icon = GlassIcons.Back,
                    contentDescription = stringResource(R.string.action_back),
                    onClick = onBack,
                    backdrop = pageBackdrop,
                    size = 44.dp,
                )
                LiquidGlassCapsule(backdrop = pageBackdrop, elevated = true) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = GlassIcons.Calendar,
                            contentDescription = null,
                            tint = cs.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        val periodLabel = when {
                            selectedYear != null && selectedMonth != null ->
                                "${stringResource(R.string.previews_year_fmt, selectedYear!!)}${stringResource(R.string.previews_month_fmt, selectedMonth!!)}"
                            selectedYear != null ->
                                stringResource(R.string.previews_year_fmt, selectedYear!!)
                            else -> null
                        }
                        Text(
                            text = if (periodLabel != null) {
                                "${stringResource(R.string.previews_timeline_title)} · $periodLabel"
                            } else {
                                stringResource(R.string.previews_timeline_title)
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = cs.onSurface,
                            maxLines = 1,
                        )
                    }
                }
            }

            // 年份时间轴
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(yearOptions, key = { "y_${it ?: 0}" }) { yr ->
                    LiquidGlassChip(
                        text = if (yr == null) stringResource(R.string.previews_all_years) else stringResource(R.string.previews_year_fmt, yr),
                        selected = selectedYear == yr,
                        backdrop = pageBackdrop,
                        onClick = {
                            selectedYear = yr
                            if (yr == null) selectedMonth = null
                        },
                    )
                }
            }

            // 月份时间轴
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(monthOptions, key = { "m_${it ?: 0}" }) { mo ->
                    LiquidGlassChip(
                        text = if (mo == null) stringResource(R.string.previews_all_months) else stringResource(R.string.previews_month_fmt, mo),
                        selected = selectedMonth == mo,
                        backdrop = pageBackdrop,
                        onClick = {
                            selectedMonth = mo
                            if (mo != null && selectedYear == null) {
                                selectedYear = currentYear
                            }
                        },
                    )
                }
            }

            // 日期时间轴（当前列表中出现的所有发售日）
            if (availableDays.isNotEmpty()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item(key = "d_all") {
                        LiquidGlassChip(
                            text = stringResource(R.string.previews_all_days),
                            selected = selectedDay == null,
                            backdrop = pageBackdrop,
                            onClick = { selectedDay = null },
                        )
                    }
                    items(availableDays, key = { "d_$it" }) { day ->
                        LiquidGlassChip(
                            text = day,
                            selected = selectedDay == day,
                            backdrop = pageBackdrop,
                            onClick = { selectedDay = if (selectedDay == day) null else day },
                        )
                    }
                }
            }
        }
    }
}
