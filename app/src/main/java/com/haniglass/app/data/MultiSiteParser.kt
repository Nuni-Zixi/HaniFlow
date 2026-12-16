package com.haniglass.app.data

import org.jsoup.Jsoup
import org.jsoup.nodes.Document

/**
 * 多站点 HTML 解析器：
 * - PornBest (pornbest.org): 视频卡片、分类/搜索、HLS/MP4 播放流提取；
 * - HentaiClub (hentaiclub.net): Cosplay/写真图集卡片、R15/R18 分类搜索、高清图集列表提取；
 * - HentaiCity (hentaicity.com): 动漫视频卡片、分类/搜索、HLS/MP4 播放流、内嵌评论与官方账号解析；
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
                add(HomeSection("pb_latest", "最新影片", "", items.take(18)))
            }
            if (items.size > 18) {
                add(HomeSection("pb_hot", "热门推荐", null, items.drop(18)))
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
        val hlsCount = foundUrls.count { it.contains(".m3u8", ignoreCase = true) }
        val streams = foundUrls.mapIndexed { idx, url ->
            val isHls = url.contains(".m3u8", ignoreCase = true)
            VideoStream(
                // 同名流加序号后缀，避免画质列表重名混淆
                quality = when {
                    isHls && hlsCount > 1 -> "HD (HLS) #${idx + 1}"
                    isHls -> "HD (HLS)"
                    else -> "MP4 #${idx + 1}"
                },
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
            if (items.isNotEmpty()) add(HomeSection("hc_latest", "最新写真图集", "", items.take(18)))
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

    // ==================== 3. HentaiCity (hentaicity.com) ====================
    // videoCode 统一编码为 "{slug}-{id}"，详情页 URL 可直接拼为 /video/{videoCode}.html；
    // 卡片链接有两种形态：/click/video/{id}/{slug} 与 /click/{n}-{m}/video/{slug}-{id}.html。

    private val cityClickVideoRegex = Regex("""/click/video/([A-Za-z0-9]+)/([a-z0-9][a-z0-9-]*)""")
    private val cityClickPagedRegex = Regex("""/click/\d+-\d+/video/([a-z0-9][a-z0-9-]*)-([A-Za-z0-9]+)\.html""")

    fun parseHentaiCityHome(html: String, baseUrl: String): HomePageData {
        val doc = Jsoup.parse(html, baseUrl)
        val userProfile = parseHentaiCityUserProfile(doc)
        val sections = mutableListOf<HomeSection>()
        val allItems = mutableListOf<VideoItem>()

        // 首页按 <h2> 分区（New Hentai Releases / Most Popular Videos / Recent Videos），
        // 图集（Manga）与分类/角色分区无视频卡片，extractHentaiCityCards 会自然跳过。
        doc.select("h2").forEach { heading ->
            val rawTitle = heading.text().trim()
            val (title, genreQuery) = when (rawTitle) {
                "New Hentai Releases" -> "最新发布" to "all-recent"
                "Most Popular Videos" -> "最受欢迎" to "all-popular"
                "Recent Videos" -> "最近更新" to "all-recent"
                else -> return@forEach
            }
            var sibling = heading.nextElementSibling()
            while (sibling != null && !sibling.hasClass("thumb-list")) {
                sibling = sibling.nextElementSibling()
            }
            val cards = sibling?.let { extractHentaiCityCards(it) }.orEmpty()
            if (cards.isNotEmpty()) {
                allItems.addAll(cards)
                sections.add(
                    HomeSection(
                        id = "city_sec_${sections.size}",
                        title = title,
                        genreQuery = genreQuery,
                        items = cards,
                    ),
                )
            }
        }
        if (sections.isEmpty()) {
            val fallback = extractHentaiCityCards(doc.body())
            if (fallback.isNotEmpty()) {
                allItems.addAll(fallback)
                sections.add(HomeSection("city_all", "热门动漫", "all-popular", fallback))
            }
        }
        val first = allItems.firstOrNull()
        val banner = first?.let {
            HomeBanner(title = it.title, description = it.artist, picUrl = it.coverUrl, videoCode = it.videoCode)
        }
        return HomePageData(banner = banner, sections = sections, userProfile = userProfile)
    }

    fun parseHentaiCitySearch(html: String, baseUrl: String, page: Int): SearchResult {
        val doc = Jsoup.parse(html, baseUrl)
        val items = extractHentaiCityCards(doc.body())
        // 样本页分页区自带总页数 <span id="maxpage" class="total_pages">18</span>，优先取它；
        // 从链接猜页码会被 ALL/HD 切换链接（?min_width=1280）或纯数字关键词路径误导。
        val declaredMax = doc.selectFirst("#maxpage, .total_pages")?.text()?.trim()?.toIntOrNull()
        val maxPage = declaredMax?.coerceAtLeast(page)
            ?: doc.select(".pagination a[href]").mapNotNull { a ->
                Regex("""(?:/(\d+)/?|[-_](\d+)\.html)(?:\?.*)?$""")
                    .find(a.attr("href").trim())
                    ?.let { it.groupValues[1].ifBlank { it.groupValues[2] }.toIntOrNull() }
            }.maxOrNull()?.coerceAtLeast(page)
            ?: page
        return SearchResult(items = items, maxPage = maxPage, currentPage = page)
    }

    fun parseHentaiCityDetail(html: String, videoCode: String, baseUrl: String): VideoDetail {
        val doc = Jsoup.parse(html, baseUrl)
        val title = doc.selectFirst("h1")?.text()?.trim()?.takeIf { it.isNotBlank() }
            ?: doc.selectFirst("meta[property=og:title]")?.attr("content")?.trim()
            ?: doc.title().substringBefore(" - Hentai City").trim().ifBlank { videoCode }
        val cover = doc.selectFirst("video[poster]")?.absUrl("poster")?.takeIf { it.startsWith("http") }
            ?: doc.selectFirst("meta[property=og:image]")?.attr("content").orEmpty()
        val intro = doc.selectFirst("meta[property=og:description]")?.attr("content")?.trim()
            ?: doc.selectFirst("meta[name=description]")?.attr("content")?.trim()

        // JSON-LD VideoObject：上传者 / 上传日期 / 播放量
        val author = Regex(""""author"\s*:\s*"([^"]+)"""").find(html)?.groupValues?.getOrNull(1)
        val uploadTime = Regex(""""uploadDate"\s*:\s*"(\d{4}-\d{2}-\d{2})""").find(html)?.groupValues?.getOrNull(1)
        val views = Regex(""""userInteractionCount"\s*:\s*(\d+)""").find(html)?.groupValues?.getOrNull(1)

        // 播放流：签名 HLS master（含 mobile/480p/720p/1080p 自适应档位，约 2 小时有效，
        // 每次进入播放页重新拉取详情即刷新签名）+ 直链 MP4（下载/兜底播放）。
        val streams = mutableListOf<VideoStream>()
        val hlsUrl = doc.select("video source[src]").map { it.absUrl("src").ifBlank { it.attr("src") } }
            .firstOrNull { it.contains(".m3u8", ignoreCase = true) }
            ?: streamUrlRegex.findAll(html).map { it.value.replace("\\/", "/") }
                .firstOrNull { it.contains(".m3u8", ignoreCase = true) }
        if (!hlsUrl.isNullOrBlank()) {
            streams.add(VideoStream(quality = "1080P (HLS)", height = 1080, url = hlsUrl))
        }
        val mp4Urls = linkedSetOf<String>()
        doc.select("video[src]").forEach { el ->
            val u = el.absUrl("src").ifBlank { el.attr("src") }
            if (u.startsWith("http") && u.contains(".mp4", ignoreCase = true)) mp4Urls.add(u)
        }
        streamUrlRegex.findAll(html).forEach { m ->
            val u = m.value.replace("\\/", "/")
            if (u.contains(".mp4", ignoreCase = true) &&
                !u.contains("trailer", ignoreCase = true) &&
                !u.contains("preview", ignoreCase = true)
            ) {
                mp4Urls.add(u)
            }
        }
        mp4Urls.forEachIndexed { idx, url ->
            val label = if (mp4Urls.size > 1) "MP4 #${idx + 1}" else "MP4"
            streams.add(VideoStream(quality = label, height = 480, url = url))
        }

        val tags = doc.select("a[href*=/tags/video/]").mapNotNull {
            it.text().trim().takeIf { t -> t.length in 1..30 }
        }.distinct().take(12)
        val related = extractHentaiCityCards(doc.body()).filterNot { it.videoCode == videoCode }.take(14)
        val commentCount = Regex("""Comments\s*\((\d+)\)""").find(html)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0

        return VideoDetail(
            videoCode = videoCode,
            title = title,
            chineseTitle = null,
            coverUrl = cover,
            views = views,
            uploadTime = uploadTime,
            introduction = listOfNotNull(
                author?.takeIf { it.isNotBlank() }?.let { "Uploaded by $it" },
                intro?.takeIf { it.isNotBlank() },
            ).joinToString("\n").ifBlank { null },
            streams = streams,
            versions = emptyList(),
            currentVersionKey = null,
            tags = tags,
            artist = null, // 上传者无可订阅的作者主页接口，不展示订阅入口
            playlistTitle = null,
            playlistVideos = emptyList(),
            relatedVideos = related,
            commentCount = commentCount,
            webPageUrl = "${baseUrl.trimEnd('/')}/video/$videoCode.html",
            siteId = SiteSource.HENTAICITY.id,
        )
    }

    /**
     * 详情页内嵌评论列表（#comments .comment）：只读解析，站内发帖需登录后走网页端，
     * App 内不提供发帖入口。
     */
    fun parseHentaiCityComments(html: String, baseUrl: String): CommentsPage {
        val doc = Jsoup.parse(html, baseUrl)
        val comments = doc.select("#comments div.comment").mapIndexedNotNull { idx, el ->
            val authorLink = el.selectFirst("a[href*=/profile/]")
            val author = authorLink?.text()?.trim()?.takeIf { it.isNotBlank() }
                ?: authorLink?.attr("href")?.substringAfter("/profile/")?.trim('/')?.takeIf { it.isNotBlank() }
                ?: return@mapIndexedNotNull null
            val avatar = el.selectFirst("img.ubox-img, img")?.absUrl("src").orEmpty()
            val header = el.selectFirst(".comment-hd")?.text()?.trim().orEmpty()
            val date = header.substringAfter(" on ", "").trim()
            val body = el.clone().apply {
                select(".comment-hd, .reportcomment, a[href*=javascript], img").remove()
            }.text().trim()
            if (body.isBlank()) return@mapIndexedNotNull null
            val id = Regex("""reportcomment\('([^']+)'\)""").find(el.html())?.groupValues?.getOrNull(1)
                ?: "city_comment_$idx"
            VideoComment(
                id = id,
                author = author,
                avatarUrl = avatar,
                date = date,
                content = body,
                likes = 0,
            )
        }
        return CommentsPage(comments = comments, hasMore = false, nextOffset = null)
    }

    private fun parseHentaiCityUserProfile(doc: Document): UserProfile? {
        // 仅当页面出现登出入口时才认定已登录，避免把评论者/推荐用户的 profile 链接误认成本人
        val loggedIn = doc.selectFirst("a[href*=/logout], a[href*=logout]") != null ||
            doc.select("a").any { it.text().trim().equals("Logout", ignoreCase = true) }
        if (!loggedIn) return null
        val link = doc.selectFirst("a[href*=/profile/]") ?: return null
        val username = link.attr("href").substringAfter("/profile/").trim('/').substringBefore('/')
            .takeIf { it.isNotBlank() } ?: return null
        val avatar = link.selectFirst("img")?.absUrl("src").orEmpty()
        return UserProfile(username, username, avatar)
    }

    private fun extractHentaiCityCards(root: org.jsoup.nodes.Element): List<VideoItem> {
        val seen = LinkedHashSet<String>()
        val result = mutableListOf<VideoItem>()
        root.select("div.item").forEach { card ->
            val anchor = card.selectFirst("a.thumb-img[href], a.video-title[href]") ?: return@forEach
            val href = anchor.attr("href").trim()
            val code = cityClickPagedRegex.find(href)?.let { "${it.groupValues[1]}-${it.groupValues[2]}" }
                ?: cityClickVideoRegex.find(href)?.let { "${it.groupValues[2]}-${it.groupValues[1]}" }
                ?: return@forEach
            if (!seen.add(code)) return@forEach
            val img = card.selectFirst("img")
            val cover = img?.absUrl("src")?.takeIf { it.startsWith("http") }
                ?: img?.attr("src").orEmpty()
            val title = card.selectFirst("a.video-title")?.text()?.trim()?.takeIf { it.isNotBlank() }
                ?: img?.attr("alt")?.trim().orEmpty()
            if (title.isBlank()) return@forEach
            val duration = card.selectFirst("span.time")?.text()?.trim().orEmpty()
            val infoTexts = card.select("div.info span").map { it.text().trim() }
            val rating = infoTexts.firstOrNull { it.endsWith("%") }.orEmpty()
            val views = infoTexts.firstOrNull { it.matches(Regex("""\d[\d,]*""")) }.orEmpty()
            result.add(
                VideoItem(
                    videoCode = code,
                    title = title,
                    coverUrl = cover,
                    duration = duration,
                    views = views,
                    artist = if (rating.isNotBlank()) "★ $rating" else "",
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
