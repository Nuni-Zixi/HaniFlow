package com.haniglass.app.data

import org.jsoup.Jsoup
import org.jsoup.nodes.Document

/**
 * 多站点 HTML 解析器：
 * - PornBest (pornbest.org): 视频卡片、分类/搜索、HLS/MP4 播放流提取；
 * - HentaiClub (hentaiclub.net): Cosplay/写真图集卡片、R15/R18 分类搜索、高清图集列表提取；
 * - DaraDara (daradara.me): 动漫番剧卡片、分类/搜索、详情、剧集与官方账号解析；
 * - Subscribed Artists: 官方关注作者列表解析（Hanime1 / JavChu）。
 */
object MultiSiteParser {

    private val streamUrlRegex = Regex("""https?://[^\s"'<>\\]+(?:\.m3u8|\.mp4)[^\s"'<>\\]*""", RegexOption.IGNORE_CASE)

    // ==================== 1. PornBest (pornbest.org) ====================

    fun parsePornbestHome(html: String, baseUrl: String): HomePageData {
        val doc = Jsoup.parse(html, baseUrl)
        val items = extractPornbestCards(doc)
        val bannerItem = items.firstOrNull()
        val banner = bannerItem?.let {
            HomeBanner(
                title = it.title,
                description = it.artist,
                picUrl = it.coverUrl,
                videoCode = it.videoCode,
            )
        }
        val sections = buildList {
            if (items.isNotEmpty()) {
                add(HomeSection("pb_latest", "最新影片", "23", items.take(18)))
            }
            if (items.size > 18) {
                add(HomeSection("pb_hot", "热门推荐", "9", items.drop(18)))
            }
        }
        return HomePageData(banner = banner, sections = sections, userProfile = null)
    }

    fun parsePornbestSearch(html: String, baseUrl: String, page: Int): SearchResult {
        val doc = Jsoup.parse(html, baseUrl)
        val items = extractPornbestCards(doc)
        val hasNext = doc.selectFirst("a[rel=next], li.page-item:not(.disabled) a[href*=page=${page + 1}]") != null
        val maxPage = if (hasNext) page + 1 else page
        return SearchResult(items = items, maxPage = maxPage, currentPage = page)
    }

    fun parsePornbestDetail(html: String, videoCode: String, baseUrl: String): VideoDetail {
        val doc = Jsoup.parse(html, baseUrl)
        val title = doc.selectFirst("h1, h2, h4.card-title, title")?.text()?.trim()
            ?.substringBefore(" - ")
            ?.takeIf { it.isNotBlank() }
            ?: "Video #$videoCode"
        val cover = doc.selectFirst("video[poster]")?.absUrl("poster")
            ?: doc.selectFirst("meta[property=og:image]")?.attr("content").orEmpty()
        val intro = doc.selectFirst("meta[name=description]")?.attr("content")?.trim()

        val foundUrls = linkedSetOf<String>()
        doc.select("video source[src], video[src]").forEach { el ->
            val u = el.absUrl("src").ifBlank { el.attr("src") }
            if (u.startsWith("http")) foundUrls.add(u)
        }
        streamUrlRegex.findAll(html).forEach { m ->
            val u = m.value.replace("\\/", "/")
            if (!u.contains("thumbnail", ignoreCase = true)) {
                foundUrls.add(u)
            }
        }
        val streams = foundUrls.mapIndexed { idx, url ->
            val isHls = url.contains(".m3u8", ignoreCase = true)
            VideoStream(
                quality = if (isHls) "HD (HLS)" else "MP4 #${idx + 1}",
                height = if (isHls) 1080 else 720,
                url = url,
            )
        }
        val tags = doc.select("a[href^=/c/], a[href^=/t/], a.badge").mapNotNull {
            it.text().trim().takeIf { t -> t.length in 1..20 }
        }.distinct().take(12)
        val related = extractPornbestCards(doc).filterNot { it.videoCode == videoCode }.take(16)

        return VideoDetail(
            videoCode = videoCode,
            title = title,
            chineseTitle = null,
            coverUrl = cover,
            views = null,
            uploadTime = null,
            introduction = intro,
            streams = streams,
            versions = emptyList(),
            currentVersionKey = null,
            tags = tags,
            artist = null,
            playlistTitle = null,
            playlistVideos = emptyList(),
            relatedVideos = related,
            commentCount = 0,
            webPageUrl = "${baseUrl.trimEnd('/')}/$videoCode",
            siteId = SiteSource.PORNBEST.id,
        )
    }

