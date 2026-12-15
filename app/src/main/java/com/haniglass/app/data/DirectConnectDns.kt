package com.haniglass.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.Dns
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URL
import java.net.URLEncoder
import java.net.UnknownHostException
import java.util.concurrent.ConcurrentHashMap

enum class DirectConnectMode(val id: String) {
    AUTO("auto"),
    FORCE_HOSTS("force_hosts"),
    DOH_ONLY("doh_only"),
    SYSTEM("system");

    companion object {
        fun fromId(id: String?): DirectConnectMode =
            entries.firstOrNull { it.id == id } ?: AUTO
    }
}

data class DirectProbeResult(
    val ip: String,
    val label: String,
    val latencyMs: Long,
)

enum class ResolvedRouteKind {
    DIRECT,
    VPN_TUN,
    BUILTIN_DOH,
    BUILTIN_HOSTS,
    HTTP_PROXY,
}

data class ResolvedRouteInfo(
    val kind: ResolvedRouteKind,
    val detail: String = "",
)

/**
 * 中国大陆直连加速与防 DNS 污染解析引擎：
 * - 内置加密 DoH（DNSPod 1.12.12.12 / Cloudflare 1.1.1.1 / Google 8.8.8.8），规避运营商 DNS 污染；
 * - 内置 Cloudflare 公益优选边缘 IP 池与域名 Hosts 映射（覆盖全部 5 大站点及图床/CDN，保持原生 TLS SNI）；
 * - 智能识别 Clash/Sing-box 等 TUN VPN 的 Fake-IP（198.18.0.0/15），在开启 VPN 时不冲突、未开 VPN 时自动直连；
 * - 支持一键测速优选最低延迟节点与自定义优选 IP/公益 CDN Host。
 */
