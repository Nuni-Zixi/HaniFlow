package com.haniglass.app.data

import android.content.Context
import android.content.Intent
import com.haniglass.app.ui.CloudflareActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Proxy
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * 轻量级 OkHttp 网络层，支持官方登录会话 Cookie、Cloudflare 验证与站点镜像切换。
 */
class HanimeNetwork(
    private val context: Context,
    private val prefs: AppPrefs,
) {
    private val serverCookies = ConcurrentHashMap<String, Cookie>()

    private val cookieJar = object : CookieJar {
        override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
            cookies.forEach { cookie ->
                serverCookies["${cookie.name}|${cookie.path}"] = cookie
            }
        }

        override fun loadForRequest(url: HttpUrl): List<Cookie> {
            val merged = LinkedHashMap<String, Cookie>()
            serverCookies.values
                .filter { it.matches(url) }
                .sortedByDescending { it.path.length }
                .forEach { merged.putIfAbsent(it.name, it) }

            val net = prefs.networkSettings.value
            if (net.cloudflareCookie.isNotBlank()) {
                parseCookieHeader(net.cloudflareCookie, url.host).forEach { merged.putIfAbsent(it.name, it) }
            }
            if (net.loginCookie.isNotBlank()) {
                parseCookieHeader(net.loginCookie, url.host).forEach { merged.putIfAbsent(it.name, it) }
            }

            runCatching {
                Cookie.Builder().domain(url.host).name("user_lang").value("zh-TW").build()
            }.getOrNull()?.let { merged[it.name] = it }

            return merged.values.toList()
        }
    }

    fun clearSessionCookies() {
        serverCookies.clear()
        prefs.clearLoginSession()
    }

    private val userAgentAndRefererInterceptor = Interceptor { chain ->
        val baseUrl = prefs.networkSettings.value.baseUrl
        val req = chain.request().newBuilder()
            .header("User-Agent", HanimeMirrors.USER_AGENT)
            .header("Referer", baseUrl)
            .header("Accept-Language", "zh-TW,zh-CN;q=0.9,zh;q=0.8,en;q=0.7")
            .build()
        chain.proceed(req)
    }

    private val cloudflareInterceptor = Interceptor { chain ->
        val request = chain.request()
        val response = chain.proceed(request)
        if (response.code == 403 && response.header("cf-mitigated") == "challenge") {
            response.close()
            val latch = CountDownLatch(1)
            CloudflareActivity.onVerificationDone = { cookie ->
                if (!cookie.isNullOrBlank()) {
                    prefs.updateNetworkSettings { it.copy(cloudflareCookie = cookie) }
                }
                latch.countDown()
            }
            val intent = Intent(context, CloudflareActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                putExtra(CloudflareActivity.EXTRA_URL, request.url.toString())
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

    fun currentBaseUrl(): String = prefs.networkSettings.value.baseUrl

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
            val baseUrl = currentBaseUrl()
            val html = executeGet(baseUrl)
            val data = HanimeParser.parseHomePage(html, baseUrl, ::rewriteMediaCdn)
            if (data.userProfile != null) {
                prefs.updateUserProfile(data.userProfile)
            }
            data
        }
    }

    suspend fun searchVideos(
        filter: SearchFilter,
        page: Int = 1,
    ): Result<SearchResult> = withContext(Dispatchers.IO) {
        runCatching {
            val baseUrl = currentBaseUrl()
            val urlBuilder = "${baseUrl}search".toHttpUrl().newBuilder()
                .addQueryParameter("page", page.coerceAtLeast(1).toString())

            if (filter.query.isNotBlank()) urlBuilder.addQueryParameter("query", filter.query)
            if (filter.genre.isNotBlank()) urlBuilder.addQueryParameter("genre", filter.genre)
            if (filter.sort.isNotBlank()) urlBuilder.addQueryParameter("sort", filter.sort)
            if (filter.duration.isNotBlank()) urlBuilder.addQueryParameter("duration", filter.duration)
            if (filter.tag.isNotBlank()) urlBuilder.addQueryParameter("tags[]", filter.tag)

            val html = executeGet(urlBuilder.build().toString())
            HanimeParser.parseSearchResult(html, baseUrl, page, ::rewriteMediaCdn)
        }
    }

    suspend fun fetchVideoDetail(videoCode: String): Result<VideoDetail> = withContext(Dispatchers.IO) {
        runCatching {
            val baseUrl = currentBaseUrl()
            val url = "${baseUrl}watch?v=$videoCode"
            val html = executeGet(url)
            HanimeParser.parseVideoDetail(html, videoCode, baseUrl, ::rewriteMediaCdn)
        }
    }

    suspend fun fetchComments(
        videoCode: String,
        offset: Int? = null,
    ): Result<CommentsPage> = withContext(Dispatchers.IO) {
        runCatching {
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
        listType: String, // "likes" | "saves" | "histories"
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
