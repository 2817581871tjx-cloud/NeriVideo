package moe.ouom.nerivideo.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.util.Locale
import kotlin.math.roundToInt
import moe.ouom.nerivideo.player.PlaybackSettingsLimits
import moe.ouom.nerivideo.settings.CalibrationPreset
import moe.ouom.nerivideo.settings.HdrCalibration
import moe.ouom.nerivideo.player.DeviceProfile
import moe.ouom.nerivideo.settings.PlaybackSettings
import moe.ouom.nerivideo.settings.PlaybackSettingsStore
import moe.ouom.nerivideo.settings.SubtitleFont
import moe.ouom.nerivideo.settings.SubtitleOutline
import moe.ouom.nerivideo.settings.SubtitleStyleSettings
import moe.ouom.nerivideo.ui.components.NeriCard
import moe.ouom.nerivideo.ui.components.NeriChoiceChip
import moe.ouom.nerivideo.ui.components.NeriTopBar
import moe.ouom.nerivideo.ui.components.Note
import moe.ouom.nerivideo.ui.components.SectionIntro
import moe.ouom.nerivideo.ui.components.SliderRow
import moe.ouom.nerivideo.ui.components.SmallActionButton
import moe.ouom.nerivideo.ui.components.SwitchRow
import moe.ouom.nerivideo.ui.components.ValueInput
import moe.ouom.nerivideo.ui.subtitle.SubtitleStylePreview

val SubtitleTextColors = listOf(
    0xFFFFFFFF.toInt() to "白色",
    0xFFFFEB3B.toInt() to "黄色",
    0xFF64D2FF.toInt() to "天蓝",
    0xFF7CF29C.toInt() to "薄荷绿",
    0xFFFF9EC7.toInt() to "粉色",
    0xFFFFB86B.toInt() to "橙色",
    0xFFD5D5D5.toInt() to "浅灰",
)

val SubtitleOutlineColors = listOf(
    0xFF000000.toInt() to "黑色",
    0xFF2B2B2B.toInt() to "深灰",
    0xFFFFFFFF.toInt() to "白色",
    0xFF0A1A3A.toInt() to "深蓝",
)

private val HdrPercentInput = ValueInput("%", 0, toDisplay = { it * 100f }, fromDisplay = { it / 100f })

/** 完整「HDR 校准 / 字幕样式 / 性能功耗」设置页 */
@Composable
fun PlaybackSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val store = PlaybackSettingsStore.get(context)
    val settings by store.settings.collectAsStateWithLifecycle()
    val tabTitles = listOf("HDR 校准", "字幕样式", "音画同步", "性能功耗")
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { NeriTopBar(title = "播放、字幕与性能", onBack = onBack) },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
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
                    .padding(top = 4.dp, bottom = 36.dp),
            ) {
                when (selectedTab) {
                    0 -> HdrCalibrationPanel(settings, store)
                    1 -> SubtitleStylePanel(settings, store, showPreview = true)
                    2 -> AudioSyncPanel(settings, store)
                    3 -> PerformancePanel(settings, store)
                }
            }
        }
    }
}

// ------------------------------------------------------------------ HDR 校准

