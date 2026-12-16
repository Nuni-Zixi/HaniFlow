package com.haniglass.app.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 内存页面缓存仓库：
 * 点击进入视频页再返回主页/发现页时直接瞬间复用缓存与滚动位置，不再重复拉取网络数据。
 */
class PageCacheStore {
    private val _homeData = MutableStateFlow<HomePageData?>(null)
    val homeData: StateFlow<HomePageData?> = _homeData.asStateFlow()

    var homeScrollIndex: Int = 0
    var homeScrollOffset: Int = 0

    var lastSearchFilter: SearchFilter? = null
    var lastSearchItems: List<VideoItem> = emptyList()
    var lastSearchPage: Int = 1
    var lastSearchMaxPage: Int = 1
    // 缓存归属：切站/换镜像后旧结果不得冒充当前站点的搜索结果
    var lastSearchSiteId: String? = null
    var lastSearchBaseUrl: String? = null

    fun updateHome(data: HomePageData) {
        _homeData.value = data
    }

    fun clearAll() {
        _homeData.value = null
        homeScrollIndex = 0
        homeScrollOffset = 0
        lastSearchFilter = null
        lastSearchItems = emptyList()
        lastSearchPage = 1
        lastSearchMaxPage = 1
        lastSearchSiteId = null
        lastSearchBaseUrl = null
    }
}
