package moe.ouom.nerivideo.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import moe.ouom.nerivideo.R
import java.util.Locale
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt

/** 播放页内嵌音效浮层：卡片与胶囊改为半透明，直接透出视频画面 */
val LocalNeriInlinePanel = staticCompositionLocalOf { false }

// ------------------------------------------------------------------ 数值格式化

fun formatSignedDb(value: Float): String {
    val rounded = (value * 10f).roundToInt() / 10f
    return when {
        rounded > 0f -> String.format(Locale.US, "+%.1f dB", rounded)
        rounded < 0f -> String.format(Locale.US, "%.1f dB", rounded)
        else -> "0 dB"
    }
}

fun formatPercent(value: Float): String = "${(value * 100f).roundToInt()}%"

fun formatFrequency(hz: Float): String = when {
    hz >= 1_000f -> {
        val khz = hz / 1_000f
        if (abs(khz - khz.roundToInt()) < 0.05f) "${khz.roundToInt()} kHz"
        else String.format(Locale.US, "%.1f kHz", khz)
    }
    else -> "${hz.roundToInt()} Hz"
}

fun formatMilliseconds(ms: Float): String =
    if (ms < 10f) String.format(Locale.US, "%.1f ms", ms) else "${ms.roundToInt()} ms"

fun formatRatio(value: Float): String = String.format(Locale.US, "%.1f:1", value)

fun formatMultiplier(value: Float): String = String.format(Locale.US, "%.2fx", value)

fun formatSemitones(value: Float): String {
    val rounded = (value * 10f).roundToInt() / 10f
    return if (rounded > 0f) String.format(Locale.US, "+%.1f", rounded) else String.format(Locale.US, "%.1f", rounded)
}

fun formatQ(value: Float): String =
    if (value >= 10f) String.format(Locale.US, "%.0f", value) else String.format(Locale.US, "%.2f", value)

fun formatSampleRateKhz(sampleRate: Int): String {
    if (sampleRate <= 0) return "0 Hz"
    if (sampleRate < 1_000) return "$sampleRate Hz"
    if (sampleRate % 1_000 == 0) return "${sampleRate / 1_000} kHz"
    val khz = String.format(Locale.US, "%.3f", sampleRate / 1_000.0).trimEnd('0').trimEnd('.')
    return "$khz kHz"
}

fun formatCpuLoad(percent: Float): String = when {
    percent <= 0f || percent < 0.1f -> "<0.1%"
    else -> String.format(Locale.US, "%.1f%%", percent)
}

/** 滑块拖动值按步长吸附，并在零点附近吸到 0，方便回到原声 */
fun snapToStep(value: Float, step: Float, zeroSnap: Float = step / 2f): Float {
    if (abs(value) < zeroSnap) return 0f
    return (value / step).roundToInt() * step
}

// ------------------------------------------------------------------ 精确输入

/** 输入框里显示和填写的是界面单位，滑块内部值通过 toDisplay/fromDisplay 换算 */
class ValueInput(
    val suffix: String,
    val decimals: Int,
    val toDisplay: (Float) -> Float = { it },
    val fromDisplay: (Float) -> Float = { it },
)

object ValueInputs {
    val Db = ValueInput("dB", 1)
    val Percent = ValueInput("%", 0, toDisplay = { it * 100f }, fromDisplay = { it / 100f })
    val Hz = ValueInput("Hz", 0)
    val Ms = ValueInput("ms", 1)
    val Ratio = ValueInput(":1", 1)
    val Multiplier = ValueInput("x", 2)
    val Semitones = ValueInput("", 1)
    val Plain = ValueInput("", 2)
}

fun ValueInput.displayText(value: Float): String =
    String.format(Locale.US, "%.${decimals}f", toDisplay(value))

