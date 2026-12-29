package moe.ouom.nerivideo.ui.effects

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import moe.ouom.neriplayer.data.model.playback.effects.AudioEffectsBuiltInPresets
import moe.ouom.neriplayer.data.model.playback.effects.AudioEffectsPresetCategory
import moe.ouom.neriplayer.data.model.playback.effects.AudioEffectsPresetIds
import moe.ouom.neriplayer.data.model.playback.effects.applyBuiltInPreset
import moe.ouom.neriplayer.data.model.playback.effects.profileFor
import moe.ouom.neriplayer.data.model.playback.pitchToSemitoneOffset
import moe.ouom.neriplayer.data.model.playback.semitoneOffsetToPitch
import moe.ouom.nerivideo.R
import moe.ouom.nerivideo.effects.EffectsController
import moe.ouom.nerivideo.ui.components.NeriChoiceChip
import moe.ouom.nerivideo.ui.components.Note
import moe.ouom.nerivideo.ui.components.SliderRow
import moe.ouom.nerivideo.ui.components.SmallActionButton
import moe.ouom.nerivideo.ui.components.SwitchRow
import moe.ouom.nerivideo.ui.components.ValueInputs
import moe.ouom.nerivideo.ui.components.formatMultiplier
import moe.ouom.nerivideo.ui.components.formatSemitones
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NeriSheet(onDismissRequest: () -> Unit, content: @Composable () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
        dragHandle = { androidx.compose.material3.BottomSheetDefaults.DragHandle(color = MaterialTheme.colorScheme.outlineVariant) },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(bottom = 12.dp),
        ) {
            content()
        }
    }
}

@Composable
private fun SheetTitle(title: String, subtitle: String?) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp)) {
        Text(text = title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        if (subtitle != null) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}

/** 播放页「倍速」快捷面板（对应 NeriPlayer 的 AudioEffectsSpeedControls） */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SpeedQuickSheet(
    controller: EffectsController,
    onDismiss: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val settings by controller.settings.collectAsStateWithLifecycle()
    val soundState by controller.sound.collectAsStateWithLifecycle()
    val linked = settings.speedPitchLinked
    val enabled = settings.speedEnabled
    val shownSpeed = if (enabled) soundState.speed else settings.storedSpeed
    val shownPitch = if (enabled) soundState.pitch else settings.storedPitch
    val semitones = pitchToSemitoneOffset(shownPitch)
    val resources = androidx.compose.ui.platform.LocalContext.current.resources

    NeriSheet(onDismissRequest = onDismiss) {
        SheetTitle(
            title = stringResource(R.string.audio_effects_tab_speed),
            subtitle = formatMultiplier(shownSpeed) + " · " + resources.getString(R.string.audio_effects_pitch_semitones, formatSemitones(semitones)),
        )
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(0.5f, 0.75f, 0.9f, 1f, 1.1f, 1.25f, 1.5f, 1.75f, 2f, 2.5f, 3f).forEach { value ->
                NeriChoiceChip(
                    label = formatMultiplier(value),
                    selected = abs(shownSpeed - value) < 0.001f,
                    enabled = enabled,
                    onClick = { controller.changeSpeed(value, linked) },
                )
            }
        }
        SliderRow(
            title = stringResource(R.string.audio_effects_speed),
            value = shownSpeed,
            valueRange = 0.25f..3f,
            step = 0.05f,
            enabled = enabled,
            formatValue = ::formatMultiplier,
            input = ValueInputs.Multiplier,
            commitOnRelease = true,
            onValueChange = { v -> controller.changeSpeed(v, linked) },
        )
        SliderRow(
            title = stringResource(R.string.audio_effects_pitch),
            value = semitones,
            valueRange = -12f..12f,
            step = 0.5f,
            enabled = enabled && !linked,
            formatValue = { resources.getString(R.string.audio_effects_pitch_semitones, formatSemitones(it)) },
            input = ValueInputs.Semitones,
            commitOnRelease = true,
            onValueChange = { v -> controller.setPitch(semitoneOffsetToPitch(v)) },
        )
        SwitchRow(
            title = stringResource(R.string.audio_effects_speed_pitch_linked),
            description = stringResource(R.string.audio_effects_speed_pitch_linked_desc),
            checked = linked,
            onCheckedChange = { newLinked ->
                controller.update { it.copy(speedPitchLinked = newLinked) }
                if (newLinked) controller.changeSpeed(shownSpeed, linked = true) else controller.setPitch(1f)
            },
            enabled = enabled,
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SmallActionButton(stringResource(R.string.action_reset), onClick = { controller.resetSpeedAndPitch() })
            Spacer(Modifier.weight(1f))
            SmallActionButton(stringResource(R.string.audio_effects_quick_more), onClick = onOpenSettings)
        }
        Spacer(Modifier.height(6.dp))
    }
}

/** 播放页「音效」快捷面板：总开关 + 状态 + 风格预设一键切换 + 进入完整设置 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EffectsQuickSheet(
    controller: EffectsController,
    onDismiss: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val settings by controller.settings.collectAsStateWithLifecycle()
    val route by controller.route.collectAsStateWithLifecycle()
    val stats by controller.stats.collectAsStateWithLifecycle()
    val profile = settings.profileFor(route)
    val editor = androidx.compose.runtime.remember(route) { EffectsEditor(controller, route) }
    val stylePresets = AudioEffectsBuiltInPresets.filter { it.category == AudioEffectsPresetCategory.STYLE }

    NeriSheet(onDismissRequest = onDismiss) {
        SheetTitle(
            title = stringResource(R.string.settings_audio_effects_title),
            subtitle = stringResource(R.string.audio_effects_quick_effects_subtitle, stringResource(presetNameRes(profile.presetId))),
        )
        SwitchRow(
            title = stringResource(R.string.audio_effects_master),
            description = stringResource(R.string.audio_effects_master_desc),
            checked = profile.enabled,
            onCheckedChange = { editor.setMasterEnabled(it) },
        )
        AudioEffectsStatusLine(stats)
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            stylePresets.forEach { preset ->
                NeriChoiceChip(
                    label = stringResource(presetNameRes(preset.id)),
                    selected = profile.presetId == preset.id,
                    onClick = { editor.profile { it.applyBuiltInPreset(preset) } },
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SmallActionButton(stringResource(R.string.audio_effects_import_preset), onClick = onOpenSettings)
            Spacer(Modifier.weight(1f))
            SmallActionButton(stringResource(R.string.audio_effects_quick_more), onClick = onOpenSettings)
        }
        Note(stringResource(R.string.audio_effects_native_ready), modifier = Modifier.padding(horizontal = 20.dp))
        Spacer(Modifier.height(6.dp))
    }
}