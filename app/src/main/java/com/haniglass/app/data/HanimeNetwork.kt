package com.haniglass.app.data

import android.content.Context
import android.content.Intent
import com.haniglass.app.ui.CloudflareActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.json.JSONObject
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Proxy
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * 5 站点统一轻量网络层：
 * - 支持 Hanime1 / JavChu / PornBest / HentaiClub / DaraDara；
 * - 每个站点独立 Cookie 隔离（切换站点不掉登录）；
 * - 自动拦截 Cloudflare 403 与 WAF 492（如 PornBest）唤起交互验证并返回重试。
 */
class HanimeNetwork(
    private val context: Context,
    private val prefs: AppPrefs,
) {
    private val serverCookies = ConcurrentHashMap<String, Cookie>()

    private val _currentCountry = MutableStateFlow(formatCountryIso(Locale.getDefault().country))
    val currentCountry: StateFlow<String> = _currentCountry.asStateFlow()

    @Volatile
    private var countryFetched = false

    private fun siteForHost(host: String): SiteSource = when {
        host.contains("javchu", ignoreCase = true) -> SiteSource.JAVCHU
        host.contains("pornbest", ignoreCase = true) -> SiteSource.PORNBEST
        host.contains("hentaiclub", ignoreCase = true) -> SiteSource.HENTAICLUB
        host.contains("daradara", ignoreCase = true) -> SiteSource.DARADARA
        else -> SiteSource.HANIME1
    }

    private val cookieJar = object : CookieJar {
        override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
            cookies.forEach { cookie ->
                serverCookies["${url.host}|${cookie.name}|${cookie.path}"] = cookie
            }
        }

        override fun loadForRequest(url: HttpUrl): List<Cookie> {
            val merged = LinkedHashMap<String, Cookie>()
            serverCookies.values
                .filter { it.matches(url) }
                .sortedByDescending { it.path.length }
                .forEach { merged.putIfAbsent(it.name, it) }

            val targetSite = siteForHost(url.host)
            val cfCookie = prefs.getSiteCfCookie(targetSite)
            if (cfCookie.isNotBlank()) {
                parseCookieHeader(cfCookie, url.host).forEach { merged.putIfAbsent(it.name, it) }
            }
            if (targetSite.supportsLogin) {
                val loginCookie = prefs.getSiteLoginCookie(targetSite)
                if (loginCookie.isNotBlank()) {
                    parseCookieHeader(loginCookie, url.host).forEach { merged.putIfAbsent(it.name, it) }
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

    fun clearSessionCookies(site: SiteSource = prefs.activeSite.value) {
        val hostKey = site.displayHost.substringBefore('.')
        serverCookies.keys.removeAll { it.contains(hostKey, ignoreCase = true) }
        prefs.clearLoginSession(site)
    }

    private val userAgentAndRefererInterceptor = Interceptor { chain ->
        val reqUrl = chain.request().url
        val site = siteForHost(reqUrl.host)
        val referer = prefs.getSiteBaseUrl(site)
        val req = chain.request().newBuilder()
            .header("User-Agent", HanimeMirrors.USER_AGENT)
            .header("Referer", referer)
            .header("Accept-Language", "zh-TW,zh-CN;q=0.9,zh;q=0.8,en;q=0.7")
            .build()
        chain.proceed(req)
    }

    private val cloudflareInterceptor = Interceptor { chain ->
        val request = chain.request()
        val response = chain.proceed(request)
        val isCfChallenge = response.code == 403 && response.header("cf-mitigated") == "challenge"
        val isWafChallenge = response.code == 492
        if (isCfChallenge || isWafChallenge) {
            response.close()
            val targetSite = siteForHost(request.url.host)
            val latch = CountDownLatch(1)
            CloudflareActivity.onVerificationDone = { cookie, _ ->
                if (!cookie.isNullOrBlank()) {
                    prefs.setSiteCfCookie(targetSite, cookie)
                }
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
            return@Interceptor chain.proceed(request)
        }
        response
    }

    @Volatile
    private var cachedProxyKey: String = ""

    @Volatile
    private var client: OkHttpClient = buildClient("", 0)

    fun okHttpClient(): OkHttpClient {
        val net = prefs.networkSettings.value
        val key = "${net.httpProxyHost}:${net.httpProxyPort}"
        if (key != cachedProxyKey) {
            synchronized(this) {
                if (key != cachedProxyKey) {
                    client = buildClient(net.httpProxyHost, net.httpProxyPort)
                    cachedProxyKey = key
                }
            }
        }
        return client
    }

    private fun buildClient(proxyHost: String, proxyPort: Int): OkHttpClient {
        val builder = OkHttpClient.Builder()
            .cookieJar(cookieJar)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .followRedirects(true)
            .addInterceptor(userAgentAndRefererInterceptor)
            .addInterceptor(cloudflareInterceptor)

        if (proxyHost.isNotBlank() && proxyPort in 1..65535) {
            builder.proxy(Proxy(Proxy.Type.HTTP, InetSocketAddress(proxyHost, proxyPort)))
        }
        return builder.build()
    }

    fun activeSite(): SiteSource = prefs.activeSite.value

    fun currentBaseUrl(): String = prefs.getSiteBaseUrl(prefs.activeSite.value)

    fun rewriteMediaCdn(url: String): String {
        if (!prefs.networkSettings.value.useBackupCdn) return url
        return url.replace(
            HanimeMirrors.PRIMARY_MEDIA_CDN,
            HanimeMirrors.BACKUP_MEDIA_CDN,
            ignoreCase = true,
        )
    }

    fun mediaHeaders(): Map<String, String> = mapOf(
        "Referer" to currentBaseUrl(),
        "User-Agent" to HanimeMirrors.USER_AGENT,
    )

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
                    val targetUrl = when {
                        filter.query.isNotBlank() ->
                            "${baseUrl}search/?q=${android.net.Uri.encode(filter.query)}&page=$safePage"
                        filter.genre == "r15rand" -> "${baseUrl}r15rand"
                        filter.genre == "r18rand" -> "${baseUrl}r18rand"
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
                    val url = "${baseUrl}anime/$videoCode"
                    val html = executeGet(url)
                    MultiSiteParser.parseDaradaraDetail(html, videoCode, baseUrl)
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

    private fun executeGet(url: String): String {
        val request = Request.Builder().url(url).get().build()
        okHttpClient().newCall(request).execute().use { resp: Response ->
            if (!resp.isSuccessful) {
                throw IOException("HTTP ${resp.code}: ${resp.message}")
            }
            return resp.body?.string() ?: throw IOException("Empty response body")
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