@Composable
fun HdrCalibrationPanel(settings: PlaybackSettings, store: PlaybackSettingsStore) {
    val calibration = settings.calibration
    // 面板可能在底部弹窗里滚动嵌套，这里只放内容不套外层滚动
    Column(modifier = Modifier.fillMaxWidth()) {
        NeriCard {
            SwitchRow(
                title = "HDR → SDR 色调映射",
                description = "HDR 片源统一输出 SDR 画面：优先让硬件解码器直接做色调映射（零 GPU 开销），解码器不支持时自动切到 OpenGL 色调映射兜底",
                checked = settings.hdrToneMapping,
                onCheckedChange = { enabled -> store.update { it.copy(hdrToneMapping = enabled) } },
            )
            SwitchRow(
                title = "强制 SDR 窗口输出（防止激发全局高亮）",
                description = "播放时把窗口色彩模式锁定为 SDR，并把 SurfaceView / 窗口的 HDR headroom 设为 0，避免 HDR 片源触发屏幕全局峰值亮度",
                checked = settings.forceSdrWindow,
                onCheckedChange = { enabled -> store.update { it.copy(forceSdrWindow = enabled) } },
            )
        }
        SectionIntro(
            title = "色彩映射校准",
            description = "作用于最终 SDR 画面的单通道颜色矩阵（对比度 / 饱和度 / 亮度 / 色温），单次 GLSL pass，实时生效",
        )
        NeriCard {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CalibrationPreset.entries.forEach { preset ->
                    NeriChoiceChip(
                        label = when (preset) {
                            CalibrationPreset.STANDARD -> "标准"
                            CalibrationPreset.CINEMA -> "影院"
                            CalibrationPreset.BRIGHT -> "明亮"
                            CalibrationPreset.VIVID -> "鲜艳"
                        },
                        selected = preset.matches(calibration),
                        onClick = { store.update { it.copy(calibration = preset.calibration) } },
                    )
                }
            }
            SliderRow(
                title = "对比度",
                value = calibration.contrast,
                valueRange = 0.5f..1.5f,
                step = 0.01f,
                formatValue = { String.format(Locale.US, "%.2f×", it) },
                onValueChange = { v -> store.update { it.copy(calibration = it.calibration.copy(contrast = v)) } },
                input = ValueInput("×", 2),
            )
            SliderRow(
                title = "饱和度",
                value = calibration.saturation,
                valueRange = 0f..2f,
                step = 0.02f,
                formatValue = { String.format(Locale.US, "%.2f×", it) },
                onValueChange = { v -> store.update { it.copy(calibration = it.calibration.copy(saturation = v)) } },
                input = ValueInput("×", 2),
            )
            SliderRow(
                title = "亮度",
                value = calibration.brightness,
                valueRange = -0.5f..0.5f,
                step = 0.01f,
                description = "在 SDR 亮度域整体加减（以 0 为不变）",
                formatValue = { v -> String.format(Locale.US, "%+.0f%%", v * 100f) },
                onValueChange = { v -> store.update { it.copy(calibration = it.calibration.copy(brightness = v)) } },
                input = HdrPercentInput,
            )
            SliderRow(
                title = "色温",
                value = calibration.warmth,
                valueRange = -1f..1f,
                step = 0.05f,
                description = "负值偏冷（蓝↑红↓），正值偏暖（红↑蓝↓）",
                formatValue = { v ->
                    when {
                        kotlin.math.abs(v) < 0.025f -> "中性"
                        v < 0f -> String.format(Locale.US, "偏冷 %.0f%%", -v * 100f)
                        else -> String.format(Locale.US, "偏暖 %.0f%%", v * 100f)
                    }
                },
                onValueChange = { v -> store.update { it.copy(calibration = it.calibration.copy(warmth = v)) } },
                input = ValueInput("", 2),
            )
            SliderRow(
                title = "清晰度（锐化）",
                value = settings.sharpenStrength,
                valueRange = 0f..1f,
                step = 0.05f,
                description = "GL 管线内 Unsharp Mask 锐化，默认 30%；主要作用于 HDR 色调映射画面，0 为关闭，SDR 直通不启用",
                formatValue = { v -> if (v <= 0.001f) "关闭" else String.format(Locale.US, "%.0f%%", v * 100f) },
                onValueChange = { v -> store.update { it.copy(sharpenStrength = v) } },
                input = HdrPercentInput,
            )
            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp), horizontalArrangement = Arrangement.End) {
                SmallActionButton(
                    text = "恢复默认校准",
                    enabled = !calibration.isNeutral,
                    onClick = { store.update { it.copy(calibration = HdrCalibration()) } },
                )
            }
        }
        Note(
            "说明：HDR 片源（HDR10 / HLG / Dolby Vision）默认走硬件解码器 tone mapping（Android 12+ 通过 KEY_COLOR_TRANSFER_REQUEST 请求 SDR 输出）；" +
                "若解码器拒绝请求或系统版本较低，则启用 Media3 OpenGL 色调映射（SDR_BT709_LIMITED 输出），全程不会把 HDR 画面直接送到屏幕，因此不会激发全局高亮。" +
                "\nHDR 经 OpenGL 映射到 SDR 时会自动叠加约 1.38 倍亮度与 1.06 倍饱和度补偿（修正 Media3 默认以 500 尼特归一化导致的整体偏暗）；仍可按需用上面的滑块微调。"
        )
    }
}

// ------------------------------------------------------------------ 音画同步（音频延迟）

/** 音频延迟显示格式：+120 ms / −120 ms / 0 ms */
fun formatAudioDelay(ms: Int): String = when {
    ms > 0 -> "+${ms} ms"
    ms < 0 -> "−${-ms} ms"
    else -> "0 ms"
}

