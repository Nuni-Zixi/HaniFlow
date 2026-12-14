package com.haniglass.app.ui.screens

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.widget.Toast
import androidx.core.net.toUri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import coil.compose.AsyncImage
import com.haniglass.app.R
import com.haniglass.app.data.AppPrefs
import com.haniglass.app.data.HanimeNetwork
import com.haniglass.app.data.UserPlaylist
import com.haniglass.app.data.VideoArtist
import com.haniglass.app.data.VideoComment
import com.haniglass.app.data.VideoDetail
import com.haniglass.app.data.VideoDownloader
import com.haniglass.app.data.VideoItem
import com.haniglass.app.data.VideoStream
import com.haniglass.app.data.WatchPlaylistOption
import com.haniglass.app.player.Anime4KPluginManager
import com.haniglass.app.player.MpvPlayerEngine
import com.haniglass.app.player.PlayerState
import com.haniglass.app.player.rememberMovableMpvSurface
import com.haniglass.app.ui.components.GlassErrorPanel
import com.haniglass.app.ui.components.GlassLoadingBox
import com.haniglass.app.ui.components.GlassVideoCard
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
import com.haniglass.app.ui.glass.MonetGlassCanvas
import com.haniglass.app.ui.glass.jellyClickable
import com.haniglass.app.ui.glass.jellyClickable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs

data class VideoLaunchTarget(
    val videoCode: String,
    val localUri: String? = null,
    val localTitle: String? = null,
)

private val SPEED_OPTIONS = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f, 3.0f)

private enum class PlayerDrawer { NONE, ANIME4K, QUALITY, SPEED }
private enum class DragMode { NONE, SEEK, BRIGHTNESS, VOLUME }

fun anime4kPresetLabelRes(presetId: String): Int = when (presetId) {
    "off" -> R.string.a4k_preset_off_name
    "ultralite" -> R.string.a4k_preset_eco_name
    "lite" -> R.string.a4k_preset_lite_name
    "quality" -> R.string.a4k_preset_hq_name
    else -> R.string.a4k_preset_custom_name
}

