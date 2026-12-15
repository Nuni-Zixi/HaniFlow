package com.haniglass.app.data

import com.haniglass.app.R

/**
 * 5 大站点统一能力定义模型：
 * 每个站点独立维护登录会话、账号资料、下载保存目录、Anime4K 开关、片库收藏与观看历史。
 */
enum class SiteSource(
    val id: String,
    val displayName: String,
    val defaultBaseUrl: String,
    val displayHost: String,
    val supportsLogin: Boolean,
    val supportsAnime4K: Boolean,
    val supportsCloudLists: Boolean,
    val supportsComments: Boolean,
    val supportsDownload: Boolean,
    val supportsDirectHost: Boolean = true,
    val supportsBackupCdn: Boolean = false,
    val isGallerySite: Boolean = false,
) {
    HANIME1(
        id = "hanime1",
        displayName = "Hanime1",
        defaultBaseUrl = "https://hanime1.me/",
        displayHost = "hanime1.me",
        supportsLogin = true,
        supportsAnime4K = true,
        supportsCloudLists = true,
        supportsComments = true,
        supportsDownload = true,
        supportsDirectHost = true,
        supportsBackupCdn = true,
    ),
    JAVCHU(
        id = "javchu",
        displayName = "JavChu",
        defaultBaseUrl = "https://javchu.com/",
        displayHost = "javchu.com",
        supportsLogin = true,
        supportsAnime4K = false, // 真人实拍 AV 不支持 Anime4K 动漫超分
        supportsCloudLists = true,
        supportsComments = true,
        supportsDownload = true,
        supportsDirectHost = true,
        supportsBackupCdn = false, // JavChu 使用独立 Quantum CDN (cdn2020)，不支持 Hanime 备用 CDN
    ),
    PORNBEST(
        id = "pornbest",
        displayName = "PornBest",
        defaultBaseUrl = "https://www.pornbest.org/",
        displayHost = "pornbest.org",
        supportsLogin = false,
        supportsAnime4K = false,
        supportsCloudLists = false,
        supportsComments = false,
        supportsDownload = true,
        supportsDirectHost = false, // 独立 PoW WAF 节点，不使用 CF 优选 Host
        supportsBackupCdn = false,
    ),
    HENTAICLUB(
        id = "hentaiclub",
        displayName = "HentaiClub",
        defaultBaseUrl = "https://www.hentaiclub.net/",
        displayHost = "hentaiclub.net",
        supportsLogin = false,
        supportsAnime4K = false, // 图集站点，无需视频超分
        supportsCloudLists = false,
        supportsComments = false,
        supportsDownload = true, // 支持单图保存与整本 PDF / ZIP 导出
        supportsDirectHost = false, // 封面/图床位于非 CF 独立边缘 (cdn.sshs.rip)，不使用 CF 优选 Host
        supportsBackupCdn = false,
        isGallerySite = true,
    ),
    DARADARA(
        id = "daradara",
        displayName = "DaraDara",
        defaultBaseUrl = "https://daradara.me/",
        displayHost = "daradara.me",
        supportsLogin = true,
        supportsAnime4K = true,
        supportsCloudLists = true,
        supportsComments = true,
        supportsDownload = true,
        supportsDirectHost = true,
        supportsBackupCdn = true, // 关联 Hanime1 正片源，支持备用媒体 CDN
    );

    fun quickGenres(): List<Pair<String, Int>> = when (this) {
        HANIME1 -> listOf(
            "裏番" to R.string.genre_hentai,
            "泡麵番" to R.string.genre_short,
            "Motion Anime" to R.string.genre_motion,
            "3DCG" to R.string.genre_3dcg,
            "2.5D" to R.string.genre_25d,
            "2D動畫" to R.string.genre_2d,
            "AI生成" to R.string.genre_ai,
            "MMD" to R.string.genre_mmd,
            "Cosplay" to R.string.genre_cosplay,
        )
        JAVCHU -> listOf(
            "日本AV" to R.string.genre_jav_jp,
            "素人業餘" to R.string.genre_jav_amateur,
            "高清無碼" to R.string.genre_jav_uncensored,
            "AI解碼" to R.string.genre_jav_ai_decensor,
            "國產AV" to R.string.genre_jav_cn,
            "國產素人" to R.string.genre_jav_cn_amateur,
        )
        PORNBEST -> listOf(
            "23" to R.string.genre_pb_jp_uncensored,
            "9" to R.string.genre_pb_cn_sub,
            "25" to R.string.genre_pb_western,
            "82" to R.string.genre_pb_kr_jp,
            "31" to R.string.genre_pb_uniform,
            "78" to R.string.genre_pb_stars,
            "113" to R.string.genre_pb_uncensored_zone,
        )
        HENTAICLUB -> listOf(
            "r15" to R.string.genre_hc_r15,
            "r18" to R.string.genre_hc_r18,
            "r15rand" to R.string.genre_hc_r15_rand,
            "r18rand" to R.string.genre_hc_r18_rand,
        )
        DARADARA -> listOf(
            "Trending" to R.string.genre_dd_trending,
            "Latest" to R.string.genre_dd_latest,
            "Score" to R.string.genre_dd_score,
            "Popular" to R.string.genre_dd_popular,
            "Upcoming" to R.string.genre_dd_upcoming,
        )
    }

    fun searchGenres(): List<Pair<String, Int>> = listOf("" to R.string.genre_all) + quickGenres()

    companion object {
        fun fromId(id: String?): SiteSource =
            entries.firstOrNull { it.id == id } ?: HANIME1
    }
}
