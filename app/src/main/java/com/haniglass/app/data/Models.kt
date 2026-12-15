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
data class UserProfile(
    val userId: String,
    val username: String,
    val avatarUrl: String,
)

@Immutable
data class HomePageData(
    val banner: HomeBanner?,
    val sections: List<HomeSection>,
    val userProfile: UserProfile? = null,
    val fetchedAtMs: Long = System.currentTimeMillis(),
)

@Immutable
data class VideoStream(
    val quality: String,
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
    val artistId: String = "",
    val isSubscribed: Boolean = false,
)

@Immutable
data class WatchPlaylistOption(
    val listCode: String,
    val title: String,
    val isChecked: Boolean = false,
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
    val csrfToken: String = "",
    val isLiked: Boolean = false,
    val likeCount: Int = 0,
    val isWatchLater: Boolean = false,
    val userPlaylistsOnWatch: List<WatchPlaylistOption> = emptyList(),
    val galleryImages: List<String> = emptyList(),
    val webPageUrl: String = "",
    val siteId: String = SiteSource.HANIME1.id,
)

@Immutable
data class VideoComment(
    val id: String,
    val author: String,
    val avatarUrl: String,
    val date: String,
    val content: String,
    val likes: Int,
    val replyCount: Int = 0,
)

@Immutable
data class CommentsPage(
    val comments: List<VideoComment>,
    val hasMore: Boolean,
    val nextOffset: Int?,
)

@Immutable
data class UserPlaylist(
    val listCode: String,
    val title: String,
    val count: Int,
    val coverUrl: String,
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

enum class DownloadStatus {
    RUNNING,
    COMPLETED,
    FAILED,
    CANCELED,
}

@Immutable
data class DownloadRecord(
    val id: String,
    val videoCode: String,
    val title: String,
    val coverUrl: String,
    val quality: String,
    val sourceUrl: String,
    val savedUri: String,
    val fileName: String,
    val progress: Int = 0,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val speedBytesPerSec: Long = 0L,
    val status: DownloadStatus = DownloadStatus.RUNNING,
    val error: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
)
