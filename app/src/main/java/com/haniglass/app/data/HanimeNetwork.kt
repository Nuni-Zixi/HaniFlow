package com.haniglass.app.data

import android.content.Context
import android.content.Intent
import android.webkit.CookieManager
import android.webkit.WebSettings
import com.haniglass.app.ui.CloudflareActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.Credentials
import okhttp3.Dns
import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.json.JSONObject
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Proxy
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

/**
 * 5 站点统一轻量网络层：
 * - 支持 Hanime1 / JavChu / PornBest / HentaiClub / DaraDara；
 * - 每个站点独立 Cookie 隔离（切换站点不掉登录）；
 * - 自动拦截 Cloudflare 403 与 WAF 492（如 PornBest）唤起交互验证并返回重试。
 */
class HanimeNetwork(
    private val context: Context,
    private val prefs: AppPrefs,
    val proxyManager: ProxyManager,
) {
    private val serverCookies = ConcurrentHashMap<String, Cookie>()
    val directDns = DirectConnectDns(prefs)
    val localMediaProxy by lazy { LocalMediaProxy(this) }

    // 读取本机原生 System WebView UA：确保 OkHttp / Coil / MPV / WebView 四端 UA 100% 统一
    val browserUserAgent: String by lazy {
        runCatching { WebSettings.getDefaultUserAgent(context) }
            .getOrNull()
            ?.takeIf { it.isNotBlank() }
            ?: HanimeMirrors.USER_AGENT
    }

    private val cfLock = Any()
    private val lastCfSuccessMs = ConcurrentHashMap<String, AtomicLong>()

    private val _currentCountry = MutableStateFlow(formatCountryIso(Locale.getDefault().country))
    val currentCountry: StateFlow<String> = _currentCountry.asStateFlow()

    @Volatile
    private var countryFetched = false

    private fun siteForHost(host: String): SiteSource = when {
        host.contains("javchu", ignoreCase = true) -> SiteSource.JAVCHU
        host.contains("pornbest", ignoreCase = true) -> SiteSource.PORNBEST
        host.contains("hentaiclub", ignoreCase = true) ||
            host.contains("sshs.rip", ignoreCase = true) -> SiteSource.HENTAICLUB
        host.contains("daradara", ignoreCase = true) -> SiteSource.DARADARA
        else -> SiteSource.HANIME1
    }

    private fun defaultRefererForHost(host: String): String? = when {
        host.contains("hanime1", ignoreCase = true) ||
            host.contains("hanimeone", ignoreCase = true) ||
            host.contains("hembed.com", ignoreCase = true) ||
            host.contains("cdn77.org", ignoreCase = true) -> prefs.getSiteBaseUrl(SiteSource.HANIME1)
        host.contains("javchu", ignoreCase = true) -> prefs.getSiteBaseUrl(SiteSource.JAVCHU)
        host.contains("pornbest", ignoreCase = true) -> prefs.getSiteBaseUrl(SiteSource.PORNBEST)
        host.contains("hentaiclub", ignoreCase = true) ||
            host.contains("sshs.rip", ignoreCase = true) -> prefs.getSiteBaseUrl(SiteSource.HENTAICLUB)
        host.contains("daradara", ignoreCase = true) -> prefs.getSiteBaseUrl(SiteSource.DARADARA)
        else -> null // 第三方独立图床/视频 CDN（如 cdn2020.com / tutu1.space / imgur）不强行注入错误 Referer
    }

    fun currentHttpProxy(): Pair<String, Int>? {
        val spec = proxyManager.activeProxySpec()?.first
        if (spec != null && spec.type() == Proxy.Type.HTTP) {
            val addr = spec.address() as? InetSocketAddress
            if (addr != null) return addr.hostString to addr.port
        }
        return null
    }

    fun updateDetectedCountry(countryDisplay: String) {
        if (countryDisplay.isNotBlank()) {
            _currentCountry.value = countryDisplay
            countryFetched = true
        }
    }

    private val cookieJar = object : CookieJar {
        override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
            cookies.forEach { cookie ->
                serverCookies["${url.host}|${cookie.name}|${cookie.path}"] = cookie
            }
        }

        override fun loadForRequest(url: HttpUrl): List<Cookie> {
            val merged = LinkedHashMap<String, Cookie>()
            // 1. 先载入 OkHttp 内存 Cookie
            serverCookies.values
                .filter { it.matches(url) }
                .sortedByDescending { it.path.length }
                .forEach { merged[it.name] = it }

            // 2. 再用 WebView CookieManager 实时 Cookie 覆盖（保证验证页里能打开的资源，App 内同步生效）
            val targetSite = siteForHost(url.host)
            runCatching {
                val cm = CookieManager.getInstance()
                val live = cm.getCookie(url.toString())
                    ?.takeIf { it.isNotBlank() }
                    ?: cm.getCookie(prefs.getSiteBaseUrl(targetSite))
                if (!live.isNullOrBlank()) {
                    parseCookieHeader(live, url.host).forEach { merged[it.name] = it }
                }
            }

            // 3. 覆盖站点持久化的 CF 验证 Cookie（直接覆盖而非 putIfAbsent，避免旧 Cookie 挡住新 cf_clearance）
            val cfCookie = prefs.getSiteCfCookie(targetSite)
            if (cfCookie.isNotBlank()) {
                parseCookieHeader(cfCookie, url.host).forEach { merged[it.name] = it }
            }

            // 4. 覆盖站点独立登录 Cookie
            if (targetSite.supportsLogin) {
                val loginCookie = prefs.getSiteLoginCookie(targetSite)
                if (loginCookie.isNotBlank()) {
                    parseCookieHeader(loginCookie, url.host).forEach { merged[it.name] = it }
                }
            }

            if (targetSite == SiteSource.HANIME1 || targetSite == SiteSource.JAVCHU) {
                runCatching {
                    Cookie.Builder().domain(url.host).name("user_lang").value("zh-TW").build()
                }.getOrNull()?.let { merged[it.name] = it }
            }

            return merged.values.toList()
        }
    }

    fun onCookiesUpdated(site: SiteSource = prefs.activeSite.value) {
        val hostKey = site.displayHost.substringBefore('.')
        serverCookies.keys.removeAll { it.contains(hostKey, ignoreCase = true) }
    }

    fun clearSessionCookies(site: SiteSource = prefs.activeSite.value) {
        onCookiesUpdated(site)
        prefs.clearLoginSession(site)
    }

    private val userAgentAndRefererInterceptor = Interceptor { chain ->
        val original = chain.request()
        val reqUrl = original.url
        val referer = defaultRefererForHost(reqUrl.host)
        val builder = original.newBuilder()
            .header("User-Agent", browserUserAgent)
            .header("Accept-Language", "zh-TW,zh-CN;q=0.9,zh;q=0.8,en;q=0.7")
        if (original.header("Referer").isNullOrBlank() && !referer.isNullOrBlank()) {
            builder.header("Referer", referer)
        }
        if (original.header("Accept").isNullOrBlank()) {
            builder.header(
                "Accept",
                "text/html,application/xhtml+xml,application/xml;q=0.9,image/avif,image/webp,*/*;q=0.8",
            )
        }
        chain.proceed(builder.build())
    }

    private fun isChallengeResponse(response: Response): Boolean {
        val code = response.code
        if (code == 492) return true
        if (code != 403 && code != 503) return false
        if (response.header("cf-mitigated") == "challenge") return true
        val snippet = runCatching { response.peekBody(4096).string() }.getOrDefault("")
        return snippet.contains("Just a moment", ignoreCase = true) ||
            snippet.contains("cf_chl_opt", ignoreCase = true) ||
            snippet.contains("challenge-platform", ignoreCase = true) ||
            snippet.contains("__cdnlah_pow_config", ignoreCase = true) ||
            snippet.contains("Attention Required", ignoreCase = true) ||
            snippet.contains("Checking your browser", ignoreCase = true) ||
            snippet.contains("工作量验证")
    }

    private val cloudflareInterceptor = Interceptor { chain ->
        val request = chain.request()
        val response = chain.proceed(request)
        if (!isChallengeResponse(response)) {
            return@Interceptor response
        }

        val targetSite = siteForHost(request.url.host)
        response.close()

        var verifiedHtml: String? = null
        synchronized(cfLock) {
            val now = System.currentTimeMillis()
            val lastOk = lastCfSuccessMs.computeIfAbsent(targetSite.id) { AtomicLong(0L) }.get()
            // 若 8 秒内已有并发请求刚完成验证，直接复用新 Cookie 重试，不再重复弹窗或死锁
            if (now - lastOk > 8_000L) {
                val latch = CountDownLatch(1)
                CloudflareActivity.onVerificationDone = { cookie, html, _ ->
                    if (!cookie.isNullOrBlank()) {
                        prefs.setSiteCfCookie(targetSite, cookie)
                        onCookiesUpdated(targetSite)
                        lastCfSuccessMs.computeIfAbsent(targetSite.id) { AtomicLong(0L) }
                            .set(System.currentTimeMillis())
                    }
                    verifiedHtml = html
                    latch.countDown()
                }
                val intent = Intent(context, CloudflareActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    putExtra(CloudflareActivity.EXTRA_URL, request.url.toString())
                    putExtra(CloudflareActivity.EXTRA_SITE_ID, targetSite.id)
                }
                try {
                    context.startActivity(intent)
                    latch.await(90, TimeUnit.SECONDS)
                } catch (_: Exception) {
                    CloudflareActivity.onVerificationDone = null
                }
            }
        }

        // 先用刚同步的最新 Cookie 重新发起 OkHttp 请求
        val retryResponse = chain.proceed(request)
        if (!isChallengeResponse(retryResponse)) {
            return@Interceptor retryResponse
        }

        // 若因 TLS 指纹差异 OkHttp 仍被 CF/WAF 拦住，但用户已在内置验证 WebView 成功打开该页，则直接返回已验证页面 HTML
        val fallbackHtml = verifiedHtml
        if (!fallbackHtml.isNullOrBlank() && request.method.equals("GET", ignoreCase = true)) {
            retryResponse.close()
            return@Interceptor Response.Builder()
                .request(request)
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .header("Content-Type", "text/html; charset=utf-8")
                .body(fallbackHtml.toResponseBody("text/html; charset=utf-8".toMediaType()))
                .build()
        }
        retryResponse
    }

    @Volatile
    private var cachedNetKey: String = ""

    @Volatile
    private var client: OkHttpClient = buildClient(null, enableChallengeUi = true)

    @Volatile
    private var imageClient: OkHttpClient = buildClient(null, enableChallengeUi = false)

    private fun ensureClientsUpToDate() {
        val net = prefs.effectiveNetworkSettings
        val ps = prefs.effectiveProxySettings
        val rev = proxyManager.proxyRevision
        val key = "${ps.enabled}:${ps.mode}:${ps.selectedNodeId}:${ps.httpHost}:${ps.httpPort}:${ps.socksHost}:${ps.socksPort}:${ps.kernelLocalPort}:$rev|${net.directConnectMode}|${net.preferredCfIp}|${net.useBackupCdn}|${prefs.activeSite.value.id}"
        if (key != cachedNetKey) {
            synchronized(this) {
                if (key != cachedNetKey) {
                    directDns.clearCache()
                    localMediaProxy.invalidateClient()
                    val proxySpec = proxyManager.activeProxySpec()
                    client = buildClient(proxySpec, enableChallengeUi = true)
                    imageClient = buildClient(proxySpec, enableChallengeUi = false)
                    cachedNetKey = key
                }
            }
        }
    }

    fun invalidateNetworkClients() {
        synchronized(this) {
            cachedNetKey = ""
            directDns.clearCache()
            localMediaProxy.invalidateClient()
        }
    }

    fun okHttpClient(): OkHttpClient {
        ensureClientsUpToDate()
        return client
    }

    /**
     * 图片/媒体专用 OkHttpClient：共享同一份 CookieJar、直连 DoH/Hosts 与 UA，
     * 但不挂载交互式 CloudflareActivity 拦截器，彻底根治并发图片请求互相覆盖回调导致转圈卡死的问题。
     */
    fun imageOkHttpClient(): OkHttpClient {
        ensureClientsUpToDate()
        return imageClient
    }

    private fun buildClient(
        proxySpec: Pair<Proxy, Pair<String, String>?>?,
        enableChallengeUi: Boolean,
    ): OkHttpClient {
        val builder = OkHttpClient.Builder()
            .dns(if (proxySpec != null) Dns.SYSTEM else directDns)
            .cookieJar(cookieJar)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .followRedirects(true)
            .addInterceptor(userAgentAndRefererInterceptor)

        if (enableChallengeUi) {
            builder.addInterceptor(cloudflareInterceptor)
        }

        if (proxySpec != null) {
            builder.proxy(proxySpec.first)
            val auth = proxySpec.second
            if (auth != null && proxySpec.first.type() == Proxy.Type.HTTP) {
                val cred = Credentials.basic(auth.first, auth.second)
                builder.proxyAuthenticator { _, response ->
                    response.request.newBuilder().header("Proxy-Authorization", cred).build()
                }
            }
        }
        return builder.build()
    }

    fun activeSite(): SiteSource = prefs.activeSite.value

    fun currentBaseUrl(): String = prefs.getSiteBaseUrl(prefs.activeSite.value)

    fun rewriteMediaCdn(url: String): String {
        if (!activeSite().supportsBackupCdn) return url
        return if (prefs.effectiveNetworkSettings.useBackupCdn) {
            url.replace(
                HanimeMirrors.PRIMARY_MEDIA_CDN,
                HanimeMirrors.BACKUP_MEDIA_CDN,
                ignoreCase = true,
            )
        } else {
            url.replace(
                HanimeMirrors.BACKUP_MEDIA_CDN,
                HanimeMirrors.PRIMARY_MEDIA_CDN,
                ignoreCase = true,
            )
        }
    }

    fun mediaHeaders(): Map<String, String> = mediaHeadersForUrl(currentBaseUrl())

    /**
     * 按视频源域名智能匹配合法 Referer：
     * - vdownload.hembed.com / cdn77 必须携带 hanime1.me（修复 DaraDara 借用 Hanime1 流时发送 daradara.me 报 403 的问题）；
     * - t33.cdn2020.com（JavChu Quantum CDN）不强制发送异常 Referer 避免拒流。
     */
    fun mediaHeadersForUrl(streamUrl: String): Map<String, String> {
        val lower = streamUrl.lowercase(Locale.US)
        val referer = when {
            lower.contains("hembed.com") || lower.contains("cdn77.org") || lower.contains("hanime") ->
                prefs.getSiteBaseUrl(SiteSource.HANIME1)
            lower.contains("cdn2020.com") || lower.contains("quantum-cdn") -> ""
            else -> currentBaseUrl()
        }
        return buildMap {
            if (referer.isNotBlank()) put("Referer", referer)
            put("User-Agent", browserUserAgent)
        }
    }

    /**
     * 生成 libmpv 可稳定拉流的 URL：对 HLS (.m3u8)、JavChu/DaraDara/PornBest 或直连 DoH/Hosts 场景自动经本地环回代理中继。
     */
    fun preparePlayableStreamUrl(streamUrl: String): Pair<String, Map<String, String>> {
        val effectiveUrl = rewriteMediaCdn(streamUrl)
        val hdrs = mediaHeadersForUrl(effectiveUrl)
        val lower = effectiveUrl.lowercase(Locale.US)
        val streamHost = runCatching { effectiveUrl.toHttpUrl().host }.getOrNull().orEmpty()
        // 仅在真正需要中继时走 LocalMediaProxy：HLS(.m3u8)、JavChu/PornBest 兼容、已启用内置代理，
        // 或媒体流本身域名确属 Cloudflare 且开启了优选 Host/DoH；
        // DaraDara / Hanime1 的 CDN77 直链 MP4（vdownload.hembed.com）在未开内置代理时直接由播放器原生拉流，避免中继阻塞或绕过系统 VPN。
        val needsProxy = lower.contains(".m3u8") ||
            lower.contains("cdn2020.com") ||
            proxyManager.activeProxySpec() != null ||
            activeSite() == SiteSource.JAVCHU ||
            activeSite() == SiteSource.PORNBEST ||
            (directDns.isCloudflareHost(streamHost) &&
                activeSite().supportsDirectHost &&
                DirectConnectMode.fromId(prefs.effectiveNetworkSettings.directConnectMode) != DirectConnectMode.SYSTEM)
        return if (needsProxy && (effectiveUrl.startsWith("http://") || effectiveUrl.startsWith("https://"))) {
            val relayed = localMediaProxy.proxyUrl(effectiveUrl, hdrs["Referer"])
            relayed to mapOf("User-Agent" to browserUserAgent)
        } else {
            effectiveUrl to hdrs
        }
    }

    /**
     * 识别当前实际生效的播放网络线路（HTTP 代理 / VPN 隧道 / 内置优选 Host / 内置 DoH / 系统直连）。
     */
    fun resolvePlaybackRoute(mediaUrl: String): ResolvedRouteInfo {
        if (proxyManager.activeProxySpec() != null) {
            return ResolvedRouteInfo(ResolvedRouteKind.HTTP_PROXY, proxyManager.activeProxySummary())
        }
        val net = prefs.effectiveNetworkSettings
        val host = runCatching { mediaUrl.toHttpUrl().host }.getOrNull()
            ?: runCatching { currentBaseUrl().toHttpUrl().host }.getOrNull()
            ?: activeSite().displayHost
        val isCfHost = directDns.isCloudflareHost(host)
        val recorded = directDns.lastRouteForHost(host)
            ?: if (isCfHost) directDns.lastRouteForHost(activeSite().displayHost) else null
        if (recorded != null) return recorded

        if (!activeSite().supportsDirectHost || !isCfHost) {
            return when (DirectConnectMode.fromId(net.directConnectMode)) {
                DirectConnectMode.SYSTEM -> ResolvedRouteInfo(ResolvedRouteKind.DIRECT, "System")
                else -> ResolvedRouteInfo(ResolvedRouteKind.BUILTIN_DOH, "DoH")
            }
        }
        return when (DirectConnectMode.fromId(net.directConnectMode)) {
            DirectConnectMode.FORCE_HOSTS -> ResolvedRouteInfo(
                ResolvedRouteKind.BUILTIN_HOSTS,
                net.preferredCfIp.ifBlank { "Cloudflare Edge" },
            )
            DirectConnectMode.DOH_ONLY -> ResolvedRouteInfo(ResolvedRouteKind.BUILTIN_DOH, "DoH")
            DirectConnectMode.AUTO -> ResolvedRouteInfo(ResolvedRouteKind.BUILTIN_DOH, "Auto")
            DirectConnectMode.SYSTEM -> ResolvedRouteInfo(ResolvedRouteKind.DIRECT, "System")
        }
    }

    suspend fun fetchHomePage(): Result<HomePageData> = withContext(Dispatchers.IO) {
        runCatching {
            val site = activeSite()
            val baseUrl = currentBaseUrl()
            val html = executeGet(baseUrl)
            val data = when (site) {
                SiteSource.HANIME1, SiteSource.JAVCHU ->
                    HanimeParser.parseHomePage(html, baseUrl, ::rewriteMediaCdn)
                SiteSource.PORNBEST ->
                    MultiSiteParser.parsePornbestHome(html, baseUrl)
                SiteSource.HENTAICLUB ->
                    MultiSiteParser.parseHentaiClubHome(html, baseUrl)
                SiteSource.DARADARA ->
                    MultiSiteParser.parseDaradaraHome(html, baseUrl)
            }
            if (site.supportsLogin && data.userProfile != null) {
                prefs.updateUserProfile(data.userProfile, site)
            }
            data
        }
    }

    suspend fun searchVideos(
        filter: SearchFilter,
        page: Int = 1,
    ): Result<SearchResult> = withContext(Dispatchers.IO) {
        runCatching {
            val site = activeSite()
            val baseUrl = currentBaseUrl()
            val safePage = page.coerceAtLeast(1)
            when (site) {
                SiteSource.HANIME1, SiteSource.JAVCHU -> {
                    val urlBuilder = "${baseUrl}search".toHttpUrl().newBuilder()
                        .addQueryParameter("page", safePage.toString())
                    if (filter.query.isNotBlank()) urlBuilder.addQueryParameter("query", filter.query)
                    if (filter.genre.isNotBlank()) urlBuilder.addQueryParameter("genre", filter.genre)
                    if (filter.sort.isNotBlank()) urlBuilder.addQueryParameter("sort", filter.sort)
                    if (filter.duration.isNotBlank()) urlBuilder.addQueryParameter("duration", filter.duration)
                    if (filter.tag.isNotBlank()) urlBuilder.addQueryParameter("tags[]", filter.tag)
                    val html = executeGet(urlBuilder.build().toString())
                    HanimeParser.parseSearchResult(html, baseUrl, safePage, ::rewriteMediaCdn)
                }
                SiteSource.PORNBEST -> {
                    val targetUrl = when {
                        filter.query.isNotBlank() ->
                            "${baseUrl}s/${android.net.Uri.encode(filter.query)}?page=$safePage"
                        filter.genre.isNotBlank() ->
                            "${baseUrl}c/${filter.genre}?page=$safePage"
                        else ->
                            "${baseUrl}?page=$safePage"
                    }
                    val html = executeGet(targetUrl)
                    MultiSiteParser.parsePornbestSearch(html, baseUrl, safePage)
                }
                SiteSource.HENTAICLUB -> {
                    if (filter.genre == "r15rand" || filter.genre == "r18rand") {
                        // /r15rand 和 /r18rand 会 302 跳转至单个随机图集详情页，解析该图集 + 关联推荐形成随机列表
                        val randUrl = "${baseUrl}${filter.genre}"
                        val (finalUrl, html) = executeGetWithFinalUrl(randUrl)
                        val itemPath = finalUrl.removePrefix(baseUrl).trimStart('/')
                            .ifBlank { filter.genre }
                        val detail = MultiSiteParser.parseHentaiClubDetail(html, itemPath, baseUrl)
                        val pickedCard = if (detail.coverUrl.isNotBlank()) {
                            listOf(
                                VideoItem(
                                    videoCode = detail.videoCode,
                                    title = detail.title,
                                    coverUrl = detail.coverUrl,
                                    duration = "${detail.galleryImages.size}P",
                                    artist = if (filter.genre == "r18rand") "R-18" else "R-15",
                                ),
                            )
                        } else {
                            emptyList()
                        }
                        val merged = (pickedCard + detail.relatedVideos).distinctBy { it.videoCode }
                        SearchResult(items = merged, maxPage = 1, currentPage = 1)
                    } else {
                        val targetUrl = when {
                            filter.query.isNotBlank() ->
                                "${baseUrl}search/?q=${android.net.Uri.encode(filter.query)}&page=$safePage"
                            filter.genre == "r18" ->
                                if (safePage <= 1) "${baseUrl}sort/r18.html" else "${baseUrl}sort/r18/$safePage.html"
                            filter.genre == "r15" ->
                                if (safePage <= 1) "${baseUrl}sort/r15.html" else "${baseUrl}sort/r15/$safePage.html"
                            else ->
                                if (safePage <= 1) baseUrl else "${baseUrl}page/$safePage.html"
                        }
                        val html = executeGet(targetUrl)
                        MultiSiteParser.parseHentaiClubSearch(html, baseUrl, safePage)
                    }
                }
                SiteSource.DARADARA -> {
                    val urlBuilder = "${baseUrl}anime/search".toHttpUrl().newBuilder()
                        .addQueryParameter("page", safePage.toString())
                    if (filter.query.isNotBlank()) urlBuilder.addQueryParameter("query", filter.query)
                    if (filter.genre.isNotBlank()) urlBuilder.addQueryParameter("sort", filter.genre)
                    val html = executeGet(urlBuilder.build().toString())
                    MultiSiteParser.parseDaradaraSearch(html, baseUrl, safePage)
                }
            }
        }
    }

    /**
     * 拉取 Hanime1 官方「新番預告 / 当期新番」时间轴列表：
     * 严格遵循 Hanime1 官方带空格的 date 参数规范（如 "2025 年 10 月"、"2025 年"，月份不补零）；
     * 当选定往期年月且 genre=新番預告 已下架为空时，自动无缝切换为 genre=裏番&date=...&sort=最新上市，
     * 确保时间轴的任意年份与月份均能准确跳转到对应时期的番剧列表。
     */
    suspend fun fetchHanime1Previews(
        year: Int? = null,
        month: Int? = null,
        dateLabel: String = "",
        page: Int = 1,
    ): Result<SearchResult> = withContext(Dispatchers.IO) {
        runCatching {
            val h1Base = prefs.getSiteBaseUrl(SiteSource.HANIME1)
            val safePage = page.coerceAtLeast(1)
            val dateParam = when {
                year != null && month != null -> "$year 年 $month 月"
                year != null -> "$year 年"
                dateLabel.isNotBlank() -> dateLabel.trim()
                else -> ""
            }

            fun queryByGenre(genre: String, sort: String? = null): SearchResult {
                val urlBuilder = "${h1Base}search".toHttpUrl().newBuilder()
                    .addQueryParameter("genre", genre)
                    .addQueryParameter("page", safePage.toString())
                if (dateParam.isNotBlank()) {
                    urlBuilder.addQueryParameter("date", dateParam)
                }
                if (!sort.isNullOrBlank()) {
                    urlBuilder.addQueryParameter("sort", sort)
                }
                val html = executeGet(urlBuilder.build().toString())
                return HanimeParser.parseSearchResult(html, h1Base, safePage, ::rewriteMediaCdn)
            }

            // 未指定时间时直接拉取本期「新番預告」
            if (dateParam.isBlank()) {
                return@runCatching queryByGenre("新番預告")
            }

            // 指定了年份或月份：先查当期「新番預告」，若往期已发售归档则自动回退到当期「裏番」发售时间轴
            val previewRes = queryByGenre("新番預告")
            if (previewRes.items.isNotEmpty()) {
                previewRes
            } else {
                val archiveRes = queryByGenre("裏番", sort = "最新上市")
                if (archiveRes.items.isNotEmpty()) {
                    archiveRes
                } else {
                    queryByGenre("", sort = "最新上市")
                }
            }
        }
    }

    /**
     * 实时搜索联想匹配（返回当前站点最多 10 条带封面缩略图与标题的结果）。
     */
    suspend fun fetchSearchSuggestions(
        query: String,
        limit: Int = 10,
    ): Result<List<VideoItem>> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return@withContext Result.success(emptyList())
        searchVideos(SearchFilter(query = trimmed), page = 1).map { res ->
            res.items.take(limit)
        }
    }

    /**
     * 通用视频流嗅探器：当站点页面未直接提供官方下载接口时，尝试深度嗅探页面及内嵌 iframe 中的 .mp4 / .m3u8 / .webm 可下载直链；
     * 若仍无法嗅探到任何可用流，则返回空列表（播放页将自动隐藏下载按钮）。
     */
    suspend fun sniffDownloadableStreams(webPageUrl: String): List<VideoStream> = withContext(Dispatchers.IO) {
        if (!webPageUrl.startsWith("http://") && !webPageUrl.startsWith("https://")) return@withContext emptyList()
        runCatching {
            val html = executeGet(webPageUrl)
            val found = LinkedHashMap<String, VideoStream>()

            fun scanHtml(sourceHtml: String) {
                val cleaned = sourceHtml.replace("\\/", "/")
                val urlRegex = Regex("""https?://[^\s"'<>\\]+?\.(?:mp4|m3u8|webm)(?:\?[^\s"'<>\\]*)?""", RegexOption.IGNORE_CASE)
                urlRegex.findAll(cleaned).forEach { m ->
                    val u = m.value.trimEnd(',', ';', ')')
                    if (!VideoDownloader.isDownloadableStreamUrl(u)) return@forEach
                    if (u.contains("preview", ignoreCase = true) || u.contains("trailer", ignoreCase = true)) return@forEach
                    val (quality, height) = when {
                        u.contains("2160") || u.contains("4k", ignoreCase = true) -> "4K" to 2160
                        u.contains("1080") -> "1080P" to 1080
                        u.contains("720") -> "720P" to 720
                        u.contains("480") -> "480P" to 480
                        u.contains(".m3u8", ignoreCase = true) -> "HLS" to 720
                        else -> "MP4" to 720
                    }
                    found.putIfAbsent(u, VideoStream(quality = quality, height = height, url = u))
                }
            }

            scanHtml(html)

            // 若主页面未直接暴露媒体地址，尝试跟进内嵌播放器 iframe 二次嗅探
            if (found.isEmpty()) {
                val iframeRegex = Regex("""<iframe[^>]+src=["'](https?://[^"']+)["']""", RegexOption.IGNORE_CASE)
                iframeRegex.findAll(html).take(2).forEach { m ->
                    val iframeUrl = m.groupValues[1]
                    if (!iframeUrl.contains("ads", ignoreCase = true) && !iframeUrl.contains("jads", ignoreCase = true)) {
                        runCatching { scanHtml(executeGet(iframeUrl)) }
                    }
                }
            }

            found.values.toList()
        }.getOrDefault(emptyList())
    }

    suspend fun fetchVideoDetail(videoCode: String): Result<VideoDetail> = withContext(Dispatchers.IO) {
        runCatching {
            val site = activeSite()
            val baseUrl = currentBaseUrl()
            when (site) {
                SiteSource.HANIME1, SiteSource.JAVCHU -> {
                    val url = "${baseUrl}watch?v=$videoCode"
                    val html = executeGet(url)
                    HanimeParser.parseVideoDetail(html, videoCode, baseUrl, ::rewriteMediaCdn)
                        .copy(webPageUrl = url, siteId = site.id)
                }
                SiteSource.PORNBEST -> {
                    val url = "${baseUrl}${videoCode.trimStart('/')}"
                    val html = executeGet(url)
                    MultiSiteParser.parsePornbestDetail(html, videoCode, baseUrl)
                }
                SiteSource.HENTAICLUB -> {
                    val url = "${baseUrl}${videoCode.trimStart('/')}"
                    val html = executeGet(url)
                    MultiSiteParser.parseHentaiClubDetail(html, videoCode, baseUrl)
                }
                SiteSource.DARADARA -> {
                    // 支持从 DaraDara 自动关联跳转的 Hanime1 剧集（前缀 h1:）直接加载正片播放流
                    if (videoCode.startsWith("h1:")) {
                        val h1Code = videoCode.removePrefix("h1:")
                        val h1Base = prefs.getSiteBaseUrl(SiteSource.HANIME1)
                        val h1Url = "${h1Base}watch?v=$h1Code"
                        val h1Html = executeGet(h1Url)
                        HanimeParser.parseVideoDetail(h1Html, h1Code, h1Base, ::rewriteMediaCdn)
                            .copy(
                                videoCode = videoCode,
                                webPageUrl = h1Url,
                                siteId = SiteSource.DARADARA.id,
                            )
                    } else {
                        val url = "${baseUrl}anime/$videoCode"
                        val html = executeGet(url)
                        val parsed = MultiSiteParser.parseDaradaraDetail(html, videoCode, baseUrl)
                        if (parsed.streams.isNotEmpty()) {
                            parsed
                        } else {
                            // DaraDara 番剧资料页无直接视频源时，自动检索姊妹站 Hanime1 匹配正片播放源与分集
                            enrichDaradaraWithHanimeStreams(parsed)
                        }
                    }
                }
            }
        }
    }

    suspend fun fetchComments(
        videoCode: String,
        offset: Int? = null,
    ): Result<CommentsPage> = withContext(Dispatchers.IO) {
        runCatching {
            val site = activeSite()
            if (site != SiteSource.HANIME1 && site != SiteSource.JAVCHU) {
                return@runCatching CommentsPage(emptyList(), hasMore = false, nextOffset = null)
            }
            val baseUrl = currentBaseUrl()
            val urlBuilder = "${baseUrl}loadComment".toHttpUrl().newBuilder()
                .addQueryParameter("type", "video")
                .addQueryParameter("id", videoCode)
            val isPaged = offset != null && offset > 0
            if (isPaged) {
                urlBuilder.addQueryParameter("offset", offset.toString())
            }
            val body = executeGet(urlBuilder.build().toString())
            HanimeParser.parseComments(body, baseUrl, isPaged = isPaged)
        }
    }

    suspend fun fetchUserList(
        userId: String,
        listType: String,
        page: Int = 1,
    ): Result<List<VideoItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val baseUrl = currentBaseUrl()
            val html = executeGet("${baseUrl}user/$userId/$listType?page=$page")
            HanimeParser.parseUserVideoList(html, baseUrl, ::rewriteMediaCdn)
        }
    }

    suspend fun fetchUserSubscriptions(
        userId: String,
        page: Int = 1,
    ): Result<List<VideoItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val baseUrl = currentBaseUrl()
            val html = runCatching {
                executeGet("${baseUrl}subscriptions?page=$page")
            }.getOrElse {
                executeGet("${baseUrl}user/$userId/subscriptions?page=$page")
            }
            HanimeParser.parseUserVideoList(html, baseUrl, ::rewriteMediaCdn)
        }
    }

    suspend fun fetchSubscribedArtists(
        userId: String,
    ): Result<List<VideoArtist>> = withContext(Dispatchers.IO) {
        runCatching {
            val baseUrl = currentBaseUrl()
            val html = runCatching {
                executeGet("${baseUrl}subscriptions")
            }.getOrElse {
                executeGet("${baseUrl}user/$userId/subscriptions")
            }
            MultiSiteParser.parseSubscribedArtists(html, baseUrl, ::rewriteMediaCdn)
        }
    }

    suspend fun fetchUserPlaylists(
        userId: String,
        page: Int = 1,
    ): Result<List<UserPlaylist>> = withContext(Dispatchers.IO) {
        runCatching {
            val baseUrl = currentBaseUrl()
            val html = executeGet("${baseUrl}user/$userId/playlists?page=$page")
            HanimeParser.parseUserPlaylists(html, baseUrl, ::rewriteMediaCdn)
        }
    }

    suspend fun fetchPlaylistVideos(
        listCode: String,
        page: Int = 1,
    ): Result<List<VideoItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val baseUrl = currentBaseUrl()
            val html = executeGet("${baseUrl}playlist?list=$listCode&page=$page")
            HanimeParser.parseUserVideoList(html, baseUrl, ::rewriteMediaCdn)
        }
    }

    suspend fun fetchArtistVideos(
        artistName: String,
        page: Int = 1,
    ): Result<SearchResult> = searchVideos(
        filter = SearchFilter(query = artistName),
        page = page,
    )

    suspend fun toggleLikeVideo(
        videoCode: String,
        currentlyLiked: Boolean,
        csrfToken: String,
    ): Result<Boolean> = withContext(Dispatchers.IO) {
        runCatching {
            val userId = prefs.userProfile.value?.userId
                ?: throw IOException("LOGIN_REQUIRED")
            val baseUrl = currentBaseUrl()
            val form = FormBody.Builder()
                .add("like-foreign-id", videoCode)
                .add("like-status", if (currentlyLiked) "1" else "")
                .add("_token", csrfToken)
                .add("like-user-id", userId)
                .add("like-is-positive", "1")
                .build()
            executePost("${baseUrl}like", form, csrfToken)
            !currentlyLiked
        }
    }

    suspend fun toggleSaveToList(
        videoCode: String,
        listCode: String,
        checked: Boolean,
        csrfToken: String,
    ): Result<Boolean> = withContext(Dispatchers.IO) {
        runCatching {
            val userId = prefs.userProfile.value?.userId
                ?: throw IOException("LOGIN_REQUIRED")
            val baseUrl = currentBaseUrl()
            val form = FormBody.Builder()
                .add("_token", csrfToken)
                .add("input_id", listCode)
                .add("video_id", videoCode)
                .add("is_checked", checked.toString())
                .add("user_id", userId)
                .build()
            executePost("${baseUrl}save", form, csrfToken)
            checked
        }
    }

    suspend fun createPlaylistAndAdd(
        videoCode: String,
        title: String,
        csrfToken: String,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            if (prefs.userProfile.value == null) throw IOException("LOGIN_REQUIRED")
            val baseUrl = currentBaseUrl()
            val form = FormBody.Builder()
                .add("_token", csrfToken)
                .add("create-playlist-video-id", videoCode)
                .add("playlist-title", title)
                .add("playlist-description", "")
                .build()
            executePost("${baseUrl}createPlaylist", form, csrfToken)
            Unit
        }
    }

    suspend fun toggleSubscribeArtist(
        artistId: String,
        currentlySubscribed: Boolean,
        csrfToken: String,
    ): Result<Boolean> = withContext(Dispatchers.IO) {
        runCatching {
            val userId = prefs.userProfile.value?.userId
                ?: throw IOException("LOGIN_REQUIRED")
            if (artistId.isBlank()) throw IOException("NO_ARTIST_ID")
            val baseUrl = currentBaseUrl()
            val form = FormBody.Builder()
                .add("_token", csrfToken)
                .add("subscribe-user-id", userId)
                .add("subscribe-artist-id", artistId)
                .add("subscribe-status", if (currentlySubscribed) "1" else "")
                .build()
            executePost("${baseUrl}subscribe", form, csrfToken)
            !currentlySubscribed
        }
    }

    suspend fun refreshCurrentCountry(force: Boolean = false) = withContext(Dispatchers.IO) {
        if (countryFetched && !force) return@withContext
        val iso = runCatching {
            val req = Request.Builder()
                .url("https://api.country.is/")
                .header("Accept", "application/json")
                .get()
                .build()
            okHttpClient().newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body?.string().orEmpty()
                JSONObject(body).optString("country").takeIf { it.length == 2 }
            }
        }.getOrNull() ?: Locale.getDefault().country
        _currentCountry.value = formatCountryIso(iso)
        countryFetched = true
    }

    private fun formatCountryIso(rawIso: String?): String {
        val code = rawIso?.trim()?.uppercase(Locale.US)?.takeIf { it.length == 2 } ?: return "未知地区（Unknown）"
        val loc = Locale("", code)
        val zh = loc.getDisplayCountry(Locale.SIMPLIFIED_CHINESE).ifBlank { code }
        val en = loc.getDisplayCountry(Locale.ENGLISH).ifBlank { code }
        return "$zh（$en）"
    }

    private fun executePost(url: String, formBody: FormBody, csrfToken: String): String {
        val builder = Request.Builder()
            .url(url)
            .post(formBody)
            .header("X-Requested-With", "XMLHttpRequest")
        if (csrfToken.isNotBlank()) {
            builder.header("X-CSRF-TOKEN", csrfToken)
        }
        okHttpClient().newCall(builder.build()).execute().use { resp: Response ->
            if (!resp.isSuccessful) {
                throw IOException("HTTP ${resp.code}: ${resp.message}")
            }
            return resp.body?.string().orEmpty()
        }
    }

    private fun enrichDaradaraWithHanimeStreams(detail: VideoDetail): VideoDetail {
        val rawTitle = detail.title
        val primary = (detail.chineseTitle ?: rawTitle)
            .replace(Regex("""[（(].*?[)）]"""), "")
            .replace(Regex("""\s*-\s*動畫.*$"""), "")
            .trim()
        val parenAlt = Regex("""[（(]([^()（）]{2,40})[)）]""")
            .find(rawTitle)?.groupValues?.getOrNull(1)?.trim().orEmpty()
        val strippedPunct = primary.replace(Regex("""[！？!?。・·~～:：]+$"""), "").trim()
        val shortPrefix = strippedPunct
            .substringBefore("：")
            .substringBefore(":")
            .substringBefore(" 第")
            .trim()

        val candidates = listOf(primary, strippedPunct, parenAlt, shortPrefix)
            .map { it.trim() }
            .filter { it.length >= 2 }
            .distinct()
        if (candidates.isEmpty()) return detail

        return runCatching {
            val h1Base = prefs.getSiteBaseUrl(SiteSource.HANIME1)
            var matchedItems: List<VideoItem> = emptyList()
            for (q in candidates) {
                val searchUrl = "${h1Base}search".toHttpUrl().newBuilder()
                    .addQueryParameter("query", q)
                    .build()
                    .toString()
                val res = runCatching {
                    val searchHtml = executeGet(searchUrl)
                    HanimeParser.parseSearchResult(searchHtml, h1Base, 1, ::rewriteMediaCdn)
                }.getOrNull()
                if (res != null && res.items.isNotEmpty()) {
                    matchedItems = res.items
                    break
                }
            }
            if (matchedItems.isEmpty()) return detail

            // 按搜索命中顺次尝试提取真实可播视频流（最多试前 2 条防止首条失效）
            for (hit in matchedItems.take(2)) {
                val matchedDetail = runCatching {
                    val watchHtml = executeGet("${h1Base}watch?v=${hit.videoCode}")
                    HanimeParser.parseVideoDetail(watchHtml, hit.videoCode, h1Base, ::rewriteMediaCdn)
                }.getOrNull() ?: continue
                if (matchedDetail.streams.isEmpty()) continue

                val matchedEpisodes = (matchedDetail.playlistVideos.ifEmpty { matchedItems.take(12) })
                    .map { ep -> ep.copy(videoCode = "h1:${ep.videoCode}") }

                return detail.copy(
                    coverUrl = detail.coverUrl.ifBlank { matchedDetail.coverUrl },
                    streams = matchedDetail.streams,
                    versions = matchedDetail.versions,
                    currentVersionKey = matchedDetail.currentVersionKey,
                    playlistTitle = matchedDetail.playlistTitle ?: detail.chineseTitle ?: detail.title,
                    playlistVideos = matchedEpisodes,
                )
            }
            detail
        }.getOrDefault(detail)
    }

    private fun executeGetWithFinalUrl(url: String): Pair<String, String> {
        val request = Request.Builder().url(url).get().build()
        okHttpClient().newCall(request).execute().use { resp: Response ->
            if (!resp.isSuccessful) {
                throw IOException("HTTP ${resp.code}: ${resp.message}")
            }
            val body = resp.body?.string() ?: throw IOException("Empty response body")
            return resp.request.url.toString() to body
        }
    }

    private fun executeGet(url: String): String {
        fun perform(targetUrl: String): String {
            val request = Request.Builder().url(targetUrl).get().build()
            okHttpClient().newCall(request).execute().use { resp: Response ->
                if (!resp.isSuccessful) {
                    throw IOException("HTTP ${resp.code}: ${resp.message}")
                }
                return resp.body?.string() ?: throw IOException("Empty response body")
            }
        }

        return try {
            perform(url)
        } catch (primaryErr: IOException) {
            // Hanime1 主域名连接超时/被阻断时，自动无缝故障切换至官方镜像 hanimeone.me
            val fallbackUrl = when {
                url.startsWith("https://hanime1.me/") -> url.replaceFirst("https://hanime1.me/", "https://hanimeone.me/")
                url.startsWith("https://hanimeone.me/") -> url.replaceFirst("https://hanimeone.me/", "https://hanime1.me/")
                else -> null
            }
            if (fallbackUrl != null && !primaryErr.message.orEmpty().startsWith("HTTP 404")) {
                try {
                    perform(fallbackUrl)
                } catch (_: Exception) {
                    throw primaryErr
                }
            } else {
                throw primaryErr
            }
        }
    }

    private fun parseCookieHeader(raw: String, host: String): List<Cookie> {
        return raw.split(";").mapNotNull { segment ->
            val trimmed = segment.trim()
            val eq = trimmed.indexOf('=')
            if (eq <= 0) return@mapNotNull null
            val name = trimmed.substring(0, eq).trim()
            val value = trimmed.substring(eq + 1).trim()
            if (name.isEmpty()) return@mapNotNull null
            runCatching {
                Cookie.Builder().domain(host).name(name).value(value).build()
            }.getOrNull()
        }
    }
}
