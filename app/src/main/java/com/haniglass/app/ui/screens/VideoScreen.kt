package com.haniglass.app.ui.screens

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Bitmap
import android.media.AudioManager
import android.net.TrafficStats
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.provider.MediaStore
import android.view.PixelCopy
import android.view.SurfaceView
import android.widget.Toast
import androidx.core.net.toUri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import coil.compose.AsyncImage
import com.haniglass.app.R
import com.haniglass.app.data.AppPrefs
import com.haniglass.app.data.DirectConnectMode
import com.haniglass.app.data.FrameSyncMode
import com.haniglass.app.data.HanimeNetwork
import com.haniglass.app.data.PlayerCore
import com.haniglass.app.data.ProxyMode
import com.haniglass.app.data.ResolvedRouteKind
import com.haniglass.app.data.UserPlaylist
import com.haniglass.app.data.VideoArtist
import com.haniglass.app.data.VideoComment
import com.haniglass.app.data.VideoDetail
import com.haniglass.app.data.VideoDownloader
import com.haniglass.app.data.VideoItem
import com.haniglass.app.data.VideoLayoutMode
import com.haniglass.app.data.VideoStream
import com.haniglass.app.data.WatchPlaylistOption
import com.haniglass.app.player.Anime4KPluginManager
import com.haniglass.app.player.PlayerState
import com.haniglass.app.player.PlayerSurfaceView
import com.haniglass.app.player.VideoPlayerEngine
import com.haniglass.app.ui.components.GlassErrorPanel
import com.haniglass.app.ui.components.GlassLoadingBox
import com.haniglass.app.ui.components.GlassVideoCard
import com.haniglass.app.ui.glass.CoverAsyncImage
import com.haniglass.app.ui.glass.CoverBlurOverlay
import com.haniglass.app.ui.glass.CrispUserAvatar
import com.haniglass.app.ui.glass.GlassIcons
import com.haniglass.app.ui.glass.LiquidGlassCapsule
import com.haniglass.app.ui.glass.LiquidGlassChip
import com.haniglass.app.ui.glass.LiquidGlassDialog
import com.haniglass.app.ui.glass.LiquidGlassDialogButton
import com.haniglass.app.ui.glass.LiquidGlassIconButton
import com.haniglass.app.ui.glass.LiquidGlassSectionHeader
import com.haniglass.app.ui.glass.LiquidGlassSurface
import com.haniglass.app.ui.glass.LiquidSprings
import com.haniglass.app.ui.glass.LocalBlurCovers
import com.haniglass.app.ui.glass.LocalIsDarkTheme
import com.haniglass.app.ui.glass.MonetGlassCanvas
import com.haniglass.app.ui.glass.coverBlurEffect
import com.haniglass.app.ui.glass.jellyClickable
import com.haniglass.app.ui.glass.rememberJellyPulseScale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

data class VideoLaunchTarget(
    val videoCode: String,
    val localUri: String? = null,
    val localTitle: String? = null,
)

private val SPEED_OPTIONS = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f, 3.0f)

private enum class PlayerDrawer { NONE, ANIME4K, FRAME_SYNC, LAYOUT, QUALITY, SPEED }
private enum class DragMode { NONE, SEEK, BRIGHTNESS, VOLUME }

fun frameSyncShortLabelRes(mode: FrameSyncMode): Int = when (mode) {
    FrameSyncMode.NATIVE -> R.string.frame_sync_short_native
    FrameSyncMode.DISPLAY_RESAMPLE -> R.string.frame_sync_short_display
    FrameSyncMode.INTERPOLATE_OVERSAMPLE -> R.string.frame_sync_short_oversample
    FrameSyncMode.INTERPOLATE_SMOOTH -> R.string.frame_sync_short_smooth
}

fun frameSyncFullLabelRes(mode: FrameSyncMode): Int = when (mode) {
    FrameSyncMode.NATIVE -> R.string.frame_sync_native
    FrameSyncMode.DISPLAY_RESAMPLE -> R.string.frame_sync_display
    FrameSyncMode.INTERPOLATE_OVERSAMPLE -> R.string.frame_sync_oversample
    FrameSyncMode.INTERPOLATE_SMOOTH -> R.string.frame_sync_smooth
}

fun videoLayoutLabelRes(mode: VideoLayoutMode): Int = when (mode) {
    VideoLayoutMode.FIT -> R.string.layout_mode_fit
    VideoLayoutMode.CROP -> R.string.layout_mode_crop
    VideoLayoutMode.STRETCH -> R.string.layout_mode_stretch
    VideoLayoutMode.RATIO_16_9 -> R.string.layout_mode_16_9
    VideoLayoutMode.RATIO_4_3 -> R.string.layout_mode_4_3
}

fun anime4kPresetLabelRes(presetId: String): Int = when (presetId) {
    "off" -> R.string.a4k_preset_off_name
    "ultralite" -> R.string.a4k_preset_eco_name
    "soft_b" -> R.string.a4k_preset_soft_b_name
    "lite" -> R.string.a4k_preset_lite_name
    "denoise_c" -> R.string.a4k_preset_denoise_c_name
    "quality" -> R.string.a4k_preset_hq_name
    "detail_ca" -> R.string.a4k_preset_detail_ca_name
    "line_art" -> R.string.a4k_preset_line_art_name
    else -> R.string.a4k_preset_custom_name
}

fun preparingLabelRes(core: PlayerCore): Int = when (core) {
    PlayerCore.MPV -> R.string.player_preparing_mpv
    PlayerCore.EXOPLAYER -> R.string.player_preparing_exo
    PlayerCore.SYSTEM -> R.string.player_preparing_sys
}

