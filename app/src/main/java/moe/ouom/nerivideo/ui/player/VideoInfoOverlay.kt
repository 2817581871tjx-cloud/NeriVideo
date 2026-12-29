package moe.ouom.nerivideo.ui.player

import android.graphics.Paint as AndroidPaint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow
import moe.ouom.nerivideo.player.BitrateSample
import moe.ouom.nerivideo.player.PowerMonitor
import moe.ouom.nerivideo.player.PowerSample
import moe.ouom.nerivideo.player.VideoInfoSnapshot

private val OrangeAccent = Color(0xFFFF8C42)
private val InputLineColor = Color(0xFFFF4D8D)
private val DecodeLineColor = Color(0xFF45D6FF)

/**
 * 播放页「视频信息」浮层（v1.3.4 紧凑悬浮卡片，参考正常播放器的信息窗）：
 *  - 只占屏幕左上角约 70% 宽、约 280dp 高的半透明卡片，不再整屏遮住画面；
 *  - 左列：视频 / 音频 / 文本 / 功耗 / 文件与播放（超长可滚动，紧凑字号）；
 *  - 右侧：固定 340×150dp 的小码率折线图，窗口明显缩小，不抢画面。
 */
@Composable
fun VideoInfoOverlay(
    snapshot: VideoInfoSnapshot,
    samples: List<BitrateSample>,
    powerEnabled: Boolean,
    powerSample: PowerSample?,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val wide = maxWidth >= 620.dp
        val cardModifier = if (wide) {
            Modifier
                .padding(start = 12.dp, top = 12.dp)
                .fillMaxWidth(0.70f)
                .widthIn(max = 700.dp)
        } else {
            Modifier
                .padding(12.dp)
                .fillMaxWidth()
        }
        Box(
            modifier = cardModifier
                .clip(RoundedCornerShape(10.dp))
                .background(Color.Black.copy(alpha = 0.80f))
                // 卡片自身吞掉点击，避免误触播放器手势；卡片外区域不拦截，画面仍可操作
                .pointerInput(Unit) { detectTapGestures(onTap = {}) }
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            if (wide) {
                Row(verticalAlignment = Alignment.Top) {
                    Column(
                        modifier = Modifier
                            .width(300.dp)
                            .heightIn(max = 250.dp)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        VideoInfoSections(snapshot, powerEnabled, powerSample)
                    }
                    Column(
                        modifier = Modifier
                            .width(340.dp)
                            .padding(start = 14.dp),
                    ) {
                        VideoInfoHeader(onClose = onClose)
                        Spacer(Modifier.height(2.dp))
                        BitrateChart(samples = samples, modifier = Modifier.fillMaxWidth().height(150.dp))
                        Spacer(Modifier.height(2.dp))
                        BitrateLegend(snapshot)
                    }
                }
            } else {
                Column(modifier = Modifier.fillMaxWidth()) {
                    VideoInfoHeader(onClose = onClose)
                    BitrateChart(samples = samples, modifier = Modifier.fillMaxWidth().height(132.dp))
                    BitrateLegend(snapshot)
                    Spacer(Modifier.height(4.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 210.dp)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        VideoInfoSections(snapshot, powerEnabled, powerSample)
                    }
                }
            }
        }
    }
}

