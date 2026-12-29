package moe.ouom.nerivideo.ui.subtitle

import android.graphics.Color as AndroidColor
import android.graphics.Typeface
import android.util.TypedValue
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.text.Cue
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.SubtitleView
import moe.ouom.nerivideo.settings.SubtitleOutline
import moe.ouom.nerivideo.settings.SubtitleStyleSettings
import moe.ouom.nerivideo.subtitle.PgsSupSubtitle

/** 把自定义字幕样式转换成 Media3 的 CaptionStyleCompat */
fun buildCaptionStyleCompat(style: SubtitleStyleSettings): CaptionStyleCompat {
    val background = if (style.backgroundEnabled) {
        val alpha = (style.backgroundOpacity.coerceIn(0f, 1f) * 255f).toInt()
        AndroidColor.argb(alpha, 0, 0, 0)
    } else {
        AndroidColor.TRANSPARENT
    }
    val edgeType = when (style.outline) {
        SubtitleOutline.NONE -> CaptionStyleCompat.EDGE_TYPE_NONE
        SubtitleOutline.SHADOW -> CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW
        SubtitleOutline.OUTLINE -> CaptionStyleCompat.EDGE_TYPE_OUTLINE
    }
    val typeface = Typeface.create(style.font.family, if (style.bold) Typeface.BOLD else Typeface.NORMAL)
    return CaptionStyleCompat(
        style.textColor,
        background,
        AndroidColor.TRANSPARENT,
        edgeType,
        style.outlineColor,
        typeface,
    )
}

/** 把自定义样式应用到 Media3 SubtitleView（文本 cue 完全使用自定义样式；libass 位图 cue 按原样绘制） */
@OptIn(UnstableApi::class)
fun applySubtitleStyle(view: SubtitleView, style: SubtitleStyleSettings) {
    view.setStyle(buildCaptionStyleCompat(style))
    view.setFixedTextSize(TypedValue.COMPLEX_UNIT_SP, style.fontSizeSp.coerceIn(12f, 42f))
    view.setBottomPaddingFraction(style.bottomMargin.coerceIn(0f, 0.35f))
    view.setApplyEmbeddedStyles(false)
    view.setApplyEmbeddedFontSizes(false)
}

/**
 * 播放器字幕层：独立于 PlayerView 内置字幕视图，完全由自定义样式面板控制。
 * cues 来自 ExoPlayer 的 Player.Listener.onCues（同时包含文本 cue 与 libass 位图 cue）。
 */
@OptIn(UnstableApi::class)
@Composable
fun SubtitleOverlay(
    cues: List<Cue>,
    style: SubtitleStyleSettings,
    modifier: Modifier = Modifier,
) {
    AndroidView(
        modifier = modifier.fillMaxSize(),
        factory = { ctx ->
            SubtitleView(ctx).apply {
                setViewType(SubtitleView.VIEW_TYPE_CANVAS)
                setApplyEmbeddedStyles(false)
                setApplyEmbeddedFontSizes(false)
            }
        },
        update = { view ->
            applySubtitleStyle(view, style)
            view.setCues(cues)
        },
    )
}


/**
 * 原生绘制外挂 PGS 图形字幕。
 *
 * 关键修复（v1.3.3）：以前把 PGS 位图交给 Media3 的 SubtitleView/SubtitlePainter，用「画布宽/高分别除以父视图宽/高」
 * 的分数比例定位；一旦父视图实际是全屏（宽高比 4:3）而真实视频画面是 2.39:1，纵向就会被按全屏高度拉伸 1.6 倍以上，
 * 并整句掉进下方黑边。这里直接以 [PgsFrame] 的 PGS 画布坐标为基准：
 * 先把整张画布等比缩放并居中适配进当前 Composable 的尺寸（即真实视频画面矩形），
 * 再按统一比例映射裁剪位图的位置和大小，字形比例与位置都和有经验的正常播放器一致。
 */
@Composable
fun PgsSubtitleCanvas(frame: PgsSupSubtitle.PgsFrame?, modifier: Modifier = Modifier) {
    val image: ImageBitmap? = remember(frame) {
        frame?.bitmap?.takeIf { !it.isRecycled }?.asImageBitmap()
    }
    Canvas(modifier = modifier) {
        val f = frame ?: return@Canvas
        val img = image ?: return@Canvas
        val canvasW = f.canvasWidth.toFloat()
        val canvasH = f.canvasHeight.toFloat()
        if (canvasW <= 0f || canvasH <= 0f || f.width <= 0 || f.height <= 0) return@Canvas
        if (size.width <= 0f || size.height <= 0f) return@Canvas
        val scale = minOf(size.width / canvasW, size.height / canvasH)
        if (!scale.isFinite() || scale <= 0f) return@Canvas
        val offsetX = (size.width - canvasW * scale) / 2f
        val offsetY = (size.height - canvasH * scale) / 2f
        val dstLeft = (offsetX + f.left * scale).toInt()
        val dstTop = (offsetY + f.top * scale).toInt()
        val dstW = (f.width * scale).toInt().coerceAtLeast(1)
        val dstH = (f.height * scale).toInt().coerceAtLeast(1)
        drawImage(
            image = img,
            dstOffset = IntOffset(dstLeft, dstTop),
            dstSize = IntSize(dstW, dstH),
            filterQuality = FilterQuality.Medium,
        )
    }
}

/** 设置页 / 面板里的实时字幕样式预览 */
@OptIn(UnstableApi::class)
@Composable
fun SubtitleStylePreview(
    style: SubtitleStyleSettings,
    sampleText: String,
    modifier: Modifier = Modifier,
) {
    AndroidView(
        modifier = modifier.fillMaxSize(),
        factory = { ctx ->
            SubtitleView(ctx).apply {
                setViewType(SubtitleView.VIEW_TYPE_CANVAS)
                setApplyEmbeddedStyles(false)
                setApplyEmbeddedFontSizes(false)
            }
        },
        update = { view ->
            applySubtitleStyle(view, style)
            val cue = Cue.Builder()
                .setText(sampleText)
                .build()
            view.setCues(listOf(cue))
        },
    )
}