package moe.ouom.nerivideo.ui.effects

import android.widget.Toast
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import moe.ouom.neriplayer.data.model.playback.PlaybackSoundState
import moe.ouom.neriplayer.data.model.playback.effects.AudioEffectsBuiltInPresets
import moe.ouom.neriplayer.data.model.playback.effects.AudioEffectsGraphicBandFrequenciesHz
import moe.ouom.neriplayer.data.model.playback.effects.AudioEffectsPowerMode
import moe.ouom.neriplayer.data.model.playback.effects.AudioEffectsPresetCategory
import moe.ouom.neriplayer.data.model.playback.effects.AudioEffectsPresetIds
import moe.ouom.neriplayer.data.model.playback.effects.AudioEffectsProfile
import moe.ouom.neriplayer.data.model.playback.effects.AudioEffectsRuntimeStats
import moe.ouom.neriplayer.data.model.playback.effects.AudioEffectsSettings
import moe.ouom.neriplayer.data.model.playback.effects.AudioEffectsSound
import moe.ouom.neriplayer.data.model.playback.effects.AudioEffectsSoundSection
import moe.ouom.neriplayer.data.model.playback.effects.AudioEffectsUserPreset
import moe.ouom.neriplayer.data.model.playback.effects.AudioEffectsUserPreset as UserPreset
import moe.ouom.neriplayer.data.model.playback.effects.AudioEffectsSettingsCodec
import moe.ouom.neriplayer.data.model.playback.effects.AudioOutputRoute
import moe.ouom.neriplayer.data.model.playback.effects.AutoEqImportResult
import moe.ouom.neriplayer.data.model.playback.effects.ParametricEqBand
import moe.ouom.neriplayer.data.model.playback.effects.ParametricEqBandType
import moe.ouom.neriplayer.data.model.playback.effects.SpeakerSize
import moe.ouom.neriplayer.data.model.playback.effects.applyBuiltInPreset
import moe.ouom.neriplayer.data.model.playback.effects.applyUserPreset
import moe.ouom.neriplayer.data.model.playback.effects.compressorAmount
import moe.ouom.neriplayer.data.model.playback.effects.deleteUserPreset
import moe.ouom.neriplayer.data.model.playback.effects.effectiveProtectionHz
import moe.ouom.neriplayer.data.model.playback.effects.isSectionEnabled
import moe.ouom.neriplayer.data.model.playback.effects.normalized
import moe.ouom.neriplayer.data.model.playback.effects.parseAutoEqText
import moe.ouom.neriplayer.data.model.playback.effects.saveUserPreset
import moe.ouom.neriplayer.data.model.playback.effects.withAutoEqImport
import moe.ouom.neriplayer.data.model.playback.effects.withCompressorAmount
import moe.ouom.neriplayer.data.model.playback.effects.withSectionDefaults
import moe.ouom.neriplayer.data.model.playback.effects.withSectionEnabled
import moe.ouom.neriplayer.data.model.playback.pitchToSemitoneOffset
import moe.ouom.neriplayer.data.model.playback.semitoneOffsetToPitch
import moe.ouom.nerivideo.R
import moe.ouom.nerivideo.effects.EffectsController
import moe.ouom.nerivideo.ui.components.NeriCard
import moe.ouom.nerivideo.ui.components.NeriChoiceChip
import moe.ouom.nerivideo.ui.components.NeriSlider
import moe.ouom.nerivideo.ui.components.Note
import moe.ouom.nerivideo.ui.components.SectionIntro
import moe.ouom.nerivideo.ui.components.SegmentedTabs
import moe.ouom.nerivideo.ui.components.SliderRow
import moe.ouom.nerivideo.ui.components.SmallActionButton
import moe.ouom.nerivideo.ui.components.SwitchRow
import moe.ouom.nerivideo.ui.components.ValueChip
import moe.ouom.nerivideo.ui.components.ValueInputs
import moe.ouom.nerivideo.ui.components.formatFrequency
import moe.ouom.nerivideo.ui.components.formatMultiplier
import moe.ouom.nerivideo.ui.components.formatPercent
import moe.ouom.nerivideo.ui.components.formatQ
import moe.ouom.nerivideo.ui.components.formatRatio
import moe.ouom.nerivideo.ui.components.formatSemitones
import moe.ouom.nerivideo.ui.components.formatSignedDb
import moe.ouom.nerivideo.ui.components.snapToStep
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToInt

// ------------------------------------------------------------------ 状态行 / 确认框 / 输入框