@Composable
private fun VideoInfoHeader(onClose: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "视频信息",
            style = MaterialTheme.typography.titleSmall,
            color = OrangeAccent,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f),
        )
        IconButton(
            onClick = onClose,
            modifier = Modifier.size(28.dp),
        ) {
            Text(
                text = "✕",
                color = Color.White,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
private fun VideoInfoSections(snapshot: VideoInfoSnapshot, powerEnabled: Boolean, powerSample: PowerSample?) {
    InfoSection(
        title = "视频",
        rows = listOf(
            "编码" to snapshot.videoCodec,
            "语言" to snapshot.videoLanguage,
            "分辨率" to snapshot.videoResolution,
            "帧率" to snapshot.videoFrameRate,
            "码率" to if (snapshot.videoBitrateKbps > 0) "${snapshot.videoBitrateKbps} kb/s" else "—",
            "色彩" to snapshot.videoHdr,
            "解码器" to snapshot.videoDecoder,
        ),
    )
    InfoSection(
        title = "音频",
        rows = listOf(
            "编码" to snapshot.audioCodec,
            "语言" to snapshot.audioLanguage,
            "声道" to snapshot.audioChannels,
            "采样率" to snapshot.audioSampleRate,
            "码率" to if (snapshot.audioBitrateKbps > 0) "${snapshot.audioBitrateKbps} kb/s" else "—",
            "解码器" to snapshot.audioDecoder,
        ),
    )
    InfoSection(
        title = "文本",
        rows = listOf(
            "编码" to snapshot.textCodec,
            "语言" to snapshot.textLanguage,
        ),
    )
    val powerRows: List<Pair<String, String>> = when {
        !powerEnabled -> listOf("监测" to "已关闭（在 设置 → 播放、字幕与性能 中开启）")
        powerSample == null -> listOf("监测" to "采样中…")
        else -> listOf(
            "实时功耗" to (PowerMonitor.formatWatts(powerSample.powerWatts) + if (powerSample.charging) "（充电中）" else "（耗电中）"),
            "电流" to PowerMonitor.formatCurrent(powerSample.currentMilliAmps),
            "电压" to PowerMonitor.formatVoltage(powerSample.voltageVolts),
            "电池温度" to PowerMonitor.formatTemp(powerSample.temperatureC),
            "电量" to (powerSample.levelPercent?.let { "$it%" } ?: "—"),
            "数据来源" to powerSample.source,
        )
    }
    InfoSection(title = "功耗", rows = powerRows)
    InfoSection(
        title = "文件与播放",
        rows = listOf(
            "封装/解析" to snapshot.container,
            "大小" to snapshot.fileSize,
            "时长" to snapshot.duration,
            "码率来源" to snapshot.bitrateSource,
            "累计丢帧" to snapshot.droppedFrames.toString(),
            "色彩管线" to snapshot.glPipelineText,
        ),
    )
    if (snapshot.fileName.isNotBlank()) {
        Text(
            text = snapshot.fileName,
            style = MaterialTheme.typography.bodySmall,
            color = Color.White.copy(alpha = 0.45f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 2.dp, bottom = 4.dp),
            fontSize = 10.sp,
            lineHeight = 13.sp,
        )
    }
}

@Composable
private fun InfoSection(title: String, rows: List<Pair<String, String>>) {
    val compactStyle = MaterialTheme.typography.bodySmall.copy(fontSize = 10.5.sp, lineHeight = 14.sp)
    Column(modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp, lineHeight = 15.sp),
            color = OrangeAccent,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(bottom = 1.dp),
        )
        rows.forEach { (label, value) ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 0.5.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Text(
                    text = label,
                    style = compactStyle,
                    color = Color.White.copy(alpha = 0.58f),
                    modifier = Modifier.width(54.dp),
                )
                Text(
                    text = value,
                    style = compactStyle,
                    color = Color.White.copy(alpha = 0.92f),
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun BitrateLegend(snapshot: VideoInfoSnapshot) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        LegendItem(
            color = DecodeLineColor,
            text = "解码码率 ${formatBitrate(snapshot.decodeBitrateBps)}",
        )
        LegendItem(
            color = InputLineColor,
            text = "输入码率 ${formatBitrate(snapshot.inputBitrateBps)}",
        )
    }
}

@Composable
private fun LegendItem(color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(6.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(4.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp, lineHeight = 13.sp),
            color = color,
        )
    }
}

@Composable
private fun BitrateChart(samples: List<BitrateSample>, modifier: Modifier = Modifier) {
    val density = LocalDensity.current
    val labelSizePx = with(density) { 9.dp.toPx() }
    val gridColor = Color.White.copy(alpha = 0.14f)
    val labelPaint = remember(labelSizePx) {
        AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
            color = Color.White.copy(alpha = 0.55f).toArgb()
            textSize = labelSizePx
        }
    }
    Canvas(modifier = modifier) {
        val leftPad = 42.dp.toPx()
        val rightPad = 6.dp.toPx()
        val topPad = 6.dp.toPx()
        val bottomPad = 16.dp.toPx()
        val plotW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
        val plotH = (size.height - topPad - bottomPad).coerceAtLeast(1f)
        val plotLeft = leftPad
        val plotTop = topPad
        val plotRight = leftPad + plotW
        val plotBottom = topPad + plotH

        val values = samples.flatMap { listOf(it.inputBps, it.decodeBps) }.filter { it > 0L }
        val rawMax = if (values.isEmpty()) 1_000_000L else values.maxOrNull() ?: 1_000_000L
        val yMax = niceCeil(rawMax)

        // 横向网格 + 纵轴刻度
        val gridCount = 4
        for (i in 0..gridCount) {
            val frac = i.toFloat() / gridCount
            val y = plotBottom - plotH * frac
            drawLine(gridColor, Offset(plotLeft, y), Offset(plotRight, y), strokeWidth = 1.dp.toPx())
            val value = (yMax * frac).toLong()
            val label = formatAxis(value)
            drawContext.canvas.nativeCanvas.drawText(
                label,
                4.dp.toPx(),
                y + labelSizePx * 0.35f,
                labelPaint,
            )
        }
        // 纵向网格
        for (i in 0..3) {
            val x = plotLeft + plotW * i / 3f
            drawLine(gridColor, Offset(x, plotTop), Offset(x, plotBottom), strokeWidth = 1.dp.toPx())
        }
        // 时间轴标签
        val n = samples.size
        drawContext.canvas.nativeCanvas.drawText(
            if (n > 1) "-${n - 1}s" else "现在",
            plotLeft,
            size.height - 4.dp.toPx(),
            labelPaint,
        )
        if (n > 2) {
            val midLabel = "-${(n - 1) / 2}s"
            val w = labelPaint.measureText(midLabel)
            drawContext.canvas.nativeCanvas.drawText(
                midLabel,
                plotLeft + plotW / 2f - w / 2f,
                size.height - 4.dp.toPx(),
                labelPaint,
            )
        }
        drawContext.canvas.nativeCanvas.drawText(
            "现在",
            plotRight - labelPaint.measureText("现在"),
            size.height - 4.dp.toPx(),
            labelPaint,
        )

        if (samples.isEmpty()) {
            drawContext.canvas.nativeCanvas.drawText(
                "正在采集码率…",
                plotLeft + 12.dp.toPx(),
                plotTop + plotH / 2f,
                labelPaint,
            )
            return@Canvas
        }

        fun xAt(index: Int): Float =
            if (n <= 1) plotRight else plotLeft + plotW * index / (n - 1).toFloat()

        fun yAt(bps: Long): Float {
            val frac = (bps.toFloat() / yMax.toFloat()).coerceIn(0f, 1f)
            return plotBottom - plotH * frac
        }

        fun drawSeries(selector: (BitrateSample) -> Long, color: Color) {
            val path = Path()
            samples.forEachIndexed { index, sample ->
                val x = xAt(index)
                val y = yAt(selector(sample))
                if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(
                path = path,
                color = color,
                style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round),
            )
            if (n == 1) {
                drawCircle(color, radius = 3.dp.toPx(), center = Offset(xAt(0), yAt(selector(samples[0]))))
            }
        }
        drawSeries({ it.inputBps }, InputLineColor)
        drawSeries({ it.decodeBps }, DecodeLineColor)
    }
}

private fun niceCeil(value: Long): Long {
    if (value <= 0L) return 1_000_000L
    val exp = 10.0.pow(kotlin.math.floor(log10(value.toDouble()))).toLong().coerceAtLeast(1L)
    val mantissa = ceil(value.toDouble() / exp).toLong().coerceAtLeast(1L)
    // 取 1/2/5 档，避免纵轴刻度太碎
    val niceMantissa = when {
        mantissa <= 1L -> 1L
        mantissa <= 2L -> 2L
        mantissa <= 5L -> 5L
        else -> 10L
    }
    return niceMantissa * exp
}

private fun formatBitrate(bps: Long): String = when {
    bps <= 0L -> "—"
    bps >= 1_000_000L -> String.format(Locale.US, "%.2f Mbps", bps / 1_000_000.0)
    else -> String.format(Locale.US, "%.0f kb/s", bps / 1000.0)
}

private fun formatAxis(bps: Long): String = when {
    bps >= 1_000_000L -> String.format(Locale.US, "%.1fM", bps / 1_000_000.0)
    bps >= 1_000L -> String.format(Locale.US, "%.0fk", bps / 1000.0)
    else -> bps.toString()
}