fun anime4kPresetDescRes(presetId: String): Int = when (presetId) {
    "off" -> R.string.a4k_preset_off_desc
    "ultralite" -> R.string.a4k_preset_eco_desc
    "lite" -> R.string.a4k_preset_lite_desc
    "quality" -> R.string.a4k_preset_hq_desc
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

    val engine = remember(launchTarget) { MpvPlayerEngine(context, prefs, anime4kManager) }
    val playerState by engine.state.collectAsState()
    val pluginState by anime4kManager.state.collectAsState()
    val playerSettings by prefs.playerSettings.collectAsState()
    val storageSettings by prefs.storageSettings.collectAsState()
    val activeSite by prefs.activeSite.collectAsState()
    val favorites by prefs.favorites.collectAsState()
    val movableSurface = rememberMovableMpvSurface(engine)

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

    // 手势交互反馈（双击暂停/快进、长按倍速、左右拖进度、左亮度、右音量）
    var gestureHudText by remember { mutableStateOf<String?>(null) }
    var gestureHudSeq by remember { mutableIntStateOf(0) }
    var isLongPressBoosting by remember { mutableStateOf(false) }
    var preBoostSpeed by remember { mutableFloatStateOf(1.0f) }

    var selectedInfoTab by remember(launchTarget) { mutableIntStateOf(0) }
    var comments by remember(launchTarget) { mutableStateOf<List<VideoComment>>(emptyList()) }
    var commentsHasMore by remember(launchTarget) { mutableStateOf(false) }
    var commentsNextOffset by remember(launchTarget) { mutableStateOf<Int?>(null) }
    var commentsLoaded by remember(launchTarget) { mutableStateOf(false) }
    var commentsLoadingMore by remember(launchTarget) { mutableStateOf(false) }

    DisposableEffect(isFullscreen) {
        if (activity != null) {
            val controller = WindowCompat.getInsetsController(activity.window, activity.window.decorView)
            if (isFullscreen) {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                controller.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                controller.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose {}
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
                        engine.prepare(chosen.url, network.mediaHeaders(), startPositionMs = resumeMs)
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

    // 图集模式（如 HentaiClub）：直接呈现液态玻璃高清图集阅读器
    val galleryImages = detail?.galleryImages.orEmpty()
    if (!isLocalPlayback && galleryImages.isNotEmpty() && detail != null) {
        val d = detail!!
        val isFav = favorites.any { it.videoCode == d.videoCode }
        Box(modifier = Modifier.fillMaxSize()) {
            MonetGlassCanvas(modifier = Modifier.fillMaxSize())
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 112.dp, bottom = 36.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item(key = "gallery_info") {
                    LiquidGlassSurface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        shape = RoundedCornerShape(22.dp),
                        backdrop = null,
                        elevated = false,
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = d.title,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = cs.onSurface,
                                    modifier = Modifier
                                        .weight(1f)
                                        .jellyClickable(isGlassExpand = false) { copyTitleToClipboard(d.title) },
                                )
                                Spacer(Modifier.width(10.dp))
                                LiquidGlassIconButton(
                                    icon = if (isFav) GlassIcons.HeartFilled else GlassIcons.Heart,
                                    contentDescription = stringResource(R.string.video_favorite),
                                    highlighted = isFav,
                                    backdrop = null,
                                    size = 44.dp,
                                    onClick = {
                                        prefs.toggleFavorite(
                                            VideoItem(
                                                videoCode = d.videoCode,
                                                title = d.title,
                                                coverUrl = d.coverUrl,
                                                duration = "${galleryImages.size}P",
                                            ),
                                        )
                                    },
                                )
                            }
                            Text(
                                text = d.introduction.orEmpty(),
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.primary,
                            )
                        }
                    }
                }
                items(galleryImages.size, key = { "gimg_$it" }) { idx ->
                    val imgUrl = galleryImages[idx]
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(cs.surfaceVariant),
                    ) {
                        AsyncImage(
                            model = imgUrl,
                            contentDescription = "${d.title} #${idx + 1}",
                            contentScale = ContentScale.FillWidth,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(8.dp)
                                .clip(CircleShape)
                                .background(Color(0x88000000))
                                .padding(horizontal = 9.dp, vertical = 3.dp),
                        ) {
                            Text(
                                text = "${idx + 1} / ${galleryImages.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                            )
                        }
                    }
                }
            }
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
                    backdrop = null,
                    size = 48.dp,
                )
                LiquidGlassCapsule(
                    modifier = Modifier.weight(1f),
                    backdrop = null,
                    elevated = true,
                ) {
                    Text(
                        text = "${activeSite.displayName} · ${galleryImages.size}P",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = cs.onSurface,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    )
                }
            }
        }
        return
    }

    val playerModifier = if (isFullscreen) {
        Modifier.fillMaxSize()
    } else {
        Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .aspectRatio(16f / 9f)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        MonetGlassCanvas(modifier = Modifier.fillMaxSize())

        Column(modifier = Modifier.fillMaxSize()) {
            // 播放器主区域（完整手势：单击 HUD、双击中暂停/左右±10s、长按2x/3x加速、横滑进度、左亮度、右音量）
            var dragMode by remember { mutableStateOf(DragMode.NONE) }
            var dragStartPosMs by remember { mutableLongStateOf(0L) }
            var dragTargetPosMs by remember { mutableLongStateOf(0L) }
            var dragAccumX by remember { mutableFloatStateOf(0f) }
            var dragAccumY by remember { mutableFloatStateOf(0f) }
            var dragStartBrightness by remember { mutableFloatStateOf(0.5f) }
            var dragStartVolume by remember { mutableFloatStateOf(0.5f) }

            Box(
                modifier = playerModifier
                    .background(Color.Black)
                    .pointerInput(isLocked, playerSettings.longPressSpeed) {
                        detectTapGestures(
                            onTap = {
                                if (activeDrawer != PlayerDrawer.NONE) {
                                    activeDrawer = PlayerDrawer.NONE
                                } else {
                                    showControls = !showControls
                                }
                            },
                            onDoubleTap = { offset ->
                                if (isLocked) return@detectTapGestures
                                val w = size.width
                                when {
                                    offset.x < w * 0.30f -> {
                                        engine.seekRelative(-10_000L)
                                        gestureHudText = "-10s"
                                        gestureHudSeq++
                                    }
                                    offset.x > w * 0.70f -> {
                                        engine.seekRelative(10_000L)
                                        gestureHudText = "+10s"
                                        gestureHudSeq++
                                    }
                                    else -> {
                                        val nowPlaying = engine.togglePlayPause()
                                        gestureHudText = context.getString(
                                            if (nowPlaying) R.string.player_playing else R.string.player_paused,
                                        )
                                        gestureHudSeq++
                                    }
                                }
                            },
                            onLongPress = {
                                if (isLocked) return@detectTapGestures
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
                    .pointerInput(isLocked) {
                        detectDragGestures(
                            onDragStart = { startOffset ->
                                if (isLocked) return@detectDragGestures
                                dragMode = DragMode.NONE
                                dragAccumX = 0f
                                dragAccumY = 0f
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
                                        DragMode.SEEK
                                    } else if (change.position.x < size.width * 0.5f) {
                                        DragMode.BRIGHTNESS
                                    } else {
                                        DragMode.VOLUME
                                    }
                                }
                                when (dragMode) {
                                    DragMode.SEEK -> {
                                        val dur = engine.state.value.durationMs.coerceAtLeast(1L)
                                        val deltaMs = ((dragAccumX / size.width.coerceAtLeast(1)) * 90_000f).toLong()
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
                    },
            ) {
                movableSurface(Modifier.fillMaxSize())

                // 长按加速悬浮胶囊
                androidx.compose.animation.AnimatedVisibility(
                    visible = isLongPressBoosting,
                    enter = fadeIn() + scaleIn(initialScale = 0.8f, animationSpec = LiquidSprings.JellyBounce),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 18.dp),
                ) {
                    LiquidGlassCapsule(
                        backdrop = null,
                        tint = cs.primary.copy(alpha = 0.78f),
                    ) {
                        Text(
                            text = stringResource(R.string.player_boost_badge, playerSettings.longPressSpeed),
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
                        )
                    }
                }

                // 仅在隐藏控制栏时居中显示极简透明缓冲指示器，绝不与暂停按钮重叠遮挡画面
                if ((playerState.isPreparing || playerState.isBuffering) && !showControls) {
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
                                        if (playerState.isPreparing) R.string.player_preparing else R.string.player_buffering,
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White,
                                )
                            }
                        }
                    }
                }

                // 播放错误提示
                playerState.error?.let { pErr ->
                    Box(modifier = Modifier.align(Alignment.Center).padding(16.dp)) {
                        LiquidGlassSurface(
                            shape = RoundedCornerShape(18.dp),
                            backdrop = null,
                            elevated = true,
                            tint = Color(0xCC0A0E16),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(pErr, color = Color.White, style = MaterialTheme.typography.bodySmall)
                                Spacer(Modifier.height(8.dp))
                                LiquidGlassChip(
                                    text = stringResource(R.string.player_retry),
                                    selected = true,
                                    backdrop = null,
                                    onClick = {
                                        if (isLocalPlayback) {
                                            engine.prepare(launchTarget.localUri!!, emptyMap(), playerState.positionMs)
                                        } else {
                                            selectedStream?.let { s ->
                                                engine.prepare(s.url, network.mediaHeaders(), playerState.positionMs)
                                            }
                                        }
                                    },
                                )
                            }
                        }
                    }
                }

                // 手势中央果冻反馈胶囊（暂停/继续、±10s、拖动进度、亮度、音量）
                androidx.compose.animation.AnimatedVisibility(
                    visible = gestureHudText != null,
                    enter = fadeIn() + scaleIn(initialScale = 0.78f, animationSpec = LiquidSprings.JellyBounce),
                    exit = fadeOut() + scaleOut(targetScale = 0.88f),
                    modifier = Modifier.align(Alignment.Center),
                ) {
                    LiquidGlassCapsule(
                        backdrop = null,
                        tint = Color(0xBA0C111C),
                    ) {
                        Text(
                            text = gestureHudText.orEmpty(),
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                        )
                    }
                }

                // 播放器 HUD 播控层
                androidx.compose.animation.AnimatedVisibility(
                    visible = showControls,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    PlayerLiquidGlassHud(
                        title = detail?.title ?: launchTarget.localTitle.orEmpty(),
                        playerState = playerState,
                        activeQuality = if (isLocalPlayback) "LOCAL" else (selectedStream?.quality ?: "AUTO"),
                        activeAnime4KBadge = pluginState.activePreset.badge,
                        injectedCount = playerState.activeShaderCount,
                        isFullscreen = isFullscreen,
                        isLocked = isLocked,
                        onBack = {
                            if (isFullscreen && !isLocalPlayback) isFullscreen = false else onBack()
                        },
                        onToggleLock = { isLocked = !isLocked },
                        onTogglePlay = { engine.togglePlayPause() },
                        onSeekTo = { engine.seekTo(it) },
                        onSeekRelative = { engine.seekRelative(it) },
                        onToggleFullscreen = { isFullscreen = !isFullscreen },
                        onOpenAnime4K = { activeDrawer = PlayerDrawer.ANIME4K },
                        onOpenQuality = { if (!isLocalPlayback) activeDrawer = PlayerDrawer.QUALITY },
                        onOpenSpeed = { activeDrawer = PlayerDrawer.SPEED },
                    )
                }

                // 右侧 Anime4K / 画质 / 倍速抽屉
                androidx.compose.animation.AnimatedVisibility(
                    visible = activeDrawer != PlayerDrawer.NONE,
                    enter = slideInHorizontally(
                        animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
                    ) { it } + fadeIn(),
                    exit = slideOutHorizontally(
                        animationSpec = spring(dampingRatio = 0.85f, stiffness = 460f),
                    ) { it } + fadeOut(),
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .fillMaxHeight()
                        .padding(10.dp),
                ) {
                    LiquidGlassSurface(
                        modifier = Modifier
                            .width(248.dp)
                            .fillMaxHeight(),
                        shape = RoundedCornerShape(22.dp),
                        backdrop = null,
                        elevated = true,
                        tint = Color(0xDC0C111C),
                    ) {
                        LazyColumn(
                            contentPadding = PaddingValues(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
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
                                                color = Color.White,
                                            )
                                            LiquidGlassIconButton(
                                                icon = GlassIcons.Close,
                                                contentDescription = stringResource(R.string.action_close),
                                                onClick = { activeDrawer = PlayerDrawer.NONE },
                                                backdrop = null,
                                                size = 28.dp,
                                                forceDarkSurface = true,
                                            )
                                        }
                                        Text(
                                            text = stringResource(R.string.player_anime4k_live_desc),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White.copy(alpha = 0.72f),
                                        )
                                    }
                                    items(pluginState.presets, key = { it.id }) { preset ->
                                        val selected = preset.id == pluginState.activePresetId
                                        LiquidGlassSurface(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .jellyClickable(isGlassExpand = true) {
                                                    anime4kManager.selectPreset(preset.id)
                                                    engine.injectCurrentAnime4KShaders()
                                                },
                                            shape = RoundedCornerShape(14.dp),
                                            backdrop = null,
                                            elevated = selected,
                                            tint = if (selected) cs.primary.copy(alpha = 0.42f) else Color(0x661C2434),
                                        ) {
                                            Column(modifier = Modifier.padding(10.dp)) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                ) {
                                                    Text(
                                                        text = stringResource(anime4kPresetLabelRes(preset.id)),
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = Color.White,
                                                    )
                                                    Text(
                                                        text = preset.badge,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = cs.primary,
                                                    )
                                                }
                                                Spacer(Modifier.height(2.dp))
                                                Text(
                                                    text = stringResource(anime4kPresetDescRes(preset.id)),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Color.White.copy(alpha = 0.72f),
                                                )
                                            }
                                        }
                                    }
                                    item {
                                        LiquidGlassChip(
                                            text = stringResource(R.string.player_manage_plugins),
                                            selected = false,
                                            backdrop = null,
                                            forceDarkSurface = true,
                                            onClick = {
                                                activeDrawer = PlayerDrawer.NONE
                                                isFullscreen = false
                                                onOpenPluginSettings()
                                            },
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                }
                                PlayerDrawer.QUALITY -> {
                                    item {
                                        Text(
                                            text = stringResource(R.string.player_quality),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = Color.White,
                                        )
                                    }
                                    items(activeStreams, key = { it.quality }) { stream ->
                                        val selected = selectedStream?.url == stream.url
                                        LiquidGlassChip(
                                            text = stream.quality,
                                            selected = selected,
                                            backdrop = null,
                                            forceDarkSurface = true,
                                            onClick = {
                                                selectedStream = stream
                                                engine.prepare(
                                                    stream.url,
                                                    network.mediaHeaders(),
                                                    startPositionMs = playerState.positionMs,
                                                )
                                                activeDrawer = PlayerDrawer.NONE
                                            },
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                }
                                PlayerDrawer.SPEED -> {
                                    item {
                                        Text(
                                            text = stringResource(R.string.player_speed),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = Color.White,
                                        )
                                    }
                                    items(SPEED_OPTIONS, key = { it.toString() }) { spd ->
                                        LiquidGlassChip(
                                            text = "${spd}x",
                                            selected = playerState.speed == spd,
                                            backdrop = null,
                                            forceDarkSurface = true,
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

            // 下方视频详情、下载入口、剧集、推荐与完整评论区
            if (!isFullscreen && !isLocalPlayback) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                ) {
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
                                        Column(modifier = Modifier.padding(16.dp)) {
                                            // 可点击复制的视频标题 + 复制图标
                                            val titleInteraction = remember { MutableInteractionSource() }
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable(
                                                        interactionSource = titleInteraction,
                                                        indication = null,
                                                    ) { copyTitleToClipboard(d.title) },
                                                verticalAlignment = Alignment.Top,
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = d.title,
                                                        style = MaterialTheme.typography.titleLarge,
                                                        fontWeight = FontWeight.Bold,
                                                        color = cs.onSurface,
                                                    )
                                                    d.chineseTitle?.let { cn ->
                                                        if (cn != d.title) {
                                                            Spacer(Modifier.height(4.dp))
                                                            Text(
                                                                text = cn,
                                                                style = MaterialTheme.typography.bodySmall,
                                                                color = cs.onSurfaceVariant,
                                                            )
                                                        }
                                                    }
                                                }
                                                Spacer(Modifier.width(10.dp))
                                                LiquidGlassIconButton(
                                                    icon = GlassIcons.Copy,
                                                    contentDescription = stringResource(R.string.action_copy_title),
                                                    backdrop = null,
                                                    size = 42.dp,
                                                    iconSize = 19.dp,
                                                    onClick = { copyTitleToClipboard(d.title) },
                                                )
                                            }

                                            Spacer(Modifier.height(8.dp))
                                            val viewsFormatted = d.views?.let { stringResource(R.string.video_views_fmt, it) }
                                            val metaLine = listOfNotNull(
                                                viewsFormatted,
                                                d.uploadTime,
                                                if (playerState.videoWidth > 0) "${playerState.videoWidth}×${playerState.videoHeight}" else null,
                                                if (playerState.fps > 1.0) String.format(Locale.US, "%.1f FPS", playerState.fps) else null,
                                                playerState.activeHwdec.takeIf { it.isNotBlank() },
                                                if (playerState.activeShaderCount > 0) "A4K:${playerState.activeShaderCount}" else null,
                                            ).joinToString("  •  ")
                                            if (metaLine.isNotBlank()) {
                                                Text(
                                                    text = metaLine,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = cs.primary,
                                                )
                                            }

                                            // 标题下方视频简介（支持点击展开/收起）
                                            d.introduction?.takeIf { it.isNotBlank() }?.let { intro ->
                                                Spacer(Modifier.height(10.dp))
                                                val descInteraction = remember { MutableInteractionSource() }
                                                Column(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clip(RoundedCornerShape(14.dp))
                                                        .background(cs.surfaceVariant.copy(alpha = 0.42f))
                                                        .clickable(
                                                            interactionSource = descInteraction,
                                                            indication = null,
                                                        ) { descExpanded = !descExpanded }
                                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                                ) {
                                                    Text(
                                                        text = intro,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = cs.onSurfaceVariant,
                                                        maxLines = if (descExpanded) Int.MAX_VALUE else 3,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                    if (intro.length > 72 || intro.contains('\n')) {
                                                        Spacer(Modifier.height(4.dp))
                                                        Text(
                                                            text = stringResource(
                                                                if (descExpanded) R.string.action_collapse_desc else R.string.action_expand_desc,
                                                            ),
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = cs.primary,
                                                        )
                                                    }
                                                }
                                            }

                                            // 完整官方互动功能按钮栏：喜欢 / 稍后再看 / 加入播放列表 / 收藏 / 下载 / 超分 / 画质
                                            Spacer(Modifier.height(14.dp))
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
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

                                                if (activeStreams.isNotEmpty()) {
                                                    LiquidGlassChip(
                                                        text = stringResource(R.string.action_download),
                                                        selected = false,
                                                        backdrop = null,
                                                        leadingIcon = GlassIcons.Download,
                                                        onClick = { showDownloadDialog = true },
                                                    )
                                                }

                                                if (activeSite.supportsAnime4K) {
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
        }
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
                        text = stringResource(R.string.download_select_quality),
                        style = MaterialTheme.typography.labelMedium,
                        color = cs.onSurface,
                    )
                    activeStreams.forEach { stream ->
                        LiquidGlassChip(
                            text = "${stream.quality}  •  MP4",
                            selected = selectedStream?.url == stream.url,
                            backdrop = null,
                            modifier = Modifier.fillMaxWidth(),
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
}

/**
 * 极简超通透播放器 HUD：
 * 全部控件采用轻盈通透的无雾化暗透玻璃（不泛白、不遮挡视频画面），且缓冲圈集成在中央播放钮内零重叠。
 */
@Composable
private fun PlayerLiquidGlassHud(
    title: String,
    playerState: PlayerState,
    activeQuality: String,
    activeAnime4KBadge: String,
    injectedCount: Int,
    isFullscreen: Boolean,
    isLocked: Boolean,
    onBack: () -> Unit,
    onToggleLock: () -> Unit,
    onTogglePlay: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekRelative: (Long) -> Unit,
    onToggleFullscreen: () -> Unit,
    onOpenAnime4K: () -> Unit,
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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0.0f to Color(0x52000000),
                    0.22f to Color.Transparent,
                    0.76f to Color.Transparent,
                    1.0f to Color(0x66000000),
                ),
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        if (isLocked) {
            PlayerGlassCircleButton(
                icon = GlassIcons.Lock,
                contentDescription = "Unlock",
                onClick = onToggleLock,
                size = 42.dp,
                tint = cs.primary,
                modifier = Modifier.align(Alignment.CenterStart),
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

            Spacer(Modifier.width(8.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PlayerGlassPill(
                    highlighted = injectedCount > 0,
                    onClick = onOpenAnime4K,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = GlassIcons.Sparkles,
                            contentDescription = null,
                            tint = if (injectedCount > 0) cs.primary else Color.White,
                            modifier = Modifier.size(13.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "A4K·$activeAnime4KBadge",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                        )
                    }
                }

                PlayerGlassPill(onClick = onOpenQuality) {
                    Text(
                        text = activeQuality,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                    )
                }

                PlayerGlassPill(onClick = onOpenSpeed) {
                    Text(
                        text = "${playerState.speed}x",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            }
        }

        Row(
            modifier = Modifier.align(Alignment.Center),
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
                if (playerState.isPreparing || playerState.isBuffering) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.2.dp,
                        modifier = Modifier.size(24.dp),
                    )
                } else {
                    Icon(
                        imageVector = if (playerState.isPlaying) GlassIcons.Pause else GlassIcons.Play,
                        contentDescription = "Play/Pause",
                        tint = Color.White,
                        modifier = Modifier.size(26.dp),
                    )
                }
            }

            PlayerGlassCircleButton(
                icon = GlassIcons.Forward10,
                contentDescription = "+10s",
                onClick = { onSeekRelative(10_000L) },
                size = 44.dp,
            )
        }

        if (isFullscreen) {
            PlayerGlassCircleButton(
                icon = GlassIcons.Unlock,
                contentDescription = "Lock",
                onClick = onToggleLock,
                size = 38.dp,
                modifier = Modifier.align(Alignment.CenterStart),
            )
        }

        PlayerGlassPill(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter),
            onClick = null,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = formatTimeMs(if (isDragging) (dragFraction * duration).toLong() else playerState.positionMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                )
                Slider(
                    value = currentFraction,
                    onValueChange = {
                        isDragging = true
                        dragFraction = it
                    },
                    onValueChangeFinished = {
                        isDragging = false
                        onSeekTo((dragFraction * duration).toLong())
                    },
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = Color.White.copy(alpha = 0.92f),
                        inactiveTrackColor = Color.White.copy(alpha = 0.25f),
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 6.dp)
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
