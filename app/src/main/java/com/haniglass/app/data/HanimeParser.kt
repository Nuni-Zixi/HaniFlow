package com.haniglass.app.data

import org.json.JSONArray
import org.json.JSONObject
import org.jsoup.Jsoup
import org.jsoup.nodes.Comment
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.select.NodeVisitor

/**
 * hanime1.me HTML DOM 解析器（对齐 2026 站内页面结构，参考 Han1meViewer）。
 */
object HanimeParser {

    private val videoCodeRegex = Regex("""watch\?v=(\d+)""")
    private val videoSourceRegex = Regex("""const\s+source\s*=\s*'([^']+)'""")
    private val viewAndDateRegex = Regex("""(觀看次數|观看次数)：(.+?次)\s*(\d{4}-\d{2}-\d{2})""")
    private val playbackVersionsRegex = Regex(
        """\bvar\s+playbackVersions\s*=\s*(\[.*?])\s*;""",
        RegexOption.DOT_MATCHES_ALL,
    )
    private val activeVersionKeyRegex = Regex("\\bvar\\s+activeKey\\s*=\\s*\"([^\"]*)\"")
    private val resolutionInUrlRegex = Regex("""-(\d+)p\.""", RegexOption.IGNORE_CASE)
    private val skipPageRegex = Regex("""validateNumberInput\(this,\s*\d+,\s*(\d+)\)""")

    private fun String?.toVideoCode(): String? {
        if (this.isNullOrBlank()) return null
        return videoCodeRegex.find(this)?.groupValues?.getOrNull(1)
    }