    private fun extractPornbestCards(doc: Document): List<VideoItem> {
        val seen = LinkedHashSet<String>()
        val result = mutableListOf<VideoItem>()
        val cards = doc.select("div.item div.card, div.card")
        cards.forEach { card ->
            val a = card.selectFirst("a[href]") ?: return@forEach
            val href = a.attr("href").trim()
            val code = Regex("""^/?(\d+)$""").find(href)?.groupValues?.getOrNull(1) ?: return@forEach
            if (!seen.add(code)) return@forEach
            val img = card.selectFirst("img")
            val cover = img?.attr("data-src")?.takeIf { it.isNotBlank() }
                ?: img?.absUrl("src")?.takeIf { it.isNotBlank() }
                ?: img?.attr("src").orEmpty()
            val title = card.selectFirst("div.card-body a, .lines a")?.text()?.trim()
                ?.takeIf { it.isNotBlank() }
                ?: img?.attr("alt")?.trim().orEmpty()
            if (title.isBlank()) return@forEach
            val badge = card.selectFirst(".imagelabel .badge, .badge")?.text()?.trim().orEmpty()
            result.add(
                VideoItem(
                    videoCode = code,
                    title = title,
                    coverUrl = cover,
                    artist = badge,
                ),
            )
        }
        return result
    }

    // ==================== 2. HentaiClub (hentaiclub.net) ====================

    fun parseHentaiClubHome(html: String, baseUrl: String): HomePageData {
        val doc = Jsoup.parse(html, baseUrl)
        val items = extractHentaiClubCards(doc)
        val bannerItem = items.firstOrNull()
        val banner = bannerItem?.let {
            HomeBanner(
                title = it.title,
                description = "${it.artist}  ${it.duration}".trim(),
                picUrl = it.coverUrl,
                videoCode = it.videoCode,
            )
        }
        val r15 = items.filter { it.artist.equals("R-15", ignoreCase = true) }
        val r18 = items.filter { it.artist.equals("R-18", ignoreCase = true) }
        val sections = buildList {
            if (items.isNotEmpty()) add(HomeSection("hc_latest", "最新写真图集", "r15", items.take(18)))
            if (r15.isNotEmpty()) add(HomeSection("hc_r15", "R-15 精选", "r15", r15.take(18)))
            if (r18.isNotEmpty()) add(HomeSection("hc_r18", "R-18 精选", "r18", r18.take(18)))
        }
        return HomePageData(banner = banner, sections = sections, userProfile = null)
    }

    fun parseHentaiClubSearch(html: String, baseUrl: String, page: Int): SearchResult {
        val doc = Jsoup.parse(html, baseUrl)
        val items = extractHentaiClubCards(doc)
        val hasNext = doc.selectFirst("a[rel=next], ul.pagination li.active + li a") != null
        return SearchResult(items = items, maxPage = if (hasNext) page + 1 else page, currentPage = page)
    }