fun anime4kPresetDescRes(presetId: String): Int = when (presetId) {
    "off" -> R.string.a4k_preset_off_desc
    "ultralite" -> R.string.a4k_preset_eco_desc
    "soft_b" -> R.string.a4k_preset_soft_b_desc
    "lite" -> R.string.a4k_preset_lite_desc
    "denoise_c" -> R.string.a4k_preset_denoise_c_desc
    "quality" -> R.string.a4k_preset_hq_desc
    "detail_ca" -> R.string.a4k_preset_detail_ca_desc
    "line_art" -> R.string.a4k_preset_line_art_desc
    else -> R.string.a4k_preset_custom_desc
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VideoScreen(
    launchTarget: VideoLaunchTarget,
    network: HanimeNetwork,
    prefs: AppPrefs,
    anime4kManager: Anime4KPluginManager,
    downloader: VideoDownloader,
    isInPipMode: Boolean = false,
    onEnterPip: (aspectW: Int, aspectH: Int, isPlaying: Boolean) -> Unit = { _, _, _ -> },
    onPipStateChanged: (aspectW: Int, aspectH: Int, isPlaying: Boolean) -> Unit = { _, _, _ -> },
    onRegisterPipController: (((String) -> Unit)?) -> Unit = {},
    onBack: () -> Unit,
    onOpenVideo: (String) -> Unit,
    onOpenArtist: (VideoArtist, String) -> Unit = { _, _ -> },
    onSearchTag: (String) -> Unit,
    onOpenPluginSettings: () -> Unit,
) {
    val videoCode = launchTarget.videoCode
    val isLocalPlayback = !launchTarget.localUri.isNullOrBlank()
    val context = LocalContext.current
    val activity = context as? Activity
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val scope = rememberCoroutineScope()
    val cs = MaterialTheme.colorScheme

    val pluginState by anime4kManager.state.collectAsState()
    val playerSettings by prefs.playerSettings.collectAsState()
    val storageSettings by prefs.storageSettings.collectAsState()
    val activeSite by prefs.activeSite.collectAsState()
    val favorites by prefs.favorites.collectAsState()
    val currentCountry by network.currentCountry.collectAsState()
    val privacySettings by prefs.privacySettings.collectAsState()
    val gestureSettings by prefs.gestureSettings.collectAsState()
    val globalNetworkSettings by prefs.networkSettings.collectAsState()
    val tempNetworkOverride by prefs.tempNetworkOverride.collectAsState()
    val effectiveNetwork = tempNetworkOverride ?: globalNetworkSettings
    val globalProxySettings by prefs.proxySettings.collectAsState()
    val tempProxyOverride by prefs.tempProxyOverride.collectAsState()
    val effectiveProxy = tempProxyOverride ?: globalProxySettings
    val nodeProbes by network.proxyManager.nodeProbeResults.collectAsState()
    val proxyTestResult by network.proxyManager.lastTestResult.collectAsState()

    var tempPlayerCoreOverride by remember(launchTarget) { mutableStateOf<PlayerCore?>(null) }
    var tempCoreResumePosMs by remember(launchTarget) { mutableLongStateOf(0L) }
    val activeCore = tempPlayerCoreOverride ?: playerSettings.coreEnum
    val canUseAnime4K = activeSite.supportsAnime4K && activeCore.supportsAnime4K

    val engine = remember(launchTarget, activeCore) {
        VideoPlayerEngine.create(activeCore, context, prefs, network, anime4kManager)
    }
    val playerState by engine.state.collectAsState()
    var videoZoomScale by remember(launchTarget) { mutableFloatStateOf(1f) }
    var videoPanX by remember(launchTarget) { mutableFloatStateOf(0f) }
    var videoPanY by remember(launchTarget) { mutableFloatStateOf(0f) }
    var fullscreenForcePortrait by remember(launchTarget) { mutableStateOf<Boolean?>(null) }
    var liveSurfaceView by remember(launchTarget) { mutableStateOf<SurfaceView?>(null) }
    var netSpeedText by remember { mutableStateOf("↑0K · ↓0K") }

    // 实时网络上行·下行网速监测（每秒采样一次，零权限低开销）
    LaunchedEffect(launchTarget) {
        val uid = Process.myUid()
        fun readRx(): Long {
            val total = TrafficStats.getTotalRxBytes()
            return if (total != TrafficStats.UNSUPPORTED.toLong() && total >= 0L) total
            else TrafficStats.getUidRxBytes(uid).coerceAtLeast(0L)
        }
        fun readTx(): Long {
            val total = TrafficStats.getTotalTxBytes()
            return if (total != TrafficStats.UNSUPPORTED.toLong() && total >= 0L) total
            else TrafficStats.getUidTxBytes(uid).coerceAtLeast(0L)
        }
        var lastRx = readRx()
        var lastTx = readTx()
        var lastTs = System.currentTimeMillis()
        while (true) {
            delay(1000L)
            val now = System.currentTimeMillis()
            val curRx = readRx()
            val curTx = readTx()
            val elapsedSec = ((now - lastTs).coerceAtLeast(200L)) / 1000.0
            val downBps = ((curRx - lastRx).coerceAtLeast(0L) / elapsedSec).toLong()
            val upBps = ((curTx - lastTx).coerceAtLeast(0L) / elapsedSec).toLong()
            netSpeedText = "↑${formatNetSpeedCompact(upBps)} · ↓${formatNetSpeedCompact(downBps)}"
            lastRx = curRx
            lastTx = curTx
            lastTs = now
        }
    }

    fun triggerPureVideoScreenshot() {
        val sv = liveSurfaceView
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val fileName = "HaniFlow_$stamp.png"
        val handler = Handler(Looper.getMainLooper())

        fun notifySaved(ok: Boolean) {
            Toast.makeText(
                context,
                if (ok) context.getString(R.string.player_screenshot_saved, fileName)
                else context.getString(R.string.player_screenshot_failed),
                Toast.LENGTH_SHORT,
            ).show()
        }

        fun fallbackMpvCapture() {
            val tempFile = File(context.cacheDir, fileName)
            engine.captureVideoFrameToFile(tempFile.absolutePath) { ok ->
                if (!ok) {
                    notifySaved(false)
                    return@captureVideoFrameToFile
                }
                scope.launch {
                    val saved = withContext(Dispatchers.IO) {
                        runCatching {
                            val bytes = tempFile.readBytes()
                            tempFile.delete()
                            savePngBytesToGallery(context, fileName, bytes)
                        }.getOrDefault(false)
                    }
                    notifySaved(saved)
                }
            }
        }

        if (sv != null && sv.holder.surface?.isValid == true && sv.width > 0 && sv.height > 0) {
            val targetW = playerState.videoWidth.takeIf { it in 160..3840 } ?: sv.width.coerceAtMost(2560)
            val targetH = playerState.videoHeight.takeIf { it in 160..3840 } ?: sv.height.coerceAtMost(2560)
            val bmp = runCatching { Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888) }.getOrNull()
            if (bmp != null) {
                runCatching {
                    PixelCopy.request(
                        sv,
                        bmp,
                        { copyResult ->
                            if (copyResult == PixelCopy.SUCCESS) {
                                scope.launch {
                                    val saved = withContext(Dispatchers.IO) {
                                        runCatching {
                                            saveBitmapToGallery(context, fileName, bmp)
                                        }.getOrDefault(false).also { bmp.recycle() }
                                    }
                                    notifySaved(saved)
                                }
                            } else {
                                bmp.recycle()
                                fallbackMpvCapture()
                            }
                        },
                        handler,
                    )
                }.onFailure {
                    bmp.recycle()
                    fallbackMpvCapture()
                }
                return
            }
        }
        fallbackMpvCapture()
    }

    var lastPlaybackRouteLabel by remember(launchTarget) { mutableStateOf<String?>(null) }

    fun formatRouteLabel(streamUrl: String): String {
        val route = network.resolvePlaybackRoute(streamUrl)
        return when (route.kind) {
            // 代理线路只标注内核/模式（Sing-box / Mihomo / HTTP / SOCKS5），不暴露节点名
            ResolvedRouteKind.HTTP_PROXY -> context.getString(
                when (effectiveProxy.modeEnum) {
                    ProxyMode.MIHOMO -> R.string.route_proxy_mihomo
                    ProxyMode.SINGBOX -> R.string.route_proxy_singbox
                    ProxyMode.HTTP -> R.string.proxy_mode_http
                    ProxyMode.SOCKS5 -> R.string.proxy_mode_socks5
                    ProxyMode.DIRECT -> R.string.route_direct
                },
            )
            ResolvedRouteKind.VPN_TUN -> context.getString(R.string.route_vpn_proxy)
            ResolvedRouteKind.BUILTIN_HOSTS -> context.getString(R.string.route_builtin_hosts, route.detail)
            ResolvedRouteKind.BUILTIN_DOH -> context.getString(R.string.route_builtin_doh)
            ResolvedRouteKind.DIRECT -> context.getString(R.string.route_direct)
        }
    }

    // 当前代理延迟：优先节点测速结果，其次与当前配置匹配的代理测试结果；未知则不展示
    fun proxyLatencySuffix(): String {
        if (!effectiveProxy.isProxyActive) return ""
        val probeMs = effectiveProxy.selectedNode?.id?.let { nodeProbes[it] }
            ?.takeIf { it.available && it.latencyMs > 0 }?.latencyMs
        val testMs = proxyTestResult?.takeIf {
            it.success && it.latencyMs > 0 &&
                it.nodeName == network.proxyManager.currentDisplayNodeName()
        }?.latencyMs
        val ms = probeMs ?: testMs ?: return ""
        return " · ${ms}ms"
    }

    fun prepareOnlineStream(stream: VideoStream, startPositionMs: Long) {
        scope.launch {
            val (playableUrl, headers, routeText) = withContext(Dispatchers.IO) {
                val (url, hdrs) = network.preparePlayableStreamUrl(stream.url)
                Triple(url, hdrs, formatRouteLabel(stream.url))
            }
            lastPlaybackRouteLabel = routeText
            val countryText = if (privacySettings.hideUserId) {
                context.getString(R.string.privacy_country_hidden)
            } else {
                context.getString(R.string.account_country_fmt, currentCountry)
            }
            Toast.makeText(
                context,
                context.getString(R.string.toast_playback_route_fmt, routeText, countryText + proxyLatencySuffix()),
                Toast.LENGTH_LONG,
            ).show()
            engine.prepare(playableUrl, headers, startPositionMs = startPositionMs)
        }
    }

    var detail by remember(launchTarget) { mutableStateOf<VideoDetail?>(null) }
    var isLoading by remember(launchTarget) { mutableStateOf(!isLocalPlayback) }
    var errorMsg by remember(launchTarget) { mutableStateOf<String?>(null) }

    var selectedVersionKey by remember(launchTarget) { mutableStateOf<String?>(null) }
    var selectedStream by remember(launchTarget) { mutableStateOf<VideoStream?>(null) }
    var isFullscreen by remember { mutableStateOf(isLocalPlayback) }
    var showControls by remember { mutableStateOf(true) }
    var isLocked by remember { mutableStateOf(false) }
    var activeDrawer by remember { mutableStateOf(PlayerDrawer.NONE) }
    var showDownloadDialog by remember { mutableStateOf(false) }
    var showPlaylistDialog by remember { mutableStateOf(false) }
    var showTempCdnDialog by remember { mutableStateOf(false) }
    var showTempProxyDialog by remember { mutableStateOf(false) }
    var showTempCoreDialog by remember { mutableStateOf(false) }
    var showShareDialog by remember { mutableStateOf(false) }
    var actionButtonsExpanded by remember(launchTarget) { mutableStateOf(true) }
    var titleExpanded by remember(launchTarget) { mutableStateOf(false) }
    var descExpanded by remember(launchTarget) { mutableStateOf(false) }

    // 官方互动状态（喜欢 / 稍后再看 / 关注作者 / 自定义播放列表）
    var isLiked by remember(launchTarget) { mutableStateOf(false) }
    var likeCount by remember(launchTarget) { mutableIntStateOf(0) }
    var isWatchLater by remember(launchTarget) { mutableStateOf(false) }
    var isSubscribed by remember(launchTarget) { mutableStateOf(false) }
    var playlistOptions by remember(launchTarget) { mutableStateOf<List<WatchPlaylistOption>>(emptyList()) }
    var newPlaylistName by remember { mutableStateOf("") }
    var actionBusy by remember { mutableStateOf(false) }

    LaunchedEffect(detail) {
        detail?.let { d ->
            isLiked = d.isLiked
            likeCount = d.likeCount
            isWatchLater = d.isWatchLater
            isSubscribed = d.artist?.isSubscribed == true
            playlistOptions = d.userPlaylistsOnWatch
        }
    }

    fun copyTitleToClipboard(title: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("video_title", title))
        Toast.makeText(context, context.getString(R.string.toast_title_copied), Toast.LENGTH_SHORT).show()
    }

    fun copyTextToClipboard(label: String, text: String, toastText: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
        Toast.makeText(context, toastText, Toast.LENGTH_SHORT).show()
    }

    fun shareTextLink(subject: String, text: String) {
        runCatching {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, subject)
                putExtra(Intent.EXTRA_TEXT, text)
            }
            context.startActivity(Intent.createChooser(intent, subject))
        }
    }

    fun openUrlInExternalDownloader(url: String, title: String) {
        runCatching {
            val lower = url.lowercase(Locale.US)
            val mime = when {
                lower.contains(".m3u8") -> "application/x-mpegURL"
                lower.contains(".mp4") -> "video/mp4"
                lower.contains(".webm") -> "video/webm"
                lower.contains(".mkv") -> "video/x-matroska"
                else -> "video/*"
            }
            val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(url.toUri(), mime)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(
                Intent.createChooser(viewIntent, context.getString(R.string.player_share_ext_dl_chooser, title)),
            )
        }.onFailure {
            runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
            }.onFailure { err ->
                Toast.makeText(
                    context,
                    context.getString(R.string.player_share_ext_dl_failed, err.message.orEmpty()),
                    Toast.LENGTH_LONG,
                ).show()
            }
        }
    }

    fun reloadCurrentStreamAfterTempChange() {
        val curPos = engine.state.value.positionMs.takeIf { it > 0L } ?: prefs.getLastPositionMs(videoCode)
        network.invalidateNetworkClients()
        selectedStream?.let { stream ->
            prepareOnlineStream(stream, startPositionMs = curPos)
        }
    }

    // 手势交互反馈（双击暂停/快进、长按倍速、左右拖进度、左亮度、右音量）
    var gestureHudText by remember { mutableStateOf<String?>(null) }
    var gestureHudSeq by remember { mutableIntStateOf(0) }
    var isLongPressBoosting by remember { mutableStateOf(false) }
    var preBoostSpeed by remember { mutableFloatStateOf(1.0f) }

    fun performDoubleTapAction(action: String) {
        when (action) {
            "seek_back_5" -> { engine.seekRelative(-5_000L); gestureHudText = "-5s"; gestureHudSeq++ }
            "seek_back_10" -> { engine.seekRelative(-10_000L); gestureHudText = "-10s"; gestureHudSeq++ }
            "seek_back_30" -> { engine.seekRelative(-30_000L); gestureHudText = "-30s"; gestureHudSeq++ }
            "seek_fwd_5" -> { engine.seekRelative(5_000L); gestureHudText = "+5s"; gestureHudSeq++ }
            "seek_fwd_10" -> { engine.seekRelative(10_000L); gestureHudText = "+10s"; gestureHudSeq++ }
            "seek_fwd_30" -> { engine.seekRelative(30_000L); gestureHudText = "+30s"; gestureHudSeq++ }
            "toggle_play" -> {
                val nowPlaying = engine.togglePlayPause()
                gestureHudText = context.getString(
                    if (nowPlaying) R.string.player_playing else R.string.player_paused,
                )
                gestureHudSeq++
            }
            "fullscreen" -> {
                if (!isLocalPlayback) isFullscreen = !isFullscreen
            }
        }
    }

    var selectedInfoTab by remember(launchTarget) { mutableIntStateOf(0) }
    var comments by remember(launchTarget) { mutableStateOf<List<VideoComment>>(emptyList()) }
    var commentsHasMore by remember(launchTarget) { mutableStateOf(false) }
    var commentsNextOffset by remember(launchTarget) { mutableStateOf<Int?>(null) }
    var commentsLoaded by remember(launchTarget) { mutableStateOf(false) }
    var commentsLoadingMore by remember(launchTarget) { mutableStateOf(false) }

    // 注册画中画小窗远程播控回调（播放/暂停、快退 10s、快进 10s），并同步实时播放状态与视频宽高比
    DisposableEffect(engine) {
        onRegisterPipController { cmd ->
            when (cmd) {
                "toggle_play" -> engine.togglePlayPause()
                "rewind" -> engine.seekRelative(-10_000L)
                "forward" -> engine.seekRelative(10_000L)
            }
        }
        onDispose {
            onRegisterPipController(null)
        }
    }

    LaunchedEffect(playerState.videoWidth, playerState.videoHeight, playerState.isPlaying) {
        onPipStateChanged(playerState.videoWidth, playerState.videoHeight, playerState.isPlaying)
    }

    // 自动识别竖版/横版视频并支持手动切换横竖屏全屏
    val isPortraitVideo = playerState.videoWidth > 0 && playerState.videoHeight > playerState.videoWidth
    val effectiveFullscreenPortrait = fullscreenForcePortrait ?: isPortraitVideo

    DisposableEffect(isFullscreen, effectiveFullscreenPortrait, isInPipMode) {
        if (activity != null && !isInPipMode) {
            val controller = WindowCompat.getInsetsController(activity.window, activity.window.decorView)
            if (isFullscreen) {
                activity.requestedOrientation = if (effectiveFullscreenPortrait) {
                    ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                } else {
                    ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                }
                controller.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                controller.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                fullscreenForcePortrait = null
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose {}
    }

    // 退出当前播放视频时自动清除临时 CDN 与临时代理覆盖，恢复全局设置
    DisposableEffect(launchTarget) {
        onDispose {
            val hadTempNet = prefs.tempNetworkOverride.value != null
            val hadTempProxy = prefs.tempProxyOverride.value != null
            if (hadTempNet) {
                prefs.clearTempNetworkOverride()
            }
            if (hadTempProxy) {
                prefs.clearTempProxyOverride()
                CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                    network.proxyManager.applyCurrentProxy()
                    network.invalidateNetworkClients()
                }
            } else if (hadTempNet) {
                network.invalidateNetworkClients()
            }
        }
    }

    // 切换内核后自动重新加载当前流（保留当前播放进度，不修改全局默认内核）
    var coreEffectReady by remember(launchTarget) { mutableStateOf(false) }
    LaunchedEffect(activeCore) {
        if (!coreEffectReady) {
            coreEffectReady = true
            return@LaunchedEffect
        }
        val resumePos = tempCoreResumePosMs.takeIf { it > 0L }
            ?: playerState.positionMs.takeIf { it > 0L }
            ?: prefs.getLastPositionMs(videoCode)
        tempCoreResumePosMs = 0L
        if (isLocalPlayback) {
            engine.prepare(launchTarget.localUri!!, emptyMap(), startPositionMs = resumePos)
        } else {
            selectedStream?.let { s ->
                prepareOnlineStream(s, startPositionMs = resumePos)
            }
        }
    }

    DisposableEffect(engine, launchTarget) {
        onDispose {
            detail?.let { d ->
                prefs.recordHistory(
                    videoCode = d.videoCode,
                    title = d.title,
                    coverUrl = d.coverUrl,
                    artist = d.artist?.name.orEmpty(),
                    positionMs = engine.state.value.positionMs,
                    durationMs = engine.state.value.durationMs,
                )
            }
            if (activity != null) {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                WindowCompat.getInsetsController(activity.window, activity.window.decorView)
                    .show(WindowInsetsCompat.Type.systemBars())
            }
            engine.release()
        }
    }

    BackHandler {
        when {
            showShareDialog -> showShareDialog = false
            showTempCoreDialog -> showTempCoreDialog = false
            showTempProxyDialog -> showTempProxyDialog = false
            showTempCdnDialog -> showTempCdnDialog = false
            showPlaylistDialog -> showPlaylistDialog = false
            showDownloadDialog -> showDownloadDialog = false
            activeDrawer != PlayerDrawer.NONE -> activeDrawer = PlayerDrawer.NONE
            isFullscreen && !isLocalPlayback -> isFullscreen = false
            else -> onBack()
        }
    }

    LaunchedEffect(showControls, playerState.isPlaying, activeDrawer) {
        if (showControls && playerState.isPlaying && activeDrawer == PlayerDrawer.NONE) {
            delay(4000)
            showControls = false
        }
    }

    LaunchedEffect(gestureHudSeq) {
        if (gestureHudText != null) {
            delay(900)
            gestureHudText = null
        }
    }

    LaunchedEffect(detail, playerState.isPlaying) {
        while (playerState.isPlaying) {
            delay(6000)
            detail?.let { d ->
                if (engine.state.value.positionMs > 2000L) {
                    prefs.recordHistory(
                        videoCode = d.videoCode,
                        title = d.title,
                        coverUrl = d.coverUrl,
                        artist = d.artist?.name.orEmpty(),
                        positionMs = engine.state.value.positionMs,
                        durationMs = engine.state.value.durationMs,
                    )
                }
            }
        }
    }

    fun pickDefaultStream(streams: List<VideoStream>): VideoStream? {
        if (streams.isEmpty()) return null
        val prefQuality = prefs.playerSettings.value.defaultQuality
        return streams.firstOrNull { it.quality.equals(prefQuality, ignoreCase = true) }
            ?: streams.first()
    }

    fun loadVideoDetail() {
        if (isLocalPlayback) {
            engine.prepare(launchTarget.localUri!!, emptyMap(), startPositionMs = 0L)
            return
        }
        scope.launch {
            isLoading = true
            errorMsg = null
            network.fetchVideoDetail(videoCode)
                .onSuccess { d ->
                    detail = d
                    selectedVersionKey = d.currentVersionKey ?: d.versions.firstOrNull()?.key
                    val initialStreams = d.versions
                        .firstOrNull { it.key == selectedVersionKey }
                        ?.streams
                        ?.ifEmpty { d.streams }
                        ?: d.streams
                    val chosen = pickDefaultStream(initialStreams)
                    selectedStream = chosen
                    isLoading = false
                    if (chosen != null) {
                        val resumeMs = prefs.getLastPositionMs(videoCode)
                        prepareOnlineStream(chosen, startPositionMs = resumeMs)
                    } else if (d.galleryImages.isEmpty()) {
                        Toast.makeText(
                            context,
                            context.getString(R.string.player_no_playable_stream),
                            Toast.LENGTH_LONG,
                        ).show()
                    }
                }
                .onFailure { err ->
                    errorMsg = err.message ?: context.getString(R.string.error_network_default)
                    isLoading = false
                }
        }
    }

    fun loadCommentsPage(offset: Int?) {
        scope.launch {
            if (offset != null) commentsLoadingMore = true
            network.fetchComments(videoCode, offset)
                .onSuccess { page ->
                    comments = if (offset == null) {
                        page.comments
                    } else {
                        (comments + page.comments).distinctBy { it.id }
                    }
                    commentsHasMore = page.hasMore
                    commentsNextOffset = page.nextOffset
                    commentsLoaded = true
                    commentsLoadingMore = false
                }
                .onFailure {
                    commentsLoaded = true
                    commentsLoadingMore = false
                }
        }
    }

    LaunchedEffect(launchTarget) {
        loadVideoDetail()
    }

    LaunchedEffect(selectedInfoTab, launchTarget) {
        if (selectedInfoTab == 1 && !commentsLoaded && !isLocalPlayback) {
            loadCommentsPage(offset = null)
        }
    }

    val activeStreams: List<VideoStream> = remember(detail, selectedVersionKey) {
        val d = detail ?: return@remember emptyList()
        d.versions.firstOrNull { it.key == selectedVersionKey }?.streams?.ifEmpty { d.streams }
            ?: d.streams
    }

    // 嗅探下载源：当站点页面未直接提供可下载视频源时，尝试自动嗅探网页/iframe 里的 .mp4 / .m3u8；
    // 若最终仍无法获取可下载流，则隐藏该站点播放页的下载按钮。
    var sniffedStreams by remember(launchTarget) { mutableStateOf<List<VideoStream>>(emptyList()) }
    LaunchedEffect(detail, activeStreams, activeSite) {
        val d = detail ?: return@LaunchedEffect
        val directDownloadable = activeStreams.filter { VideoDownloader.isDownloadableStreamUrl(it.url) }
        if (activeSite.supportsDownload && directDownloadable.isEmpty() && d.webPageUrl.isNotBlank()) {
            sniffedStreams = network.sniffDownloadableStreams(d.webPageUrl)
        } else {
            sniffedStreams = emptyList()
        }
    }
    val downloadableStreams: List<VideoStream> = remember(activeStreams, sniffedStreams, activeSite) {
        if (!activeSite.supportsDownload) {
            emptyList()
        } else {
            (activeStreams + sniffedStreams)
                .filter { VideoDownloader.isDownloadableStreamUrl(it.url) }
                .distinctBy { it.url }
        }
    }

    // 若非图集站点返回了图集数据，则直接切换至专用漫画阅读器
    val galleryImages = detail?.galleryImages.orEmpty()
    if (!isLocalPlayback && galleryImages.isNotEmpty() && detail != null) {
        ComicReaderScreen(
            itemCode = videoCode,
            network = network,
            prefs = prefs,
            downloader = downloader,
            onBack = onBack,
            onOpenItem = onOpenVideo,
            onSearchTag = onSearchTag,
        )
        return
    }

    // 平板 / 宽屏横屏检测（screenWidthDp >= 600 且非全屏、非纯本地视频）：
    // 自动将竖屏单页拆分为左右双栏（左半屏播放器 + 右半屏视频简介/功能按钮/剧集/评论）
    val configuration = LocalConfiguration.current
    val isTabletLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE &&
        configuration.screenWidthDp >= 600 &&
        !isFullscreen &&
        !isLocalPlayback

    val playerModifier = if (isFullscreen) {
        Modifier.fillMaxSize()
    } else {
        Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .aspectRatio(16f / 9f)
    }

    // 保留底层原生 SurfaceView 实例，在竖屏、平板分栏与全屏旋转切换时零重建、不卡画面
    val movableVideoSurface = remember(engine) {
        movableContentOf {
            PlayerSurfaceView(
                engine = engine,
                videoWidth = playerState.videoWidth,
                videoHeight = playerState.videoHeight,
                layoutMode = playerSettings.layoutEnum,
                zoomScale = videoZoomScale,
                panX = videoPanX,
                panY = videoPanY,
                onSurfaceViewReady = { liveSurfaceView = it },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }

    val playerPane: @Composable (Modifier) -> Unit = { paneMod ->
        // 播放器主区域（完整手势：单击 HUD、双击中暂停/左右±10s、长按2x/3x加速、横滑进度、居中 2/3 安全区左亮度/右音量）
        var dragMode by remember { mutableStateOf(DragMode.NONE) }
        var dragStartedInVerticalSafeZone by remember { mutableStateOf(false) }
        var dragStartPosMs by remember { mutableLongStateOf(0L) }
        var dragTargetPosMs by remember { mutableLongStateOf(0L) }
        var dragAccumX by remember { mutableFloatStateOf(0f) }
        var dragAccumY by remember { mutableFloatStateOf(0f) }
        var dragStartBrightness by remember { mutableFloatStateOf(0.5f) }
        var dragStartVolume by remember { mutableFloatStateOf(0.5f) }

        Box(
            modifier = paneMod
                .background(Color.Black)
                .pointerInput(isLocked, playerSettings.longPressSpeed, gestureSettings) {
                    detectTapGestures(
                        onTap = {
                            if (activeDrawer != PlayerDrawer.NONE) {
                                activeDrawer = PlayerDrawer.NONE
                            } else if (gestureSettings.singleTapToggleHud) {
                                showControls = !showControls
                            }
                        },
                        onDoubleTap = { offset ->
                            if (isLocked) return@detectTapGestures
                            val w = size.width
                            when {
                                offset.x < w * 0.30f -> performDoubleTapAction(gestureSettings.doubleTapLeftAction)
                                offset.x > w * 0.70f -> performDoubleTapAction(gestureSettings.doubleTapRightAction)
                                else -> performDoubleTapAction(gestureSettings.doubleTapCenterAction)
                            }
                        },
                        onLongPress = {
                            if (isLocked || !gestureSettings.longPressEnabled) return@detectTapGestures
                            preBoostSpeed = engine.state.value.speed
                            isLongPressBoosting = true
                            engine.setSpeed(playerSettings.longPressSpeed)
                        },
                        onPress = {
                            tryAwaitRelease()
                            if (isLongPressBoosting) {
                                isLongPressBoosting = false
                                engine.setSpeed(preBoostSpeed)
                            }
                        },
                    )
                }
                .pointerInput(isLocked, gestureSettings) {
                    detectDragGestures(
                        onDragStart = { startOffset ->
                            if (isLocked) return@detectDragGestures
                            dragMode = DragMode.NONE
                            dragAccumX = 0f
                            dragAccumY = 0f
                            // 左右亮度/音量滑动区域限定在屏幕居中三分之二（去除顶部 1/6 状态栏区与底部 1/6 手势栏区），彻底避免误触
                            val h = size.height.toFloat().coerceAtLeast(1f)
                            dragStartedInVerticalSafeZone = startOffset.y >= h * (1f / 6f) && startOffset.y <= h * (5f / 6f)
                            dragStartPosMs = engine.state.value.positionMs
                            dragTargetPosMs = dragStartPosMs
                            val curBright = activity?.window?.attributes?.screenBrightness ?: 0.5f
                            dragStartBrightness = if (curBright < 0f) 0.5f else curBright
                            val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                            val curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                            dragStartVolume = curVol.toFloat() / maxVol.toFloat()
                            if (startOffset.x < 0f) dragMode = DragMode.NONE
                        },
                        onDragEnd = {
                            if (dragMode == DragMode.SEEK) {
                                engine.seekTo(dragTargetPosMs)
                            }
                            dragMode = DragMode.NONE
                        },
                        onDragCancel = {
                            dragMode = DragMode.NONE
                        },
                        onDrag = { change, dragAmount ->
                            if (isLocked || isLongPressBoosting) return@detectDragGestures
                            dragAccumX += dragAmount.x
                            dragAccumY += dragAmount.y
                            if (dragMode == DragMode.NONE && (abs(dragAccumX) > 18f || abs(dragAccumY) > 18f)) {
                                dragMode = if (abs(dragAccumX) > abs(dragAccumY)) {
                                    if (gestureSettings.horizontalSeekEnabled) DragMode.SEEK else DragMode.NONE
                                } else if (dragStartedInVerticalSafeZone) {
                                    val action = if (change.position.x < size.width * 0.5f) {
                                        gestureSettings.leftVerticalAction
                                    } else {
                                        gestureSettings.rightVerticalAction
                                    }
                                    when (action) {
                                        "brightness" -> DragMode.BRIGHTNESS
                                        "volume" -> DragMode.VOLUME
                                        else -> DragMode.NONE
                                    }
                                } else {
                                    DragMode.NONE
                                }
                            }
                                val seekSpanMs = when (gestureSettings.seekSensitivity) {
                                    "low" -> 45_000f
                                    "high" -> 160_000f
                                    else -> 90_000f
                                }
                                when (dragMode) {
                                    DragMode.SEEK -> {
                                        val dur = engine.state.value.durationMs.coerceAtLeast(1L)
                                        val deltaMs = ((dragAccumX / size.width.coerceAtLeast(1)) * seekSpanMs).toLong()
                                        dragTargetPosMs = (dragStartPosMs + deltaMs).coerceIn(0L, dur)
                                        val sign = if (deltaMs >= 0) "+" else ""
                                        gestureHudText = "${formatTimeMs(dragTargetPosMs)} / ${formatTimeMs(dur)} ($sign${deltaMs / 1000}s)"
                                        gestureHudSeq++
                                    }
                                    DragMode.BRIGHTNESS -> {
                                        val nextB = (dragStartBrightness - dragAccumY / size.height.coerceAtLeast(1)).coerceIn(0.02f, 1f)
                                        activity?.window?.let { win ->
                                            win.attributes = win.attributes.apply { screenBrightness = nextB }
                                        }
                                        gestureHudText = context.getString(R.string.player_brightness_fmt, (nextB * 100).toInt())
                                        gestureHudSeq++
                                    }
                                    DragMode.VOLUME -> {
                                        val nextV = (dragStartVolume - dragAccumY / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                                        val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                                        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, (nextV * maxVol).toInt(), 0)
                                        gestureHudText = context.getString(R.string.player_volume_fmt, (nextV * 100).toInt())
                                        gestureHudSeq++
                                    }
                                    DragMode.NONE -> Unit
                                }
                            },
                        )
                    }
                    .pointerInput(isLocked, gestureSettings.pinchZoomEnabled) {
                        if (!gestureSettings.pinchZoomEnabled) return@pointerInput
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            var zooming = false
                            while (true) {
                                val event = awaitPointerEvent()
                                val pressedCount = event.changes.count { it.pressed }
                                if (pressedCount == 0) break
                                if (pressedCount >= 2 && !isLocked) {
                                    zooming = true
                                    val zoomChange = event.calculateZoom()
                                    val panChange = event.calculatePan()
                                    if (zoomChange != 1f || panChange != Offset.Zero) {
                                        val nextScale = (videoZoomScale * zoomChange).coerceIn(0.65f, 3.5f)
                                        videoZoomScale = nextScale
                                        if (nextScale > 1.02f) {
                                            val maxPan = ((nextScale - 1f) / (2f * nextScale)).coerceAtMost(0.45f)
                                            videoPanX = (videoPanX + panChange.x / size.width.coerceAtLeast(1)).coerceIn(-maxPan, maxPan)
                                            videoPanY = (videoPanY + panChange.y / size.height.coerceAtLeast(1)).coerceIn(-maxPan, maxPan)
                                        } else {
                                            videoPanX = 0f
                                            videoPanY = 0f
                                        }
                                        gestureHudText = String.format(Locale.US, "%.0f%%", nextScale * 100f)
                                        gestureHudSeq++
                                        event.changes.forEach { if (it.positionChanged()) it.consume() }
                                    }
                                } else if (zooming) {
                                    break
                                }
                            }
                        }
                    },
            ) {
                movableVideoSurface()

                // 自动加载封面底图（在缓冲首帧前或无直链时自动展现高清封面，避免纯黑屏）
                val coverUrl = detail?.coverUrl.orEmpty()
                androidx.compose.animation.AnimatedVisibility(
                    visible = !isLocalPlayback && coverUrl.isNotBlank() && playerState.videoWidth == 0,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    val blurCovers = LocalBlurCovers.current
                    Box(modifier = Modifier.fillMaxSize()) {
                        CoverAsyncImage(
                            model = coverUrl,
                            contentDescription = detail?.title,
                            contentScale = ContentScale.Crop,
                            maxDecodeWidth = 960,
                            maxDecodeHeight = 540,
                            blurEnabled = blurCovers,
                            modifier = Modifier.fillMaxSize(),
                        )
                        CoverBlurOverlay(enabled = blurCovers)
                    }
                }

                // 长按加速悬浮胶囊（统一通透玻璃）
                androidx.compose.animation.AnimatedVisibility(
                    visible = isLongPressBoosting,
                    enter = fadeIn() + scaleIn(initialScale = 0.8f, animationSpec = LiquidSprings.JellyBounce),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 18.dp),
                ) {
                    PlayerGlassPill(highlighted = true, onClick = null) {
                        Text(
                            text = stringResource(R.string.player_boost_badge, playerSettings.longPressSpeed),
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
                        )
                    }
                }

                // 响应优先级分层（杜绝重叠）：Error > Gesture HUD / LongPress > Drawer > Buffering > Center Controls
                val hasPriorityGestureHud = gestureHudText != null || isLongPressBoosting
                val hasPriorityError = playerState.error != null

                // 仅在无报错、无手势反馈且隐藏控制栏时居中显示极简透明缓冲指示器
                if ((playerState.isPreparing || playerState.isBuffering) && !showControls && !hasPriorityGestureHud && !hasPriorityError && activeDrawer == PlayerDrawer.NONE) {
                    Box(modifier = Modifier.align(Alignment.Center)) {
                        PlayerGlassPill(onClick = null) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = stringResource(
                                        if (playerState.isPreparing) preparingLabelRes(activeCore) else R.string.player_buffering,
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White,
                                )
                            }
                        }
                    }
                }

                // 播放错误提示（最高优先级，支持重试或一键切换播放器内核重试）
                playerState.error?.let { pErr ->
                    val altCore = if (activeCore == PlayerCore.MPV) PlayerCore.EXOPLAYER else PlayerCore.MPV
                    Box(modifier = Modifier.align(Alignment.Center).padding(16.dp)) {
                        Column(
                            modifier = Modifier
                                .clip(RoundedCornerShape(18.dp))
                                .background(Color(0x520A0E16))
                                .border(0.8.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(18.dp))
                                .padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(pErr, color = Color.White, style = MaterialTheme.typography.bodySmall)
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                PlayerGlassPill(
                                    highlighted = true,
                                    onClick = {
                                        if (isLocalPlayback) {
                                            engine.prepare(launchTarget.localUri!!, emptyMap(), playerState.positionMs)
                                        } else {
                                            selectedStream?.let { s ->
                                                prepareOnlineStream(s, startPositionMs = playerState.positionMs)
                                            }
                                        }
                                    },
                                ) {
                                    Text(
                                        text = stringResource(R.string.player_retry),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    )
                                }
                                PlayerGlassPill(
                                    onClick = {
                                        // 仅针对当前视频临时切换播放器内核，退出或进入下一视频时自动恢复设置默认内核
                                        tempPlayerCoreOverride = altCore
                                        Toast.makeText(
                                            context,
                                            context.getString(
                                                R.string.core_temp_switched_toast,
                                                context.getString(playerCoreShortLabelRes(altCore)),
                                            ),
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                    },
                                ) {
                                    Text(
                                        text = stringResource(
                                            R.string.player_retry_with_core,
                                            stringResource(playerCoreShortLabelRes(altCore)),
                                        ),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                // 手势中央果冻反馈胶囊（次高优先级，显示时自动隐藏中央播控与缓冲圈）
                androidx.compose.animation.AnimatedVisibility(
                    visible = gestureHudText != null && !hasPriorityError && activeDrawer == PlayerDrawer.NONE,
                    enter = fadeIn() + scaleIn(initialScale = 0.78f, animationSpec = LiquidSprings.JellyBounce),
                    exit = fadeOut() + scaleOut(targetScale = 0.88f),
                    modifier = Modifier.align(Alignment.Center),
                ) {
                    PlayerGlassPill(onClick = null) {
                        Text(
                            text = gestureHudText.orEmpty(),
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                        )
                    }
                }

                // 播放器 HUD 播控层（打开抽屉时自动退隐，彻底避免与抽屉重叠）
                val isZoomedOrPanned = abs(videoZoomScale - 1f) > 0.03f || abs(videoPanX) > 0.01f || abs(videoPanY) > 0.01f
                androidx.compose.animation.AnimatedVisibility(
                    visible = showControls && activeDrawer == PlayerDrawer.NONE,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    PlayerLiquidGlassHud(
                        title = detail?.title ?: launchTarget.localTitle.orEmpty(),
                        activeCore = activeCore,
                        playerState = playerState,
                        activeQuality = if (isLocalPlayback) "LOCAL" else (selectedStream?.quality ?: "AUTO"),
                        netSpeedText = netSpeedText,
                        showAnime4KButton = canUseAnime4K,
                        activeAnime4KBadge = pluginState.activePreset.badge,
                        showFrameSyncButton = activeCore.supportsFrameInterpolation,
                        activeFrameSyncLabel = stringResource(frameSyncShortLabelRes(playerSettings.frameSyncEnum)),
                        frameSyncActive = playerSettings.frameSyncEnum != FrameSyncMode.NATIVE,
                        activeLayoutLabel = stringResource(videoLayoutLabelRes(playerSettings.layoutEnum)),
                        injectedCount = playerState.activeShaderCount,
                        isFullscreen = isFullscreen,
                        isLocked = isLocked,
                        suppressCenterControls = hasPriorityError || hasPriorityGestureHud,
                        isZoomedOrPanned = isZoomedOrPanned,
                        zoomPercent = (videoZoomScale * 100f).toInt(),
                        onResetZoom = {
                            videoZoomScale = 1f
                            videoPanX = 0f
                            videoPanY = 0f
                            gestureHudText = context.getString(R.string.player_zoom_reset_done)
                            gestureHudSeq++
                        },
                        onScreenshot = { triggerPureVideoScreenshot() },
                        onBack = {
                            if (isFullscreen && !isLocalPlayback) isFullscreen = false else onBack()
                        },
                        onToggleLock = { isLocked = !isLocked },
                        onTogglePlay = { engine.togglePlayPause() },
                        onSeekTo = { engine.seekTo(it) },
                        onSeekRelative = { engine.seekRelative(it) },
                        onToggleFullscreen = { isFullscreen = !isFullscreen },
                        onToggleOrientation = {
                            fullscreenForcePortrait = !effectiveFullscreenPortrait
                        },
                        onEnterPip = {
                            activeDrawer = PlayerDrawer.NONE
                            showControls = false
                            onEnterPip(playerState.videoWidth, playerState.videoHeight, playerState.isPlaying)
                        },
                        onOpenAnime4K = { activeDrawer = PlayerDrawer.ANIME4K },
                        onOpenFrameSync = { activeDrawer = PlayerDrawer.FRAME_SYNC },
                        onOpenLayout = { activeDrawer = PlayerDrawer.LAYOUT },
                        onOpenQuality = { if (!isLocalPlayback) activeDrawer = PlayerDrawer.QUALITY },
                        onOpenSpeed = { activeDrawer = PlayerDrawer.SPEED },
                    )
                }

                // 全屏模式下右侧弹出液态玻璃面板：与竖屏弹窗完全统一的光学玻璃材质、排版与高亮样式，且选中即自动收起
                androidx.compose.animation.AnimatedVisibility(
                    visible = isFullscreen && activeDrawer != PlayerDrawer.NONE,
                    enter = slideInHorizontally(
                        animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
                    ) { it } + fadeIn(),
                    exit = slideOutHorizontally(
                        animationSpec = spring(dampingRatio = 0.85f, stiffness = 460f),
                    ) { it } + fadeOut(),
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .fillMaxHeight()
                        .padding(12.dp),
                ) {
                    val isDarkTheme = LocalIsDarkTheme.current
                    val panelBg = if (isDarkTheme) {
                        Color(0xFF141820).copy(alpha = 0.82f)
                    } else {
                        Color(0xFFF6F8FC).copy(alpha = 0.86f)
                    }
                    val panelBorder = if (isDarkTheme) {
                        Color.White.copy(alpha = 0.22f)
                    } else {
                        Color.White.copy(alpha = 0.78f)
                    }
                    val panelShape = RoundedCornerShape(24.dp)
                    Box(
                        modifier = Modifier
                            .width(272.dp)
                            .fillMaxHeight()
                            .clip(panelShape)
                            .background(panelBg)
                            .border(1.dp, panelBorder, panelShape),
                    ) {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            when (activeDrawer) {
                                PlayerDrawer.ANIME4K -> {
                                    item {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = stringResource(R.string.player_anime4k_live),
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = cs.onSurface,
                                            )
                                            LiquidGlassIconButton(
                                                icon = GlassIcons.Close,
                                                contentDescription = stringResource(R.string.action_close),
                                                onClick = { activeDrawer = PlayerDrawer.NONE },
                                                backdrop = null,
                                                size = 32.dp,
                                                iconSize = 16.dp,
                                            )
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = stringResource(R.string.player_anime4k_live_desc),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = cs.onSurfaceVariant,
                                        )
                                    }
                                    items(pluginState.presets, key = { it.id }) { preset ->
                                        val selected = preset.id == pluginState.activePresetId
                                        val itemShape = RoundedCornerShape(16.dp)
                                        LiquidGlassSurface(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .jellyClickable(isGlassExpand = false, clipShape = itemShape) {
                                                    activeDrawer = PlayerDrawer.NONE
                                                    scope.launch {
                                                        withContext(Dispatchers.IO) {
                                                            anime4kManager.selectPreset(preset.id)
                                                        }
                                                        engine.injectCurrentAnime4KShaders()
                                                    }
                                                }
                                                .then(
                                                    if (selected) {
                                                        Modifier.border(1.3.dp, cs.primary.copy(alpha = 0.85f), itemShape)
                                                    } else {
                                                        Modifier
                                                    },
                                                ),
                                            shape = itemShape,
                                            backdrop = null,
                                            elevated = selected,
                                        ) {
                                            Column(modifier = Modifier.padding(12.dp)) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    Text(
                                                        text = stringResource(anime4kPresetLabelRes(preset.id)),
                                                        style = MaterialTheme.typography.labelLarge,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = if (selected) cs.primary else cs.onSurface,
                                                    )
                                                    Text(
                                                        text = preset.badge,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = cs.primary,
                                                    )
                                                }
                                                Spacer(Modifier.height(3.dp))
                                                Text(
                                                    text = stringResource(anime4kPresetDescRes(preset.id)),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = cs.onSurfaceVariant,
                                                )
                                            }
                                        }
                                    }
                                    item {
                                        LiquidGlassChip(
                                            text = stringResource(R.string.player_manage_plugins),
                                            selected = false,
                                            leadingIcon = GlassIcons.Settings,
                                            backdrop = null,
                                            onClick = {
                                                activeDrawer = PlayerDrawer.NONE
                                                isFullscreen = false
                                                onOpenPluginSettings()
                                            },
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                }
                                PlayerDrawer.FRAME_SYNC -> {
                                    item {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = stringResource(R.string.player_frame_sync_title),
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = cs.onSurface,
                                            )
                                            LiquidGlassIconButton(
                                                icon = GlassIcons.Close,
                                                contentDescription = stringResource(R.string.action_close),
                                                onClick = { activeDrawer = PlayerDrawer.NONE },
                                                backdrop = null,
                                                size = 32.dp,
                                                iconSize = 16.dp,
                                            )
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = stringResource(R.string.settings_frame_sync_desc),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = cs.onSurfaceVariant,
                                        )
                                    }
                                    items(FrameSyncMode.entries, key = { it.id }) { mode ->
                                        LiquidGlassChip(
                                            text = stringResource(frameSyncFullLabelRes(mode)),
                                            selected = playerSettings.frameSyncEnum == mode,
                                            backdrop = null,
                                            onClick = {
                                                activeDrawer = PlayerDrawer.NONE
                                                prefs.updatePlayerSettings { it.copy(frameSyncMode = mode.id) }
                                                engine.applyFrameSyncMode(mode)
                                            },
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                }
                                PlayerDrawer.LAYOUT -> {
                                    item {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = stringResource(R.string.player_layout_title),
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = cs.onSurface,
                                            )
                                            LiquidGlassIconButton(
                                                icon = GlassIcons.Close,
                                                contentDescription = stringResource(R.string.action_close),
                                                onClick = { activeDrawer = PlayerDrawer.NONE },
                                                backdrop = null,
                                                size = 32.dp,
                                                iconSize = 16.dp,
                                            )
                                        }
                                    }
                                    items(VideoLayoutMode.entries, key = { it.id }) { mode ->
                                        LiquidGlassChip(
                                            text = stringResource(videoLayoutLabelRes(mode)),
                                            selected = playerSettings.layoutEnum == mode,
                                            backdrop = null,
                                            onClick = {
                                                prefs.updatePlayerSettings { it.copy(videoLayoutMode = mode.id) }
                                                engine.setLayoutMode(mode)
                                                activeDrawer = PlayerDrawer.NONE
                                            },
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                }
                                PlayerDrawer.QUALITY -> {
                                    item {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = stringResource(R.string.player_quality),
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = cs.onSurface,
                                            )
                                            LiquidGlassIconButton(
                                                icon = GlassIcons.Close,
                                                contentDescription = stringResource(R.string.action_close),
                                                onClick = { activeDrawer = PlayerDrawer.NONE },
                                                backdrop = null,
                                                size = 32.dp,
                                                iconSize = 16.dp,
                                            )
                                        }
                                    }
                                    items(activeStreams, key = { it.quality }) { stream ->
                                        val selected = selectedStream?.url == stream.url
                                        LiquidGlassChip(
                                            text = stream.quality,
                                            selected = selected,
                                            backdrop = null,
                                            onClick = {
                                                selectedStream = stream
                                                activeDrawer = PlayerDrawer.NONE
                                                prepareOnlineStream(stream, startPositionMs = playerState.positionMs)
                                            },
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                }
                                PlayerDrawer.SPEED -> {
                                    item {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = stringResource(R.string.player_speed),
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = cs.onSurface,
                                            )
                                            LiquidGlassIconButton(
                                                icon = GlassIcons.Close,
                                                contentDescription = stringResource(R.string.action_close),
                                                onClick = { activeDrawer = PlayerDrawer.NONE },
                                                backdrop = null,
                                                size = 32.dp,
                                                iconSize = 16.dp,
                                            )
                                        }
                                    }
                                    items(SPEED_OPTIONS, key = { it.toString() }) { spd ->
                                        LiquidGlassChip(
                                            text = "${spd}x",
                                            selected = playerState.speed == spd,
                                            backdrop = null,
                                            onClick = {
                                                engine.setSpeed(spd)
                                                activeDrawer = PlayerDrawer.NONE
                                            },
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                }
                                PlayerDrawer.NONE -> Unit
                            }
                        }
                    }
                }
            }
    }

    // 视频详情、简介、各种功能按钮、剧集与完整评论区（竖屏位于播放器下方，平板横屏位于右半屏）
    val detailsPane: @Composable (Modifier) -> Unit = { paneMod ->
        Box(modifier = paneMod) {
                    when {
                        isLoading && detail == null -> GlassLoadingBox(stringResource(R.string.loading_video))
                        errorMsg != null && detail == null -> GlassErrorPanel(
                            message = errorMsg.orEmpty(),
                            onRetry = ::loadVideoDetail,
                        )
                        detail != null -> {
                            val d = detail!!
                            val isFav = favorites.any { it.videoCode == d.videoCode }

                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(top = 12.dp, bottom = 36.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                item(key = "header") {
                                    LiquidGlassSurface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp),
                                        shape = RoundedCornerShape(22.dp),
                                        backdrop = null,
                                        elevated = false,
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .padding(16.dp)
                                                .animateContentSize(),
                                        ) {
                                            // 精致标题排版：默认 2 行防刷屏，轻点可平滑展开/收起全文，右侧对齐一键复制按钮
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.Top,
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                            ) {
                                                Column(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .jellyClickable(
                                                            isGlassExpand = false,
                                                            clipShape = RoundedCornerShape(10.dp),
                                                        ) { titleExpanded = !titleExpanded },
                                                ) {
                                                    Text(
                                                        text = d.title,
                                                        fontSize = 17.5.sp,
                                                        lineHeight = 24.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = cs.onSurface,
                                                        maxLines = if (titleExpanded) Int.MAX_VALUE else 2,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                    if (d.title.length > 36) {
                                                        Spacer(Modifier.height(3.dp))
                                                        Text(
                                                            text = stringResource(
                                                                if (titleExpanded) R.string.action_collapse_desc else R.string.action_expand_title,
                                                            ),
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = cs.primary,
                                                        )
                                                    }
                                                    d.chineseTitle?.let { cn ->
                                                        if (cn != d.title) {
                                                            Spacer(Modifier.height(4.dp))
                                                            Text(
                                                                text = cn,
                                                                fontSize = 13.sp,
                                                                lineHeight = 18.sp,
                                                                color = cs.onSurfaceVariant,
                                                                maxLines = if (titleExpanded) Int.MAX_VALUE else 1,
                                                                overflow = TextOverflow.Ellipsis,
                                                            )
                                                        }
                                                    }
                                                }
                                                Spacer(Modifier.width(10.dp))
                                                LiquidGlassIconButton(
                                                    icon = GlassIcons.Copy,
                                                    contentDescription = stringResource(R.string.action_copy_title),
                                                    backdrop = null,
                                                    size = 40.dp,
                                                    iconSize = 18.dp,
                                                    onClick = { copyTitleToClipboard(d.title) },
                                                )
                                            }

                                            // 精致莫奈参数微标签行（分辨率 / FPS / 硬解 / 超分 / 浏览量）
                                            Spacer(Modifier.height(10.dp))
                                            val viewsFormatted = d.views?.let { stringResource(R.string.video_views_fmt, it) }
                                            val metaBadges = listOfNotNull(
                                                viewsFormatted,
                                                d.uploadTime?.takeIf { it.isNotBlank() },
                                                if (playerState.videoWidth > 0) "${playerState.videoWidth}×${playerState.videoHeight}" else null,
                                                if (playerState.fps > 1.0) String.format(Locale.US, "%.1f FPS", playerState.fps) else null,
                                                playerState.activeHwdec.takeIf { it.isNotBlank() },
                                                if (playerState.activeShaderCount > 0) "A4K:${playerState.activeShaderCount}" else null,
                                            )
                                            if (metaBadges.isNotEmpty()) {
                                                FlowRow(
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                                ) {
                                                    metaBadges.forEach { badge ->
                                                        Box(
                                                            modifier = Modifier
                                                                .clip(CircleShape)
                                                                .background(cs.primary.copy(alpha = 0.11f))
                                                                .padding(horizontal = 9.dp, vertical = 3.dp),
                                                        ) {
                                                            Text(
                                                                text = badge,
                                                                fontSize = 11.sp,
                                                                fontWeight = FontWeight.Medium,
                                                                color = cs.primary,
                                                            )
                                                        }
                                                    }
                                                }
                                            }

                                            // 播放线路与国家/地区精简信息条 + 收起/展开下方功能按钮小开关
                                            val countryDisplay = if (privacySettings.hideUserId) {
                                                stringResource(R.string.privacy_country_hidden)
                                            } else {
                                                stringResource(R.string.account_country_fmt, currentCountry)
                                            }
                                            val routeDisplay = lastPlaybackRouteLabel
                                                ?: formatRouteLabel(selectedStream?.url ?: d.webPageUrl)
                                            Spacer(Modifier.height(6.dp))
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                            ) {
                                                Text(
                                                    text = "$routeDisplay  ·  $countryDisplay${proxyLatencySuffix()}",
                                                    fontSize = 11.5.sp,
                                                    color = cs.onSurfaceVariant.copy(alpha = 0.85f),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f),
                                                )
                                                Spacer(Modifier.width(8.dp))
                                                val togglePillShape = CircleShape
                                                Row(
                                                    modifier = Modifier
                                                        .jellyClickable(
                                                            isGlassExpand = false,
                                                            clipShape = togglePillShape,
                                                        ) {
                                                            actionButtonsExpanded = !actionButtonsExpanded
                                                        }
                                                        .clip(togglePillShape)
                                                        .background(cs.surfaceVariant.copy(alpha = 0.55f))
                                                        .border(
                                                            0.6.dp,
                                                            cs.outlineVariant.copy(alpha = 0.35f),
                                                            togglePillShape,
                                                        )
                                                        .padding(horizontal = 9.dp, vertical = 4.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                                ) {
                                                    Icon(
                                                        imageVector = if (actionButtonsExpanded) GlassIcons.ArrowUp else GlassIcons.ArrowDown,
                                                        contentDescription = null,
                                                        tint = cs.primary,
                                                        modifier = Modifier.size(13.dp),
                                                    )
                                                    Text(
                                                        text = stringResource(
                                                            if (actionButtonsExpanded) R.string.player_hide_actions else R.string.player_show_actions,
                                                        ),
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Medium,
                                                        color = cs.primary,
                                                    )
                                                }
                                            }

                                            // 标题下方视频简介卡片（自动去重避免与标题完全一致时冗余展示，精致排版与平滑展开）
                                            val cleanIntro = d.introduction?.trim().orEmpty()
                                            if (cleanIntro.isNotBlank() && cleanIntro != d.title.trim()) {
                                                Spacer(Modifier.height(12.dp))
                                                Column(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .jellyClickable(
                                                            isGlassExpand = false,
                                                            clipShape = RoundedCornerShape(16.dp),
                                                        ) { descExpanded = !descExpanded }
                                                        .clip(RoundedCornerShape(16.dp))
                                                        .background(cs.surfaceVariant.copy(alpha = 0.36f))
                                                        .border(
                                                            0.6.dp,
                                                            cs.outlineVariant.copy(alpha = 0.32f),
                                                            RoundedCornerShape(16.dp),
                                                        )
                                                        .padding(horizontal = 14.dp, vertical = 11.dp)
                                                        .animateContentSize(),
                                                ) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically,
                                                    ) {
                                                        Text(
                                                            text = stringResource(R.string.video_intro_label),
                                                            fontSize = 12.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = cs.onSurface.copy(alpha = 0.78f),
                                                        )
                                                        if (cleanIntro.length > 68 || cleanIntro.contains('\n')) {
                                                            Text(
                                                                text = stringResource(
                                                                    if (descExpanded) R.string.action_collapse_desc else R.string.action_expand_desc,
                                                                ),
                                                                fontSize = 11.5.sp,
                                                                fontWeight = FontWeight.Medium,
                                                                color = cs.primary,
                                                            )
                                                        }
                                                    }
                                                    Spacer(Modifier.height(5.dp))
                                                    Text(
                                                        text = cleanIntro,
                                                        fontSize = 13.5.sp,
                                                        lineHeight = 20.sp,
                                                        color = cs.onSurfaceVariant,
                                                        maxLines = if (descExpanded) Int.MAX_VALUE else 3,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                }
                                            }

                                            // 可折叠功能按钮区（临时 CDN / 代理 / 内核 / 分享 + 喜欢 / 稍后再看 / 播放列表 / 收藏 / 下载 / 超分 / 画质）
                                            androidx.compose.animation.AnimatedVisibility(
                                                visible = actionButtonsExpanded,
                                                enter = expandVertically(
                                                    animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f),
                                                    expandFrom = Alignment.Top,
                                                ) + fadeIn(),
                                                exit = shrinkVertically(
                                                    animationSpec = spring(dampingRatio = 0.90f, stiffness = 460f),
                                                    shrinkTowards = Alignment.Top,
                                                ) + fadeOut(),
                                            ) {
                                                Column {
                                                    Spacer(Modifier.height(14.dp))
                                                    // 喜欢按钮上方：临时 CDN 优选 / 代理 / 播放器内核 / 分享（弹窗面板，仅对当前视频临时生效）
                                                    val coreShortName = when (activeCore) {
                                                        PlayerCore.MPV -> "MPV"
                                                        PlayerCore.EXOPLAYER -> "Exo"
                                                        PlayerCore.SYSTEM -> stringResource(R.string.player_core_system_short)
                                                    }
                                                    FlowRow(
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                                    ) {
                                                        // 临时 CDN 优选仅在支持直连 Host 或备用 CDN 的站点展示，不支持的站点直接隐藏
                                                        if (activeSite.supportsDirectHost || activeSite.supportsBackupCdn) {
                                                            LiquidGlassChip(
                                                                text = stringResource(R.string.player_quick_cdn),
                                                                selected = tempNetworkOverride != null,
                                                                backdrop = null,
                                                                leadingIcon = GlassIcons.Globe,
                                                                onClick = { showTempCdnDialog = true },
                                                            )
                                                        }
                                                        LiquidGlassChip(
                                                            text = if (effectiveProxy.isProxyActive) {
                                                                stringResource(R.string.player_quick_proxy_on)
                                                            } else {
                                                                stringResource(R.string.player_quick_proxy)
                                                            },
                                                            selected = tempProxyOverride != null || effectiveProxy.isProxyActive,
                                                            backdrop = null,
                                                            leadingIcon = GlassIcons.Shield,
                                                            onClick = { showTempProxyDialog = true },
                                                        )
                                                        LiquidGlassChip(
                                                            text = stringResource(R.string.player_quick_core_fmt, coreShortName),
                                                            selected = tempPlayerCoreOverride != null,
                                                            backdrop = null,
                                                            leadingIcon = GlassIcons.Cpu,
                                                            onClick = { showTempCoreDialog = true },
                                                        )
                                                        LiquidGlassChip(
                                                            text = stringResource(R.string.player_quick_share),
                                                            selected = false,
                                                            backdrop = null,
                                                            leadingIcon = GlassIcons.Share,
                                                            onClick = { showShareDialog = true },
                                                        )
                                                    }

                                                    Spacer(Modifier.height(9.dp))
                                                    FlowRow(
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                                    ) {
                                                // 云端点赞/稍后观看/播放列表仅在支持云端列表的站点展示，
                                                // 不支持的站点（如 HentaiCity）直接隐藏，本地收藏照常可用
                                                if (activeSite.supportsCloudLists) {
                                                LiquidGlassChip(
                                                    text = if (likeCount > 0) {
                                                        "${stringResource(if (isLiked) R.string.video_liked else R.string.video_like)} ($likeCount)"
                                                    } else {
                                                        stringResource(if (isLiked) R.string.video_liked else R.string.video_like)
                                                    },
                                                    selected = isLiked,
                                                    backdrop = null,
                                                    leadingIcon = GlassIcons.ThumbUp,
                                                    onClick = {
                                                        if (actionBusy) return@LiquidGlassChip
                                                        scope.launch {
                                                            actionBusy = true
                                                            network.toggleLikeVideo(d.videoCode, isLiked, d.csrfToken)
                                                                .onSuccess { next ->
                                                                    isLiked = next
                                                                    likeCount = (likeCount + if (next) 1 else -1).coerceAtLeast(0)
                                                                    Toast.makeText(
                                                                        context,
                                                                        context.getString(
                                                                            if (next) R.string.toast_liked else R.string.toast_unliked,
                                                                        ),
                                                                        Toast.LENGTH_SHORT,
                                                                    ).show()
                                                                }
                                                                .onFailure {
                                                                    Toast.makeText(
                                                                        context,
                                                                        context.getString(R.string.toast_login_required),
                                                                        Toast.LENGTH_SHORT,
                                                                    ).show()
                                                                }
                                                            actionBusy = false
                                                        }
                                                    },
                                                )

                                                LiquidGlassChip(
                                                    text = stringResource(
                                                        if (isWatchLater) R.string.video_watch_later_added else R.string.video_watch_later,
                                                    ),
                                                    selected = isWatchLater,
                                                    backdrop = null,
                                                    leadingIcon = GlassIcons.WatchLater,
                                                    onClick = {
                                                        if (actionBusy) return@LiquidGlassChip
                                                        scope.launch {
                                                            actionBusy = true
                                                            network.toggleSaveToList(d.videoCode, "WL", !isWatchLater, d.csrfToken)
                                                                .onSuccess { next ->
                                                                    isWatchLater = next
                                                                    Toast.makeText(
                                                                        context,
                                                                        context.getString(
                                                                            if (next) R.string.toast_watch_later_added else R.string.toast_watch_later_removed,
                                                                        ),
                                                                        Toast.LENGTH_SHORT,
                                                                    ).show()
                                                                }
                                                                .onFailure {
                                                                    Toast.makeText(
                                                                        context,
                                                                        context.getString(R.string.toast_login_required),
                                                                        Toast.LENGTH_SHORT,
                                                                    ).show()
                                                                }
                                                            actionBusy = false
                                                        }
                                                    },
                                                )

                                                LiquidGlassChip(
                                                    text = stringResource(R.string.video_add_playlist),
                                                    selected = playlistOptions.any { it.isChecked },
                                                    backdrop = null,
                                                    leadingIcon = GlassIcons.Playlist,
                                                    onClick = {
                                                        val uid = prefs.userProfile.value?.userId
                                                        if (uid == null) {
                                                            Toast.makeText(
                                                                context,
                                                                context.getString(R.string.toast_login_required),
                                                                Toast.LENGTH_SHORT,
                                                            ).show()
                                                        } else {
                                                            showPlaylistDialog = true
                                                            if (playlistOptions.isEmpty()) {
                                                                scope.launch {
                                                                    network.fetchUserPlaylists(uid).onSuccess { pls ->
                                                                        playlistOptions = pls.map {
                                                                            WatchPlaylistOption(it.listCode, it.title, false)
                                                                        }
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    },
                                                )

                                                }
                                                LiquidGlassChip(
                                                    text = stringResource(
                                                        if (isFav) R.string.video_favorited else R.string.video_favorite,
                                                    ),
                                                    selected = isFav,
                                                    backdrop = null,
                                                    leadingIcon = if (isFav) GlassIcons.HeartFilled else GlassIcons.Heart,
                                                    onClick = {
                                                        prefs.toggleFavorite(
                                                            VideoItem(
                                                                videoCode = d.videoCode,
                                                                title = d.title,
                                                                coverUrl = d.coverUrl,
                                                                views = d.views.orEmpty(),
                                                                artist = d.artist?.name.orEmpty(),
                                                                uploadTime = d.uploadTime.orEmpty(),
                                                            ),
                                                        )
                                                    },
                                                )

                                                if (downloadableStreams.isNotEmpty()) {
                                                    LiquidGlassChip(
                                                        text = stringResource(R.string.action_download),
                                                        selected = false,
                                                        backdrop = null,
                                                        leadingIcon = GlassIcons.Download,
                                                        onClick = { showDownloadDialog = true },
                                                    )
                                                }

                                                if (canUseAnime4K) {
                                                    LiquidGlassChip(
                                                        text = "Anime4K: ${stringResource(anime4kPresetLabelRes(pluginState.activePresetId))}",
                                                        selected = pluginState.activePresetId != "off",
                                                        backdrop = null,
                                                        leadingIcon = GlassIcons.Sparkles,
                                                        onClick = { activeDrawer = PlayerDrawer.ANIME4K },
                                                    )
                                                }

                                                if (activeStreams.isNotEmpty()) {
                                                    LiquidGlassChip(
                                                        text = selectedStream?.quality ?: stringResource(R.string.player_quality),
                                                        selected = false,
                                                        backdrop = null,
                                                        onClick = { activeDrawer = PlayerDrawer.QUALITY },
                                                    )
                                                } else if (d.webPageUrl.isNotBlank()) {
                                                    LiquidGlassChip(
                                                        text = stringResource(R.string.action_open_in_browser),
                                                        selected = true,
                                                        backdrop = null,
                                                        leadingIcon = GlassIcons.Globe,
                                                        onClick = {
                                                            runCatching {
                                                                context.startActivity(Intent(Intent.ACTION_VIEW, d.webPageUrl.toUri()))
                                                            }
                                                        },
                                                    )
                                                }
                                            }
                                                }
                                            }

                                            if (d.versions.size > 1) {
                                                Spacer(Modifier.height(10.dp))
                                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    items(d.versions, key = { it.key }) { ver ->
                                                        LiquidGlassChip(
                                                            text = ver.title,
                                                            selected = ver.key == selectedVersionKey,
                                                            backdrop = null,
                                                            onClick = {
                                                                selectedVersionKey = ver.key
                                                                val s = pickDefaultStream(ver.streams)
                                                                if (s != null) {
                                                                    selectedStream = s
                                                                    engine.prepare(s.url, network.mediaHeaders(), 0L)
                                                                }
                                                            },
                                                        )
                                                    }
                                                }
                                            }

                                            // 作者栏：点击进入作者主页查看全部稿件 + 右侧关注作者按钮
                                            d.artist?.let { artist ->
                                                Spacer(Modifier.height(14.dp))
                                                val artistRowShape = RoundedCornerShape(18.dp)
                                                LiquidGlassSurface(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .jellyClickable(isGlassExpand = false, clipShape = artistRowShape) {
                                                            onOpenArtist(artist.copy(isSubscribed = isSubscribed), d.csrfToken)
                                                        },
                                                    shape = artistRowShape,
                                                    backdrop = null,
                                                    elevated = false,
                                                ) {
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                    ) {
                                                        Row(
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            modifier = Modifier.weight(1f),
                                                        ) {
                                                            CrispUserAvatar(
                                                                avatarUrl = artist.avatarUrl,
                                                                contentDescription = artist.name,
                                                                size = 44.dp,
                                                            )
                                                            Spacer(Modifier.width(10.dp))
                                                            Column {
                                                                Text(
                                                                    text = artist.name,
                                                                    style = MaterialTheme.typography.titleMedium,
                                                                    fontWeight = FontWeight.SemiBold,
                                                                    color = cs.onSurface,
                                                                    maxLines = 1,
                                                                    overflow = TextOverflow.Ellipsis,
                                                                )
                                                                Text(
                                                                    text = listOfNotNull(
                                                                        artist.genre.takeIf { it.isNotBlank() },
                                                                        stringResource(R.string.artist_view_home),
                                                                    ).joinToString("  •  "),
                                                                    style = MaterialTheme.typography.labelSmall,
                                                                    color = cs.primary,
                                                                )
                                                            }
                                                        }

                                                        Spacer(Modifier.width(8.dp))
                                                        LiquidGlassChip(
                                                            text = stringResource(
                                                                if (isSubscribed) R.string.video_subscribed else R.string.video_subscribe,
                                                            ),
                                                            selected = isSubscribed,
                                                            backdrop = null,
                                                            leadingIcon = GlassIcons.Follow,
                                                            onClick = {
                                                                if (actionBusy) return@LiquidGlassChip
                                                                if (artist.artistId.isBlank()) {
                                                                    Toast.makeText(
                                                                        context,
                                                                        context.getString(R.string.toast_login_required),
                                                                        Toast.LENGTH_SHORT,
                                                                    ).show()
                                                                    return@LiquidGlassChip
                                                                }
                                                                scope.launch {
                                                                    actionBusy = true
                                                                    network.toggleSubscribeArtist(artist.artistId, isSubscribed, d.csrfToken)
                                                                        .onSuccess { next ->
                                                                            isSubscribed = next
                                                                            Toast.makeText(
                                                                                context,
                                                                                context.getString(
                                                                                    if (next) R.string.toast_subscribed else R.string.toast_unsubscribed,
                                                                                ),
                                                                                Toast.LENGTH_SHORT,
                                                                            ).show()
                                                                        }
                                                                        .onFailure {
                                                                            Toast.makeText(
                                                                                context,
                                                                                context.getString(R.string.toast_login_required),
                                                                                Toast.LENGTH_SHORT,
                                                                            ).show()
                                                                        }
                                                                    actionBusy = false
                                                                }
                                                            },
                                                        )
                                                    }
                                                }
                                            }

                                            if (d.tags.isNotEmpty()) {
                                                Spacer(Modifier.height(12.dp))
                                                FlowRow(
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                                ) {
                                                    d.tags.forEach { tag ->
                                                        LiquidGlassChip(
                                                            text = "# $tag",
                                                            selected = false,
                                                            backdrop = null,
                                                            onClick = { onSearchTag(tag) },
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                item(key = "tabs") {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 16.dp),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        LiquidGlassChip(
                                            text = stringResource(R.string.video_tab_details),
                                            selected = selectedInfoTab == 0,
                                            backdrop = null,
                                            onClick = { selectedInfoTab = 0 },
                                        )
                                        // 不支持评论的站点直接隐藏评论 tab，避免点进空列表
                                        if (activeSite.supportsComments) {
                                            LiquidGlassChip(
                                                text = if (d.commentCount > 0) {
                                                    stringResource(R.string.video_tab_comments_count, d.commentCount)
                                                } else {
                                                    stringResource(R.string.video_tab_comments)
                                                },
                                                selected = selectedInfoTab == 1,
                                                backdrop = null,
                                                onClick = { selectedInfoTab = 1 },
                                            )
                                        }
                                    }
                                }

                                if (selectedInfoTab == 0) {
                                    if (d.playlistVideos.isNotEmpty()) {
                                        item(key = "playlist") {
                                            Column {
                                                LiquidGlassSectionHeader(
                                                    title = d.playlistTitle ?: stringResource(R.string.video_series_default),
                                                )
                                                Spacer(Modifier.height(6.dp))
                                                LazyRow(
                                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                                ) {
                                                    items(d.playlistVideos, key = { "pl_${it.videoCode}" }) { item ->
                                                        GlassVideoCard(
                                                            item = item,
                                                            onClick = { onOpenVideo(item.videoCode) },
                                                            modifier = Modifier.width(168.dp),
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    if (d.relatedVideos.isNotEmpty()) {
                                        item(key = "related_header") {
                                            LiquidGlassSectionHeader(title = stringResource(R.string.video_related))
                                        }
                                        items(d.relatedVideos.chunked(2)) { pair ->
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 16.dp),
                                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                            ) {
                                                pair.forEach { item ->
                                                    GlassVideoCard(
                                                        item = item,
                                                        onClick = { onOpenVideo(item.videoCode) },
                                                        modifier = Modifier.weight(1f),
                                                    )
                                                }
                                                if (pair.size == 1) {
                                                    Spacer(Modifier.weight(1f))
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    if (comments.isEmpty()) {
                                        item(key = "comments_empty") {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(24.dp),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Text(
                                                    text = stringResource(
                                                        if (commentsLoaded) R.string.video_comments_empty else R.string.video_comments_loading,
                                                    ),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = cs.onSurfaceVariant,
                                                )
                                            }
                                        }
                                    } else {
                                        items(comments, key = { it.id }) { comment ->
                                            LiquidGlassSurface(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 16.dp),
                                                shape = RoundedCornerShape(18.dp),
                                                backdrop = null,
                                                elevated = false,
                                            ) {
                                                Row(modifier = Modifier.padding(14.dp)) {
                                                    if (comment.avatarUrl.isNotBlank()) {
                                                        AsyncImage(
                                                            model = comment.avatarUrl,
                                                            contentDescription = comment.author,
                                                            contentScale = ContentScale.Crop,
                                                            modifier = Modifier
                                                                .size(34.dp)
                                                                .clip(CircleShape),
                                                        )
                                                        Spacer(Modifier.width(10.dp))
                                                    }
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Row(
                                                            modifier = Modifier.fillMaxWidth(),
                                                            horizontalArrangement = Arrangement.SpaceBetween,
                                                        ) {
                                                            Text(
                                                                text = comment.author,
                                                                style = MaterialTheme.typography.labelMedium,
                                                                fontWeight = FontWeight.SemiBold,
                                                                color = cs.primary,
                                                            )
                                                            if (comment.date.isNotBlank()) {
                                                                Text(
                                                                    text = comment.date,
                                                                    style = MaterialTheme.typography.labelSmall,
                                                                    color = cs.onSurfaceVariant,
                                                                )
                                                            }
                                                        }
                                                        Spacer(Modifier.height(5.dp))
                                                        Text(
                                                            text = comment.content,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = cs.onSurface,
                                                        )
                                                        if (comment.likes > 0 || comment.replyCount > 0) {
                                                            Spacer(Modifier.height(6.dp))
                                                            val sub = buildList {
                                                                if (comment.likes > 0) add("♥ ${comment.likes}")
                                                                if (comment.replyCount > 0) {
                                                                    add(stringResource(R.string.video_replies_fmt, comment.replyCount))
                                                                }
                                                            }.joinToString("  •  ")
                                                            Text(
                                                                text = sub,
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = cs.onSurfaceVariant,
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }

                                        if (commentsHasMore && commentsNextOffset != null) {
                                            item(key = "comments_more") {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(vertical = 8.dp),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    if (commentsLoadingMore) {
                                                        CircularProgressIndicator(
                                                            color = cs.primary,
                                                            strokeWidth = 2.dp,
                                                            modifier = Modifier.size(24.dp),
                                                        )
                                                    } else {
                                                        LiquidGlassCapsule(
                                                            onClick = { loadCommentsPage(commentsNextOffset) },
                                                            backdrop = null,
                                                            elevated = false,
                                                        ) {
                                                            Text(
                                                                text = stringResource(R.string.video_comments_load_more),
                                                                style = MaterialTheme.typography.labelLarge,
                                                                color = cs.primary,
                                                                modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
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
                    }
                }
    }

    if (isInPipMode) {
        // 画中画小窗模式：纯净全窗仅渲染视频画面，复用同一底层 SurfaceView 零卡顿无缝衔接
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black),
            contentAlignment = Alignment.Center,
        ) {
            movableVideoSurface()
        }
        return
    }

    Box(modifier = Modifier.fillMaxSize()) {
        MonetGlassCanvas(modifier = Modifier.fillMaxSize())

        if (isTabletLandscape) {
            // 平板横屏双栏模式：左半屏为独立视频播放器，右半屏为视频简介、功能按钮、剧集与评论区
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding(),
            ) {
                playerPane(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                )
                detailsPane(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                )
            }
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                playerPane(playerModifier)
                if (!isFullscreen && !isLocalPlayback) {
                    detailsPane(
                        Modifier
                            .fillMaxWidth()
                            .weight(1f),
                    )
                }
            }
        }
    }

    // ==================== 1. 临时 CDN 优选弹窗卡片面板 ====================
    if (showTempCdnDialog && (activeSite.supportsDirectHost || activeSite.supportsBackupCdn)) {
        var draftMode by remember(showTempCdnDialog) {
            mutableStateOf(DirectConnectMode.fromId(effectiveNetwork.directConnectMode))
        }
        var draftCfIp by remember(showTempCdnDialog) { mutableStateOf(effectiveNetwork.preferredCfIp) }
        var draftBackupCdn by remember(showTempCdnDialog) { mutableStateOf(effectiveNetwork.useBackupCdn) }
        val cfPresets = remember { listOf("", "104.16.132.229", "104.16.133.229", "172.64.52.100") }

        LiquidGlassDialog(
            onDismissRequest = { showTempCdnDialog = false },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = GlassIcons.Globe,
                        contentDescription = null,
                        tint = cs.primary,
                        modifier = Modifier.size(22.dp),
                    )
                    Text(
                        text = stringResource(R.string.player_temp_cdn_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = cs.onSurface,
                    )
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // 临时生效提示说明
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(cs.primary.copy(alpha = 0.10f))
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.player_temp_scope_notice),
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.primary,
                        )
                    }

                    // 直连 / 优选 Host 模式
                    Text(
                        text = stringResource(R.string.player_temp_cdn_mode_label),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = cs.onSurface,
                    )
                    if (!activeSite.supportsDirectHost) {
                        Text(
                            text = stringResource(R.string.site_direct_host_unsupported_short),
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.error,
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        val modeItems = listOf(
                            DirectConnectMode.AUTO to R.string.direct_mode_auto,
                            DirectConnectMode.DOH_ONLY to R.string.direct_mode_doh,
                            DirectConnectMode.FORCE_HOSTS to R.string.direct_mode_hosts,
                            DirectConnectMode.SYSTEM to R.string.direct_mode_system,
                        )
                        modeItems.forEach { (mode, labelRes) ->
                            LiquidGlassChip(
                                text = stringResource(labelRes),
                                selected = draftMode == mode,
                                enabled = activeSite.supportsDirectHost,
                                backdrop = null,
                                compact = true,
                                onClick = { draftMode = mode },
                            )
                        }
                    }

                    if (activeSite.supportsDirectHost && draftMode != DirectConnectMode.SYSTEM) {
                        Text(
                            text = stringResource(R.string.player_temp_cdn_cf_ip_label),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                            color = cs.onSurfaceVariant,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            cfPresets.forEach { ip ->
                                LiquidGlassChip(
                                    text = ip.ifBlank { stringResource(R.string.player_temp_cdn_cf_auto) },
                                    selected = draftCfIp.trim() == ip,
                                    backdrop = null,
                                    compact = true,
                                    onClick = { draftCfIp = ip },
                                )
                            }
                        }
                        OutlinedTextField(
                            value = draftCfIp,
                            onValueChange = { draftCfIp = it },
                            singleLine = true,
                            label = { Text(stringResource(R.string.settings_preferred_cf_ip)) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.45f))

                    // 备用媒体 CDN
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.settings_backup_cdn),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (activeSite.supportsBackupCdn) cs.onSurface else cs.onSurfaceVariant.copy(alpha = 0.5f),
                            )
                            if (!activeSite.supportsBackupCdn) {
                                Text(
                                    text = stringResource(R.string.site_backup_cdn_unsupported_short),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = cs.error,
                                )
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        LiquidGlassChip(
                            text = stringResource(
                                if (draftBackupCdn && activeSite.supportsBackupCdn) R.string.cover_blur_state_on else R.string.cover_blur_state_off,
                            ),
                            selected = draftBackupCdn && activeSite.supportsBackupCdn,
                            enabled = activeSite.supportsBackupCdn,
                            backdrop = null,
                            compact = true,
                            onClick = { draftBackupCdn = !draftBackupCdn },
                        )
                    }
                }
            },
            dismissButton = {
                if (tempNetworkOverride != null) {
                    LiquidGlassDialogButton(
                        text = stringResource(R.string.player_temp_restore_global),
                        onClick = {
                            prefs.clearTempNetworkOverride()
                            showTempCdnDialog = false
                            reloadCurrentStreamAfterTempChange()
                            Toast.makeText(
                                context,
                                context.getString(R.string.player_temp_restored_toast),
                                Toast.LENGTH_SHORT,
                            ).show()
                        },
                    )
                } else {
                    LiquidGlassDialogButton(
                        text = stringResource(R.string.action_cancel),
                        onClick = { showTempCdnDialog = false },
                    )
                }
            },
            confirmButton = {
                LiquidGlassDialogButton(
                    text = stringResource(R.string.player_temp_apply_btn),
                    primary = true,
                    onClick = {
                        prefs.setTempNetworkOverride(
                            effectiveNetwork.copy(
                                directConnectMode = draftMode.id,
                                preferredCfIp = draftCfIp.trim(),
                                useBackupCdn = draftBackupCdn && activeSite.supportsBackupCdn,
                            ),
                        )
                        showTempCdnDialog = false
                        reloadCurrentStreamAfterTempChange()
                        Toast.makeText(
                            context,
                            context.getString(R.string.player_temp_cdn_applied_toast),
                            Toast.LENGTH_SHORT,
                        ).show()
                    },
                )
            },
        )
    }

    // ==================== 2. 临时代理设置弹窗卡片面板 ====================
    if (showTempProxyDialog) {
        var draftEnabled by remember(showTempProxyDialog) { mutableStateOf(effectiveProxy.enabled) }
        var draftMode by remember(showTempProxyDialog) { mutableStateOf(effectiveProxy.modeEnum) }
        var draftNodeId by remember(showTempProxyDialog) { mutableStateOf(effectiveProxy.selectedNodeId) }
        var proxyApplying by remember { mutableStateOf(false) }
        var proxyTesting by remember { mutableStateOf(false) }
        var proxyTestMsg by remember { mutableStateOf<String?>(null) }
        var proxyTestOk by remember { mutableStateOf(false) }

        LiquidGlassDialog(
            onDismissRequest = { if (!proxyApplying) showTempProxyDialog = false },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = GlassIcons.Shield,
                        contentDescription = null,
                        tint = cs.primary,
                        modifier = Modifier.size(22.dp),
                    )
                    Text(
                        text = stringResource(R.string.player_temp_proxy_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = cs.onSurface,
                    )
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // 临时生效提示说明
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(cs.primary.copy(alpha = 0.10f))
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.player_temp_scope_notice),
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.primary,
                        )
                    }

                    // 临时代理开关
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = stringResource(R.string.player_temp_proxy_switch),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = cs.onSurface,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                        // 测试当前所选代理模式/节点可用性（隔离测试，不影响正在播放的线路）
                        LiquidGlassChip(
                            text = stringResource(
                                if (proxyTesting) R.string.proxy_testing_btn else R.string.proxy_test_short,
                            ),
                            selected = proxyTesting,
                            enabled = !proxyTesting && !proxyApplying,
                            backdrop = null,
                            compact = true,
                            onClick = {
                                if (proxyTesting) return@LiquidGlassChip
                                proxyTesting = true
                                proxyTestMsg = null
                                scope.launch {
                                    val draft = effectiveProxy.copy(
                                        enabled = true,
                                        mode = draftMode.id,
                                        selectedNodeId = draftNodeId.ifBlank { effectiveProxy.selectedNodeId },
                                        // 弹窗内选了节点就以节点为准，避免 raw 自定义配置吞掉所选节点
                                        rawCustomConfig = if (draftNodeId.isNotBlank()) "" else effectiveProxy.rawCustomConfig,
                                    )
                                    val res = network.proxyManager.testCurrentProxy(targetSettings = draft)
                                    proxyTesting = false
                                    proxyTestOk = res.success
                                    proxyTestMsg = if (res.success) {
                                        listOf(
                                            context.getString(R.string.proxy_test_ok_toast, res.latencyMs),
                                            res.countryDisplay.takeIf { it.isNotBlank() },
                                        ).filterNotNull().joinToString(" · ")
                                    } else {
                                        context.getString(
                                            R.string.proxy_test_fail_toast,
                                            res.error.orEmpty(),
                                        )
                                    }
                                }
                            },
                        )
                        LiquidGlassChip(
                            text = stringResource(
                                if (draftEnabled) R.string.proxy_switch_on_label else R.string.proxy_switch_off_label,
                            ),
                            selected = draftEnabled,
                            backdrop = null,
                            compact = true,
                            onClick = {
                                draftEnabled = !draftEnabled
                                if (draftEnabled && draftMode == ProxyMode.DIRECT) {
                                    draftMode = ProxyMode.MIHOMO
                                }
                            },
                        )
                        }
                    }

                    // 代理测试结果内联展示（成功显示延迟与出口国家，失败显示原因）
                    proxyTestMsg?.let { msg ->
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (proxyTestOk) Color(0xFF2E9E5B) else cs.error,
                        )
                    }

                    if (draftEnabled) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            listOf(
                                ProxyMode.HTTP to R.string.proxy_mode_http,
                                ProxyMode.SOCKS5 to R.string.proxy_mode_socks5,
                                ProxyMode.MIHOMO to R.string.proxy_mode_mihomo,
                                ProxyMode.SINGBOX to R.string.proxy_mode_singbox,
                            ).forEach { (m, labelRes) ->
                                LiquidGlassChip(
                                    text = stringResource(labelRes),
                                    selected = draftMode == m,
                                    backdrop = null,
                                    compact = true,
                                    onClick = { draftMode = m },
                                )
                            }
                        }

                        if (draftMode.isKernelMode) {
                            val nodes = effectiveProxy.nodes
                            if (nodes.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.player_temp_proxy_no_nodes),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = cs.onSurfaceVariant,
                                )
                            } else {
                                Text(
                                    text = stringResource(R.string.player_temp_proxy_select_node, nodes.size),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = cs.onSurfaceVariant,
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    nodes.forEach { node ->
                                        val isPicked = node.id == draftNodeId ||
                                            (draftNodeId.isBlank() && node.id == effectiveProxy.selectedNode?.id)
                                        val probe = nodeProbes[node.id]
                                        val badge = when {
                                            probe == null -> node.protocol.uppercase(Locale.US)
                                            probe.isTesting -> "..."
                                            probe.available && probe.latencyMs > 0 -> "${probe.latencyMs}ms"
                                            else -> stringResource(R.string.proxy_node_unavailable)
                                        }
                                        val rowShape = RoundedCornerShape(14.dp)
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .jellyClickable(isGlassExpand = false, clipShape = rowShape) {
                                                    draftNodeId = node.id
                                                }
                                                .clip(rowShape)
                                                .background(
                                                    if (isPicked) cs.primary.copy(alpha = 0.14f)
                                                    else cs.surfaceVariant.copy(alpha = 0.45f),
                                                )
                                                .border(
                                                    width = if (isPicked) 1.2.dp else 0.6.dp,
                                                    color = if (isPicked) cs.primary.copy(alpha = 0.7f) else cs.outlineVariant.copy(alpha = 0.35f),
                                                    shape = rowShape,
                                                )
                                                .padding(horizontal = 12.dp, vertical = 9.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Text(
                                                text = node.name,
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = if (isPicked) FontWeight.SemiBold else FontWeight.Normal,
                                                color = if (isPicked) cs.primary else cs.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f),
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = badge,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = when {
                                                    probe?.available == true -> Color(0xFF2E9E5B)
                                                    probe != null && !probe.isTesting -> cs.error
                                                    else -> cs.onSurfaceVariant
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                        } else if (draftMode == ProxyMode.HTTP || draftMode == ProxyMode.SOCKS5) {
                            val hostPort = if (draftMode == ProxyMode.HTTP) {
                                if (effectiveProxy.httpHost.isNotBlank()) "${effectiveProxy.httpHost}:${effectiveProxy.httpPort}" else "-"
                            } else {
                                if (effectiveProxy.socksHost.isNotBlank()) "${effectiveProxy.socksHost}:${effectiveProxy.socksPort}" else "-"
                            }
                            Text(
                                text = stringResource(R.string.player_temp_proxy_addr_fmt, hostPort),
                                style = MaterialTheme.typography.labelMedium,
                                color = cs.onSurfaceVariant,
                            )
                        }
                    }
                }
            },
            dismissButton = {
                if (tempProxyOverride != null) {
                    LiquidGlassDialogButton(
                        text = stringResource(R.string.player_temp_restore_global),
                        onClick = {
                            if (proxyApplying) return@LiquidGlassDialogButton
                            scope.launch {
                                proxyApplying = true
                                prefs.clearTempProxyOverride()
                                network.proxyManager.applyCurrentProxy()
                                proxyApplying = false
                                showTempProxyDialog = false
                                reloadCurrentStreamAfterTempChange()
                                Toast.makeText(
                                    context,
                                    context.getString(R.string.player_temp_restored_toast),
                                    Toast.LENGTH_SHORT,
                                ).show()
                            }
                        },
                    )
                } else {
                    LiquidGlassDialogButton(
                        text = stringResource(R.string.action_cancel),
                        onClick = { if (!proxyApplying) showTempProxyDialog = false },
                    )
                }
            },
            confirmButton = {
                LiquidGlassDialogButton(
                    text = if (proxyApplying) stringResource(R.string.loading_default) else stringResource(R.string.player_temp_apply_btn),
                    primary = true,
                    onClick = {
                        if (proxyApplying) return@LiquidGlassDialogButton
                        scope.launch {
                            proxyApplying = true
                            val nextTemp = effectiveProxy.copy(
                                enabled = draftEnabled,
                                mode = if (draftEnabled) draftMode.id else effectiveProxy.mode,
                                selectedNodeId = draftNodeId.ifBlank { effectiveProxy.selectedNodeId },
                                rawCustomConfig = if (draftNodeId.isNotBlank()) "" else effectiveProxy.rawCustomConfig,
                            )
                            prefs.setTempProxyOverride(nextTemp)
                            val res = network.proxyManager.applyCurrentProxy()
                            proxyApplying = false
                            res.onSuccess {
                                showTempProxyDialog = false
                                // 代理出口已变，刷新国家/地区，避免信息条滞后
                                scope.launch { network.refreshCurrentCountry(force = true) }
                                reloadCurrentStreamAfterTempChange()
                                Toast.makeText(
                                    context,
                                    context.getString(R.string.player_temp_proxy_applied_toast),
                                    Toast.LENGTH_SHORT,
                                ).show()
                            }.onFailure { err ->
                                Toast.makeText(
                                    context,
                                    err.message ?: context.getString(R.string.error_network_default),
                                    Toast.LENGTH_LONG,
                                ).show()
                            }
                        }
                    },
                )
            },
        )
    }

    // ==================== 3. 临时播放器内核切换弹窗卡片面板 ====================
    if (showTempCoreDialog) {
        val coreEntries = listOf(
            Triple(PlayerCore.MPV, R.string.player_core_mpv_name, R.string.player_core_mpv_desc),
            Triple(PlayerCore.EXOPLAYER, R.string.player_core_exo_name, R.string.player_core_exo_desc),
            Triple(PlayerCore.SYSTEM, R.string.player_core_sys_name, R.string.player_core_sys_desc),
        )
        LiquidGlassDialog(
            onDismissRequest = { showTempCoreDialog = false },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = GlassIcons.Cpu,
                        contentDescription = null,
                        tint = cs.primary,
                        modifier = Modifier.size(22.dp),
                    )
                    Text(
                        text = stringResource(R.string.player_temp_core_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = cs.onSurface,
                    )
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(cs.primary.copy(alpha = 0.10f))
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.player_temp_scope_notice),
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.primary,
                        )
                    }
                    coreEntries.forEach { (core, nameRes, descRes) ->
                        val isCurrent = activeCore == core
                        val isGlobalDefault = playerSettings.coreEnum == core
                        val itemShape = RoundedCornerShape(16.dp)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .jellyClickable(isGlassExpand = false, clipShape = itemShape) {
                                    if (!isCurrent) {
                                        tempCoreResumePosMs = engine.state.value.positionMs
                                        tempPlayerCoreOverride = if (core == playerSettings.coreEnum) null else core
                                        Toast.makeText(
                                            context,
                                            context.getString(R.string.player_temp_core_switched_toast, context.getString(nameRes)),
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                    }
                                    showTempCoreDialog = false
                                }
                                .clip(itemShape)
                                .background(
                                    if (isCurrent) cs.primary.copy(alpha = 0.14f)
                                    else cs.surfaceVariant.copy(alpha = 0.45f),
                                )
                                .border(
                                    width = if (isCurrent) 1.3.dp else 0.6.dp,
                                    color = if (isCurrent) cs.primary.copy(alpha = 0.72f) else cs.outlineVariant.copy(alpha = 0.35f),
                                    shape = itemShape,
                                )
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = stringResource(nameRes),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isCurrent) cs.primary else cs.onSurface,
                                )
                                val tag = when {
                                    isCurrent && !isGlobalDefault -> stringResource(R.string.player_temp_badge)
                                    isCurrent -> stringResource(R.string.player_core_current_badge)
                                    isGlobalDefault -> stringResource(R.string.player_core_global_badge)
                                    else -> ""
                                }
                                if (tag.isNotBlank()) {
                                    Text(
                                        text = tag,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isCurrent) cs.primary else cs.onSurfaceVariant,
                                    )
                                }
                            }
                            Text(
                                text = stringResource(descRes),
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.onSurfaceVariant,
                            )
                        }
                    }
                }
            },
            confirmButton = {
                LiquidGlassDialogButton(
                    text = stringResource(R.string.action_close),
                    primary = true,
                    onClick = { showTempCoreDialog = false },
                )
            },
        )
    }

    // ==================== 4. 分享与直链下载弹窗卡片面板 ====================
    if (showShareDialog && detail != null) {
        val d = detail!!
        val shareStreams = downloadableStreams.ifEmpty { activeStreams }
        var shareStreamIdx by remember(showShareDialog, selectedStream) {
            mutableIntStateOf(
                shareStreams.indexOfFirst { it.url == selectedStream?.url }.coerceAtLeast(0),
            )
        }
        val chosenShareStream = shareStreams.getOrNull(shareStreamIdx) ?: selectedStream
        val officialUrl = d.webPageUrl.ifBlank { "${network.currentBaseUrl().trimEnd('/')}/watch?v=${d.videoCode}" }
        val directUrl = chosenShareStream?.url?.let { network.rewriteMediaCdn(it) }.orEmpty()

        LiquidGlassDialog(
            onDismissRequest = { showShareDialog = false },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = GlassIcons.Share,
                        contentDescription = null,
                        tint = cs.primary,
                        modifier = Modifier.size(22.dp),
                    )
                    Text(
                        text = stringResource(R.string.player_share_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = cs.onSurface,
                    )
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // 官方原页链接区
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = stringResource(R.string.player_share_official_label),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = cs.onSurface,
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(cs.surfaceVariant.copy(alpha = 0.55f))
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                        ) {
                            Text(
                                text = officialUrl,
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            LiquidGlassChip(
                                text = stringResource(R.string.player_share_copy_official),
                                selected = false,
                                backdrop = null,
                                compact = true,
                                leadingIcon = GlassIcons.Copy,
                                onClick = {
                                    copyTextToClipboard(
                                        "official_url",
                                        officialUrl,
                                        context.getString(R.string.player_share_official_copied),
                                    )
                                },
                            )
                            LiquidGlassChip(
                                text = stringResource(R.string.player_share_system),
                                selected = false,
                                backdrop = null,
                                compact = true,
                                leadingIcon = GlassIcons.Share,
                                onClick = { shareTextLink(d.title, "${d.title}\n$officialUrl") },
                            )
                        }
                    }

                    HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.45f))

                    // 视频直链区（支持复制直链与外置下载器拉起下载）
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = stringResource(R.string.player_share_direct_label),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = cs.onSurface,
                        )
                        if (shareStreams.size > 1) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                shareStreams.forEachIndexed { idx, s ->
                                    LiquidGlassChip(
                                        text = s.quality,
                                        selected = idx == shareStreamIdx,
                                        backdrop = null,
                                        compact = true,
                                        onClick = { shareStreamIdx = idx },
                                    )
                                }
                            }
                        }
                        if (directUrl.isNotBlank()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(cs.surfaceVariant.copy(alpha = 0.55f))
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                            ) {
                                Text(
                                    text = directUrl,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = cs.primary,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Text(
                                text = stringResource(R.string.player_share_direct_hint),
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.onSurfaceVariant,
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                LiquidGlassChip(
                                    text = stringResource(R.string.player_share_copy_direct),
                                    selected = true,
                                    backdrop = null,
                                    compact = true,
                                    leadingIcon = GlassIcons.Copy,
                                    onClick = {
                                        copyTextToClipboard(
                                            "direct_url",
                                            directUrl,
                                            context.getString(R.string.toast_direct_url_copied),
                                        )
                                    },
                                )
                                LiquidGlassChip(
                                    text = stringResource(R.string.player_share_ext_downloader),
                                    selected = false,
                                    backdrop = null,
                                    compact = true,
                                    leadingIcon = GlassIcons.Download,
                                    onClick = { openUrlInExternalDownloader(directUrl, d.title) },
                                )
                                LiquidGlassChip(
                                    text = stringResource(R.string.player_share_system),
                                    selected = false,
                                    backdrop = null,
                                    compact = true,
                                    leadingIcon = GlassIcons.Share,
                                    onClick = { shareTextLink(d.title, directUrl) },
                                )
                            }
                        } else {
                            Text(
                                text = stringResource(R.string.player_share_no_direct),
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.onSurfaceVariant,
                            )
                        }
                    }
                }
            },
            confirmButton = {
                LiquidGlassDialogButton(
                    text = stringResource(R.string.action_close),
                    primary = true,
                    onClick = { showShareDialog = false },
                )
            },
        )
    }

    // 加入官方播放列表液态玻璃弹窗
    if (showPlaylistDialog && detail != null) {
        val d = detail!!
        LiquidGlassDialog(
            onDismissRequest = { showPlaylistDialog = false },
            title = {
                Text(
                    text = stringResource(R.string.video_add_playlist),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = cs.onSurface,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (playlistOptions.isEmpty()) {
                        Text(
                            text = stringResource(R.string.library_online_empty),
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                        )
                    } else {
                        playlistOptions.forEach { pl ->
                            LiquidGlassChip(
                                text = pl.title,
                                selected = pl.isChecked,
                                backdrop = null,
                                leadingIcon = if (pl.isChecked) GlassIcons.Check else GlassIcons.Playlist,
                                modifier = Modifier.fillMaxWidth(),
                                onClick = {
                                    val nextChecked = !pl.isChecked
                                    scope.launch {
                                        network.toggleSaveToList(d.videoCode, pl.listCode, nextChecked, d.csrfToken)
                                            .onSuccess {
                                                playlistOptions = playlistOptions.map {
                                                    if (it.listCode == pl.listCode) it.copy(isChecked = nextChecked) else it
                                                }
                                                Toast.makeText(
                                                    context,
                                                    context.getString(
                                                        if (nextChecked) R.string.toast_playlist_added else R.string.toast_playlist_removed,
                                                    ),
                                                    Toast.LENGTH_SHORT,
                                                ).show()
                                            }
                                            .onFailure {
                                                Toast.makeText(
                                                    context,
                                                    context.getString(R.string.toast_login_required),
                                                    Toast.LENGTH_SHORT,
                                                ).show()
                                            }
                                    }
                                },
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = newPlaylistName,
                            onValueChange = { newPlaylistName = it },
                            placeholder = { Text(stringResource(R.string.playlist_create_hint)) },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        LiquidGlassIconButton(
                            icon = GlassIcons.Add,
                            contentDescription = stringResource(R.string.playlist_create_btn),
                            backdrop = null,
                            size = 46.dp,
                            highlighted = true,
                            onClick = {
                                val title = newPlaylistName.trim()
                                if (title.isBlank()) return@LiquidGlassIconButton
                                scope.launch {
                                    network.createPlaylistAndAdd(d.videoCode, title, d.csrfToken)
                                        .onSuccess {
                                            newPlaylistName = ""
                                            Toast.makeText(
                                                context,
                                                context.getString(R.string.toast_playlist_created),
                                                Toast.LENGTH_SHORT,
                                            ).show()
                                            showPlaylistDialog = false
                                        }
                                        .onFailure {
                                            Toast.makeText(
                                                context,
                                                context.getString(R.string.toast_login_required),
                                                Toast.LENGTH_SHORT,
                                            ).show()
                                        }
                                }
                            },
                        )
                    }
                }
            },
            confirmButton = {
                LiquidGlassDialogButton(
                    text = stringResource(R.string.action_close),
                    primary = true,
                    onClick = { showPlaylistDialog = false },
                )
            },
        )
    }

    // 分辨率选择液态玻璃下载弹窗
    if (showDownloadDialog && detail != null) {
        val d = detail!!
        val dirDisplay = storageSettings.downloadDirLabel.ifBlank { stringResource(R.string.download_default_dir) }
        LiquidGlassDialog(
            onDismissRequest = { showDownloadDialog = false },
            title = {
                Text(
                    text = stringResource(R.string.download_dialog_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = cs.onSurface,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.download_save_to, dirDisplay),
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant,
                    )
                    Text(
                        text = stringResource(R.string.download_select_quality_hint),
                        style = MaterialTheme.typography.labelMedium,
                        color = cs.onSurface,
                    )
                    downloadableStreams.forEach { stream ->
                        val fmtLabel = if (VideoDownloader.isHlsStream(stream.url)) "HLS · TS" else "MP4"
                        LiquidGlassChip(
                            text = "${stream.quality}  •  $fmtLabel",
                            selected = selectedStream?.url == stream.url,
                            backdrop = null,
                            modifier = Modifier.fillMaxWidth(),
                            onLongClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                cm?.setPrimaryClip(ClipData.newPlainText("direct_stream_url", stream.url))
                                Toast.makeText(
                                    context,
                                    context.getString(R.string.toast_stream_link_copied, stream.quality),
                                    Toast.LENGTH_SHORT,
                                ).show()
                            },
                            onClick = {
                                downloader.startDownload(
                                    videoCode = d.videoCode,
                                    title = d.title,
                                    coverUrl = d.coverUrl,
                                    stream = stream,
                                )
                                Toast.makeText(
                                    context,
                                    context.getString(R.string.download_started, stream.quality),
                                    Toast.LENGTH_SHORT,
                                ).show()
                                showDownloadDialog = false
                            },
                        )
                    }
                }
            },
            confirmButton = {
                LiquidGlassDialogButton(
                    text = stringResource(R.string.action_cancel),
                    onClick = { showDownloadDialog = false },
                )
            },
        )
    }

    // 竖屏/平板分栏模式下：Anime4K / 补帧 / 布局 / 画质 / 倍速采用宽敞清晰的液态玻璃弹窗，选中即自动收起且异步执行零掉帧
    if (!isFullscreen && activeDrawer != PlayerDrawer.NONE) {
        val dialogTitle = when (activeDrawer) {
            PlayerDrawer.ANIME4K -> stringResource(R.string.player_anime4k_live)
            PlayerDrawer.FRAME_SYNC -> stringResource(R.string.player_frame_sync_title)
            PlayerDrawer.LAYOUT -> stringResource(R.string.player_layout_title)
            PlayerDrawer.QUALITY -> stringResource(R.string.player_quality)
            PlayerDrawer.SPEED -> stringResource(R.string.player_speed)
            PlayerDrawer.NONE -> ""
        }
        LiquidGlassDialog(
            onDismissRequest = { activeDrawer = PlayerDrawer.NONE },
            title = {
                Text(
                    text = dialogTitle,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = cs.onSurface,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    when (activeDrawer) {
                        PlayerDrawer.ANIME4K -> {
                            Text(
                                text = stringResource(R.string.player_anime4k_live_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant,
                            )
                            pluginState.presets.forEach { preset ->
                                val selected = preset.id == pluginState.activePresetId
                                LiquidGlassChip(
                                    text = "${stringResource(anime4kPresetLabelRes(preset.id))}  [${preset.badge}]",
                                    selected = selected,
                                    backdrop = null,
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = {
                                        activeDrawer = PlayerDrawer.NONE
                                        scope.launch {
                                            withContext(Dispatchers.IO) {
                                                anime4kManager.selectPreset(preset.id)
                                            }
                                            engine.injectCurrentAnime4KShaders()
                                        }
                                    },
                                )
                            }
                            LiquidGlassChip(
                                text = stringResource(R.string.player_manage_plugins),
                                selected = false,
                                leadingIcon = GlassIcons.Settings,
                                backdrop = null,
                                modifier = Modifier.fillMaxWidth(),
                                onClick = {
                                    activeDrawer = PlayerDrawer.NONE
                                    onOpenPluginSettings()
                                },
                            )
                        }
                        PlayerDrawer.FRAME_SYNC -> {
                            Text(
                                text = stringResource(R.string.settings_frame_sync_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant,
                            )
                            FrameSyncMode.entries.forEach { mode ->
                                LiquidGlassChip(
                                    text = stringResource(frameSyncFullLabelRes(mode)),
                                    selected = playerSettings.frameSyncEnum == mode,
                                    backdrop = null,
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = {
                                        activeDrawer = PlayerDrawer.NONE
                                        prefs.updatePlayerSettings { it.copy(frameSyncMode = mode.id) }
                                        engine.applyFrameSyncMode(mode)
                                    },
                                )
                            }
                        }
                        PlayerDrawer.LAYOUT -> {
                            VideoLayoutMode.entries.forEach { mode ->
                                LiquidGlassChip(
                                    text = stringResource(videoLayoutLabelRes(mode)),
                                    selected = playerSettings.layoutEnum == mode,
                                    backdrop = null,
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = {
                                        prefs.updatePlayerSettings { it.copy(videoLayoutMode = mode.id) }
                                        engine.setLayoutMode(mode)
                                        activeDrawer = PlayerDrawer.NONE
                                    },
                                )
                            }
                        }
                        PlayerDrawer.QUALITY -> {
                            activeStreams.forEach { stream ->
                                LiquidGlassChip(
                                    text = stream.quality,
                                    selected = selectedStream?.url == stream.url,
                                    backdrop = null,
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = {
                                        selectedStream = stream
                                        activeDrawer = PlayerDrawer.NONE
                                        prepareOnlineStream(stream, startPositionMs = playerState.positionMs)
                                    },
                                )
                            }
                        }
                        PlayerDrawer.SPEED -> {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                SPEED_OPTIONS.forEach { spd ->
                                    LiquidGlassChip(
                                        text = "${spd}x",
                                        selected = playerState.speed == spd,
                                        backdrop = null,
                                        onClick = {
                                            engine.setSpeed(spd)
                                            activeDrawer = PlayerDrawer.NONE
                                        },
                                    )
                                }
                            }
                        }
                        PlayerDrawer.NONE -> Unit
                    }
                }
            },
            confirmButton = {
                LiquidGlassDialogButton(
                    text = stringResource(R.string.action_close),
                    onClick = { activeDrawer = PlayerDrawer.NONE },
                )
            },
        )
    }
}

