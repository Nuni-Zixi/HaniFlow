package com.haniglass.app.data

import android.net.Uri
import okhttp3.ConnectionSpec
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URL
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * 极轻量本地环回媒体中继（127.0.0.1 随机端口）：
 * - 让 libmpv 播放视频/HLS 时也能无缝享用内置 DoH + 优选 Cloudflare Hosts（国内直连）+ TLS 1.2 兼容 + 按 CDN 智能 Referer；
 * - 完整透传 HTTP Range 拖动请求（MP4 秒拖不卡顿）；
 * - 对 .m3u8 播放列表自动重写相对/绝对分片与密钥 URI，解决 JavChu（t33.cdn2020.com）等第三方 HLS CDN 的 TLS EOF / Referer 拒流问题。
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
    private var relayClient: OkHttpClient? = null

    private fun getRelayClient(): OkHttpClient {
        val base = network.imageOkHttpClient()
        val cached = relayClient
        if (cached != null) return cached
        return synchronized(this) {
            relayClient ?: base.newBuilder()
                .protocols(listOf(Protocol.HTTP_1_1))
                .connectionSpecs(listOf(ConnectionSpec.COMPATIBLE_TLS, ConnectionSpec.CLEARTEXT))
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(35, TimeUnit.SECONDS)
                .build()
                .also { relayClient = it }
        }
    }

    fun invalidateClient() {
        relayClient = null
    }

    private fun ensureStarted(): Int {
        if (port > 0 && serverSocket?.isClosed == false) return port
        return synchronized(this) {
            if (port > 0 && serverSocket?.isClosed == false) return@synchronized port
            val ss = ServerSocket(0, 32, InetAddress.getByName("127.0.0.1"))
            serverSocket = ss
            port = ss.localPort
            executor.execute { acceptLoop(ss) }
            port
        }
    }

    fun proxyUrl(targetUrl: String, referer: String?): String {
        if (!targetUrl.startsWith("http://") && !targetUrl.startsWith("https://")) return targetUrl
        val p = runCatching { ensureStarted() }.getOrElse { return targetUrl }
        val uEnc = URLEncoder.encode(targetUrl, "UTF-8")
        val rEnc = URLEncoder.encode(referer.orEmpty(), "UTF-8")
        return "http://127.0.0.1:$p/relay?u=$uEnc&r=$rEnc"
    }

    private fun acceptLoop(ss: ServerSocket) {
        while (!ss.isClosed) {
            val client = runCatching { ss.accept() }.getOrNull() ?: break
            executor.execute { handleClient(client) }
        }
    }

    private fun handleClient(socket: Socket) {
        socket.use { sock ->
            runCatching {
                sock.soTimeout = 30_000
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

                val reqBuilder = Request.Builder()
                    .url(targetUrl)
                    .header("User-Agent", network.browserUserAgent)
                if (explicitRef.isNotBlank()) {
                    reqBuilder.header("Referer", explicitRef)
                }
                if (!rangeHeader.isNullOrBlank()) {
                    reqBuilder.header("Range", rangeHeader)
                }
                if (method.equals("HEAD", ignoreCase = true)) {
                    reqBuilder.head()
                } else {
                    reqBuilder.get()
                }

                val out = BufferedOutputStream(sock.getOutputStream(), 32 * 1024)
                getRelayClient().newCall(reqBuilder.build()).execute().use { resp ->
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
                            resp.header("Accept-Ranges")?.let { append("Accept-Ranges: $it\r\n") }
                            append("Connection: close\r\n\r\n")
                        }
                        out.write(headerStr.toByteArray(Charsets.US_ASCII))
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
