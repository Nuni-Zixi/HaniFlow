package com.haniglass.app.data

import android.content.Context
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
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

data class NodeProbeResult(
    val nodeId: String,
    /** 测速所属内核 id（mihomo/singbox）；两内核节点 id 可相同，结果按内核隔离。 */
    val modeId: String = "",
    val available: Boolean,
    val latencyMs: Long = -1L,
    val isTesting: Boolean = false,
    val error: String? = null,
)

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
 * - 支持 直连 / HTTP / SOCKS5 / Mihomo (Clash.Meta v1.19) / Sing-box (v1.14.9) 5 种模式；
 * - 无损解析 Clash/Mihomo YAML、Sing-box JSON、Base64 与单行 URI 订阅；
 * - 完整支持 AnyTLS / Hysteria2 / VLESS (TLS & Reality) / VMess / Trojan / Shadowsocks / TUIC / SOCKS5 / HTTP 等全部热门协议，并在 Mihomo ↔ Sing-box 间双向互通；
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

    // 每个节点的可用性与实测延迟（内存态保留，重启软件后自动清空）
    private val _nodeProbeResults = MutableStateFlow<Map<String, NodeProbeResult>>(emptyMap())
    val nodeProbeResults: StateFlow<Map<String, NodeProbeResult>> = _nodeProbeResults.asStateFlow()

    private val _isTestingAllNodes = MutableStateFlow(false)
    val isTestingAllNodes: StateFlow<Boolean> = _isTestingAllNodes.asStateFlow()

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
        _nodeProbeResults.value = emptyMap()
    }

    private fun updateNodeProbe(result: NodeProbeResult) {
        val next = HashMap(_nodeProbeResults.value)
        next[probeKey(result.modeId, result.nodeId)] = result
        _nodeProbeResults.value = next
    }

    companion object {
        /** 节点测速结果的隔离键：内核 + 节点 id，避免两内核同 id 节点互相污染。 */
        fun probeKey(mode: ProxyMode, nodeId: String): String = "${mode.id}:$nodeId"
        fun probeKey(modeId: String, nodeId: String): String = "$modeId:$nodeId"
    }

    /**
     * 并发真实测速全部节点可用性（不干扰当前运行中的代理）：
     * - Mihomo 模式：启动独立临时测速实例（external-controller），调用原生 `/proxies/{tag}/delay` 真实握手探测每个节点；
     * - Sing-box 模式：启动独立临时多入站测速实例，为每个节点分配独立环回 HTTP 入站并并发请求 HTTP 204 实测真实延迟与可用性；
     * - 逐节点即时回写 [nodeProbeResults]，全部完成后自动销毁临时测速进程。
     */
    suspend fun testNodesAvailability(
        nodes: List<ProxyNode>,
        mode: ProxyMode,
    ) = withContext(Dispatchers.IO) {
        if (nodes.isEmpty() || !mode.isKernelMode) return@withContext
        if (_isTestingAllNodes.value) return@withContext
        _isTestingAllNodes.value = true

        // 标记所有待测节点为测试中
        val initialMap = HashMap(_nodeProbeResults.value)
        nodes.forEach { n ->
            initialMap[probeKey(mode, n.id)] = NodeProbeResult(nodeId = n.id, modeId = mode.id, available = false, isTesting = true)
        }
        _nodeProbeResults.value = initialMap

        val dnsServer = prefs.proxySettings.value.dnsServer.ifBlank { "1.1.1.1" }
        try {
            when (mode) {
                ProxyMode.MIHOMO -> probeAllNodesViaMihomo(nodes, dnsServer)
                ProxyMode.SINGBOX -> probeAllNodesViaSingbox(nodes, dnsServer)
                else -> Unit
            }
        } catch (err: Exception) {
            val msg = err.message ?: "Probe failed"
            nodes.forEach { n ->
                if (_nodeProbeResults.value[probeKey(mode, n.id)]?.isTesting == true) {
                    updateNodeProbe(NodeProbeResult(nodeId = n.id, modeId = mode.id, available = false, error = msg))
                }
            }
        } finally {
            _isTestingAllNodes.value = false
        }
    }

    private suspend fun probeAllNodesViaMihomo(nodes: List<ProxyNode>, dnsServer: String) {
        val bin = mihomoBinary()
        require(bin.exists() && bin.length() > 100_000L) { "libmihomo.so missing" }
        val workDir = File(context.filesDir, "proxy_probe_mihomo").apply { mkdirs() }
        val ctrlPort = findFreeLocalPort()

        val tagToNode = LinkedHashMap<String, ProxyNode>()
        val proxyJsonLines = mutableListOf<String>()
        nodes.forEachIndexed { idx, node ->
            val tag = "n_$idx"
            val obj = runCatching {
                when {
                    node.clashJson.isNotBlank() -> JSONObject(node.clashJson)
                    node.singboxJson.isNotBlank() -> singboxOutboundToClashProxy(JSONObject(node.singboxJson))
                    else -> buildMihomoProxyObjectFromUri(node)
                }?.apply { put("name", tag) }
            }.getOrNull()
            if (obj != null) {
                tagToNode[tag] = node
                proxyJsonLines.add("  - $obj")
            } else {
                updateNodeProbe(NodeProbeResult(node.id, modeId = ProxyMode.MIHOMO.id, available = false, error = "Unsupported protocol"))
            }
        }
        if (proxyJsonLines.isEmpty()) return

        val safeDns = dnsServer.trim().ifBlank { "1.1.1.1" }
        val yaml = buildString {
            appendLine("mixed-port: 0")
            appendLine("allow-lan: false")
            appendLine("mode: rule")
            appendLine("log-level: warning")
            appendLine("ipv6: false")
            appendLine("external-controller: 127.0.0.1:$ctrlPort")
            appendLine("dns:")
            appendLine("  enable: true")
            appendLine("  enhanced-mode: normal")
            appendLine("  default-nameserver:")
            appendLine("    - \"223.5.5.5\"")
            appendLine("    - \"119.29.29.29\"")
            appendLine("    - \"1.1.1.1\"")
            appendLine("  nameserver:")
            // delay 接口会先在本机解析测速域名再经节点拨号；明文 UDP DNS 在外部代理
            // fake-ip 劫持 / DPI 污染下会拿到假 IP，导致全部节点误报不可用。
            // 与运行时共用 DoH 优先的 nameserver 列表，保证测速与实际运行一致。
            mihomoNameserverLines(safeDns, dohOnly = true).forEach { appendLine("    - \"$it\"") }
            appendLine("proxies:")
            proxyJsonLines.forEach { appendLine(it) }
            appendLine("rules:")
            appendLine("  - MATCH,DIRECT")
        }
        val cfgFile = File(workDir, "probe.yaml")
        cfgFile.writeText(yaml, Charsets.UTF_8)

        val pb = ProcessBuilder(bin.absolutePath, "-d", workDir.absolutePath, "-f", cfgFile.absolutePath)
            .directory(workDir)
            .redirectErrorStream(true)
        pb.environment()["HOME"] = workDir.absolutePath
        val proc = pb.start()
        val procLog = drainProcessOutput(proc)
        try {
            var ready = false
            for (i in 0 until 30) {
                if (!proc.isAlive) break
                if (probeLocalPort(ctrlPort)) {
                    ready = true
                    break
                }
                delay(100L)
            }
            require(ready && proc.isAlive) {
                val tail = synchronized(procLog) { procLog.takeLast(3).joinToString(" | ") }
                tail.ifBlank { "Mihomo probe kernel failed to start" }
            }

            val client = OkHttpClient.Builder()
                .connectTimeout(6, TimeUnit.SECONDS)
                .readTimeout(12, TimeUnit.SECONDS)
                .build()
            val sem = Semaphore(6)
            val testUrl = "http%3A%2F%2Fwww.gstatic.com%2Fgenerate_204"
            coroutineScope {
                tagToNode.entries.map { (tag, node) ->
                    async(Dispatchers.IO) {
                        sem.withPermit {
                            val res = runCatching {
                                val req = Request.Builder()
                                    .url("http://127.0.0.1:$ctrlPort/proxies/$tag/delay?timeout=10000&url=$testUrl")
                                    .get()
                                    .build()
                                client.newCall(req).execute().use { resp ->
                                    val body = resp.body?.string().orEmpty()
                                    val j = runCatching { JSONObject(body) }.getOrNull()
                                    val d = j?.optLong("delay", -1L) ?: -1L
                                    if (resp.isSuccessful && d > 0L) {
                                        NodeProbeResult(node.id, modeId = ProxyMode.MIHOMO.id, available = true, latencyMs = d)
                                    } else {
                                        val msg = j?.optString("message").orEmpty().ifBlank { "Timeout" }
                                        NodeProbeResult(node.id, modeId = ProxyMode.MIHOMO.id, available = false, error = msg)
                                    }
                                }
                            }.getOrElse { err ->
                                NodeProbeResult(node.id, modeId = ProxyMode.MIHOMO.id, available = false, error = err.message ?: "Timeout")
                            }
                            updateNodeProbe(res)
                        }
                    }
                }.awaitAll()
            }
        } finally {
            runCatching { proc.destroy() }
            runCatching { proc.destroyForcibly() }
        }
    }

    private suspend fun probeAllNodesViaSingbox(nodes: List<ProxyNode>, dnsServer: String) {
        val bin = singboxBinary()
        require(bin.exists() && bin.length() > 100_000L) { "libsingbox.so missing" }
        val workDir = File(context.filesDir, "proxy_probe_singbox").apply { mkdirs() }

        val inbounds = JSONArray()
        val outbounds = JSONArray()
        val rules = JSONArray()
        val portToNode = LinkedHashMap<Int, ProxyNode>()

        val validNodes = mutableListOf<Pair<ProxyNode, JSONObject>>()
        nodes.forEachIndexed { idx, node ->
            val outObj = runCatching {
                when {
                    node.singboxJson.isNotBlank() -> JSONObject(node.singboxJson)
                    node.clashJson.isNotBlank() -> clashProxyToSingboxOutbound(JSONObject(node.clashJson))
                    else -> buildSingboxOutboundFromUri(node)
                }?.apply { put("tag", "node_$idx") }
            }.getOrNull()

            if (outObj != null) {
                validNodes.add(node to outObj)
            } else {
                updateNodeProbe(NodeProbeResult(node.id, modeId = ProxyMode.SINGBOX.id, available = false, error = "Unsupported protocol"))
            }
        }
        if (validNodes.isEmpty()) return

        val reservedPorts = allocateUniqueLocalPorts(validNodes.size)
        validNodes.forEachIndexed { idx, (node, outObj) ->
            val p = reservedPorts[idx]
            val outTag = outObj.getString("tag")
            portToNode[p] = node
            inbounds.put(
                JSONObject().apply {
                    put("type", "http")
                    put("tag", "in_$idx")
                    put("listen", "127.0.0.1")
                    put("listen_port", p)
                },
            )
            outbounds.put(outObj)
            rules.put(
                JSONObject().apply {
                    put("inbound", JSONArray().put("in_$idx"))
                    put("outbound", outTag)
                },
            )
        }
        outbounds.put(JSONObject().put("type", "direct").put("tag", "direct"))

        val root = JSONObject().apply {
            put("log", JSONObject().put("level", "error"))
            put(
                "dns",
                JSONObject().apply {
                    put(
                        "servers",
                        JSONArray()
                            // 测速实例无法像运行时那样把 DNS detour 到单个节点；
                            // 明文 UDP DNS 易被外部代理 fake-ip 劫持/污染，改用 DoH 直连解析
                            .put(buildSingboxDnsServerObject("remote-dns", probeDnsServer(dnsServer)))
                            .put(buildSingboxDnsServerObject("bootstrap-dns", "https://1.1.1.1/dns-query")),
                    )
                    put("final", "remote-dns")
                },
            )
            put("inbounds", inbounds)
            put("outbounds", outbounds)
            put(
                "route",
                JSONObject().apply {
                    put("default_domain_resolver", "bootstrap-dns")
                    put("rules", rules)
                    put("final", "direct")
                },
            )
        }
        val cfgFile = File(workDir, "probe.json")
        cfgFile.writeText(root.toString(), Charsets.UTF_8)

        val pb = ProcessBuilder(bin.absolutePath, "run", "-c", cfgFile.absolutePath, "-D", workDir.absolutePath)
            .directory(workDir)
            .redirectErrorStream(true)
        pb.environment()["HOME"] = workDir.absolutePath
        val proc = pb.start()
        val procLog = drainProcessOutput(proc)
        try {
            val firstPort = portToNode.keys.first()
            var ready = false
            for (i in 0 until 32) {
                if (!proc.isAlive) break
                if (probeLocalPort(firstPort)) {
                    ready = true
                    break
                }
                delay(100L)
            }
            require(ready && proc.isAlive) {
                val tail = synchronized(procLog) { procLog.takeLast(3).joinToString(" | ") }
                tail.ifBlank { "Sing-box probe kernel failed to start" }
            }

            val sem = Semaphore(6)
            coroutineScope {
                portToNode.entries.map { (port, node) ->
                    async(Dispatchers.IO) {
                        sem.withPermit {
                            val res = runCatching {
                                val cli = OkHttpClient.Builder()
                                    .dns(Dns.SYSTEM)
                                    .proxy(Proxy(Proxy.Type.HTTP, InetSocketAddress("127.0.0.1", port)))
                                    .connectTimeout(10, TimeUnit.SECONDS)
                                    .readTimeout(10, TimeUnit.SECONDS)
                                    .build()
                                val startNs = System.nanoTime()
                                val req = Request.Builder()
                                    .url("http://www.gstatic.com/generate_204")
                                    .get()
                                    .build()
                                cli.newCall(req).execute().use { resp ->
                                    val ms = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
                                    if (resp.code in 200..299) {
                                        NodeProbeResult(node.id, modeId = ProxyMode.SINGBOX.id, available = true, latencyMs = ms)
                                    } else {
                                        NodeProbeResult(node.id, modeId = ProxyMode.SINGBOX.id, available = false, error = "HTTP ${resp.code}")
                                    }
                                }
                            }.getOrElse { err ->
                                NodeProbeResult(node.id, modeId = ProxyMode.SINGBOX.id, available = false, error = err.message ?: "Timeout")
                            }
                            updateNodeProbe(res)
                        }
                    }
                }.awaitAll()
            }
        } finally {
            runCatching { proc.destroy() }
            runCatching { proc.destroyForcibly() }
        }
    }

    /**
     * Mihomo nameserver 列表（运行时与节点测速共用，避免两边解析行为不一致）：
     * DoH 优先——明文 UDP DNS 在外部代理 fake-ip 劫持或 DPI 污染下会返回假 IP，
     * 使 delay 测速与实际拨号全部失败；用户填写的 DNS 保留在列表中参与竞速。
     */
    private fun mihomoNameserverLines(safeDns: String, dohOnly: Boolean = false): List<String> {
        val list = mutableListOf<String>()
        if (safeDns.startsWith("https://", ignoreCase = true)) list.add(safeDns)
        list.add("https://1.1.1.1/dns-query")
        list.add("https://8.8.8.8/dns-query")
        // 测速时不放明文 UDP：被劫持的假 IP 响应最快，会在竞速中抢先被采用；
        // 运行时保留明文作兜底（无外部代理时国内直连解析更快/更可达）。
        if (!dohOnly) {
            if (!safeDns.startsWith("https://", ignoreCase = true)) list.add(safeDns)
            list.add("223.5.5.5")
        }
        return list.distinct()
    }

    /** 测速实例专用 DNS：用户未填 DoH/DoT 时改用 DoH，避免明文 UDP 被劫持/污染。 */
    private fun probeDnsServer(dnsServer: String): String {
        val t = dnsServer.trim()
        return if (t.startsWith("https://", ignoreCase = true) || t.startsWith("tls://", ignoreCase = true)) {
            t
        } else {
            "https://1.1.1.1/dns-query"
        }
    }

    /** 持续排空子进程输出（防管道堵塞），保留尾部日志用于启动失败报错。 */
    private fun drainProcessOutput(proc: Process): ArrayDeque<String> {
        val tail = ArrayDeque<String>(20)
        Thread({
            runCatching {
                proc.inputStream.bufferedReader().useLines { lines ->
                    lines.forEach { line ->
                        synchronized(tail) {
                            if (tail.size >= 20) tail.removeFirst()
                            tail.addLast(line)
                        }
                    }
                }
            }
        }, "haniflow-probe-log").apply { isDaemon = true }.start()
        return tail
    }

    private fun allocateUniqueLocalPorts(count: Int): List<Int> {
        val sockets = mutableListOf<java.net.ServerSocket>()
        return try {
            repeat(count) {
                sockets.add(java.net.ServerSocket(0, 1, java.net.InetAddress.getByName("127.0.0.1")))
            }
            sockets.map { it.localPort }
        } finally {
            sockets.forEach { runCatching { it.close() } }
        }
    }

    private fun findFreeLocalPort(): Int = allocateUniqueLocalPorts(1).first()

    fun activeProxySpec(): Pair<Proxy, Pair<String, String>?>? {
        val ps = prefs.effectiveProxySettings
        if (!ps.isProxyActive) return null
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
        val ps = prefs.effectiveProxySettings
        if (!ps.isProxyActive) return ""
        return when (ps.modeEnum) {
            ProxyMode.DIRECT -> ""
            ProxyMode.HTTP -> "HTTP · ${ps.httpHost}:${ps.httpPort}"
            ProxyMode.SOCKS5 -> "SOCKS5 · ${ps.socksHost}:${ps.socksPort}"
            ProxyMode.MIHOMO -> "Mihomo · ${ps.selectedNode?.name ?: "Custom YAML"}"
            ProxyMode.SINGBOX -> "Sing-box · ${ps.selectedNode?.name ?: "Custom JSON"}"
        }
    }

    fun currentDisplayNodeName(): String {
        val ps = prefs.effectiveProxySettings
        return when (ps.modeEnum) {
            ProxyMode.DIRECT -> "Direct"
            ProxyMode.HTTP -> "HTTP (${ps.httpHost.ifBlank { "-" }})"
            ProxyMode.SOCKS5 -> "SOCKS5 (${ps.socksHost.ifBlank { "-" }})"
            ProxyMode.MIHOMO -> ps.selectedNode?.name ?: "Mihomo Custom"
            ProxyMode.SINGBOX -> ps.selectedNode?.name ?: "Sing-box Custom"
        }
    }

    fun currentDisplayServerPort(): String {
        val ps = prefs.effectiveProxySettings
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

    suspend fun applyCurrentProxy(): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val ps = prefs.effectiveProxySettings
            if (!ps.isProxyActive) {
                stopKernelInternal()
                configureGlobalSocksAuth(ps)
                _kernelError.value = null
                _proxyRevision.incrementAndGet()
                return@runCatching Unit
            }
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
        if (ps.isProxyActive && ps.modeEnum == ProxyMode.SOCKS5 && ps.socksUsername.isNotBlank()) {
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
        val yaml = if (ps.rawCustomConfig.trim().contains("proxies:")) {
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

        var ready = false
        for (attempt in 0 until 32) {
            if (!proc.isAlive) break
            if (probeLocalPort(localPort)) {
                ready = true
                break
            }
            delay(100L)
        }

        if (!ready || !proc.isAlive) {
            val tail = synchronized(logTail) { logTail.takeLast(5).joinToString(" | ") }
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
     * 独立隔离测试指定代理配置（绝不开启、修改或影响全局运行中的代理状态）：
     * - HTTP / SOCKS5：通过临时 OkHttpClient 直接连向目标代理测速；
     * - Mihomo / Sing-box：启动独立临时一次性测速进程在随机空闲端口测完即销毁，绝不自动启用全局代理！
     */
    suspend fun testCurrentProxy(
        targetSettings: ProxySettings? = null,
        // 草稿配置（临时代理弹窗）测试默认不写全局结果，避免污染线路延迟标签；
        // 全局代理页测试的是当前生效配置草稿，由调用方显式要求发布
        publishResult: Boolean = targetSettings == null,
    ): ProxyTestResult = withContext(Dispatchers.IO) {
        _isTesting.value = true
        val ps = targetSettings ?: prefs.proxySettings.value
        val nodeName = when (ps.modeEnum) {
            ProxyMode.DIRECT -> "Direct"
            ProxyMode.HTTP -> "HTTP (${ps.httpHost.ifBlank { "-" }})"
            ProxyMode.SOCKS5 -> "SOCKS5 (${ps.socksHost.ifBlank { "-" }})"
            ProxyMode.MIHOMO -> ps.selectedNode?.name ?: "Mihomo Custom"
            ProxyMode.SINGBOX -> ps.selectedNode?.name ?: "Sing-box Custom"
        }
        val dnsText = ps.dnsServer.ifBlank { "1.1.1.1" }

        var tempProbeProcess: Process? = null
        val res = runCatching {
            val spec: Pair<Proxy, Pair<String, String>?> = when (ps.modeEnum) {
                ProxyMode.DIRECT -> error("Please select a proxy mode first")
                ProxyMode.HTTP -> {
                    require(ps.httpHost.isNotBlank() && ps.httpPort in 1..65535) {
                        "HTTP proxy host or port is invalid"
                    }
                    val auth = if (ps.httpUsername.isNotBlank()) ps.httpUsername to ps.httpPassword else null
                    Proxy(Proxy.Type.HTTP, InetSocketAddress(ps.httpHost.trim(), ps.httpPort)) to auth
                }
                ProxyMode.SOCKS5 -> {
                    require(ps.socksHost.isNotBlank() && ps.socksPort in 1..65535) {
                        "SOCKS5 proxy host or port is invalid"
                    }
                    val auth = if (ps.socksUsername.isNotBlank()) ps.socksUsername to ps.socksPassword else null
                    Proxy(Proxy.Type.SOCKS, InetSocketAddress(ps.socksHost.trim(), ps.socksPort)) to auth
                }
                ProxyMode.MIHOMO -> {
                    val bin = mihomoBinary()
                    require(bin.exists() && bin.length() > 100_000L) { "libmihomo.so not packaged in APK" }
                    val workDir = File(context.filesDir, "proxy_single_probe_mihomo").apply { mkdirs() }
                    val probePort = findFreeLocalPort()
                    val yaml = if (ps.rawCustomConfig.trim().contains("proxies:")) {
                        injectMihomoLocalPort(ps.rawCustomConfig, probePort)
                    } else {
                        val node = ps.selectedNode ?: error("Please import and select a proxy node first")
                        buildMihomoYaml(node, dnsText, probePort)
                    }
                    val cfgFile = File(workDir, "single_probe.yaml")
                    cfgFile.writeText(yaml, Charsets.UTF_8)
                    val pb = ProcessBuilder(bin.absolutePath, "-d", workDir.absolutePath, "-f", cfgFile.absolutePath)
                        .directory(workDir)
                        .redirectErrorStream(true)
                    pb.environment()["HOME"] = workDir.absolutePath
                    val proc = pb.start()
                    tempProbeProcess = proc
                    var ready = false
                    for (i in 0 until 32) {
                        if (!proc.isAlive) break
                        if (probeLocalPort(probePort)) {
                            ready = true
                            break
                        }
                        delay(100L)
                    }
                    require(ready && proc.isAlive) { "Mihomo probe instance failed to start" }
                    Proxy(Proxy.Type.HTTP, InetSocketAddress("127.0.0.1", probePort)) to null
                }
                ProxyMode.SINGBOX -> {
                    val bin = singboxBinary()
                    require(bin.exists() && bin.length() > 100_000L) { "libsingbox.so not packaged in APK" }
                    val workDir = File(context.filesDir, "proxy_single_probe_singbox").apply { mkdirs() }
                    val probePort = findFreeLocalPort()
                    val jsonText = if (ps.rawCustomConfig.trim().startsWith("{")) {
                        injectSingboxLocalPort(ps.rawCustomConfig, probePort)
                    } else {
                        val node = ps.selectedNode ?: error("Please import and select a proxy node first")
                        buildSingboxJson(node, dnsText, probePort)
                    }
                    val cfgFile = File(workDir, "single_probe.json")
                    cfgFile.writeText(jsonText, Charsets.UTF_8)
                    val pb = ProcessBuilder(bin.absolutePath, "run", "-c", cfgFile.absolutePath, "-D", workDir.absolutePath)
                        .directory(workDir)
                        .redirectErrorStream(true)
                    pb.environment()["HOME"] = workDir.absolutePath
                    val proc = pb.start()
                    tempProbeProcess = proc
                    var ready = false
                    for (i in 0 until 32) {
                        if (!proc.isAlive) break
                        if (probeLocalPort(probePort)) {
                            ready = true
                            break
                        }
                        delay(100L)
                    }
                    require(ready && proc.isAlive) { "Sing-box probe instance failed to start" }
                    Proxy(Proxy.Type.HTTP, InetSocketAddress("127.0.0.1", probePort)) to null
                }
            }

            val builder = OkHttpClient.Builder()
                .dns(Dns.SYSTEM)
                .proxy(spec.first)
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(12, TimeUnit.SECONDS)
                .writeTimeout(10, TimeUnit.SECONDS)

            val auth = spec.second
            if (auth != null && spec.first.type() == Proxy.Type.HTTP) {
                val cred = Credentials.basic(auth.first, auth.second)
                builder.proxyAuthenticator { _, response ->
                    response.request.newBuilder().header("Proxy-Authorization", cred).build()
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

            runCatching {
                val req = Request.Builder()
                    .url("http://ip-api.com/json/?fields=status,message,country,countryCode,isp,org,as,hosting,proxy,mobile,query&lang=zh-CN")
                    .header("User-Agent", "HaniFlow-ProxyProbe/3.9")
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

            if (exitIp.isBlank()) {
                val req = Request.Builder()
                    .url("https://ipwho.is/")
                    .header("User-Agent", "HaniFlow-ProxyProbe/3.9")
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

        // 销毁一次性临时测速进程，确保绝不残留或干扰全局代理状态
        runCatching { tempProbeProcess?.destroy() }
        runCatching { tempProbeProcess?.destroyForcibly() }

        if (publishResult) {
            _lastTestResult.value = res
        }
        _isTesting.value = false
        res
    }

    /**
     * 拉取远程订阅链接：
     * - 自动兼容 Clash / Mihomo YAML、Sing-box JSON、Base64 节点列表与纯文本 URI；
     * - 针对常见订阅转换参数自动容错：若 `?t=singbox` 返回 HTTP 400（部分转换端要求带连字符 `sing-box`），自动重试 `sing-box` 及无参数地址！
     */
    suspend fun fetchSubscription(url: String, preferredMode: ProxyMode? = null): Result<List<ProxyNode>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val trimmed = url.trim()
                require(trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
                    "Subscription URL must start with http:// or https://"
                }

                val candidateUrls = buildList {
                    add(trimmed)
                    if (trimmed.contains("=singbox", ignoreCase = true)) {
                        add(trimmed.replace(Regex("=singbox", RegexOption.IGNORE_CASE), "=sing-box"))
                    } else if (trimmed.contains("=sing-box", ignoreCase = true)) {
                        add(trimmed.replace(Regex("=sing-box", RegexOption.IGNORE_CASE), "=singbox"))
                    }
                    if (trimmed.contains('?')) {
                        add(trimmed.substringBefore('?'))
                    }
                }.distinct()

                val isSingboxUa = preferredMode == ProxyMode.SINGBOX ||
                    trimmed.contains("sing", ignoreCase = true)
                val ua = if (isSingboxUa) {
                    "SFA/1.14.9 (sing-box 1.14.9)"
                } else {
                    "clash-verge/v2.0.0 mihomo/1.19.35"
                }

                val client = OkHttpClient.Builder()
                    .connectTimeout(12, TimeUnit.SECONDS)
                    .readTimeout(20, TimeUnit.SECONDS)
                    .followRedirects(true)
                    .followSslRedirects(true)
                    .build()

                var lastError: String? = null
                for (candUrl in candidateUrls) {
                    val req = Request.Builder()
                        .url(candUrl)
                        .header("User-Agent", ua)
                        .header("Accept", "*/*")
                        .get()
                        .build()
                    val attemptResult = runCatching {
                        client.newCall(req).execute().use { resp ->
                            if (!resp.isSuccessful) {
                                error("Subscription HTTP ${resp.code}")
                            }
                            resp.body?.string().orEmpty()
                        }
                    }
                    val body = attemptResult.getOrElse { err ->
                        lastError = err.message
                        continue
                    }
                    val nodes = parseNodesFromText(body)
                    if (nodes.isNotEmpty()) {
                        return@runCatching nodes
                    }
                    lastError = "No supported nodes found in subscription"
                }
                error(lastError ?: "No supported nodes found in subscription")
            }
        }

    /**
     * 全格式无损节点解析器：
     * 1) Sing-box JSON（`{"outbounds": [...]}` 或 JSON 数组）
     * 2) Clash / Mihomo YAML（`proxies:` 块级缩进格式及单行 `{...}` 流式格式）
     * 3) Base64 或明文节点 URI（anytls / hysteria2 / hy2 / vless / vmess / trojan / ss / tuic / socks5 / http）
     */
    fun parseNodesFromText(rawText: String): List<ProxyNode> {
        val trimmed = rawText.trim()
        if (trimmed.isBlank()) return emptyList()

        // 1. Sing-box JSON 格式
        if (trimmed.startsWith("{") || trimmed.startsWith("[")) {
            val sbNodes = parseSingboxJsonNodes(trimmed)
            if (sbNodes.isNotEmpty()) return sbNodes
        }

        // 2. Clash / Mihomo YAML 格式（包含 proxies: 段落）
        if (Regex("""(?m)^\s*proxies\s*:""").containsMatchIn(trimmed)) {
            val clashNodes = parseClashYamlNodes(trimmed)
            if (clashNodes.isNotEmpty()) return clashNodes
        }

        // 3. Base64 或纯文本 URI 列表
        val decodedText = if (!trimmed.contains("://") && trimmed.length >= 16) {
            runCatching { decodeBase64Flexible(trimmed) }.getOrDefault(trimmed)
        } else {
            trimmed
        }

        // 解码后若本身是 Clash YAML 或 Sing-box JSON 也顺带解析
        val dt = decodedText.trim()
        if (dt.startsWith("{") || dt.startsWith("[")) {
            val sbNodes = parseSingboxJsonNodes(dt)
            if (sbNodes.isNotEmpty()) return sbNodes
        }
        if (Regex("""(?m)^\s*proxies\s*:""").containsMatchIn(dt)) {
            val clashNodes = parseClashYamlNodes(dt)
            if (clashNodes.isNotEmpty()) return clashNodes
        }

        val supportedPrefixes = listOf(
            "anytls://", "vless://", "vmess://", "trojan://", "ss://",
            "hysteria2://", "hy2://", "tuic://", "socks5://", "socks://", "http://", "https://",
        )
        return decodedText.lines()
            .map { it.trim() }
            .filter { line -> supportedPrefixes.any { line.startsWith(it, ignoreCase = true) } }
            .mapNotNull { parseSingleNodeUri(it) }
            .distinctBy { "${it.protocol}|${it.server}|${it.port}|${it.name}" }
    }

    // ==================== Sing-box JSON Subscription Parser ====================

    private fun parseSingboxJsonNodes(jsonText: String): List<ProxyNode> {
        val metaTypes = setOf("direct", "block", "dns", "selector", "urltest")
        return runCatching {
            val arr = if (jsonText.trim().startsWith("[")) {
                JSONArray(jsonText)
            } else {
                JSONObject(jsonText).optJSONArray("outbounds") ?: return emptyList()
            }
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val type = obj.optString("type").trim().lowercase(Locale.US)
                    if (type.isBlank() || type in metaTypes) continue
                    val server = obj.optString("server").trim()
                    val port = obj.optInt("server_port", obj.optInt("port", 0))
                    if (server.isBlank() || port !in 1..65535) continue
                    val tag = obj.optString("tag").ifBlank { "$server:$port" }
                    val clashObj = singboxOutboundToClashProxy(obj)
                    add(
                        ProxyNode(
                            id = UUID.randomUUID().toString(),
                            name = tag,
                            protocol = type,
                            server = server,
                            port = port,
                            rawUri = "",
                            clashJson = clashObj?.toString().orEmpty(),
                            singboxJson = obj.toString(),
                        ),
                    )
                }
            }.distinctBy { "${it.protocol}|${it.server}|${it.port}|${it.name}" }
        }.getOrDefault(emptyList())
    }

    // ==================== Clash / Mihomo YAML `proxies:` Parser ====================

    private fun parseClashYamlNodes(yamlText: String): List<ProxyNode> {
        val lines = yamlText.lines()
        val proxiesLineIdx = lines.indexOfFirst { it.trimStart().startsWith("proxies:") && !it.trimStart().startsWith("#") }
        if (proxiesLineIdx < 0) return emptyList()
        val proxiesIndent = lines[proxiesLineIdx].indexOfFirst { !it.isWhitespace() }.coerceAtLeast(0)

        // 收集 proxies: 段落内全部有效行（直到同级或更外层的下一个顶级键）
        val sectionLines = mutableListOf<String>()
        for (i in (proxiesLineIdx + 1) until lines.size) {
            val raw = lines[i]
            val trimmed = raw.trim()
            if (trimmed.isEmpty() || trimmed.startsWith("#")) continue
            val indent = raw.indexOfFirst { !it.isWhitespace() }
            if (indent <= proxiesIndent && !trimmed.startsWith("-")) break
            sectionLines.add(raw)
        }
        if (sectionLines.isEmpty()) return emptyList()

        // 按节点条目切分（识别 `- ` 列表项起始缩进）
        val firstDashIndent = sectionLines.firstOrNull { it.trimStart().startsWith("-") }
            ?.indexOfFirst { !it.isWhitespace() } ?: return emptyList()

        val rawItems = mutableListOf<List<String>>()
        var currentItem = mutableListOf<String>()
        for (line in sectionLines) {
            val indent = line.indexOfFirst { !it.isWhitespace() }
            val trimmed = line.trimStart()
            if (indent == firstDashIndent && trimmed.startsWith("-")) {
                if (currentItem.isNotEmpty()) rawItems.add(currentItem)
                currentItem = mutableListOf(line)
            } else if (currentItem.isNotEmpty()) {
                currentItem.add(line)
            }
        }
        if (currentItem.isNotEmpty()) rawItems.add(currentItem)

        val nodes = mutableListOf<ProxyNode>()
        for (itemLines in rawItems) {
            val obj = parseSingleClashProxyItem(itemLines) ?: continue
            val type = obj.optString("type").trim().lowercase(Locale.US)
            val server = obj.optString("server").trim()
            val port = obj.optInt("port", 0)
            if (type.isBlank() || server.isBlank() || port !in 1..65535) continue
            val name = obj.optString("name").ifBlank { "$server:$port" }
            val sbObj = clashProxyToSingboxOutbound(obj)
            nodes.add(
                ProxyNode(
                    id = UUID.randomUUID().toString(),
                    name = name,
                    protocol = type,
                    server = server,
                    port = port,
                    rawUri = "",
                    clashJson = obj.toString(),
                    singboxJson = sbObj?.toString().orEmpty(),
                ),
            )
        }
        return nodes.distinctBy { "${it.protocol}|${it.server}|${it.port}|${it.name}" }
    }

    private fun parseSingleClashProxyItem(itemLines: List<String>): JSONObject? {
        if (itemLines.isEmpty()) return null
        val firstAfterDash = itemLines.first().trimStart().removePrefix("-").trim()
        // 情况 A：单行流式 YAML `- {name: xxx, type: anytls, server: 1.2.3.4, port: 443, ...}`
        if (firstAfterDash.startsWith("{")) {
            return parseYamlFlowObject(firstAfterDash)
        }
        // 情况 B：多行缩进块级 YAML
        val normalized = mutableListOf<Pair<Int, String>>()
        val dashIdx = itemLines.first().indexOf('-')
        if (firstAfterDash.isNotEmpty()) {
            normalized.add((dashIdx + 2) to firstAfterDash)
        }
        for (i in 1 until itemLines.size) {
            val raw = itemLines[i]
            val t = raw.trim()
            if (t.isEmpty() || t.startsWith("#")) continue
            val ind = raw.indexOfFirst { !it.isWhitespace() }
            normalized.add(ind to t)
        }
        return parseIndentedYamlMap(normalized, 0, normalized.firstOrNull()?.first ?: 0).first
    }

    private fun parseIndentedYamlMap(
        lines: List<Pair<Int, String>>,
        startIdx: Int,
        baseIndent: Int,
    ): Pair<JSONObject, Int> {
        val obj = JSONObject()
        var idx = startIdx
        while (idx < lines.size) {
            val (indent, text) = lines[idx]
            if (indent < baseIndent) break
            if (text.startsWith("-")) break
            val colon = findYamlColon(text)
            if (colon <= 0) {
                idx++
                continue
            }
            val key = unquoteYaml(text.substring(0, colon).trim())
            val valStr = stripYamlInlineComment(text.substring(colon + 1).trim())
            if (valStr.isNotEmpty()) {
                obj.put(key, parseYamlScalarOrFlow(valStr))
                idx++
            } else {
                // 嵌套子列表或子对象
                idx++
                if (idx < lines.size && lines[idx].first > indent) {
                    val childIndent = lines[idx].first
                    if (lines[idx].second.startsWith("-")) {
                        val arr = JSONArray()
                        while (idx < lines.size && lines[idx].first >= childIndent) {
                            if (lines[idx].first == childIndent && lines[idx].second.startsWith("-")) {
                                val elem = lines[idx].second.removePrefix("-").trim()
                                arr.put(parseYamlScalarOrFlow(stripYamlInlineComment(elem)))
                                idx++
                            } else {
                                idx++
                            }
                        }
                        obj.put(key, arr)
                    } else {
                        val (childMap, nextIdx) = parseIndentedYamlMap(lines, idx, childIndent)
                        obj.put(key, childMap)
                        idx = nextIdx
                    }
                }
            }
        }
        return obj to idx
    }

    private fun parseYamlFlowObject(raw: String): JSONObject? {
        val inner = raw.trim().removePrefix("{").removeSuffix("}").trim()
        if (inner.isEmpty()) return null
        val obj = JSONObject()
        for (entry in splitTopLevel(inner, ',')) {
            val colon = findYamlColon(entry)
            if (colon <= 0) continue
            val k = unquoteYaml(entry.substring(0, colon).trim())
            val v = entry.substring(colon + 1).trim()
            obj.put(k, parseYamlScalarOrFlow(v))
        }
        return obj
    }

    private fun parseYamlScalarOrFlow(raw: String): Any {
        val s = raw.trim()
        if (s.startsWith("{") && s.endsWith("}")) {
            return parseYamlFlowObject(s) ?: s
        }
        if (s.startsWith("[") && s.endsWith("]")) {
            val inner = s.removePrefix("[").removeSuffix("]").trim()
            val arr = JSONArray()
            if (inner.isNotEmpty()) {
                splitTopLevel(inner, ',').forEach { arr.put(parseYamlScalarOrFlow(it)) }
            }
            return arr
        }
        if ((s.startsWith("\"") && s.endsWith("\"") && s.length >= 2) ||
            (s.startsWith("'") && s.endsWith("'") && s.length >= 2)
        ) {
            return unquoteYaml(s)
        }
        return when (s.lowercase(Locale.US)) {
            "true" -> true
            "false" -> false
            else -> s.toLongOrNull()?.let { l ->
                if (l in Int.MIN_VALUE..Int.MAX_VALUE) l.toInt() else l
            } ?: s
        }
    }

    private fun findYamlColon(s: String): Int {
        var inSingle = false
        var inDouble = false
        for (i in s.indices) {
            val c = s[i]
            if (c == '\'' && !inDouble) inSingle = !inSingle
            else if (c == '"' && !inSingle) inDouble = !inDouble
            else if (c == ':' && !inSingle && !inDouble) {
                if (i == s.lastIndex || s[i + 1].isWhitespace()) return i
            }
        }
        return s.indexOf(':')
    }

    private fun stripYamlInlineComment(s: String): String {
        var inSingle = false
        var inDouble = false
        for (i in s.indices) {
            val c = s[i]
            if (c == '\'' && !inDouble) inSingle = !inSingle
            else if (c == '"' && !inSingle) inDouble = !inDouble
            else if (c == '#' && !inSingle && !inDouble && (i == 0 || s[i - 1].isWhitespace())) {
                return s.substring(0, i).trim()
            }
        }
        return s
    }

    private fun splitTopLevel(s: String, sep: Char): List<String> {
        val res = mutableListOf<String>()
        val cur = StringBuilder()
        var depth = 0
        var inSingle = false
        var inDouble = false
        for (c in s) {
            when {
                c == '\'' && !inDouble -> { inSingle = !inSingle; cur.append(c) }
                c == '"' && !inSingle -> { inDouble = !inDouble; cur.append(c) }
                !inSingle && !inDouble && (c == '{' || c == '[') -> { depth++; cur.append(c) }
                !inSingle && !inDouble && (c == '}' || c == ']') -> { depth--; cur.append(c) }
                !inSingle && !inDouble && depth == 0 && c == sep -> {
                    res.add(cur.toString().trim())
                    cur.clear()
                }
                else -> cur.append(c)
            }
        }
        if (cur.isNotEmpty()) res.add(cur.toString().trim())
        return res
    }

    private fun unquoteYaml(s: String): String {
        val t = s.trim()
        return when {
            t.length >= 2 && t.startsWith("\"") && t.endsWith("\"") ->
                t.substring(1, t.length - 1).replace("\\\"", "\"").replace("\\\\", "\\")
            t.length >= 2 && t.startsWith("'") && t.endsWith("'") ->
                t.substring(1, t.length - 1).replace("''", "'")
            else -> t
        }
    }

    // ==================== Clash ↔ Sing-box Bidirectional Converter ====================

    private fun clashProxyToSingboxOutbound(c: JSONObject): JSONObject? {
        val type = c.optString("type").trim().lowercase(Locale.US)
        val server = c.optString("server").trim()
        val port = c.optInt("port", 0)
        if (type.isBlank() || server.isBlank() || port !in 1..65535) return null

        val sb = JSONObject()
        sb.put("tag", "proxy")
        sb.put("server", server)
        sb.put("server_port", port)

        fun buildTlsObject(forceEnable: Boolean = false): JSONObject? {
            val tlsEnabled = forceEnable || c.optBoolean("tls", false) ||
                c.has("reality-opts") || type in setOf("anytls", "trojan", "hysteria2", "tuic")
            if (!tlsEnabled) return null
            return JSONObject().apply {
                put("enabled", true)
                val sni = c.optString("sni").ifBlank { c.optString("servername") }
                if (sni.isNotBlank()) put("server_name", sni)
                if (c.optBoolean("skip-cert-verify", false)) put("insecure", true)
                c.optJSONArray("alpn")?.takeIf { it.length() > 0 }?.let { put("alpn", it) }
                val fp = c.optString("client-fingerprint")
                if (fp.isNotBlank()) {
                    put("utls", JSONObject().put("enabled", true).put("fingerprint", fp))
                }
                c.optJSONObject("reality-opts")?.let { ro ->
                    put(
                        "reality",
                        JSONObject().apply {
                            put("enabled", true)
                            ro.optString("public-key").takeIf { it.isNotBlank() }?.let { put("public_key", it) }
                            ro.optString("short-id").takeIf { it.isNotBlank() }?.let { put("short_id", it) }
                        },
                    )
                }
            }
        }

        fun applyTransport() {
            val net = c.optString("network").lowercase(Locale.US)
            when (net) {
                "ws" -> {
                    val wsOpts = c.optJSONObject("ws-opts")
                    sb.put(
                        "transport",
                        JSONObject().apply {
                            put("type", "ws")
                            put("path", wsOpts?.optString("path").orEmpty().ifBlank { "/" })
                            wsOpts?.optJSONObject("headers")?.let { put("headers", it) }
                        },
                    )
                }
                "grpc" -> {
                    val gOpts = c.optJSONObject("grpc-opts")
                    sb.put(
                        "transport",
                        JSONObject().apply {
                            put("type", "grpc")
                            put("service_name", gOpts?.optString("grpc-service-name").orEmpty())
                        },
                    )
                }
                "h2" -> {
                    val h2Opts = c.optJSONObject("h2-opts")
                    sb.put(
                        "transport",
                        JSONObject().apply {
                            put("type", "http")
                            put("path", h2Opts?.optString("path").orEmpty().ifBlank { "/" })
                            h2Opts?.optJSONArray("host")?.let { put("host", it) }
                        },
                    )
                }
            }
        }

        when (type) {
            "anytls" -> {
                sb.put("type", "anytls")
                sb.put("password", c.optString("password"))
                buildTlsObject(forceEnable = true)?.let { sb.put("tls", it) }
            }
            "vless" -> {
                sb.put("type", "vless")
                sb.put("uuid", c.optString("uuid"))
                c.optString("flow").takeIf { it.isNotBlank() }?.let { sb.put("flow", it) }
                buildTlsObject()?.let { sb.put("tls", it) }
                applyTransport()
            }
            "vmess" -> {
                sb.put("type", "vmess")
                sb.put("uuid", c.optString("uuid"))
                sb.put("alter_id", c.optInt("alterId", 0))
                sb.put("security", c.optString("cipher").ifBlank { "auto" })
                buildTlsObject()?.let { sb.put("tls", it) }
                applyTransport()
            }
            "trojan" -> {
                sb.put("type", "trojan")
                sb.put("password", c.optString("password"))
                buildTlsObject(forceEnable = true)?.let { sb.put("tls", it) }
                applyTransport()
            }
            "ss", "shadowsocks" -> {
                sb.put("type", "shadowsocks")
                sb.put("method", c.optString("cipher"))
                sb.put("password", c.optString("password"))
            }
            "hysteria2", "hy2" -> {
                sb.put("type", "hysteria2")
                sb.put("password", c.optString("password"))
                buildTlsObject(forceEnable = true)?.let { sb.put("tls", it) }
                val obfs = c.optString("obfs")
                if (obfs.isNotBlank()) {
                    sb.put("obfs", JSONObject().put("type", obfs).put("password", c.optString("obfs-password")))
                }
            }
            "tuic" -> {
                sb.put("type", "tuic")
                sb.put("uuid", c.optString("uuid"))
                sb.put("password", c.optString("password"))
                sb.put("congestion_control", c.optString("congestion-controller").ifBlank { "bbr" })
                buildTlsObject(forceEnable = true)?.let { sb.put("tls", it) }
            }
            "socks5", "socks" -> {
                sb.put("type", "socks")
                sb.put("version", "5")
                c.optString("username").takeIf { it.isNotBlank() }?.let { sb.put("username", it) }
                c.optString("password").takeIf { it.isNotBlank() }?.let { sb.put("password", it) }
            }
            "http", "https" -> {
                sb.put("type", "http")
                c.optString("username").takeIf { it.isNotBlank() }?.let { sb.put("username", it) }
                c.optString("password").takeIf { it.isNotBlank() }?.let { sb.put("password", it) }
                if (type == "https" || c.optBoolean("tls", false)) {
                    buildTlsObject(forceEnable = true)?.let { sb.put("tls", it) }
                }
            }
            else -> return null
        }
        return sb
    }

    private fun singboxOutboundToClashProxy(s: JSONObject): JSONObject? {
        val type = s.optString("type").trim().lowercase(Locale.US)
        val server = s.optString("server").trim()
        val port = s.optInt("server_port", s.optInt("port", 0))
        if (type.isBlank() || server.isBlank() || port !in 1..65535) return null

        val c = JSONObject()
        c.put("name", "HaniFlowNode")
        c.put("server", server)
        c.put("port", port)
        c.put("udp", true)

        fun applyTls() {
            val tls = s.optJSONObject("tls") ?: return
            if (!tls.optBoolean("enabled", false)) return
            c.put("tls", true)
            val sni = tls.optString("server_name")
            if (sni.isNotBlank()) {
                if (type in setOf("anytls", "trojan", "hysteria2", "tuic")) c.put("sni", sni)
                else c.put("servername", sni)
            }
            if (tls.optBoolean("insecure", false)) c.put("skip-cert-verify", true)
            tls.optJSONArray("alpn")?.takeIf { it.length() > 0 }?.let { c.put("alpn", it) }
            tls.optJSONObject("utls")?.optString("fingerprint")?.takeIf { it.isNotBlank() }?.let {
                c.put("client-fingerprint", it)
            }
            tls.optJSONObject("reality")?.takeIf { it.optBoolean("enabled", false) }?.let { r ->
                c.put(
                    "reality-opts",
                    JSONObject().apply {
                        r.optString("public_key").takeIf { it.isNotBlank() }?.let { put("public-key", it) }
                        r.optString("short_id").takeIf { it.isNotBlank() }?.let { put("short-id", it) }
                    },
                )
            }
        }

        fun applyTransport() {
            val tr = s.optJSONObject("transport") ?: return
            val tType = tr.optString("type").lowercase(Locale.US)
            if (tType == "ws") {
                c.put("network", "ws")
                c.put(
                    "ws-opts",
                    JSONObject().apply {
                        put("path", tr.optString("path").ifBlank { "/" })
                        tr.optJSONObject("headers")?.let { put("headers", it) }
                    },
                )
            } else if (tType == "grpc") {
                c.put("network", "grpc")
                c.put("grpc-opts", JSONObject().put("grpc-service-name", tr.optString("service_name")))
            }
        }

        when (type) {
            "anytls" -> {
                c.put("type", "anytls")
                c.put("password", s.optString("password"))
                applyTls()
            }
            "vless" -> {
                c.put("type", "vless")
                c.put("uuid", s.optString("uuid"))
                s.optString("flow").takeIf { it.isNotBlank() }?.let { c.put("flow", it) }
                applyTls()
                applyTransport()
            }
            "vmess" -> {
                c.put("type", "vmess")
                c.put("uuid", s.optString("uuid"))
                c.put("alterId", s.optInt("alter_id", 0))
                c.put("cipher", s.optString("security").ifBlank { "auto" })
                applyTls()
                applyTransport()
            }
            "trojan" -> {
                c.put("type", "trojan")
                c.put("password", s.optString("password"))
                applyTls()
                applyTransport()
            }
            "shadowsocks" -> {
                c.put("type", "ss")
                c.put("cipher", s.optString("method"))
                c.put("password", s.optString("password"))
            }
            "hysteria2" -> {
                c.put("type", "hysteria2")
                c.put("password", s.optString("password"))
                applyTls()
                s.optJSONObject("obfs")?.let { o ->
                    o.optString("type").takeIf { it.isNotBlank() }?.let { c.put("obfs", it) }
                    o.optString("password").takeIf { it.isNotBlank() }?.let { c.put("obfs-password", it) }
                }
            }
            "tuic" -> {
                c.put("type", "tuic")
                c.put("uuid", s.optString("uuid"))
                c.put("password", s.optString("password"))
                c.put("congestion-controller", s.optString("congestion_control").ifBlank { "bbr" })
                applyTls()
            }
            "socks" -> {
                c.put("type", "socks5")
                s.optString("username").takeIf { it.isNotBlank() }?.let { c.put("username", it) }
                s.optString("password").takeIf { it.isNotBlank() }?.let { c.put("password", it) }
            }
            "http" -> {
                c.put("type", "http")
                s.optString("username").takeIf { it.isNotBlank() }?.let { c.put("username", it) }
                s.optString("password").takeIf { it.isNotBlank() }?.let { c.put("password", it) }
                applyTls()
            }
            else -> return null
        }
        return c
    }

    // ==================== URI Parser (AnyTLS / Hy2 / VLESS / VMess / Trojan / SS / TUIC) ====================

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
                    val proto = when (scheme) {
                        "hy2" -> "hysteria2"
                        "socks" -> "socks5"
                        else -> scheme
                    }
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
        val proxyObj = when {
            node.clashJson.isNotBlank() -> JSONObject(node.clashJson).apply { put("name", "HaniFlowNode") }
            node.singboxJson.isNotBlank() -> (singboxOutboundToClashProxy(JSONObject(node.singboxJson))
                ?: error("Unsupported protocol for Mihomo: ${node.protocol}")).apply { put("name", "HaniFlowNode") }
            else -> buildMihomoProxyObjectFromUri(node)
        }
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
            appendLine("  default-nameserver:")
            appendLine("    - \"223.5.5.5\"")
            appendLine("    - \"119.29.29.29\"")
            appendLine("    - \"1.1.1.1\"")
            appendLine("  nameserver:")
            mihomoNameserverLines(safeDns).forEach { appendLine("    - \"$it\"") }
            appendLine("proxies:")
            appendLine("  - $proxyObj")
            appendLine("proxy-groups:")
            appendLine("  - name: GLOBAL")
            appendLine("    type: select")
            appendLine("    proxies:")
            appendLine("      - \"HaniFlowNode\"")
            appendLine("rules:")
            appendLine("  - MATCH,HaniFlowNode")
        }
    }

    private fun buildMihomoProxyObjectFromUri(node: ProxyNode): JSONObject {
        val o = JSONObject()
        o.put("name", "HaniFlowNode")
        o.put("server", node.server)
        o.put("port", node.port)
        val raw = node.rawUri

        when (node.protocol.lowercase(Locale.US)) {
            "anytls" -> {
                val u = URI(raw)
                val q = parseQueryParams(u.rawQuery)
                o.put("type", "anytls")
                o.put("password", urlDecodeSafe(u.rawUserInfo.orEmpty()))
                o.put("udp", true)
                q["sni"]?.takeIf { it.isNotBlank() }?.let { o.put("sni", it) }
                if (q["insecure"] == "1" || q["allowInsecure"] == "1") o.put("skip-cert-verify", true)
                q["fp"]?.takeIf { it.isNotBlank() }?.let { o.put("client-fingerprint", it) }
            }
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
                    if (q["insecure"] == "1" || q["allowInsecure"] == "1") o.put("skip-cert-verify", true)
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
                if (q["type"].equals("ws", ignoreCase = true)) {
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
                o.put("type", "ss")
                o.put("cipher", credPart.substringBefore(':'))
                o.put("password", credPart.substringAfter(':', ""))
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

    // ==================== Sing-box 1.14.9 JSON Generator ====================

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

    private fun buildSingboxDnsServerObject(tag: String, rawDns: String, detour: String? = null): JSONObject {
        val trimmed = rawDns.trim().ifBlank { "1.1.1.1" }
        val obj = JSONObject().put("tag", tag)
        when {
            trimmed.startsWith("https://", ignoreCase = true) -> {
                val u = runCatching { URI(trimmed) }.getOrNull()
                obj.put("type", "https")
                obj.put("server", u?.host?.ifBlank { "1.1.1.1" } ?: "1.1.1.1")
                obj.put("path", u?.rawPath?.ifBlank { "/dns-query" } ?: "/dns-query")
                if (u != null && u.port in 1..65535) obj.put("server_port", u.port)
            }
            trimmed.startsWith("tls://", ignoreCase = true) -> {
                val u = runCatching { URI(trimmed) }.getOrNull()
                obj.put("type", "tls")
                obj.put("server", u?.host?.ifBlank { "1.1.1.1" } ?: "1.1.1.1")
                if (u != null && u.port in 1..65535) obj.put("server_port", u.port)
            }
            else -> {
                val cleanHost = trimmed.removePrefix("udp://").removePrefix("tcp://").substringBefore(':')
                val port = trimmed.substringAfter(':', "").toIntOrNull()
                obj.put("type", "udp")
                obj.put("server", cleanHost.ifBlank { "1.1.1.1" })
                if (port != null && port in 1..65535) obj.put("server_port", port)
            }
        }
        if (!detour.isNullOrBlank()) {
            obj.put("detour", detour)
        }
        return obj
    }

    /**
     * 严格遵循 Sing-box 1.14.9 最新 Schema（彻底移除 1.14 已废弃的 legacy address DNS 写法）：
     * 使用显式 `type: udp/https/tls` + `bootstrap-dns (223.5.5.5)` 避免 Android 缺少 /etc/resolv.conf 导致解析失败。
     */
    private fun buildSingboxJson(node: ProxyNode, dnsServer: String, localPort: Int): String {
        val outbound = when {
            node.singboxJson.isNotBlank() -> JSONObject(node.singboxJson).apply { put("tag", "proxy") }
            node.clashJson.isNotBlank() -> (clashProxyToSingboxOutbound(JSONObject(node.clashJson))
                ?: error("Unsupported protocol for Sing-box: ${node.protocol}")).apply { put("tag", "proxy") }
            else -> buildSingboxOutboundFromUri(node)
        }
        val root = JSONObject().apply {
            put("log", JSONObject().put("level", "warn"))
            put(
                "dns",
                JSONObject().apply {
                    put(
                        "servers",
                        JSONArray()
                            .put(buildSingboxDnsServerObject("remote-dns", dnsServer, detour = "proxy"))
                            .put(buildSingboxDnsServerObject("bootstrap-dns", "223.5.5.5")),
                    )
                    put("final", "remote-dns")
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
            put(
                "route",
                JSONObject().apply {
                    put("default_domain_resolver", "bootstrap-dns")
                    put("final", "proxy")
                },
            )
        }
        return root.toString(2)
    }

    private fun buildSingboxOutboundFromUri(node: ProxyNode): JSONObject {
        val o = JSONObject()
        o.put("tag", "proxy")
        o.put("server", node.server)
        o.put("server_port", node.port)
        val raw = node.rawUri

        when (node.protocol.lowercase(Locale.US)) {
            "anytls" -> {
                val u = URI(raw)
                val q = parseQueryParams(u.rawQuery)
                o.put("type", "anytls")
                o.put("password", urlDecodeSafe(u.rawUserInfo.orEmpty()))
                o.put(
                    "tls",
                    JSONObject().apply {
                        put("enabled", true)
                        q["sni"]?.takeIf { it.isNotBlank() }?.let { put("server_name", it) }
                        if (q["insecure"] == "1" || q["allowInsecure"] == "1") put("insecure", true)
                        q["fp"]?.takeIf { it.isNotBlank() }?.let {
                            put("utls", JSONObject().put("enabled", true).put("fingerprint", it))
                        }
                    },
                )
            }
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
                            if (q["insecure"] == "1" || q["allowInsecure"] == "1") put("insecure", true)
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
        // 台湾是中国不可分割的一部分：无论检测源返回何种称呼，统一显示为中国台湾
        if (code == "TW") return "中国台湾（Taiwan）"
        val loc = Locale("", code)
        val zh = fallbackZh.ifBlank { loc.getDisplayCountry(Locale.SIMPLIFIED_CHINESE) }.ifBlank { code }
        val en = loc.getDisplayCountry(Locale.ENGLISH).ifBlank { code }
        return "$zh（$en）"
    }
}