@Composable
fun AudioSyncPanel(settings: PlaybackSettings, store: PlaybackSettingsStore) {
    val delayMs = settings.audioDelayMs
    fun setDelay(ms: Int) {
        store.update {
            it.copy(audioDelayMs = ms.coerceIn(PlaybackSettingsLimits.MIN_AUDIO_DELAY_MS, PlaybackSettingsLimits.MAX_AUDIO_DELAY_MS))
        }
    }
    Column(modifier = Modifier.fillMaxWidth()) {
        SectionIntro(
            title = "音频延迟（音画同步）",
            description = "补偿蓝牙耳机 / 蓝牙音箱 / 电视的无线传输延迟，或修正片源自带的音画不同步",
        )
        NeriCard {
            SliderRow(
                title = "音频延迟",
                value = delayMs.toFloat(),
                valueRange = PlaybackSettingsLimits.MIN_AUDIO_DELAY_MS.toFloat()..PlaybackSettingsLimits.MAX_AUDIO_DELAY_MS.toFloat(),
                step = 10f,
                description = "正值 = 声音比画面慢（嘴巴先动、声音后到）；负值 = 声音比画面快（声音先到）",
                formatValue = { v -> formatAudioDelay((v / 10f).roundToInt() * 10) },
                onValueChange = { v -> setDelay((v / 10f).roundToInt() * 10) },
                input = ValueInput("ms", 0),
            )
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(-200, -100, -50, 0, 50, 100, 200).forEach { preset ->
                    NeriChoiceChip(
                        label = formatAudioDelay(preset),
                        selected = delayMs == preset,
                        onClick = { setDelay(preset) },
                    )
                }
            }
            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp), horizontalArrangement = Arrangement.End) {
                SmallActionButton(
                    text = "归零（关闭延迟）",
                    enabled = delayMs != 0,
                    onClick = { setDelay(0) },
                )
            }
        }
        Note(
            "实时生效：调整后从下一段音频缓冲开始按新偏移对齐，不重启解码、不打断视频；seek、切换音轨或下一集自动沿用当前设置。" +
                "该偏移作用于全部音轨（含多声道下混、NeriPlayer 音效与倍速处理），不改采样率、不做时间伸缩。" +
                "蓝牙耳机通常延迟较大，可先试 +150 ~ +250 ms；不同输出设备延迟不同，建议按常用耳机调好即可。"
        )
    }
}

// ------------------------------------------------------------------ 字幕样式