@Composable
internal fun AudioEffectsStatusLine(stats: AudioEffectsRuntimeStats, modifier: Modifier = Modifier) {
    val active = stats.active
    val dotColor = if (active) Color(0xFF7CE2A6) else MaterialTheme.colorScheme.outline
    val text = when (val status = resolveAudioEffectsStatus(stats)) {
        is AudioEffectsStatus.Processing -> if (status.sampleRateKhz != null) {
            stringResource(R.string.audio_effects_status_active_rate, status.sampleRateKhz, status.cpuLoad)
        } else {
            stringResource(R.string.audio_effects_status_active, status.cpuLoad)
        }
        is AudioEffectsStatus.Bypassed -> stringResource(status.messageRes)
    }
    Column(modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(dotColor))
            Spacer(Modifier.width(8.dp))
            Text(text = text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (shouldShowLimiterNotice(stats)) {
            Text(
                text = stringResource(R.string.audio_effects_status_limiter, formatSignedDb(-stats.limiterReductionDb)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}

@Composable
internal fun ConfirmDialog(title: String, text: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(stringResource(R.string.action_confirm)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
internal fun TextInputDialog(
    title: String,
    initial: String,
    hint: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var value by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = { value = it },
                singleLine = false,
                maxLines = 6,
                placeholder = { Text(hint, style = MaterialTheme.typography.bodySmall) },
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(value) }, enabled = value.isNotBlank()) { Text(stringResource(R.string.action_confirm)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
internal fun ResetSectionRow(text: String, onReset: () -> Unit) {
    var confirm by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.End,
    ) {
        SmallActionButton(text = stringResource(R.string.audio_effects_section_reset), onClick = { confirm = true })
    }
    if (confirm) {
        ConfirmDialog(
            title = stringResource(R.string.audio_effects_section_reset),
            text = stringResource(R.string.audio_effects_section_reset_confirm, text),
            onConfirm = {
                confirm = false
                onReset()
            },
            onDismiss = { confirm = false },
        )
    }
}

@Composable
private fun SectionSwitchRow(text: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    SwitchRow(
        title = text,
        description = stringResource(R.string.audio_effects_section_switch_desc),
        checked = checked,
        onCheckedChange = onCheckedChange,
    )
}

// ------------------------------------------------------------------ 1. 预设音效

private val PresetCategories: List<AudioEffectsPresetCategory?> = listOf(
    AudioEffectsPresetCategory.STYLE,
    AudioEffectsPresetCategory.TONE,
    AudioEffectsPresetCategory.SCENE,
    AudioEffectsPresetCategory.DEVICE,
    null,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PresetsTab(settings: AudioEffectsSettings, profile: AudioEffectsProfile, editor: EffectsEditor) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val currentName = remember(profile.presetId, settings.userPresets) {
        settings.userPresets.firstOrNull { it.id == profile.presetId }?.name
    }
    var categoryIndex by rememberSaveable { mutableIntStateOf(0) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<UserPreset?>(null) }

    NeriCard {
        SectionIntro(
            title = stringResource(R.string.audio_effects_presets_title),
            description = stringResource(R.string.audio_effects_presets_desc),
        )
        Text(
            text = stringResource(
                R.string.audio_effects_current_preset,
                currentName ?: stringResource(presetNameRes(profile.presetId)),
            ),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            PresetCategories.forEachIndexed { index, category ->
                NeriChoiceChip(
                    label = stringResource(category.tabLabelRes()),
                    selected = categoryIndex == index,
                    onClick = { categoryIndex = index },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        val category = PresetCategories[categoryIndex]
        if (category != null) {
            val presets = AudioEffectsBuiltInPresets.filter { it.category == category }
            FlowRow(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                presets.forEach { preset ->
                    NeriChoiceChip(
                        label = stringResource(presetNameRes(preset.id)),
                        selected = profile.presetId == preset.id,
                        onClick = { editor.profile { it.applyBuiltInPreset(preset) } },
                    )
                }
            }
        } else {
            if (settings.userPresets.isEmpty()) {
                Note(stringResource(R.string.audio_effects_user_presets_empty))
            } else {
                FlowRow(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    settings.userPresets.forEach { preset ->
                        NeriChoiceChip(
                            label = preset.name,
                            selected = profile.presetId == preset.id,
                            onClick = { editor.profile { it.applyUserPreset(preset) } },
                        )
                    }
                }
                settings.userPresets.forEach { preset ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = preset.name,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f).padding(start = 8.dp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        SmallActionButton(stringResource(R.string.audio_effects_delete_preset), onClick = { deleteTarget = preset }, danger = true)
                    }
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SmallActionButton(stringResource(R.string.audio_effects_save_preset), onClick = { showSaveDialog = true })
            SmallActionButton(stringResource(R.string.audio_effects_import_preset), onClick = { showImportDialog = true })
            SmallActionButton(
                text = stringResource(R.string.audio_effects_share_preset),
                onClick = {
                    val preset = UserPreset(
                        id = "user_${System.currentTimeMillis()}",
                        name = currentName ?: "NeriPlayer 音效",
                        sound = profile.sound.normalized(),
                    )
                    clipboard.setText(AnnotatedString(AudioEffectsSettingsCodec.encodeUserPreset(preset)))
                    Toast.makeText(context, R.string.audio_effects_share_copied, Toast.LENGTH_SHORT).show()
                },
            )
        }
    }

    if (showSaveDialog) {
        TextInputDialog(
            title = stringResource(R.string.audio_effects_save_preset),
            initial = "",
            hint = stringResource(R.string.audio_effects_save_preset_hint),
            onConfirm = { name ->
                val id = "user_${System.currentTimeMillis()}"
                editor.settings { it.saveUserPreset(id, name, profile.sound) }
                editor.profile { it.copy(enabled = true, presetId = id) }
                showSaveDialog = false
                Toast.makeText(context, context.getString(R.string.audio_effects_preset_saved, name), Toast.LENGTH_SHORT).show()
            },
            onDismiss = { showSaveDialog = false },
        )
    }
    if (showImportDialog) {
        TextInputDialog(
            title = stringResource(R.string.audio_effects_import_preset),
            initial = "",
            hint = stringResource(R.string.audio_effects_import_preset_hint),
            onConfirm = { code ->
                val preset = AudioEffectsSettingsCodec.decodeUserPresetOrNull(code)
                if (preset == null) {
                    Toast.makeText(context, R.string.audio_effects_import_failed, Toast.LENGTH_SHORT).show()
                } else {
                    editor.settings { it.saveUserPreset(preset.id, preset.name, preset.sound) }
                    editor.profile { it.applyUserPreset(preset) }
                    showImportDialog = false
                }
            },
            onDismiss = { showImportDialog = false },
        )
    }
    deleteTarget?.let { preset ->
        ConfirmDialog(
            title = stringResource(R.string.audio_effects_delete_preset),
            text = stringResource(R.string.audio_effects_delete_preset_confirm, preset.name),
            onConfirm = {
                editor.settings { it.deleteUserPreset(preset.id) }
                if (profile.presetId == preset.id) {
                    editor.profile { it.copy(presetId = AudioEffectsPresetIds.CUSTOM) }
                }
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null },
        )
    }
}

// ------------------------------------------------------------------ 2. 均衡器

@Composable
internal fun EqualizerTab(settings: AudioEffectsSettings, sound: AudioEffectsSound, editor: EffectsEditor, inline: Boolean = false) {
    val context = LocalContext.current
    var selectedBand by rememberSaveable { mutableIntStateOf(3) }
    var showImport by remember { mutableStateOf(false) }
    var editingBand by remember { mutableStateOf<Int?>(null) }
    var addingBand by remember { mutableStateOf(false) }
    val eqOn = sound.equalizerEnabled

    NeriCard {
        SectionSwitchRow(
            text = stringResource(R.string.audio_effects_section_switch_equalizer),
            checked = eqOn,
            onCheckedChange = { enabled -> editor.sound { it.withSectionEnabled(AudioEffectsSoundSection.EQUALIZER, enabled) } },
        )
        if (inline) {
            InlineGraphicEqualizer(sound = sound, enabled = eqOn, editor = editor)
        } else {
            SectionIntro(title = stringResource(R.string.audio_effects_eq_title), description = stringResource(R.string.audio_effects_eq_desc))
            AudioEffectsEqualizerGraph(
                sound = sound,
                selectedBand = selectedBand,
                onSelectBand = { selectedBand = it },
                onBandChange = { index, gain ->
                    editor.sound { current ->
                        val bands = current.equalizerBandsDb.toMutableList()
                        if (index in bands.indices) bands[index] = gain
                        current.copy(equalizerBandsDb = bands)
                    }
                },
                interactive = eqOn,
            )
            // 选中频段微调
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconButton(onClick = { selectedBand = (selectedBand + 9) % 10 }, enabled = eqOn) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = stringResource(R.string.audio_effects_eq_band_previous))
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    val gain = sound.equalizerBandsDb.getOrElse(selectedBand) { 0f }
                    Text(
                        text = "${formatFrequency(AudioEffectsGraphicBandFrequenciesHz[selectedBand])} · ${formatSignedDb(gain)}",
                        style = MaterialTheme.typography.titleSmall,
                        color = if (eqOn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        SmallActionButton(
                            text = "−0.5 dB",
                            enabled = eqOn,
                            onClick = { nudgeBand(sound, selectedBand, -0.5f, editor) },
                        )
                        SmallActionButton(
                            text = "+0.5 dB",
                            enabled = eqOn,
                            onClick = { nudgeBand(sound, selectedBand, +0.5f, editor) },
                        )
                    }
                }
                IconButton(onClick = { selectedBand = (selectedBand + 1) % 10 }, enabled = eqOn) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = stringResource(R.string.audio_effects_eq_band_next))
                }
            }
            Note(stringResource(R.string.audio_effects_eq_hint))
        }
        SliderRow(
            title = stringResource(R.string.audio_effects_preamp),
            description = stringResource(R.string.audio_effects_preamp_desc),
            value = sound.preampDb,
            valueRange = -12f..6f,
            step = 0.5f,
            enabled = eqOn,
            formatValue = ::formatSignedDb,
            input = ValueInputs.Db,
            onValueChange = { v -> editor.sound { it.copy(preampDb = v) } },
        )
        SwitchRow(
            title = stringResource(R.string.audio_effects_auto_headroom),
            description = stringResource(R.string.audio_effects_auto_headroom_desc),
            checked = settings.autoHeadroom,
            onCheckedChange = { enabled -> editor.settings { it.copy(autoHeadroom = enabled) } },
        )
    }

    // 参数均衡（耳机校正）
    NeriCard {
        SectionIntro(title = stringResource(R.string.audio_effects_peq_title), description = stringResource(R.string.audio_effects_peq_desc))
        SwitchRow(
            title = stringResource(R.string.audio_effects_peq_enabled),
            description = null,
            checked = sound.parametricEnabled,
            onCheckedChange = { enabled -> editor.sound { it.copy(parametricEnabled = enabled) } },
        )
        if (sound.parametricBands.isEmpty()) {
            Note(stringResource(R.string.audio_effects_peq_empty))
        } else {
            sound.parametricBands.forEachIndexed { index, band ->
                val type = ParametricEqBandType.fromStorageValue(band.type)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .then(
                                Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
                            ),
                    ) {
                        Text(
                            text = stringResource(type.labelRes()) + " · " + formatFrequency(band.frequencyHz),
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (band.enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = (if (type.usesGain) formatSignedDb(band.gainDb) + " · " else "") + "Q " + formatQ(band.q),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    SmallActionButton(stringResource(R.string.audio_effects_peq_edit), onClick = { editingBand = index })
                    IconButton(onClick = {
                        editor.sound { current ->
                            current.copy(parametricBands = current.parametricBands.filterIndexed { i, _ -> i != index })
                        }
                    }) {
                        Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.audio_effects_delete_preset))
                    }
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SmallActionButton(stringResource(R.string.audio_effects_peq_add), onClick = { addingBand = true })
            SmallActionButton(
                text = stringResource(R.string.audio_effects_peq_clear),
                onClick = { editor.sound { it.copy(parametricBands = emptyList()) } },
                enabled = sound.parametricBands.isNotEmpty(),
                danger = true,
            )
            SmallActionButton(stringResource(R.string.audio_effects_peq_import), onClick = { showImport = true })
        }
    }

    if (showImport) {
        TextInputDialog(
            title = stringResource(R.string.audio_effects_peq_import),
            initial = "",
            hint = stringResource(R.string.audio_effects_peq_import_hint),
            onConfirm = { text ->
                when (val result = parseAutoEqText(text)) {
                    is AutoEqImportResult.Invalid -> {
                        Toast.makeText(context, R.string.audio_effects_peq_import_failed, Toast.LENGTH_SHORT).show()
                    }
                    is AutoEqImportResult.Parametric -> {
                        editor.sound { it.withAutoEqImport(result) }
                        showImport = false
                        val message = if (result.skippedFilters > 0) {
                            context.getString(R.string.audio_effects_peq_import_skipped, result.bands.size, result.skippedFilters)
                        } else {
                            context.getString(R.string.audio_effects_peq_import_done, result.bands.size)
                        }
                        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                    }
                    is AutoEqImportResult.Graphic -> {
                        editor.sound { it.withAutoEqImport(result) }
                        showImport = false
                        Toast.makeText(context, R.string.audio_effects_peq_import_graphic_done, Toast.LENGTH_SHORT).show()
                    }
                }
            },
            onDismiss = { showImport = false },
        )
    }
    if (addingBand) {
        ParametricBandDialog(
            initial = ParametricEqBand(enabled = true, type = ParametricEqBandType.PEAK.storageValue, frequencyHz = 1_000f, gainDb = 0f, q = 1f),
            onConfirm = { band ->
                editor.sound { current ->
                    val list = current.parametricBands + band
                    current.copy(parametricBands = list.take(10), parametricEnabled = true)
                }
                addingBand = false
            },
            onDismiss = { addingBand = false },
        )
    }
    editingBand?.let { index ->
        val band = sound.parametricBands.getOrNull(index)
        if (band == null) {
            editingBand = null
        } else {
            ParametricBandDialog(
                initial = band,
                onConfirm = { updated ->
                    editor.sound { current ->
                        current.copy(
                            parametricBands = current.parametricBands.mapIndexed { i, old -> if (i == index) updated else old }
                        )
                    }
                    editingBand = null
                },
                onDelete = {
                    editor.sound { current ->
                        current.copy(parametricBands = current.parametricBands.filterIndexed { i, _ -> i != index })
                    }
                    editingBand = null
                },
                onDismiss = { editingBand = null },
            )
        }
    }
}

/** 播放页内嵌均衡器：竖排滑杆 + 实时 dB 读数，布局与 NeriPlayer 的悬浮均衡器一致 */
@Composable
private fun InlineGraphicEqualizer(sound: AudioEffectsSound, enabled: Boolean, editor: EffectsEditor) {
    val textColor = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    Column(modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            AudioEffectsGraphicBandFrequenciesHz.forEachIndexed { index, freq ->
                val gain = sound.equalizerBandsDb.getOrElse(index) { 0f }
                Column(
                    modifier = Modifier.width(56.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = formatSignedDb(gain),
                        style = MaterialTheme.typography.labelSmall,
                        color = textColor,
                        maxLines = 1,
                    )
                    Box(
                        modifier = Modifier.height(156.dp).fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        NeriSlider(
                            value = gain,
                            onValueChange = { raw ->
                                val next = snapToStep(raw, 0.5f)
                                editor.sound { current ->
                                    val bands = current.equalizerBandsDb.toMutableList()
                                    if (index in bands.indices) bands[index] = next
                                    current.copy(equalizerBandsDb = bands)
                                }
                            },
                            valueRange = -12f..12f,
                            enabled = enabled,
                            modifier = Modifier.width(136.dp).rotate(-90f),
                        )
                    }
                    Text(
                        text = formatFrequency(freq),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

private fun nudgeBand(sound: AudioEffectsSound, index: Int, delta: Float, editor: EffectsEditor) {
    editor.sound { current ->
        val bands = current.equalizerBandsDb.toMutableList()
        if (index in bands.indices) {
            bands[index] = snapToStep((bands[index] + delta).coerceIn(-12f, 12f), 0.5f)
        }
        current.copy(equalizerBandsDb = bands)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ParametricBandDialog(
    initial: ParametricEqBand,
    onConfirm: (ParametricEqBand) -> Unit,
    onDismiss: () -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    var band by remember { mutableStateOf(initial.normalized()) }
    val type = ParametricEqBandType.fromStorageValue(band.type)
    val minLog = log10(20f)
    val maxLog = log10(20_000f)
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text(stringResource(R.string.audio_effects_peq_edit)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ParametricEqBandType.entries.forEach { entry ->
                        NeriChoiceChip(
                            label = stringResource(entry.labelRes()),
                            selected = entry == type,
                            onClick = { band = band.copy(type = entry.storageValue) },
                        )
                    }
                }
                SwitchRow(
                    title = stringResource(R.string.audio_effects_peq_band_enabled),
                    description = null,
                    checked = band.enabled,
                    onCheckedChange = { band = band.copy(enabled = it) },
                    modifier = Modifier.padding(horizontal = 0.dp),
                )
                SliderRow(
                    title = stringResource(R.string.audio_effects_peq_frequency),
                    value = log10(band.frequencyHz.coerceIn(20f, 20_000f)),
                    valueRange = minLog..maxLog,
                    formatValue = { v -> formatFrequency(10f.pow(v)) },
                    onValueChange = { v ->
                        val freq = 10f.pow(v)
                        band = band.copy(frequencyHz = (freq / 5f).roundToInt() * 5f)
                    },
                    modifier = Modifier.padding(horizontal = 0.dp),
                )
                if (type.usesGain) {
                    SliderRow(
                        title = stringResource(R.string.audio_effects_peq_gain),
                        value = band.gainDb,
                        valueRange = -24f..24f,
                        step = 0.5f,
                        formatValue = ::formatSignedDb,
                        onValueChange = { band = band.copy(gainDb = it) },
                        modifier = Modifier.padding(horizontal = 0.dp),
                    )
                }
                SliderRow(
                    title = stringResource(R.string.audio_effects_peq_q),
                    value = log10(band.q.coerceIn(0.1f, 20f)),
                    valueRange = log10(0.1f)..log10(20f),
                    formatValue = { v -> formatQ(10f.pow(v)) },
                    onValueChange = { v -> band = band.copy(q = (10f.pow(v) * 100f).roundToInt() / 100f) },
                    modifier = Modifier.padding(horizontal = 0.dp),
                )
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(band) }) { Text(stringResource(R.string.action_confirm)) } },
        dismissButton = {
            Row {
                if (onDelete != null) {
                    TextButton(onClick = onDelete) { Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error) }
                }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
            }
        },
    )
}

// ------------------------------------------------------------------ 3. 音色

@Composable
internal fun ToneTab(sound: AudioEffectsSound, editor: EffectsEditor) {
    val sectionOn = sound.toneEnabled
    NeriCard {
        SectionSwitchRow(
            text = stringResource(R.string.audio_effects_section_switch_tone),
            checked = sectionOn,
            onCheckedChange = { enabled -> editor.sound { it.withSectionEnabled(AudioEffectsSoundSection.TONE, enabled) } },
        )
        SectionIntro(title = stringResource(R.string.audio_effects_tone_title), description = stringResource(R.string.audio_effects_tone_desc))
        SliderRow(
            title = stringResource(R.string.audio_effects_bass),
            value = sound.bassDb,
            valueRange = -12f..12f,
            step = 0.5f,
            enabled = sectionOn,
            formatValue = ::formatSignedDb,
            input = ValueInputs.Db,
            onValueChange = { v -> editor.sound { it.copy(bassDb = v) } },
        )
        SliderRow(
            title = stringResource(R.string.audio_effects_bass_frequency),
            description = stringResource(R.string.audio_effects_bass_frequency_desc),
            value = sound.bassFrequencyHz,
            valueRange = 40f..250f,
            step = 5f,
            enabled = sectionOn,
            formatValue = ::formatFrequency,
            input = ValueInputs.Hz,
            onValueChange = { v -> editor.sound { it.copy(bassFrequencyHz = v) } },
        )
        SliderRow(
            title = stringResource(R.string.audio_effects_treble),
            value = sound.trebleDb,
            valueRange = -12f..12f,
            step = 0.5f,
            enabled = sectionOn,
            formatValue = ::formatSignedDb,
            input = ValueInputs.Db,
            onValueChange = { v -> editor.sound { it.copy(trebleDb = v) } },
        )
        SliderRow(
            title = stringResource(R.string.audio_effects_treble_frequency),
            value = sound.trebleFrequencyHz,
            valueRange = 2_000f..14_000f,
            step = 500f,
            enabled = sectionOn,
            formatValue = ::formatFrequency,
            input = ValueInputs.Hz,
            onValueChange = { v -> editor.sound { it.copy(trebleFrequencyHz = v) } },
        )
        SliderRow(
            title = stringResource(R.string.audio_effects_virtual_bass),
            description = stringResource(R.string.audio_effects_virtual_bass_desc),
            value = sound.virtualBass,
            valueRange = 0f..1f,
            step = 0.01f,
            enabled = sectionOn,
            formatValue = ::formatPercent,
            input = ValueInputs.Percent,
            onValueChange = { v -> editor.sound { it.copy(virtualBass = v) } },
        )
        SliderRow(
            title = stringResource(R.string.audio_effects_virtual_bass_frequency),
            value = sound.virtualBassFrequencyHz,
            valueRange = 50f..200f,
            step = 5f,
            enabled = sectionOn,
            formatValue = ::formatFrequency,
            input = ValueInputs.Hz,
            onValueChange = { v -> editor.sound { it.copy(virtualBassFrequencyHz = v) } },
        )
    }

    NeriCard {
        SectionIntro(title = stringResource(R.string.audio_effects_color_title), description = stringResource(R.string.audio_effects_color_desc))
        SliderRow(
            title = stringResource(R.string.audio_effects_warmth),
            description = stringResource(R.string.audio_effects_warmth_desc),
            value = sound.warmth,
            valueRange = 0f..1f,
            step = 0.01f,
            enabled = sectionOn,
            formatValue = ::formatPercent,
            input = ValueInputs.Percent,
            onValueChange = { v -> editor.sound { it.copy(warmth = v) } },
        )
        SliderRow(
            title = stringResource(R.string.audio_effects_clarity),
            description = stringResource(R.string.audio_effects_clarity_desc),
            value = sound.clarity,
            valueRange = 0f..1f,
            step = 0.01f,
            enabled = sectionOn,
            formatValue = ::formatPercent,
            input = ValueInputs.Percent,
            onValueChange = { v -> editor.sound { it.copy(clarity = v) } },
        )
        SliderRow(
            title = stringResource(R.string.audio_effects_clarity_frequency),
            value = sound.clarityFrequencyHz,
            valueRange = 2_000f..10_000f,
            step = 100f,
            enabled = sectionOn,
            formatValue = ::formatFrequency,
            input = ValueInputs.Hz,
            onValueChange = { v -> editor.sound { it.copy(clarityFrequencyHz = v) } },
        )
        SliderRow(
            title = stringResource(R.string.audio_effects_vocal),
            description = stringResource(R.string.audio_effects_vocal_desc),
            value = sound.vocal,
            valueRange = 0f..1f,
            step = 0.01f,
            enabled = sectionOn,
            formatValue = ::formatPercent,
            input = ValueInputs.Percent,
            onValueChange = { v -> editor.sound { it.copy(vocal = v) } },
        )
        SliderRow(
            title = stringResource(R.string.audio_effects_vocal_removal),
            description = stringResource(R.string.audio_effects_vocal_removal_desc),
            value = sound.vocalRemoval,
            valueRange = 0f..1f,
            step = 0.01f,
            enabled = sectionOn,
            formatValue = ::formatPercent,
            input = ValueInputs.Percent,
            onValueChange = { v -> editor.sound { it.copy(vocalRemoval = v) } },
        )
    }
    ResetSectionRow(stringResource(R.string.audio_effects_tab_tone)) {
        editor.sound { it.withSectionDefaults(AudioEffectsSoundSection.TONE) }
    }
}

// ------------------------------------------------------------------ 4. 空间

@Composable
internal fun SpaceTab(sound: AudioEffectsSound, editor: EffectsEditor) {
    val sectionOn = sound.spaceEnabled
    val offLabel = stringResource(R.string.audio_effects_off)
    NeriCard {
        SectionSwitchRow(
            text = stringResource(R.string.audio_effects_section_switch_space),
            checked = sectionOn,
            onCheckedChange = { enabled -> editor.sound { it.withSectionEnabled(AudioEffectsSoundSection.SPACE, enabled) } },
        )
        SectionIntro(title = stringResource(R.string.audio_effects_space_title), description = stringResource(R.string.audio_effects_space_desc))
        SliderRow(
            title = stringResource(R.string.audio_effects_width),
            description = stringResource(R.string.audio_effects_width_desc),
            value = sound.stereoWidth,
            valueRange = 0f..2f,
            step = 0.05f,
            enabled = sectionOn,
            formatValue = ::formatPercent,
            input = ValueInputs.Percent,
            onValueChange = { v -> editor.sound { it.copy(stereoWidth = v) } },
        )
        SliderRow(
            title = stringResource(R.string.audio_effects_surround),
            description = stringResource(R.string.audio_effects_surround_desc),
            value = sound.surround,
            valueRange = 0f..1f,
            step = 0.01f,
            enabled = sectionOn,
            formatValue = ::formatPercent,
            input = ValueInputs.Percent,
            onValueChange = { v -> editor.sound { it.copy(surround = v) } },
        )
        SliderRow(
            title = stringResource(R.string.audio_effects_crossfeed),
            description = stringResource(R.string.audio_effects_crossfeed_desc),
            value = sound.crossfeed,
            valueRange = 0f..1f,
            step = 0.01f,
            enabled = sectionOn,
            formatValue = ::formatPercent,
            input = ValueInputs.Percent,
            onValueChange = { v -> editor.sound { it.copy(crossfeed = v) } },
        )
    }
    NeriCard {
        SectionIntro(title = stringResource(R.string.audio_effects_reverb), description = stringResource(R.string.audio_effects_reverb_desc))
        SliderRow(
            title = stringResource(R.string.audio_effects_reverb),
            value = sound.reverb,
            valueRange = 0f..1f,
            step = 0.01f,
            enabled = sectionOn,
            formatValue = ::formatPercent,
            input = ValueInputs.Percent,
            onValueChange = { v -> editor.sound { it.copy(reverb = v) } },
        )
        SliderRow(
            title = stringResource(R.string.audio_effects_reverb_room),
            value = sound.reverbRoom,
            valueRange = 0f..1f,
            step = 0.01f,
            enabled = sectionOn && sound.reverb > 0f,
            formatValue = ::formatPercent,
            onValueChange = { v -> editor.sound { it.copy(reverbRoom = v) } },
        )
        SliderRow(
            title = stringResource(R.string.audio_effects_reverb_brightness),
            value = 1f - sound.reverbDamping,
            valueRange = 0f..1f,
            step = 0.01f,
            enabled = sectionOn && sound.reverb > 0f,
            formatValue = ::formatPercent,
            onValueChange = { v -> editor.sound { it.copy(reverbDamping = 1f - v) } },
        )
        SliderRow(
            title = stringResource(R.string.audio_effects_reverb_predelay),
            value = sound.reverbPreDelayMs,
            valueRange = 0f..100f,
            step = 1f,
            enabled = sectionOn && sound.reverb > 0f,
            formatValue = { "${it.roundToInt()} ms" },
            input = ValueInputs.Ms,
            onValueChange = { v -> editor.sound { it.copy(reverbPreDelayMs = v) } },
        )
    }
    NeriCard {
        SliderRow(
            title = stringResource(R.string.audio_effects_mono_bass),
            description = stringResource(R.string.audio_effects_mono_bass_desc),
            value = sound.monoBassHz,
            valueRange = 0f..250f,
            step = 5f,
            enabled = sectionOn,
            formatValue = { if (it < 40f) offLabel else formatFrequency(it) },
            onValueChange = { v -> editor.sound { it.copy(monoBassHz = if (v < 40f) 0f else v) } },
        )
        SwitchRow(
            title = stringResource(R.string.audio_effects_mono),
            description = stringResource(R.string.audio_effects_mono_desc),
            checked = sound.mono,
            enabled = sectionOn,
            onCheckedChange = { v -> editor.sound { it.copy(mono = v) } },
        )
        SwitchRow(
            title = stringResource(R.string.audio_effects_swap),
            description = null,
            checked = sound.swapChannels,
            enabled = sectionOn,
            onCheckedChange = { v -> editor.sound { it.copy(swapChannels = v) } },
        )
    }
    ResetSectionRow(stringResource(R.string.audio_effects_tab_space)) {
        editor.sound { it.withSectionDefaults(AudioEffectsSoundSection.SPACE) }
    }
}

// ------------------------------------------------------------------ 5. 动态

@Composable
internal fun DynamicsTab(sound: AudioEffectsSound, editor: EffectsEditor) {
    val sectionOn = sound.dynamicsEnabled
    var showAdvanced by rememberSaveable { mutableStateOf(false) }
    NeriCard {
        SwitchRow(
            title = stringResource(R.string.audio_effects_section_switch_dynamics),
            description = stringResource(R.string.audio_effects_section_switch_dynamics_desc),
            checked = sectionOn,
            onCheckedChange = { enabled -> editor.sound { it.withSectionEnabled(AudioEffectsSoundSection.DYNAMICS, enabled) } },
        )
        SectionIntro(title = stringResource(R.string.audio_effects_dynamics_title), description = stringResource(R.string.audio_effects_dynamics_desc))
        SwitchRow(
            title = stringResource(R.string.audio_effects_compressor),
            description = stringResource(R.string.audio_effects_compressor_desc),
            checked = sound.compressorEnabled,
            enabled = sectionOn,
            onCheckedChange = { enabled ->
                editor.sound { if (enabled) it.withCompressorAmount(0.35f) else it.copy(compressorEnabled = false) }
            },
        )
        SliderRow(
            title = stringResource(R.string.audio_effects_compressor_strength),
            value = sound.compressorAmount(),
            valueRange = 0f..1f,
            step = 0.01f,
            enabled = sectionOn && sound.compressorEnabled,
            formatValue = ::formatPercent,
            onValueChange = { v -> editor.sound { it.withCompressorAmount(v) } },
        )
        SwitchRow(
            title = stringResource(R.string.audio_effects_compressor_advanced),
            description = null,
            checked = showAdvanced,
            enabled = sectionOn,
            onCheckedChange = { showAdvanced = it },
        )
        if (showAdvanced) {
            SliderRow(
                title = stringResource(R.string.audio_effects_compressor_threshold),
                value = sound.compressorThresholdDb,
                valueRange = -50f..0f,
                step = 0.5f,
                enabled = sectionOn && sound.compressorEnabled,
                formatValue = ::formatSignedDb,
                input = ValueInputs.Db,
                onValueChange = { v -> editor.sound { it.copy(compressorThresholdDb = v) } },
            )
            SliderRow(
                title = stringResource(R.string.audio_effects_compressor_ratio),
                value = sound.compressorRatio,
                valueRange = 1f..20f,
                step = 0.5f,
                enabled = sectionOn && sound.compressorEnabled,
                formatValue = ::formatRatio,
                input = ValueInputs.Ratio,
                onValueChange = { v -> editor.sound { it.copy(compressorRatio = v) } },
            )
            SliderRow(
                title = stringResource(R.string.audio_effects_compressor_attack),
                value = sound.compressorAttackMs,
                valueRange = 0.5f..100f,
                step = 0.5f,
                enabled = sectionOn && sound.compressorEnabled,
                formatValue = ::formatMillisecondsText,
                input = ValueInputs.Ms,
                onValueChange = { v -> editor.sound { it.copy(compressorAttackMs = v) } },
            )
            SliderRow(
                title = stringResource(R.string.audio_effects_compressor_release),
                value = sound.compressorReleaseMs,
                valueRange = 20f..1_000f,
                step = 5f,
                enabled = sectionOn && sound.compressorEnabled,
                formatValue = { "${it.roundToInt()} ms" },
                input = ValueInputs.Ms,
                onValueChange = { v -> editor.sound { it.copy(compressorReleaseMs = v) } },
            )
            SliderRow(
                title = stringResource(R.string.audio_effects_compressor_knee),
                value = sound.compressorKneeDb,
                valueRange = 0f..18f,
                step = 1f,
                enabled = sectionOn && sound.compressorEnabled,
                formatValue = { "${it.roundToInt()} dB" },
                input = ValueInputs.Db,
                onValueChange = { v -> editor.sound { it.copy(compressorKneeDb = v) } },
            )
            SliderRow(
                title = stringResource(R.string.audio_effects_compressor_makeup),
                value = sound.compressorMakeupDb,
                valueRange = 0f..18f,
                step = 0.5f,
                enabled = sectionOn && sound.compressorEnabled,
                formatValue = { "+${String.format(java.util.Locale.US, "%.1f", it)} dB" },
                input = ValueInputs.Db,
                onValueChange = { v -> editor.sound { it.copy(compressorMakeupDb = v) } },
            )
        }
        SliderRow(
            title = stringResource(R.string.audio_effects_output_gain),
            description = stringResource(R.string.audio_effects_output_gain_desc),
            value = sound.outputGainDb,
            valueRange = -12f..12f,
            step = 0.5f,
            enabled = sectionOn,
            formatValue = ::formatSignedDb,
            input = ValueInputs.Db,
            onValueChange = { v -> editor.sound { it.copy(outputGainDb = v) } },
        )
    }
    NeriCard {
        SwitchRow(
            title = stringResource(R.string.audio_effects_limiter),
            description = stringResource(R.string.audio_effects_limiter_desc),
            checked = sound.limiterEnabled,
            enabled = sectionOn,
            onCheckedChange = { v -> editor.sound { it.copy(limiterEnabled = v) } },
        )
        SliderRow(
            title = stringResource(R.string.audio_effects_limiter_ceiling),
            value = sound.limiterCeilingDb,
            valueRange = -6f..0f,
            step = 0.5f,
            enabled = sectionOn && sound.limiterEnabled,
            formatValue = ::formatSignedDb,
            input = ValueInputs.Db,
            onValueChange = { v -> editor.sound { it.copy(limiterCeilingDb = v) } },
        )
        SliderRow(
            title = stringResource(R.string.audio_effects_limiter_release),
            value = sound.limiterReleaseMs,
            valueRange = 20f..500f,
            step = 5f,
            enabled = sectionOn && sound.limiterEnabled,
            formatValue = { "${it.roundToInt()} ms" },
            input = ValueInputs.Ms,
            onValueChange = { v -> editor.sound { it.copy(limiterReleaseMs = v) } },
        )
    }
    ResetSectionRow(stringResource(R.string.audio_effects_tab_dynamics)) {
        editor.sound { it.withSectionDefaults(AudioEffectsSoundSection.DYNAMICS) }
    }
}

private fun formatMillisecondsText(ms: Float): String =
    if (ms < 10f) String.format(java.util.Locale.US, "%.1f ms", ms) else "${ms.roundToInt()} ms"

// ------------------------------------------------------------------ 6. 扬声器

@Composable
internal fun SpeakerTab(settings: AudioEffectsSettings, profile: AudioEffectsProfile, route: AudioOutputRoute, editor: EffectsEditor) {
    val speaker = settings.speaker
    val active = speaker.enabled && profile.enabled && route == AudioOutputRoute.SPEAKER
    NeriCard {
        SectionIntro(
            title = stringResource(R.string.audio_effects_speaker_title),
            description = stringResource(R.string.audio_effects_speaker_desc),
        )
        if (route != AudioOutputRoute.SPEAKER) Note(stringResource(R.string.audio_effects_speaker_inactive))
        if (!profile.enabled) Note(stringResource(R.string.audio_effects_speaker_master_off))
        SwitchRow(
            title = stringResource(R.string.audio_effects_speaker_enabled),
            description = null,
            checked = speaker.enabled,
            onCheckedChange = { enabled -> editor.speaker { it.copy(enabled = enabled) } },
        )
        Text(
            text = stringResource(R.string.audio_effects_speaker_size),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
        val sizes = SpeakerSize.entries
        SegmentedTabs(
            labels = sizes.map { stringResource(it.labelRes()) },
            selectedIndex = sizes.indexOf(SpeakerSize.fromStorageValue(speaker.size)),
            onSelected = { index -> editor.speaker { it.copy(size = sizes[index].storageValue, protectionHz = 0f) } },
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
            enabled = speaker.enabled,
        )
        SliderRow(
            title = stringResource(R.string.audio_effects_speaker_bass),
            description = stringResource(R.string.audio_effects_speaker_bass_desc),
            value = speaker.bassHarmonics,
            valueRange = 0f..1f,
            step = 0.01f,
            enabled = active,
            formatValue = ::formatPercent,
            onValueChange = { v -> editor.speaker { it.copy(bassHarmonics = v) } },
        )
        SliderRow(
            title = stringResource(R.string.audio_effects_speaker_loudness),
            description = stringResource(R.string.audio_effects_speaker_loudness_desc),
            value = speaker.loudness,
            valueRange = 0f..1f,
            step = 0.01f,
            enabled = active,
            formatValue = ::formatPercent,
            onValueChange = { v -> editor.speaker { it.copy(loudness = v) } },
        )
        SliderRow(
            title = stringResource(R.string.audio_effects_speaker_clarity),
            value = speaker.clarity,
            valueRange = 0f..1f,
            step = 0.01f,
            enabled = active,
            formatValue = ::formatPercent,
            onValueChange = { v -> editor.speaker { it.copy(clarity = v) } },
        )
        SliderRow(
            title = stringResource(R.string.audio_effects_speaker_expand),
            value = speaker.stereoExpand,
            valueRange = 0f..1f,
            step = 0.01f,
            enabled = active,
            formatValue = ::formatPercent,
            onValueChange = { v -> editor.speaker { it.copy(stereoExpand = v) } },
        )
        SliderRow(
            title = stringResource(R.string.audio_effects_speaker_protection),
            description = stringResource(R.string.audio_effects_speaker_protection_desc),
            value = speaker.effectiveProtectionHz(),
            valueRange = 40f..400f,
            step = 5f,
            enabled = active,
            formatValue = ::formatFrequency,
            onValueChange = { v -> editor.speaker { it.copy(protectionHz = v) } },
        )
    }
    ResetSectionRow(stringResource(R.string.audio_effects_tab_speaker)) {
        editor.speaker { it.copy(protectionHz = 0f, bassHarmonics = 0.5f, loudness = 0.4f, clarity = 0.3f, stereoExpand = 0.3f) }
    }
}

// ------------------------------------------------------------------ 7. 倍速

private val SpeedQuickValues = listOf(0.5f, 0.75f, 0.85f, 0.95f, 1f, 1.05f, 1.1f, 1.25f, 1.5f, 2f)
private val PitchQuickSemitones = listOf(-3f, -1f, 0f, 1f, 3f)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SpeedTab(
    controller: EffectsController,
    soundState: PlaybackSoundState,
    settings: AudioEffectsSettings,
) {
    val linked = settings.speedPitchLinked
    val enabled = settings.speedEnabled
    val shownSpeed = if (enabled) soundState.speed else settings.storedSpeed
    val shownPitch = if (enabled) soundState.pitch else settings.storedPitch
    val semitones = pitchToSemitoneOffset(shownPitch)
    val resources = LocalContext.current.resources

    NeriCard {
        SwitchRow(
            title = stringResource(R.string.audio_effects_section_switch_speed),
            description = stringResource(R.string.audio_effects_section_switch_speed_desc),
            checked = enabled,
            onCheckedChange = { controller.setSpeedSectionEnabled(it) },
        )
        SectionIntro(title = stringResource(R.string.audio_effects_speed_title), description = stringResource(R.string.audio_effects_speed_desc))
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SpeedQuickValues.forEach { value ->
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
        if (!linked) {
            FlowRow(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PitchQuickSemitones.forEach { value ->
                    NeriChoiceChip(
                        label = formatSemitones(value),
                        selected = abs(semitones - value) < 0.25f,
                        enabled = enabled,
                        onClick = { controller.setPitch(semitoneOffsetToPitch(value)) },
                    )
                }
            }
        }
        SwitchRow(
            title = stringResource(R.string.audio_effects_speed_pitch_linked),
            description = stringResource(R.string.audio_effects_speed_pitch_linked_desc),
            checked = linked,
            onCheckedChange = { newLinked ->
                controller.update { it.copy(speedPitchLinked = newLinked) }
                if (newLinked) {
                    controller.changeSpeed(shownSpeed, linked = true)
                } else {
                    controller.setPitch(1f)
                }
            },
        )
        if (linked) Note(stringResource(R.string.audio_effects_speed_pitch_linked_note))
    }
    ResetSectionRow(stringResource(R.string.audio_effects_tab_speed)) { controller.resetSpeedAndPitch() }
}

// ------------------------------------------------------------------ 8. 高级

@Composable
internal fun AdvancedTab(settings: AudioEffectsSettings, route: AudioOutputRoute, profile: AudioEffectsProfile, editor: EffectsEditor, controller: EffectsController) {
    var confirmReset by remember { mutableStateOf(false) }
    val modes = AudioEffectsPowerMode.entries
    val mode = AudioEffectsPowerMode.fromStorageValue(settings.powerMode)
    NeriCard {
        SectionIntro(
            title = stringResource(R.string.audio_effects_advanced_title),
            description = stringResource(R.string.audio_effects_power_note),
        )
        Note(stringResource(R.string.audio_effects_power_mode))
        SegmentedTabs(
            labels = modes.map { stringResource(it.labelRes()) },
            selectedIndex = modes.indexOf(mode),
            onSelected = { index -> editor.settings { it.copy(powerMode = modes[index].storageValue) } },
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )
        Note(stringResource(mode.descriptionRes()))
        SwitchRow(
            title = stringResource(R.string.audio_effects_per_output),
            description = stringResource(R.string.audio_effects_per_output_desc),
            checked = settings.perOutputEnabled,
            onCheckedChange = { enabled -> editor.setPerOutputEnabled(enabled) },
        )
        Note(stringResource(R.string.audio_effects_route_format, stringResource(route.labelRes())))
        Note(stringResource(R.string.audio_effects_native_ready))
    }
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.End,
    ) {
        SmallActionButton(stringResource(R.string.audio_effects_reset_all), onClick = { confirmReset = true }, danger = true)
    }
    if (confirmReset) {
        ConfirmDialog(
            title = stringResource(R.string.audio_effects_reset_all),
            text = stringResource(R.string.audio_effects_reset_all_confirm),
            onConfirm = {
                confirmReset = false
                editor.resetAllForCurrentRoute()
                controller.resetSpeedAndPitch()
            },
            onDismiss = { confirmReset = false },
        )
    }
    Spacer(Modifier.height(8.dp))
}