    fun parseHomePage(
        html: String,
        baseUrl: String,
        cdnRewrite: (String) -> String,
        site: SiteSource = SiteSource.HANIME1,
    ): HomePageData {
        val doc = Jsoup.parse(html, baseUrl)
        val body = doc.body()

        // 0. 官方登录用户信息（若已登录）
        val userModal = body.selectFirst("div#user-modal-dp-wrapper")
        val avatarUrl = userModal?.selectFirst("img")?.absUrl("src")?.let(cdnRewrite).orEmpty()
        val username = userModal?.getElementById("user-modal-name")?.text()?.trim().orEmpty()
        val userTriggerHref = body.getElementById("user-modal-trigger")?.attr("href").orEmpty()
        val userId = Regex("""/user/(\d+)""").find(userTriggerHref)?.groupValues?.getOrNull(1).orEmpty()
        val userProfile = if (userId.isNotBlank() && username.isNotBlank() && !userTriggerHref.contains("/login")) {
            UserProfile(userId = userId, username = username, avatarUrl = avatarUrl)
        } else {
            null
        }

        // 1. 头图 Banner
        val bannerWrapper = body.selectFirst("div#home-banner-wrapper")
        val bannerImgHolder = bannerWrapper?.previousElementSibling()
        val bannerTitle = bannerImgHolder?.selectFirst("img")?.attr("alt")?.trim()
        val bannerPic = bannerImgHolder?.select("img")?.let { imgs ->
            (imgs.getOrNull(1)?.absUrl("src")?.ifBlank { null }
                ?: imgs.getOrNull(0)?.absUrl("src")?.ifBlank { null })
        }?.let(cdnRewrite)
        val bannerDesc = bannerWrapper?.selectFirst("h4")?.ownText()?.trim().orEmpty()

        var bannerCode = body.select("script")
            .firstOrNull { it.data().contains("watch?v=") }
            ?.data()
            ?.let { videoCodeRegex.find(it)?.groupValues?.getOrNull(1) }

        if (bannerCode == null && bannerWrapper != null) {
            bannerWrapper.traverse(object : NodeVisitor {
                override fun head(node: Node, depth: Int) {
                    if (node is Comment && bannerCode == null) {
                        bannerCode = node.data.toVideoCode()
                    }
                }

                override fun tail(node: Node, depth: Int) = Unit
            })
        }

        val banner = if (!bannerTitle.isNullOrBlank() && !bannerPic.isNullOrBlank()) {
            HomeBanner(
                title = bannerTitle,
                description = bannerDesc,
                picUrl = bannerPic,
                videoCode = bannerCode,
            )
        } else {
            null
        }

        // 2. 首页各分区行
        val rows = body.select("div#home-rows-wrapper > div")
        val sectionDefs = listOf(
            Triple(0, "最新上市", ""),
            Triple(1, "最新上传", "裏番"),
            Triple(2, "里番精选", "裏番"),
            Triple(3, "泡面番", "泡麵番"),
            Triple(5, "Motion Anime", "Motion Anime"),
            Triple(6, "3DCG", "3DCG"),
            Triple(7, "2.5D", "2.5D"),
            Triple(8, "2D 动画", "2D動畫"),
            Triple(10, "AI 生成", "AI生成"),
            Triple(11, "MMD", "MMD"),
            Triple(12, "Cosplay", "Cosplay"),
            Triple(13, "大家在看", ""),
        )

        val sections = mutableListOf<HomeSection>()
        if (site == SiteSource.JAVCHU) {
            // JavChu 与 Hanime1 共用模板但分区完全不同：标题与「更多」目标必须从 DOM 本身解析，
            // 绝不能套用下方 Hanime1 的硬编码分区表（genre 发错站词表必然搜出空结果）。
            rows.forEachIndexed { index, rowEl ->
                val items = extractHorizontalCards(rowEl, cdnRewrite)
                if (items.isEmpty()) return@forEachIndexed
                // 分区「更多」链接形如 search?genre=日本AV（或带 query/sort），直接取站内参数
                val moreLink = rowEl.select("a[href*=search]").firstOrNull { a ->
                    a.attr("href").contains("genre=") || a.attr("href").contains("query=")
                }
                val genre = moreLink?.attr("href")?.let { href ->
                    Regex("[?&]genre=([^&#]+)").find(href)?.groupValues?.getOrNull(1)
                        ?.let { java.net.URLDecoder.decode(it, "UTF-8") }
                }?.takeIf { it.isNotBlank() }
                val heading = rowEl.select("h1, h2, h3, h4, h5, .home-rows-title, .section-title")
                    .firstOrNull { el ->
                        val t = el.text().trim()
                        // 排除卡片标题（位于 watch 链接内或过长），只取分区标题
                        t.isNotBlank() && t.length <= 30 &&
                            el.parents().none { it.tagName() == "a" && it.attr("href").contains("watch") }
                    }
                    ?.text()?.trim()
                val title = heading?.takeIf { it.isNotBlank() }
                    ?: genre
                    ?: return@forEachIndexed
                sections.add(
                    HomeSection(
                        id = "javchu_row_$index",
                        title = title,
                        // 解析不到站内 genre 时不展示「更多」，避免点进空结果页
                        genreQuery = genre,
                        items = items,
                    ),
                )
            }
        }
        for ((index, title, genre) in if (site == SiteSource.JAVCHU) emptyList() else sectionDefs) {
            val rowEl = rows.getOrNull(index) ?: continue
            val items = extractHorizontalCards(rowEl, cdnRewrite)
            if (items.isNotEmpty()) {
                sections.add(
                    HomeSection(
                        id = "row_$index",
                        title = title,
                        genreQuery = genre.ifBlank { null },
                        items = items,
                    ),
                )
            }
        }

        // 兜底：若页面改版导致按索引未命中，直接遍历所有含视频卡片的分块
        if (sections.isEmpty()) {
            val allCards = extractHorizontalCards(body, cdnRewrite)
            if (allCards.isNotEmpty()) {
                sections.add(
                    HomeSection(
                        id = "fallback_all",
                        title = "热门推荐",
                        genreQuery = null,
                        items = allCards,
                    ),
                )
            }
        }

        return HomePageData(banner = banner, sections = sections, userProfile = userProfile)
    }

    fun parseSearchResult(
        html: String,
        baseUrl: String,
        page: Int,
        cdnRewrite: (String) -> String,
    ): SearchResult {
        val body = Jsoup.parse(html, baseUrl).body()
        val maxPage = parseSearchMaxPage(body)

        val normalContainer = body.getElementsByClass("content-padding-new").firstOrNull()
        val simplifiedContainer = body.getElementsByClass("home-rows-videos-wrapper").firstOrNull()

        val items = when {
            normalContainer != null -> extractHorizontalCards(normalContainer, cdnRewrite)
            simplifiedContainer != null -> extractSimplifiedCards(simplifiedContainer, cdnRewrite)
            else -> extractHorizontalCards(body, cdnRewrite)
        }

        return SearchResult(
            items = items,
            maxPage = maxPage,
            currentPage = page,
        )
    }