@Composable
fun SubtitleStylePanel(settings: PlaybackSettings, store: PlaybackSettingsStore, showPreview: Boolean = true) {
    val style = settings.subtitleStyle
    fun updateStyle(transform: (SubtitleStyleSettings) -> SubtitleStyleSettings) {
        store.update { it.copy(subtitleStyle = transform(it.subtitleStyle)) }
    }
    Column(modifier = Modifier.fillMaxWidth()) {
        if (showPreview) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xFF101018))
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f), RoundedCornerShape(18.dp))
                    .height(132.dp),
            ) {
                SubtitleStylePreview(
                    style = style,
                    sampleText = "示例字幕：自定义样式实时预览\nSubtitle style preview",
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        NeriCard {
            SwitchRow(
                title = "ASS / SSA 使用 libass 原生渲染（实验）",
                description = "默认关闭：改为纯文本渲染并套用下面的自定义字号/描边/位置，不会出现字幕巨大或压扁。开启后才用 libass 保留特效样式（兼容性因片源而异）",
                checked = settings.nativeAssRendering,
                onCheckedChange = { enabled -> store.update { it.copy(nativeAssRendering = enabled) } },
            )
        }
        SectionIntro(title = "文字", description = "作用于 SRT / VTT / TTML 以及关闭 libass 后的外挂 ASS 文本字幕")
        NeriCard {
            SliderRow(
                title = "字号",
                value = style.fontSizeSp,
                valueRange = 12f..42f,
                step = 1f,
                formatValue = { String.format(Locale.US, "%.0f sp", it) },
                onValueChange = { v -> updateStyle { it.copy(fontSizeSp = v) } },
            )
            SwitchRow(
                title = "粗体",
                description = null,
                checked = style.bold,
                onCheckedChange = { v -> updateStyle { it.copy(bold = v) } },
            )
            Text(
                text = "字体",
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SubtitleFont.entries.forEach { font ->
                    NeriChoiceChip(
                        label = when (font) {
                            SubtitleFont.DEFAULT -> "默认无衬线"
                            SubtitleFont.SERIF -> "衬线"
                            SubtitleFont.MONOSPACE -> "等宽"
                        },
                        selected = style.font == font,
                        onClick = { updateStyle { it.copy(font = font) } },
                    )
                }
            }
            Text(
                text = "文字颜色",
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            )
            ColorSwatchRow(
                colors = SubtitleTextColors,
                selected = style.textColor,
                onSelect = { argb -> updateStyle { it.copy(textColor = argb) } },
            )
        }
        SectionIntro(title = "描边与背景")
        NeriCard {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SubtitleOutline.entries.forEach { outline ->
                    NeriChoiceChip(
                        label = when (outline) {
                            SubtitleOutline.NONE -> "无"
                            SubtitleOutline.SHADOW -> "阴影"
                            SubtitleOutline.OUTLINE -> "描边"
                        },
                        selected = style.outline == outline,
                        onClick = { updateStyle { it.copy(outline = outline) } },
                    )
                }
            }
            if (style.outline != SubtitleOutline.NONE) {
                Text(
                    text = "描边 / 阴影颜色",
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                )
                ColorSwatchRow(
                    colors = SubtitleOutlineColors,
                    selected = style.outlineColor,
                    onSelect = { argb -> updateStyle { it.copy(outlineColor = argb) } },
                )
            }
            SwitchRow(
                title = "半透明背景底条",
                description = "字幕下方垫一层黑色半透明底，提升亮背景可读性",
                checked = style.backgroundEnabled,
                onCheckedChange = { v -> updateStyle { it.copy(backgroundEnabled = v) } },
            )
            SliderRow(
                title = "背景不透明度",
                value = style.backgroundOpacity,
                valueRange = 0f..1f,
                step = 0.05f,
                enabled = style.backgroundEnabled,
                formatValue = { String.format(Locale.US, "%.0f%%", it * 100f) },
                onValueChange = { v -> updateStyle { it.copy(backgroundOpacity = v) } },
            )
        }
        SectionIntro(title = "位置")
        NeriCard {
            SliderRow(
                title = "底部留白",
                value = style.bottomMargin,
                valueRange = 0f..0.35f,
                step = 0.01f,
                description = "字幕距离画面底部的距离（占画面高度比例）",
                formatValue = { String.format(Locale.US, "%.0f%%", it * 100f) },
                onValueChange = { v -> updateStyle { it.copy(bottomMargin = v) } },
            )
            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp), horizontalArrangement = Arrangement.End) {
                SmallActionButton(
                    text = "恢复默认样式",
                    onClick = { updateStyle { SubtitleStyleSettings() } },
                )
            }
        }
        Note("libass 原生渲染的 ASS/SSA 字幕由字幕文件自带样式决定（位图形式绘制），字号 / 颜色 / 位置等自定义样式主要作用于文本字幕；如需统一风格可关闭「ASS 原生渲染」。")
    }
}

@Composable
private fun ColorSwatchRow(
    colors: List<Pair<Int, String>>,
    selected: Int,
    onSelect: (Int) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        colors.forEach { (argb, label) ->
            val isSelected = argb == selected
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Color(argb))
                    .border(
                        width = if (isSelected) 3.dp else 1.dp,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        shape = CircleShape,
                    )
                    .clickable(role = Role.RadioButton) { onSelect(argb) },
                contentAlignment = Alignment.Center,
            ) {
                if (isSelected) {
                    Text(text = "✓", color = if (argb == 0xFFFFFFFF.toInt() || argb == 0xFFFFEB3B.toInt()) Color.Black else Color.White)
                }
            }
        }
    }
}

// ------------------------------------------------------------------ 性能与功耗