/**
 * 极简超通透播放器 HUD：
 * 全部控件采用轻盈通透的无雾化暗透玻璃，严格按响应优先级显隐（杜绝与缓冲圈/手势胶囊/错误卡重叠），
 * 右上角自动按站点+内核能力显隐 Anime4K 按钮并在其右侧提供画面布局切换，进度条上方支持「还原默认尺寸」与全屏横竖屏切换。
 */
@Composable
private fun PlayerLiquidGlassHud(
    title: String,
    activeCore: PlayerCore,
    playerState: PlayerState,
    activeQuality: String,
    netSpeedText: String,
    showAnime4KButton: Boolean,
    activeAnime4KBadge: String,
    showFrameSyncButton: Boolean,
    activeFrameSyncLabel: String,
    frameSyncActive: Boolean,
    activeLayoutLabel: String,
    injectedCount: Int,
    isFullscreen: Boolean,
    isLocked: Boolean,
    suppressCenterControls: Boolean,
    isZoomedOrPanned: Boolean,
    zoomPercent: Int,
    onResetZoom: () -> Unit,
    onScreenshot: () -> Unit,
    onBack: () -> Unit,
    onToggleLock: () -> Unit,
    onTogglePlay: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekRelative: (Long) -> Unit,
    onToggleFullscreen: () -> Unit,
    onToggleOrientation: () -> Unit,
    onEnterPip: () -> Unit,
    onOpenAnime4K: () -> Unit,
    onOpenFrameSync: () -> Unit,
    onOpenLayout: () -> Unit,
    onOpenQuality: () -> Unit,
    onOpenSpeed: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }

    val duration = playerState.durationMs.coerceAtLeast(1L)
    val currentFraction = if (isDragging) {
        dragFraction
    } else {
        (playerState.positionMs.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
    }

    val cutoutSafeModifier = if (isFullscreen) Modifier.displayCutoutPadding() else Modifier
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0.0f to Color(0x30000000),
                    0.20f to Color.Transparent,
                    0.78f to Color.Transparent,
                    1.0f to Color(0x3D000000),
                ),
            )
            .then(cutoutSafeModifier)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        if (isLocked) {
            PlayerGlassCircleButton(
                icon = GlassIcons.Lock,
                contentDescription = "Unlock",
                onClick = onToggleLock,
                size = 42.dp,
                tint = cs.primary,
                modifier = Modifier.align(Alignment.CenterEnd),
            )
            return@Box
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PlayerGlassCircleButton(
                    icon = GlassIcons.Back,
                    contentDescription = stringResource(R.string.action_back),
                    onClick = onBack,
                    size = 38.dp,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(Modifier.width(6.dp))

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Anime4K 按钮左侧：当前网络实时上行·下行速度胶囊
                PlayerGlassPill(onClick = null) {
                    Text(
                        text = netSpeedText,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.92f),
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                    )
                }

                if (showAnime4KButton) {
                    PlayerGlassPill(
                        highlighted = injectedCount > 0,
                        onClick = onOpenAnime4K,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = GlassIcons.Sparkles,
                                contentDescription = null,
                                tint = if (injectedCount > 0) cs.primary else Color.White,
                                modifier = Modifier.size(13.dp),
                            )
                            Spacer(Modifier.width(3.dp))
                            Text(
                                text = "A4K·$activeAnime4KBadge",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                            )
                        }
                    }
                }

                // Anime4K 按钮旁：实时插帧 / 帧率同步调节按钮
                if (showFrameSyncButton) {
                    PlayerGlassPill(
                        highlighted = frameSyncActive,
                        onClick = onOpenFrameSync,
                    ) {
                        Text(
                            text = activeFrameSyncLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (frameSyncActive) cs.primary else Color.White,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                        )
                    }
                }

                // 仅全屏模式显示画面布局（适应 / 裁切 / 填充 / 16:9 / 4:3），非全屏自动隐藏保持顶栏简洁
                if (isFullscreen) {
                    PlayerGlassPill(onClick = onOpenLayout) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = GlassIcons.AspectRatio,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(13.dp),
                            )
                            Spacer(Modifier.width(3.dp))
                            Text(
                                text = activeLayoutLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                            )
                        }
                    }
                }

                PlayerGlassPill(onClick = onOpenQuality) {
                    Text(
                        text = activeQuality,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }

                PlayerGlassPill(onClick = onOpenSpeed) {
                    Text(
                        text = "${playerState.speed}x",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                    )
                }
            }
        }

        // 高优先级组件（报错卡/手势调节胶囊）显示时自动隐藏中央播控，直到高优先级组件消退后再浮现
        androidx.compose.animation.AnimatedVisibility(
            visible = !suppressCenterControls,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center),
        ) {
            if (playerState.isPreparing || playerState.isBuffering) {
                PlayerGlassPill(onClick = null) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = stringResource(
                                if (playerState.isPreparing) preparingLabelRes(activeCore) else R.string.player_buffering,
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                        )
                    }
                }
            } else {
                val playIconPulse = rememberJellyPulseScale(playerState.isPlaying)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PlayerGlassCircleButton(
                        icon = GlassIcons.Replay10,
                        contentDescription = "-10s",
                        onClick = { onSeekRelative(-10_000L) },
                        size = 44.dp,
                    )

                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .jellyClickable(isGlassExpand = true, clipShape = CircleShape, onClick = onTogglePlay)
                            .clip(CircleShape)
                            .background(Color(0x2E000000))
                            .border(0.9.dp, Color.White.copy(alpha = 0.34f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (playerState.isPlaying) GlassIcons.Pause else GlassIcons.Play,
                            contentDescription = "Play/Pause",
                            tint = Color.White,
                            modifier = Modifier
                                .size(26.dp)
                                .graphicsLayer {
                                    scaleX = playIconPulse
                                    scaleY = playIconPulse
                                },
                        )
                    }

                    PlayerGlassCircleButton(
                        icon = GlassIcons.Forward10,
                        contentDescription = "+10s",
                        onClick = { onSeekRelative(10_000L) },
                        size = 44.dp,
                    )
                }
            }
        }

        // 右侧控制栏（已移至右侧并适配挖孔屏安全距边 displayCutoutPadding，彻底避免摄像头遮挡）
        Column(
            modifier = Modifier.align(Alignment.CenterEnd),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PlayerGlassCircleButton(
                icon = GlassIcons.Camera,
                contentDescription = stringResource(R.string.player_screenshot),
                onClick = onScreenshot,
                size = 38.dp,
            )
            if (isFullscreen) {
                PlayerGlassCircleButton(
                    icon = GlassIcons.Unlock,
                    contentDescription = "Lock",
                    onClick = onToggleLock,
                    size = 38.dp,
                )
                PlayerGlassCircleButton(
                    icon = GlassIcons.ScreenRotate,
                    contentDescription = stringResource(R.string.player_toggle_orientation),
                    onClick = onToggleOrientation,
                    size = 38.dp,
                )
            }
            // 小窗画中画按钮：紧贴旋转屏幕按钮正下方，全屏与非全屏均支持一键开启悬浮小窗
            PlayerGlassCircleButton(
                icon = GlassIcons.PictureInPicture,
                contentDescription = stringResource(R.string.player_pip_mode),
                onClick = onEnterPip,
                size = 38.dp,
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            // 双指缩放/平移后，在进度条上方展示统一液态玻璃「还原默认尺寸」胶囊按钮
            androidx.compose.animation.AnimatedVisibility(
                visible = isZoomedOrPanned && !isDragging,
                enter = fadeIn() + scaleIn(initialScale = 0.85f, animationSpec = LiquidSprings.JellyBounce),
                exit = fadeOut() + scaleOut(targetScale = 0.88f),
            ) {
                PlayerGlassPill(highlighted = true, onClick = onResetZoom) {
                    Text(
                        text = stringResource(R.string.player_reset_zoom_fmt, zoomPercent),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    )
                }
            }

            // 拖动进度条时，上方弹出轻盈透明时间气泡
            androidx.compose.animation.AnimatedVisibility(
                visible = isDragging,
                enter = fadeIn() + scaleIn(initialScale = 0.85f, animationSpec = LiquidSprings.JellyBounce),
                exit = fadeOut() + scaleOut(targetScale = 0.88f),
            ) {
                PlayerGlassPill(highlighted = true, onClick = null) {
                    Text(
                        text = "${formatTimeMs((dragFraction * duration).toLong())} / ${formatTimeMs(duration)}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    )
                }
            }

            PlayerGlassPill(
                modifier = Modifier.fillMaxWidth(),
                onClick = null,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = formatTimeMs(if (isDragging) (dragFraction * duration).toLong() else playerState.positionMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                    )
                    LiquidPlayerProgressBar(
                        progress = currentFraction,
                        bufferedFraction = (playerState.bufferedPercent / 100f).coerceIn(0f, 1f),
                        isDragging = isDragging,
                        accentColor = cs.primary,
                        onScrub = { frac ->
                            isDragging = true
                            dragFraction = frac
                        },
                        onScrubEnd = { frac ->
                            isDragging = false
                            onSeekTo((frac * duration).toLong())
                        },
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 10.dp)
                            .height(26.dp),
                    )
                    Text(
                        text = formatTimeMs(playerState.durationMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.85f),
                    )
                    Spacer(Modifier.width(8.dp))
                    PlayerGlassCircleButton(
                        icon = if (isFullscreen) GlassIcons.FullscreenExit else GlassIcons.Fullscreen,
                        contentDescription = "Fullscreen",
                        onClick = onToggleFullscreen,
                        size = 34.dp,
                        iconSize = 18.dp,
                    )
                }
            }
        }
    }
}