    fun parseVideoDetail(
        html: String,
        videoCode: String,
        baseUrl: String,
        cdnRewrite: (String) -> String,
    ): VideoDetail {
        val doc = Jsoup.parse(html, baseUrl)
        val body = doc.body()

        val csrfToken = doc.selectFirst("meta[name=csrf-token]")?.attr("content")?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: body.selectFirst("input[name=_token]")?.attr("value")?.trim().orEmpty()

        val title = body.getElementById("shareBtn-title")?.text()?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: body.selectFirst("h3")?.text()?.trim()
            ?: "Video #$videoCode"

        val detailWrapper = body.selectFirst("div.video-details-wrapper")
        val captionEl = detailWrapper?.selectFirst("div[class^=video-caption-text]")
        val chineseTitle = captionEl?.previousElementSibling()?.text()?.trim()?.takeIf { it.isNotBlank() }
        val introduction = captionEl?.text()?.trim()?.takeIf { it.isNotBlank() }
            ?: chineseTitle?.takeIf { it != title }
            ?: doc.selectFirst("meta[name=description]")?.attr("content")?.trim()?.takeIf { it.isNotBlank() }

        val viewsAndDateText = detailWrapper?.selectFirst("div > div > div")?.text().orEmpty()
        val match = viewAndDateRegex.find(viewsAndDateText)
        val views = match?.groupValues?.getOrNull(2)?.trim()
        val uploadTime = match?.groupValues?.getOrNull(3)?.trim()

        // 标签
        val tags = body.getElementsByClass("single-video-tag").mapNotNull { tagEl ->
            val a = tagEl.selectFirst("a[href]") ?: return@mapNotNull null
            a.text().substringBefore(" (").removePrefix("#").trim().takeIf { it.isNotBlank() }
        }.distinct()

        // 播放流（<video id="player"><source>）
        val videoEl = body.selectFirst("video#player")
        val coverUrl = videoEl?.absUrl("poster")?.let(cdnRewrite).orEmpty()
        val streamMap = linkedMapOf<Int, VideoStream>()

        videoEl?.select("source")?.forEach { source ->
            val src = source.absUrl("src").ifBlank { source.attr("src") }
            if (src.isBlank()) return@forEach
            val labelRaw = source.attr("size").ifBlank { source.attr("label") }
            val (height, qualityLabel) = normalizeQuality(labelRaw, src)
            streamMap[height] = VideoStream(
                quality = qualityLabel,
                height = height,
                url = cdnRewrite(src),
            )
        }

        // 脚本内 const source = '...' 兜底
        if (streamMap.isEmpty()) {
            val wrapper = body.selectFirst("div#player-div-wrapper") ?: body
            for (script in wrapper.select("script")) {
                val found = videoSourceRegex.find(script.data())?.groupValues?.getOrNull(1)
                if (!found.isNullOrBlank()) {
                    val (h, q) = normalizeQuality(null, found)
                    streamMap[h] = VideoStream(q, h, cdnRewrite(found))
                    break
                }
            }
        }

        val streams = streamMap.values.sortedByDescending { it.height }

        // 多版本（如通常版 / 无修版）
        val (versions, activeVersionKey) = parsePlaybackVersions(body, cdnRewrite)

        // 作者信息 + 订阅状态
        val artistAvatar = body
            .selectFirst("div.video-details-wrapper img[style*='border-radius: 50%']")
            ?.absUrl("src")
            ?.let(cdnRewrite)
            .orEmpty()
        val artistNameEl = body.getElementById("video-artist-name")
        val artistName = artistNameEl?.text()?.trim()
        val artistGenre = artistNameEl?.nextElementSibling()?.text()?.trim().orEmpty()
        val artistId = body.selectFirst("input[name=subscribe-artist-id]")?.attr("value")?.trim().orEmpty()
        val isSubscribed = body.selectFirst("input[name=subscribe-status]")?.attr("value")?.trim() == "1"
        val artist = if (!artistName.isNullOrBlank()) {
            VideoArtist(
                name = artistName,
                genre = artistGenre,
                avatarUrl = artistAvatar,
                artistId = artistId,
                isSubscribed = isSubscribed,
            )
        } else {
            null
        }

        // 点赞 / 稍后再看 / 自定义播放列表状态
        val isLiked = body.selectFirst("input[name=like-status]")?.attr("value")?.trim() == "1"
        val likeCount = body.selectFirst("input[name=likes-count]")?.attr("value")?.trim()?.toIntOrNull() ?: 0
        val wlInput = body.selectFirst("input#WL, input[name=WL], input[value=WL]")
        val isWatchLater = wlInput?.hasAttr("checked") == true
        val userPlaylistsOnWatch = body.select("input.playlist-checkbox, #playlist-modal input[type=checkbox]")
            .mapNotNull { inp ->
                val code = inp.attr("id").ifBlank { inp.attr("value") }.trim()
                if (code.isBlank() || code == "WL") return@mapNotNull null
                val labelText = inp.parent()?.text()?.trim()
                    ?: inp.nextElementSibling()?.text()?.trim()
                    ?: code
                WatchPlaylistOption(
                    listCode = code,
                    title = labelText.ifBlank { code },
                    isChecked = inp.hasAttr("checked"),
                )
            }
            .distinctBy { it.listCode }

        // 系列播放列表
        val playlistWrapper = body.selectFirst("div.video-playlist-wrapper, div#video-playlist-wrapper")
        val playlistTitle = playlistWrapper?.selectFirst("#playlist-top-block h4 a, div > div > h4")?.text()?.trim()
        val playlistVideos = parsePlaylistVideos(playlistWrapper, cdnRewrite)

        // 相关推荐
        val relatedContainer = body.getElementById("related-tabcontent")
        val relatedVideos = if (relatedContainer != null) {
            val normalRelated = extractHorizontalCards(relatedContainer, cdnRewrite)
            if (normalRelated.isNotEmpty()) {
                normalRelated
            } else {
                extractSimplifiedCards(relatedContainer, cdnRewrite)
            }
        } else {
            emptyList()
        }

        val commentCount = body.selectFirst("#tab-comments-count")?.text()?.trim()?.toIntOrNull() ?: 0

        return VideoDetail(
            videoCode = videoCode,
            title = title,
            chineseTitle = chineseTitle,
            coverUrl = coverUrl,
            views = views,
            uploadTime = uploadTime,
            introduction = introduction,
            streams = streams,
            versions = versions,
            currentVersionKey = activeVersionKey,
            tags = tags,
            artist = artist,
            playlistTitle = playlistTitle,
            playlistVideos = playlistVideos,
            relatedVideos = relatedVideos,
            commentCount = commentCount,
            csrfToken = csrfToken,
            isLiked = isLiked,
            likeCount = likeCount,
            isWatchLater = isWatchLater,
            userPlaylistsOnWatch = userPlaylistsOnWatch,
        )
    }

