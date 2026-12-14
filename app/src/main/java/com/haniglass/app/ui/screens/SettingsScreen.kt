package com.haniglass.app.ui.screens

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haniglass.app.data.AppPrefs
import com.haniglass.app.data.HanimeMirrors
import com.haniglass.app.player.Anime4KPluginManager
import com.haniglass.app.player.ShaderPluginNode
import com.haniglass.app.ui.CloudflareActivity
import com.haniglass.app.ui.glass.GlassAccent
import com.haniglass.app.ui.glass.GlassIcons
import com.haniglass.app.ui.glass.LiquidGlassCapsule
import com.haniglass.app.ui.glass.LiquidGlassChip
import com.haniglass.app.ui.glass.LiquidGlassIconButton
import com.haniglass.app.ui.glass.LiquidGlassQuality
import com.haniglass.app.ui.glass.LiquidGlassSectionHeader
import com.haniglass.app.ui.glass.LiquidGlassSurface
import com.haniglass.app.ui.glass.LocalGlassConfig

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    prefs: AppPrefs,
    anime4kManager: Anime4KPluginManager,
) {
    val context = LocalContext.current
    val glassConfig by prefs.glassConfig.collectAsState()
    val playerSettings by prefs.playerSettings.collectAsState()
    val networkSettings by prefs.networkSettings.collectAsState()
    val pluginState by anime4kManager.state.collectAsState()
    val accent = LocalGlassConfig.current.accent.primary

    var previewShaderNode by remember { mutableStateOf<ShaderPluginNode?>(null) }

    val shaderFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            anime4kManager.importExternalShader(uri)
                .onSuccess { node ->
                    Toast.makeText(context, "已注入外部插件: ${node.fileName}", Toast.LENGTH_SHORT).show()
                }
                .onFailure { err ->
                    Toast.makeText(context, "导入失败: ${err.message}", Toast.LENGTH_LONG).show()
                }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(top = 12.dp, bottom = 116.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // 顶部标题胶囊
        item(key = "title") {
            LiquidGlassCapsule(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                elevated = true,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = GlassIcons.Sparkles,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "插件与液态玻璃设置",
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                        )
                    }
                    Text(
                        text = "v1.0.0",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.58f),
                    )
                }
            }
        }

        // ============ 1. Anime4K 插件注入中心 ============
        item(key = "anime4k_section") {
            Column {
                LiquidGlassSectionHeader(title = "Anime4K 着色器插件注入中心")
                LiquidGlassSurface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    shape = RoundedCornerShape(22.dp),
                    elevated = true,
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "基于 libmpv GLSL 管线实时注入 Anime4K v4 超分与修复着色器，支持导入任意自定义 .glsl 插件文件。",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.72f),
                        )

                        // 预设选择
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            pluginState.presets.forEach { preset ->
                                LiquidGlassChip(
                                    text = "${preset.name} [${preset.badge}]",
                                    selected = pluginState.activePresetId == preset.id,
                                    onClick = { anime4kManager.selectPreset(preset.id) },
                                )
                            }
                        }

                        // 导入外部 .glsl 插件按钮
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            LiquidGlassCapsule(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { shaderFilePicker.launch(arrayOf("*/*")) },
                                tint = accent.copy(alpha = 0.30f),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 10.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = GlassIcons.Add,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "导入外部 .glsl 插件",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White,
                                    )
                                }
                            }

                            LiquidGlassCapsule(
                                modifier = Modifier.clickable {
                                    anime4kManager.resetCustomChainToLite()
                                    Toast.makeText(context, "已重置为官方 A+A 链", Toast.LENGTH_SHORT).show()
                                },
                                tint = Color(0x5518223A),
                            ) {
                                Text(
                                    text = "重置管线",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                )
                            }
                        }

                        // 自定义插件链列表（排序 + 开关 + 预览）
                        Text(
                            text = "自定义插件链（共 ${pluginState.customChain.size} 个节点，按顺序执行）",
                            style = MaterialTheme.typography.labelMedium,
                            color = accent,
                        )
                        pluginState.customChain.forEachIndexed { index, node ->
                            LiquidGlassSurface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { previewShaderNode = node },
                                shape = RoundedCornerShape(14.dp),
                                tint = if (node.enabled) Color(0x55192540) else Color(0x33101624),
                                borderAlpha = if (node.enabled) 0.36f else 0.16f,
                                useShader = false,
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${index + 1}. ${node.displayName}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Medium,
                                            color = if (node.enabled) Color.White else Color.White.copy(alpha = 0.45f),
                                        )
                                        Text(
                                            text = "${if (node.isBuiltIn) "内置" else "外部插件"} • HOOK: ${node.hookStage}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White.copy(alpha = 0.56f),
                                        )
                                    }
                                    LiquidGlassIconButton(
                                        icon = GlassIcons.ArrowUp,
                                        contentDescription = "上移",
                                        onClick = { anime4kManager.moveChainNode(index, -1) },
                                        size = 28.dp,
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    LiquidGlassIconButton(
                                        icon = GlassIcons.ArrowDown,
                                        contentDescription = "下移",
                                        onClick = { anime4kManager.moveChainNode(index, 1) },
                                        size = 28.dp,
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    LiquidGlassIconButton(
                                        icon = GlassIcons.Check,
                                        contentDescription = "启用切换",
                                        highlighted = node.enabled,
                                        onClick = { anime4kManager.toggleChainNode(node.id) },
                                        size = 28.dp,
                                    )
                                    if (!node.isBuiltIn) {
                                        Spacer(Modifier.width(4.dp))
                                        LiquidGlassIconButton(
                                            icon = GlassIcons.Delete,
                                            contentDescription = "删除插件",
                                            onClick = { anime4kManager.deleteCustomShader(node) },
                                            size = 28.dp,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // ============ 2. 全局液态玻璃界面引擎 ============
        item(key = "glass_section") {
            Column {
                LiquidGlassSectionHeader(title = "全局液态玻璃与性能档位")
                LiquidGlassSurface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    shape = RoundedCornerShape(22.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = "渲染档位（低功耗优化）",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.85f),
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            LiquidGlassQuality.entries.forEach { q ->
                                LiquidGlassChip(
                                    text = q.label,
                                    selected = glassConfig.quality == q,
                                    onClick = { prefs.updateGlassConfig { it.copy(quality = q) } },
                                )
                            }
                        }
                        Text(
                            text = glassConfig.quality.desc,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.62f),
                        )

                        Text(
                            text = "环境折射色系",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.85f),
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            GlassAccent.entries.forEach { ac ->
                                LiquidGlassChip(
                                    text = ac.label,
                                    selected = glassConfig.accent == ac,
                                    onClick = { prefs.updateGlassConfig { it.copy(accent = ac) } },
                                )
                            }
                        }

                        Column {
                            Text(
                                text = "高光折射强度：${(glassConfig.glassAlpha * 100).toInt()}%",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.85f),
                            )
                            Slider(
                                value = glassConfig.glassAlpha,
                                onValueChange = { v -> prefs.updateGlassConfig { it.copy(glassAlpha = v) } },
                                valueRange = 0.06f..0.28f,
                                colors = SliderDefaults.colors(
                                    thumbColor = Color.White,
                                    activeTrackColor = accent,
                                ),
                            )
                        }

                        SettingSwitchRow(
                            title = "背景极光缓慢流光动画",
                            subtitle = "关闭可进一步降低静止界面的 GPU 唤醒功耗",
                            checked = glassConfig.animateBackdrop,
                            onCheckedChange = { v -> prefs.updateGlassConfig { it.copy(animateBackdrop = v) } },
                        )
                    }
                }
            }
        }

        // ============ 3. MPV 播放内核与低开销调优 ============
        item(key = "player_section") {
            Column {
                LiquidGlassSectionHeader(title = "MPV 硬件解码与画质")
                LiquidGlassSurface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    shape = RoundedCornerShape(22.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = "硬件解码模式（启用 Anime4K 推荐 mediacodec-copy）",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.85f),
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf("mediacodec-copy", "mediacodec", "auto", "no").forEach { mode ->
                                LiquidGlassChip(
                                    text = mode,
                                    selected = playerSettings.hwdec == mode,
                                    onClick = { prefs.updatePlayerSettings { it.copy(hwdec = mode) } },
                                )
                            }
                        }

                        Text(
                            text = "默认清晰度",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.85f),
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf("4K", "1080P", "720P", "480P").forEach { q ->
                                LiquidGlassChip(
                                    text = q,
                                    selected = playerSettings.defaultQuality == q,
                                    onClick = { prefs.updatePlayerSettings { it.copy(defaultQuality = q) } },
                                )
                            }
                        }

                        SettingSwitchRow(
                            title = "GPU 繁忙时自动丢帧 (framedrop=vo)",
                            subtitle = "开启 Anime4K 时保证音画绝对同步、不卡顿",
                            checked = playerSettings.framedrop,
                            onCheckedChange = { v -> prefs.updatePlayerSettings { it.copy(framedrop = v) } },
                        )
                        SettingSwitchRow(
                            title = "启用 gpu-next 新一代渲染器",
                            subtitle = "实验性 libplacebo 后端，部分机型性能更佳",
                            checked = playerSettings.gpuNext,
                            onCheckedChange = { v -> prefs.updatePlayerSettings { it.copy(gpuNext = v) } },
                        )
                        SettingSwitchRow(
                            title = "去色带滤镜 (Deband)",
                            subtitle = "减少暗场色块断层（略增 GPU 负载）",
                            checked = playerSettings.deband,
                            onCheckedChange = { v -> prefs.updatePlayerSettings { it.copy(deband = v) } },
                        )
                    }
                }
            }
        }

        // ============ 4. 站点镜像与 Cloudflare 验证 ============
        item(key = "network_section") {
            Column {
                LiquidGlassSectionHeader(title = "网络与镜像站点")
                LiquidGlassSurface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    shape = RoundedCornerShape(22.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = "站点域名",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.85f),
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            HanimeMirrors.URLS.forEach { url ->
                                LiquidGlassChip(
                                    text = url.removePrefix("https://").removeSuffix("/"),
                                    selected = networkSettings.baseUrl == url,
                                    onClick = { prefs.updateNetworkSettings { it.copy(baseUrl = url) } },
                                )
                            }
                        }

                        SettingSwitchRow(
                            title = "启用备用媒体 CDN",
                            subtitle = "将 vdownload.hembed.com 切换为 cdn77 备用节点",
                            checked = networkSettings.useBackupCdn,
                            onCheckedChange = { v -> prefs.updateNetworkSettings { it.copy(useBackupCdn = v) } },
                        )

                        LiquidGlassCapsule(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    context.startActivity(
                                        Intent(context, CloudflareActivity::class.java)
                                            .putExtra(CloudflareActivity.EXTRA_URL, networkSettings.baseUrl),
                                    )
                                },
                            tint = Color(0x661C2742),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 11.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = GlassIcons.Shield,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "手动打开 Cloudflare 验证页刷新 Cookie",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // GLSL 着色器代码预览弹窗
    previewShaderNode?.let { node ->
        val codeText = remember(node.absolutePath) { anime4kManager.readShaderPreview(node.absolutePath) }
        AlertDialog(
            onDismissRequest = { previewShaderNode = null },
            containerColor = Color(0xF0111829),
            titleContentColor = Color.White,
            textContentColor = Color.White.copy(alpha = 0.85f),
            title = { Text(node.fileName, style = MaterialTheme.typography.titleMedium) },
            text = {
                Text(
                    text = codeText,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                )
            },
            confirmButton = {
                TextButton(onClick = { previewShaderNode = null }) {
                    Text("关闭", color = accent)
                }
            },
        )
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val accent = LocalGlassConfig.current.accent.primary
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.60f),
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = accent.copy(alpha = 0.65f),
                uncheckedThumbColor = Color.White.copy(alpha = 0.7f),
                uncheckedTrackColor = Color.White.copy(alpha = 0.16f),
            ),
        )
    }
}