fun ValueInput.parseInput(text: String, range: ClosedFloatingPointRange<Float>): Float? {
    val cleaned = text.trim().lowercase(Locale.US)
        .replace('，', '.').replace(',', '.').replace('−', '-')
        .removeSuffix(suffix.lowercase(Locale.US)).removePrefix("+").trim()
    val number = cleaned.toFloatOrNull()?.takeIf { it.isFinite() } ?: return null
    val factor = 10f.pow(decimals)
    val rounded = (number * factor).roundToInt() / factor
    return fromDisplay(rounded).coerceIn(range)
}

// ------------------------------------------------------------------ 基础控件

@Composable
fun NeriChoiceChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val primary = MaterialTheme.colorScheme.primary
    val inlinePanel = LocalNeriInlinePanel.current
    val shape = RoundedCornerShape(50)
    val background = when {
        !enabled -> MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.35f)
        selected -> primary.copy(alpha = 0.22f)
        inlinePanel -> Color.Transparent
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val borderColor = when {
        !enabled -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
        selected -> primary.copy(alpha = 0.75f)
        inlinePanel -> Color.White.copy(alpha = 0.28f)
        else -> MaterialTheme.colorScheme.outlineVariant
    }
    val textColor = when {
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
        selected -> primary
        else -> MaterialTheme.colorScheme.onSurface
    }
    Box(
        modifier = modifier
            .clip(shape)
            .background(background, shape)
            .border(BorderStroke(1.dp, borderColor), shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = textColor,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
        )
    }
}

@Composable
fun NeriSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit, enabled: Boolean = true) {
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        enabled = enabled,
        colors = SwitchDefaults.colors(
            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
            checkedTrackColor = MaterialTheme.colorScheme.primary,
            checkedBorderColor = MaterialTheme.colorScheme.primary,
            uncheckedThumbColor = MaterialTheme.colorScheme.outline,
            uncheckedTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            uncheckedBorderColor = MaterialTheme.colorScheme.outlineVariant,
        ),
    )
}

@Composable
fun NeriSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onValueChangeFinished: (() -> Unit)? = null,
    steps: Int = 0,
) {
    Slider(
        value = value.coerceIn(valueRange.start, valueRange.endInclusive),
        onValueChange = onValueChange,
        valueRange = valueRange,
        enabled = enabled,
        steps = steps,
        onValueChangeFinished = onValueChangeFinished,
        modifier = modifier,
        colors = SliderDefaults.colors(
            thumbColor = MaterialTheme.colorScheme.primary,
            activeTrackColor = MaterialTheme.colorScheme.primary,
            inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            disabledThumbColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
            disabledActiveTrackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
            disabledInactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.5f),
        ),
    )
}

