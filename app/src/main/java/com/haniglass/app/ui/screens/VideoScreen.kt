package com.haniglass.app.ui.screens

import android.app.Activity
import android.content.pm.ActivityInfo
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import coil.compose.AsyncImage
import com.haniglass.app.R
import com.haniglass.app.data.AppPrefs
import com.haniglass.app.data.HanimeNetwork
import com.haniglass.app.data.VideoComment
import com.haniglass.app.data.VideoDetail
import com.haniglass.app.data.VideoItem
import com.haniglass.app.data.VideoStream
import com.haniglass.app.player.Anime4KPluginManager
import com.haniglass.app.player.MpvPlayerEngine
import com.haniglass.app.player.PlayerState
import com.haniglass.app.player.rememberMovableMpvSurface
import com.haniglass.app.ui.components.GlassErrorPanel
import com.haniglass.app.ui.components.GlassLoadingBox
import com.haniglass.app.ui.components.GlassVideoCard
import com.haniglass.app.ui.glass.GlassIcons
import com.haniglass.app.ui.glass.LiquidGlassCapsule
import com.haniglass.app.ui.glass.LiquidGlassChip
import com.haniglass.app.ui.glass.LiquidGlassIconButton
import com.haniglass.app.ui.glass.LiquidGlassSectionHeader
import com.haniglass.app.ui.glass.LiquidGlassSurface
import com.haniglass.app.ui.glass.LiquidSprings
import com.haniglass.app.ui.glass.jellyClickable
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

private val SPEED_OPTIONS = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)

