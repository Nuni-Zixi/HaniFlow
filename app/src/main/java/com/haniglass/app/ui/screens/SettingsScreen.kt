package com.haniglass.app.ui.screens

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import coil.compose.AsyncImage
import com.haniglass.app.BuildConfig
import com.haniglass.app.HaniGlassApp
import com.haniglass.app.R
import com.haniglass.app.data.AppPrefs
import com.haniglass.app.data.DirectConnectDns
import com.haniglass.app.data.DirectConnectMode
import com.haniglass.app.data.FrameSyncMode
import com.haniglass.app.data.HanimeMirrors
import com.haniglass.app.data.PlayerCore
import com.haniglass.app.data.SiteSource
import com.haniglass.app.data.UpdateChannel
import com.haniglass.app.data.UpdateManager
import com.haniglass.app.data.VideoDownloader
import com.haniglass.app.player.Anime4KPluginManager
import com.haniglass.app.player.ShaderPluginNode
import com.haniglass.app.ui.CloudflareActivity
import com.haniglass.app.ui.LoginActivity
import com.haniglass.app.ui.glass.CrispUserAvatar
import com.haniglass.app.ui.glass.GlassIcons
import com.haniglass.app.ui.glass.LiquidGlassCapsule
import com.haniglass.app.ui.glass.LiquidGlassChip
import com.haniglass.app.ui.glass.LiquidGlassDialog
import com.haniglass.app.ui.glass.LiquidGlassDialogButton
import com.haniglass.app.ui.glass.LiquidGlassDropdownRow
import com.haniglass.app.ui.glass.LiquidGlassIconButton
import com.haniglass.app.ui.glass.LiquidGlassSectionHeader
import com.haniglass.app.ui.glass.LiquidGlassSurface
import com.haniglass.app.ui.glass.LiquidSprings
import com.haniglass.app.ui.glass.LocalIsDarkTheme
import com.haniglass.app.ui.glass.MONET_SEED_PRESETS
import com.haniglass.app.ui.glass.MonetGlassCanvas
import com.haniglass.app.ui.glass.ThemeMode
import com.haniglass.app.ui.glass.hueToSeedColorLong
import com.haniglass.app.ui.glass.jellyClickable
import com.haniglass.app.ui.glass.seedColorToHsl
import com.haniglass.app.util.AppLanguage
import com.haniglass.app.util.LocaleHelper
import com.kyant.backdrop.Backdrop
import kotlinx.coroutines.launch
import java.util.Locale

private const val PROJECT_GITHUB_URL = "https://github.com/Nuni-Zixi/HaniFlow"

private data class PendingSettingConfirm(
    val titleRes: Int,
    val optionLabel: String,
    val prosRes: Int,
    val consRes: Int,
    val onConfirm: () -> Unit,
)

private data class PendingNetworkNotice(
    val title: String,
    val body: String,
    val needsRestart: Boolean,
    val onApply: () -> Unit,
)

