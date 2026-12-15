package com.haniglass.app.data

import android.content.Context
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.Credentials
import okhttp3.Dns
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.Authenticator
import java.net.InetSocketAddress
import java.net.PasswordAuthentication
import java.net.Proxy
import java.net.Socket
import java.net.URI
import java.net.URLDecoder
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

data class ProxyTestResult(
    val success: Boolean,
    val latencyMs: Long = -1L,
    val exitIp: String = "",
    val exitPort: Int = 0,
    val countryDisplay: String = "",
    val dnsDisplay: String = "",
    val ipTypeLabel: String = "",
    val ispOrg: String = "",
    val nodeName: String = "",
    val error: String? = null,
    val testedAtMs: Long = System.currentTimeMillis(),
)

/**
 * 统一内置代理与内核引擎管理器：
 * - 支持 直连 / HTTP / SOCKS5 / Mihomo (Clash.Meta) / Sing-box 5 种模式；
 * - 内置 ARM64 原生 libmihomo.so 与 libsingbox.so（经 nativeLibraryDir 合法执行，无需 VPN 权限与 Root）；
 * - 支持 VLESS / VMess / Trojan / Shadowsocks / Hysteria2 / TUIC / SOCKS / HTTP 节点链接及订阅导入；
 * - 一键连通性探测（实测延迟、出口 IP、国家地区、家宽/广播 IP 类型），测试结果常驻内存直到下次测试，重启软件后自动清空。
 */
