package moe.ouom.nerivideo.player

import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri

/**
 * 轻量 HDR 预探测：只关心一件事——能不能确定这段视频是「明确的 SDR」。
 *
 *  - 明确 SDR（系统给出 COLOR_TRANSFER_SDR_VIDEO 且不是 BT.2020 广色域、不是 Dolby Vision）→ 返回 true，
 *    播放器可以跳过 OpenGL 视频效果管线，走硬解直出 SurfaceView 的低功耗路径；
 *  - HDR / Dolby Vision / 文件名含 HDR 提示 / 色彩字段缺失 / 探测失败 → 返回 false，
 *    走 GL 管线兜底，避免 MKV 等容器色彩元数据缺失时把 HDR 误判成 SDR。
 *
 * 结果按 Uri 做 LRU 缓存，避免同一视频反复探测。
 */
object HdrProbe {

    private val cache = object : LinkedHashMap<String, Boolean>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Boolean>?): Boolean = size > 32
    }

    fun isDefinitelySdr(context: Context, uri: Uri): Boolean {
        val key = uri.toString()
        synchronized(cache) { cache[key]?.let { return it } }
        val result = runCatching { probe(context.applicationContext, uri) }.getOrDefault(false)
        synchronized(cache) { cache[key] = result }
        return result
    }

    private fun probe(context: Context, uri: Uri): Boolean {
        // 文件名里明确带 HDR / DV / Dolby Vision / HLG 的，先保守判为需要 GL 管线
        val name = (uri.lastPathSegment ?: "").lowercase()
        if (name.contains("dolby") || name.contains("dovi") || name.contains("hdr") ||
            name.contains("hlg") || Regex("(^|[. _-])dv([. _-]|$)").containsMatchIn(name)
        ) {
            return false
        }
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(context, uri, null)
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = runCatching { format.getString(MediaFormat.KEY_MIME) }.getOrNull() ?: continue
                if (!mime.startsWith("video/")) continue
                val codecs = runCatching { format.getString("codecs-string") }.getOrNull()
                    ?.lowercase().orEmpty()
                if (mime.contains("dolby-vision", ignoreCase = true) ||
                    codecs.startsWith("dvhe") || codecs.startsWith("dvh1") ||
                    codecs.startsWith("dvav") || codecs.startsWith("dva1")
                ) {
                    return false
                }
                val transfer = if (format.containsKey(MediaFormat.KEY_COLOR_TRANSFER)) {
                    runCatching { format.getInteger(MediaFormat.KEY_COLOR_TRANSFER) }.getOrDefault(-1)
                } else {
                    -1
                }
                val standard = if (format.containsKey(MediaFormat.KEY_COLOR_STANDARD)) {
                    runCatching { format.getInteger(MediaFormat.KEY_COLOR_STANDARD) }.getOrDefault(-1)
                } else {
                    -1
                }
                if (transfer == MediaFormat.COLOR_TRANSFER_ST2084 || transfer == MediaFormat.COLOR_TRANSFER_HLG) {
                    return false
                }
                if (standard == MediaFormat.COLOR_STANDARD_BT2020) return false
                // v1.3.0：只有系统明确给出 SDR 传递函数时才判定为明确 SDR。
                // 旧版把「缺失色彩元数据」也当成 SDR（激进零 GPU 策略），MKV 的 HDR/Dolby Vision
                // 经常拿不到 colr 信息，会被误判直通，导致 HDR 输出异常或画面闪烁。
                // 元数据缺失时交给 GL 管线兜底，再由轨道解析结果动态关闭 HDR 增益，兼顾正确性与功耗。
                if (transfer == MediaFormat.COLOR_TRANSFER_SDR_VIDEO) {
                    return true
                }
                return false
            }
            return false
        } finally {
            runCatching { extractor.release() }
        }
    }
}