    fun parseHentaiClubDetail(html: String, itemCode: String, baseUrl: String): VideoDetail {
        val doc = Jsoup.parse(html, baseUrl)
        val title = doc.selectFirst("h1, h2.post-title, title")?.text()?.trim()
            ?.substringBefore(" - ")
            ?.takeIf { it.isNotBlank() }
            ?: itemCode
        val galleryImages = doc.select("img.post-item-img, div.post-content img, article img")
            .mapNotNull { img ->
                val url = img.attr("data-original").ifBlank { img.attr("data-src") }
                    .ifBlank { img.absUrl("src") }.trim()
                if (url.startsWith("http") &&
                    !url.contains("/static/") &&
                    !url.contains("kubokjcdn") &&
                    !url.contains("catai.wiki")
                ) {
                    url
                } else {
                    null
                }
            }
            .distinct()

        val tags = doc.select("a[href*=/tag/], .post-tags a, .item-sort").mapNotNull {
            it.text().trim().takeIf { t -> t.length in 1..24 }
        }.distinct().take(12)
        val related = extractHentaiClubCards(doc).filterNot { it.videoCode == itemCode }.take(12)
        val intro = "共 ${galleryImages.size} 张高清图片 · 点击或滑动浏览全套图集"

        return VideoDetail(
            videoCode = itemCode,
            title = title,
            chineseTitle = null,
            coverUrl = galleryImages.firstOrNull().orEmpty(),
            views = "${galleryImages.size}P",
            uploadTime = null,
            introduction = intro,
            streams = emptyList(),
            versions = emptyList(),
            currentVersionKey = null,
            tags = tags,
            artist = null,
            playlistTitle = null,
            playlistVideos = emptyList(),
            relatedVideos = related,
            commentCount = 0,
            galleryImages = galleryImages,
            webPageUrl = "${baseUrl.trimEnd('/')}/${itemCode.trimStart('/')}",
            siteId = SiteSource.HENTAICLUB.id,
        )
    }

    private fun extractHentaiClubCards(doc: Document): List<VideoItem> {
        val seen = LinkedHashSet<String>()
        val result = mutableListOf<VideoItem>()
        doc.select("div.item").forEach { item ->
            val a = item.selectFirst("a.tile[href], a[href$=.html]") ?: return@forEach
            val href = a.attr("href").trim().trimStart('/')
            if (!href.matches(Regex("""^(?:r15|r18)/\d+\.html$"""))) return@forEach
            if (!seen.add(href)) return@forEach
            val img = item.selectFirst("img.item-img, img")
            val cover = img?.attr("data-original")?.takeIf { it.startsWith("http") }
                ?: img?.attr("data-src")?.takeIf { it.startsWith("http") }
                ?: img?.absUrl("src").orEmpty()
            val title = item.selectFirst(".item-link-text")?.text()?.trim()
                ?.takeIf { it.isNotBlank() }
                ?: a.text().trim()
            if (title.isBlank()) return@forEach
            val sort = item.selectFirst(".item-sort")?.text()?.trim().orEmpty()
            val count = item.selectFirst(".item-num")?.text()?.trim().orEmpty()
            result.add(
                VideoItem(
                    videoCode = href,
                    title = title,
                    coverUrl = cover,
                    duration = count,
                    artist = sort,
                ),
            )
        }
        return result
    }

    // ==================== 3. DaraDara (daradara.me) ====================

    fun parseDaradaraHome(html: String, baseUrl: String): HomePageData {
        val doc = Jsoup.parse(html, baseUrl)
        val userProfile = parseDaradaraUserProfile(doc)
        val sections = mutableListOf<HomeSection>()
        val allItems = mutableListOf<VideoItem>()

        doc.select("div.home-rows-videos-wrapper, div.media-wrap").forEachIndexed { idx, wrap ->
            val sectionCards = extractDaradaraCards(wrap)
            if (sectionCards.isNotEmpty()) {
                allItems.addAll(sectionCards)
                val title = wrap.previousElementSibling()?.text()?.trim()
                    ?.replace("显示更多", "")
                    ?.replace("顯示更多", "")
                    ?.trim()
                    ?.takeIf { it.length in 2..28 }
                    ?: when (idx) {
                        0 -> "最近流行"
                        1 -> "最新更新"
                        else -> "精选番剧 #${idx + 1}"
                    }
                sections.add(
                    HomeSection(
                        id = "dd_sec_$idx",
                        title = title,
                        genreQuery = if (idx == 0) "Trending" else "Latest",
                        items = sectionCards,
                    ),
                )
            }
        }
        if (sections.isEmpty()) {
            val fallback = extractDaradaraCards(doc.body())
            if (fallback.isNotEmpty()) {
                allItems.addAll(fallback)
                sections.add(HomeSection("dd_all", "热门动漫", "Trending", fallback))
            }
        }
        val first = allItems.firstOrNull()
        val banner = first?.let {
            HomeBanner(title = it.title, description = it.uploadTime, picUrl = it.coverUrl, videoCode = it.videoCode)
        }
        return HomePageData(banner = banner, sections = sections, userProfile = userProfile)
    }

