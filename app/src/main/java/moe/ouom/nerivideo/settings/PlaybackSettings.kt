package moe.ouom.nerivideo.settings

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs

/** HDR→SDR 色彩映射后的画面校准参数（GL 归一化域，作用于 0..1 的 SDR RGB） */
data class HdrCalibration(
    val brightness: Float = 0f,   // -0.5 .. 0.5，线性亮度偏移
    val contrast: Float = 1f,     // 0.5 .. 1.5，以 0.5 中灰为轴
    val saturation: Float = 1f,   // 0 .. 2
    val warmth: Float = 0f,       // -1 .. 1，负值偏冷（蓝↑红↓），正值偏暖
) {
    val isNeutral: Boolean
        get() = abs(brightness) < 1e-4f && abs(contrast - 1f) < 1e-4f &&
            abs(saturation - 1f) < 1e-4f && abs(warmth) < 1e-4f

    fun roughlyEquals(other: HdrCalibration): Boolean =
        abs(brightness - other.brightness) < 1e-3f &&
            abs(contrast - other.contrast) < 1e-3f &&
            abs(saturation - other.saturation) < 1e-3f &&
            abs(warmth - other.warmth) < 1e-3f
}

enum class CalibrationPreset(val calibration: HdrCalibration) {
    STANDARD(HdrCalibration()),
    CINEMA(HdrCalibration(brightness = -0.04f, contrast = 1.08f, saturation = 1.05f, warmth = -0.08f)),
    BRIGHT(HdrCalibration(brightness = 0.06f, contrast = 1.02f, saturation = 1.05f, warmth = 0.04f)),
    VIVID(HdrCalibration(brightness = 0.02f, contrast = 1.10f, saturation = 1.25f, warmth = 0f)),
    ;

    fun matches(calibration: HdrCalibration): Boolean = this.calibration.roughlyEquals(calibration)
}

enum class SubtitleFont(val family: String) {
    DEFAULT("sans-serif"),
    SERIF("serif"),
    MONOSPACE("monospace"),
}

enum class SubtitleOutline {
    NONE,
    SHADOW,
    OUTLINE,
}

/** 文本字幕（SRT / VTT / 关闭 libass 后的 ASS 文本轨）的自定义样式 */
data class SubtitleStyleSettings(
    val fontSizeSp: Float = 16f,           // 12 .. 42
    val bold: Boolean = false,
    val font: SubtitleFont = SubtitleFont.DEFAULT,
    val textColor: Int = 0xFFFFFFFF.toInt(),
    val outline: SubtitleOutline = SubtitleOutline.SHADOW,
    val outlineColor: Int = 0xFF000000.toInt(),
    val backgroundEnabled: Boolean = true,
    val backgroundOpacity: Float = 0.55f,  // 0 .. 1
    val bottomMargin: Float = 0.08f,       // 0 .. 0.35，底部留白占画面高度比例
)

data class PlaybackSettings(
    /** HDR 片源 → SDR 输出（解码器硬件色调映射优先，失败时回退 OpenGL 色调映射） */
    val hdrToneMapping: Boolean = true,
    /** 播放时锁定 SDR 窗口色彩模式并把 HDR headroom 压到 0，避免激发屏幕全局高亮 */
    val forceSdrWindow: Boolean = true,
    /** 画面校准（对比度 / 饱和度 / 亮度 / 色温） */
    val calibration: HdrCalibration = HdrCalibration(),
    /** 文本字幕样式 */
    val subtitleStyle: SubtitleStyleSettings = SubtitleStyleSettings(),
    /** ASS / SSA 交给 libass 原生渲染（保留特效字幕样式）；关闭后改用文本渲染套用自定义样式 */
    val nativeAssRendering: Boolean = false,
    /** 帧率匹配（Content FPS → 屏幕刷新率提示，降低掉帧与功耗） */
    val frameRateMatching: Boolean = true,
    /** 低功耗本地缓冲策略（较小缓冲、更短起播延迟） */
    val lowPowerBuffering: Boolean = true,
    /** 探测为 SDR 的片源跳过 OpenGL 管线直通硬解输出（零 GL 开销） */
    val sdrBypassGl: Boolean = true,
    /** 自定义音频延迟（毫秒）：正值=声音比画面慢，负值=声音比画面快；范围 ±3000ms */
    val audioDelayMs: Int = 0,
    /** v1.1.7：GL 管线内锐化强度 0..1（默认 0.30；HDR 走 GL 色调映射时自动生效，SDR 直通不启用） */
    val sharpenStrength: Float = 0.30f,
    /** v1.3.1：实时功耗监测（默认关闭，关闭时不采样以省电） */
    val powerMonitorEnabled: Boolean = false,
)

/**
 * 播放设置单例存储（SharedPreferences: neri_video_playback）。
 * 全应用共享，播放器与设置页都通过 StateFlow 实时同步。
 */
object PlaybackSettingsStore {

    private const val PREFS_NAME = "neri_video_playback"

    private val _settings = MutableStateFlow(PlaybackSettings())
    val settings: StateFlow<PlaybackSettings> = _settings.asStateFlow()

    @Volatile
    private var prefs: SharedPreferences? = null

    fun get(context: Context): PlaybackSettingsStore {
        init(context)
        return this
    }