class ProxyManager(
    private val context: Context,
    private val prefs: AppPrefs,
) {
    private val processLock = Any()

    @Volatile
    private var activeProcess: Process? = null

    @Volatile
    private var activeKernelMode: ProxyMode? = null

    @Volatile
    private var activeKernelPort: Int = 0

    private val _kernelRunning = MutableStateFlow(false)
    val kernelRunning: StateFlow<Boolean> = _kernelRunning.asStateFlow()

    private val _kernelError = MutableStateFlow<String?>(null)
    val kernelError: StateFlow<String?> = _kernelError.asStateFlow()

    private val _isTesting = MutableStateFlow(false)
    val isTesting: StateFlow<Boolean> = _isTesting.asStateFlow()

    // 内存态测试结果：应用运行期间持久保留直到下次测试，退出重启后自动清空
    private val _lastTestResult = MutableStateFlow<ProxyTestResult?>(null)
    val lastTestResult: StateFlow<ProxyTestResult?> = _lastTestResult.asStateFlow()

    private val _proxyRevision = AtomicInteger(0)
    val proxyRevision: Int get() = _proxyRevision.get()

    private val logTail = ArrayDeque<String>(40)

    fun mihomoBinary(): File = File(context.applicationInfo.nativeLibraryDir, "libmihomo.so")
    fun singboxBinary(): File = File(context.applicationInfo.nativeLibraryDir, "libsingbox.so")

    fun isKernelAvailable(mode: ProxyMode): Boolean = when (mode) {
        ProxyMode.MIHOMO -> mihomoBinary().let { it.exists() && it.length() > 100_000L }
        ProxyMode.SINGBOX -> singboxBinary().let { it.exists() && it.length() > 100_000L }
        else -> true
    }

    fun clearTestResult() {
        _lastTestResult.value = null
    }

    fun activeProxySpec(): Pair<Proxy, Pair<String, String>?>? {
        val ps = prefs.proxySettings.value
        return when (ps.modeEnum) {
            ProxyMode.DIRECT -> null
            ProxyMode.HTTP -> {
                if (ps.httpHost.isNotBlank() && ps.httpPort in 1..65535) {
                    val auth = if (ps.httpUsername.isNotBlank()) ps.httpUsername to ps.httpPassword else null
                    Proxy(Proxy.Type.HTTP, InetSocketAddress(ps.httpHost.trim(), ps.httpPort)) to auth
                } else null
            }
            ProxyMode.SOCKS5 -> {
                if (ps.socksHost.isNotBlank() && ps.socksPort in 1..65535) {
                    val auth = if (ps.socksUsername.isNotBlank()) ps.socksUsername to ps.socksPassword else null
                    Proxy(Proxy.Type.SOCKS, InetSocketAddress(ps.socksHost.trim(), ps.socksPort)) to auth
                } else null
            }
            ProxyMode.MIHOMO, ProxyMode.SINGBOX -> {
                if (_kernelRunning.value && activeKernelPort in 1024..65535) {
                    Proxy(Proxy.Type.HTTP, InetSocketAddress("127.0.0.1", activeKernelPort)) to null
                } else null
            }
        }
    }

    fun activeProxySummary(): String {
        val ps = prefs.proxySettings.value
        return when (ps.modeEnum) {
            ProxyMode.DIRECT -> ""
            ProxyMode.HTTP -> "HTTP · ${ps.httpHost}:${ps.httpPort}"
            ProxyMode.SOCKS5 -> "SOCKS5 · ${ps.socksHost}:${ps.socksPort}"
            ProxyMode.MIHOMO -> "Mihomo · ${ps.selectedNode?.name ?: "Custom YAML"}"
            ProxyMode.SINGBOX -> "Sing-box · ${ps.selectedNode?.name ?: "Custom JSON"}"
        }
    }

    fun currentDisplayNodeName(): String {
        val ps = prefs.proxySettings.value
        return when (ps.modeEnum) {
            ProxyMode.DIRECT -> "Direct"
            ProxyMode.HTTP -> "HTTP (${ps.httpHost.ifBlank { "-" }})"
            ProxyMode.SOCKS5 -> "SOCKS5 (${ps.socksHost.ifBlank { "-" }})"
            ProxyMode.MIHOMO -> ps.selectedNode?.name ?: "Mihomo Custom"
            ProxyMode.SINGBOX -> ps.selectedNode?.name ?: "Sing-box Custom"
        }
    }

    fun currentDisplayServerPort(): String {
        val ps = prefs.proxySettings.value
        return when (ps.modeEnum) {
            ProxyMode.DIRECT -> "-"
            ProxyMode.HTTP -> if (ps.httpHost.isNotBlank()) "${ps.httpHost}:${ps.httpPort}" else "-"
            ProxyMode.SOCKS5 -> if (ps.socksHost.isNotBlank()) "${ps.socksHost}:${ps.socksPort}" else "-"
            ProxyMode.MIHOMO, ProxyMode.SINGBOX -> {
                val n = ps.selectedNode
                if (n != null) "${n.server}:${n.port}" else "127.0.0.1:${ps.kernelLocalPort}"
            }
        }
    }

    /**
     * 应用当前代理配置：
     * - 若为 HTTP / SOCKS5：停止内置内核、配置凭据并刷新网络客户端版本；
     * - 若为 Mihomo / Sing-box：生成配置并启动对应原生 ARM64 内核监听本地 mixed 端口。
     */
    suspend fun applyCurrentProxy(): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val ps = prefs.proxySettings.value
            configureGlobalSocksAuth(ps)
            when (ps.modeEnum) {
                ProxyMode.DIRECT -> {
                    stopKernelInternal()
                    _kernelError.value = null
                    _proxyRevision.incrementAndGet()
                }
                ProxyMode.HTTP -> {
                    stopKernelInternal()
                    require(ps.httpHost.isNotBlank() && ps.httpPort in 1..65535) {
                        "HTTP proxy host or port is invalid"
                    }
                    _kernelError.value = null
                    _proxyRevision.incrementAndGet()
                }
                ProxyMode.SOCKS5 -> {
                    stopKernelInternal()
                    require(ps.socksHost.isNotBlank() && ps.socksPort in 1..65535) {
                        "SOCKS5 proxy host or port is invalid"
                    }
                    _kernelError.value = null
                    _proxyRevision.incrementAndGet()
                }
                ProxyMode.MIHOMO -> {
                    startMihomoKernel(ps)
                    _proxyRevision.incrementAndGet()
                }
                ProxyMode.SINGBOX -> {
                    startSingboxKernel(ps)
                    _proxyRevision.incrementAndGet()
                }
            }
            Unit
        }.onFailure { err ->
            _kernelError.value = err.message ?: "Proxy start failed"
        }
    }

    fun stopKernel() {
        stopKernelInternal()
        _proxyRevision.incrementAndGet()
    }

    private fun stopKernelInternal() {
        synchronized(processLock) {
            runCatching { activeProcess?.destroy() }
            runCatching { activeProcess?.destroyForcibly() }
            activeProcess = null
            activeKernelMode = null
            activeKernelPort = 0
            _kernelRunning.value = false
        }
    }

    private fun configureGlobalSocksAuth(ps: ProxySettings) {
        if (ps.modeEnum == ProxyMode.SOCKS5 && ps.socksUsername.isNotBlank()) {
            val user = ps.socksUsername
            val pass = ps.socksPassword.toCharArray()
            Authenticator.setDefault(
                object : Authenticator() {
                    override fun getPasswordAuthentication(): PasswordAuthentication {
                        return PasswordAuthentication(user, pass)
                    }
                },
            )
        } else {
            Authenticator.setDefault(null)
        }
    }

    private suspend fun startMihomoKernel(ps: ProxySettings) {
        stopKernelInternal()
        val bin = mihomoBinary()
        require(bin.exists() && bin.length() > 100_000L) {
            "libmihomo.so not packaged in APK"
        }
        val workDir = File(context.filesDir, "proxy_mihomo").apply { mkdirs() }
        val localPort = ps.kernelLocalPort.coerceIn(1024, 65000)
        val yaml = if (ps.rawCustomConfig.trim().startsWith("proxies:") || ps.rawCustomConfig.contains("mixed-port:")) {
            injectMihomoLocalPort(ps.rawCustomConfig, localPort)
        } else {
            val node = ps.selectedNode ?: error("Please import and select a proxy node first")
            buildMihomoYaml(node, ps.dnsServer.ifBlank { "1.1.1.1" }, localPort)
        }
        val cfgFile = File(workDir, "config.yaml")
        cfgFile.writeText(yaml, Charsets.UTF_8)

        launchAndAwaitKernel(
            mode = ProxyMode.MIHOMO,
            command = listOf(bin.absolutePath, "-d", workDir.absolutePath, "-f", cfgFile.absolutePath),
            workDir = workDir,
            localPort = localPort,
        )
    }

    private suspend fun startSingboxKernel(ps: ProxySettings) {
        stopKernelInternal()
        val bin = singboxBinary()
        require(bin.exists() && bin.length() > 100_000L) {
            "libsingbox.so not packaged in APK"
        }
        val workDir = File(context.filesDir, "proxy_singbox").apply { mkdirs() }
        val localPort = ps.kernelLocalPort.coerceIn(1024, 65000)
        val jsonText = if (ps.rawCustomConfig.trim().startsWith("{")) {
            injectSingboxLocalPort(ps.rawCustomConfig, localPort)
        } else {
            val node = ps.selectedNode ?: error("Please import and select a proxy node first")
            buildSingboxJson(node, ps.dnsServer.ifBlank { "1.1.1.1" }, localPort)
        }
        val cfgFile = File(workDir, "config.json")
        cfgFile.writeText(jsonText, Charsets.UTF_8)

        launchAndAwaitKernel(
            mode = ProxyMode.SINGBOX,
            command = listOf(bin.absolutePath, "run", "-c", cfgFile.absolutePath, "-D", workDir.absolutePath),
            workDir = workDir,
            localPort = localPort,
        )
    }

    private suspend fun launchAndAwaitKernel(
        mode: ProxyMode,
        command: List<String>,
        workDir: File,
        localPort: Int,
    ) {
        logTail.clear()
        val proc = synchronized(processLock) {
            val pb = ProcessBuilder(command)
                .directory(workDir)
                .redirectErrorStream(true)
            pb.environment()["HOME"] = workDir.absolutePath
            val p = pb.start()
            activeProcess = p
            activeKernelMode = mode
            activeKernelPort = localPort
            p
        }

        // 后台轻量收集最后 40 行内核输出供排障
        Thread({
            runCatching {
                proc.inputStream.bufferedReader().useLines { lines ->
                    lines.forEach { line ->
                        synchronized(logTail) {
                            if (logTail.size >= 40) logTail.removeFirst()
                            logTail.addLast(line)
                        }
                    }
                }
            }
        }, "haniflow-proxy-log").apply { isDaemon = true }.start()

        // 等待本地 mixed 端口真正就绪（最长 2.8s）
        var ready = false
        for (attempt in 0 until 28) {
            if (!proc.isAlive) break
            if (probeLocalPort(localPort)) {
                ready = true
                break
            }
            delay(100L)
        }

        if (!ready || !proc.isAlive) {
            val tail = synchronized(logTail) { logTail.takeLast(4).joinToString(" | ") }
            stopKernelInternal()
            error(tail.ifBlank { "${mode.name} exited before listening on 127.0.0.1:$localPort" })
        }

        _kernelRunning.value = true
        _kernelError.value = null
    }

    private fun probeLocalPort(port: Int): Boolean {
        return runCatching {
            Socket().use { s ->
                s.connect(InetSocketAddress("127.0.0.1", port), 150)
            }
            true
        }.getOrDefault(false)
    }

    /**
     * 一键测试当前代理连通性：
     * 实际经由所选代理请求出口 IP/国家/家宽或广播 IP 属性，测量真实 RTT 延迟；
     * 结果保留在内存中直到下一次测试，应用重启后自动清空。
     */
    suspend fun testCurrentProxy(): ProxyTestResult = withContext(Dispatchers.IO) {
        _isTesting.value = true
        val ps = prefs.proxySettings.value
        val nodeName = currentDisplayNodeName()
        val dnsText = ps.dnsServer.ifBlank { "1.1.1.1" }

        val res = runCatching {
            // 若选择了内核代理但尚未启动，先自动启动
            if (ps.modeEnum.isKernelMode && (!_kernelRunning.value || activeKernelMode != ps.modeEnum)) {
                applyCurrentProxy().getOrThrow()
            } else {
                configureGlobalSocksAuth(ps)
            }

            val spec = activeProxySpec()
            val builder = OkHttpClient.Builder()
                .dns(Dns.SYSTEM)
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(12, TimeUnit.SECONDS)
                .writeTimeout(10, TimeUnit.SECONDS)

            if (spec != null) {
                builder.proxy(spec.first)
                val auth = spec.second
                if (auth != null && spec.first.type() == Proxy.Type.HTTP) {
                    val cred = Credentials.basic(auth.first, auth.second)
                    builder.proxyAuthenticator { _, response ->
                        response.request.newBuilder().header("Proxy-Authorization", cred).build()
                    }
                }
            }
            val testClient = builder.build()

            val startNs = System.nanoTime()
            var exitIp = ""
            var countryCode = ""
            var countryZh = ""
            var isp = ""
            var org = ""
            var hosting: Boolean? = null
            var isProxy: Boolean? = null
            var isMobile: Boolean? = null

            // 主探针：ip-api.com（含 hosting / proxy / mobile 家宽 vs 广播机房识别）
            runCatching {
                val req = Request.Builder()
                    .url("http://ip-api.com/json/?fields=status,message,country,countryCode,isp,org,as,hosting,proxy,mobile,query&lang=zh-CN")
                    .header("User-Agent", "HaniFlow-ProxyProbe/3.8")
                    .get()
                    .build()
                testClient.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val j = JSONObject(resp.body?.string().orEmpty())
                        if (j.optString("status") == "success") {
                            exitIp = j.optString("query")
                            countryCode = j.optString("countryCode")
                            countryZh = j.optString("country")
                            isp = j.optString("isp")
                            org = j.optString("org").ifBlank { j.optString("as") }
                            hosting = j.optBoolean("hosting", false)
                            isProxy = j.optBoolean("proxy", false)
                            isMobile = j.optBoolean("mobile", false)
                        }
                    }
                }
            }

            // 备用探针：ipwho.is（HTTPS）
            if (exitIp.isBlank()) {
                val req = Request.Builder()
                    .url("https://ipwho.is/")
                    .header("User-Agent", "HaniFlow-ProxyProbe/3.8")
                    .get()
                    .build()
                testClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) error("Probe HTTP ${resp.code}")
                    val j = JSONObject(resp.body?.string().orEmpty())
                    exitIp = j.optString("ip")
                    countryCode = j.optString("country_code")
                    val conn = j.optJSONObject("connection")
                    isp = conn?.optString("isp").orEmpty()
                    org = conn?.optString("org").orEmpty()
                    val ipTypeRaw = j.optString("type").lowercase(Locale.US)
                    val orgLower = "$isp $org".lowercase(Locale.US)
                    val isDc = orgLower.contains("cloud") || orgLower.contains("hosting") ||
                        orgLower.contains("amazon") || orgLower.contains("google") ||
                        orgLower.contains("oracle") || orgLower.contains("digitalocean") ||
                        orgLower.contains("vultr") || orgLower.contains("linode") ||
                        orgLower.contains("hetzner") || orgLower.contains("datacenter") ||
                        orgLower.contains("server") || orgLower.contains("vps") ||
                        orgLower.contains("alibaba") || orgLower.contains("tencent") ||
                        ipTypeRaw.contains("hosting")
                    hosting = isDc
                }
            }

            require(exitIp.isNotBlank()) { "Unable to reach test endpoint through proxy" }
            val latencyMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)

            val countryDisplay = formatCountry(countryCode, countryZh)
            val ipTypeLabel = when {
                isMobile == true -> "移动家宽IP (Mobile)"
                hosting == true || isProxy == true -> "广播IP / 机房IP (Datacenter)"
                hosting == false -> "家宽IP (Residential)"
                else -> "标准IP (Standard)"
            }
            val displayPort = when (ps.modeEnum) {
                ProxyMode.HTTP -> ps.httpPort
                ProxyMode.SOCKS5 -> ps.socksPort
                ProxyMode.MIHOMO, ProxyMode.SINGBOX -> ps.selectedNode?.port ?: ps.kernelLocalPort
                ProxyMode.DIRECT -> 443
            }

            ProxyTestResult(
                success = true,
                latencyMs = latencyMs,
                exitIp = exitIp,
                exitPort = displayPort,
                countryDisplay = countryDisplay,
                dnsDisplay = dnsText,
                ipTypeLabel = ipTypeLabel,
                ispOrg = listOf(isp, org).filter { it.isNotBlank() }.distinct().joinToString(" · "),
                nodeName = nodeName,
                error = null,
            )
        }.getOrElse { err ->
            ProxyTestResult(
                success = false,
                nodeName = nodeName,
                dnsDisplay = dnsText,
                error = err.message ?: "Proxy test failed",
            )
        }

        _lastTestResult.value = res
        _isTesting.value = false
        res
    }

    /**
     * 拉取远程订阅链接（自动兼容 Base64 节点列表、纯文本 URI 列表与 Clash YAML）。
     */
    suspend fun fetchSubscription(url: String): Result<List<ProxyNode>> = withContext(Dispatchers.IO) {
        runCatching {
            val trimmed = url.trim()
            require(trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
                "Subscription URL must start with http:// or https://"
            }
            val client = OkHttpClient.Builder()
                .connectTimeout(12, TimeUnit.SECONDS)
                .readTimeout(20, TimeUnit.SECONDS)
                .build()
            val req = Request.Builder()
                .url(trimmed)
                .header("User-Agent", "clash-verge/v2.0.0 mihomo/1.19")
                .get()
                .build()
            val body = client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("Subscription HTTP ${resp.code}")
                resp.body?.string().orEmpty()
            }
            val nodes = parseNodesFromText(body)
            require(nodes.isNotEmpty()) { "No supported nodes found in subscription" }
            nodes
        }
    }

    /**
     * 解析单条/多条代理节点 URI 或 Base64 订阅内容：
     * 支持 vless://, vmess://, trojan://, ss://, hysteria2://, hy2://, tuic://, socks5://, socks://, http://, https://
     */
    fun parseNodesFromText(rawText: String): List<ProxyNode> {
        val trimmed = rawText.trim()
        if (trimmed.isBlank()) return emptyList()

        // 尝试 Base64 解码（常见订阅格式）
        val decodedText = if (!trimmed.contains("://") && trimmed.length >= 16) {
            runCatching {
                val normalized = trimmed.replace('-', '+').replace('_', '/').replace("\n", "").replace("\r", "")
                val pad = (4 - normalized.length % 4) % 4
                String(Base64.decode(normalized + "=".repeat(pad), Base64.DEFAULT), Charsets.UTF_8)
            }.getOrDefault(trimmed)
        } else {
            trimmed
        }

        val supportedPrefixes = listOf(
            "vless://", "vmess://", "trojan://", "ss://",
            "hysteria2://", "hy2://", "tuic://", "socks5://", "socks://", "http://", "https://",
        )
        return decodedText.lines()
            .map { it.trim() }
            .filter { line -> supportedPrefixes.any { line.startsWith(it, ignoreCase = true) } }
            .mapNotNull { parseSingleNodeUri(it) }
            .distinctBy { "${it.protocol}|${it.server}|${it.port}|${it.name}" }
    }

    private fun parseSingleNodeUri(uriStr: String): ProxyNode? {
        return runCatching {
            val lower = uriStr.lowercase(Locale.US)
            when {
                lower.startsWith("vmess://") -> {
                    val b64 = uriStr.substringAfter("://").trim()
                    val jsonStr = decodeBase64Flexible(b64)
                    val j = JSONObject(jsonStr)
                    val server = j.optString("add")
                    val port = j.optInt("port", 443)
                    if (server.isBlank() || port !in 1..65535) return null
                    val name = j.optString("ps").ifBlank { "$server:$port" }
                    ProxyNode(UUID.randomUUID().toString(), name, "vmess", server, port, uriStr)
                }
                lower.startsWith("ss://") -> {
                    val after = uriStr.substringAfter("://")
                    val frag = after.substringAfter('#', "").let(::urlDecodeSafe)
                    val body = after.substringBefore('#').substringBefore('?')
                    val hostPort = if (body.contains('@')) {
                        body.substringAfter('@')
                    } else {
                        decodeBase64Flexible(body).substringAfter('@')
                    }
                    val (server, port) = splitHostPort(hostPort) ?: return null
                    ProxyNode(UUID.randomUUID().toString(), frag.ifBlank { "$server:$port" }, "ss", server, port, uriStr)
                }
                else -> {
                    val u = URI(uriStr)
                    val scheme = u.scheme?.lowercase(Locale.US) ?: return null
                    val server = u.host?.takeIf { it.isNotBlank() } ?: return null
                    val port = if (u.port in 1..65535) u.port else 443
                    val name = u.rawFragment?.let(::urlDecodeSafe)?.takeIf { it.isNotBlank() } ?: "$server:$port"
                    val proto = if (scheme == "hy2") "hysteria2" else if (scheme == "socks") "socks5" else scheme
                    ProxyNode(UUID.randomUUID().toString(), name, proto, server, port, uriStr)
                }
            }
        }.getOrNull()
    }

    // ==================== Mihomo (Clash.Meta) YAML Generator ====================

    private fun injectMihomoLocalPort(rawYaml: String, localPort: Int): String {
        val cleaned = rawYaml.lines()
            .filterNot {
                val t = it.trim()
                t.startsWith("mixed-port:") || t.startsWith("port:") || t.startsWith("socks-port:") || t.startsWith("bind-address:")
            }
            .joinToString("\n")
        return "mixed-port: $localPort\nbind-address: 127.0.0.1\nallow-lan: false\n$cleaned\n"
    }

    private fun buildMihomoYaml(node: ProxyNode, dnsServer: String, localPort: Int): String {
        val proxyMap = buildMihomoProxyObject(node)
        val proxyJsonLine = proxyMap.toString()
        val safeDns = dnsServer.trim().ifBlank { "1.1.1.1" }
        return buildString {
            appendLine("mixed-port: $localPort")
            appendLine("bind-address: 127.0.0.1")
            appendLine("allow-lan: false")
            appendLine("mode: global")
            appendLine("log-level: warning")
            appendLine("ipv6: false")
            appendLine("dns:")
            appendLine("  enable: true")
            appendLine("  enhanced-mode: normal")
            appendLine("  nameserver:")
            appendLine("    - \"$safeDns\"")
            appendLine("    - \"1.1.1.1\"")
            appendLine("    - \"223.5.5.5\"")
            appendLine("proxies:")
            appendLine("  - $proxyJsonLine")
            appendLine("proxy-groups:")
            appendLine("  - name: GLOBAL")
            appendLine("    type: select")
            appendLine("    proxies:")
            appendLine("      - \"HaniFlowNode\"")
            appendLine("rules:")
            appendLine("  - MATCH,HaniFlowNode")
        }
    }

    private fun buildMihomoProxyObject(node: ProxyNode): JSONObject {
        val o = JSONObject()
        o.put("name", "HaniFlowNode")
        o.put("server", node.server)
        o.put("port", node.port)
        val raw = node.rawUri

        when (node.protocol.lowercase(Locale.US)) {
            "vless" -> {
                val u = URI(raw)
                val q = parseQueryParams(u.rawQuery)
                o.put("type", "vless")
                o.put("uuid", urlDecodeSafe(u.rawUserInfo.orEmpty()))
                o.put("udp", true)
                val sec = q["security"].orEmpty().lowercase(Locale.US)
                if (sec == "tls" || sec == "reality") {
                    o.put("tls", true)
                    q["sni"]?.takeIf { it.isNotBlank() }?.let { o.put("servername", it) }
                    q["fp"]?.takeIf { it.isNotBlank() }?.let { o.put("client-fingerprint", it) }
                    if (sec == "reality") {
                        o.put(
                            "reality-opts",
                            JSONObject().apply {
                                q["pbk"]?.let { put("public-key", it) }
                                q["sid"]?.let { put("short-id", it) }
                            },
                        )
                    }
                }
                q["flow"]?.takeIf { it.isNotBlank() }?.let { o.put("flow", it) }
                val netType = q["type"].orEmpty().lowercase(Locale.US).ifBlank { "tcp" }
                o.put("network", netType)
                if (netType == "ws") {
                    o.put(
                        "ws-opts",
                        JSONObject().apply {
                            put("path", q["path"].orEmpty().ifBlank { "/" })
                            q["host"]?.takeIf { it.isNotBlank() }?.let {
                                put("headers", JSONObject().put("Host", it))
                            }
                        },
                    )
                } else if (netType == "grpc") {
                    o.put("grpc-opts", JSONObject().put("grpc-service-name", q["serviceName"].orEmpty()))
                }
            }
            "vmess" -> {
                val j = JSONObject(decodeBase64Flexible(raw.substringAfter("://")))
                o.put("type", "vmess")
                o.put("uuid", j.optString("id"))
                o.put("alterId", j.optInt("aid", 0))
                o.put("cipher", j.optString("scy").ifBlank { "auto" })
                o.put("udp", true)
                if (j.optString("tls").equals("tls", ignoreCase = true)) {
                    o.put("tls", true)
                    j.optString("sni").ifBlank { j.optString("host") }
                        .takeIf { it.isNotBlank() }?.let { o.put("servername", it) }
                }
                val net = j.optString("net").ifBlank { "tcp" }
                o.put("network", net)
                if (net == "ws") {
                    o.put(
                        "ws-opts",
                        JSONObject().apply {
                            put("path", j.optString("path").ifBlank { "/" })
                            j.optString("host").takeIf { it.isNotBlank() }?.let {
                                put("headers", JSONObject().put("Host", it))
                            }
                        },
                    )
                }
            }
            "trojan" -> {
                val u = URI(raw)
                val q = parseQueryParams(u.rawQuery)
                o.put("type", "trojan")
                o.put("password", urlDecodeSafe(u.rawUserInfo.orEmpty()))
                o.put("udp", true)
                q["sni"]?.takeIf { it.isNotBlank() }?.let { o.put("sni", it) }
                if (q["allowInsecure"] == "1" || q["insecure"] == "1") o.put("skip-cert-verify", true)
                val netType = q["type"].orEmpty().lowercase(Locale.US)
                if (netType == "ws") {
                    o.put("network", "ws")
                    o.put("ws-opts", JSONObject().put("path", q["path"].orEmpty().ifBlank { "/" }))
                }
            }
            "ss" -> {
                val after = raw.substringAfter("://").substringBefore('#').substringBefore('?')
                val credPart = if (after.contains('@')) {
                    decodeBase64Flexible(after.substringBefore('@'))
                } else {
                    decodeBase64Flexible(after).substringBefore('@')
                }
                val cipher = credPart.substringBefore(':')
                val password = credPart.substringAfter(':', "")
                o.put("type", "ss")
                o.put("cipher", cipher)
                o.put("password", password)
                o.put("udp", true)
            }
            "hysteria2" -> {
                val u = URI(raw)
                val q = parseQueryParams(u.rawQuery)
                o.put("type", "hysteria2")
                o.put("password", urlDecodeSafe(u.rawUserInfo.orEmpty()))
                q["sni"]?.takeIf { it.isNotBlank() }?.let { o.put("sni", it) }
                if (q["insecure"] == "1") o.put("skip-cert-verify", true)
                q["obfs"]?.takeIf { it.isNotBlank() }?.let { o.put("obfs", it) }
                q["obfs-password"]?.takeIf { it.isNotBlank() }?.let { o.put("obfs-password", it) }
            }
            "tuic" -> {
                val u = URI(raw)
                val q = parseQueryParams(u.rawQuery)
                val userInfo = urlDecodeSafe(u.rawUserInfo.orEmpty())
                o.put("type", "tuic")
                o.put("uuid", userInfo.substringBefore(':'))
                o.put("password", userInfo.substringAfter(':', ""))
                q["sni"]?.takeIf { it.isNotBlank() }?.let { o.put("sni", it) }
                o.put("congestion-controller", q["congestion_control"].orEmpty().ifBlank { "bbr" })
            }
            "socks5" -> {
                val u = URI(raw)
                o.put("type", "socks5")
                u.rawUserInfo?.takeIf { it.isNotBlank() }?.let {
                    val dec = urlDecodeSafe(it)
                    o.put("username", dec.substringBefore(':'))
                    o.put("password", dec.substringAfter(':', ""))
                }
            }
            else -> {
                val u = URI(raw)
                o.put("type", "http")
                if (node.protocol.equals("https", ignoreCase = true)) o.put("tls", true)
                u.rawUserInfo?.takeIf { it.isNotBlank() }?.let {
                    val dec = urlDecodeSafe(it)
                    o.put("username", dec.substringBefore(':'))
                    o.put("password", dec.substringAfter(':', ""))
                }
            }
        }
        return o
    }

    // ==================== Sing-box JSON Generator ====================

    private fun injectSingboxLocalPort(rawJson: String, localPort: Int): String {
        return runCatching {
            val root = JSONObject(rawJson)
            val inbounds = JSONArray().put(
                JSONObject().apply {
                    put("type", "mixed")
                    put("tag", "mixed-in")
                    put("listen", "127.0.0.1")
                    put("listen_port", localPort)
                },
            )
            root.put("inbounds", inbounds)
            root.toString(2)
        }.getOrDefault(rawJson)
    }

    private fun buildSingboxJson(node: ProxyNode, dnsServer: String, localPort: Int): String {
        val outbound = buildSingboxOutbound(node)
        val root = JSONObject().apply {
            put("log", JSONObject().put("level", "warn"))
            put(
                "dns",
                JSONObject().apply {
                    put(
                        "servers",
                        JSONArray().put(
                            JSONObject().apply {
                                put("tag", "remote-dns")
                                put("address", dnsServer.trim().ifBlank { "1.1.1.1" })
                            },
                        ),
                    )
                },
            )
            put(
                "inbounds",
                JSONArray().put(
                    JSONObject().apply {
                        put("type", "mixed")
                        put("tag", "mixed-in")
                        put("listen", "127.0.0.1")
                        put("listen_port", localPort)
                    },
                ),
            )
            put(
                "outbounds",
                JSONArray()
                    .put(outbound)
                    .put(JSONObject().put("type", "direct").put("tag", "direct")),
            )
            put("route", JSONObject().put("final", "proxy"))
        }
        return root.toString(2)
    }

    private fun buildSingboxOutbound(node: ProxyNode): JSONObject {
        val o = JSONObject()
        o.put("tag", "proxy")
        o.put("server", node.server)
        o.put("server_port", node.port)
        val raw = node.rawUri

        when (node.protocol.lowercase(Locale.US)) {
            "vless" -> {
                val u = URI(raw)
                val q = parseQueryParams(u.rawQuery)
                o.put("type", "vless")
                o.put("uuid", urlDecodeSafe(u.rawUserInfo.orEmpty()))
                q["flow"]?.takeIf { it.isNotBlank() }?.let { o.put("flow", it) }
                val sec = q["security"].orEmpty().lowercase(Locale.US)
                if (sec == "tls" || sec == "reality") {
                    o.put(
                        "tls",
                        JSONObject().apply {
                            put("enabled", true)
                            q["sni"]?.takeIf { it.isNotBlank() }?.let { put("server_name", it) }
                            q["fp"]?.takeIf { it.isNotBlank() }?.let {
                                put("utls", JSONObject().put("enabled", true).put("fingerprint", it))
                            }
                            if (sec == "reality") {
                                put(
                                    "reality",
                                    JSONObject().apply {
                                        put("enabled", true)
                                        q["pbk"]?.let { put("public_key", it) }
                                        q["sid"]?.let { put("short_id", it) }
                                    },
                                )
                            }
                        },
                    )
                }
                val netType = q["type"].orEmpty().lowercase(Locale.US)
                if (netType == "ws") {
                    o.put(
                        "transport",
                        JSONObject().apply {
                            put("type", "ws")
                            put("path", q["path"].orEmpty().ifBlank { "/" })
                            q["host"]?.takeIf { it.isNotBlank() }?.let {
                                put("headers", JSONObject().put("Host", it))
                            }
                        },
                    )
                } else if (netType == "grpc") {
                    o.put(
                        "transport",
                        JSONObject().put("type", "grpc").put("service_name", q["serviceName"].orEmpty()),
                    )
                }
            }
            "vmess" -> {
                val j = JSONObject(decodeBase64Flexible(raw.substringAfter("://")))
                o.put("type", "vmess")
                o.put("uuid", j.optString("id"))
                o.put("alter_id", j.optInt("aid", 0))
                o.put("security", j.optString("scy").ifBlank { "auto" })
                if (j.optString("tls").equals("tls", ignoreCase = true)) {
                    o.put(
                        "tls",
                        JSONObject().apply {
                            put("enabled", true)
                            j.optString("sni").ifBlank { j.optString("host") }
                                .takeIf { it.isNotBlank() }?.let { put("server_name", it) }
                        },
                    )
                }
                if (j.optString("net") == "ws") {
                    o.put(
                        "transport",
                        JSONObject().apply {
                            put("type", "ws")
                            put("path", j.optString("path").ifBlank { "/" })
                            j.optString("host").takeIf { it.isNotBlank() }?.let {
                                put("headers", JSONObject().put("Host", it))
                            }
                        },
                    )
                }
            }
            "trojan" -> {
                val u = URI(raw)
                val q = parseQueryParams(u.rawQuery)
                o.put("type", "trojan")
                o.put("password", urlDecodeSafe(u.rawUserInfo.orEmpty()))
                o.put(
                    "tls",
                    JSONObject().apply {
                        put("enabled", true)
                        q["sni"]?.takeIf { it.isNotBlank() }?.let { put("server_name", it) }
                        if (q["allowInsecure"] == "1" || q["insecure"] == "1") put("insecure", true)
                    },
                )
            }
            "ss" -> {
                val after = raw.substringAfter("://").substringBefore('#').substringBefore('?')
                val credPart = if (after.contains('@')) {
                    decodeBase64Flexible(after.substringBefore('@'))
                } else {
                    decodeBase64Flexible(after).substringBefore('@')
                }
                o.put("type", "shadowsocks")
                o.put("method", credPart.substringBefore(':'))
                o.put("password", credPart.substringAfter(':', ""))
            }
            "hysteria2" -> {
                val u = URI(raw)
                val q = parseQueryParams(u.rawQuery)
                o.put("type", "hysteria2")
                o.put("password", urlDecodeSafe(u.rawUserInfo.orEmpty()))
                o.put(
                    "tls",
                    JSONObject().apply {
                        put("enabled", true)
                        q["sni"]?.takeIf { it.isNotBlank() }?.let { put("server_name", it) }
                        if (q["insecure"] == "1") put("insecure", true)
                    },
                )
                q["obfs"]?.takeIf { it.isNotBlank() }?.let { obfsType ->
                    o.put(
                        "obfs",
                        JSONObject().put("type", obfsType).put("password", q["obfs-password"].orEmpty()),
                    )
                }
            }
            "tuic" -> {
                val u = URI(raw)
                val q = parseQueryParams(u.rawQuery)
                val userInfo = urlDecodeSafe(u.rawUserInfo.orEmpty())
                o.put("type", "tuic")
                o.put("uuid", userInfo.substringBefore(':'))
                o.put("password", userInfo.substringAfter(':', ""))
                o.put("congestion_control", q["congestion_control"].orEmpty().ifBlank { "bbr" })
                o.put(
                    "tls",
                    JSONObject().apply {
                        put("enabled", true)
                        q["sni"]?.takeIf { it.isNotBlank() }?.let { put("server_name", it) }
                    },
                )
            }
            "socks5" -> {
                val u = URI(raw)
                o.put("type", "socks")
                o.put("version", "5")
                u.rawUserInfo?.takeIf { it.isNotBlank() }?.let {
                    val dec = urlDecodeSafe(it)
                    o.put("username", dec.substringBefore(':'))
                    o.put("password", dec.substringAfter(':', ""))
                }
            }
            else -> {
                val u = URI(raw)
                o.put("type", "http")
                if (node.protocol.equals("https", ignoreCase = true)) {
                    o.put("tls", JSONObject().put("enabled", true))
                }
                u.rawUserInfo?.takeIf { it.isNotBlank() }?.let {
                    val dec = urlDecodeSafe(it)
                    o.put("username", dec.substringBefore(':'))
                    o.put("password", dec.substringAfter(':', ""))
                }
            }
        }
        return o
    }

    private fun decodeBase64Flexible(input: String): String {
        val clean = input.trim().replace('-', '+').replace('_', '/').replace("\n", "").replace("\r", "")
        val pad = (4 - clean.length % 4) % 4
        return String(Base64.decode(clean + "=".repeat(pad), Base64.DEFAULT), Charsets.UTF_8)
    }

    private fun urlDecodeSafe(s: String): String =
        runCatching { URLDecoder.decode(s, "UTF-8") }.getOrDefault(s)

    private fun parseQueryParams(rawQuery: String?): Map<String, String> {
        if (rawQuery.isNullOrBlank()) return emptyMap()
        val map = LinkedHashMap<String, String>()
        rawQuery.split('&').forEach { part ->
            val idx = part.indexOf('=')
            if (idx > 0) {
                map[urlDecodeSafe(part.substring(0, idx))] = urlDecodeSafe(part.substring(idx + 1))
            }
        }
        return map
    }

    private fun splitHostPort(hp: String): Pair<String, Int>? {
        val trimmed = hp.trim().trimEnd('/')
        val lastColon = trimmed.lastIndexOf(':')
        if (lastColon <= 0) return null
        val host = trimmed.substring(0, lastColon).trim('[', ']')
        val port = trimmed.substring(lastColon + 1).toIntOrNull() ?: return null
        if (host.isBlank() || port !in 1..65535) return null
        return host to port
    }

    private fun formatCountry(isoCode: String, fallbackZh: String): String {
        val code = isoCode.trim().uppercase(Locale.US)
        if (code.length != 2) return fallbackZh.ifBlank { "未知地区（Unknown）" }
        val loc = Locale("", code)
        val zh = fallbackZh.ifBlank { loc.getDisplayCountry(Locale.SIMPLIFIED_CHINESE) }.ifBlank { code }
        val en = loc.getDisplayCountry(Locale.ENGLISH).ifBlank { code }
        return "$zh（$en）"
    }
}
