package com.haniglass.app.ui.screens

import android.app.Activity
import android.content.Intent
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import com.haniglass.app.BuildConfig
import com.haniglass.app.HaniGlassApp
import com.haniglass.app.R
import com.haniglass.app.data.AppPrefs
import com.haniglass.app.data.HanimeMirrors
import com.haniglass.app.player.Anime4KPluginManager
import com.haniglass.app.player.ShaderPluginNode
import com.haniglass.app.ui.CloudflareActivity
import com.haniglass.app.ui.LoginActivity
import com.haniglass.app.ui.glass.GlassIcons
import com.haniglass.app.ui.glass.LiquidGlassCapsule
import com.haniglass.app.ui.glass.LiquidGlassDropdownRow
import com.haniglass.app.ui.glass.LiquidGlassIconButton
import com.haniglass.app.ui.glass.LiquidGlassSectionHeader
import com.haniglass.app.ui.glass.LiquidGlassSurface
import com.haniglass.app.ui.glass.MonetGlassCanvas
import com.haniglass.app.ui.glass.ThemeMode
import com.haniglass.app.ui.glass.jellyClickable
import com.haniglass.app.util.AppLanguage
import com.haniglass.app.util.LocaleHelper
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import java.util.Locale

private const val PROJECT_GITHUB_URL = "https://github.com/Nuni-Zixi/HaniGlass"