private fun restartHaniFlowApp(context: Context) {
    val pm = context.packageManager
    val launchIntent = pm.getLaunchIntentForPackage(context.packageName) ?: return
    val restartIntent = Intent.makeRestartActivityTask(launchIntent.component)
    context.startActivity(restartIntent)
    Runtime.getRuntime().exit(0)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    app: HaniGlassApp,
    prefs: AppPrefs,
    anime4kManager: Anime4KPluginManager,
    sharedBackdrop: Backdrop,
    listState: LazyListState = rememberLazyListState(),
    onOpenLibraryTab: (Int) -> Unit = {},
    onOpenDownloads: () -> Unit = {},
    onOpenGestureSettings: () -> Unit = {},
    onOpenPlayerCoreSettings: () -> Unit = {},
    onOpenProxySettings: () -> Unit = {},
    onSwitchSite: (SiteSource) -> Unit = {},
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val scope = rememberCoroutineScope()
    val cs = MaterialTheme.colorScheme
    val isDark = LocalIsDarkTheme.current

    val activeSite by prefs.activeSite.collectAsState()
    val glassConfig by prefs.glassConfig.collectAsState()
    val playerSettings by prefs.playerSettings.collectAsState()
    val storageSettings by prefs.storageSettings.collectAsState()
    val networkSettings by prefs.networkSettings.collectAsState()
    val proxySettings by prefs.proxySettings.collectAsState()
    val proxyTestResult by app.proxyManager.lastTestResult.collectAsState()
    val updateSettings by prefs.updateSettings.collectAsState()
    val updateState by app.updateManager.state.collectAsState()
    val privacySettings by prefs.privacySettings.collectAsState()
    val displaySettings by prefs.displaySettings.collectAsState()
    val downloads by app.downloader.downloads.collectAsState()
    val currentCountry by app.network.currentCountry.collectAsState()
    val pluginState by anime4kManager.state.collectAsState()
    val userProfile by prefs.userProfile.collectAsState()

    var currentLang by remember { mutableStateOf(LocaleHelper.getSavedLanguage(context)) }
    var previewShaderNode by remember { mutableStateOf<ShaderPluginNode?>(null) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var showCookieDialog by remember { mutableStateOf(false) }
    var showDirectHostDialog by remember { mutableStateOf(false) }
    var showAutoCacheDialog by remember { mutableStateOf(false) }
    var autoCacheInput by remember { mutableStateOf("") }
    var directHostInput by remember { mutableStateOf(networkSettings.preferredCfIp) }
    var probingDirectIp by remember { mutableStateOf(false) }
    var pendingConfirm by remember { mutableStateOf<PendingSettingConfirm?>(null) }
    var pendingNetworkNotice by remember { mutableStateOf<PendingNetworkNotice?>(null) }
    var showUpdateTokenDialog by remember { mutableStateOf(false) }
    var updateTokenInput by remember(updateSettings.githubToken) { mutableStateOf(updateSettings.githubToken) }
    var cookieInput by remember { mutableStateOf("") }
    var cacheBytes by remember { mutableLongStateOf(app.computeCacheBytes()) }
    var settingsSearchQuery by remember { mutableStateOf("") }
    val activeCore = playerSettings.coreEnum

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

    fun launchOfficialLogin() {
        if (!activeSite.supportsLogin) return
        LoginActivity.onLoginSuccess = {
            scope.launch { app.network.fetchHomePage() }
        }
        context.startActivity(
            Intent(context, LoginActivity::class.java)
                .putExtra(LoginActivity.EXTRA_SITE_ID, activeSite.id),
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier.fillMaxSize(),
        ) {
            MonetGlassCanvas(modifier = Modifier.fillMaxSize())
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 114.dp, bottom = 122.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // ============ 0. 专属官方账号登录中心（居中头像 + 官方个人信息快捷按钮） ============
                item(key = "account_hub_section") {
                    LiquidGlassSurface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        shape = RoundedCornerShape(26.dp),
                        backdrop = null,
                        elevated = false,
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            // 居中高清大头像（同步隐私「模糊头像」开关与当前站点）
                            CrispUserAvatar(
                                avatarUrl = if (activeSite.supportsLogin) userProfile?.avatarUrl else null,
                                contentDescription = userProfile?.username,
                                size = 78.dp,
                                blurred = privacySettings.blurAvatar,
                                onClick = if (activeSite.supportsLogin) ({ launchOfficialLogin() }) else null,
                            )

                            Spacer(Modifier.height(10.dp))

                            val displayNameText = when {
                                !activeSite.supportsLogin -> activeSite.displayName
                                userProfile == null -> "${activeSite.displayName} · ${stringResource(R.string.account_not_logged_in)}"
                                privacySettings.hideUserId -> stringResource(R.string.privacy_name_hidden)
                                else -> userProfile!!.username
                            }
                            Text(
                                text = displayNameText,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = cs.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(3.dp))
                            if (!activeSite.supportsLogin) {
                                Text(
                                    text = stringResource(R.string.site_login_unsupported),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = cs.error,
                                )
                            } else {
                                val uidLine = when {
                                    userProfile == null -> stringResource(R.string.account_sign_in_hint)
                                    privacySettings.hideUserId -> stringResource(R.string.privacy_id_hidden)
                                    else -> stringResource(R.string.account_id_fmt, userProfile!!.userId)
                                }
                                Text(
                                    text = uidLine,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (userProfile != null) cs.primary else cs.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = if (privacySettings.hideUserId) {
                                    stringResource(R.string.privacy_country_hidden)
                                } else {
                                    stringResource(R.string.account_country_fmt, currentCountry)
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )

                            Spacer(Modifier.height(14.dp))

                            // 登录 / Cookie / 退出登录按钮行（无登录站点自动置灰并禁用）
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (!activeSite.supportsLogin) {
                                    LiquidGlassChip(
                                        text = stringResource(R.string.account_sign_in),
                                        selected = false,
                                        enabled = false,
                                        backdrop = null,
                                        leadingIcon = GlassIcons.Account,
                                        onClick = {},
                                    )
                                    LiquidGlassChip(
                                        text = stringResource(R.string.account_cookie_login),
                                        selected = false,
                                        enabled = false,
                                        backdrop = null,
                                        onClick = {},
                                    )
                                } else if (userProfile == null) {
                                    LiquidGlassChip(
                                        text = stringResource(R.string.account_sign_in),
                                        selected = true,
                                        backdrop = null,
                                        leadingIcon = GlassIcons.Account,
                                        onClick = { launchOfficialLogin() },
                                    )
                                    LiquidGlassChip(
                                        text = stringResource(R.string.account_cookie_login),
                                        selected = false,
                                        backdrop = null,
                                        onClick = { showCookieDialog = true },
                                    )
                                } else {
                                    LiquidGlassChip(
                                        text = stringResource(R.string.account_cookie_login),
                                        selected = false,
                                        backdrop = null,
                                        onClick = { showCookieDialog = true },
                                    )
                                    LiquidGlassChip(
                                        text = stringResource(R.string.account_logout),
                                        selected = false,
                                        backdrop = null,
                                        onClick = { app.network.clearSessionCookies(activeSite) },
                                    )
                                }
                            }

                            Spacer(Modifier.height(10.dp))

                            // 隐私保护开关行：隐藏 ID（同步打码名字+ID+国家） / 模糊头像（全应用同步）
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                LiquidGlassChip(
                                    text = stringResource(R.string.privacy_hide_id),
                                    selected = privacySettings.hideUserId,
                                    backdrop = null,
                                    leadingIcon = if (privacySettings.hideUserId) GlassIcons.EyeOff else GlassIcons.Eye,
                                    onClick = {
                                        prefs.updatePrivacySettings { it.copy(hideUserId = !it.hideUserId) }
                                    },
                                )
                                LiquidGlassChip(
                                    text = stringResource(R.string.privacy_blur_avatar),
                                    selected = privacySettings.blurAvatar,
                                    backdrop = null,
                                    leadingIcon = if (privacySettings.blurAvatar) GlassIcons.EyeOff else GlassIcons.Eye,
                                    onClick = {
                                        prefs.updatePrivacySettings { it.copy(blurAvatar = !it.blurAvatar) }
                                    },
                                )
                            }

                            Spacer(Modifier.height(18.dp))
                            HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.4f))
                            Spacer(Modifier.height(16.dp))

                            // 6 个官方个人信息数据大气快捷按钮（2×3 均衡布局，含「关注的作者」）
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                ProfileQuickActionTile(
                                    icon = GlassIcons.History,
                                    label = stringResource(R.string.profile_btn_history),
                                    onClick = { onOpenLibraryTab(LibraryTabs.HISTORY) },
                                    modifier = Modifier.weight(1f),
                                )
                                ProfileQuickActionTile(
                                    icon = GlassIcons.Heart,
                                    label = stringResource(R.string.profile_btn_favorites),
                                    onClick = {
                                        onOpenLibraryTab(
                                            if (activeSite.supportsCloudLists && userProfile != null) LibraryTabs.SAVES else LibraryTabs.FAVORITES,
                                        )
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                                ProfileQuickActionTile(
                                    icon = GlassIcons.ThumbUp,
                                    label = stringResource(R.string.profile_btn_likes),
                                    enabled = activeSite.supportsCloudLists,
                                    onClick = { onOpenLibraryTab(LibraryTabs.LIKES) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                ProfileQuickActionTile(
                                    icon = GlassIcons.Follow,
                                    label = stringResource(R.string.profile_btn_following),
                                    enabled = activeSite.supportsCloudLists,
                                    onClick = { onOpenLibraryTab(LibraryTabs.FOLLOWING) },
                                    modifier = Modifier.weight(1f),
                                )
                                ProfileQuickActionTile(
                                    icon = GlassIcons.Account,
                                    label = stringResource(R.string.profile_btn_creators),
                                    enabled = activeSite.supportsCloudLists,
                                    onClick = { onOpenLibraryTab(LibraryTabs.CREATORS) },
                                    modifier = Modifier.weight(1f),
                                )
                                ProfileQuickActionTile(
                                    icon = GlassIcons.Playlist,
                                    label = stringResource(R.string.profile_btn_playlists),
                                    enabled = activeSite.supportsCloudLists,
                                    onClick = { onOpenLibraryTab(LibraryTabs.PLAYLISTS) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (!activeSite.supportsCloudLists) {
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = stringResource(R.string.site_cloud_unsupported, activeSite.displayName),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = cs.error,
                                )
                            }
                        }
                    }
                }

                // ============ 0.5 设置搜索框（位于「外观与莫奈配色」顶部，支持搜索全部设置项并快速跳转） ============
                item(key = "settings_search_bar") {
                    data class SettingsSearchEntry(
                        val title: String,
                        val subtitle: String,
                        val keywords: String,
                        val onJump: () -> Unit,
                    )
                    val entries = listOf(
                        SettingsSearchEntry(
                            title = stringResource(R.string.settings_sec_appearance),
                            subtitle = "${stringResource(R.string.settings_theme_mode)} · ${stringResource(R.string.settings_language)} · ${stringResource(R.string.settings_monet)}",
                            keywords = "外观 主题 深色 浅色 莫奈 配色 语言 theme monet color language dark light",
                            onJump = { scope.launch { listState.animateScrollToItem(2) } },
                        ),
                        SettingsSearchEntry(
                            title = stringResource(R.string.settings_sec_display),
                            subtitle = "${stringResource(R.string.settings_display_resolution)} · ${stringResource(R.string.settings_display_refresh_rate)}",
                            keywords = "分辨率 刷新率 帧率 屏幕 hz fps display resolution refresh",
                            onJump = { scope.launch { listState.animateScrollToItem(3) } },
                        ),
                        SettingsSearchEntry(
                            title = stringResource(R.string.settings_player_core_title),
                            subtitle = stringResource(playerCoreTitleRes(activeCore)),
                            keywords = "播放器 内核 mpv exoplayer media3 system mediaplayer core player kernel",
                            onJump = { onOpenPlayerCoreSettings() },
                        ),
                        SettingsSearchEntry(
                            title = stringResource(R.string.settings_sec_anime4k),
                            subtitle = "${stringResource(R.string.settings_anime4k_preset)} · ${stringResource(R.string.settings_frame_sync)} · .glsl",
                            keywords = "anime4k 超分 插件 着色器 glsl 补帧 插帧 锯齿 画质 shader upscale interpolation",
                            onJump = { scope.launch { listState.animateScrollToItem(5) } },
                        ),
                        SettingsSearchEntry(
                            title = stringResource(R.string.settings_sec_mpv),
                            subtitle = "${stringResource(R.string.settings_hwdec)} · ${stringResource(R.string.settings_renderer)} · ${stringResource(R.string.settings_deband)}",
                            keywords = "硬解 解码 渲染 vulkan gpu mediacodec deband 去色带 清晰度 hwdec renderer profile",
                            onJump = { scope.launch { listState.animateScrollToItem(6) } },
                        ),
                        SettingsSearchEntry(
                            title = stringResource(R.string.gesture_settings_title),
                            subtitle = stringResource(R.string.gesture_card_desc),
                            keywords = "手势 双击 长按 倍速 缩放 亮度 音量 滑动 gesture tap zoom speed",
                            onJump = { onOpenGestureSettings() },
                        ),
                        SettingsSearchEntry(
                            title = stringResource(R.string.settings_sec_storage),
                            subtitle = "${stringResource(R.string.settings_download_manager)} · ${stringResource(R.string.settings_auto_clear_cache)} · ${stringResource(R.string.settings_download_dir)}",
                            keywords = "缓存 下载 目录 清理 自动清除 存储 cache download folder storage clear",
                            onJump = { scope.launch { listState.animateScrollToItem(8) } },
                        ),
                        SettingsSearchEntry(
                            title = stringResource(R.string.settings_download_manager),
                            subtitle = stringResource(R.string.settings_download_manager_desc, downloads.size),
                            keywords = "下载管理 离线 视频 漫画 pdf zip downloads offline",
                            onJump = { onOpenDownloads() },
                        ),
                        SettingsSearchEntry(
                            title = stringResource(R.string.settings_proxy_card_title),
                            subtitle = "HTTP · SOCKS5 · Mihomo · Sing-box",
                            keywords = "代理 内核 节点 mihomo singbox sing-box clash http socks socks5 vless vmess trojan proxy",
                            onJump = { onOpenProxySettings() },
                        ),
                        SettingsSearchEntry(
                            title = stringResource(R.string.settings_sec_network),
                            subtitle = "${stringResource(R.string.settings_direct_mode)} · ${stringResource(R.string.settings_site_source)} · ${stringResource(R.string.settings_backup_cdn)}",
                            keywords = "网络 站点 切换 直连 doh host cdn hanime1 javchu pornbest hentaiclub hentaicity dns",
                            onJump = { scope.launch { listState.animateScrollToItem(10) } },
                        ),
                        SettingsSearchEntry(
                            title = stringResource(R.string.settings_sec_update),
                            subtitle = "${stringResource(R.string.update_channel_stable)} · ${stringResource(R.string.update_channel_ci)}",
                            keywords = "更新 检查更新 在线更新 测试版 稳定版 ci release update apk",
                            onJump = { scope.launch { listState.animateScrollToItem(11) } },
                        ),
                        SettingsSearchEntry(
                            title = stringResource(R.string.settings_about_title),
                            subtitle = "HaniFlow v${BuildConfig.VERSION_NAME}",
                            keywords = "关于 版本 协议 开源 免责声明 github about version license",
                            onJump = {
                                scope.launch { listState.animateScrollToItem(12) }
                                showAboutDialog = true
                            },
                        ),
                    )
                    val q = settingsSearchQuery.trim()
                    val matched = remember(q, entries) {
                        if (q.isEmpty()) emptyList()
                        else entries.filter { e ->
                            e.title.contains(q, ignoreCase = true) ||
                                e.subtitle.contains(q, ignoreCase = true) ||
                                e.keywords.contains(q, ignoreCase = true)
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        LiquidGlassCapsule(
                            modifier = Modifier.fillMaxWidth(),
                            backdrop = null,
                            elevated = false,
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .padding(horizontal = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = GlassIcons.Search,
                                    contentDescription = null,
                                    tint = cs.primary,
                                    modifier = Modifier.size(19.dp),
                                )
                                Spacer(Modifier.width(10.dp))
                                Box(modifier = Modifier.weight(1f)) {
                                    if (settingsSearchQuery.isEmpty()) {
                                        Text(
                                            text = stringResource(R.string.settings_search_placeholder),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = cs.onSurfaceVariant,
                                        )
                                    }
                                    BasicTextField(
                                        value = settingsSearchQuery,
                                        onValueChange = { settingsSearchQuery = it },
                                        singleLine = true,
                                        textStyle = TextStyle(color = cs.onSurface, fontSize = 14.5.sp),
                                        cursorBrush = SolidColor(cs.primary),
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                                if (settingsSearchQuery.isNotEmpty()) {
                                    LiquidGlassIconButton(
                                        icon = GlassIcons.Close,
                                        contentDescription = stringResource(R.string.action_clear),
                                        onClick = { settingsSearchQuery = "" },
                                        backdrop = null,
                                        size = 30.dp,
                                        iconSize = 15.dp,
                                    )
                                }
                            }
                        }

                        AnimatedVisibility(visible = q.isNotEmpty()) {
                            LiquidGlassSurface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(20.dp),
                                backdrop = null,
                                elevated = false,
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    if (matched.isEmpty()) {
                                        Text(
                                            text = stringResource(R.string.settings_search_empty),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = cs.onSurfaceVariant,
                                            modifier = Modifier.padding(8.dp),
                                        )
                                    } else {
                                        matched.forEach { entry ->
                                            val rowShape = RoundedCornerShape(14.dp)
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .jellyClickable(isGlassExpand = false, clipShape = rowShape) {
                                                        settingsSearchQuery = ""
                                                        entry.onJump()
                                                    }
                                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = entry.title,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = cs.onSurface,
                                                    )
                                                    Text(
                                                        text = entry.subtitle,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = cs.onSurfaceVariant,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                }
                                                Icon(
                                                    imageVector = GlassIcons.ChevronRight,
                                                    contentDescription = null,
                                                    tint = cs.primary,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // ============ 1. 外观与莫奈配色（已移除液态玻璃及动效开关，默认全局启用） ============
                item(key = "appearance_section") {
                    Column {
                        LiquidGlassSectionHeader(title = stringResource(R.string.settings_sec_appearance))
                        LiquidGlassSurface(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                            shape = RoundedCornerShape(24.dp),
                            backdrop = null,
                            elevated = false,
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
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

                                // 关闭系统莫奈取色后（或 Android 12 以下），自动展开自定义莫奈取色面板
                                val showCustomMonet = !glassConfig.dynamicColor || Build.VERSION.SDK_INT < Build.VERSION_CODES.S
                                AnimatedVisibility(
                                    visible = showCustomMonet,
                                    enter = expandVertically() + fadeIn(),
                                    exit = shrinkVertically() + fadeOut(),
                                ) {
                                    CustomMonetPalettePanel(
                                        selectedColorLong = glassConfig.customSeedColor,
                                        onSelectColor = { nextColor ->
                                            prefs.updateGlassConfig { it.copy(customSeedColor = nextColor) }
                                        },
                                    )
                                }
                            }
                        }
                    }
                }

                // ============ 1.5 屏幕分辨率与刷新率（自动识别设备硬件支持的分辨率与帧率） ============
                item(key = "display_mode_section") {
                    @Suppress("DEPRECATION")
                    val supportedModes = remember(activity) {
                        runCatching {
                            val disp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                                activity?.display
                            } else {
                                activity?.windowManager?.defaultDisplay
                            }
                            disp?.supportedModes?.toList().orEmpty()
                        }.getOrDefault(emptyList())
                    }
                    @Suppress("DEPRECATION")
                    val activeMode = remember(activity, displaySettings) {
                        runCatching {
                            val disp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                                activity?.display
                            } else {
                                activity?.windowManager?.defaultDisplay
                            }
                            disp?.mode
                        }.getOrNull()
                    }
                    val uniqueResolutions = remember(supportedModes) {
                        supportedModes
                            .map { it.physicalWidth to it.physicalHeight }
                            .distinct()
                            .sortedByDescending { it.first * it.second }
                    }
                    val uniqueRates = remember(supportedModes, displaySettings.preferredWidth, displaySettings.preferredHeight) {
                        val filtered = if (displaySettings.preferredWidth > 0 && displaySettings.preferredHeight > 0) {
                            supportedModes.filter {
                                it.physicalWidth == displaySettings.preferredWidth &&
                                    it.physicalHeight == displaySettings.preferredHeight
                            }.ifEmpty { supportedModes }
                        } else {
                            supportedModes
                        }
                        buildList {
                            filtered.forEach { m ->
                                add(kotlin.math.round(m.refreshRate).toInt())
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                    m.alternativeRefreshRates.forEach { alt ->
                                        add(kotlin.math.round(alt).toInt())
                                    }
                                }
                            }
                        }
                            .filter { it > 0 }
                            .distinct()
                            .sortedDescending()
                    }
                    val maxDetectedHz = uniqueRates.firstOrNull() ?: activeMode?.refreshRate?.let { kotlin.math.round(it).toInt() } ?: 60

                    Column {
                        LiquidGlassSectionHeader(title = stringResource(R.string.settings_sec_display))
                        LiquidGlassSurface(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                            shape = RoundedCornerShape(24.dp),
                            backdrop = null,
                            elevated = false,
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (activeMode != null) {
                                    Text(
                                        text = stringResource(
                                            R.string.settings_display_hardware_info,
                                            activeMode.physicalWidth,
                                            activeMode.physicalHeight,
                                            kotlin.math.round(activeMode.refreshRate).toInt(),
                                            supportedModes.size,
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = cs.primary,
                                    )
                                }

                                val resOptions = buildList {
                                    add((0 to 0) to stringResource(R.string.settings_display_auto_res))
                                    uniqueResolutions.forEach { (w, h) ->
                                        add((w to h) to "${w} × ${h}")
                                    }
                                }
                                val selectedResLabel = if (displaySettings.preferredWidth > 0 && displaySettings.preferredHeight > 0) {
                                    "${displaySettings.preferredWidth} × ${displaySettings.preferredHeight}"
                                } else {
                                    stringResource(R.string.settings_display_auto_res)
                                }
                                LiquidGlassDropdownRow(
                                    title = stringResource(R.string.settings_display_resolution),
                                    subtitle = stringResource(R.string.settings_display_resolution_desc),
                                    selectedLabel = selectedResLabel,
                                    options = resOptions,
                                    onSelect = { (w, h) ->
                                        prefs.updateDisplaySettings { it.copy(preferredWidth = w, preferredHeight = h) }
                                    },
                                )

                                val autoHzLabel = stringResource(R.string.settings_display_auto_hz_detected, maxDetectedHz)
                                val hzOptions = buildList {
                                    add(0 to autoHzLabel)
                                    uniqueRates.forEach { hz ->
                                        add(hz to "$hz Hz")
                                    }
                                }
                                val selectedHzLabel = if (displaySettings.preferredRefreshHz > 0) {
                                    "${displaySettings.preferredRefreshHz} Hz"
                                } else {
                                    autoHzLabel
                                }
                                LiquidGlassDropdownRow(
                                    title = stringResource(R.string.settings_display_refresh_rate),
                                    subtitle = stringResource(R.string.settings_display_refresh_rate_desc),
                                    selectedLabel = selectedHzLabel,
                                    options = hzOptions,
                                    onSelect = { hz ->
                                        prefs.updateDisplaySettings { it.copy(preferredRefreshHz = hz) }
                                    },
                                )
                            }
                        }
                    }
                }

                // ============ 1.8 播放器内核选择独立入口卡片 ============
                item(key = "player_core_card") {
                    Column {
                        LiquidGlassSectionHeader(title = stringResource(R.string.settings_player_core_section))
                        val coreCardShape = RoundedCornerShape(24.dp)
                        LiquidGlassSurface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .jellyClickable(isGlassExpand = false, clipShape = coreCardShape) {
                                    onOpenPlayerCoreSettings()
                                },
                            shape = coreCardShape,
                            backdrop = null,
                            elevated = false,
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 18.dp, vertical = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(
                                        imageVector = GlassIcons.Cpu,
                                        contentDescription = null,
                                        tint = cs.primary,
                                        modifier = Modifier.size(22.dp),
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = stringResource(R.string.settings_player_core_title),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = cs.onSurface,
                                        )
                                        Text(
                                            text = stringResource(
                                                R.string.settings_player_core_current,
                                                stringResource(playerCoreShortLabelRes(activeCore)),
                                            ),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = cs.primary,
                                        )
                                    }
                                }
                                Icon(
                                    imageVector = GlassIcons.ChevronRight,
                                    contentDescription = null,
                                    tint = cs.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }

                // ============ 2. Anime4K 超分插件注入与补帧（按站点 + 播放器内核能力自动同步置灰并红字标注） ============
                item(key = "anime4k_section") {
                    val a4kSupported = activeSite.supportsAnime4K && activeCore.supportsAnime4K
                    val frameSyncSupported = activeCore.supportsFrameInterpolation
                    Column {
                        LiquidGlassSectionHeader(title = stringResource(R.string.settings_sec_anime4k))
                        LiquidGlassSurface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .graphicsLayer { alpha = if (a4kSupported) 1f else 0.56f },
                            shape = RoundedCornerShape(24.dp),
                            backdrop = null,
                            elevated = false,
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                if (!activeCore.supportsAnime4K) {
                                    Text(
                                        text = stringResource(
                                            R.string.core_feature_unsupported,
                                            stringResource(playerCoreShortLabelRes(activeCore)),
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = cs.error,
                                    )
                                } else if (!activeSite.supportsAnime4K) {
                                    Text(
                                        text = stringResource(R.string.site_anime4k_unsupported, activeSite.displayName),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = cs.error,
                                    )
                                }
                                val presetOptions = pluginState.presets.map { p ->
                                    p.id to "${stringResource(anime4kPresetLabelRes(p.id))} [${p.badge}]"
                                }
                                val effectiveId = if (a4kSupported) pluginState.activePresetId else "off"
                                LiquidGlassDropdownRow(
                                    title = stringResource(R.string.settings_anime4k_preset),
                                    subtitle = stringResource(anime4kPresetDescRes(effectiveId)),
                                    selectedLabel = presetOptions.firstOrNull { it.first == effectiveId }?.second
                                        ?: presetOptions.first().second,
                                    options = presetOptions,
                                    enabled = a4kSupported,
                                    onSelect = { id ->
                                        if (a4kSupported && id != pluginState.activePresetId) {
                                            val optLabel = presetOptions.firstOrNull { it.first == id }?.second ?: id
                                            val (prosRes, consRes) = anime4kProsConsRes(id)
                                            pendingConfirm = PendingSettingConfirm(
                                                titleRes = R.string.settings_anime4k_preset,
                                                optionLabel = optLabel,
                                                prosRes = prosRes,
                                                consRes = consRes,
                                                onConfirm = { anime4kManager.selectPreset(id) },
                                            )
                                        }
                                    },
                                )

                                // Anime4K 下的帧率保持 / 运动补帧模式（原生帧率直出 / 屏幕刷新率同步 / 60-120Hz 平滑补帧）
                                val frameSyncOptions = listOf(
                                    FrameSyncMode.NATIVE.id to stringResource(R.string.frame_sync_native),
                                    FrameSyncMode.DISPLAY_RESAMPLE.id to stringResource(R.string.frame_sync_display),
                                    FrameSyncMode.INTERPOLATE_OVERSAMPLE.id to stringResource(R.string.frame_sync_oversample),
                                    FrameSyncMode.INTERPOLATE_SMOOTH.id to stringResource(R.string.frame_sync_smooth),
                                )
                                LiquidGlassDropdownRow(
                                    title = stringResource(R.string.settings_frame_sync),
                                    subtitle = stringResource(R.string.settings_frame_sync_desc),
                                    selectedLabel = frameSyncOptions.firstOrNull { it.first == playerSettings.frameSyncMode }?.second
                                        ?: frameSyncOptions.first().second,
                                    options = frameSyncOptions,
                                    enabled = frameSyncSupported,
                                    onSelect = { modeId ->
                                        if (frameSyncSupported) {
                                            prefs.updatePlayerSettings { it.copy(frameSyncMode = modeId) }
                                        }
                                    },
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    LiquidGlassCapsule(
                                        modifier = Modifier.weight(1f),
                                        onClick = if (a4kSupported) ({ shaderFilePicker.launch(arrayOf("*/*")) }) else null,
                                        backdrop = null,
                                        elevated = false,
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .defaultMinSize(minHeight = 46.dp)
                                                .padding(horizontal = 14.dp, vertical = 12.dp),
                                            horizontalArrangement = Arrangement.Center,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Icon(
                                                imageVector = GlassIcons.Add,
                                                contentDescription = null,
                                                tint = cs.primary,
                                                modifier = Modifier.size(18.dp),
                                            )
                                            Spacer(Modifier.width(7.dp))
                                            Text(
                                                text = stringResource(R.string.settings_import_glsl),
                                                style = MaterialTheme.typography.labelLarge,
                                                color = cs.primary,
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
                                        elevated = false,
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .defaultMinSize(minHeight = 46.dp)
                                                .padding(horizontal = 18.dp, vertical = 12.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = stringResource(R.string.settings_reset_chain),
                                                style = MaterialTheme.typography.labelLarge,
                                                color = cs.onSurface,
                                            )
                                        }
                                    }
                                }

                                if (pluginState.activePresetId == "custom" || pluginState.installedCustomFiles.isNotEmpty()) {
                                    Text(
                                        text = stringResource(R.string.settings_custom_chain_title, pluginState.customChain.size),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = cs.primary,
                                    )
                                    pluginState.customChain.forEachIndexed { index, node ->
                                        val nodeShape = RoundedCornerShape(16.dp)
                                        LiquidGlassSurface(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .jellyClickable(isGlassExpand = false, clipShape = nodeShape) {
                                                    previewShaderNode = node
                                                },
                                            shape = nodeShape,
                                            backdrop = null,
                                            elevated = false,
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = "${index + 1}. ${node.displayName}",
                                                        style = MaterialTheme.typography.bodyMedium,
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
                                                    size = 36.dp,
                                                    iconSize = 18.dp,
                                                )
                                                Spacer(Modifier.width(5.dp))
                                                LiquidGlassIconButton(
                                                    icon = GlassIcons.ArrowDown,
                                                    contentDescription = "Down",
                                                    onClick = { anime4kManager.moveChainNode(index, 1) },
                                                    backdrop = null,
                                                    size = 36.dp,
                                                    iconSize = 18.dp,
                                                )
                                                Spacer(Modifier.width(5.dp))
                                                LiquidGlassIconButton(
                                                    icon = GlassIcons.Check,
                                                    contentDescription = "Toggle",
                                                    highlighted = node.enabled,
                                                    onClick = { anime4kManager.toggleChainNode(node.id) },
                                                    backdrop = null,
                                                    size = 36.dp,
                                                    iconSize = 18.dp,
                                                )
                                                if (!node.isBuiltIn) {
                                                    Spacer(Modifier.width(5.dp))
                                                    LiquidGlassIconButton(
                                                        icon = GlassIcons.Delete,
                                                        contentDescription = stringResource(R.string.action_delete),
                                                        onClick = { anime4kManager.deleteCustomShader(node) },
                                                        backdrop = null,
                                                        size = 36.dp,
                                                        iconSize = 18.dp,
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

                // ============ 3. 解码与渲染设置（非 MPV 内核自动置灰 MPV 专属参数；长按倍速统一归入「手势控制」页） ============
                item(key = "player_section") {
                    val mpvEnabled = activeCore.supportsMpvRendering
                    Column {
                        LiquidGlassSectionHeader(title = stringResource(R.string.settings_sec_mpv))
                        LiquidGlassSurface(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                            shape = RoundedCornerShape(24.dp),
                            backdrop = null,
                            elevated = false,
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (!mpvEnabled) {
                                    Text(
                                        text = stringResource(
                                            R.string.core_mpv_only_unsupported,
                                            stringResource(playerCoreShortLabelRes(activeCore)),
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = cs.error,
                                    )
                                }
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
                                    enabled = mpvEnabled,
                                    onSelect = { mode ->
                                        if (mpvEnabled && mode != playerSettings.hwdec) {
                                            val optLabel = hwdecOptions.firstOrNull { it.first == mode }?.second ?: mode
                                            val (prosRes, consRes) = hwdecProsConsRes(mode)
                                            pendingConfirm = PendingSettingConfirm(
                                                titleRes = R.string.settings_hwdec,
                                                optionLabel = optLabel,
                                                prosRes = prosRes,
                                                consRes = consRes,
                                                onConfirm = { prefs.updatePlayerSettings { it.copy(hwdec = mode) } },
                                            )
                                        }
                                    },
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
                                    enabled = mpvEnabled,
                                    onSelect = { vo ->
                                        if (mpvEnabled && vo != playerSettings.renderer) {
                                            val optLabel = voOptions.firstOrNull { it.first == vo }?.second ?: vo
                                            val (prosRes, consRes) = voProsConsRes(vo)
                                            pendingConfirm = PendingSettingConfirm(
                                                titleRes = R.string.settings_renderer,
                                                optionLabel = optLabel,
                                                prosRes = prosRes,
                                                consRes = consRes,
                                                onConfirm = { prefs.updatePlayerSettings { it.copy(renderer = vo) } },
                                            )
                                        }
                                    },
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
                                    enabled = mpvEnabled,
                                    onSelect = { p ->
                                        if (mpvEnabled && p != playerSettings.profile) {
                                            val optLabel = profileOptions.firstOrNull { it.first == p }?.second ?: p
                                            val (prosRes, consRes) = profileProsConsRes(p)
                                            pendingConfirm = PendingSettingConfirm(
                                                titleRes = R.string.settings_profile,
                                                optionLabel = optLabel,
                                                prosRes = prosRes,
                                                consRes = consRes,
                                                onConfirm = { prefs.updatePlayerSettings { it.copy(profile = p) } },
                                            )
                                        }
                                    },
                                )

                                val qualityOptions = listOf("4K", "1080P", "720P", "480P").map { it to it }
                                LiquidGlassDropdownRow(
                                    title = stringResource(R.string.settings_default_quality),
                                    selectedLabel = playerSettings.defaultQuality,
                                    options = qualityOptions,
                                    onSelect = { q -> prefs.updatePlayerSettings { it.copy(defaultQuality = q) } },
                                )

                                SettingSwitchRow(
                                    title = stringResource(R.string.settings_framedrop),
                                    subtitle = stringResource(R.string.settings_framedrop_desc),
                                    checked = playerSettings.framedrop,
                                    enabled = mpvEnabled,
                                    onCheckedChange = { v -> prefs.updatePlayerSettings { it.copy(framedrop = v) } },
                                )
                                SettingSwitchRow(
                                    title = stringResource(R.string.settings_deband),
                                    subtitle = stringResource(R.string.settings_deband_desc),
                                    checked = playerSettings.deband,
                                    enabled = activeCore.supportsDeband,
                                    onCheckedChange = { v -> prefs.updatePlayerSettings { it.copy(deband = v) } },
                                )
                            }
                        }
                    }
                }

                // ============ 3.5 播放器手势控制独立入口卡片 ============
                item(key = "gesture_settings_card") {
                    Column {
                        LiquidGlassSectionHeader(title = stringResource(R.string.gesture_settings_title))
                        val gestureCardShape = RoundedCornerShape(24.dp)
                        LiquidGlassSurface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .jellyClickable(isGlassExpand = false, clipShape = gestureCardShape) {
                                    onOpenGestureSettings()
                                },
                            shape = gestureCardShape,
                            backdrop = null,
                            elevated = false,
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 18.dp, vertical = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(
                                        imageVector = GlassIcons.Tune,
                                        contentDescription = null,
                                        tint = cs.primary,
                                        modifier = Modifier.size(22.dp),
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = stringResource(R.string.gesture_card_title),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = cs.onSurface,
                                        )
                                        Text(
                                            text = stringResource(R.string.gesture_card_desc),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = cs.onSurfaceVariant,
                                        )
                                    }
                                }
                                Icon(
                                    imageVector = GlassIcons.ChevronRight,
                                    contentDescription = null,
                                    tint = cs.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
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
                            shape = RoundedCornerShape(24.dp),
                            backdrop = null,
                            elevated = false,
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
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

                                // 自定义自动清除缓存时长（预设时间 + 手动输入）
                                val autoClearOptions = listOf(
                                    0 to stringResource(R.string.auto_clear_off),
                                    1 to stringResource(R.string.auto_clear_hours_fmt, 1),
                                    6 to stringResource(R.string.auto_clear_hours_fmt, 6),
                                    24 to stringResource(R.string.auto_clear_days_fmt, 1),
                                    72 to stringResource(R.string.auto_clear_days_fmt, 3),
                                    168 to stringResource(R.string.auto_clear_days_fmt, 7),
                                    720 to stringResource(R.string.auto_clear_days_fmt, 30),
                                    -1 to stringResource(R.string.auto_clear_custom_option),
                                )
                                val currentAutoClearLabel = when (val h = storageSettings.autoClearCacheHours) {
                                    0 -> stringResource(R.string.auto_clear_off)
                                    24 -> stringResource(R.string.auto_clear_days_fmt, 1)
                                    72 -> stringResource(R.string.auto_clear_days_fmt, 3)
                                    168 -> stringResource(R.string.auto_clear_days_fmt, 7)
                                    720 -> stringResource(R.string.auto_clear_days_fmt, 30)
                                    else -> stringResource(R.string.auto_clear_hours_fmt, h)
                                }
                                LiquidGlassDropdownRow(
                                    title = stringResource(R.string.settings_auto_clear_cache),
                                    subtitle = stringResource(R.string.settings_auto_clear_cache_desc),
                                    selectedLabel = currentAutoClearLabel,
                                    options = autoClearOptions,
                                    onSelect = { hours ->
                                        if (hours == -1) {
                                            autoCacheInput = storageSettings.autoClearCacheHours
                                                .takeIf { it > 0 }?.toString().orEmpty()
                                            showAutoCacheDialog = true
                                        } else {
                                            prefs.updateStorageSettings {
                                                it.copy(
                                                    autoClearCacheHours = hours,
                                                    lastCacheClearedAtMs = System.currentTimeMillis(),
                                                )
                                            }
                                        }
                                    },
                                )

                                val dirLabel = storageSettings.downloadDirLabel
                                    .ifBlank { stringResource(R.string.download_default_dir) }
                                val dlSupported = activeSite.supportsDownload
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .graphicsLayer { alpha = if (dlSupported) 1f else 0.48f }
                                        .jellyClickable(
                                            enabled = dlSupported,
                                            isGlassExpand = false,
                                            clipShape = RoundedCornerShape(16.dp),
                                        ) {
                                            downloadDirPicker.launch(null)
                                        }
                                        .padding(vertical = 10.dp, horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${stringResource(R.string.settings_download_dir)} (${activeSite.displayName})",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                            color = cs.onSurface,
                                        )
                                        Text(
                                            text = if (dlSupported) dirLabel else stringResource(R.string.site_feature_unsupported),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (dlSupported) cs.primary else cs.error,
                                        )
                                    }
                                    Icon(
                                        imageVector = GlassIcons.Folder,
                                        contentDescription = null,
                                        tint = cs.primary,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }

                                // 自定义下载路径下方：下载管理快捷入口
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .jellyClickable(
                                            isGlassExpand = false,
                                            clipShape = RoundedCornerShape(16.dp),
                                        ) {
                                            onOpenDownloads()
                                        }
                                        .padding(vertical = 10.dp, horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = stringResource(R.string.settings_download_manager),
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                            color = cs.onSurface,
                                        )
                                        Text(
                                            text = stringResource(R.string.settings_download_manager_desc, downloads.size),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = cs.onSurfaceVariant,
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = GlassIcons.Download,
                                            contentDescription = null,
                                            tint = cs.primary,
                                            modifier = Modifier.size(20.dp),
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Icon(
                                            imageVector = GlassIcons.ChevronRight,
                                            contentDescription = null,
                                            tint = cs.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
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
                                    elevated = false,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .defaultMinSize(minHeight = 46.dp)
                                            .padding(vertical = 12.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = stringResource(R.string.settings_clear_cache, cacheMbText),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = cs.primary,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // ============ 4.5 代理与内核设置入口卡片（位于切换站点正上方） ============
                item(key = "proxy_section") {
                    Column {
                        LiquidGlassSectionHeader(title = stringResource(R.string.settings_sec_proxy))
                        val proxyCardShape = RoundedCornerShape(24.dp)
                        val modeLabel = proxyModeLabel(context, proxySettings.modeEnum)
                        val proxySub = if (proxySettings.isProxyActive) {
                            val summary = app.proxyManager.activeProxySummary().ifBlank { modeLabel }
                            val lat = proxyTestResult?.takeIf { it.success && it.latencyMs > 0L }?.let { " · ${it.latencyMs}ms" }.orEmpty()
                            "$summary$lat"
                        } else {
                            stringResource(R.string.settings_proxy_card_desc)
                        }
                        LiquidGlassSurface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .jellyClickable(isGlassExpand = false, clipShape = proxyCardShape) {
                                    onOpenProxySettings()
                                },
                            shape = proxyCardShape,
                            backdrop = null,
                            elevated = false,
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 18.dp, vertical = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(
                                        imageVector = GlassIcons.Globe,
                                        contentDescription = null,
                                        tint = cs.primary,
                                        modifier = Modifier.size(23.dp),
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = stringResource(R.string.settings_proxy_card_title),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = cs.onSurface,
                                        )
                                        Text(
                                            text = proxySub,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (proxySettings.isProxyActive) cs.primary else cs.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                Icon(
                                    imageVector = GlassIcons.ChevronRight,
                                    contentDescription = null,
                                    tint = cs.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }

                // ============ 5. 网络与镜像节点 ============
                item(key = "network_section") {
                    Column {
                        LiquidGlassSectionHeader(title = stringResource(R.string.settings_sec_network))
                        LiquidGlassSurface(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                            shape = RoundedCornerShape(24.dp),
                            backdrop = null,
                            elevated = false,
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                // 5 大站点一键切换（各站点登录/超分/下载目录/片库完全独立同步）
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    SiteSource.entries.forEach { site ->
                                        LiquidGlassChip(
                                            text = site.displayName,
                                            selected = activeSite == site,
                                            backdrop = null,
                                            leadingIcon = GlassIcons.Globe,
                                            onClick = { onSwitchSite(site) },
                                        )
                                    }
                                }

                                val mirrorOptions = HanimeMirrors.HANIME1_URLS.map { url ->
                                    url to url.removePrefix("https://").removeSuffix("/")
                                }
                                LiquidGlassDropdownRow(
                                    title = stringResource(R.string.settings_mirror_domain),
                                    subtitle = if (activeSite != SiteSource.HANIME1) activeSite.displayHost else null,
                                    selectedLabel = if (activeSite == SiteSource.HANIME1) {
                                        mirrorOptions.firstOrNull { it.first == networkSettings.baseUrl }?.second
                                            ?: activeSite.displayHost
                                    } else {
                                        activeSite.displayHost
                                    },
                                    options = mirrorOptions,
                                    enabled = activeSite == SiteSource.HANIME1,
                                    onSelect = { url ->
                                        if (url != networkSettings.baseUrl) {
                                            app.pageCache.clearAll()
                                            prefs.updateNetworkSettings { it.copy(baseUrl = url) }
                                        }
                                    },
                                )

                                // 备用公益/加速媒体 CDN（仅支持 Hanime1；不支持站点自动置灰并取消应用）
                                val backupCdnSupported = activeSite.supportsBackupCdn
                                SettingSwitchRow(
                                    title = stringResource(R.string.settings_backup_cdn),
                                    subtitle = if (backupCdnSupported) {
                                        stringResource(R.string.settings_backup_cdn_supported_desc)
                                    } else {
                                        stringResource(R.string.settings_backup_cdn_unsupported_desc)
                                    },
                                    checked = backupCdnSupported && networkSettings.useBackupCdn,
                                    enabled = backupCdnSupported,
                                    subtitleError = !backupCdnSupported,
                                    onCheckedChange = { v ->
                                        // 立即同步落盘并刷新网络客户端，确保选项切换实时生效、绝不因关闭重启提醒而回退
                                        prefs.updateNetworkSettings { it.copy(useBackupCdn = v) }
                                        app.network.invalidateNetworkClients()
                                        app.pageCache.clearAll()
                                        pendingNetworkNotice = PendingNetworkNotice(
                                            title = context.getString(R.string.settings_backup_cdn),
                                            body = context.getString(R.string.network_apply_backup_cdn_notice),
                                            needsRestart = true,
                                            onApply = {},
                                        )
                                    },
                                )

                                // 中国大陆直连加速（仅支持 Hanime1 / JavChu；不支持站点自动置灰并取消应用）
                                val directHostSupported = activeSite.supportsDirectHost
                                val directModes = listOf(
                                    DirectConnectMode.AUTO.id to stringResource(R.string.direct_mode_auto),
                                    DirectConnectMode.FORCE_HOSTS.id to stringResource(R.string.direct_mode_force_hosts),
                                    DirectConnectMode.DOH_ONLY.id to stringResource(R.string.direct_mode_doh_only),
                                    DirectConnectMode.SYSTEM.id to stringResource(R.string.direct_mode_system),
                                )
                                LiquidGlassDropdownRow(
                                    title = stringResource(R.string.settings_direct_connect),
                                    subtitle = if (directHostSupported) {
                                        stringResource(
                                            R.string.settings_direct_connect_supported_desc,
                                            networkSettings.preferredCfIp.ifBlank { stringResource(R.string.direct_ip_auto) },
                                        )
                                    } else {
                                        stringResource(R.string.settings_direct_connect_unsupported_desc)
                                    },
                                    selectedLabel = if (directHostSupported) {
                                        directModes.firstOrNull { it.first == networkSettings.directConnectMode }?.second
                                            ?: directModes.first().second
                                    } else {
                                        stringResource(R.string.direct_mode_system)
                                    },
                                    options = directModes,
                                    enabled = directHostSupported,
                                    onSelect = { modeId ->
                                        if (modeId == networkSettings.directConnectMode) return@LiquidGlassDropdownRow
                                        // 选中即刻同步写入磁盘并重置 DNS / OkHttp 客户端，不再等待弹窗确认才切换选项
                                        prefs.updateNetworkSettings { it.copy(directConnectMode = modeId) }
                                        app.network.invalidateNetworkClients()
                                        app.pageCache.clearAll()
                                        pendingNetworkNotice = PendingNetworkNotice(
                                            title = context.getString(R.string.settings_direct_connect),
                                            body = context.getString(R.string.network_apply_direct_host_notice),
                                            needsRestart = true,
                                            onApply = {},
                                        )
                                    },
                                )

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .graphicsLayer { alpha = if (directHostSupported) 1f else 0.45f },
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    LiquidGlassCapsule(
                                        modifier = Modifier.weight(1f),
                                        onClick = if (directHostSupported) {
                                            {
                                                if (!probingDirectIp) {
                                                    probingDirectIp = true
                                                    scope.launch {
                                                        val best = app.network.directDns.findFastestDirectIp()
                                                        probingDirectIp = false
                                                        if (best != null) {
                                                            pendingNetworkNotice = PendingNetworkNotice(
                                                                title = context.getString(R.string.settings_direct_connect),
                                                                body = context.getString(
                                                                    R.string.network_apply_direct_probe_notice,
                                                                    best.ip,
                                                                    best.latencyMs,
                                                                ),
                                                                needsRestart = true,
                                                                onApply = {
                                                                    prefs.updateNetworkSettings {
                                                                        it.copy(
                                                                            preferredCfIp = best.ip,
                                                                            directConnectMode = DirectConnectMode.FORCE_HOSTS.id,
                                                                        )
                                                                    }
                                                                    app.network.invalidateNetworkClients()
                                                                    app.pageCache.clearAll()
                                                                },
                                                            )
                                                        } else {
                                                            Toast.makeText(
                                                                context,
                                                                context.getString(R.string.toast_direct_probe_fail),
                                                                Toast.LENGTH_LONG,
                                                            ).show()
                                                        }
                                                    }
                                                }
                                            }
                                        } else null,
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
                                            if (probingDirectIp) {
                                                CircularProgressIndicator(
                                                    color = cs.primary,
                                                    strokeWidth = 2.dp,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                            } else {
                                                Icon(
                                                    imageVector = GlassIcons.Sparkles,
                                                    contentDescription = null,
                                                    tint = cs.primary,
                                                    modifier = Modifier.size(17.dp),
                                                )
                                            }
                                            Spacer(Modifier.width(7.dp))
                                            Text(
                                                text = stringResource(
                                                    if (probingDirectIp) R.string.settings_direct_probing else R.string.settings_direct_probe_btn,
                                                ),
                                                style = MaterialTheme.typography.labelLarge,
                                                color = cs.primary,
                                                maxLines = 1,
                                            )
                                        }
                                    }

                                    LiquidGlassCapsule(
                                        onClick = if (directHostSupported) {
                                            {
                                                directHostInput = networkSettings.preferredCfIp
                                                showDirectHostDialog = true
                                            }
                                        } else null,
                                        backdrop = null,
                                        elevated = false,
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .defaultMinSize(minHeight = 46.dp)
                                                .padding(horizontal = 16.dp, vertical = 11.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = stringResource(R.string.settings_direct_custom_btn),
                                                style = MaterialTheme.typography.labelLarge,
                                                color = cs.onSurface,
                                            )
                                        }
                                    }
                                }

                                LiquidGlassCapsule(
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = {
                                        context.startActivity(
                                            Intent(context, CloudflareActivity::class.java)
                                                .putExtra(CloudflareActivity.EXTRA_URL, networkSettings.baseUrl)
                                                .putExtra(CloudflareActivity.EXTRA_SITE_ID, activeSite.id),
                                        )
                                    },
                                    backdrop = null,
                                    elevated = false,
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .defaultMinSize(minHeight = 46.dp)
                                            .padding(vertical = 12.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            imageVector = GlassIcons.Shield,
                                            contentDescription = null,
                                            tint = cs.primary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = stringResource(R.string.settings_open_cf),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = cs.primary,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // ============ 5.5 在线更新（两个独立卡片：通道与版本检测 + 点击下载更新，位于关于卡片正上方） ============
                item(key = "online_update_section") {
                    val activeChannel = updateSettings.channelEnum
                    val info = updateState.latestInfo

                    fun triggerCheckAndMaybeDownload(autoDownload: Boolean) {
                        if (updateState.isChecking || updateState.isDownloading) return
                        scope.launch {
                            app.updateManager.checkForUpdate(activeChannel)
                                .onSuccess { res ->
                                    if (autoDownload) {
                                        app.updateManager.startDownloadAndInstall(
                                            info = res,
                                            onNeedPermission = {
                                                Toast.makeText(
                                                    context,
                                                    context.getString(R.string.update_need_install_perm_toast),
                                                    Toast.LENGTH_LONG,
                                                ).show()
                                            },
                                            onError = { err ->
                                                Toast.makeText(
                                                    context,
                                                    context.getString(R.string.update_download_failed_toast, err),
                                                    Toast.LENGTH_LONG,
                                                ).show()
                                            },
                                        )
                                    } else {
                                        Toast.makeText(
                                            context,
                                            if (res.hasUpdate) {
                                                context.getString(R.string.update_found_toast, res.versionLabel)
                                            } else {
                                                context.getString(R.string.update_up_to_date_toast, res.versionLabel)
                                            },
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                    }
                                }
                                .onFailure { err ->
                                    val msg = if (err.message == "NO_STABLE_RELEASE") {
                                        context.getString(R.string.update_no_stable_release)
                                    } else {
                                        err.message ?: context.getString(R.string.error_network_default)
                                    }
                                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                }
                        }
                    }

                    Column {
                        LiquidGlassSectionHeader(title = stringResource(R.string.settings_sec_update))
                        Spacer(Modifier.height(6.dp))

                        // 卡片一：选择更新通道（CI 测试版 / 稳定版）并在线检测最新版本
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
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = stringResource(R.string.update_channel_card_title),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = cs.onSurface,
                                        )
                                        Text(
                                            text = stringResource(
                                                R.string.update_current_version_fmt,
                                                BuildConfig.VERSION_NAME,
                                                BuildConfig.GIT_SHA,
                                            ),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = cs.onSurfaceVariant,
                                        )
                                    }
                                    LiquidGlassIconButton(
                                        icon = GlassIcons.Shield,
                                        contentDescription = stringResource(R.string.update_token_btn),
                                        backdrop = null,
                                        size = 38.dp,
                                        iconSize = 18.dp,
                                        highlighted = updateSettings.githubToken.isNotBlank(),
                                        onClick = {
                                            updateTokenInput = updateSettings.githubToken
                                            showUpdateTokenDialog = true
                                        },
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    LiquidGlassChip(
                                        text = stringResource(R.string.update_channel_stable),
                                        selected = activeChannel == UpdateChannel.STABLE,
                                        backdrop = null,
                                        compact = true,
                                        modifier = Modifier.weight(1f),
                                        onClick = {
                                            if (activeChannel != UpdateChannel.STABLE) {
                                                prefs.updateUpdateSettings { it.copy(channel = UpdateChannel.STABLE.id) }
                                                app.updateManager.clearResult()
                                            }
                                        },
                                    )
                                    LiquidGlassChip(
                                        text = stringResource(R.string.update_channel_ci),
                                        selected = activeChannel == UpdateChannel.CI_BETA,
                                        backdrop = null,
                                        compact = true,
                                        modifier = Modifier.weight(1f),
                                        onClick = {
                                            if (activeChannel != UpdateChannel.CI_BETA) {
                                                prefs.updateUpdateSettings { it.copy(channel = UpdateChannel.CI_BETA.id) }
                                                app.updateManager.clearResult()
                                            }
                                        },
                                    )
                                }

                                Text(
                                    text = stringResource(
                                        if (activeChannel == UpdateChannel.CI_BETA) {
                                            R.string.update_channel_ci_desc
                                        } else {
                                            R.string.update_channel_stable_desc
                                        },
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurfaceVariant,
                                )

                                SettingSwitchRow(
                                    title = stringResource(R.string.update_auto_check_title),
                                    subtitle = stringResource(R.string.update_auto_check_desc),
                                    checked = updateSettings.autoCheckUpdate,
                                    onCheckedChange = { enabled ->
                                        prefs.updateUpdateSettings { it.copy(autoCheckUpdate = enabled) }
                                    },
                                )

                                // 检测结果摘要
                                if (info != null) {
                                    val badgeShape = RoundedCornerShape(14.dp)
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(badgeShape)
                                            .background(cs.primary.copy(alpha = 0.09f))
                                            .padding(horizontal = 12.dp, vertical = 9.dp),
                                        verticalArrangement = Arrangement.spacedBy(3.dp),
                                    ) {
                                        Text(
                                            text = if (info.hasUpdate) {
                                                stringResource(R.string.update_status_new_fmt, info.versionLabel)
                                            } else {
                                                stringResource(R.string.update_status_latest_fmt, info.versionLabel)
                                            },
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            color = cs.primary,
                                        )
                                        val metaLine = listOf(
                                            info.publishedAt,
                                            if (info.sizeBytes > 0L) VideoDownloader.formatBytes(info.sizeBytes) else "",
                                            info.assetName,
                                        ).filter { it.isNotBlank() }.joinToString(" · ")
                                        if (metaLine.isNotBlank()) {
                                            Text(
                                                text = metaLine,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = cs.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        if (info.notes.isNotBlank()) {
                                            Text(
                                                text = info.notes,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = cs.onSurface,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                } else if (!updateState.errorMessage.isNullOrBlank()) {
                                    Text(
                                        text = if (updateState.errorMessage == "NO_STABLE_RELEASE") {
                                            stringResource(R.string.update_no_stable_release)
                                        } else if (updateState.needsAuthHint) {
                                            stringResource(R.string.update_auth_required_hint, updateState.errorMessage.orEmpty())
                                        } else {
                                            updateState.errorMessage.orEmpty()
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = cs.error,
                                    )
                                }

                                LiquidGlassCapsule(
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = { triggerCheckAndMaybeDownload(autoDownload = false) },
                                    backdrop = null,
                                    elevated = false,
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .defaultMinSize(minHeight = 44.dp)
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        if (updateState.isChecking) {
                                            CircularProgressIndicator(
                                                color = cs.primary,
                                                strokeWidth = 2.dp,
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Spacer(Modifier.width(8.dp))
                                        } else {
                                            Icon(
                                                imageVector = GlassIcons.Refresh,
                                                contentDescription = null,
                                                tint = cs.primary,
                                                modifier = Modifier.size(17.dp),
                                            )
                                            Spacer(Modifier.width(7.dp))
                                        }
                                        Text(
                                            text = stringResource(
                                                if (updateState.isChecking) R.string.update_checking_btn else R.string.update_check_btn,
                                            ),
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            color = cs.primary,
                                        )
                                    }
                                }
                            }
                        }

                        // 卡片二：仅在检测到可用更新（或正在下载/待安装）时，从检测更新卡片底部向下液态分裂弹出
                        val showDownloadUpdateCard = info?.hasUpdate == true ||
                            updateState.isDownloading ||
                            updateState.readyApkPath != null
                        androidx.compose.animation.AnimatedVisibility(
                            visible = showDownloadUpdateCard,
                            enter = expandVertically(
                                animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f),
                                expandFrom = Alignment.Top,
                            ) + fadeIn(tween(180)) + scaleIn(
                                initialScale = 0.94f,
                                transformOrigin = TransformOrigin(0.5f, 0f),
                                animationSpec = LiquidSprings.SoftJelly,
                            ),
                            exit = shrinkVertically(
                                animationSpec = spring(dampingRatio = 0.90f, stiffness = 460f),
                                shrinkTowards = Alignment.Top,
                            ) + fadeOut(tween(130)) + scaleOut(
                                targetScale = 0.94f,
                                transformOrigin = TransformOrigin(0.5f, 0f),
                            ),
                        ) {
                        Column {
                            Spacer(Modifier.height(10.dp))
                        val dlCardShape = RoundedCornerShape(24.dp)
                        LiquidGlassSurface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .jellyClickable(isGlassExpand = false, clipShape = dlCardShape) {
                                    when {
                                        updateState.isDownloading -> Unit
                                        updateState.readyApkPath != null -> {
                                            app.updateManager.installReadyApk {
                                                Toast.makeText(
                                                    context,
                                                    context.getString(R.string.update_need_install_perm_toast),
                                                    Toast.LENGTH_LONG,
                                                ).show()
                                            }
                                        }
                                        info != null -> {
                                            app.updateManager.startDownloadAndInstall(
                                                info = info,
                                                onNeedPermission = {
                                                    Toast.makeText(
                                                        context,
                                                        context.getString(R.string.update_need_install_perm_toast),
                                                        Toast.LENGTH_LONG,
                                                    ).show()
                                                },
                                                onError = { err ->
                                                    Toast.makeText(
                                                        context,
                                                        context.getString(R.string.update_download_failed_toast, err),
                                                        Toast.LENGTH_LONG,
                                                    ).show()
                                                },
                                            )
                                        }
                                        else -> triggerCheckAndMaybeDownload(autoDownload = true)
                                    }
                                },
                            shape = dlCardShape,
                            backdrop = null,
                            elevated = false,
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 18.dp, vertical = 15.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Icon(
                                            imageVector = GlassIcons.Download,
                                            contentDescription = null,
                                            tint = cs.primary,
                                            modifier = Modifier.size(23.dp),
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Column {
                                            Text(
                                                text = when {
                                                    updateState.isDownloading -> stringResource(
                                                        R.string.update_downloading_title,
                                                        updateState.downloadProgress,
                                                    )
                                                    updateState.readyApkPath != null -> stringResource(R.string.update_tap_install_title)
                                                    else -> stringResource(R.string.update_download_card_title)
                                                },
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = cs.onSurface,
                                            )
                                            val dlSub = when {
                                                updateState.isDownloading -> {
                                                    val dl = VideoDownloader.formatBytes(updateState.downloadedBytes)
                                                    val tot = if (updateState.totalBytes > 0L) VideoDownloader.formatBytes(updateState.totalBytes) else "--"
                                                    val spd = VideoDownloader.formatSpeed(updateState.speedBytesPerSec)
                                                    "$dl / $tot · $spd"
                                                }
                                                updateState.readyApkPath != null -> stringResource(R.string.update_ready_install_desc)
                                                info != null -> stringResource(
                                                    R.string.update_download_target_fmt,
                                                    info.versionLabel,
                                                )
                                                else -> stringResource(
                                                    if (activeChannel == UpdateChannel.CI_BETA) {
                                                        R.string.update_download_card_ci_hint
                                                    } else {
                                                        R.string.update_download_card_stable_hint
                                                    },
                                                )
                                            }
                                            Text(
                                                text = dlSub,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (info?.hasUpdate == true || updateState.readyApkPath != null) cs.primary else cs.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                    if (updateState.isDownloading) {
                                        LiquidGlassIconButton(
                                            icon = GlassIcons.Close,
                                            contentDescription = stringResource(R.string.action_cancel),
                                            backdrop = null,
                                            size = 36.dp,
                                            iconSize = 17.dp,
                                            onClick = { app.updateManager.cancelDownload() },
                                        )
                                    } else {
                                        Icon(
                                            imageVector = GlassIcons.ChevronRight,
                                            contentDescription = null,
                                            tint = cs.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                }

                                if (updateState.isDownloading) {
                                    LinearProgressIndicator(
                                        progress = { updateState.downloadProgress / 100f },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(4.dp)
                                            .clip(CircleShape),
                                    )
                                }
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
                        val aboutCardShape = RoundedCornerShape(24.dp)
                        LiquidGlassSurface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .jellyClickable(isGlassExpand = false, clipShape = aboutCardShape) { showAboutDialog = true },
                            shape = aboutCardShape,
                            backdrop = null,
                            elevated = false,
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 18.dp, vertical = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = GlassIcons.Info,
                                        contentDescription = null,
                                        tint = cs.primary,
                                        modifier = Modifier.size(23.dp),
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = stringResource(R.string.settings_about_entry),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold,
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
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        // 分离式无色真液态玻璃顶栏：独立标题胶囊 + 独立版本/关于胶囊
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            LiquidGlassCapsule(
                backdrop = null,
                elevated = true,
                refractionHeight = 15.dp,
                refractionAmount = 24.dp,
                blurRadius = 8.dp,
            ) {
                Row(
                    modifier = Modifier
                        .height(48.dp)
                        .padding(horizontal = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = GlassIcons.Settings,
                        contentDescription = null,
                        tint = cs.primary,
                        modifier = Modifier.size(21.dp),
                    )
                    Spacer(Modifier.width(9.dp))
                    Text(
                        text = stringResource(R.string.settings_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = cs.onSurface,
                    )
                }
            }

            LiquidGlassCapsule(
                backdrop = null,
                elevated = true,
                refractionHeight = 14.dp,
                refractionAmount = 22.dp,
                blurRadius = 7.dp,
                onClick = { showAboutDialog = true },
            ) {
                Row(
                    modifier = Modifier
                        .height(48.dp)
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = GlassIcons.Info,
                        contentDescription = null,
                        tint = cs.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "v${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.labelLarge,
                        color = cs.onSurface,
                    )
                }
            }
        }
    }

    // 可选 GitHub Token 配置弹窗（用于私有仓库或拉取 CI Actions 产物时鉴权）
    if (showUpdateTokenDialog) {
        LiquidGlassDialog(
            onDismissRequest = { showUpdateTokenDialog = false },
            title = {
                Text(
                    text = stringResource(R.string.update_token_dialog_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = cs.onSurface,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.update_token_dialog_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = updateTokenInput,
                        onValueChange = { updateTokenInput = it },
                        placeholder = { Text("ghp_... / github_pat_...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            dismissButton = {
                LiquidGlassDialogButton(
                    text = stringResource(R.string.action_clear),
                    onClick = {
                        updateTokenInput = ""
                        prefs.updateUpdateSettings { it.copy(githubToken = "") }
                        showUpdateTokenDialog = false
                    },
                )
            },
            confirmButton = {
                LiquidGlassDialogButton(
                    text = stringResource(R.string.action_save),
                    primary = true,
                    onClick = {
                        prefs.updateUpdateSettings { it.copy(githubToken = updateTokenInput.trim()) }
                        showUpdateTokenDialog = false
                        Toast.makeText(
                            context,
                            context.getString(R.string.update_token_saved_toast),
                            Toast.LENGTH_SHORT,
                        ).show()
                    },
                )
            },
        )
    }

    // 直连 CDN / Host 与备用 CDN 应用提醒弹窗（注明支持站点、是否需要重启，并提供一键重启按钮）
    pendingNetworkNotice?.let { notice ->
        LiquidGlassDialog(
            onDismissRequest = { pendingNetworkNotice = null },
            title = {
                Text(
                    text = notice.title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = cs.onSurface,
                )
            },
            text = {
                Text(
                    text = notice.body,
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                )
            },
            dismissButton = {
                LiquidGlassDialogButton(
                    text = stringResource(if (notice.needsRestart) R.string.action_apply_later_restart else R.string.action_cancel),
                    onClick = {
                        if (notice.needsRestart) {
                            notice.onApply()
                        }
                        pendingNetworkNotice = null
                    },
                )
            },
            confirmButton = {
                LiquidGlassDialogButton(
                    text = stringResource(if (notice.needsRestart) R.string.action_apply_and_restart else R.string.action_confirm),
                    primary = true,
                    onClick = {
                        notice.onApply()
                        pendingNetworkNotice = null
                        if (notice.needsRestart) {
                            restartHaniFlowApp(context)
                        }
                    },
                )
            },
        )
    }

    // 重要设置切换前：液态玻璃优缺点确认弹窗
    pendingConfirm?.let { item ->
        LiquidGlassDialog(
            onDismissRequest = { pendingConfirm = null },
            title = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.confirm_change_title, stringResource(item.titleRes)),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = cs.onSurface,
                    )
                    Text(
                        text = item.optionLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = cs.primary,
                    )
                }
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    LiquidGlassSurface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        backdrop = null,
                        elevated = false,
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.confirm_pros_label),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = cs.primary,
                            )
                            Text(
                                text = stringResource(item.prosRes),
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurface,
                            )
                        }
                    }

                    LiquidGlassSurface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        backdrop = null,
                        elevated = false,
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.confirm_cons_label),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = cs.error,
                            )
                            Text(
                                text = stringResource(item.consRes),
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant,
                            )
                        }
                    }
                }
            },
            dismissButton = {
                LiquidGlassDialogButton(
                    text = stringResource(R.string.action_cancel),
                    onClick = { pendingConfirm = null },
                )
            },
            confirmButton = {
                LiquidGlassDialogButton(
                    text = stringResource(R.string.action_confirm_switch),
                    primary = true,
                    onClick = {
                        item.onConfirm()
                        pendingConfirm = null
                    },
                )
            },
        )
    }

    // 自定义自动清除缓存时长（手动输入小时数）液态玻璃弹窗
    if (showAutoCacheDialog) {
        LiquidGlassDialog(
            onDismissRequest = { showAutoCacheDialog = false },
            title = {
                Text(
                    text = stringResource(R.string.auto_clear_dialog_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = cs.onSurface,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.auto_clear_dialog_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = autoCacheInput,
                        onValueChange = { s -> autoCacheInput = s.filter { it.isDigit() }.take(4) },
                        singleLine = true,
                        placeholder = { Text(stringResource(R.string.auto_clear_dialog_hint)) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            dismissButton = {
                LiquidGlassDialogButton(
                    text = stringResource(R.string.action_cancel),
                    onClick = { showAutoCacheDialog = false },
                )
            },
            confirmButton = {
                LiquidGlassDialogButton(
                    text = stringResource(R.string.action_save),
                    primary = true,
                    onClick = {
                        val parsed = autoCacheInput.toIntOrNull()?.coerceIn(0, 8760) ?: 0
                        prefs.updateStorageSettings {
                            it.copy(
                                autoClearCacheHours = parsed,
                                lastCacheClearedAtMs = System.currentTimeMillis(),
                            )
                        }
                        showAutoCacheDialog = false
                        Toast.makeText(
                            context,
                            if (parsed > 0) {
                                context.getString(R.string.auto_clear_saved_toast, parsed)
                            } else {
                                context.getString(R.string.auto_clear_off)
                            },
                            Toast.LENGTH_SHORT,
                        ).show()
                    },
                )
            },
        )
    }

    // 自定义优选直连 IP / 公益 CDN Host 液态玻璃弹窗
    if (showDirectHostDialog) {
        val quickPresets = listOf(
            "" to stringResource(R.string.direct_ip_auto),
            "104.16.132.229" to "104.16.132.229",
            "162.159.135.42" to "162.159.135.42",
            "visa.cn" to "visa.cn",
            "icook.hk" to "icook.hk",
        )
        LiquidGlassDialog(
            onDismissRequest = { showDirectHostDialog = false },
            title = {
                Text(
                    text = stringResource(R.string.direct_host_dialog_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = cs.onSurface,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.direct_host_dialog_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        quickPresets.forEach { (value, label) ->
                            LiquidGlassChip(
                                text = label,
                                selected = directHostInput.trim() == value,
                                backdrop = null,
                                onClick = { directHostInput = value },
                            )
                        }
                    }
                    OutlinedTextField(
                        value = directHostInput,
                        onValueChange = { directHostInput = it },
                        singleLine = true,
                        placeholder = { Text(stringResource(R.string.direct_host_dialog_hint)) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            dismissButton = {
                LiquidGlassDialogButton(
                    text = stringResource(R.string.action_cancel),
                    onClick = { showDirectHostDialog = false },
                )
            },
            confirmButton = {
                LiquidGlassDialogButton(
                    text = stringResource(R.string.action_save),
                    primary = true,
                    onClick = {
                        val cleaned = directHostInput.trim()
                        showDirectHostDialog = false
                        pendingNetworkNotice = PendingNetworkNotice(
                            title = context.getString(R.string.direct_host_dialog_title),
                            body = context.getString(R.string.network_apply_direct_host_notice),
                            needsRestart = true,
                            onApply = {
                                prefs.updateNetworkSettings {
                                    it.copy(
                                        preferredCfIp = cleaned,
                                        directConnectMode = if (cleaned.isNotBlank()) DirectConnectMode.FORCE_HOSTS.id else it.directConnectMode,
                                    )
                                }
                                app.network.invalidateNetworkClients()
                                app.pageCache.clearAll()
                            },
                        )
                    },
                )
            },
        )
    }

    // Cookie 导入液态玻璃弹窗
    if (showCookieDialog) {
        LiquidGlassDialog(
            onDismissRequest = { showCookieDialog = false },
            title = {
                Text(
                    text = stringResource(R.string.cookie_dialog_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = cs.onSurface,
                )
            },
            text = {
                OutlinedTextField(
                    value = cookieInput,
                    onValueChange = { cookieInput = it },
                    placeholder = { Text(stringResource(R.string.cookie_dialog_hint)) },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            dismissButton = {
                LiquidGlassDialogButton(
                    text = stringResource(R.string.action_cancel),
                    onClick = { showCookieDialog = false },
                )
            },
            confirmButton = {
                LiquidGlassDialogButton(
                    text = stringResource(R.string.action_confirm),
                    primary = true,
                    onClick = {
                        if (cookieInput.isNotBlank()) {
                            prefs.setSiteLoginCookie(activeSite, cookieInput.trim())
                            scope.launch { app.network.fetchHomePage() }
                        }
                        showCookieDialog = false
                    },
                )
            },
        )
    }

    // GLSL 着色器源码预览液态玻璃弹窗
    previewShaderNode?.let { node ->
        val codeText = remember(node.absolutePath) { anime4kManager.readShaderPreview(node.absolutePath) }
        LiquidGlassDialog(
            onDismissRequest = { previewShaderNode = null },
            title = {
                Text(
                    text = node.fileName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = cs.onSurface,
                )
            },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        text = codeText,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                        color = cs.onSurface,
                    )
                }
            },
            confirmButton = {
                LiquidGlassDialogButton(
                    text = stringResource(R.string.action_close),
                    primary = true,
                    onClick = { previewShaderNode = null },
                )
            },
        )
    }

    // 关于 HaniFlow 完整液态玻璃弹窗
    if (showAboutDialog) {
        LiquidGlassDialog(
            onDismissRequest = { showAboutDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        painter = painterResource(R.drawable.ic_launcher_about),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp)),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = cs.onSurface,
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
                    modifier = Modifier
                        .height(380.dp)
                        .verticalScroll(rememberScrollState()),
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
                        elevated = false,
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, PROJECT_GITHUB_URL.toUri()))
                            }
                        },
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = stringResource(R.string.about_repo),
                                style = MaterialTheme.typography.labelMedium,
                                color = cs.onSurface,
                            )
                            Text(
                                text = PROJECT_GITHUB_URL,
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.primary,
                            )
                        }
                    }

                    HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.45f))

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

                    HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.45f))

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

                    HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.45f))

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
                LiquidGlassDialogButton(
                    text = stringResource(R.string.action_close),
                    primary = true,
                    onClick = { showAboutDialog = false },
                )
            },
        )
    }
}

private fun voProsConsRes(vo: String): Pair<Int, Int> = when (vo) {
    "gpu-next" -> R.string.pros_vo_gpu_next to R.string.cons_vo_gpu_next
    else -> R.string.pros_vo_gpu to R.string.cons_vo_gpu
}

private fun hwdecProsConsRes(mode: String): Pair<Int, Int> = when (mode) {
    "mediacodec" -> R.string.pros_hwdec_mc to R.string.cons_hwdec_mc
    "auto-copy" -> R.string.pros_hwdec_auto_copy to R.string.cons_hwdec_auto_copy
    "vulkan-copy" -> R.string.pros_hwdec_vk_copy to R.string.cons_hwdec_vk_copy
    "vulkan" -> R.string.pros_hwdec_vk to R.string.cons_hwdec_vk
    "no" -> R.string.pros_hwdec_sw to R.string.cons_hwdec_sw
    else -> R.string.pros_hwdec_mc_copy to R.string.cons_hwdec_mc_copy
}

private fun profileProsConsRes(profile: String): Pair<Int, Int> = when (profile) {
    "fast" -> R.string.pros_profile_fast to R.string.cons_profile_fast
    "gpu-hq" -> R.string.pros_profile_hq to R.string.cons_profile_hq
    else -> R.string.pros_profile_default to R.string.cons_profile_default
}

private fun anime4kProsConsRes(presetId: String): Pair<Int, Int> = when (presetId) {
    "auto" -> R.string.pros_a4k_auto to R.string.cons_a4k_auto
    "off" -> R.string.pros_a4k_off to R.string.cons_a4k_off
    "ultralite" -> R.string.pros_a4k_lite to R.string.cons_a4k_lite
    "soft_b" -> R.string.pros_a4k_soft_b to R.string.cons_a4k_soft_b
    "lite" -> R.string.pros_a4k_fast to R.string.cons_a4k_fast
    "denoise_c" -> R.string.pros_a4k_denoise_c to R.string.cons_a4k_denoise_c
    "quality" -> R.string.pros_a4k_hq to R.string.cons_a4k_hq
    "detail_ca" -> R.string.pros_a4k_detail_ca to R.string.cons_a4k_detail_ca
    "line_art" -> R.string.pros_a4k_line_art to R.string.cons_a4k_line_art
    else -> R.string.pros_a4k_custom to R.string.cons_a4k_custom
}

/**
 * 账号中心 5 大官方个人数据快捷大气按钮（历史、收藏、点赞、关注、播放列表）。
 */
@Composable
private fun ProfileQuickActionTile(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val cs = MaterialTheme.colorScheme
    val tileShape = RoundedCornerShape(18.dp)
    LiquidGlassSurface(
        modifier = modifier
            .defaultMinSize(minHeight = 68.dp)
            .graphicsLayer { alpha = if (enabled) 1f else 0.42f }
            .jellyClickable(enabled = enabled, isGlassExpand = true, clipShape = tileShape, onClick = onClick),
        shape = tileShape,
        backdrop = null,
        elevated = false,
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = cs.primary,
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                color = cs.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * 自定义莫奈取色面板：关闭系统壁纸莫奈取色后显示，支持 10 组精选莫奈种子色 + 连续色相滑块微调。
 */
@Composable
private fun CustomMonetPalettePanel(
    selectedColorLong: Long,
    onSelectColor: (Long) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val currentHsl = remember(selectedColorLong) { seedColorToHsl(Color(selectedColorLong.toInt())) }
    val rainbowColors = remember {
        listOf(
            Color(0xFFE53935),
            Color(0xFFFB8C00),
            Color(0xFFFDD835),
            Color(0xFF43A047),
            Color(0xFF00ACC1),
            Color(0xFF1E88E5),
            Color(0xFF8E24AA),
            Color(0xFFE53935),
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 4.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.4f))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text(
                    text = stringResource(R.string.settings_custom_monet_title),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = cs.onSurface,
                )
                Text(
                    text = stringResource(R.string.settings_custom_monet_desc),
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurfaceVariant,
                )
            }
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(Color(selectedColorLong.toInt()))
                    .border(1.5.dp, cs.onSurface.copy(alpha = 0.25f), CircleShape),
            )
        }

        // 两行 10 颗莫奈预设种子色球
        val rows = MONET_SEED_PRESETS.chunked(5)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            rows.forEach { rowPresets ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    rowPresets.forEach { preset ->
                        val isSelected = preset.colorLong == selectedColorLong
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .jellyClickable(isGlassExpand = true, clipShape = CircleShape) {
                                    onSelectColor(preset.colorLong)
                                }
                                .clip(CircleShape)
                                .background(Color(preset.colorLong.toInt()))
                                .then(
                                    if (isSelected) {
                                        Modifier.border(2.5.dp, cs.onSurface, CircleShape)
                                    } else {
                                        Modifier.border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                                    },
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = GlassIcons.Check,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        // 连续色相微调滑块
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(CircleShape)
                    .background(Brush.horizontalGradient(rainbowColors)),
            )
            Slider(
                value = currentHsl[0],
                onValueChange = { hue -> onSelectColor(hueToSeedColorLong(hue)) },
                valueRange = 0f..360f,
                colors = SliderDefaults.colors(
                    thumbColor = cs.primary,
                    activeTrackColor = cs.primary,
                ),
            )
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean = true,
    subtitleError: Boolean = false,
    onCheckedChange: (Boolean) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { alpha = if (enabled) 1f else 0.45f }
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = cs.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = if (subtitleError) cs.error else cs.onSurfaceVariant,
            )
        }
        Switch(
            checked = checked && enabled,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
        )
    }
}
