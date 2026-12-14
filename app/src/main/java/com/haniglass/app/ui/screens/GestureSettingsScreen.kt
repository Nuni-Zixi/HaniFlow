package com.haniglass.app.ui.screens

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.haniglass.app.R
import com.haniglass.app.data.AppPrefs
import com.haniglass.app.data.GestureSettings
import com.haniglass.app.ui.glass.GlassIcons
import com.haniglass.app.ui.glass.LiquidGlassCapsule
import com.haniglass.app.ui.glass.LiquidGlassDropdownRow
import com.haniglass.app.ui.glass.LiquidGlassIconButton
import com.haniglass.app.ui.glass.LiquidGlassSectionHeader
import com.haniglass.app.ui.glass.LiquidGlassSurface
import com.haniglass.app.ui.glass.MonetGlassCanvas
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop

/**
 * 独立全面的播放器手势控制设置页面：
 * 自由配置单击、双击（左/中/右）、长按倍速、横向进度拖动灵敏度与左右竖滑（亮度/音量）。
 */
@Composable
fun GestureSettingsScreen(
    prefs: AppPrefs,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val pageBackdrop = rememberLayerBackdrop()
    val gs by prefs.gestureSettings.collectAsState()
    val ps by prefs.playerSettings.collectAsState()

    val centerDoubleTapOptions = listOf(
        "toggle_play" to stringResource(R.string.gesture_act_toggle_play),
        "fullscreen" to stringResource(R.string.gesture_act_fullscreen),
        "none" to stringResource(R.string.gesture_act_none),
    )
    val leftDoubleTapOptions = listOf(
        "seek_back_5" to stringResource(R.string.gesture_act_back_5),
        "seek_back_10" to stringResource(R.string.gesture_act_back_10),
        "seek_back_30" to stringResource(R.string.gesture_act_back_30),
        "toggle_play" to stringResource(R.string.gesture_act_toggle_play),
        "none" to stringResource(R.string.gesture_act_none),
    )
    val rightDoubleTapOptions = listOf(
        "seek_fwd_5" to stringResource(R.string.gesture_act_fwd_5),
        "seek_fwd_10" to stringResource(R.string.gesture_act_fwd_10),
        "seek_fwd_30" to stringResource(R.string.gesture_act_fwd_30),
        "toggle_play" to stringResource(R.string.gesture_act_toggle_play),
        "none" to stringResource(R.string.gesture_act_none),
    )
    val verticalSwipeOptions = listOf(
        "brightness" to stringResource(R.string.gesture_act_brightness),
        "volume" to stringResource(R.string.gesture_act_volume),
        "none" to stringResource(R.string.gesture_act_none),
    )
    val sensitivityOptions = listOf(
        "low" to stringResource(R.string.gesture_sens_low),
        "medium" to stringResource(R.string.gesture_sens_medium),
        "high" to stringResource(R.string.gesture_sens_high),
    )
    val speedOptions = listOf(1.5f, 2.0f, 2.5f, 3.0f).map { it to "${it}x" }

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
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // 1. 点按与双击动作
                item(key = "sec_tap") {
                    Column {
                        LiquidGlassSectionHeader(title = stringResource(R.string.gesture_sec_tap))
                        LiquidGlassSurface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            shape = RoundedCornerShape(24.dp),
                            backdrop = null,
                            elevated = false,
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                GestureSwitchRow(
                                    title = stringResource(R.string.gesture_single_tap_hud),
                                    subtitle = stringResource(R.string.gesture_single_tap_hud_desc),
                                    checked = gs.singleTapToggleHud,
                                    onCheckedChange = { v ->
                                        prefs.updateGestureSettings { it.copy(singleTapToggleHud = v) }
                                    },
                                )
                                GestureSwitchRow(
                                    title = stringResource(R.string.gesture_pinch_zoom),
                                    subtitle = stringResource(R.string.gesture_pinch_zoom_desc),
                                    checked = gs.pinchZoomEnabled,
                                    onCheckedChange = { v ->
                                        prefs.updateGestureSettings { it.copy(pinchZoomEnabled = v) }
                                    },
                                )
                                LiquidGlassDropdownRow(
                                    title = stringResource(R.string.gesture_dt_center),
                                    selectedLabel = centerDoubleTapOptions.firstOrNull { it.first == gs.doubleTapCenterAction }?.second
                                        ?: centerDoubleTapOptions.first().second,
                                    options = centerDoubleTapOptions,
                                    onSelect = { act ->
                                        prefs.updateGestureSettings { it.copy(doubleTapCenterAction = act) }
                                    },
                                )
                                LiquidGlassDropdownRow(
                                    title = stringResource(R.string.gesture_dt_left),
                                    selectedLabel = leftDoubleTapOptions.firstOrNull { it.first == gs.doubleTapLeftAction }?.second
                                        ?: leftDoubleTapOptions[1].second,
                                    options = leftDoubleTapOptions,
                                    onSelect = { act ->
                                        prefs.updateGestureSettings { it.copy(doubleTapLeftAction = act) }
                                    },
                                )
                                LiquidGlassDropdownRow(
                                    title = stringResource(R.string.gesture_dt_right),
                                    selectedLabel = rightDoubleTapOptions.firstOrNull { it.first == gs.doubleTapRightAction }?.second
                                        ?: rightDoubleTapOptions[1].second,
                                    options = rightDoubleTapOptions,
                                    onSelect = { act ->
                                        prefs.updateGestureSettings { it.copy(doubleTapRightAction = act) }
                                    },
                                )
                            }
                        }
                    }
                }

                // 2. 长按加速控制
                item(key = "sec_long_press") {
                    Column {
                        LiquidGlassSectionHeader(title = stringResource(R.string.gesture_sec_long_press))
                        LiquidGlassSurface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            shape = RoundedCornerShape(24.dp),
                            backdrop = null,
                            elevated = false,
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                GestureSwitchRow(
                                    title = stringResource(R.string.gesture_long_press_enable),
                                    subtitle = stringResource(R.string.gesture_long_press_enable_desc),
                                    checked = gs.longPressEnabled,
                                    onCheckedChange = { v ->
                                        prefs.updateGestureSettings { it.copy(longPressEnabled = v) }
                                    },
                                )
                                LiquidGlassDropdownRow(
                                    title = stringResource(R.string.settings_long_press_speed),
                                    selectedLabel = "${ps.longPressSpeed}x",
                                    options = speedOptions,
                                    enabled = gs.longPressEnabled,
                                    onSelect = { spd ->
                                        prefs.updatePlayerSettings { it.copy(longPressSpeed = spd) }
                                    },
                                )
                            }
                        }
                    }
                }

                // 3. 滑动进度 / 亮度 / 音量控制
                item(key = "sec_swipe") {
                    Column {
                        LiquidGlassSectionHeader(title = stringResource(R.string.gesture_sec_swipe))
                        LiquidGlassSurface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            shape = RoundedCornerShape(24.dp),
                            backdrop = null,
                            elevated = false,
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                GestureSwitchRow(
                                    title = stringResource(R.string.gesture_h_seek_enable),
                                    subtitle = stringResource(R.string.gesture_h_seek_enable_desc),
                                    checked = gs.horizontalSeekEnabled,
                                    onCheckedChange = { v ->
                                        prefs.updateGestureSettings { it.copy(horizontalSeekEnabled = v) }
                                    },
                                )
                                LiquidGlassDropdownRow(
                                    title = stringResource(R.string.gesture_seek_sensitivity),
                                    selectedLabel = sensitivityOptions.firstOrNull { it.first == gs.seekSensitivity }?.second
                                        ?: sensitivityOptions[1].second,
                                    options = sensitivityOptions,
                                    enabled = gs.horizontalSeekEnabled,
                                    onSelect = { sens ->
                                        prefs.updateGestureSettings { it.copy(seekSensitivity = sens) }
                                    },
                                )
                                LiquidGlassDropdownRow(
                                    title = stringResource(R.string.gesture_left_vertical),
                                    selectedLabel = verticalSwipeOptions.firstOrNull { it.first == gs.leftVerticalAction }?.second
                                        ?: verticalSwipeOptions.first().second,
                                    options = verticalSwipeOptions,
                                    onSelect = { act ->
                                        prefs.updateGestureSettings { it.copy(leftVerticalAction = act) }
                                    },
                                )
                                LiquidGlassDropdownRow(
                                    title = stringResource(R.string.gesture_right_vertical),
                                    selectedLabel = verticalSwipeOptions.firstOrNull { it.first == gs.rightVerticalAction }?.second
                                        ?: verticalSwipeOptions[1].second,
                                    options = verticalSwipeOptions,
                                    onSelect = { act ->
                                        prefs.updateGestureSettings { it.copy(rightVerticalAction = act) }
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }

        // 顶部独立分离式液态玻璃顶栏（返回 + 标题 + 恢复默认）
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                LiquidGlassIconButton(
                    icon = GlassIcons.Back,
                    contentDescription = stringResource(R.string.action_back),
                    onClick = onBack,
                    backdrop = pageBackdrop,
                    size = 48.dp,
                )
                LiquidGlassCapsule(
                    backdrop = pageBackdrop,
                    elevated = true,
                ) {
                    Row(
                        modifier = Modifier
                            .height(48.dp)
                            .padding(horizontal = 18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = GlassIcons.Tune,
                            contentDescription = null,
                            tint = cs.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.gesture_settings_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = cs.onSurface,
                        )
                    }
                }
            }

            LiquidGlassIconButton(
                icon = GlassIcons.Refresh,
                contentDescription = stringResource(R.string.gesture_reset_default),
                onClick = {
                    prefs.updateGestureSettings { GestureSettings() }
                    prefs.updatePlayerSettings { it.copy(longPressSpeed = 2.0f) }
                    Toast.makeText(
                        context,
                        context.getString(R.string.gesture_reset_toast),
                        Toast.LENGTH_SHORT,
                    ).show()
                },
                backdrop = pageBackdrop,
                size = 48.dp,
            )
        }
    }
}

@Composable
private fun GestureSwitchRow(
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
                fontWeight = FontWeight.Medium,
                color = cs.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = cs.onSurfaceVariant,
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
