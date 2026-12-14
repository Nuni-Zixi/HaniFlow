package com.haniglass.app.ui.screens

import android.app.Activity
import android.content.Intent
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haniglass.app.BuildConfig
import com.haniglass.app.R
import com.haniglass.app.data.AppPrefs
import com.haniglass.app.data.HanimeMirrors
import com.haniglass.app.player.Anime4KPluginManager
import com.haniglass.app.player.ShaderPluginNode
import com.haniglass.app.ui.CloudflareActivity
import com.haniglass.app.ui.glass.GlassIcons
import com.haniglass.app.ui.glass.LiquidGlassCapsule
import com.haniglass.app.ui.glass.LiquidGlassChip
import com.haniglass.app.ui.glass.LiquidGlassIconButton
import com.haniglass.app.ui.glass.LiquidGlassQuality
import com.haniglass.app.ui.glass.LiquidGlassSectionHeader
import com.haniglass.app.ui.glass.LiquidGlassSurface
import com.haniglass.app.ui.glass.ThemeMode
import com.haniglass.app.util.AppLanguage
import com.haniglass.app.util.LocaleHelper
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    prefs: AppPrefs,
    anime4kManager: Anime4KPluginManager,
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val cs = MaterialTheme.colorScheme
    val pageBackdrop = rememberLayerBackdrop()

    val glassConfig by prefs.glassConfig.collectAsState()
    val playerSettings by prefs.playerSettings.collectAsState()
    val networkSettings by prefs.networkSettings.collectAsState()
    val pluginState by anime4kManager.state.collectAsState()
    var currentLang by remember { mutableStateOf(LocaleHelper.getSavedLanguage(context)) }
    var previewShaderNode by remember { mutableStateOf<ShaderPluginNode?>(null) }

    val shaderFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            anime4kManager.importExternalShader(uri)
                .onSuccess { node ->
                    Toast.makeText(
                        context,
                        context.getString(R.string.toast_shader_imported, node.fileName),
                        Toast.LENGTH_SHORT,
                    ).show()
                }
                .onFailure { err ->
                    Toast.makeText(
                        context,
                        context.getString(R.string.toast_shader_import_failed, err.message.orEmpty()),
                        Toast.LENGTH_LONG,
                    ).show()
                }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(pageBackdrop),
            contentPadding = PaddingValues(top = 110.dp, bottom = 116.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // ============ 1. 外观、莫奈取色、深浅色与多国语言 ============
            item(key = "appearance_section") {
                Column {
                    LiquidGlassSectionHeader(title = stringResource(R.string.settings_sec_appearance))
                    LiquidGlassSurface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        shape = RoundedCornerShape(22.dp),
                        backdrop = null,
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.settings_theme_mode),
                                style = MaterialTheme.typography.labelMedium,
                                color = cs.onSurface,
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                listOf(
                                    ThemeMode.SYSTEM to R.string.theme_system,
                                    ThemeMode.LIGHT to R.string.theme_light,
                                    ThemeMode.DARK to R.string.theme_dark,
                                ).forEach { (mode, resId) ->
                                    LiquidGlassChip(
                                        text = stringResource(resId),
                                        selected = glassConfig.themeMode == mode,
                                        backdrop = null,
                                        onClick = { prefs.updateGlassConfig { it.copy(themeMode = mode) } },
                                    )
                                }
                            }

                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                SettingSwitchRow(
                                    title = stringResource(R.string.settings_monet_title),
                                    subtitle = stringResource(R.string.settings_monet_desc),
                                    checked = glassConfig.dynamicColor,
                                    onCheckedChange = { v -> prefs.updateGlassConfig { it.copy(dynamicColor = v) } },
                                )
                            }

                            SettingSwitchRow(
                                title = stringResource(R.string.settings_motion_title),
                                subtitle = stringResource(R.string.settings_motion_desc),
                                checked = glassConfig.enableFluidMotion,
                                onCheckedChange = { v -> prefs.updateGlassConfig { it.copy(enableFluidMotion = v) } },
                            )

                            Text(
                                text = stringResource(R.string.settings_glass_quality),
                                style = MaterialTheme.typography.labelMedium,
                                color = cs.onSurface,
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                listOf(
                                    LiquidGlassQuality.FULL to R.string.glass_quality_full,
                                    LiquidGlassQuality.BALANCED to R.string.glass_quality_balanced,
                                    LiquidGlassQuality.ECO to R.string.glass_quality_eco,
                                ).forEach { (q, resId) ->
                                    LiquidGlassChip(
                                        text = stringResource(resId),
                                        selected = glassConfig.quality == q,
                                        backdrop = null,
                                        onClick = { prefs.updateGlassConfig { it.copy(quality = q) } },
                                    )
                                }
                            }
                            Text(
                                text = stringResource(
                                    when (glassConfig.quality) {
                                        LiquidGlassQuality.FULL -> R.string.glass_quality_full_desc
                                        LiquidGlassQuality.BALANCED -> R.string.glass_quality_balanced_desc
                                        LiquidGlassQuality.ECO -> R.string.glass_quality_eco_desc
                                    },
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.onSurfaceVariant,
                            )

                            Text(
                                text = stringResource(R.string.settings_language),
                                style = MaterialTheme.typography.labelMedium,
                                color = cs.onSurface,
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                AppLanguage.entries.forEach { lang ->
                                    val label = if (lang == AppLanguage.SYSTEM) {
                                        stringResource(R.string.lang_system)
                                    } else {
                                        lang.nativeLabel
                                    }
                                    LiquidGlassChip(
                                        text = label,
                                        selected = currentLang == lang,
                                        backdrop = null,
                                        onClick = {
                                            if (currentLang != lang) {
                                                currentLang = lang
                                                LocaleHelper.saveLanguage(context, lang)
                                                activity?.recreate()
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // ============ 2. Anime4K 插件注入中心 ============
            item(key = "anime4k_section") {
                Column {
                    LiquidGlassSectionHeader(title = stringResource(R.string.settings_sec_anime4k))
                    LiquidGlassSurface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        shape = RoundedCornerShape(22.dp),
                        backdrop = null,
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.settings_anime4k_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant,
                            )

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                pluginState.presets.forEach { preset ->
                                    LiquidGlassChip(
                                        text = "${stringResource(anime4kPresetLabelRes(preset.id))} [${preset.badge}]",
                                        selected = pluginState.activePresetId == preset.id,
                                        backdrop = null,
                                        onClick = { anime4kManager.selectPreset(preset.id) },
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                LiquidGlassCapsule(
                                    modifier = Modifier.weight(1f),
                                    onClick = { shaderFilePicker.launch(arrayOf("*/*")) },
                                    backdrop = null,
                                    tint = cs.primaryContainer,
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
                                            tint = cs.onPrimaryContainer,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = stringResource(R.string.settings_import_glsl),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = cs.onPrimaryContainer,
                                        )
                                    }
                                }

                                LiquidGlassCapsule(
                                    onClick = {
                                        anime4kManager.resetCustomChainToLite()
                                        Toast.makeText(
                                            context,
                                            context.getString(R.string.toast_chain_reset),
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                    },
                                    backdrop = null,
                                    tint = cs.secondaryContainer,
                                ) {
                                    Text(
                                        text = stringResource(R.string.settings_reset_chain),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = cs.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    )
                                }
                            }

                            Text(
                                text = stringResource(R.string.settings_custom_chain_title, pluginState.customChain.size),
                                style = MaterialTheme.typography.labelMedium,
                                color = cs.primary,
                            )
                            pluginState.customChain.forEachIndexed { index, node ->
                                LiquidGlassSurface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { previewShaderNode = node },
                                    shape = RoundedCornerShape(14.dp),
                                    backdrop = null,
                                    tint = if (node.enabled) cs.surfaceContainerHigh else cs.surfaceContainerLow,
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
                                                color = if (node.enabled) cs.onSurface else cs.onSurfaceVariant.copy(alpha = 0.55f),
                                            )
                                            val sourceTag = stringResource(
                                                if (node.isBuiltIn) R.string.settings_shader_builtin else R.string.settings_shader_external,
                                            )
                                            Text(
                                                text = "$sourceTag • HOOK: ${node.hookStage}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = cs.onSurfaceVariant,
                                            )
                                        }
                                        LiquidGlassIconButton(
                                            icon = GlassIcons.ArrowUp,
                                            contentDescription = "Up",
                                            onClick = { anime4kManager.moveChainNode(index, -1) },
                                            backdrop = null,
                                            size = 28.dp,
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        LiquidGlassIconButton(
                                            icon = GlassIcons.ArrowDown,
                                            contentDescription = "Down",
                                            onClick = { anime4kManager.moveChainNode(index, 1) },
                                            backdrop = null,
                                            size = 28.dp,
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        LiquidGlassIconButton(
                                            icon = GlassIcons.Check,
                                            contentDescription = "Toggle",
                                            highlighted = node.enabled,
                                            onClick = { anime4kManager.toggleChainNode(node.id) },
                                            backdrop = null,
                                            size = 28.dp,
                                        )
                                        if (!node.isBuiltIn) {
                                            Spacer(Modifier.width(4.dp))
                                            LiquidGlassIconButton(
                                                icon = GlassIcons.Delete,
                                                contentDescription = stringResource(R.string.action_delete),
                                                onClick = { anime4kManager.deleteCustomShader(node) },
                                                backdrop = null,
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

            // ============ 3. MPV 播放内核与低开销调优 ============
            item(key = "player_section") {
                Column {
                    LiquidGlassSectionHeader(title = stringResource(R.string.settings_sec_mpv))
                    LiquidGlassSurface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        shape = RoundedCornerShape(22.dp),
                        backdrop = null,
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.settings_hwdec),
                                style = MaterialTheme.typography.labelMedium,
                                color = cs.onSurface,
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                listOf("mediacodec-copy", "mediacodec", "auto", "no").forEach { mode ->
                                    LiquidGlassChip(
                                        text = mode,
                                        selected = playerSettings.hwdec == mode,
                                        backdrop = null,
                                        onClick = { prefs.updatePlayerSettings { it.copy(hwdec = mode) } },
                                    )
                                }
                            }

                            Text(
                                text = stringResource(R.string.settings_default_quality),
                                style = MaterialTheme.typography.labelMedium,
                                color = cs.onSurface,
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                listOf("4K", "1080P", "720P", "480P").forEach { q ->
                                    LiquidGlassChip(
                                        text = q,
                                        selected = playerSettings.defaultQuality == q,
                                        backdrop = null,
                                        onClick = { prefs.updatePlayerSettings { it.copy(defaultQuality = q) } },
                                    )
                                }
                            }

                            SettingSwitchRow(
                                title = stringResource(R.string.settings_framedrop),
                                subtitle = stringResource(R.string.settings_framedrop_desc),
                                checked = playerSettings.framedrop,
                                onCheckedChange = { v -> prefs.updatePlayerSettings { it.copy(framedrop = v) } },
                            )
                            SettingSwitchRow(
                                title = stringResource(R.string.settings_gpu_next),
                                subtitle = stringResource(R.string.settings_gpu_next_desc),
                                checked = playerSettings.gpuNext,
                                onCheckedChange = { v -> prefs.updatePlayerSettings { it.copy(gpuNext = v) } },
                            )
                            SettingSwitchRow(
                                title = stringResource(R.string.settings_deband),
                                subtitle = stringResource(R.string.settings_deband_desc),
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
                    LiquidGlassSectionHeader(title = stringResource(R.string.settings_sec_network))
                    LiquidGlassSurface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        shape = RoundedCornerShape(22.dp),
                        backdrop = null,
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.settings_mirror_domain),
                                style = MaterialTheme.typography.labelMedium,
                                color = cs.onSurface,
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                HanimeMirrors.URLS.forEach { url ->
                                    LiquidGlassChip(
                                        text = url.removePrefix("https://").removeSuffix("/"),
                                        selected = networkSettings.baseUrl == url,
                                        backdrop = null,
                                        onClick = { prefs.updateNetworkSettings { it.copy(baseUrl = url) } },
                                    )
                                }
                            }

                            SettingSwitchRow(
                                title = stringResource(R.string.settings_backup_cdn),
                                subtitle = stringResource(R.string.settings_backup_cdn_desc),
                                checked = networkSettings.useBackupCdn,
                                onCheckedChange = { v -> prefs.updateNetworkSettings { it.copy(useBackupCdn = v) } },
                            )

                            LiquidGlassCapsule(
                                modifier = Modifier.fillMaxWidth(),
                                onClick = {
                                    context.startActivity(
                                        Intent(context, CloudflareActivity::class.java)
                                            .putExtra(CloudflareActivity.EXTRA_URL, networkSettings.baseUrl),
                                    )
                                },
                                backdrop = null,
                                tint = cs.secondaryContainer,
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
                                        tint = cs.onSecondaryContainer,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = stringResource(R.string.settings_open_cf),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = cs.onSecondaryContainer,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 顶部悬浮真液态玻璃标题胶囊
        LiquidGlassCapsule(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            backdrop = pageBackdrop,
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
                        tint = cs.primary,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.settings_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = cs.onSurface,
                    )
                }
                Text(
                    text = "v${BuildConfig.VERSION_NAME}",
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurfaceVariant,
                )
            }
        }
    }

    previewShaderNode?.let { node ->
        val codeText = remember(node.absolutePath) { anime4kManager.readShaderPreview(node.absolutePath) }
        AlertDialog(
            onDismissRequest = { previewShaderNode = null },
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
                    Text(stringResource(R.string.action_close))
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
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = cs.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = cs.onSurfaceVariant,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}