    /**
     * 修复评论区解析（对齐 hanime1.me 2025-11 改版结构）：
     * - 首屏 `comments` JSON 字段内 `#comment-start` 包含全部 `div.comment-item-block`；
     * - 每条评论内 `.comment-index-text[0]` 为作者+日期，`.comment-index-text[1]` 为正文；
     * - 翻页请求 `offset` 返回 `{items_html, has_more, next_offset}`。
     */
    fun parseComments(jsonBody: String, baseUrl: String, isPaged: Boolean = false): CommentsPage {
        val json = runCatching { JSONObject(jsonBody) }.getOrNull()
        val html = when {
            json == null -> jsonBody
            isPaged -> json.optString("items_html").ifBlank { json.optString("comments") }
            else -> json.optString("comments").ifBlank { json.optString("items_html") }
        }
        if (html.isBlank()) return CommentsPage(emptyList(), hasMore = false, nextOffset = null)

        val body = Jsoup.parse(html, baseUrl).body()
        val root = body.getElementById("comment-start") ?: body

        val blocks: List<Element> = root.getElementsByClass("comment-item-block")
            .takeIf { it.isNotEmpty() }
            ?: root.children().chunked(4).map { group ->
                Element("div").apply { group.forEach { appendChild(it.clone()) } }
            }

        val result = mutableListOf<VideoComment>()
        blocks.forEachIndexed { idx, block ->
            val texts = block.getElementsByClass("comment-index-text")
            val header = texts.getOrNull(0)
            val content = texts.getOrNull(1)?.text()?.trim()
                ?: block.selectFirst("p.comment-text")?.text()?.trim()
                ?: return@forEachIndexed
            if (content.isBlank()) return@forEachIndexed

            val author = header?.selectFirst("a")?.ownText()?.trim()?.takeIf { it.isNotBlank() }
                ?: header?.selectFirst("a")?.text()?.trim()?.takeIf { it.isNotBlank() }
                ?: "Anonymous"
            val date = header?.selectFirst("span")?.ownText()?.trim().orEmpty()
            val avatar = block.selectFirst("img")?.absUrl("src").orEmpty()
            val likes = block.getElementById("comment-like-form-wrapper")
                ?.select("span[style]")?.getOrNull(1)?.text()?.trim()?.toIntOrNull() ?: 0
            val replyText = block.select("div.load-replies-btn").text()
            val replyCount = Regex("""\d+""").find(replyText)?.value?.toIntOrNull() ?: 0
            val id = block.attr("data-comment-id").ifBlank { "c_${idx}_${author.hashCode()}" }

            result.add(
                VideoComment(
                    id = id,
                    author = author,
                    avatarUrl = avatar,
                    date = date,
                    content = content,
                    likes = likes,
                    replyCount = replyCount,
                ),
            )
        }

        val hasMore: Boolean
        val nextOffset: Int?
        if (isPaged && json != null) {
            hasMore = json.optBoolean("has_more", false)
            nextOffset = json.optInt("next_offset", -1).takeIf { it >= 0 }
        } else {
            val sentinel = body.getElementById("comment-scroll-sentinel")
            hasMore = sentinel?.attr("data-has-more") == "1"
            nextOffset = sentinel?.attr("data-next-offset")?.toIntOrNull()
        }

        return CommentsPage(comments = result, hasMore = hasMore, nextOffset = nextOffset)
    }