@Composable
fun PerformancePanel(settings: PlaybackSettings, store: PlaybackSettingsStore) {
    val context = LocalContext.current
    val tier = remember { DeviceProfile.detect(context) }
    val deviceSummary = remember { DeviceProfile.summary(context) }
    Column(modifier = Modifier.fillMaxWidth()) {
        SectionIntro(
            title = "流畅度与功耗（跨设备自适应）",
            description = "不再只针对天玑 9300+：按应用内存配额与 CPU 核心数自动分档。当前设备：$deviceSummary。策略从“尽量不进 GPU”改为“正确性优先、按需用 GPU”：明确 SDR 才直通，HDR / 色彩信息不确定的片源走 GL 校正，避免误判 HDR 导致画面闪烁。",
        )
        NeriCard {
            SwitchRow(
                title = "帧率匹配（仅高帧率 ≥48fps）",
                description = "片源 ≥48fps 时向 SurfaceView 提示匹配屏幕刷新率（Android 11+，仅在系统认为可无缝切换时生效）；24 / 25 / 30fps 不再切到 24 / 30Hz，避免部分 OLED / LTPO 屏出现低频闪烁（这是之前画面中央闪烁的主要诱因之一）",
                checked = settings.frameRateMatching,
                onCheckedChange = { v -> store.update { it.copy(frameRateMatching = v) } },
            )
            SwitchRow(
                title = "均衡本地缓冲（推荐）",
                description = "按设备档位自动使用 ${tier.minBufferMs / 1000}s–${tier.maxBufferMs / 1000}s 缓冲、${tier.bufferForPlaybackMs / 1000}s 起播、${tier.bufferForPlaybackAfterRebufferMs / 1000}s 重缓冲与 ${tier.backBufferMs / 1000}s 回看缓冲；不再用旧版 15s/30s/0.5s/关闭回看的激进省电值，避免 4K 高码率片源解码饥饿造成闪烁/卡顿（关闭后使用 Media3 默认 50s 缓冲）",
                checked = settings.lowPowerBuffering,
                onCheckedChange = { v -> store.update { it.copy(lowPowerBuffering = v) } },
            )
            SwitchRow(
                title = "明确 SDR 片源跳过 GL 管线",
                description = "只有系统明确标注 SDR 传递函数且非 BT.2020 广色域 / Dolby Vision 的片源才跳过 OpenGL 视频管线；MKV 等容器色彩元数据缺失、文件名含 HDR/DV/HLG 或探测失败的片源一律走 GL 兜底，轨道解析后再按真实格式动态关闭多余的 HDR 增益",
                checked = settings.sdrBypassGl,
                onCheckedChange = { v -> store.update { it.copy(sdrBypassGl = v) } },
            )
            SwitchRow(
                title = "实时功耗监测（默认关闭）",
                description = "开启后仅在播放页前台时每秒读取一次 BatteryManager 电池电流/电压，计算实时功耗（W）并显示在「视频信息」与播放页顶栏；关闭时不创建任何定时采样，零额外耗电。采用 Android 公开 API（参考 AOSP Measure device power / PlusPlus Battery 的电流×电压方案），无需 root；个别电量计不支持电流读取的机型会显示“不支持”",
                checked = settings.powerMonitorEnabled,
                onCheckedChange = { v -> store.update { it.copy(powerMonitorEnabled = v) } },
            )
        }
        SectionIntro(title = "已内置的优化策略")
        NeriCard {
            OptimizationLine("硬件解码优先（全厂商）", "MediaCodec 硬解（高通 / 联发科 / 三星 / 华为 / Google 等系统注册的 c2.* / OMX 实现）统一优先，FFmpeg 软解只在硬解失败或用户手动选择时作为兜底；解码器面板可实时查看当前解码器名称")
            OptimizationLine("SurfaceView 直出", "播放器使用 SurfaceView（PlayerView 默认），画面可进入硬件叠加层，避免 GPU 合成开销")
            OptimizationLine("音效链路零重采样", "音频按 16bit PCM 喂给 NeriPlayer 原生 DSP，多声道片源在最外层做一次 ITU 立体声下混，不重复建链")
            OptimizationLine("不启用隧道播放", "隧道播放会旁路 AudioSink 的 PCM 数据，导致 NeriPlayer 音效 DSP 失效，因此保持 PCM 直通 + 均衡缓冲策略")
            OptimizationLine("GL 管线按需启用、动态纠偏", "HDR 或色彩信息不确定的片源才创建 OpenGL 视频效果管线；轨道解析后按真实 HDR/SDR 动态开关 HDR→SDR 增益，避免误判闪白；管线激活后校准/锐化参数热更新，不重启解码")
            OptimizationLine("硬件色调映射优先", "Android 12+ 对确认的 HDR 片源优先请求 MediaCodec 做 HDR→SDR 色调映射；解码器不支持时自动切到 OpenGL 色调映射兜底，不绑定特定芯片")
            OptimizationLine("低帧率不降刷新率", "24fps 电影不再提示 24Hz，保持屏幕当前刷新率，规避 OLED 低频闪烁；≥48fps 内容仍可按需匹配刷新率省电")
            OptimizationLine("实时码率用真实样本字节统计", "在 MediaCodec 视频渲染器入队回调里统计 DecoderInputBuffer 实际压缩样本字节，不再依赖 MKV 经常缺失的标称码率或固定文件平均值")
            OptimizationLine("实时功耗监测可开关", "默认关闭；开启后按 1Hz 采样电池电流×电压，实时功耗同时用于观察播放器功耗开销，关闭后不产生采样开销")
        }
        Note("提示：帧率匹配与 SDR 直通策略下次起播生效；缓冲策略在下次进入播放页生效；HDR 增益纠偏在轨道解析完成后自动生效，不会中断当前播放。")
    }
}

@Composable
private fun OptimizationLine(title: String, description: String) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
        Text(text = title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
        Text(
            text = description,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}