package moe.ouom.nerivideo.ui.effects

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import moe.ouom.neriplayer.data.model.playback.effects.profileFor
import moe.ouom.nerivideo.R
import moe.ouom.nerivideo.effects.EffectsController
import moe.ouom.nerivideo.player.StereoDownmixState
import moe.ouom.nerivideo.ui.components.LocalNeriInlinePanel
import moe.ouom.nerivideo.ui.components.NeriChoiceChip
import moe.ouom.nerivideo.ui.components.NeriSwitch

/**
 * 播放页内嵌式「音效与倍速」调节面板：
 * 不再跳转二级设置页，直接以半透明浮层叠在视频画面上，8 个分区全部在这里实时调节。
 * 横屏平板时面板贴右侧、左侧保留更多视频画面；手机竖屏时铺满宽度。
 */
@Composable
fun EffectsInlineOverlay(
    controller: EffectsController,
    onDismiss: () -> Unit,
) {
    val settings by controller.settings.collectAsStateWithLifecycle()
    val route by controller.route.collectAsStateWithLifecycle()
    val stats by controller.stats.collectAsStateWithLifecycle()
    val soundState by controller.sound.collectAsStateWithLifecycle()
    val downmix by StereoDownmixState.info.collectAsStateWithLifecycle()
    val editor = remember(route) { EffectsEditor(controller, route) }
    val profile = settings.profileFor(route)

    val tabTitles = listOf(
        R.string.audio_effects_tab_presets,
        R.string.audio_effects_tab_equalizer,
        R.string.audio_effects_tab_tone,
        R.string.audio_effects_tab_space,
        R.string.audio_effects_tab_dynamics,
        R.string.audio_effects_tab_speaker,
        R.string.audio_effects_tab_speed,
        R.string.audio_effects_tab_advanced,
    ).map { stringResource(it) }
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    BackHandler(onBack = onDismiss)

    val wideLayout = LocalConfiguration.current.screenWidthDp >= 720
    val panelAlpha = 0.62f

    CompositionLocalProvider(LocalNeriInlinePanel provides true) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.18f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                ),
        ) {
            Row(modifier = Modifier.fillMaxSize()) {
                if (wideLayout) {
                    Spacer(modifier = Modifier.weight(1f))
                }
                Column(
                    modifier = Modifier
                        .then(if (wideLayout) Modifier.width(560.dp) else Modifier.fillMaxWidth())
                        .fillMaxHeight()
                        .background(
                            color = Color.Black.copy(alpha = panelAlpha),
                            shape = if (wideLayout) RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp) else RoundedCornerShape(0.dp),
                        )
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .padding(top = 4.dp),
                ) {
                    // 顶栏：关闭 · 当前分区标题 · 音效总开关
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 2.dp),
                    ) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.align(Alignment.CenterStart),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = stringResource(R.string.action_cancel),
                                tint = Color.White.copy(alpha = 0.92f),
                            )
                        }
                        Text(
                            text = tabTitles.getOrElse(selectedTab) { stringResource(R.string.settings_audio_effects_title) },
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.align(Alignment.Center),
                        )
                        Row(
                            modifier = Modifier.align(Alignment.CenterEnd),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = if (profile.enabled) "开" else "关",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White.copy(alpha = 0.88f),
                            )
                            NeriSwitch(
                                checked = profile.enabled,
                                onCheckedChange = { editor.setMasterEnabled(it) },
                            )
                        }
                    }

                    // 状态 + 输出路由（紧凑显示，避免遮挡画面）
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            AudioEffectsStatusLine(stats)
                        }
                        downmix?.let { info ->
                            Text(
                                text = stringResource(R.string.audio_effects_downmix_note, channelLayoutLabel(info.channelCount)),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.9f),
                                modifier = Modifier.padding(start = 8.dp),
                            )
                        }
                    }

                    // 八个分区标签：横向可滚动的半透明胶囊
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        tabTitles.forEachIndexed { index, title ->
                            NeriChoiceChip(
                                label = title,
                                selected = index == selectedTab,
                                onClick = { selectedTab = index },
                            )
                        }
                    }

                    // 所有调节项都在播放画面内实时生效
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(bottom = 24.dp),
                    ) {
                        when (selectedTab) {
                            0 -> PresetsTab(settings, profile, editor)
                            1 -> EqualizerTab(settings, profile.sound, editor, inline = true)
                            2 -> ToneTab(profile.sound, editor)
                            3 -> SpaceTab(profile.sound, editor)
                            4 -> DynamicsTab(profile.sound, editor)
                            5 -> SpeakerTab(settings, profile, route, editor)
                            6 -> SpeedTab(controller, soundState, settings)
                            7 -> AdvancedTab(settings, route, profile, editor, controller)
                        }
                    }
                }
            }
        }
    }
}