    fun parseDaradaraSearch(html: String, baseUrl: String, page: Int): SearchResult {
        val doc = Jsoup.parse(html, baseUrl)
        val items = extractDaradaraCards(doc.body())
        val hasNext = doc.selectFirst("a[rel=next], ul.pagination li.active + li a") != null
        return SearchResult(items = items, maxPage = if (hasNext) page + 1 else page, currentPage = page)
    }

    fun parseDaradaraDetail(html: String, animeId: String, baseUrl: String): VideoDetail {
        val doc = Jsoup.parse(html, baseUrl)
        val csrf = doc.selectFirst("meta[name=csrf-token]")?.attr("content").orEmpty()
        val rawTitle = doc.selectFirst("h1, div.photo-cover h3, h2, .anime-title, title")?.text()?.trim()
            ?.substringBefore(" - daradara")
            ?.takeIf { it.isNotBlank() }
            ?: "Anime #$animeId"
        val cleanCnTitle = rawTitle
            .substringBefore(" (")
            .substringBefore(" - ")
            .trim()
            .ifBlank { rawTitle }

        // 优先抓取宽屏横幅图，其次高清竖版封面（避免抓到 logo.png）
        val bannerStyleUrl = Regex("""background-image:\s*url\(['"]?(https?://[^'")]+)['"]?\)""", RegexOption.IGNORE_CASE)
            .find(html)?.groupValues?.getOrNull(1)
            ?.takeIf { !it.contains("logo", ignoreCase = true) }
        val photoBanner = doc.selectFirst("div.photo-banner img")?.absUrl("src")
            ?.takeIf { it.startsWith("http") && !it.contains("logo", ignoreCase = true) }
        val ogCover = doc.selectFirst("meta[property=og:image]")?.attr("content")
            ?.takeIf { it.startsWith("http") && !it.contains("logo", ignoreCase = true) }
        val photoCover = doc.selectFirst("div.photo-cover img, img.cover, .anime-cover img")?.absUrl("src")
            ?.takeIf { it.startsWith("http") && !it.contains("logo", ignoreCase = true) }
        val cover = photoBanner ?: bannerStyleUrl ?: ogCover ?: photoCover ?: ""

        val intro = doc.selectFirst(".description, .synopsis, .anime-description, meta[name=description]")
            ?.let { it.text().ifBlank { it.attr("content") } }?.trim()

        val foundStreams = linkedSetOf<String>()
        doc.select("video source[src], video[src]").forEach { el ->
            val u = el.absUrl("src").ifBlank { el.attr("src") }
            if (u.startsWith("http")) foundStreams.add(u)
        }
        streamUrlRegex.findAll(html).forEach { m ->
            foundStreams.add(m.value.replace("\\/", "/"))
        }
        val streams = foundStreams.mapIndexed { idx, url ->
            VideoStream(
                quality = if (url.contains(".m3u8", true)) "HLS" else "Stream #${idx + 1}",
                height = 1080,
                url = url,
            )
        }
        val tags = doc.select("a[href*=genre], a[href*=tag], .genre-tag").mapNotNull {
            it.text().trim().takeIf { t -> t.length in 1..20 }
        }.distinct().take(12)
        val related = extractDaradaraCards(doc.body()).filterNot { it.videoCode == animeId }.take(14)

        return VideoDetail(
            videoCode = animeId,
            title = rawTitle,
            chineseTitle = cleanCnTitle,
            coverUrl = cover,
            views = null,
            uploadTime = null,
            introduction = intro,
            streams = streams,
            versions = emptyList(),
            currentVersionKey = null,
            tags = tags,
            artist = null,
            playlistTitle = null,
            playlistVideos = emptyList(),
            relatedVideos = related,
            commentCount = 0,
            csrfToken = csrf,
            webPageUrl = "${baseUrl.trimEnd('/')}/anime/$animeId",
            siteId = SiteSource.DARADARA.id,
        )
    }