/**
 * 动态液态玻璃视频进度条：
 * - 平时保持纤细通透（3.5dp），缓冲轨与莫奈渐变进度轨清晰分明；
 * - 触摸/拖动时轨道与玻璃水滴滑块弹性膨大并绽放微光环，点击与滑动均可丝滑跳播。
 */
@Composable
private fun LiquidPlayerProgressBar(
    progress: Float,
    bufferedFraction: Float,
    isDragging: Boolean,
    accentColor: Color,
    onScrub: (Float) -> Unit,
    onScrubEnd: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val trackHeight by animateDpAsState(
        targetValue = if (isDragging) 6.5.dp else 3.6.dp,
        animationSpec = spring(dampingRatio = 0.52f, stiffness = 420f),
        label = "bar_h",
    )
    val thumbRadius by animateDpAsState(
        targetValue = if (isDragging) 8.5.dp else 5.2.dp,
        animationSpec = spring(dampingRatio = 0.52f, stiffness = 420f),
        label = "thumb_r",
    )
    val glowAlpha by animateFloatAsState(
        targetValue = if (isDragging) 0.42f else 0.14f,
        animationSpec = spring(stiffness = 400f),
        label = "thumb_glow",
    )
    var latestDragFrac by remember { mutableFloatStateOf(progress) }

    Box(
        modifier = modifier
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val frac = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    onScrubEnd(frac)
                }
            }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { offset ->
                        latestDragFrac = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        onScrub(latestDragFrac)
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        latestDragFrac = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        onScrub(latestDragFrac)
                    },
                    onDragEnd = { onScrubEnd(latestDragFrac) },
                    onDragCancel = { onScrubEnd(latestDragFrac) },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width.coerceAtLeast(1f)
            val cy = size.height / 2f
            val th = trackHeight.toPx()
            val cr = CornerRadius(th / 2f, th / 2f)
            val topY = cy - th / 2f

            // 1. 底层轨道
            drawRoundRect(
                color = Color.White.copy(alpha = 0.22f),
                topLeft = Offset(0f, topY),
                size = Size(w, th),
                cornerRadius = cr,
            )

            // 2. 缓冲轨道
            val bufW = (w * bufferedFraction.coerceIn(0f, 1f)).coerceAtLeast(0f)
            if (bufW > 0f) {
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.36f),
                    topLeft = Offset(0f, topY),
                    size = Size(bufW, th),
                    cornerRadius = cr,
                )
            }

            // 3. 莫奈流光进度轨道
            val activeW = (w * progress.coerceIn(0f, 1f)).coerceAtLeast(0f)
            if (activeW > 0f) {
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(accentColor, Color.White),
                        startX = 0f,
                        endX = activeW.coerceAtLeast(1f),
                    ),
                    topLeft = Offset(0f, topY),
                    size = Size(activeW, th),
                    cornerRadius = cr,
                )
            }

            // 4. 液态玻璃水滴滑块 + 外环光晕
            val tr = thumbRadius.toPx()
            val cx = activeW.coerceIn(tr, (w - tr).coerceAtLeast(tr))
            drawCircle(
                color = accentColor.copy(alpha = glowAlpha),
                radius = tr * 1.9f,
                center = Offset(cx, cy),
            )
            drawCircle(
                color = Color.White,
                radius = tr,
                center = Offset(cx, cy),
            )
            drawCircle(
                color = accentColor.copy(alpha = 0.72f),
                radius = tr * 0.42f,
                center = Offset(cx, cy),
            )
        }
    }
}