    /**
     * 解析官方用户列表（云端喜欢 / 稍后观看 / 播放列表详情）。
     */
    fun parseUserVideoList(
        html: String,
        baseUrl: String,
        cdnRewrite: (String) -> String,
    ): List<VideoItem> {
        val body = Jsoup.parse(html, baseUrl).body()
        val container = body.getElementsByClass("playlist-video-list").firstOrNull()
            ?: body.getElementsByClass("horizontal-row").firstOrNull()
            ?: body
        val cards = container.select("div[class^=user-tab-item-wrapper], div[class^=horizontal-card]")
        val list = mutableListOf<VideoItem>()
        val seen = HashSet<String>()
        cards.forEach { card ->
            val title = card.selectFirst("div.title, h4.video-title")?.text()?.trim() ?: return@forEach
            val cover = card.selectFirst("img")?.let { img ->
                img.absUrl("src").ifBlank { img.attr("src") }
            }?.takeIf { it.isNotBlank() }?.let(cdnRewrite) ?: return@forEach
            val code = card.selectFirst("a")?.absUrl("href")?.toVideoCode()
                ?: card.selectFirst("a")?.attr("href")?.toVideoCode()
                ?: return@forEach
            if (!seen.add(code)) return@forEach
            val thumb = card.selectFirst("div[class^=thumb-container]")
            val duration = thumb?.selectFirst("div[class^=duration]")?.text()?.trim().orEmpty()
            val views = thumb?.select("div[class^=stat-item]")?.getOrNull(1)?.text()?.trim().orEmpty()
            val artist = card.selectFirst("div.subtitle a, div.subtitle")?.text()?.trim().orEmpty()
            list.add(
                VideoItem(
                    videoCode = code,
                    title = title,
                    coverUrl = cover,
                    duration = duration,
                    views = views,
                    artist = artist,
                ),
            )
        }
        return list
    }

    /**
     * 解析官方自定义播放列表（user/{uid}/playlists）。
     */
    fun parseUserPlaylists(
        html: String,
        baseUrl: String,
        cdnRewrite: (String) -> String,
    ): List<UserPlaylist> {
        val body = Jsoup.parse(html, baseUrl).body()
        return body.getElementsByClass("user-tab-item-wrapper").mapNotNull { item ->
            val listCode = item.selectFirst("a.video-link")?.absUrl("href")?.substringAfter('=')
                ?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val title = item.selectFirst("div.title")?.ownText()?.trim()?.takeIf { it.isNotBlank() }
                ?: return@mapNotNull null
            val total = item.selectFirst("div.stat-item")?.text()?.filter { it.isDigit() }?.toIntOrNull() ?: 0
            val cover = item.selectFirst("img.main-thumb")?.absUrl("src")?.let(cdnRewrite).orEmpty()
            UserPlaylist(listCode = listCode, title = title, count = total, coverUrl = cover)
        }
    }