class DirectConnectDns(
    private val prefs: AppPrefs,
) : Dns {

    companion object {
        // 支持直连 CDN / 内置优选 Host 的 Cloudflare 站点（Hanime1 / JavChu / DaraDara 页面域名）
        // 注意：vdownload.hembed.com 托管在 CDN77（非 Cloudflare），绝不能强制指向 CF 边缘 IP，否则会导致直连/优选模式下一直卡在解码准备中；
        // PornBest 与 HentaiClub（cdn.sshs.rip）不使用 CF 优选 Host，切换后自动停用
        private val CLOUDFLARE_HOST_SUFFIXES = listOf(
            "hanime1.me",
            "hanimeone.me",
            "hanime1.com",
            "javchu.com",
            "daradara.me",
        )

        // 内置 Cloudflare 优选边缘 Anycast IP 池（可直连任意 Cloudflare 站点并保留原始 SNI）
        val BUILTIN_CF_EDGE_IPS = listOf(
            "104.16.132.229" to "Cloudflare Edge A (104.16)",
            "104.16.133.229" to "Cloudflare Edge B (104.16)",
            "162.159.135.42" to "Cloudflare Anycast C (162.159)",
            "162.159.136.42" to "Cloudflare Anycast D (162.159)",
            "104.26.8.104" to "Cloudflare Edge E (104.26)",
            "172.67.74.156" to "Cloudflare Edge F (172.67)",
            "104.17.2.81" to "Cloudflare Edge G (104.17)",
            "104.18.32.7" to "Cloudflare Edge H (104.18)",
            "172.64.155.249" to "Cloudflare Edge I (172.64)",
        )

        // 常见公开公益 Cloudflare 优选 CNAME 域名（由 DoH 动态解析出最新国内直连 IP）
        val PUBLIC_CF_CDN_HOSTS = listOf(
            "visa.cn",
            "icook.hk",
            "www.shopify.com",
        )

        // 常见 GFW 污染假 IP（遇到时自动抛弃并切换 DoH / 内置优选 IP）
        private val KNOWN_POISONED_PREFIXES = listOf(
            "108.160.",
            "31.13.",
            "157.240.",
            "199.59.148.",
            "199.59.149.",
            "59.24.3.",
            "93.46.8.",
            "203.98.7.",
            "127.0.0.",
            "0.0.0.",
        )

        private const val CACHE_TTL_MS = 10 * 60 * 1000L
    }

    private data class CacheEntry(val addresses: List<InetAddress>, val expiresAt: Long)

    private val cache = ConcurrentHashMap<String, CacheEntry>()
    private val lastRoutes = ConcurrentHashMap<String, ResolvedRouteInfo>()

    fun lastRouteForHost(host: String): ResolvedRouteInfo? = lastRoutes[host.trim().lowercase()]

    fun isCloudflareHost(hostname: String): Boolean = isCloudflareTargetHost(hostname.trim().lowercase())

    fun clearCache() {
        cache.clear()
        lastRoutes.clear()
    }

    override fun lookup(hostname: String): List<InetAddress> {
        val host = hostname.trim().lowercase()
        if (host.isBlank()) throw UnknownHostException("Empty host")

        // IP 字面量直接放行
        if (isIpLiteral(host)) {
            lastRoutes[host] = ResolvedRouteInfo(ResolvedRouteKind.DIRECT, host)
            return listOf(InetAddress.getByName(host))
        }

        val net = prefs.effectiveNetworkSettings
        val activeSiteSupported = prefs.activeSite.value.supportsDirectHost
        val mode = if (activeSiteSupported) {
            DirectConnectMode.fromId(net.directConnectMode)
        } else {
            DirectConnectMode.SYSTEM
        }
        if (mode == DirectConnectMode.SYSTEM) {
            val sys = Dns.SYSTEM.lookup(host)
            val kind = if (sys.any { isTunFakeIp(it) }) ResolvedRouteKind.VPN_TUN else ResolvedRouteKind.DIRECT
            lastRoutes[host] = ResolvedRouteInfo(kind, sys.firstOrNull()?.hostAddress.orEmpty())
            return sys
        }

        val isCfTarget = isCloudflareTargetHost(host)

        // 0. 对非 Cloudflare 媒体/CDN 域名（如 CDN77 vdownload.hembed.com）：若系统已开启 Clash/Sing-box TUN VPN（返回 198.18.x.x Fake-IP），
        // 无论当前为 AUTO / FORCE_HOSTS / DOH_ONLY，一律尊重 VPN 通道，杜绝绕过 VPN 直连海外 CDN 导致 DaraDara/Hanime1 卡在解码准备中
        if (!isCfTarget) {
            val sysProbe = runCatching { Dns.SYSTEM.lookup(host) }.getOrNull().orEmpty()
            if (sysProbe.any { isTunFakeIp(it) }) {
                lastRoutes[host] = ResolvedRouteInfo(ResolvedRouteKind.VPN_TUN, "TUN")
                return sysProbe
            }
        }

        // 1. 强制内置优选 Host / 公益 CDN 模式：直接将支持站点的 Cloudflare 域名映射到优选边缘 IP
        if (mode == DirectConnectMode.FORCE_HOSTS && isCfTarget) {
            resolvePreferredCloudflareAddresses(net.preferredCfIp).takeIf { it.isNotEmpty() }?.let {
                lastRoutes[host] = ResolvedRouteInfo(
                    ResolvedRouteKind.BUILTIN_HOSTS,
                    net.preferredCfIp.ifBlank { it.firstOrNull()?.hostAddress.orEmpty() },
                )
                return it
            }
        }

        // 2. 命中本地缓存直接返回
        val now = System.currentTimeMillis()
        cache[host]?.takeIf { it.expiresAt > now && it.addresses.isNotEmpty() }?.let {
            return it.addresses
        }

        // 3. AUTO 模式先检测系统 DNS：如果用户开着 Clash/Sing-box TUN VPN（返回 198.18.x.x Fake-IP），直接尊重 VPN
        if (mode == DirectConnectMode.AUTO) {
            val sysAddrs = runCatching { Dns.SYSTEM.lookup(host) }.getOrNull().orEmpty()
            if (sysAddrs.any { isTunFakeIp(it) }) {
                lastRoutes[host] = ResolvedRouteInfo(ResolvedRouteKind.VPN_TUN, "TUN")
                return sysAddrs
            }
            // 若用户手动设置了优选 IP 且目标是 Cloudflare 站点，优先返回优选 IP + 真实解析兜底
            if (isCfTarget && net.preferredCfIp.isNotBlank()) {
                val custom = resolvePreferredCloudflareAddresses(net.preferredCfIp)
                if (custom.isNotEmpty()) {
                    cache[host] = CacheEntry(custom, now + CACHE_TTL_MS)
                    lastRoutes[host] = ResolvedRouteInfo(ResolvedRouteKind.BUILTIN_HOSTS, net.preferredCfIp)
                    return custom
                }
            }
            // 若系统 DNS 返回的 IP 未被明显污染且不是需要直连加速的 Cloudflare 站点，直接使用
            if (!isCfTarget && sysAddrs.isNotEmpty() && sysAddrs.none { isLikelyPoisoned(it) }) {
                cache[host] = CacheEntry(sysAddrs, now + CACHE_TTL_MS)
                lastRoutes[host] = ResolvedRouteInfo(ResolvedRouteKind.DIRECT, sysAddrs.firstOrNull()?.hostAddress.orEmpty())
                return sysAddrs
            }
        }

        // 4. 通过加密 DoH（国内可直连的 DNSPod 1.12.12.12 优先，其次 1.1.1.1 / 8.8.8.8）获取防污染真实 IP
        val dohAddrs = queryDoh(host).filterNot { isLikelyPoisoned(it) }
        if (dohAddrs.isNotEmpty()) {
            val combined = if (isCfTarget && mode == DirectConnectMode.AUTO) {
                val edge = resolvePreferredCloudflareAddresses(net.preferredCfIp)
                (dohAddrs + edge).distinctBy { it.hostAddress }
            } else {
                dohAddrs
            }
            cache[host] = CacheEntry(combined, now + CACHE_TTL_MS)
            lastRoutes[host] = ResolvedRouteInfo(ResolvedRouteKind.BUILTIN_DOH, dohAddrs.firstOrNull()?.hostAddress.orEmpty())
            return combined
        }

        // 5. DoH 不可达时：Cloudflare 站点直接使用内置优选边缘 IP 池实现无 VPN 直连
        if (isCfTarget) {
            val fallback = resolvePreferredCloudflareAddresses(net.preferredCfIp)
            if (fallback.isNotEmpty()) {
                cache[host] = CacheEntry(fallback, now + CACHE_TTL_MS)
                lastRoutes[host] = ResolvedRouteInfo(
                    ResolvedRouteKind.BUILTIN_HOSTS,
                    fallback.firstOrNull()?.hostAddress.orEmpty(),
                )
                return fallback
            }
        }

        // 6. 最终回退系统 DNS
        val sysFallback = Dns.SYSTEM.lookup(host)
        lastRoutes[host] = ResolvedRouteInfo(
            if (sysFallback.any { isTunFakeIp(it) }) ResolvedRouteKind.VPN_TUN else ResolvedRouteKind.DIRECT,
            sysFallback.firstOrNull()?.hostAddress.orEmpty(),
        )
        return sysFallback
    }

    /**
     * 并发测速内置 Cloudflare 优选边缘 IP 与公益 CDN 节点，自动挑选对当前网络延迟最低的可直连节点。
     */
    suspend fun findFastestDirectIp(): DirectProbeResult? = withContext(Dispatchers.IO) {
        val candidates = mutableListOf<Pair<String, String>>()
        candidates.addAll(BUILTIN_CF_EDGE_IPS)

        // 同时尝试解析公开公益 Cloudflare 优选域名（如 visa.cn / icook.hk）
        PUBLIC_CF_CDN_HOSTS.forEach { cdnHost ->
            runCatching {
                val addrs = queryDoh(cdnHost).ifEmpty { Dns.SYSTEM.lookup(cdnHost) }
                addrs.firstOrNull { it is Inet4Address && !isTunFakeIp(it) && !isLikelyPoisoned(it) }
                    ?.hostAddress
                    ?.let { ip -> candidates.add(ip to "CDN · $cdnHost") }
            }
        }

        val unique = candidates.distinctBy { it.first }
        val results = coroutineScope {
            unique.map { (ip, label) ->
                async {
                    val latency = probeTcp443Latency(ip, timeoutMs = 2400)
                    if (latency > 0L) DirectProbeResult(ip, label, latency) else null
                }
            }.awaitAll().filterNotNull()
        }
        results.minByOrNull { it.latencyMs }
    }

    private fun probeTcp443Latency(ip: String, timeoutMs: Int): Long {
        return runCatching {
            val start = System.nanoTime()
            Socket().use { socket ->
                socket.connect(InetSocketAddress(ip, 443), timeoutMs)
            }
            ((System.nanoTime() - start) / 1_000_000L).coerceAtLeast(1L)
        }.getOrDefault(-1L)
    }

    private fun resolvePreferredCloudflareAddresses(customPref: String): List<InetAddress> {
        val result = mutableListOf<InetAddress>()
        val trimmed = customPref.trim()
        if (trimmed.isNotBlank()) {
            if (isIpLiteral(trimmed)) {
                runCatching { InetAddress.getByName(trimmed) }.getOrNull()?.let { result.add(it) }
            } else {
                // 用户输入了公益 CDN 域名（例如 visa.cn / icook.hk / 自定义优选域名）
                val resolved = queryDoh(trimmed).ifEmpty {
                    runCatching { Dns.SYSTEM.lookup(trimmed) }.getOrDefault(emptyList())
                }.filterNot { isLikelyPoisoned(it) }
                result.addAll(resolved)
            }
        }
        BUILTIN_CF_EDGE_IPS.forEach { (ip, _) ->
            runCatching { InetAddress.getByName(ip) }.getOrNull()?.let { result.add(it) }
        }
        return result.distinctBy { it.hostAddress }
    }

    private fun queryDoh(hostname: String): List<InetAddress> {
        val encoded = URLEncoder.encode(hostname, "UTF-8")
        // 优先使用国内直连可达的 DNSPod DoH IP，其次 Cloudflare 1.1.1.1 / Google 8.8.8.8
        val endpoints = listOf(
            "https://1.12.12.12/resolve?name=$encoded&type=A",
            "https://doh.pub/resolve?name=$encoded&type=A",
            "https://1.1.1.1/dns-query?name=$encoded&type=A",
            "https://8.8.8.8/resolve?name=$encoded&type=A",
        )
        for (ep in endpoints) {
            val addrs = runCatching { fetchDohJsonIps(ep) }.getOrNull().orEmpty()
            if (addrs.isNotEmpty()) return addrs
        }
        return emptyList()
    }

    private fun fetchDohJsonIps(urlStr: String): List<InetAddress> {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 3500
            readTimeout = 3500
            setRequestProperty("Accept", "application/dns-json")
            setRequestProperty("User-Agent", "HaniFlow-DoH/3.2")
        }
        return try {
            if (conn.responseCode !in 200..299) return emptyList()
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            val answers = json.optJSONArray("Answer") ?: return emptyList()
            buildList {
                for (i in 0 until answers.length()) {
                    val item = answers.optJSONObject(i) ?: continue
                    if (item.optInt("type") == 1) {
                        val ip = item.optString("data").trim()
                        if (isIpLiteral(ip)) {
                            runCatching { InetAddress.getByName(ip) }.getOrNull()?.let { add(it) }
                        }
                    }
                }
            }
        } finally {
            conn.disconnect()
        }
    }

    private fun isCloudflareTargetHost(host: String): Boolean {
        return CLOUDFLARE_HOST_SUFFIXES.any { suffix ->
            host == suffix || host.endsWith(".$suffix")
        }
    }

    private fun isTunFakeIp(addr: InetAddress): Boolean {
        val ip = addr.hostAddress ?: return false
        return ip.startsWith("198.18.") || ip.startsWith("198.19.")
    }

    private fun isLikelyPoisoned(addr: InetAddress): Boolean {
        val ip = addr.hostAddress ?: return false
        return KNOWN_POISONED_PREFIXES.any { ip.startsWith(it) }
    }

    private fun isIpLiteral(value: String): Boolean {
        return value.matches(Regex("""^\d{1,3}(\.\d{1,3}){3}$""")) || value.contains(':')
    }
}
