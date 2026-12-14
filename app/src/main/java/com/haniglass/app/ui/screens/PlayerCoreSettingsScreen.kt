package com.haniglass.app.ui.screens

import android.widget.Toast
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.haniglass.app.R
import com.haniglass.app.data.AppPrefs
import com.haniglass.app.data.PlayerCore
import com.haniglass.app.ui.glass.GlassIcons
import com.haniglass.app.ui.glass.LiquidGlassCapsule
import com.haniglass.app.ui.glass.LiquidGlassDialog
import com.haniglass.app.ui.glass.LiquidGlassDialogButton
import com.haniglass.app.ui.glass.LiquidGlassIconButton
import com.haniglass.app.ui.glass.LiquidGlassSectionHeader
import com.haniglass.app.ui.glass.LiquidGlassSurface
import com.haniglass.app.ui.glass.MonetGlassCanvas
import com.haniglass.app.ui.glass.jellyClickable
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop

fun playerCoreTitleRes(core: PlayerCore): Int = when (core) {
    PlayerCore.MPV -> R.string.core_mpv_title
    PlayerCore.EXOPLAYER -> R.string.core_exo_title
    PlayerCore.SYSTEM -> R.string.core_system_title
}

fun playerCoreShortLabelRes(core: PlayerCore): Int = when (core) {
    PlayerCore.MPV -> R.string.core_mpv_short
    PlayerCore.EXOPLAYER -> R.string.core_exo_short
    PlayerCore.SYSTEM -> R.string.core_system_short
}

fun playerCoreSummaryRes(core: PlayerCore): Int = when (core) {
    PlayerCore.MPV -> R.string.core_mpv_summary
    PlayerCore.EXOPLAYER -> R.string.core_exo_summary
    PlayerCore.SYSTEM -> R.string.core_system_summary
}

fun playerCoreProsConsRes(core: PlayerCore): Int = when (core) {
    PlayerCore.MPV -> R.string.core_mpv_pros_cons
    PlayerCore.EXOPLAYER -> R.string.core_exo_pros_cons
    PlayerCore.SYSTEM -> R.string.core_system_pros_cons
}

/**
 * 独立播放器内核选择与优缺点说明页面：
 * 支持在 libmpv（Anime4K 超分+补帧）、Media3 / ExoPlayer（原生低功耗硬解+超稳 HLS）、Android 系统 MediaPlayer 间切换；
 * 切换前弹出统一液态玻璃卡片说明优缺点，并自动同步禁用/置灰设置页中对应内核不支持的功能。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlayerCoreSettingsScreen(
    prefs: AppPrefs,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val pageBackdrop = rememberLayerBackdrop()
    val ps by prefs.playerSettings.collectAsState()
    val currentCore = ps.coreEnum

    var pendingCore by remember { mutableStateOf<PlayerCore?>(null) }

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
                contentPadding = PaddingValues(top = 112.dp, bottom = 36.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item(key = "intro") {
                    LiquidGlassSectionHeader(title = stringResource(R.string.core_page_section))
                }

                PlayerCore.entries.forEach { core ->
                    item(key = core.id) {
                        val selected = core == currentCore
                        val cardShape = RoundedCornerShape(24.dp)
                        LiquidGlassSurface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .jellyClickable(isGlassExpand = false, clipShape = cardShape) {
                                    if (!selected) {
                                        pendingCore = core
                                    }
                                }
                                .then(
                                    if (selected) {
                                        Modifier.border(1.4.dp, cs.primary.copy(alpha = 0.85f), cardShape)
                                    } else {
                                        Modifier
                                    },
                                ),
                            shape = cardShape,
                            backdrop = null,
                            elevated = selected,
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = GlassIcons.Cpu,
                                            contentDescription = null,
                                            tint = if (selected) cs.primary else cs.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp),
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Text(
                                            text = stringResource(playerCoreTitleRes(core)),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (selected) cs.primary else cs.onSurface,
                                        )
                                    }
                                    if (selected) {
                                        Text(
                                            text = stringResource(R.string.core_active_badge),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = cs.primary,
                                        )
                                    }
                                }

                                Text(
                                    text = stringResource(playerCoreSummaryRes(core)),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurfaceVariant,
                                )

                                // 能力标签
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    CoreCapabilityTag(
                                        label = stringResource(R.string.core_cap_a4k),
                                        supported = core.supportsAnime4K,
                                    )
                                    CoreCapabilityTag(
                                        label = stringResource(R.string.core_cap_interp),
                                        supported = core.supportsFrameInterpolation,
                                    )
                                    CoreCapabilityTag(
                                        label = stringResource(R.string.core_cap_deband),
                                        supported = core.supportsDeband,
                                    )
                                    CoreCapabilityTag(
                                        label = stringResource(R.string.core_cap_hls),
                                        supported = true,
                                    )
                                }

                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = stringResource(playerCoreProsConsRes(core)),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurface.copy(alpha = 0.86f),
                                )
                            }
                        }
                    }
                }
            }
        }

        // 顶部独立液态玻璃导航栏
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            LiquidGlassIconButton(
                icon = GlassIcons.Back,
                contentDescription = stringResource(R.string.action_back),
                onClick = onBack,
                backdrop = pageBackdrop,
                size = 44.dp,
            )
            LiquidGlassCapsule(backdrop = pageBackdrop, elevated = true) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = GlassIcons.Cpu,
                        contentDescription = null,
                        tint = cs.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.settings_player_core_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = cs.onSurface,
                    )
                }
            }
        }
    }

    pendingCore?.let { target ->
        LiquidGlassDialog(
            onDismissRequest = { pendingCore = null },
            title = {
                Text(
                    text = stringResource(R.string.core_switch_dialog_title, stringResource(playerCoreShortLabelRes(target))),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = cs.onSurface,
                )
            },
            text = {
                Text(
                    text = stringResource(playerCoreProsConsRes(target)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onSurfaceVariant,
                )
            },
            confirmButton = {
                LiquidGlassDialogButton(
                    text = stringResource(R.string.action_confirm_switch),
                    primary = true,
                    onClick = {
                        prefs.updatePlayerSettings { it.copy(playerCore = target.id) }
                        pendingCore = null
                        Toast.makeText(
                            context,
                            context.getString(R.string.core_switched_toast, context.getString(playerCoreShortLabelRes(target))),
                            Toast.LENGTH_SHORT,
                        ).show()
                    },
                )
            },
            dismissButton = {
                LiquidGlassDialogButton(
                    text = stringResource(R.string.action_cancel),
                    onClick = { pendingCore = null },
                )
            },
        )
    }
}

@Composable
private fun CoreCapabilityTag(
    label: String,
    supported: Boolean,
) {
    val cs = MaterialTheme.colorScheme
    val tagColor = if (supported) cs.primary else cs.error
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = Modifier
            .border(0.9.dp, tagColor.copy(alpha = 0.55f), shape)
            .padding(horizontal = 9.dp, vertical = 4.dp),
    ) {
        Text(
            text = (if (supported) "✓ " else "✕ ") + label,
            style = MaterialTheme.typography.labelSmall,
            color = tagColor,
        )
    }
}
