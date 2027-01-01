package moe.ouom.nerivideo.ui.effects

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import moe.ouom.neriplayer.data.model.playback.effects.profileFor
import moe.ouom.nerivideo.R
import moe.ouom.nerivideo.player.StereoDownmixState
import moe.ouom.nerivideo.effects.EffectsController
import moe.ouom.nerivideo.ui.components.NeriCard
import moe.ouom.nerivideo.ui.components.NeriTopBar
import moe.ouom.nerivideo.ui.components.Note
import moe.ouom.nerivideo.ui.components.SwitchRow

internal fun channelLayoutLabel(channels: Int): String = when (channels) {
    3 -> "2.1"
    4 -> "4.0"
    5 -> "5.0"
    6 -> "5.1"
    7 -> "6.1"
    8 -> "7.1"
    else -> "$channels"
}

/**
 * 完整「音效与倍速」设置页。
 * 结构与 NeriPlayer 的 AudioEffectsSettingsPage 一致：顶部总开关 + 状态行 + 8 个分区标签页。
 */
@Composable
fun EffectsSettingsScreen(controller: EffectsController, onBack: () -> Unit) {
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

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            NeriTopBar(
                title = stringResource(R.string.settings_audio_effects_title),
                onBack = onBack,
            )
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            NeriCard {
                SwitchRow(
                    title = stringResource(R.string.audio_effects_master),
                    description = stringResource(R.string.audio_effects_master_desc),
                    checked = profile.enabled,
                    onCheckedChange = { enabled -> editor.setMasterEnabled(enabled) },
                )
                AudioEffectsStatusLine(stats)
                Text(
                    text = stringResource(R.string.audio_effects_route_format, stringResource(route.labelRes())),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
                )
                downmix?.let { info ->
                    Text(
                        text = stringResource(R.string.audio_effects_downmix_note, channelLayoutLabel(info.channelCount)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
                    )
                }
            }
            ScrollableTabRow(
                selectedTabIndex = selectedTab,
                containerColor = Color.Transparent,
                contentColor = MaterialTheme.colorScheme.primary,
                edgePadding = 12.dp,
                divider = {},
                indicator = { tabPositions ->
                    if (selectedTab < tabPositions.size) {
                        TabRowDefaults.SecondaryIndicator(
                            modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]).background(Color.Transparent),
                            height = 3.dp,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                },
            ) {
                tabTitles.forEachIndexed { index, title ->
                    val selected = index == selectedTab
                    Tab(
                        selected = selected,
                        onClick = { selectedTab = index },
                        text = {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        },
                        selectedContentColor = MaterialTheme.colorScheme.primary,
                        unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(top = 4.dp, bottom = 32.dp),
            ) {
                when (selectedTab) {
                    0 -> PresetsTab(settings, profile, editor)
                    1 -> EqualizerTab(settings, profile.sound, editor)
                    2 -> ToneTab(profile.sound, editor)
                    3 -> SpaceTab(profile.sound, editor)
                    4 -> DynamicsTab(profile.sound, editor)
                    5 -> SpeakerTab(settings, profile, route, editor)
                    6 -> SpeedTab(controller, soundState, settings)
                    7 -> AdvancedTab(settings, route, profile, editor, controller)
                }
                if (selectedTab == 0) {
                    Note(stringResource(R.string.audio_effects_power_note))
                }
            }
        }
    }
}