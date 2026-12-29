package moe.ouom.nerivideo.ui.effects

import androidx.annotation.StringRes
import moe.ouom.neriplayer.data.model.playback.effects.AudioEffectsInactiveReason
import moe.ouom.neriplayer.data.model.playback.effects.AudioEffectsPowerMode
import moe.ouom.neriplayer.data.model.playback.effects.AudioEffectsPresetCategory
import moe.ouom.neriplayer.data.model.playback.effects.AudioEffectsPresetIds
import moe.ouom.neriplayer.data.model.playback.effects.AudioEffectsProfile
import moe.ouom.neriplayer.data.model.playback.effects.AudioEffectsRuntimeStats
import moe.ouom.neriplayer.data.model.playback.effects.AudioEffectsSettings
import moe.ouom.neriplayer.data.model.playback.effects.AudioEffectsSound
import moe.ouom.neriplayer.data.model.playback.effects.AudioOutputRoute
import moe.ouom.neriplayer.data.model.playback.effects.ParametricEqBandType
import moe.ouom.neriplayer.data.model.playback.effects.SpeakerOptimizerSettings
import moe.ouom.neriplayer.data.model.playback.effects.SpeakerSize
import moe.ouom.neriplayer.data.model.playback.effects.updateProfileFor
import moe.ouom.neriplayer.data.model.playback.effects.withDeviceBinding
import moe.ouom.nerivideo.R
import moe.ouom.nerivideo.effects.EffectsController

/**
 * 所有音效修改都按当前输出设备写入对应配置，并由 EffectsController 统一防抖保存。
 * 对应 NeriPlayer 的 AudioEffectsEditor。
 */
class EffectsEditor(
    private val controller: EffectsController,
    val route: AudioOutputRoute,
) {
    fun settings(transform: (AudioEffectsSettings) -> AudioEffectsSettings) = controller.update(transform)

    fun profile(transform: (AudioEffectsProfile) -> AudioEffectsProfile) =
        controller.update { it.updateProfileFor(route, null, transform) }

    /** 手动调任意音色参数都会自动开启音效并标记为自定义 */
    fun sound(transform: (AudioEffectsSound) -> AudioEffectsSound) =
        profile { it.copy(enabled = true, presetId = AudioEffectsPresetIds.CUSTOM, sound = transform(it.sound)) }

    fun speaker(transform: (SpeakerOptimizerSettings) -> SpeakerOptimizerSettings) =
        controller.update { it.copy(speaker = transform(it.speaker)) }

    fun setMasterEnabled(enabled: Boolean) = profile { it.copy(enabled = enabled) }

    fun resetAllForCurrentRoute() {
        controller.update { current ->
            val cleared = AudioEffectsProfile()
            if (!current.perOutputEnabled) {
                current.copy(main = cleared)
            } else {
                current.copy(
                    outputProfiles = current.outputProfiles + (route.storageValue to cleared),
                )
            }
        }
    }

    fun setPerOutputEnabled(enabled: Boolean) {
        controller.update { current ->
            val next = if (enabled) {
                current.copy(perOutputEnabled = true).let { withProfile ->
                    val routeProfile = current.main
                    withProfile.copy(outputProfiles = withProfile.outputProfiles + (route.storageValue to routeProfile))
                }
            } else {
                current.copy(perOutputEnabled = false)
            }
            next.withDeviceBinding(moe.ouom.neriplayer.data.model.playback.effects.AudioEffectsOutput(route), false)
        }
    }
}

@StringRes
fun AudioEffectsPresetCategory?.tabLabelRes(): Int = when (this) {
    AudioEffectsPresetCategory.STYLE -> R.string.audio_effects_preset_tab_style
    AudioEffectsPresetCategory.TONE -> R.string.audio_effects_preset_tab_tone
    AudioEffectsPresetCategory.SCENE -> R.string.audio_effects_preset_tab_scene
    AudioEffectsPresetCategory.DEVICE -> R.string.audio_effects_preset_tab_device
    null -> R.string.audio_effects_preset_tab_mine
}

@StringRes
fun presetNameRes(id: String): Int = when (id) {
    AudioEffectsPresetIds.FLAT -> R.string.audio_effects_preset_flat
    AudioEffectsPresetIds.CUSTOM -> R.string.audio_effects_preset_custom
    "pop" -> R.string.audio_effects_preset_pop
    "rock" -> R.string.audio_effects_preset_rock
    "classical" -> R.string.audio_effects_preset_classical
    "jazz" -> R.string.audio_effects_preset_jazz
    "electronic" -> R.string.audio_effects_preset_electronic
    "hip_hop" -> R.string.audio_effects_preset_hip_hop
    "rnb" -> R.string.audio_effects_preset_rnb
    "folk" -> R.string.audio_effects_preset_folk
    "metal" -> R.string.audio_effects_preset_metal
    "acg" -> R.string.audio_effects_preset_acg
    "piano" -> R.string.audio_effects_preset_piano
    "vocal_boost" -> R.string.audio_effects_preset_vocal_boost
    "bass_boost" -> R.string.audio_effects_preset_bass_boost
    "deep_bass" -> R.string.audio_effects_preset_deep_bass
    "treble_boost" -> R.string.audio_effects_preset_treble_boost
    "warm" -> R.string.audio_effects_preset_warm
    "live" -> R.string.audio_effects_preset_live
    "concert_hall" -> R.string.audio_effects_preset_concert_hall
    "cinema" -> R.string.audio_effects_preset_cinema
    "surround_3d" -> R.string.audio_effects_preset_surround_3d
    "karaoke" -> R.string.audio_effects_preset_karaoke
    "night" -> R.string.audio_effects_preset_night
    "spoken" -> R.string.audio_effects_preset_spoken
    "loudness_max" -> R.string.audio_effects_preset_loudness_max
    "headphone_hifi" -> R.string.audio_effects_preset_headphone_hifi
    "studio" -> R.string.audio_effects_preset_studio
    "car" -> R.string.audio_effects_preset_car
    "small_speaker" -> R.string.audio_effects_preset_small_speaker
    else -> R.string.audio_effects_preset_custom
}