@Composable
private fun PlayerGlassCircleButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    size: androidx.compose.ui.unit.Dp = 42.dp,
    iconSize: androidx.compose.ui.unit.Dp = 21.dp,
    tint: Color = Color.White,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(size)
            .jellyClickable(isGlassExpand = true, clipShape = CircleShape, onClick = onClick)
            .clip(CircleShape)
            .background(Color(0x28000000))
            .border(0.8.dp, Color.White.copy(alpha = 0.28f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(iconSize),
        )
    }
}

@Composable
private fun PlayerGlassPill(
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val clickMod = if (onClick != null) {
        Modifier.jellyClickable(isGlassExpand = true, clipShape = CircleShape, onClick = onClick)
    } else {
        Modifier
    }
    Box(
        modifier = modifier
            .then(clickMod)
            .clip(CircleShape)
            .background(Color(0x28000000))
            .border(
                width = 0.8.dp,
                color = if (highlighted) cs.primary.copy(alpha = 0.70f) else Color.White.copy(alpha = 0.28f),
                shape = CircleShape,
            ),
        contentAlignment = Alignment.Center,
        content = content,
    )
}

private fun formatTimeMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600
    val m = (totalSec % 3600) / 60
    val s = totalSec % 60
    return if (h > 0) {
        String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    } else {
        String.format(Locale.US, "%02d:%02d", m, s)
    }
}

