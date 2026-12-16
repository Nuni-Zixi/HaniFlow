package com.haniglass.app.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.haniglass.app.HaniGlassApp
import com.haniglass.app.R
import com.haniglass.app.data.ProxyManager
import com.haniglass.app.data.ProxyMode
import com.haniglass.app.data.ProxyNode
import com.haniglass.app.ui.glass.GlassIcons
import com.haniglass.app.ui.glass.LiquidGlassCapsule
import com.haniglass.app.ui.glass.LiquidGlassChip
import com.haniglass.app.ui.glass.LiquidGlassDialog
import com.haniglass.app.ui.glass.LiquidGlassDialogButton
import com.haniglass.app.ui.glass.LiquidGlassIconButton
import com.haniglass.app.ui.glass.LiquidGlassSectionHeader
import com.haniglass.app.ui.glass.LiquidGlassSurface
import com.haniglass.app.ui.glass.MonetGlassCanvas
import com.haniglass.app.ui.glass.jellyClickable
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlinx.coroutines.launch

/**
 * 代理与内核独立设置页面：
 * - 支持 直连 / HTTP / SOCKS5 / Mihomo (Clash.Meta) / Sing-box；
 * - 应用代理时顶部展示液态玻璃状态卡（节点名称 / IP 国家 / IP:端口 / DNS / IP 类型）与一键打码按钮；
 * - 支持节点 URI 批量导入、远程订阅拉取、自定义 YAML/JSON 配置与一键连通性实测（结果保活至下次测试，重启软件后清空）。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProxySettingsScreen(
    app: HaniGlassApp,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val cs = MaterialTheme.colorScheme
    val pageBackdrop = rememberLayerBackdrop()

    val prefs = app.prefs
    val proxyManager = app.proxyManager
    val ps by prefs.proxySettings.collectAsState()
    val kernelRunning by proxyManager.kernelRunning.collectAsState()
    val kernelError by proxyManager.kernelError.collectAsState()
    val isTesting by proxyManager.isTesting.collectAsState()
    val testResult by proxyManager.lastTestResult.collectAsState()
    val nodeProbeResults by proxyManager.nodeProbeResults.collectAsState()
    val isTestingAllNodes by proxyManager.isTestingAllNodes.collectAsState()
    val currentCountry by app.network.currentCountry.collectAsState()

    var selectedMode by remember(ps.mode) {
        mutableStateOf(if (ps.modeEnum == ProxyMode.DIRECT) ProxyMode.MIHOMO else ps.modeEnum)
    }
    var httpHost by remember(ps.httpHost) { mutableStateOf(ps.httpHost) }
    var httpPort by remember(ps.httpPort) { mutableStateOf(ps.httpPort.takeIf { it > 0 }?.toString() ?: "7890") }
    var httpUser by remember(ps.httpUsername) { mutableStateOf(ps.httpUsername) }
    var httpPass by remember(ps.httpPassword) { mutableStateOf(ps.httpPassword) }

    var socksHost by remember(ps.socksHost) { mutableStateOf(ps.socksHost) }
    var socksPort by remember(ps.socksPort) { mutableStateOf(ps.socksPort.takeIf { it > 0 }?.toString() ?: "7891") }
    var socksUser by remember(ps.socksUsername) { mutableStateOf(ps.socksUsername) }
    var socksPass by remember(ps.socksPassword) { mutableStateOf(ps.socksPassword) }

    var dnsInput by remember(ps.dnsServer) { mutableStateOf(ps.dnsServer.ifBlank { "1.1.1.1" }) }
    var localPortInput by remember(ps.kernelLocalPort) { mutableStateOf(ps.kernelLocalPort.toString()) }

    var showImportNodesDialog by remember { mutableStateOf(false) }
    var importNodesText by remember { mutableStateOf("") }
    var showSubDialog by remember { mutableStateOf(false) }
    var subUrlInput by remember(selectedMode, ps.dataFor(selectedMode).subscriptionUrl) {
        mutableStateOf(ps.dataFor(selectedMode).subscriptionUrl)
    }
    var fetchingSub by remember { mutableStateOf(false) }
    var showRawConfigDialog by remember { mutableStateOf(false) }
    var rawConfigInput by remember(selectedMode, ps.dataFor(selectedMode).rawCustomConfig) {
        mutableStateOf(ps.dataFor(selectedMode).rawCustomConfig)
    }
    var applying by remember { mutableStateOf(false) }

    fun buildDraftSettings(
        enabledOverride: Boolean = ps.enabled,
        modeOverride: ProxyMode = selectedMode,
    ) = ps.copy(
        enabled = enabledOverride,
        mode = modeOverride.id,
        httpHost = httpHost.trim(),
        httpPort = httpPort.trim().toIntOrNull()?.coerceIn(1, 65535) ?: 7890,
        httpUsername = httpUser.trim(),
        httpPassword = httpPass,
        socksHost = socksHost.trim(),
        socksPort = socksPort.trim().toIntOrNull()?.coerceIn(1, 65535) ?: 7891,
        socksUsername = socksUser.trim(),
        socksPassword = socksPass,
        dnsServer = dnsInput.trim().ifBlank { "1.1.1.1" },
        kernelLocalPort = localPortInput.trim().toIntOrNull()?.coerceIn(1024, 65000) ?: 17890,
    )

    fun persistDraftFields() {
        // 仅保存草稿字段（DNS/端口/HTTP/SOCKS5），不切换当前生效模式：
        // 切到另一内核页签浏览/测速不应悄悄把全局模式换过去，切换只发生在「应用/开启」时。
        val draft = buildDraftSettings(enabledOverride = ps.enabled, modeOverride = ps.modeEnum)
        prefs.updateProxySettings { draft }
    }

    // 顶部总开关：仅由此开关控制「开启代理 / 关闭代理」
    fun toggleProxyMasterSwitch(turnOn: Boolean) {
        if (applying) return
        val next = buildDraftSettings(enabledOverride = turnOn)
        prefs.updateProxySettings { next }
        applying = true
        scope.launch {
            val res = proxyManager.applyCurrentProxy()
            app.pageCache.clearAll()
            applying = false
            res.onSuccess {
                Toast.makeText(
                    context,
                    if (turnOn) {
                        context.getString(R.string.proxy_switched_on_toast, proxyModeLabel(context, selectedMode))
                    } else {
                        context.getString(R.string.proxy_switched_off_toast)
                    },
                    Toast.LENGTH_SHORT,
                ).show()
            }.onFailure { err ->
                // 启动失败自动回退开关为关闭状态
                if (turnOn) {
                    prefs.updateProxySettings { it.copy(enabled = false) }
                }
                Toast.makeText(
                    context,
                    context.getString(R.string.proxy_apply_failed_toast, err.message.orEmpty()),
                    Toast.LENGTH_LONG,
                ).show()
            }
        }
    }

    // 「应用代理」仅应用/保存当前所选节点与配置（不自动开启代理；若代理已开启则热切换至该节点）
    fun applyProxyNow() {
        if (applying) return
        val wasEnabled = ps.enabled
        val next = buildDraftSettings(enabledOverride = wasEnabled)
        prefs.updateProxySettings { next }
        if (!wasEnabled) {
            Toast.makeText(
                context,
                context.getString(R.string.proxy_node_applied_off_toast, proxyManager.currentDisplayNodeName()),
                Toast.LENGTH_SHORT,
            ).show()
            return
        }
        applying = true
        scope.launch {
            val res = proxyManager.applyCurrentProxy()
            app.pageCache.clearAll()
            applying = false
            res.onSuccess {
                Toast.makeText(
                    context,
                    context.getString(R.string.proxy_applied_toast, proxyManager.currentDisplayNodeName()),
                    Toast.LENGTH_SHORT,
                ).show()
            }.onFailure { err ->
                Toast.makeText(
                    context,
                    context.getString(R.string.proxy_apply_failed_toast, err.message.orEmpty()),
                    Toast.LENGTH_LONG,
                ).show()
            }
        }
    }

    // 「一键测试代理」仅做独立隔离测试，绝不自动开启或修改全局代理状态
    fun runProxyTestNow() {
        if (isTesting) return
        val draft = buildDraftSettings(enabledOverride = false)
        scope.launch {
            val res = proxyManager.testCurrentProxy(targetSettings = draft, publishResult = true)
            Toast.makeText(
                context,
                if (res.success) {
                    context.getString(R.string.proxy_test_ok_toast, res.latencyMs)
                } else {
                    context.getString(R.string.proxy_test_fail_toast, res.error.orEmpty())
                },
                Toast.LENGTH_LONG,
            ).show()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(pageBackdrop),
        ) {
            MonetGlassCanvas(modifier = Modifier.fillMaxSize())

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(top = 104.dp, bottom = 40.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // 1. 顶部常驻代理信息卡片（节点名称 / IP国家 / IP:端口 / DNS / IP类型；右侧提供「开启/关闭代理」总开关 + 下方「一键打码」按钮）
                item(key = "proxy_active_status_card") {
                    val masked = ps.maskStatusInfo
                    val tr = testResult
                    val isProxyOn = ps.isProxyActive
                    val isActiveOk = isProxyOn && (!ps.modeEnum.isKernelMode || kernelRunning)
                    val nodeDisplay = if (masked) "••••••" else {
                        proxyManager.currentDisplayNodeName().ifBlank { tr?.nodeName.orEmpty() }
                    }
                    val countryDisplay = if (masked) "••••••" else {
                        tr?.countryDisplay?.takeIf { it.isNotBlank() } ?: currentCountry
                    }
                    val ipPortDisplay = if (masked) "•••.•••.•••.•••:••••" else {
                        if (tr != null && tr.success && tr.exitIp.isNotBlank()) {
                            "${tr.exitIp}:${tr.exitPort}"
                        } else {
                            proxyManager.currentDisplayServerPort()
                        }
                    }
                    val dnsDisplay = if (masked) "••••••" else {
                        tr?.dnsDisplay?.takeIf { it.isNotBlank() } ?: ps.dnsServer.ifBlank { "1.1.1.1" }
                    }
                    val ipTypeDisplay = if (masked) "••••••" else {
                        tr?.ipTypeLabel?.takeIf { it.isNotBlank() } ?: stringResource(R.string.proxy_ip_type_untested)
                    }

                    LiquidGlassSurface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        shape = RoundedCornerShape(24.dp),
                        backdrop = null,
                        elevated = true,
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top,
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(9.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    when {
                                                        isActiveOk -> Color(0xFF22C55E)
                                                        isProxyOn -> cs.error
                                                        else -> cs.onSurfaceVariant.copy(alpha = 0.45f)
                                                    },
                                                ),
                                        )
                                        Text(
                                            text = stringResource(
                                                if (isProxyOn) R.string.proxy_status_card_title else R.string.proxy_status_card_off_title,
                                            ),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = cs.onSurface,
                                        )
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = proxyModeLabel(context, ps.modeEnum),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isProxyOn) cs.primary else cs.onSurfaceVariant,
                                        )
                                        if (tr != null && tr.success && tr.latencyMs > 0L) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .background(cs.primary.copy(alpha = 0.14f))
                                                    .padding(horizontal = 8.dp, vertical = 2.dp),
                                            ) {
                                                Text(
                                                    text = "${tr.latencyMs} ms",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = cs.primary,
                                                )
                                            }
                                        }
                                    }
                                }

                                // 右侧垂直区：上方为「开启/关闭代理」开关，下方紧邻「一键打码」按钮
                                Column(
                                    horizontalAlignment = Alignment.End,
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        // 开关左侧：测试当前所选代理可用性（隔离测试，不改变开关状态）
                                        LiquidGlassChip(
                                            text = stringResource(
                                                if (isTesting) R.string.proxy_testing_btn else R.string.proxy_test_short,
                                            ),
                                            selected = isTesting,
                                            enabled = !isTesting && !applying,
                                            backdrop = null,
                                            compact = true,
                                            onClick = { runProxyTestNow() },
                                        )
                                        Text(
                                            text = stringResource(
                                                if (isProxyOn) R.string.proxy_switch_on_label else R.string.proxy_switch_off_label,
                                            ),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (isProxyOn) cs.primary else cs.onSurfaceVariant,
                                        )
                                        Switch(
                                            checked = isProxyOn,
                                            enabled = !applying,
                                            onCheckedChange = { turnOn -> toggleProxyMasterSwitch(turnOn) },
                                        )
                                    }

                                    LiquidGlassChip(
                                        text = stringResource(
                                            if (masked) R.string.proxy_unmask_btn else R.string.proxy_mask_btn,
                                        ),
                                        selected = masked,
                                        leadingIcon = if (masked) GlassIcons.EyeOff else GlassIcons.Eye,
                                        backdrop = null,
                                        compact = true,
                                        onClick = {
                                            prefs.updateProxySettings { it.copy(maskStatusInfo = !it.maskStatusInfo) }
                                        },
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                ProxyInfoCell(
                                    label = stringResource(R.string.proxy_field_node),
                                    value = nodeDisplay,
                                    modifier = Modifier.weight(1f),
                                )
                                ProxyInfoCell(
                                    label = stringResource(R.string.proxy_field_country),
                                    value = countryDisplay,
                                    modifier = Modifier.weight(1f),
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                ProxyInfoCell(
                                    label = stringResource(R.string.proxy_field_ip_port),
                                    value = ipPortDisplay,
                                    modifier = Modifier.weight(1f),
                                )
                                ProxyInfoCell(
                                    label = stringResource(R.string.proxy_field_dns),
                                    value = dnsDisplay,
                                    modifier = Modifier.weight(1f),
                                )
                            }

                            ProxyInfoCell(
                                label = stringResource(R.string.proxy_field_ip_type),
                                value = if (!masked && tr?.ispOrg?.isNotBlank() == true) {
                                    "$ipTypeDisplay · ${tr.ispOrg}"
                                } else {
                                    ipTypeDisplay
                                },
                                highlight = !masked && tr?.success == true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }

                // 2. 代理协议与内核选择（开启/关闭由顶部总开关独立控制）
                item(key = "proxy_mode_section") {
                    Column {
                        LiquidGlassSectionHeader(title = stringResource(R.string.proxy_mode_section_title))
                        LiquidGlassSurface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            shape = RoundedCornerShape(24.dp),
                            backdrop = null,
                            elevated = false,
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    listOf(
                                        ProxyMode.HTTP,
                                        ProxyMode.SOCKS5,
                                        ProxyMode.MIHOMO,
                                        ProxyMode.SINGBOX,
                                    ).forEach { mode ->
                                        LiquidGlassChip(
                                            text = proxyModeLabel(context, mode),
                                            selected = selectedMode == mode,
                                            backdrop = null,
                                            onClick = { selectedMode = mode },
                                        )
                                    }
                                }

                                val modeDesc = when (selectedMode) {
                                    ProxyMode.DIRECT -> stringResource(R.string.proxy_mode_desc_direct)
                                    ProxyMode.HTTP -> stringResource(R.string.proxy_mode_desc_http)
                                    ProxyMode.SOCKS5 -> stringResource(R.string.proxy_mode_desc_socks5)
                                    ProxyMode.MIHOMO -> stringResource(
                                        if (proxyManager.isKernelAvailable(ProxyMode.MIHOMO)) {
                                            R.string.proxy_mode_desc_mihomo_ready
                                        } else {
                                            R.string.proxy_mode_desc_kernel_missing
                                        },
                                    )
                                    ProxyMode.SINGBOX -> stringResource(
                                        if (proxyManager.isKernelAvailable(ProxyMode.SINGBOX)) {
                                            R.string.proxy_mode_desc_singbox_ready
                                        } else {
                                            R.string.proxy_mode_desc_kernel_missing
                                        },
                                    )
                                }
                                Text(
                                    text = modeDesc,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurfaceVariant,
                                )

                                kernelError?.takeIf { it.isNotBlank() }?.let { err ->
                                    Text(
                                        text = err,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = cs.error,
                                    )
                                }
                            }
                        }
                    }
                }

                // 3. 按当前选择模式展示对应参数表单
                when (selectedMode) {
                    ProxyMode.HTTP -> {
                        item(key = "proxy_http_form") {
                            LiquidGlassSurface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp),
                                shape = RoundedCornerShape(24.dp),
                                backdrop = null,
                                elevated = false,
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Text(
                                        text = stringResource(R.string.proxy_http_config_title),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = cs.onSurface,
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        OutlinedTextField(
                                            value = httpHost,
                                            onValueChange = { httpHost = it },
                                            label = { Text(stringResource(R.string.proxy_host_label)) },
                                            placeholder = { Text("127.0.0.1") },
                                            singleLine = true,
                                            modifier = Modifier.weight(1.6f),
                                        )
                                        OutlinedTextField(
                                            value = httpPort,
                                            onValueChange = { httpPort = it.filter(Char::isDigit).take(5) },
                                            label = { Text(stringResource(R.string.proxy_port_label)) },
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        OutlinedTextField(
                                            value = httpUser,
                                            onValueChange = { httpUser = it },
                                            label = { Text(stringResource(R.string.proxy_user_optional)) },
                                            singleLine = true,
                                            modifier = Modifier.weight(1f),
                                        )
                                        OutlinedTextField(
                                            value = httpPass,
                                            onValueChange = { httpPass = it },
                                            label = { Text(stringResource(R.string.proxy_pass_optional)) },
                                            singleLine = true,
                                            visualTransformation = PasswordVisualTransformation(),
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    ProxyMode.SOCKS5 -> {
                        item(key = "proxy_socks_form") {
                            LiquidGlassSurface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp),
                                shape = RoundedCornerShape(24.dp),
                                backdrop = null,
                                elevated = false,
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Text(
                                        text = stringResource(R.string.proxy_socks_config_title),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = cs.onSurface,
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        OutlinedTextField(
                                            value = socksHost,
                                            onValueChange = { socksHost = it },
                                            label = { Text(stringResource(R.string.proxy_host_label)) },
                                            placeholder = { Text("127.0.0.1") },
                                            singleLine = true,
                                            modifier = Modifier.weight(1.6f),
                                        )
                                        OutlinedTextField(
                                            value = socksPort,
                                            onValueChange = { socksPort = it.filter(Char::isDigit).take(5) },
                                            label = { Text(stringResource(R.string.proxy_port_label)) },
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        OutlinedTextField(
                                            value = socksUser,
                                            onValueChange = { socksUser = it },
                                            label = { Text(stringResource(R.string.proxy_user_optional)) },
                                            singleLine = true,
                                            modifier = Modifier.weight(1f),
                                        )
                                        OutlinedTextField(
                                            value = socksPass,
                                            onValueChange = { socksPass = it },
                                            label = { Text(stringResource(R.string.proxy_pass_optional)) },
                                            singleLine = true,
                                            visualTransformation = PasswordVisualTransformation(),
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    ProxyMode.MIHOMO, ProxyMode.SINGBOX -> {
                        // 两内核数据完全隔离：本卡片只展示/操作当前所选内核的节点与订阅
                        val kernelData = ps.dataFor(selectedMode)
                        item(key = "proxy_kernel_nodes_card") {
                            LiquidGlassSurface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp),
                                shape = RoundedCornerShape(24.dp),
                                backdrop = null,
                                elevated = false,
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        val testedCount = kernelData.nodes.count { nodeProbeResults[ProxyManager.probeKey(selectedMode, it.id)]?.let { r -> !r.isTesting } == true }
                                        val okCount = kernelData.nodes.count { nodeProbeResults[ProxyManager.probeKey(selectedMode, it.id)]?.let { r -> !r.isTesting && r.available } == true }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = stringResource(R.string.proxy_nodes_section_title, kernelData.nodes.size),
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = cs.onSurface,
                                            )
                                            if (testedCount > 0) {
                                                Text(
                                                    text = stringResource(R.string.proxy_nodes_tested_summary, okCount, kernelData.nodes.size),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (okCount > 0) Color(0xFF16A34A) else cs.error,
                                                )
                                            }
                                        }
                                        if (kernelData.nodes.isNotEmpty()) {
                                            LiquidGlassChip(
                                                text = stringResource(
                                                    if (isTestingAllNodes) R.string.proxy_testing_all_btn else R.string.proxy_test_all_btn,
                                                ),
                                                selected = isTestingAllNodes,
                                                leadingIcon = GlassIcons.Refresh,
                                                backdrop = null,
                                                compact = true,
                                                onClick = {
                                                    if (!isTestingAllNodes) {
                                                        persistDraftFields()
                                                        scope.launch {
                                                            proxyManager.testNodesAvailability(kernelData.nodes, selectedMode)
                                                        }
                                                    }
                                                },
                                            )
                                        }
                                    }

                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        LiquidGlassChip(
                                            text = stringResource(R.string.proxy_import_links_btn),
                                            selected = false,
                                            leadingIcon = GlassIcons.Add,
                                            backdrop = null,
                                            compact = true,
                                            onClick = {
                                                importNodesText = ""
                                                showImportNodesDialog = true
                                            },
                                        )
                                        LiquidGlassChip(
                                            text = stringResource(R.string.proxy_import_sub_btn),
                                            selected = false,
                                            leadingIcon = GlassIcons.Globe,
                                            backdrop = null,
                                            compact = true,
                                            onClick = { showSubDialog = true },
                                        )
                                        LiquidGlassChip(
                                            text = stringResource(R.string.proxy_raw_config_btn),
                                            selected = kernelData.rawCustomConfig.isNotBlank(),
                                            leadingIcon = GlassIcons.Settings,
                                            backdrop = null,
                                            compact = true,
                                            onClick = {
                                                rawConfigInput = kernelData.rawCustomConfig
                                                showRawConfigDialog = true
                                            },
                                        )
                                    }

                                    // 当前内核独立数据说明 + 本内核订阅（刷新/删除只影响本内核，手动节点保留）
                                    Text(
                                        text = stringResource(
                                            R.string.proxy_kernel_data_independent_fmt,
                                            proxyModeLabel(context, selectedMode),
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = cs.onSurfaceVariant,
                                    )
                                    if (kernelData.subscriptionUrl.isNotBlank()) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Text(
                                                text = stringResource(
                                                    R.string.proxy_sub_current_fmt,
                                                    kernelData.nodes.count {
                                                        it.origin == ProxyNode.ORIGIN_SUBSCRIPTION
                                                    },
                                                ),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = cs.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f),
                                            )
                                            LiquidGlassChip(
                                                text = stringResource(
                                                    if (fetchingSub) R.string.proxy_testing_btn
                                                    else R.string.proxy_sub_refresh_btn,
                                                ),
                                                selected = fetchingSub,
                                                leadingIcon = GlassIcons.Refresh,
                                                backdrop = null,
                                                compact = true,
                                                onClick = {
                                                    if (!fetchingSub) {
                                                        fetchingSub = true
                                                        val targetMode = selectedMode
                                                        val targetUrl = kernelData.subscriptionUrl
                                                        scope.launch {
                                                            proxyManager.fetchSubscription(
                                                                targetUrl,
                                                                preferredMode = targetMode,
                                                            ).onSuccess { fetched ->
                                                                val subNodes = fetched.map {
                                                                    it.copy(origin = ProxyNode.ORIGIN_SUBSCRIPTION)
                                                                }
                                                                prefs.updateProxySettings { cur ->
                                                                    cur.withData(targetMode) { data ->
                                                                        val manual = data.nodes.filter {
                                                                            it.origin != ProxyNode.ORIGIN_SUBSCRIPTION
                                                                        }
                                                                        val merged = (subNodes + manual)
                                                                            .distinctBy {
                                                                                "${it.protocol}|${it.server}|${it.port}|${it.name}"
                                                                            }
                                                                        val keepSel = merged.any {
                                                                            it.id == data.selectedNodeId
                                                                        }
                                                                        data.copy(
                                                                            nodes = merged,
                                                                            selectedNodeId = if (keepSel) {
                                                                                data.selectedNodeId
                                                                            } else {
                                                                                subNodes.firstOrNull()?.id
                                                                                    ?: merged.firstOrNull()?.id.orEmpty()
                                                                            },
                                                                        )
                                                                    }
                                                                }
                                                                Toast.makeText(
                                                                    context,
                                                                    context.getString(
                                                                        R.string.proxy_import_ok_toast,
                                                                        subNodes.size,
                                                                    ),
                                                                    Toast.LENGTH_SHORT,
                                                                ).show()
                                                            }.onFailure { err ->
                                                                Toast.makeText(
                                                                    context,
                                                                    err.message ?: context.getString(
                                                                        R.string.proxy_import_empty_toast,
                                                                    ),
                                                                    Toast.LENGTH_LONG,
                                                                ).show()
                                                            }
                                                            fetchingSub = false
                                                        }
                                                    }
                                                },
                                            )
                                            LiquidGlassChip(
                                                text = stringResource(R.string.proxy_sub_delete_btn),
                                                selected = false,
                                                leadingIcon = GlassIcons.Delete,
                                                backdrop = null,
                                                compact = true,
                                                onClick = {
                                                    prefs.updateProxySettings { cur ->
                                                        cur.withData(selectedMode) { data ->
                                                            val kept = data.nodes.filter {
                                                                it.origin != ProxyNode.ORIGIN_SUBSCRIPTION
                                                            }
                                                            data.copy(
                                                                subscriptionUrl = "",
                                                                nodes = kept,
                                                                selectedNodeId = if (
                                                                    kept.any { it.id == data.selectedNodeId }
                                                                ) {
                                                                    data.selectedNodeId
                                                                } else {
                                                                    kept.firstOrNull()?.id.orEmpty()
                                                                },
                                                            )
                                                        }
                                                    }
                                                },
                                            )
                                        }
                                    }

                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        OutlinedTextField(
                                            value = dnsInput,
                                            onValueChange = { dnsInput = it },
                                            label = { Text(stringResource(R.string.proxy_dns_label)) },
                                            placeholder = { Text("1.1.1.1") },
                                            singleLine = true,
                                            modifier = Modifier.weight(1.5f),
                                        )
                                        OutlinedTextField(
                                            value = localPortInput,
                                            onValueChange = { localPortInput = it.filter(Char::isDigit).take(5) },
                                            label = { Text(stringResource(R.string.proxy_local_port_label)) },
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            modifier = Modifier.weight(1f),
                                        )
                                    }

                                    if (kernelData.nodes.isEmpty()) {
                                        Text(
                                            text = stringResource(R.string.proxy_nodes_empty_hint),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = cs.onSurfaceVariant,
                                        )
                                    } else {
                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            kernelData.nodes.forEach { node ->
                                                val isSel = kernelData.selectedNode?.id == node.id
                                                val probe = nodeProbeResults[ProxyManager.probeKey(selectedMode, node.id)]
                                                val rowShape = RoundedCornerShape(16.dp)
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .jellyClickable(isGlassExpand = false, clipShape = rowShape) {
                                                            prefs.updateProxySettings { cur ->
                                                                cur.withData(selectedMode) { data ->
                                                                    data.copy(
                                                                        selectedNodeId = node.id,
                                                                        rawCustomConfig = "",
                                                                    )
                                                                }
                                                            }
                                                        }
                                                        .clip(rowShape)
                                                        .background(
                                                            if (isSel) cs.primary.copy(alpha = 0.12f)
                                                            else cs.surfaceVariant.copy(alpha = 0.35f),
                                                        )
                                                        .border(
                                                            width = if (isSel) 1.2.dp else 0.7.dp,
                                                            color = if (isSel) cs.primary.copy(alpha = 0.55f) else cs.outline.copy(alpha = 0.25f),
                                                            shape = rowShape,
                                                        )
                                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                ) {
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Row(
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                        ) {
                                                            Box(
                                                                modifier = Modifier
                                                                    .clip(CircleShape)
                                                                    .background(cs.primary.copy(alpha = 0.16f))
                                                                    .padding(horizontal = 7.dp, vertical = 2.dp),
                                                            ) {
                                                                Text(
                                                                    text = node.protocol.uppercase(),
                                                                    style = MaterialTheme.typography.labelSmall,
                                                                    fontWeight = FontWeight.Bold,
                                                                    color = cs.primary,
                                                                )
                                                            }
                                                            Text(
                                                                text = node.name,
                                                                style = MaterialTheme.typography.bodyMedium,
                                                                fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Medium,
                                                                color = cs.onSurface,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis,
                                                            )
                                                        }
                                                        Spacer(Modifier.height(2.dp))
                                                        Text(
                                                            text = if (ps.maskStatusInfo) "•••.•••.•••.•••:••••" else "${node.server}:${node.port}",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = cs.onSurfaceVariant,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                        )
                                                        // 测速失败时透出内核返回的真实错误（超时/DNS/TLS 等），便于定位
                                                        if (probe != null && !probe.isTesting && !probe.available && !probe.error.isNullOrBlank()) {
                                                            Text(
                                                                text = stringResource(R.string.proxy_node_error_fmt, probe.error.orEmpty()),
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = cs.error,
                                                                maxLines = 2,
                                                                overflow = TextOverflow.Ellipsis,
                                                            )
                                                        }
                                                    }
                                                    Spacer(Modifier.width(6.dp))
                                                    // 单节点可用性 & 实测延迟标注徽章（点击可单独重新测速该节点）
                                                    val badgeBg = when {
                                                        probe == null -> cs.surfaceVariant.copy(alpha = 0.65f)
                                                        probe.isTesting -> cs.primary.copy(alpha = 0.14f)
                                                        probe.available && probe.latencyMs < 350L -> Color(0xFF16A34A).copy(alpha = 0.16f)
                                                        probe.available && probe.latencyMs < 900L -> Color(0xFFD97706).copy(alpha = 0.18f)
                                                        probe.available -> Color(0xFFEA580C).copy(alpha = 0.18f)
                                                        else -> cs.error.copy(alpha = 0.15f)
                                                    }
                                                    val badgeFg = when {
                                                        probe == null -> cs.onSurfaceVariant
                                                        probe.isTesting -> cs.primary
                                                        probe.available && probe.latencyMs < 350L -> Color(0xFF16A34A)
                                                        probe.available && probe.latencyMs < 900L -> Color(0xFFD97706)
                                                        probe.available -> Color(0xFFEA580C)
                                                        else -> cs.error
                                                    }
                                                    Row(
                                                        modifier = Modifier
                                                            .jellyClickable(isGlassExpand = true, clipShape = CircleShape) {
                                                                if (!isTestingAllNodes) {
                                                                    persistDraftFields()
                                                                    scope.launch {
                                                                        proxyManager.testNodesAvailability(listOf(node), selectedMode)
                                                                    }
                                                                }
                                                            }
                                                            .clip(CircleShape)
                                                            .background(badgeBg)
                                                            .padding(horizontal = 8.dp, vertical = 4.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                    ) {
                                                        if (probe?.isTesting == true) {
                                                            CircularProgressIndicator(
                                                                color = cs.primary,
                                                                strokeWidth = 1.6.dp,
                                                                modifier = Modifier.size(11.dp),
                                                            )
                                                            Text(
                                                                text = stringResource(R.string.proxy_node_testing_badge),
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = badgeFg,
                                                                maxLines = 1,
                                                            )
                                                        } else {
                                                            val badgeText = when {
                                                                probe == null -> stringResource(R.string.proxy_node_test_single)
                                                                probe.available -> stringResource(R.string.proxy_node_ok_fmt, probe.latencyMs)
                                                                else -> stringResource(R.string.proxy_node_unavailable)
                                                            }
                                                            Box(
                                                                modifier = Modifier
                                                                    .size(6.dp)
                                                                    .clip(CircleShape)
                                                                    .background(badgeFg),
                                                            )
                                                            Text(
                                                                text = badgeText,
                                                                style = MaterialTheme.typography.labelSmall,
                                                                fontWeight = FontWeight.SemiBold,
                                                                color = badgeFg,
                                                                maxLines = 1,
                                                            )
                                                        }
                                                    }
                                                    Spacer(Modifier.width(4.dp))
                                                    LiquidGlassIconButton(
                                                        icon = GlassIcons.Delete,
                                                        contentDescription = stringResource(R.string.action_delete),
                                                        backdrop = null,
                                                        size = 34.dp,
                                                        iconSize = 16.dp,
                                                        onClick = {
                                                            prefs.updateProxySettings { cur ->
                                                                cur.withData(selectedMode) { data ->
                                                                    val nextList = data.nodes.filterNot { it.id == node.id }
                                                                    val nextSel = if (data.selectedNodeId == node.id) {
                                                                        nextList.firstOrNull()?.id.orEmpty()
                                                                    } else {
                                                                        data.selectedNodeId
                                                                    }
                                                                    data.copy(nodes = nextList, selectedNodeId = nextSel)
                                                                }
                                                            }
                                                        },
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    ProxyMode.DIRECT -> Unit
                }

                // 4. 应用代理 & 一键测试可用性按钮组 + 常驻测试结果卡（重启后自动清空）
                item(key = "proxy_actions_and_test") {
                    LiquidGlassSurface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        shape = RoundedCornerShape(24.dp),
                        backdrop = null,
                        elevated = false,
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                LiquidGlassCapsule(
                                    modifier = Modifier.weight(1f),
                                    onClick = { applyProxyNow() },
                                    backdrop = null,
                                    elevated = false,
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .defaultMinSize(minHeight = 46.dp)
                                            .padding(horizontal = 12.dp, vertical = 11.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        if (applying) {
                                            CircularProgressIndicator(
                                                color = cs.primary,
                                                strokeWidth = 2.dp,
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Spacer(Modifier.width(8.dp))
                                        }
                                        Text(
                                            text = stringResource(R.string.proxy_apply_btn),
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            color = cs.primary,
                                        )
                                    }
                                }

                                LiquidGlassCapsule(
                                    modifier = Modifier.weight(1f),
                                    onClick = { runProxyTestNow() },
                                    backdrop = null,
                                    elevated = false,
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .defaultMinSize(minHeight = 46.dp)
                                            .padding(horizontal = 12.dp, vertical = 11.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        if (isTesting) {
                                            CircularProgressIndicator(
                                                color = cs.primary,
                                                strokeWidth = 2.dp,
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Spacer(Modifier.width(8.dp))
                                        }
                                        Text(
                                            text = stringResource(
                                                if (isTesting) R.string.proxy_testing_btn else R.string.proxy_test_btn,
                                            ),
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            color = cs.onSurface,
                                        )
                                    }
                                }
                            }

                            testResult?.let { tr ->
                                val resultShape = RoundedCornerShape(16.dp)
                                val bg = if (tr.success) {
                                    cs.primary.copy(alpha = 0.10f)
                                } else {
                                    cs.error.copy(alpha = 0.10f)
                                }
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(resultShape)
                                        .background(bg)
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = if (tr.success) {
                                            stringResource(R.string.proxy_test_result_ok, tr.latencyMs)
                                        } else {
                                            stringResource(R.string.proxy_test_result_fail)
                                        },
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = if (tr.success) cs.primary else cs.error,
                                    )
                                    if (tr.success) {
                                        val detailLine = if (ps.maskStatusInfo) {
                                            "•••••• · •••.•••.•••.••• · ••••••"
                                        } else {
                                            "${tr.countryDisplay} · ${tr.exitIp}:${tr.exitPort} · ${tr.ipTypeLabel}"
                                        }
                                        Text(
                                            text = detailLine,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = cs.onSurface,
                                        )
                                    } else if (!tr.error.isNullOrBlank()) {
                                        Text(
                                            text = tr.error,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = cs.error,
                                        )
                                    }
                                    Text(
                                        text = stringResource(R.string.proxy_test_memory_note),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = cs.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 顶部独立分离式液态玻璃导航栏
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            LiquidGlassIconButton(
                icon = GlassIcons.Back,
                contentDescription = stringResource(R.string.action_back),
                onClick = onBack,
                backdrop = pageBackdrop,
                size = 46.dp,
            )
            LiquidGlassCapsule(backdrop = pageBackdrop, elevated = true) {
                Row(
                    modifier = Modifier
                        .height(46.dp)
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = GlassIcons.Globe,
                        contentDescription = null,
                        tint = cs.primary,
                        modifier = Modifier.size(19.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.proxy_page_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = cs.onSurface,
                    )
                }
            }
        }
    }

    // 导入节点链接弹窗
    if (showImportNodesDialog) {
        LiquidGlassDialog(
            onDismissRequest = { showImportNodesDialog = false },
            title = {
                Text(
                    text = stringResource(R.string.proxy_import_links_btn),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = cs.onSurface,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(
                        R.string.proxy_import_target_fmt,
                        proxyModeLabel(context, selectedMode),
                    ) + "\n" + stringResource(R.string.proxy_import_links_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = importNodesText,
                        onValueChange = { importNodesText = it },
                        placeholder = { Text("anytls:// / vless:// / vmess:// / hy2:// / Clash YAML / Sing-box JSON") },
                        minLines = 4,
                        maxLines = 8,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 110.dp),
                    )
                }
            },
            confirmButton = {
                LiquidGlassDialogButton(
                    text = stringResource(R.string.action_confirm),
                    primary = true,
                    onClick = {
                        val parsed = proxyManager.parseNodesFromText(importNodesText)
                        if (parsed.isEmpty()) {
                            Toast.makeText(
                                context,
                                context.getString(R.string.proxy_import_empty_toast),
                                Toast.LENGTH_SHORT,
                            ).show()
                        } else {
                            val manual = parsed.map { it.copy(origin = ProxyNode.ORIGIN_MANUAL) }
                            prefs.updateProxySettings { cur ->
                                cur.withData(selectedMode) { data ->
                                    val merged = (manual + data.nodes)
                                        .distinctBy { "${it.protocol}|${it.server}|${it.port}|${it.name}" }
                                    data.copy(
                                        nodes = merged,
                                        selectedNodeId = data.selectedNodeId
                                            .takeIf { id -> merged.any { it.id == id } }
                                            ?: manual.first().id,
                                        rawCustomConfig = "",
                                    )
                                }
                            }
                            Toast.makeText(
                                context,
                                context.getString(R.string.proxy_import_ok_toast, parsed.size),
                                Toast.LENGTH_SHORT,
                            ).show()
                            showImportNodesDialog = false
                        }
                    },
                )
            },
            dismissButton = {
                LiquidGlassDialogButton(
                    text = stringResource(R.string.action_cancel),
                    onClick = { showImportNodesDialog = false },
                )
            },
        )
    }

    // 拉取订阅链接弹窗
    if (showSubDialog) {
        LiquidGlassDialog(
            onDismissRequest = { if (!fetchingSub) showSubDialog = false },
            title = {
                Text(
                    text = stringResource(R.string.proxy_import_sub_btn),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = cs.onSurface,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(
                        R.string.proxy_import_target_fmt,
                        proxyModeLabel(context, selectedMode),
                    ) + "\n" + stringResource(R.string.proxy_import_sub_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = subUrlInput,
                        onValueChange = { subUrlInput = it },
                        placeholder = { Text("https://...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                LiquidGlassDialogButton(
                    text = stringResource(if (fetchingSub) R.string.proxy_testing_btn else R.string.action_confirm),
                    primary = true,
                    onClick = {
                        if (fetchingSub) return@LiquidGlassDialogButton
                        fetchingSub = true
                        val targetMode = selectedMode
                        val targetUrl = subUrlInput.trim()
                        scope.launch {
                            proxyManager.fetchSubscription(targetUrl, preferredMode = targetMode)
                                .onSuccess { fetched ->
                                    val nodes = fetched.map {
                                        it.copy(origin = ProxyNode.ORIGIN_SUBSCRIPTION)
                                    }
                                    prefs.updateProxySettings { cur ->
                                        cur.withData(targetMode) { data ->
                                            // 刷新订阅只替换订阅节点，手动导入的节点保留
                                            val manual = data.nodes.filter {
                                                it.origin != ProxyNode.ORIGIN_SUBSCRIPTION
                                            }
                                            val merged = (nodes + manual)
                                                .distinctBy {
                                                    "${it.protocol}|${it.server}|${it.port}|${it.name}"
                                                }
                                            data.copy(
                                                subscriptionUrl = targetUrl,
                                                nodes = merged,
                                                selectedNodeId = data.selectedNodeId
                                                    .takeIf { id -> merged.any { it.id == id } }
                                                    ?: nodes.first().id,
                                                rawCustomConfig = "",
                                            )
                                        }
                                    }
                                    Toast.makeText(
                                        context,
                                        context.getString(R.string.proxy_import_ok_toast, nodes.size),
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                    fetchingSub = false
                                    showSubDialog = false
                                }
                                .onFailure { err ->
                                    fetchingSub = false
                                    Toast.makeText(
                                        context,
                                        err.message ?: context.getString(R.string.proxy_import_empty_toast),
                                        Toast.LENGTH_LONG,
                                    ).show()
                                }
                        }
                    },
                )
            },
            dismissButton = {
                LiquidGlassDialogButton(
                    text = stringResource(R.string.action_cancel),
                    onClick = { if (!fetchingSub) showSubDialog = false },
                )
            },
        )
    }

    // 自定义原始 Mihomo YAML / Sing-box JSON 配置弹窗
    if (showRawConfigDialog) {
        LiquidGlassDialog(
            onDismissRequest = { showRawConfigDialog = false },
            title = {
                Text(
                    text = stringResource(R.string.proxy_raw_config_btn),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = cs.onSurface,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(
                        R.string.proxy_import_target_fmt,
                        proxyModeLabel(context, selectedMode),
                    ) + "\n" + stringResource(R.string.proxy_raw_config_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = rawConfigInput,
                        onValueChange = { rawConfigInput = it },
                        minLines = 6,
                        maxLines = 12,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 140.dp),
                    )
                }
            },
            confirmButton = {
                LiquidGlassDialogButton(
                    text = stringResource(R.string.action_save),
                    primary = true,
                    onClick = {
                        prefs.updateProxySettings { cur ->
                            cur.withData(selectedMode) { it.copy(rawCustomConfig = rawConfigInput.trim()) }
                        }
                        showRawConfigDialog = false
                    },
                )
            },
            dismissButton = {
                LiquidGlassDialogButton(
                    text = stringResource(R.string.action_clear),
                    onClick = {
                        rawConfigInput = ""
                        prefs.updateProxySettings { cur ->
                            cur.withData(selectedMode) { it.copy(rawCustomConfig = "") }
                        }
                        showRawConfigDialog = false
                    },
                )
            },
        )
    }
}

@Composable
private fun ProxyInfoCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    highlight: Boolean = false,
) {
    val cs = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(
                if (highlight) cs.primary.copy(alpha = 0.09f) else cs.surfaceVariant.copy(alpha = 0.36f),
            )
            .padding(horizontal = 11.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = cs.onSurfaceVariant,
            maxLines = 1,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = if (highlight) cs.primary else cs.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

fun proxyModeLabel(context: android.content.Context, mode: ProxyMode): String = when (mode) {
    ProxyMode.DIRECT -> context.getString(R.string.proxy_mode_direct)
    ProxyMode.HTTP -> context.getString(R.string.proxy_mode_http)
    ProxyMode.SOCKS5 -> context.getString(R.string.proxy_mode_socks5)
    ProxyMode.MIHOMO -> context.getString(R.string.proxy_mode_mihomo)
    ProxyMode.SINGBOX -> context.getString(R.string.proxy_mode_singbox)
}