    private fun extractHorizontalCards(
        root: Element,
        cdnRewrite: (String) -> String,
    ): List<VideoItem> {
        val list = mutableListOf<VideoItem>()
        val seen = HashSet<String>()
        root.select("div[class^=horizontal-card]").forEach { card ->
            val title = card.selectFirst("div.title, h4.video-title")?.text()?.trim()
                ?: return@forEach
            val cover = card.selectFirst("img")?.let { img ->
                img.absUrl("src").ifBlank { img.attr("data-src") }
            }?.takeIf { it.isNotBlank() }?.let(cdnRewrite) ?: return@forEach
            val code = card.selectFirst("a")?.absUrl("href")?.toVideoCode()
                ?: card.selectFirst("a")?.attr("href")?.toVideoCode()
                ?: return@forEach
            if (!seen.add(code)) return@forEach

            val thumb = card.selectFirst("div[class^=thumb-container]")
            val duration = thumb?.selectFirst("div[class^=duration]")?.text()?.trim().orEmpty()
            val views = thumb?.select("div[class^=stat-item]")?.getOrNull(1)?.text()?.trim().orEmpty()
            val subtitleEl = card.selectFirst("div.subtitle, div.video-meta-data")
            val subText = subtitleEl?.text()?.trim().orEmpty()
            val (artist, uploadTime) = if (subText.contains("•")) {
                val parts = subText.split("•").map { it.trim() }
                parts.getOrElse(0) { "" } to parts.getOrElse(1) { "" }
            } else {
                (subtitleEl?.selectFirst("a")?.text()?.trim().orEmpty()) to
                    (subtitleEl?.selectFirst("span.subtitle-time, span")?.text()?.trim().orEmpty())
            }
            list.add(
                VideoItem(
                    videoCode = code,
                    title = title,
                    coverUrl = cover,
                    duration = duration,
                    views = views,
                    artist = artist,
                    uploadTime = uploadTime,
                    isSimplified = false,
                ),
            )
        }
        return list
    }

    private fun extractSimplifiedCards(
        root: Element,
        cdnRewrite: (String) -> String,
    ): List<VideoItem> {
        val list = mutableListOf<VideoItem>()
        val seen = HashSet<String>()
        root.select("a[href*='watch?v=']").forEach { a ->
            val code = a.absUrl("href").toVideoCode() ?: a.attr("href").toVideoCode() ?: return@forEach
            if (!seen.add(code)) return@forEach
            val cover = a.selectFirst("img")?.let { img ->
                img.absUrl("src").ifBlank { img.attr("src") }
            }?.takeIf { it.isNotBlank() }?.let(cdnRewrite) ?: return@forEach
            val title = a.selectFirst("div.home-rows-videos-title, div[class$=title]")?.text()?.trim()
                ?: a.selectFirst("img")?.attr("alt")?.trim()
                ?: return@forEach
            val date = a.selectFirst("div.video-card-inner > div.hidden-xs")?.text()?.trim().orEmpty()
            list.add(
                VideoItem(
                    videoCode = code,
                    title = title,
                    coverUrl = cover,
                    uploadTime = date,
                    isSimplified = true,
                ),
            )
        }
        return list
    }

    private fun parsePlaylistVideos(
        playlistWrapper: Element?,
        cdnRewrite: (String) -> String,
    ): List<VideoItem> {
        val scroll = playlistWrapper?.getElementById("playlist-scroll") ?: return emptyList()
        val list = mutableListOf<VideoItem>()
        val children = scroll.children()
        if (children.firstOrNull()?.hasClass("playlist-hover-wrap") == true) {
            for (child in children) {
                val code = child.attr("data-href").toVideoCode() ?: continue
                val thumb = child.selectFirst(".thumb-container")
                val cover = thumb?.selectFirst("img.main-thumb")?.absUrl("src")?.let(cdnRewrite) ?: continue
                val title = child.selectFirst("h4.video-title a")?.text()?.trim() ?: continue
                val duration = thumb.selectFirst(".duration")?.text()?.trim().orEmpty()
                val views = thumb.select(".stat-item").getOrNull(1)?.text()?.trim().orEmpty()
                val artist = child.selectFirst(".meta-author a")?.text()?.trim().orEmpty()
                list.add(
                    VideoItem(
                        videoCode = code,
                        title = title,
                        coverUrl = cover,
                        duration = duration,
                        views = views,
                        artist = artist,
                        isPlaying = child.hasClass("videos-scroll"),
                    ),
                )
            }
        } else {
            for (child in children) {
                val code = child.selectFirst("a")?.absUrl("href")?.toVideoCode() ?: continue
                val img = child.select("img").getOrNull(1) ?: child.selectFirst("img") ?: continue
                val cover = img.absUrl("src").let(cdnRewrite)
                val title = img.attr("alt").ifBlank { child.text().take(40) }
                list.add(VideoItem(videoCode = code, title = title, coverUrl = cover))
            }
        }
        return list
    }