@Composable
fun SectionIntro(title: String, description: String? = null, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        if (description != null) {
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

@Composable
fun Note(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
fun SwitchRow(
    title: String,
    description: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, role = Role.Switch) { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (description != null) {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
        NeriSwitch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
    }
}

/**
 * 与 NeriPlayer AudioEffectsSliderRow 相同的交互：
 * 默认拖动时实时生效；commitOnRelease 时只在松手后提交一次（倍速、音调这类会重建音频管线的参数）
 */
@Composable
fun SliderRow(
    title: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    formatValue: (Float) -> String,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    description: String? = null,
    step: Float = 0f,
    enabled: Boolean = true,
    input: ValueInput? = null,
    commitOnRelease: Boolean = false,
) {
    var dragging by remember { mutableFloatStateOf(Float.NaN) }
    var editing by remember { mutableStateOf(false) }
    val shown = if (dragging.isNaN()) value else dragging
    if (commitOnRelease) {
        LaunchedEffect(value) { dragging = Float.NaN }
    }
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            ValueChip(text = formatValue(shown), editable = input != null && enabled) { editing = true }
        }
        if (description != null) {
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        NeriSlider(
            value = shown.coerceIn(valueRange),
            onValueChange = { raw ->
                val next = if (step > 0f) snapToStep(raw, step) else raw
                dragging = next
                if (!commitOnRelease) onValueChange(next)
            },
            valueRange = valueRange,
            enabled = enabled,
            onValueChangeFinished = {
                val released = dragging
                if (commitOnRelease) {
                    if (!released.isNaN()) onValueChange(released)
                } else {
                    dragging = Float.NaN
                }
            },
        )
    }
    if (editing && input != null) {
        ValueInputDialog(
            title = title,
            value = shown,
            valueRange = valueRange,
            input = input,
            onDismiss = { editing = false },
            onConfirm = { typed ->
                editing = false
                onValueChange(typed)
            },
        )
    }
}

@Composable
fun ValueChip(text: String, editable: Boolean, onClick: () -> Unit) {
    val primary = MaterialTheme.colorScheme.primary
    val label = stringResource(R.string.audio_effects_input_edit)
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge.copy(fontFamily = FontFamily.Monospace),
        color = primary,
        modifier = if (editable) {
            Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(primary.copy(alpha = 0.12f))
                .clickable(onClickLabel = label, role = Role.Button, onClick = onClick)
                .padding(horizontal = 10.dp, vertical = 4.dp)
        } else {
            Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        },
    )
}

@Composable
fun ValueInputDialog(
    title: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    input: ValueInput,
    onDismiss: () -> Unit,
    onConfirm: (Float) -> Unit,
) {
    val initial = remember { input.displayText(value) }
    var field by remember { mutableStateOf(TextFieldValue(initial, selection = TextRange(0, initial.length))) }
    val focusRequester = remember { FocusRequester() }
    val parsed = input.parseInput(field.text, valueRange)
    val low = minOf(input.toDisplay(valueRange.start), input.toDisplay(valueRange.endInclusive))
    val high = maxOf(input.toDisplay(valueRange.start), input.toDisplay(valueRange.endInclusive))
    val fmt = { number: Float -> String.format(Locale.US, "%.${input.decimals}f", number) + input.suffix }
    LaunchedEffect(Unit) { runCatching { focusRequester.requestFocus() } }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = field,
                    onValueChange = { field = it },
                    modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
                    singleLine = true,
                    suffix = if (input.suffix.isNotEmpty()) ({ Text(input.suffix) }) else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { parsed?.let(onConfirm) }),
                )
                Text(
                    text = if (field.text.isNotBlank() && parsed == null) {
                        stringResource(R.string.audio_effects_input_invalid)
                    } else {
                        stringResource(R.string.audio_effects_input_range, fmt(low), fmt(high))
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (field.text.isNotBlank() && parsed == null) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { parsed?.let(onConfirm) }, enabled = parsed != null) {
                Text(stringResource(R.string.action_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}

/** 分段选择（Material3 SingleChoiceSegmentedButtonRow 的轻量版） */
@Composable
fun SegmentedTabs(
    labels: List<String>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        labels.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(11.dp))
                    .background(
                        when {
                            selected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)
                            else -> Color.Transparent
                        }
                    )
                    .clickable(enabled = enabled, role = Role.Tab) { onSelected(index) }
                    .padding(vertical = 9.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = when {
                        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                        selected -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun NeriCard(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(vertical = 6.dp),
    content: @Composable () -> Unit,
) {
    val inlinePanel = LocalNeriInlinePanel.current
    Surface(
        modifier = modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
        shape = RoundedCornerShape(18.dp),
        color = if (inlinePanel) Color.Black.copy(alpha = 0.26f) else MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(modifier = Modifier.padding(contentPadding)) { content() }
    }
}

@Composable
fun SmallActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    danger: Boolean = false,
) {
    val color = when {
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
        danger -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.primary
    }
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = color,
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NeriTopBar(
    title: String,
    onBack: (() -> Unit)? = null,
    actions: @Composable () -> Unit = {},
) {
    TopAppBar(
        title = { Text(text = title, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        navigationIcon = {
            if (onBack != null) {
                IconButton(onClick = onBack) {
                    Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                }
            }
        },
        actions = { actions() },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = Color.Transparent,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            navigationIconContentColor = MaterialTheme.colorScheme.onSurface,
            actionIconContentColor = MaterialTheme.colorScheme.onSurface,
        ),
    )
}