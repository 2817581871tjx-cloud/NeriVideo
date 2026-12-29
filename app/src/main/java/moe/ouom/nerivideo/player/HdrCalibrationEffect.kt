package moe.ouom.nerivideo.player

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.ColorInfo
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.RgbMatrix
import moe.ouom.nerivideo.settings.HdrCalibration

/**
 * HDR→SDR 色调映射之后的画面校准（对比度 / 饱和度 / 亮度 / 色温），
 * 直接实现 Media3 的 [RgbMatrix]（单个 GLSL 着色器 pass，矩阵由 CPU 预先算好）。
 *
 * 矩阵为 OpenGL 列主序 4x4：
 *   out_i = contrast * Σ_j S[i][j] * gain_j * c_j + (0.5 * (1 - contrast) + brightness)
 * 其中 S 为以 Rec.709 亮度系数（0.2126 / 0.7152 / 0.0722）构造的饱和度矩阵，
 * gain 为色温对应的红蓝增益（绿通道不变）。
 */
@OptIn(UnstableApi::class)
class HdrCalibrationEffect(initial: HdrCalibration) : RgbMatrix {

    @Volatile
    private var calibration: HdrCalibration = initial

    /**
     * v1.1.7：HDR→SDR 源片专属补偿。
     * Media3 内置 PQ/HLG→SDR 着色器（applyPqBt2020ToBt709Ootf）以 sdrMaxLuminance=500 尼特做归一化，
     * 而 SDR 参考白通常是 100~203 尼特，导致转出来的 SDR 画面整体偏暗、色彩发灰。
     * 该开关打开时在原校准矩阵上叠加 gamma 域约 1.38x 增益（约等于线性光 ×2.3）与 1.06x 饱和度补偿，
     * 用户仍可在色彩校准面板用亮度/对比度/饱和度/色温微调。
     */
    @Volatile
    private var hdrSdrEnhance: Boolean = false

    @Volatile
    private var matrix: FloatArray = buildMatrix(initial, false)

    /**
     * 运行中热更新校准参数：只替换预计算好的 4x4 矩阵（volatile 引用替换，GL 线程每帧读取），
     * 不调用 player.setVideoEffects()。Media3 1.11 在播放中更改效果列表会重新注册输入流并阻塞播放线程
     * （PlaybackVideoGraphWrapper 非自动渲染模式下会死锁 → 卡住/闪退），所以效果对象必须保持不变、只改内部矩阵。
     */
    @Synchronized
    fun update(newCalibration: HdrCalibration) {
        if (calibration.roughlyEquals(newCalibration)) return
        val newMatrix = buildMatrix(newCalibration, hdrSdrEnhance)
        matrix = newMatrix
        calibration = newCalibration
    }

    /** 切换是否叠加 HDR→SDR 亮度/饱和度补偿（只在 HDR 片源走 GL 色调映射时启用）。 */
    @Synchronized
    fun setHdrSdrEnhance(enabled: Boolean) {
        if (hdrSdrEnhance == enabled) return
        val newMatrix = buildMatrix(calibration, enabled)
        matrix = newMatrix
        hdrSdrEnhance = enabled
    }

    override fun getMatrix(presentationTimeUs: Long, useHdr: Boolean): FloatArray = matrix

    // 与 SharpenEffect 同理：效果对象一旦挂进 GL 管线就始终声明为非 no-op，
    // 这样轨道解析后再动态打开 HDR→SDR 增益、或播放中拖动校准滑块时，参数热更新才能真正生效；
    // 若初始返回 true，Media3 可能把该 pass 从 GL 链里裁掉，之后 isNoOp 变 false 也不会补回来。
    override fun isNoOp(width: Int, height: Int): Boolean = false

    companion object {
        const val HDR_SDR_GAIN = 1.38f
        const val HDR_SDR_SATURATION_BOOST = 1.06f

        fun buildMatrix(c: HdrCalibration): FloatArray = buildMatrix(c, false)

        fun buildMatrix(c: HdrCalibration, hdrSdrEnhance: Boolean): FloatArray {
            val saturation = (c.saturation * if (hdrSdrEnhance) HDR_SDR_SATURATION_BOOST else 1f).coerceIn(0f, 2.5f)
            val hdrGain = if (hdrSdrEnhance) HDR_SDR_GAIN else 1f
            val contrast = c.contrast.coerceIn(0.5f, 1.5f)
            val brightness = c.brightness.coerceIn(-0.5f, 0.5f)
            val warmth = c.warmth.coerceIn(-1f, 1f)

            // 色温：正值偏暖（红↑ 蓝↓），负值偏冷（红↓ 蓝↑），绿通道保持不变以维持肤色亮度
            val gains = floatArrayOf(1f + 0.18f * warmth, 1f, 1f - 0.18f * warmth)
            val luma = floatArrayOf(0.2126f, 0.7152f, 0.0722f)

            val m = FloatArray(16)
            for (i in 0..2) {
                for (j in 0..2) {
                    // 饱和度矩阵 S[i][j] = saturation * δ(i,j) + (1 - saturation) * luma[j]（luma 按输入通道 j 加权）
                    val s = (if (i == j) saturation else 0f) + (1f - saturation) * luma[j]
                    // 列主序：列 j，行 i
                    m[j * 4 + i] = contrast * hdrGain * s * gains[j]
                }
                // 平移分量（第 4 列 / 行 i）：以 0.5 中灰为轴做对比度 + 亮度偏移
                m[12 + i] = 0.5f * (1f - contrast) + brightness
            }
            m[15] = 1f
            return m
        }
    }
}

/** HDR 类型描述（用于播放器信息展示与策略判断） */
enum class HdrKind(val label: String) {
    SDR("SDR"),
    PQ("HDR10 / PQ"),
    HLG("HLG"),
    HDR10_PLUS("HDR10+"),
    DOLBY_VISION("Dolby Vision"),
    WIDE_GAMUT_SDR("广色域 SDR"),
    UNKNOWN_HDR("HDR");

    val isHdr: Boolean
        get() = this == PQ || this == HLG || this == HDR10_PLUS || this == DOLBY_VISION || this == UNKNOWN_HDR
}

@OptIn(UnstableApi::class)
fun Format.hdrKind(): HdrKind {
    val mime = sampleMimeType
    val codecs = codecs?.lowercase().orEmpty()
    if (mime == MimeTypes.VIDEO_DOLBY_VISION ||
        mime?.contains("dolby-vision", ignoreCase = true) == true ||
        codecs.startsWith("dvhe") || codecs.startsWith("dvh1") ||
        codecs.startsWith("dvav") || codecs.startsWith("dva1")
    ) {
        return HdrKind.DOLBY_VISION
    }
    val info = colorInfo
    val transfer = info?.colorTransfer ?: -1
    return when {
        transfer == C.COLOR_TRANSFER_ST2084 -> HdrKind.PQ
        transfer == C.COLOR_TRANSFER_HLG -> HdrKind.HLG
        info != null && ColorInfo.isTransferHdr(info) -> HdrKind.UNKNOWN_HDR
        info != null && info.colorSpace == C.COLOR_SPACE_BT2020 -> HdrKind.WIDE_GAMUT_SDR
        else -> HdrKind.SDR
    }
}