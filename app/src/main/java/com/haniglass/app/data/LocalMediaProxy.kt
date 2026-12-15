package com.haniglass.app.data

import okhttp3.ConnectionSpec
import okhttp3.Credentials
import okhttp3.Dns
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.TlsVersion
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.ServerSocket
import java.net.Socket
import java.net.URL
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * 轻量高性能本地环回媒体中继（127.0.0.1 随机端口）：
 * - 独立干净的 OkHttpClient（绝不挂载站点 Referer 拦截器，彻底根治向 t33.cdn2020.com 误注 hanime1.me Referer 导致拒流的问题）；
 * - 保留真实扩展名路径（/stream.m3u8、/seg.ts、/media.mp4），让 libmpv / Media3 / System MediaPlayer 均可 100% 识别 HLS 与分片；
 * - 3 级自动故障切换：内置 DoH/优选 Host -> 系统 DNS + 纯 TLS 1.2 兼容握手 -> Referer 智能切换重试，彻底解决 JavChu / HentaiCity / PornBest 断流；
 * - 完整透传 HTTP Range 拖动请求与 .m3u8 播放列表分片/密钥 URI 重写。
 */
class LocalMediaProxy(
    private val network: HanimeNetwork,
) {
    private val executor = Executors.newCachedThreadPool { r ->
        Thread(r, "haniflow-media-proxy").apply { isDaemon = true }
    }

    @Volatile
    private var serverSocket: ServerSocket? = null

    @Volatile
    private var port: Int = -1

    @Volatile
    private var primaryClient: OkHttpClient? = null

    @Volatile
    private var fallbackTls12Client: OkHttpClient? = null

    private val strictTls12Spec: ConnectionSpec = ConnectionSpec.Builder(ConnectionSpec.COMPATIBLE_TLS)
        .tlsVersions(TlsVersion.TLS_1_2)
        .allEnabledCipherSuites()
        .build()

    private fun buildProxyClient(useSystemDns: Boolean, strictTls12: Boolean): OkHttpClient {
        val proxySpec = network.proxyManager.activeProxySpec()
        val builder = OkHttpClient.Builder()
            .dns(if (useSystemDns || proxySpec != null) Dns.SYSTEM else network.directDns)
            .protocols(listOf(Protocol.HTTP_1_1))
            .connectionSpecs(
                if (strictTls12) {
                    listOf(strictTls12Spec, ConnectionSpec.CLEARTEXT)
                } else {
                    listOf(ConnectionSpec.COMPATIBLE_TLS, strictTls12Spec, ConnectionSpec.CLEARTEXT)
                },
            )
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .followRedirects(true)
            .followSslRedirects(true)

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

    private fun getPrimaryClient(): OkHttpClient {
        primaryClient?.let { return it }
        return synchronized(this) {
            primaryClient ?: buildProxyClient(useSystemDns = false, strictTls12 = false).also {
                primaryClient = it
            }
        }
    }

    private fun getFallbackTls12Client(): OkHttpClient {
        fallbackTls12Client?.let { return it }
        return synchronized(this) {
            fallbackTls12Client ?: buildProxyClient(useSystemDns = true, strictTls12 = true).also {
                fallbackTls12Client = it
            }
        }
    }

    fun invalidateClient() {
        primaryClient = null
        fallbackTls12Client = null
    }

    private fun ensureStarted(): Int {
        if (port > 0 && serverSocket?.isClosed == false) return port
        return synchronized(this) {
            if (port > 0 && serverSocket?.isClosed == false) return@synchronized port
            val ss = ServerSocket(0, 48, InetAddress.getByName("127.0.0.1"))
            serverSocket = ss
            port = ss.localPort
            executor.execute { acceptLoop(ss) }
            port
        }
    }

    fun proxyUrl(targetUrl: String, referer: String?): String {
        if (!targetUrl.startsWith("http://") && !targetUrl.startsWith("https://")) return targetUrl
        val p = runCatching { ensureStarted() }.getOrElse { return targetUrl }
        val lowerPath = targetUrl.substringBefore('?').lowercase(Locale.US)
        val pathSegment = when {
            lowerPath.endsWith(".m3u8") -> "stream.m3u8"
            lowerPath.endsWith(".ts") || lowerPath.endsWith(".m4s") -> "seg.ts"
            lowerPath.endsWith(".key") -> "enc.key"
            lowerPath.endsWith(".mp4") -> "media.mp4"
            lowerPath.endsWith(".webm") -> "media.webm"
            else -> "media.bin"
        }
        val uEnc = URLEncoder.encode(targetUrl, "UTF-8")
        val rEnc = URLEncoder.encode(referer.orEmpty(), "UTF-8")
        return "http://127.0.0.1:$p/$pathSegment?u=$uEnc&r=$rEnc"
    }

    private fun acceptLoop(ss: ServerSocket) {
        while (!ss.isClosed) {
            val client = runCatching { ss.accept() }.getOrNull() ?: break
            executor.execute { handleClient(client) }
        }
    }

    private fun executeUpstreamWithFallback(
        targetUrl: String,
        explicitRef: String,
        method: String,
        rangeHeader: String?,
    ): Response {
        fun buildReq(refValue: String): Request {
            val rb = Request.Builder()
                .url(targetUrl)
                .header("User-Agent", network.browserUserAgent)
                .header("Accept", "*/*")
                .header("Accept-Encoding", "identity")
            if (refValue.isNotBlank()) {
                rb.header("Referer", refValue)
                runCatching {
                    val u = URL(refValue)
                    rb.header("Origin", "${u.protocol}://${u.host}")
                }
            }
            if (!rangeHeader.isNullOrBlank()) {
                rb.header("Range", rangeHeader)
            }
            if (method.equals("HEAD", ignoreCase = true)) rb.head() else rb.get()
            return rb.build()
        }

        // 1. 优先内置 DoH / 优选 Host 通道
        val firstResp = runCatching {
            getPrimaryClient().newCall(buildReq(explicitRef)).execute()
        }.getOrNull()

        if (firstResp != null && firstResp.isSuccessful) {
            return firstResp
        }

        // 2. 若返回 403/404，尝试切换 Referer（空 <-> 站点源站）
        if (firstResp != null && (firstResp.code == 403 || firstResp.code == 404)) {
            firstResp.close()
            val altRef = if (explicitRef.isBlank()) network.currentBaseUrl() else ""
            val refRetry = runCatching {
                getPrimaryClient().newCall(buildReq(altRef)).execute()
            }.getOrNull()
            if (refRetry != null && refRetry.isSuccessful) return refRetry
            refRetry?.close()
        } else {
            firstResp?.close()
        }

        // 3. TLS EOF / 连接失败 / 超时时，回退系统 DNS + 纯 TLS 1.2 + HTTP/1.1 重试（不重复挂起）
        val tls12Resp = runCatching {
            getFallbackTls12Client().newCall(buildReq(explicitRef)).execute()
        }.getOrNull()
        if (tls12Resp != null && tls12Resp.isSuccessful) return tls12Resp
        if (tls12Resp != null && (tls12Resp.code == 403 || tls12Resp.code == 404)) {
            tls12Resp.close()
            val altRef = if (explicitRef.isBlank()) network.currentBaseUrl() else ""
            return getFallbackTls12Client().newCall(buildReq(altRef)).execute()
        }
        return tls12Resp ?: throw java.io.IOException("Upstream stream unreachable")
    }

    private fun handleClient(socket: Socket) {
        socket.use { sock ->
            runCatching {
                sock.soTimeout = 35_000
                val reader = BufferedReader(InputStreamReader(BufferedInputStream(sock.getInputStream())))
                val requestLine = reader.readLine() ?: return
                val parts = requestLine.split(" ")
                if (parts.size < 2) return
                val method = parts[0]
                val pathAndQuery = parts[1]

                var rangeHeader: String? = null
                while (true) {
                    val line = reader.readLine() ?: break
                    if (line.isEmpty()) break
                    if (line.startsWith("Range:", ignoreCase = true)) {
                        rangeHeader = line.substringAfter(':').trim()
                    }
                }

                val query = pathAndQuery.substringAfter('?', "")
                val params = query.split("&").mapNotNull { kv ->
                    val idx = kv.indexOf('=')
                    if (idx <= 0) null else kv.substring(0, idx) to URLDecoder.decode(kv.substring(idx + 1), "UTF-8")
                }.toMap()

                val targetUrl = params["u"].orEmpty()
                val explicitRef = params["r"].orEmpty()
                if (!targetUrl.startsWith("http")) {
                    writeSimpleError(sock, 400, "Bad Request")
                    return
                }

                val out = BufferedOutputStream(sock.getOutputStream(), 32 * 1024)
                executeUpstreamWithFallback(targetUrl, explicitRef, method, rangeHeader).use { resp ->
                    val ct = resp.header("Content-Type").orEmpty()
                    val isPlaylist = targetUrl.substringBefore('?').endsWith(".m3u8", ignoreCase = true) ||
                        ct.contains("mpegurl", ignoreCase = true)

                    if (isPlaylist && resp.isSuccessful && !method.equals("HEAD", ignoreCase = true)) {
                        val rawText = resp.body?.string().orEmpty()
                        val rewritten = rewriteM3u8(rawText, resp.request.url.toString(), explicitRef)
                        val bytes = rewritten.toByteArray(Charsets.UTF_8)
                        val headerStr = buildString {
                            append("HTTP/1.1 200 OK\r\n")
                            append("Content-Type: application/vnd.apple.mpegurl; charset=utf-8\r\n")
                            append("Content-Length: ${bytes.size}\r\n")
                            append("Access-Control-Allow-Origin: *\r\n")
                            append("Connection: close\r\n\r\n")
                        }
                        out.write(headerStr.toByteArray(Charsets.US_ASCII))
                        out.write(bytes)
                        out.flush()
                    } else {
                        val headerStr = buildString {
                            append("HTTP/1.1 ${resp.code} ${resp.message.ifBlank { "OK" }}\r\n")
                            if (ct.isNotBlank()) append("Content-Type: $ct\r\n")
                            resp.header("Content-Length")?.let { append("Content-Length: $it\r\n") }
                            resp.header("Content-Range")?.let { append("Content-Range: $it\r\n") }
                            val acceptRanges = resp.header("Accept-Ranges") ?: "bytes"
                            append("Accept-Ranges: $acceptRanges\r\n")
                            append("Access-Control-Allow-Origin: *\r\n")
                            append("Connection: close\r\n\r\n")
                        }
                        out.write(headerStr.toByteArray(Charsets.US_ASCII))
                        out.flush()
                        if (!method.equals("HEAD", ignoreCase = true)) {
                            resp.body?.byteStream()?.use { input ->
                                val buf = ByteArray(32 * 1024)
                                while (true) {
                                    val n = input.read(buf)
                                    if (n == -1) break
                                    out.write(buf, 0, n)
                                }
                            }
                        }
                        out.flush()
                    }
                }
            }.onFailure {
                runCatching { writeSimpleError(sock, 502, "Bad Gateway") }
            }
        }
    }

    private fun rewriteM3u8(content: String, baseUrlStr: String, referer: String): String {
        val baseUrl = runCatching { URL(baseUrlStr) }.getOrNull() ?: return content
        val uriAttrRegex = Regex("URI=\"([^\"]+)\"")
        return content.lineSequence().joinToString("\n") { line ->
            val trimmed = line.trim()
            when {
                trimmed.isEmpty() -> line
                trimmed.startsWith("#") -> {
                    if (trimmed.contains("URI=\"")) {
                        uriAttrRegex.replace(line) { m ->
                            val resolved = resolveUrl(baseUrl, m.groupValues[1])
                            "URI=\"${proxyUrl(resolved, referer)}\""
                        }
                    } else {
                        line
                    }
                }
                else -> {
                    val resolved = resolveUrl(baseUrl, trimmed)
                    proxyUrl(resolved, referer)
                }
            }
        }
    }

    private fun resolveUrl(base: URL, ref: String): String {
        return runCatching { URL(base, ref).toString() }.getOrDefault(ref)
    }

    private fun writeSimpleError(sock: Socket, code: Int, msg: String) {
        val out = sock.getOutputStream()
        out.write("HTTP/1.1 $code $msg\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".toByteArray())
        out.flush()
    }
}