private enum class PlayerDrawer { NONE, ANIME4K, QUALITY, SPEED }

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
    videoCode: String,
    network: HanimeNetwork,
    prefs: AppPrefs,
    anime4kManager: Anime4KPluginManager,
    onBack: () -> Unit,
    onOpenVideo: (String) -> Unit,
    onSearchTag: (String) -> Unit,
    onOpenPluginSettings: () -> Unit,
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val scope = rememberCoroutineScope()
    val cs = MaterialTheme.colorScheme
    val playerBackdrop = rememberLayerBackdrop()

    val engine = remember(videoCode) { MpvPlayerEngine(context, prefs, anime4kManager) }
    val playerState by engine.state.collectAsState()
    val pluginState by anime4kManager.state.collectAsState()
    val favorites by prefs.favorites.collectAsState()
    val movableSurface = rememberMovableMpvSurface(engine)

    var detail by remember(videoCode) { mutableStateOf<VideoDetail?>(null) }
    var isLoading by remember(videoCode) { mutableStateOf(true) }
    var errorMsg by remember(videoCode) { mutableStateOf<String?>(null) }

    var selectedVersionKey by remember(videoCode) { mutableStateOf<String?>(null) }
    var selectedStream by remember(videoCode) { mutableStateOf<VideoStream?>(null) }
    var isFullscreen by remember { mutableStateOf(false) }
    var showControls by remember { mutableStateOf(true) }
    var isLocked by remember { mutableStateOf(false) }
    var activeDrawer by remember { mutableStateOf(PlayerDrawer.NONE) }
    var seekFeedbackText by remember { mutableStateOf<String?>(null) }
    var seekFeedbackSeq by remember { mutableIntStateOf(0) }
    var selectedInfoTab by remember(videoCode) { mutableIntStateOf(0) }
    var comments by remember(videoCode) { mutableStateOf<List<VideoComment>>(emptyList()) }
    var commentsLoaded by remember(videoCode) { mutableStateOf(false) }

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

    DisposableEffect(engine, videoCode) {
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
            activeDrawer != PlayerDrawer.NONE -> activeDrawer = PlayerDrawer.NONE
            isFullscreen -> isFullscreen = false
            else -> onBack()
        }
    }

    LaunchedEffect(showControls, playerState.isPlaying, activeDrawer) {
        if (showControls && playerState.isPlaying && activeDrawer == PlayerDrawer.NONE) {
            delay(4000)
            showControls = false
        }
    }

    LaunchedEffect(seekFeedbackSeq) {
        if (seekFeedbackText != null) {
            delay(750)
            seekFeedbackText = null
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

    LaunchedEffect(videoCode) {
        loadVideoDetail()
    }

    LaunchedEffect(selectedInfoTab, videoCode) {
        if (selectedInfoTab == 1 && !commentsLoaded) {
            network.fetchComments(videoCode)
                .onSuccess {
                    comments = it
                    commentsLoaded = true
                }
        }
    }

    val activeStreams: List<VideoStream> = remember(detail, selectedVersionKey) {
        val d = detail ?: return@remember emptyList()
        d.versions.firstOrNull { it.key == selectedVersionKey }?.streams?.ifEmpty { d.streams }
            ?: d.streams
    }

    val playerModifier = if (isFullscreen) {
        Modifier.fillMaxSize()
    } else {
        Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .aspectRatio(16f / 9f)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(cs.background),
    ) {
        // 播放器区域（底层 TextureView 接入 layerBackdrop 供 HUD 与 Anime4K 抽屉实时光学折射）
        Box(
            modifier = playerModifier
                .background(Color.Black)
                .pointerInput(isLocked) {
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
                                offset.x < w * 0.33f -> {
                                    engine.seekRelative(-10_000L)
                                    seekFeedbackText = "-10s"
                                    seekFeedbackSeq++
                                }
                                offset.x > w * 0.67f -> {
                                    engine.seekRelative(10_000L)
                                    seekFeedbackText = "+10s"
                                    seekFeedbackSeq++
                                }
                                else -> engine.togglePlayPause()
                            }
                        },
                    )
                },
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .layerBackdrop(playerBackdrop),
            ) {
                movableSurface(Modifier.fillMaxSize())
            }

            if (playerState.isPreparing || playerState.isBuffering) {
                Box(modifier = Modifier.align(Alignment.Center)) {
                    LiquidGlassCapsule(
                        backdrop = playerBackdrop,
                        tint = Color(0x770A0E16),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CircularProgressIndicator(
                                color = cs.primary,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp),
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

            playerState.error?.let { pErr ->
                Box(modifier = Modifier.align(Alignment.Center).padding(16.dp)) {
                    LiquidGlassSurface(
                        shape = RoundedCornerShape(18.dp),
                        backdrop = playerBackdrop,
                        elevated = true,
                        tint = Color(0x990A0E16),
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
                                    selectedStream?.let { s ->
                                        engine.prepare(s.url, network.mediaHeaders(), playerState.positionMs)
                                    }
                                },
                            )
                        }
                    }
                }
            }

            // 双击快进/快退液态玻璃果冻反馈胶囊
            androidx.compose.animation.AnimatedVisibility(
                visible = seekFeedbackText != null,
                enter = fadeIn() + scaleIn(initialScale = 0.72f, animationSpec = LiquidSprings.JellyBounce),
                exit = fadeOut() + scaleOut(targetScale = 0.85f),
                modifier = Modifier.align(Alignment.Center),
            ) {
                LiquidGlassCapsule(
                    backdrop = playerBackdrop,
                    tint = cs.primaryContainer.copy(alpha = 0.55f),
                ) {
                    Text(
                        text = seekFeedbackText.orEmpty(),
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                    )
                }
            }

            androidx.compose.animation.AnimatedVisibility(
                visible = showControls,
                enter = fadeIn() + scaleIn(initialScale = 0.98f, animationSpec = LiquidSprings.SoftJelly),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize(),
            ) {
                PlayerLiquidGlassHud(
                    backdrop = playerBackdrop,
                    title = detail?.title.orEmpty(),
                    playerState = playerState,
                    activeQuality = selectedStream?.quality ?: "AUTO",
                    activeAnime4KBadge = pluginState.activePreset.badge,
                    injectedCount = pluginState.lastInjectedCount,
                    isFullscreen = isFullscreen,
                    isLocked = isLocked,
                    onBack = {
                        if (isFullscreen) isFullscreen = false else onBack()
                    },
                    onToggleLock = { isLocked = !isLocked },
                    onTogglePlay = { engine.togglePlayPause() },
                    onSeekTo = { engine.seekTo(it) },
                    onSeekRelative = { engine.seekRelative(it) },
                    onToggleFullscreen = { isFullscreen = !isFullscreen },
                    onOpenAnime4K = { activeDrawer = PlayerDrawer.ANIME4K },
                    onOpenQuality = { activeDrawer = PlayerDrawer.QUALITY },
                    onOpenSpeed = { activeDrawer = PlayerDrawer.SPEED },
                )
            }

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
                        .width(244.dp)
                        .fillMaxHeight(),
                    shape = RoundedCornerShape(22.dp),
                    backdrop = playerBackdrop,
                    elevated = true,
                    tint = Color(0x990A0E16),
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
                                        tint = if (selected) cs.primary.copy(alpha = 0.34f) else Color(0x441A202C),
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
                                                color = Color.White.copy(alpha = 0.70f),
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

        if (!isFullscreen) {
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
                                ) {
                                    Column(modifier = Modifier.padding(16.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.Top,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = d.title,
                                                    style = MaterialTheme.typography.titleLarge,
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
                                                icon = if (isFav) GlassIcons.HeartFilled else GlassIcons.Heart,
                                                contentDescription = stringResource(R.string.library_favorites, favorites.size),
                                                highlighted = isFav,
                                                backdrop = null,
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
                                        }

                                        Spacer(Modifier.height(10.dp))
                                        val viewsFormatted = d.views?.let { stringResource(R.string.video_views_fmt, it) }
                                        val metaLine = listOfNotNull(
                                            viewsFormatted,
                                            d.uploadTime,
                                            if (playerState.videoWidth > 0) "${playerState.videoWidth}×${playerState.videoHeight}" else null,
                                            if (playerState.fps > 1.0) String.format(Locale.US, "%.1f FPS", playerState.fps) else null,
                                        ).joinToString("  •  ")
                                        if (metaLine.isNotBlank()) {
                                            Text(
                                                text = metaLine,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = cs.primary,
                                            )
                                        }

                                        Spacer(Modifier.height(12.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            LiquidGlassChip(
                                                text = "Anime4K: ${stringResource(anime4kPresetLabelRes(pluginState.activePresetId))}",
                                                selected = pluginState.activePresetId != "off",
                                                backdrop = null,
                                                leadingIcon = GlassIcons.Sparkles,
                                                onClick = { activeDrawer = PlayerDrawer.ANIME4K },
                                            )
                                            LiquidGlassChip(
                                                text = selectedStream?.quality ?: stringResource(R.string.player_quality),
                                                selected = false,
                                                backdrop = null,
                                                onClick = { activeDrawer = PlayerDrawer.QUALITY },
                                            )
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

                                        d.artist?.let { artist ->
                                            Spacer(Modifier.height(12.dp))
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                if (artist.avatarUrl.isNotBlank()) {
                                                    AsyncImage(
                                                        model = artist.avatarUrl,
                                                        contentDescription = artist.name,
                                                        contentScale = ContentScale.Crop,
                                                        modifier = Modifier
                                                            .size(34.dp)
                                                            .clip(CircleShape),
                                                    )
                                                    Spacer(Modifier.width(10.dp))
                                                }
                                                Column {
                                                    Text(
                                                        text = artist.name,
                                                        style = MaterialTheme.typography.titleMedium,
                                                        color = cs.onSurface,
                                                    )
                                                    if (artist.genre.isNotBlank()) {
                                                        Text(
                                                            text = artist.genre,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = cs.onSurfaceVariant,
                                                        )
                                                    }
                                                }
                                            }
                                        }

                                        d.introduction?.let { intro ->
                                            Spacer(Modifier.height(10.dp))
                                            Text(
                                                text = intro,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = cs.onSurfaceVariant,
                                            )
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
                                        ) {
                                            Column(modifier = Modifier.padding(14.dp)) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                ) {
                                                    Text(
                                                        text = comment.author,
                                                        style = MaterialTheme.typography.labelMedium,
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
                                                Spacer(Modifier.height(6.dp))
                                                Text(
                                                    text = comment.content,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = cs.onSurface,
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

@Composable
private fun PlayerLiquidGlassHud(
    backdrop: Backdrop,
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
                    0.0f to Color(0x99000000),
                    0.28f to Color.Transparent,
                    0.70f to Color.Transparent,
                    1.0f to Color(0xB3000000),
                ),
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        if (isLocked) {
            LiquidGlassIconButton(
                icon = GlassIcons.Lock,
                contentDescription = "Unlock",
                onClick = onToggleLock,
                backdrop = backdrop,
                highlighted = true,
                forceDarkSurface = true,
                modifier = Modifier.align(Alignment.CenterStart),
            )
            return@Box
        }

        // 顶部真液态玻璃控制条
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
                LiquidGlassIconButton(
                    icon = GlassIcons.Back,
                    contentDescription = stringResource(R.string.action_back),
                    onClick = onBack,
                    backdrop = backdrop,
                    size = 34.dp,
                    forceDarkSurface = true,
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
                LiquidGlassCapsule(
                    onClick = onOpenAnime4K,
                    backdrop = backdrop,
                    elevated = injectedCount > 0,
                    tint = if (injectedCount > 0) cs.primary.copy(alpha = 0.32f) else Color(0x660C1018),
                    refractionHeight = 8.dp,
                    refractionAmount = 16.dp,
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
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "A4K·$activeAnime4KBadge",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                        )
                    }
                }

                LiquidGlassCapsule(
                    onClick = onOpenQuality,
                    backdrop = backdrop,
                    tint = Color(0x660C1018),
                    refractionHeight = 8.dp,
                    refractionAmount = 16.dp,
                ) {
                    Text(
                        text = activeQuality,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }

                LiquidGlassCapsule(
                    onClick = onOpenSpeed,
                    backdrop = backdrop,
                    tint = Color(0x660C1018),
                    refractionHeight = 8.dp,
                    refractionAmount = 16.dp,
                ) {
                    Text(
                        text = "${playerState.speed}x",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                    )
                }
            }
        }

        // 中央播控液态玻璃圆钮
        Row(
            modifier = Modifier.align(Alignment.Center),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LiquidGlassIconButton(
                icon = GlassIcons.Replay10,
                contentDescription = "-10s",
                onClick = { onSeekRelative(-10_000L) },
                backdrop = backdrop,
                size = 42.dp,
                forceDarkSurface = true,
            )
            LiquidGlassIconButton(
                icon = if (playerState.isPlaying) GlassIcons.Pause else GlassIcons.Play,
                contentDescription = "Play/Pause",
                onClick = onTogglePlay,
                backdrop = backdrop,
                size = 54.dp,
                highlighted = true,
                forceDarkSurface = true,
            )
            LiquidGlassIconButton(
                icon = GlassIcons.Forward10,
                contentDescription = "+10s",
                onClick = { onSeekRelative(10_000L) },
                backdrop = backdrop,
                size = 42.dp,
                forceDarkSurface = true,
            )
        }

        if (isFullscreen) {
            LiquidGlassIconButton(
                icon = GlassIcons.Unlock,
                contentDescription = "Lock",
                onClick = onToggleLock,
                backdrop = backdrop,
                size = 36.dp,
                forceDarkSurface = true,
                modifier = Modifier.align(Alignment.CenterStart),
            )
        }

        // 底部真液态玻璃进度胶囊
        LiquidGlassCapsule(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter),
            backdrop = backdrop,
            tint = Color(0x660C1018),
            refractionHeight = 10.dp,
            refractionAmount = 20.dp,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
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
                        activeTrackColor = cs.primary,
                        inactiveTrackColor = Color.White.copy(alpha = 0.28f),
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 6.dp)
                        .height(28.dp),
                )
                Text(
                    text = formatTimeMs(playerState.durationMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.80f),
                )
                Spacer(Modifier.width(8.dp))
                LiquidGlassIconButton(
                    icon = if (isFullscreen) GlassIcons.FullscreenExit else GlassIcons.Fullscreen,
                    contentDescription = "Fullscreen",
                    onClick = onToggleFullscreen,
                    backdrop = null,
                    size = 32.dp,
                    forceDarkSurface = true,
                )
            }
        }
    }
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