    @Synchronized
    fun init(context: Context) {
        if (prefs != null) return
        val p = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs = p
        var loaded = read(p)
        // v1.2.1 迁移：默认改回 Media3 文本字幕渲染 + 正常字号。
        // 旧版初始化时曾把 nativeAssRendering=true 写入配置，这里统一迁移一次；
        // 字号仍停留在旧默认 22sp 的也一起降到 16sp（用户自己改过的其他数值保留）。
        if (p.getInt("settings_version", 1) < 2) {
            val migratedStyle = loaded.subtitleStyle.copy(
                fontSizeSp = if (abs(loaded.subtitleStyle.fontSizeSp - 22f) < 0.01f) 16f else loaded.subtitleStyle.fontSizeSp,
            )
            loaded = loaded.copy(nativeAssRendering = false, subtitleStyle = migratedStyle)
            p.edit()
                .putBoolean("sub_native_ass", false)
                .putFloat("sub_size", migratedStyle.fontSizeSp)
                .putInt("settings_version", 2)
                .apply()
        }
        _settings.value = loaded
    }

    fun update(transform: (PlaybackSettings) -> PlaybackSettings) {
        val next = transform(_settings.value)
        if (next == _settings.value) return
        _settings.value = next
        prefs?.let { write(it, next) }
    }

    private fun read(p: SharedPreferences): PlaybackSettings {
        val style = SubtitleStyleSettings(
            fontSizeSp = p.getFloat("sub_size", 16f).coerceIn(12f, 42f),
            bold = p.getBoolean("sub_bold", false),
            font = runCatching { SubtitleFont.valueOf(p.getString("sub_font", SubtitleFont.DEFAULT.name)!!) }
                .getOrDefault(SubtitleFont.DEFAULT),
            textColor = p.getInt("sub_color", 0xFFFFFFFF.toInt()),
            outline = runCatching { SubtitleOutline.valueOf(p.getString("sub_outline", SubtitleOutline.SHADOW.name)!!) }
                .getOrDefault(SubtitleOutline.SHADOW),
            outlineColor = p.getInt("sub_outline_color", 0xFF000000.toInt()),
            backgroundEnabled = p.getBoolean("sub_bg", true),
            backgroundOpacity = p.getFloat("sub_bg_alpha", 0.55f).coerceIn(0f, 1f),
            bottomMargin = p.getFloat("sub_bottom", 0.08f).coerceIn(0f, 0.35f),
        )
        val calibration = HdrCalibration(
            brightness = p.getFloat("hdr_brightness", 0f).coerceIn(-0.5f, 0.5f),
            contrast = p.getFloat("hdr_contrast", 1f).coerceIn(0.5f, 1.5f),
            saturation = p.getFloat("hdr_saturation", 1f).coerceIn(0f, 2f),
            warmth = p.getFloat("hdr_warmth", 0f).coerceIn(-1f, 1f),
        )
        return PlaybackSettings(
            hdrToneMapping = p.getBoolean("hdr_tone_mapping", true),
            forceSdrWindow = p.getBoolean("hdr_force_sdr_window", true),
            calibration = calibration,
            subtitleStyle = style,
            nativeAssRendering = p.getBoolean("sub_native_ass", false),
            frameRateMatching = p.getBoolean("perf_frame_rate", true),
            lowPowerBuffering = p.getBoolean("perf_low_power_buffer", true),
            sdrBypassGl = p.getBoolean("perf_sdr_bypass_gl", true),
            audioDelayMs = p.getInt("sync_audio_delay_ms", 0)
                .coerceIn(moe.ouom.nerivideo.player.PlaybackSettingsLimits.MIN_AUDIO_DELAY_MS, moe.ouom.nerivideo.player.PlaybackSettingsLimits.MAX_AUDIO_DELAY_MS),
            sharpenStrength = p.getFloat("hdr_sharpen", 0.30f).coerceIn(0f, 1f),
            powerMonitorEnabled = p.getBoolean("perf_power_monitor", false),
        )
    }

    private fun write(p: SharedPreferences, s: PlaybackSettings) {
        p.edit()
            .putBoolean("hdr_tone_mapping", s.hdrToneMapping)
            .putBoolean("hdr_force_sdr_window", s.forceSdrWindow)
            .putFloat("hdr_brightness", s.calibration.brightness)
            .putFloat("hdr_contrast", s.calibration.contrast)
            .putFloat("hdr_saturation", s.calibration.saturation)
            .putFloat("hdr_warmth", s.calibration.warmth)
            .putFloat("sub_size", s.subtitleStyle.fontSizeSp)
            .putBoolean("sub_bold", s.subtitleStyle.bold)
            .putString("sub_font", s.subtitleStyle.font.name)
            .putInt("sub_color", s.subtitleStyle.textColor)
            .putString("sub_outline", s.subtitleStyle.outline.name)
            .putInt("sub_outline_color", s.subtitleStyle.outlineColor)
            .putBoolean("sub_bg", s.subtitleStyle.backgroundEnabled)
            .putFloat("sub_bg_alpha", s.subtitleStyle.backgroundOpacity)
            .putFloat("sub_bottom", s.subtitleStyle.bottomMargin)
            .putBoolean("sub_native_ass", s.nativeAssRendering)
            .putBoolean("perf_frame_rate", s.frameRateMatching)
            .putBoolean("perf_low_power_buffer", s.lowPowerBuffering)
            .putBoolean("perf_sdr_bypass_gl", s.sdrBypassGl)
            .putInt("sync_audio_delay_ms", s.audioDelayMs)
            .putBoolean("perf_power_monitor", s.powerMonitorEnabled)
            .putInt("settings_version", 2)
            .putFloat("hdr_sharpen", s.sharpenStrength)
            .apply()
    }
}