    private fun parsePlaybackVersions(
        body: Element,
        cdnRewrite: (String) -> String,
    ): Pair<List<VideoVersion>, String?> {
        val script = body.select("script")
            .firstOrNull { it.data().contains("playbackVersions") }
            ?.data() ?: return emptyList<VideoVersion>() to null
        val jsonStr = playbackVersionsRegex.find(script)?.groupValues?.getOrNull(1)
            ?: return emptyList<VideoVersion>() to null

        val map = LinkedHashMap<String, VideoVersion>()
        runCatching {
            val arr = JSONArray(jsonStr)
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val key = obj.optString("key").takeIf { it.isNotBlank() } ?: continue
                val streamMap = linkedMapOf<Int, VideoStream>()
                val qualities = obj.optJSONObject("qualities")
                if (qualities != null && qualities.length() > 0) {
                    qualities.keys().forEach { q ->
                        val url = qualities.optString(q)
                        if (url.isNotBlank()) {
                            val (h, label) = normalizeQuality(q, url)
                            streamMap[h] = VideoStream(label, h, cdnRewrite(url))
                        }
                    }
                } else {
                    val sd = obj.optString("sd")
                    if (sd.isNotBlank()) {
                        val (h, label) = normalizeQuality(null, sd)
                        streamMap[h] = VideoStream(label, h, cdnRewrite(sd))
                    }
                }
                if (streamMap.isNotEmpty()) {
                    map[key] = VideoVersion(
                        key = key,
                        title = obj.optString("title").ifBlank { key },
                        durationText = obj.optString("duration_text").takeIf { it.isNotBlank() },
                        streams = streamMap.values.sortedByDescending { it.height },
                    )
                }
            }
        }
        if (map.size <= 1) return emptyList<VideoVersion>() to null

        val barButtons = body.getElementById("variation-switcher-bar")?.select("button[data-var-key]")
        val orderedKeys = barButtons?.map { it.attr("data-var-key") }
            ?.filter { map.containsKey(it) }
            ?.takeIf { it.isNotEmpty() }
            ?: map.keys.toList()
        val activeKey = activeVersionKeyRegex.find(script)?.groupValues?.getOrNull(1)
            ?: barButtons?.firstOrNull { it.hasClass("active") }?.attr("data-var-key")
        val list = orderedKeys.mapNotNull(map::get)
        return list to activeKey
    }

    private fun parseSearchMaxPage(body: Element): Int {
        val skip = body.selectFirst("input#skip-page-input")?.attr("oninput").orEmpty()
        skipPageRegex.find(skip)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { return it }
        return body.select("ul.pagination a.page-link[href]")
            .mapNotNull { Regex("""[?&]page=(\d+)""").find(it.attr("href"))?.groupValues?.getOrNull(1)?.toIntOrNull() }
            .maxOrNull() ?: 1
    }

    private fun normalizeQuality(raw: String?, url: String): Pair<Int, String> {
        val cleaned = raw?.trim()?.uppercase()?.removeSuffix("P")?.trim()
        val height = when (cleaned) {
            "4K", "UHD" -> 2160
            "8K" -> 4320
            else -> cleaned?.takeWhile { it.isDigit() }?.toIntOrNull()
                ?: resolutionInUrlRegex.find(url)?.groupValues?.getOrNull(1)?.toIntOrNull()
                ?: 720
        }
        val label = when (height) {
            2160 -> "4K"
            4320 -> "8K"
            else -> "${height}P"
        }
        return height to label
    }
}