private fun formatNetSpeedCompact(bytesPerSec: Long): String {
    val safe = bytesPerSec.coerceAtLeast(0L)
    return when {
        safe >= 1024L * 1024L -> String.format(Locale.US, "%.1fM", safe / (1024.0 * 1024.0))
        safe >= 1024L -> "${safe / 1024L}K"
        else -> "${safe}B"
    }
}

private fun saveBitmapToGallery(context: Context, fileName: String, bitmap: Bitmap): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/HaniFlow")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return false
        try {
            resolver.openOutputStream(uri)?.use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                out.flush()
            } ?: return false
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            true
        } catch (_: Exception) {
            runCatching { resolver.delete(uri, null, null) }
            false
        }
    } else {
        @Suppress("DEPRECATION")
        val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "HaniFlow")
        dir.mkdirs()
        val outFile = File(dir, fileName)
        FileOutputStream(outFile).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            out.flush()
        }
        true
    }
}

private fun savePngBytesToGallery(context: Context, fileName: String, bytes: ByteArray): Boolean {
    if (bytes.isEmpty()) return false
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/HaniFlow")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return false
        try {
            resolver.openOutputStream(uri)?.use { out ->
                out.write(bytes)
                out.flush()
            } ?: return false
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            true
        } catch (_: Exception) {
            runCatching { resolver.delete(uri, null, null) }
            false
        }
    } else {
        @Suppress("DEPRECATION")
        val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "HaniFlow")
        dir.mkdirs()
        val outFile = File(dir, fileName)
        FileOutputStream(outFile).use { out ->
            out.write(bytes)
            out.flush()
        }
        true
    }
}
