package com.haniglass.app.ui.screens

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haniglass.app.data.HanimeNetwork
import com.haniglass.app.data.SearchFilter
import com.haniglass.app.data.VideoItem
import com.haniglass.app.ui.components.GlassErrorPanel
import com.haniglass.app.ui.components.GlassLoadingBox
import com.haniglass.app.ui.components.GlassVideoCard
import com.haniglass.app.ui.glass.GlassIcons
import com.haniglass.app.ui.glass.LiquidGlassCapsule
import com.haniglass.app.ui.glass.LiquidGlassChip
import com.haniglass.app.ui.glass.LiquidGlassIconButton
import com.haniglass.app.ui.glass.LocalGlassConfig
import kotlinx.coroutines.launch

private val SEARCH_GENRES = listOf(
    "" to "全部",
    "裏番" to "里番",
    "泡麵番" to "泡面番",
    "Motion Anime" to "Motion",
    "3DCG" to "3DCG",
    "2.5D" to "2.5D",
    "2D動畫" to "2D",
    "AI生成" to "AI",
    "MMD" to "MMD",
    "Cosplay" to "Cosplay",
)

private val SEARCH_SORTS = listOf(
    "" to "默认排序",
    "最新上市" to "最新上市",
    "最新上傳" to "最新上传",
    "本日排行" to "本日排行",
    "本週排行" to "本周排行",
    "本月排行" to "本月排行",
    "觀看次數" to "最多观看",
)

@Composable
fun SearchScreen(
    network: HanimeNetwork,
    initialFilter: SearchFilter,
    onOpenVideo: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    val accent = LocalGlassConfig.current.accent.primary

    var queryText by remember(initialFilter) { mutableStateOf(initialFilter.query) }
    var selectedGenre by remember(initialFilter) { mutableStateOf(initialFilter.genre) }
    var selectedSort by remember(initialFilter) { mutableStateOf(initialFilter.sort) }
    var selectedTag by remember(initialFilter) { mutableStateOf(initialFilter.tag) }

    var items by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
    var currentPage by remember { mutableIntStateOf(1) }
    var maxPage by remember { mutableIntStateOf(1) }
    var isLoading by remember { mutableStateOf(false) }
    var isLoadingMore by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    fun executeSearch(page: Int, append: Boolean) {
        scope.launch {
            if (append) isLoadingMore = true else isLoading = true
            errorMsg = null
            val filter = SearchFilter(
                query = queryText.trim(),
                genre = selectedGenre,
                sort = selectedSort,
                tag = selectedTag,
            )
            network.searchVideos(filter, page)
                .onSuccess { res ->
                    currentPage = res.currentPage
                    maxPage = res.maxPage
                    items = if (append) {
                        (items + res.items).distinctBy { it.videoCode }
                    } else {
                        res.items
                    }
                    isLoading = false
                    isLoadingMore = false
                }
                .onFailure { err ->
                    errorMsg = err.message ?: "搜索请求失败"
                    isLoading = false
                    isLoadingMore = false
                }
        }
    }

    LaunchedEffect(initialFilter) {
        executeSearch(page = 1, append = false)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
        ) {
            // 悬浮液态搜索输入框
            LiquidGlassCapsule(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                elevated = true,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = GlassIcons.Search,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (queryText.isEmpty()) {
                            Text(
                                text = "搜索番剧、作者、标签...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.5f),
                            )
                        }
                        BasicTextField(
                            value = queryText,
                            onValueChange = { queryText = it },
                            singleLine = true,
                            textStyle = TextStyle(color = Color.White, fontSize = 15.sp),
                            cursorBrush = SolidColor(accent),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(
                                onSearch = {
                                    keyboard?.hide()
                                    executeSearch(1, append = false)
                                },
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (queryText.isNotEmpty() || selectedTag.isNotEmpty()) {
                        LiquidGlassIconButton(
                            icon = GlassIcons.Close,
                            contentDescription = "清除",
                            onClick = {
                                queryText = ""
                                selectedTag = ""
                                executeSearch(1, append = false)
                            },
                            size = 30.dp,
                        )
                        Spacer(Modifier.width(6.dp))
                    }
                    LiquidGlassCapsule(
                        modifier = Modifier.clickable {
                            keyboard?.hide()
                            executeSearch(1, append = false)
                        },
                        elevated = false,
                        tint = accent.copy(alpha = 0.30f),
                    ) {
                        Text(
                            text = "搜索",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        )
                    }
                }
            }

            // 当前标签提示
            if (selectedTag.isNotBlank()) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LiquidGlassChip(
                        text = "# $selectedTag  ×",
                        selected = true,
                        onClick = {
                            selectedTag = ""
                            executeSearch(1, append = false)
                        },
                    )
                }
            }

            // 类型筛选条
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(SEARCH_GENRES, key = { "g_${it.first}" }) { (param, label) ->
                    LiquidGlassChip(
                        text = label,
                        selected = selectedGenre == param,
                        onClick = {
                            selectedGenre = param
                            executeSearch(1, append = false)
                        },
                    )
                }
            }

            // 排序筛选条
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(SEARCH_SORTS, key = { "s_${it.first}" }) { (param, label) ->
                    LiquidGlassChip(
                        text = label,
                        selected = selectedSort == param,
                        onClick = {
                            selectedSort = param
                            executeSearch(1, append = false)
                        },
                    )
                }
            }

            Spacer(Modifier.height(4.dp))

            // 搜索结果网格
            when {
                isLoading && items.isEmpty() -> GlassLoadingBox("正在搜索...")
                errorMsg != null && items.isEmpty() -> GlassErrorPanel(
                    message = errorMsg.orEmpty(),
                    onRetry = { executeSearch(1, append = false) },
                )
                items.isEmpty() -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "未找到匹配视频",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.65f),
                    )
                }
                else -> {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 8.dp,
                            bottom = 112.dp,
                        ),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(items, key = { it.videoCode }) { item ->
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
                                            color = accent,
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(26.dp),
                                        )
                                    } else {
                                        LiquidGlassCapsule(
                                            modifier = Modifier.clickable {
                                                executeSearch(currentPage + 1, append = true)
                                            },
                                            tint = accent.copy(alpha = 0.25f),
                                        ) {
                                            Text(
                                                text = "加载更多（第 $currentPage / $maxPage 页）",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = Color.White,
                                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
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
    }
}