@StringRes
fun AudioOutputRoute.labelRes(): Int = when (this) {
    AudioOutputRoute.SPEAKER -> R.string.audio_effects_route_speaker
    AudioOutputRoute.WIRED -> R.string.audio_effects_route_wired
    AudioOutputRoute.BLUETOOTH -> R.string.audio_effects_route_bluetooth
    AudioOutputRoute.USB -> R.string.audio_effects_route_usb
    AudioOutputRoute.HDMI -> R.string.audio_effects_route_hdmi
    AudioOutputRoute.OTHER -> R.string.audio_effects_route_other
}

@StringRes
fun AudioEffectsPowerMode.labelRes(): Int = when (this) {
    AudioEffectsPowerMode.ECO -> R.string.audio_effects_power_eco
    AudioEffectsPowerMode.BALANCED -> R.string.audio_effects_power_balanced
    AudioEffectsPowerMode.HIGH -> R.string.audio_effects_power_high
}

@StringRes
fun AudioEffectsPowerMode.descriptionRes(): Int = when (this) {
    AudioEffectsPowerMode.ECO -> R.string.audio_effects_power_eco_desc
    AudioEffectsPowerMode.BALANCED -> R.string.audio_effects_power_balanced_desc
    AudioEffectsPowerMode.HIGH -> R.string.audio_effects_power_high_desc
}

@StringRes
fun SpeakerSize.labelRes(): Int = when (this) {
    SpeakerSize.PHONE -> R.string.audio_effects_speaker_size_phone
    SpeakerSize.TABLET -> R.string.audio_effects_speaker_size_tablet
    SpeakerSize.LARGE -> R.string.audio_effects_speaker_size_large
}

@StringRes
fun ParametricEqBandType.labelRes(): Int = when (this) {
    ParametricEqBandType.PEAK -> R.string.audio_effects_filter_peak
    ParametricEqBandType.LOW_SHELF -> R.string.audio_effects_filter_low_shelf
    ParametricEqBandType.HIGH_SHELF -> R.string.audio_effects_filter_high_shelf
    ParametricEqBandType.LOW_PASS -> R.string.audio_effects_filter_low_pass
    ParametricEqBandType.HIGH_PASS -> R.string.audio_effects_filter_high_pass
    ParametricEqBandType.NOTCH -> R.string.audio_effects_filter_notch
    ParametricEqBandType.BAND_PASS -> R.string.audio_effects_filter_band_pass
}

sealed interface AudioEffectsStatus {
    data class Processing(val sampleRateKhz: String?, val cpuLoad: String) : AudioEffectsStatus
    data class Bypassed(@StringRes val messageRes: Int) : AudioEffectsStatus
}

/** 把运行时状态翻译成一句用户看得懂的话（NeriPlayer 原版逻辑） */
fun resolveAudioEffectsStatus(stats: AudioEffectsRuntimeStats): AudioEffectsStatus {
    if (stats.active) {
        val rate = stats.sampleRate.takeIf { it > 0 }?.let { moe.ouom.nerivideo.ui.components.formatSampleRateKhz(it) }
        return AudioEffectsStatus.Processing(rate, moe.ouom.nerivideo.ui.components.formatCpuLoad(stats.cpuLoadPercent))
    }
    val res = when (stats.inactiveReason) {
        AudioEffectsInactiveReason.NEUTRAL -> R.string.audio_effects_status_neutral
        AudioEffectsInactiveReason.USB_EXCLUSIVE -> R.string.audio_effects_status_disabled
        AudioEffectsInactiveReason.UNSUPPORTED_FORMAT -> R.string.audio_effects_status_unsupported
        AudioEffectsInactiveReason.NATIVE_UNAVAILABLE -> R.string.audio_effects_status_native_unavailable
        AudioEffectsInactiveReason.PROCESSING_FAILED -> R.string.audio_effects_status_processing_failed
        AudioEffectsInactiveReason.DISABLED, null -> R.string.audio_effects_status_disabled
    }
    return AudioEffectsStatus.Bypassed(res)
}

fun shouldShowLimiterNotice(stats: AudioEffectsRuntimeStats): Boolean =
    stats.active && stats.limiterReductionDb >= 0.5f