package com.haniglass.app.data

import androidx.compose.runtime.Immutable

@Immutable
data class VideoItem(
    val videoCode: String,
    val title: String,
    val coverUrl: String,
    val duration: String = "",
    val views: String = "",
    val artist: String = "",
    val uploadTime: String = "",
    val isSimplified: Boolean = false,
    val isPlaying: Boolean = false,
)

@Immutable
data class HomeBanner(
    val title: String,
    val description: String,
    val picUrl: String,
    val videoCode: String?,
)

@Immutable
data class HomeSection(
    val id: String,
    val title: String,
    val genreQuery: String?,
    val items: List<VideoItem>,
)

@Immutable
data class HomePageData(
    val banner: HomeBanner?,
    val sections: List<HomeSection>,
)

@Immutable
data class VideoStream(
    val quality: String, // "4K", "1080P", "720P", "480P"
    val height: Int,
    val url: String,
)

@Immutable
data class VideoVersion(
    val key: String,
    val title: String,
    val durationText: String?,
    val streams: List<VideoStream>,
)

@Immutable
data class VideoArtist(
    val name: String,
    val genre: String,
    val avatarUrl: String,
)

@Immutable
data class VideoDetail(
    val videoCode: String,
    val title: String,
    val chineseTitle: String?,
    val coverUrl: String,
    val views: String?,
    val uploadTime: String?,
    val introduction: String?,
    val streams: List<VideoStream>,
    val versions: List<VideoVersion>,
    val currentVersionKey: String?,
    val tags: List<String>,
    val artist: VideoArtist?,
    val playlistTitle: String?,
    val playlistVideos: List<VideoItem>,
    val relatedVideos: List<VideoItem>,
    val commentCount: Int,
)

@Immutable
data class VideoComment(
    val id: String,
    val author: String,
    val avatarUrl: String,
    val date: String,
    val content: String,
    val likes: Int,
)

@Immutable
data class SearchFilter(
    val query: String = "",
    val genre: String = "",
    val sort: String = "",
    val duration: String = "",
    val tag: String = "",
)

@Immutable
data class SearchResult(
    val items: List<VideoItem>,
    val maxPage: Int,
    val currentPage: Int,
)

@Immutable
data class WatchHistoryEntry(
    val videoCode: String,
    val title: String,
    val coverUrl: String,
    val artist: String,
    val positionMs: Long,
    val durationMs: Long,
    val watchedAt: Long,
)