@Composable
fun SettingsScreen(
    app: HaniGlassApp,
    prefs: AppPrefs,
    anime4kManager: Anime4KPluginManager,
    sharedBackdrop: Backdrop,
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val cs = MaterialTheme.colorScheme
    val pageBackdrop = rememberLayerBackdrop()

    val glassConfig by prefs.glassConfig.collectAsState()
    val playerSettings by prefs.playerSettings.collectAsState()
    val storageSettings by prefs.storageSettings.collectAsState()
    val networkSettings by prefs.networkSettings.collectAsState()
    val pluginState by anime4kManager.state.collectAsState()
    val userProfile by prefs.userProfile.collectAsState()

    var currentLang by remember { mutableStateOf(LocaleHelper.getSavedLanguage(context)) }
    var previewShaderNode by remember { mutableStateOf<ShaderPluginNode?>(null) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var cacheBytes by remember { mutableLongStateOf(app.computeCacheBytes()) }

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

    val downloadDirPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { treeUri ->
        if (treeUri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    treeUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            }
            val label = treeUri.lastPathSegment?.substringAfter(':').orEmpty().ifBlank { treeUri.toString() }
            prefs.updateStorageSettings {
                it.copy(downloadTreeUri = treeUri.toString(), downloadDirLabel = label)
            }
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
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 108.dp, bottom = 118.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
            // ============ 1. 外观与灵动动效（单条下拉选项） ============
            item(key = "appearance_section") {
                Column {
                    LiquidGlassSectionHeader(title = stringResource(R.string.settings_sec_appearance))
                    LiquidGlassSurface(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        shape = RoundedCornerShape(22.dp),
                        backdrop = null,
                        elevated = false,
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            val themeOptions = listOf(
                                ThemeMode.SYSTEM to stringResource(R.string.theme_system),
                                ThemeMode.LIGHT to stringResource(R.string.theme_light),
                                ThemeMode.DARK to stringResource(R.string.theme_dark),
                            )
                            LiquidGlassDropdownRow(
                                title = stringResource(R.string.settings_theme_mode),
                                selectedLabel = themeOptions.first { it.first == glassConfig.themeMode }.second,
                                options = themeOptions,
                                onSelect = { mode -> prefs.updateGlassConfig { it.copy(themeMode = mode) } },
                            )

                            val langOptions = AppLanguage.entries.map { lang ->
                                lang to if (lang == AppLanguage.SYSTEM) stringResource(R.string.lang_system) else lang.nativeLabel
                            }
                            LiquidGlassDropdownRow(
                                title = stringResource(R.string.settings_language),
                                selectedLabel = langOptions.first { it.first == currentLang }.second,
                                options = langOptions,
                                onSelect = { lang ->
                                    if (currentLang != lang) {
                                        currentLang = lang
                                        LocaleHelper.saveLanguage(context, lang)
                                        activity?.recreate()
                                    }
                                },
                            )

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
                        }
                    }
                }
            }

            // ============ 2. Anime4K 超分插件注入（单条下拉选项 + 外部导入） ============
            item(key = "anime4k_section") {
                Column {
                    LiquidGlassSectionHeader(title = stringResource(R.string.settings_sec_anime4k))
                    LiquidGlassSurface(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        shape = RoundedCornerShape(22.dp),
                        backdrop = null,
                        elevated = false,
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            val presetOptions = pluginState.presets.map { p ->
                                p.id to "${stringResource(anime4kPresetLabelRes(p.id))} [${p.badge}]"
                            }
                            LiquidGlassDropdownRow(
                                title = stringResource(R.string.settings_anime4k_preset),
                                subtitle = stringResource(anime4kPresetDescRes(pluginState.activePresetId)),
                                selectedLabel = presetOptions.firstOrNull { it.first == pluginState.activePresetId }?.second
                                    ?: presetOptions.first().second,
                                options = presetOptions,
                                onSelect = { id -> anime4kManager.selectPreset(id) },
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                LiquidGlassCapsule(
                                    modifier = Modifier.weight(1f),
                                    onClick = { shaderFilePicker.launch(arrayOf("*/*")) },
                                    backdrop = null,
                                    tint = cs.primaryContainer.copy(alpha = 0.72f),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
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
                                    tint = cs.secondaryContainer.copy(alpha = 0.72f),
                                ) {
                                    Text(
                                        text = stringResource(R.string.settings_reset_chain),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = cs.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    )
                                }
                            }

                            if (pluginState.activePresetId == "custom" || pluginState.installedCustomFiles.isNotEmpty()) {
                                Text(
                                    text = stringResource(R.string.settings_custom_chain_title, pluginState.customChain.size),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = cs.primary,
                                )
                                pluginState.customChain.forEachIndexed { index, node ->
                                    LiquidGlassSurface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .jellyClickable(isGlassExpand = false) { previewShaderNode = node },
                                        shape = RoundedCornerShape(14.dp),
                                        backdrop = null,
                                        elevated = false,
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
            }

            // ============ 3. MPV 多硬解与渲染设置（全部单条下拉选项） ============
            item(key = "player_section") {
                Column {
                    LiquidGlassSectionHeader(title = stringResource(R.string.settings_sec_mpv))
                    LiquidGlassSurface(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        shape = RoundedCornerShape(22.dp),
                        backdrop = null,
                        elevated = false,
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            val hwdecOptions = listOf(
                                "mediacodec-copy" to "HW (mediacodec-copy)",
                                "mediacodec" to "HW+ (mediacodec)",
                                "auto-copy" to "Auto (auto-copy)",
                                "vulkan-copy" to "Vulkan (vulkan-copy)",
                                "vulkan" to "Vulkan+ (vulkan)",
                                "no" to "SW (CPU)",
                            )
                            LiquidGlassDropdownRow(
                                title = stringResource(R.string.settings_hwdec),
                                selectedLabel = hwdecOptions.firstOrNull { it.first == playerSettings.hwdec }?.second
                                    ?: playerSettings.hwdec,
                                options = hwdecOptions,
                                onSelect = { mode -> prefs.updatePlayerSettings { it.copy(hwdec = mode) } },
                            )

                            val voOptions = listOf(
                                "gpu" to "GPU (OpenGL ES)",
                                "gpu-next" to "GPU-Next (libplacebo)",
                            )
                            LiquidGlassDropdownRow(
                                title = stringResource(R.string.settings_renderer),
                                selectedLabel = voOptions.firstOrNull { it.first == playerSettings.renderer }?.second
                                    ?: playerSettings.renderer,
                                options = voOptions,
                                onSelect = { vo -> prefs.updatePlayerSettings { it.copy(renderer = vo) } },
                            )

                            val profileOptions = listOf(
                                "default" to "Default",
                                "fast" to "Fast (Low Power)",
                                "gpu-hq" to "GPU-HQ (High Quality)",
                            )
                            LiquidGlassDropdownRow(
                                title = stringResource(R.string.settings_profile),
                                selectedLabel = profileOptions.firstOrNull { it.first == playerSettings.profile }?.second
                                    ?: playerSettings.profile,
                                options = profileOptions,
                                onSelect = { p -> prefs.updatePlayerSettings { it.copy(profile = p) } },
                            )

                            val qualityOptions = listOf("4K", "1080P", "720P", "480P").map { it to it }
                            LiquidGlassDropdownRow(
                                title = stringResource(R.string.settings_default_quality),
                                selectedLabel = playerSettings.defaultQuality,
                                options = qualityOptions,
                                onSelect = { q -> prefs.updatePlayerSettings { it.copy(defaultQuality = q) } },
                            )

                            val speedOptions = listOf(1.5f, 2.0f, 2.5f, 3.0f).map { it to "${it}x" }
                            LiquidGlassDropdownRow(
                                title = stringResource(R.string.settings_long_press_speed),
                                selectedLabel = "${playerSettings.longPressSpeed}x",
                                options = speedOptions,
                                onSelect = { s -> prefs.updatePlayerSettings { it.copy(longPressSpeed = s) } },
                            )

                            SettingSwitchRow(
                                title = stringResource(R.string.settings_framedrop),
                                subtitle = stringResource(R.string.settings_framedrop_desc),
                                checked = playerSettings.framedrop,
                                onCheckedChange = { v -> prefs.updatePlayerSettings { it.copy(framedrop = v) } },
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

            // ============ 4. 自定义缓存与下载存储目录 ============
            item(key = "storage_section") {
                Column {
                    LiquidGlassSectionHeader(title = stringResource(R.string.settings_sec_storage))
                    LiquidGlassSurface(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        shape = RoundedCornerShape(22.dp),
                        backdrop = null,
                        elevated = false,
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            val imgCacheOptions = listOf(32, 64, 128, 256).map { it to "${it} MB" }
                            LiquidGlassDropdownRow(
                                title = stringResource(R.string.settings_image_cache_limit),
                                selectedLabel = "${storageSettings.imageCacheMb} MB",
                                options = imgCacheOptions,
                                onSelect = { mb -> prefs.updateStorageSettings { it.copy(imageCacheMb = mb) } },
                            )

                            val bufferOptions = listOf(15, 30, 60, 120).map { it to "${it}s" }
                            LiquidGlassDropdownRow(
                                title = stringResource(R.string.settings_mpv_buffer),
                                selectedLabel = "${playerSettings.cacheSecs}s",
                                options = bufferOptions,
                                onSelect = { sec -> prefs.updatePlayerSettings { it.copy(cacheSecs = sec) } },
                            )

                            SettingSwitchRow(
                                title = stringResource(R.string.settings_page_cache),
                                subtitle = stringResource(R.string.settings_page_cache_desc),
                                checked = storageSettings.keepPageCache,
                                onCheckedChange = { v -> prefs.updateStorageSettings { it.copy(keepPageCache = v) } },
                            )

                            // 自定义下载目录行
                            val dirLabel = storageSettings.downloadDirLabel
                                .ifBlank { stringResource(R.string.download_default_dir) }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { downloadDirPicker.launch(null) }
                                    .padding(vertical = 8.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.settings_download_dir),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = cs.onSurface,
                                    )
                                    Text(
                                        text = dirLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = cs.primary,
                                    )
                                }
                                Icon(
                                    imageVector = GlassIcons.Folder,
                                    contentDescription = null,
                                    tint = cs.primary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }

                            val cacheMbText = String.format(Locale.US, "%.1f MB", cacheBytes / (1024.0 * 1024.0))
                            LiquidGlassCapsule(
                                modifier = Modifier.fillMaxWidth(),
                                onClick = {
                                    app.clearAllCaches()
                                    cacheBytes = app.computeCacheBytes()
                                    Toast.makeText(
                                        context,
                                        context.getString(R.string.toast_cache_cleared),
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                },
                                backdrop = null,
                                tint = cs.secondaryContainer.copy(alpha = 0.65f),
                            ) {
                                Text(
                                    text = stringResource(R.string.settings_clear_cache, cacheMbText),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = cs.onSecondaryContainer,
                                    modifier = Modifier
                                        .align(Alignment.Center)
                                        .padding(vertical = 10.dp),
                                )
                            }
                        }
                    }
                }
            }

            // ============ 5. 网络、镜像与官方账号 ============
            item(key = "network_section") {
                Column {
                    LiquidGlassSectionHeader(title = stringResource(R.string.settings_sec_network))
                    LiquidGlassSurface(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        shape = RoundedCornerShape(22.dp),
                        backdrop = null,
                        elevated = false,
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            val mirrorOptions = HanimeMirrors.URLS.map { url ->
                                url to url.removePrefix("https://").removeSuffix("/")
                            }
                            LiquidGlassDropdownRow(
                                title = stringResource(R.string.settings_mirror_domain),
                                selectedLabel = mirrorOptions.firstOrNull { it.first == networkSettings.baseUrl }?.second
                                    ?: networkSettings.baseUrl,
                                options = mirrorOptions,
                                onSelect = { url -> prefs.updateNetworkSettings { it.copy(baseUrl = url) } },
                            )

                            SettingSwitchRow(
                                title = stringResource(R.string.settings_backup_cdn),
                                subtitle = stringResource(R.string.settings_backup_cdn_desc),
                                checked = networkSettings.useBackupCdn,
                                onCheckedChange = { v -> prefs.updateNetworkSettings { it.copy(useBackupCdn = v) } },
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                LiquidGlassCapsule(
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        context.startActivity(Intent(context, LoginActivity::class.java))
                                    },
                                    backdrop = null,
                                    tint = cs.primaryContainer.copy(alpha = 0.72f),
                                ) {
                                    Text(
                                        text = userProfile?.username ?: stringResource(R.string.account_sign_in),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = cs.onPrimaryContainer,
                                        modifier = Modifier.align(Alignment.Center).padding(vertical = 10.dp),
                                    )
                                }
                                LiquidGlassCapsule(
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        context.startActivity(
                                            Intent(context, CloudflareActivity::class.java)
                                                .putExtra(CloudflareActivity.EXTRA_URL, networkSettings.baseUrl),
                                        )
                                    },
                                    backdrop = null,
                                    tint = cs.secondaryContainer.copy(alpha = 0.72f),
                                ) {
                                    Text(
                                        text = stringResource(R.string.settings_open_cf),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = cs.onSecondaryContainer,
                                        modifier = Modifier.align(Alignment.Center).padding(vertical = 10.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // ============ 6. 关于界面入口 ============
            item(key = "about_section") {
                Column {
                    LiquidGlassSectionHeader(title = stringResource(R.string.settings_sec_about))
                    LiquidGlassSurface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .jellyClickable(isGlassExpand = false) { showAboutDialog = true },
                        shape = RoundedCornerShape(22.dp),
                        backdrop = null,
                        elevated = false,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = GlassIcons.Info,
                                    contentDescription = null,
                                    tint = cs.primary,
                                    modifier = Modifier.size(22.dp),
                                )
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = stringResource(R.string.settings_about_entry),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = cs.onSurface,
                                    )
                                    Text(
                                        text = "v${BuildConfig.VERSION_NAME}  •  Apache-2.0",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = cs.onSurfaceVariant,
                                    )
                                }
                            }
                            Icon(
                                imageVector = GlassIcons.ChevronRight,
                                contentDescription = null,
                                tint = cs.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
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
            refractionHeight = 16.dp,
            refractionAmount = 24.dp,
            blurRadius = 8.dp,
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
                        imageVector = GlassIcons.Settings,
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

    // GLSL 着色器源码预览弹窗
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

    // 关于 HaniFlow 完整弹窗（项目地址、借鉴致敬、开源协议、免责声明）
    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        painter = painterResource(R.drawable.ic_launcher_fg),
                        contentDescription = null,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp)),
                    )
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.onSurfaceVariant,
                        )
                    }
                }
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = stringResource(R.string.about_tagline),
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurface,
                    )

                    LiquidGlassCapsule(
                        modifier = Modifier.fillMaxWidth(),
                        backdrop = null,
                        tint = cs.primaryContainer.copy(alpha = 0.78f),
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, PROJECT_GITHUB_URL.toUri()))
                            }
                        },
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 9.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = stringResource(R.string.about_repo),
                                style = MaterialTheme.typography.labelMedium,
                                color = cs.onPrimaryContainer,
                            )
                            Text(
                                text = PROJECT_GITHUB_URL,
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.primary,
                            )
                        }
                    }

                    HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.5f))

                    Text(
                        text = stringResource(R.string.about_credits_title),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = cs.primary,
                    )
                    Text(
                        text = stringResource(R.string.about_credits_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                    )

                    HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.5f))

                    Text(
                        text = stringResource(R.string.about_license_title),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = cs.primary,
                    )
                    Text(
                        text = stringResource(R.string.about_license_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                    )

                    HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.5f))

                    Text(
                        text = stringResource(R.string.about_disclaimer_title),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = cs.error,
                    )
                    Text(
                        text = stringResource(R.string.about_disclaimer_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showAboutDialog = false }) {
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
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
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
