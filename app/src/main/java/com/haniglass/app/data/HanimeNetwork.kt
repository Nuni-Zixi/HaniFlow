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
 * 轻量级 OkHttp 网络层，参考 Han1meViewer 的 Cookie / Cloudflare / Referer 处理。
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

            val cfRaw = prefs.networkSettings.value.cloudflareCookie
            if (cfRaw.isNotBlank()) {
                parseCookieHeader(cfRaw, url.host).forEach { merged.putIfAbsent(it.name, it) }
            }

            runCatching {
                Cookie.Builder().domain(url.host).name("user_lang").value("zh-TW").build()
            }.getOrNull()?.let { merged[it.name] = it }

            return merged.values.toList()
        }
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
            .readTimeout(20, TimeUnit.SECONDS)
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
            HanimeParser.parseHomePage(html, baseUrl, ::rewriteMediaCdn)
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
    ): Result<List<VideoComment>> = withContext(Dispatchers.IO) {
        runCatching {
            val baseUrl = currentBaseUrl()
            val urlBuilder = "${baseUrl}loadComment".toHttpUrl().newBuilder()
                .addQueryParameter("type", "video")
                .addQueryParameter("id", videoCode)
            if (offset != null && offset > 0) {
                urlBuilder.addQueryParameter("offset", offset.toString())
            }
            val body = executeGet(urlBuilder.build().toString())
            HanimeParser.parseComments(body, baseUrl)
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
