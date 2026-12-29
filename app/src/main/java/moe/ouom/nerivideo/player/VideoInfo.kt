package moe.ouom.nerivideo.player

import androidx.media3.common.Format

/** 视频信息面板的一次快照（全部格式化成可直接展示的字符串/数值） */
data class VideoInfoSnapshot(
    val videoCodec: String = "—",
    val videoLanguage: String = "—",
    val videoResolution: String = "—",
    val videoFrameRate: String = "—",
    val videoBitrateKbps: Long = 0L,
    val videoHdr: String = "—",
    val videoDecoder: String = "—",
    val audioCodec: String = "—",
    val audioLanguage: String = "—",
    val audioChannels: String = "—",
    val audioSampleRate: String = "—",
    val audioBitrateKbps: Long = 0L,
    val audioDecoder: String = "—",
    val textCodec: String = "—",
    val textLanguage: String = "—",
    val container: String = "—",
    val fileName: String = "",
    val fileSize: String = "—",
    val duration: String = "—",
    val inputBitrateBps: Long = 0L,
    val decodeBitrateBps: Long = 0L,
    val droppedFrames: Int = 0,
    val glPipelineText: String = "—",
    val bitrateSource: String = "—",
)

data class BitrateSample(
    val timestampMs: Long,
    val decodeBps: Long,
    val inputBps: Long,
)

object VideoInfoFormatter {

    fun codecLabel(mime: String?, codecs: String?, fallback: String = "未知"): String {
        val m = mime?.lowercase().orEmpty()
        val c = codecs?.lowercase().orEmpty()
        val name = when {
            m.contains("dolby-vision") || c.startsWith("dvhe") || c.startsWith("dvh1") ||
                c.startsWith("dvav") || c.startsWith("dva1") -> "Dolby Vision"
            m == "video/hevc" || c.startsWith("hev") || c.startsWith("hvc") -> "HEVC (H.265)"
            m == "video/avc" || c.startsWith("avc") -> "H.264 / AVC"
            m == "video/av01" || c.startsWith("av01") -> "AV1"
            m == "video/vp9" -> "VP9"
            m == "video/vp8" -> "VP8"
            m == "video/mp4v-es" -> "MPEG-4 Part 2"
            m == "video/mpeg2" -> "MPEG-2"
            m == "audio/mp4a-latm" || c.startsWith("mp4a") -> "AAC"
            m == "audio/ac3" || c == "ac3" -> "AC-3"
            m == "audio/eac3" || m == "audio/eac3-joc" || c.startsWith("ec-3") -> "E-AC3 (Dolby Digital Plus)"
            m == "audio/opus" -> "Opus"
            m == "audio/vorbis" -> "Vorbis"
            m == "audio/flac" -> "FLAC"
            m == "audio/mpeg" -> "MP3"
            m == "audio/raw" || m.contains("pcm") -> "PCM"
            m == "audio/true-hd" || m.contains("truehd") -> "Dolby TrueHD"
            m == "audio/vnd.dts" || m.contains("dts") -> "DTS"
            m == "text/ssa" || m == "text/x-ssa" || m == "application/ssa" || m == "application/x-ass" -> "ASS / SSA 字幕"
            m == "application/subrip" || m == "application/x-subrip" -> "SRT 字幕"
            m == "text/vtt" || m == "application/vtt" -> "WebVTT 字幕"
            m == "application/ttml+xml" -> "TTML 字幕"
            m == "text/x-ssa" || c.contains("ass") && c.contains("text") -> "ASS / SSA 字幕"
            else -> {
                val base = mime?.substringAfter('/', "")?.takeIf { it.isNotBlank() }?.uppercase()
                val codecPart = codecs?.takeIf { it.isNotBlank() }
                when {
                    base != null && codecPart != null -> "$base · $codecPart"
                    base != null -> base
                    codecPart != null -> codecPart
                    else -> fallback
                }
            }
        }
        return name
    }

    fun languageLabel(language: String?): String {
        val l = language?.lowercase()?.trim().orEmpty()
        return when {
            l.startsWith("zh") || l == "chi" || l == "zho" || l == "cmn" -> "中文"
            l.startsWith("en") || l == "eng" -> "英语"
            l.startsWith("ja") || l == "jpn" -> "日语"
            l.startsWith("ko") || l == "kor" -> "韩语"
            l.startsWith("fr") || l == "fra" || l == "fre" -> "法语"
            l.startsWith("de") || l == "deu" || l == "ger" -> "德语"
            l.startsWith("es") || l == "spa" -> "西班牙语"
            l.startsWith("ru") || l == "rus" -> "俄语"
            l.startsWith("pt") || l == "por" -> "葡萄牙语"
            l.startsWith("it") || l == "ita" -> "意大利语"
            l.isBlank() || l == "und" || l == "unknown" -> "未标记"
            else -> language!!
        }
    }

    fun textLabel(format: Format?): String {
        if (format == null) return "无字幕轨"
        val codecs = format.codecs
        val mime = format.sampleMimeType
        val base = codecLabel(mime, codecs, fallback = "文本字幕")
        val generic = mime == "text/plain" || (mime?.startsWith("text/") == true && codecs.isNullOrBlank() && base.equals("TEXT", true))
        return if (generic) "Text subtitles with various tags" else base
    }

    fun channelsLabel(count: Int): String {
        if (count <= 0) return "—"
        val layout = when (count) {
            1 -> "单声道"
            2 -> "立体声"
            6 -> "5.1 环绕"
            8 -> "7.1 环绕"
            else -> "$count 声道"
        }
        return "$count（$layout）"
    }
}