    private fun parseDaradaraUserProfile(doc: Document): UserProfile? {
        val link = doc.selectFirst("a[href*=/user/]") ?: return null
        val uid = Regex("""/user/(\d+)""").find(link.attr("href"))?.groupValues?.getOrNull(1) ?: return null
        val name = link.text().trim().ifBlank { "User #$uid" }
        val avatar = link.selectFirst("img")?.absUrl("src").orEmpty()
        return UserProfile(uid, name, avatar)
    }

    private fun extractDaradaraCards(root: org.jsoup.nodes.Element): List<VideoItem> {
        val seen = LinkedHashSet<String>()
        val result = mutableListOf<VideoItem>()
        root.select("div.media-card").forEach { card ->
            val a = card.selectFirst("a.cover[href*=/anime/], a[href*=/anime/]") ?: return@forEach
            val id = Regex("""/anime/(\d+)""").find(a.attr("href"))?.groupValues?.getOrNull(1) ?: return@forEach
            if (!seen.add(id)) return@forEach
            val cover = card.selectFirst("img")?.absUrl("src").orEmpty()
            val title = card.select("a[href*=/anime/$id]")
                .map { it.text().trim() }
                .firstOrNull { it.isNotBlank() && it != "+" }
                ?: return@forEach
            val airing = card.selectFirst(".airing")?.text()?.trim().orEmpty()
            result.add(
                VideoItem(
                    videoCode = id,
                    title = title,
                    coverUrl = cover,
                    uploadTime = airing,
                ),
            )
        }
        return result
    }

    // ==================== 4. 官方已关注作者列表解析（Hanime1 / JavChu） ====================

    fun parseSubscribedArtists(html: String, baseUrl: String, cdnRewrite: (String) -> String): List<VideoArtist> {
        val doc = Jsoup.parse(html, baseUrl)
        val seen = LinkedHashSet<String>()
        val artists = mutableListOf<VideoArtist>()

        // 1. 优先解析官方订阅栏内独立作者卡片 / 头像按钮
        doc.select("a[href*=search?query=], div.subscribe-artist-item, div.artist-card").forEach { el ->
            val name = el.selectFirst("div, span, h5")?.text()?.trim()
                ?.takeIf { it.isNotBlank() }
                ?: el.text().trim()
            if (name.isBlank() || name.length > 40 || !seen.add(name)) return@forEach
            val avatar = el.selectFirst("img")?.absUrl("src")?.let(cdnRewrite).orEmpty()
            val artistId = el.attr("data-artist-id").ifBlank { "" }
            artists.add(
                VideoArtist(
                    name = name,
                    genre = "",
                    avatarUrl = avatar,
                    artistId = artistId,
                    isSubscribed = true,
                ),
            )
        }

        // 2. 兜底从关注页视频流中聚合出已关注的全部作者名
        if (artists.isEmpty()) {
            val vids = HanimeParser.parseUserVideoList(html, baseUrl, cdnRewrite)
            vids.forEach { v ->
                val name = v.artist.trim()
                if (name.isNotBlank() && seen.add(name)) {
                    artists.add(
                        VideoArtist(
                            name = name,
                            genre = "",
                            avatarUrl = v.coverUrl,
                            artistId = "",
                            isSubscribed = true,
                        ),
                    )
                }
            }
        }
        return artists
    }
}
