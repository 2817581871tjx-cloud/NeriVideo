package moe.ouom.nerivideo.player

import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import java.nio.ByteBuffer

/**
 * v1.3.5：视频信息补全探测。
 *
 * Media3 的轨道 Format 在部分 MKV / E-AC3 / Dolby Vision 片源上拿不到帧率（frameRate = -1）
 * 和音频码率（bitrate = -1）：MKV 的视频 TrackEntry 可能不写 DefaultDuration，音频 TrackEntry 本身也没有码率字段。
 * 这里用系统 MediaExtractor 做一次轻量探测：
 *  1. 视频轨：读 KEY_FRAME_RATE / KEY_CAPTURE_RATE（Android 的 Matroska 解析器会按 DefaultDuration 给出帧率）；
 *  2. 音频轨：优先读 KEY_BIT_RATE；拿不到时直接读取开头约 2–3 秒的压缩音频样本字节数与 PTS 跨度，
 *     用「真实字节数 × 8 ÷ 媒体时长」算出实际平均码率（只读压缩样本，不占太多内存/IO）。
 *
 * 独立于播放器，后台线程调用，结果由 VideoPlayerEngine 缓存。
 */
object MediaInfoProbe {

    data class Result(
        val videoFrameRate: Float? = null,
        val audioBitrateBps: Long? = null,
    )

    fun probe(context: Context, uri: Uri): Result {
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(context.applicationContext, uri, null)
            var frameRate: Float? = null
            var audioBitrate: Long? = null
            var audioTrack = -1
            var audioBitrateFromFormat: Long? = null
            for (i in 0 until extractor.trackCount) {
                val format = runCatching { extractor.getTrackFormat(i) }.getOrNull() ?: continue
                val mime = runCatching { format.getString(MediaFormat.KEY_MIME) }.getOrNull()
                    ?.lowercase().orEmpty()
                if (mime.startsWith("video/")) {
                    if (frameRate == null) {
                        frameRate = readFrameRate(format)
                    }
                } else if (mime.startsWith("audio/")) {
                    if (audioTrack < 0) {
                        audioTrack = i
                        audioBitrateFromFormat = readBitrate(format)
                    }
                }
            }
            if (audioTrack >= 0) {
                audioBitrate = audioBitrateFromFormat?.takeIf { it > 0L }
                    ?: estimateTrackBitrate(extractor, audioTrack)
            }
            return Result(
                videoFrameRate = frameRate?.takeIf { it.isFinite() && it in 1f..240f },
                audioBitrateBps = audioBitrate?.takeIf { it > 0L },
            )
        } finally {
            runCatching { extractor.release() }
        }
    }

    private fun readFrameRate(format: MediaFormat): Float? {
        val keys = listOf(MediaFormat.KEY_FRAME_RATE, MediaFormat.KEY_CAPTURE_RATE)
        for (key in keys) {
            if (!runCatching { format.containsKey(key) }.getOrDefault(false)) continue
            val value = runCatching { format.getFloat(key) }.getOrNull()
                ?: runCatching { format.getInteger(key).toFloat() }.getOrNull()
                ?: continue
            if (value.isFinite() && value in 1f..240f) return value
        }
        return null
    }

    private fun readBitrate(format: MediaFormat): Long? {
        if (!runCatching { format.containsKey(MediaFormat.KEY_BIT_RATE) }.getOrDefault(false)) return null
        val value = runCatching { format.getInteger(MediaFormat.KEY_BIT_RATE) }.getOrNull() ?: return null
        return value.toLong().takeIf { it > 0L }
    }

    /**
     * 读取音频轨开头约 2–3 秒样本，按真实压缩字节数 / 媒体时间跨度估算平均码率。
     * 例：E-AC3 5.1 每帧 1536 采样（32ms@48kHz），读 64 帧左右约 2 秒、几十 KB，开销很小。
     */
    private fun estimateTrackBitrate(extractor: MediaExtractor, trackIndex: Int): Long? {
        val buffer = ByteBuffer.allocate(1 shl 20)
        return runCatching {
            extractor.selectTrack(trackIndex)
            runCatching { extractor.seekTo(0L, MediaExtractor.SEEK_TO_CLOSEST_SYNC) }
            var totalBytes = 0L
            var firstUs = -1L
            var lastUs = -1L
            var count = 0
            while (count < 600) {
                val size = extractor.readSampleData(buffer, 0)
                if (size < 0) break
                val pts = extractor.sampleTime
                if (pts >= 0L) {
                    if (firstUs < 0L) firstUs = pts
                    lastUs = pts
                }
                totalBytes += size.toLong()
                count++
                // 有 2 秒以上跨度就够稳定；或累计 400 帧
                if (firstUs >= 0L && lastUs - firstUs >= 2_000_000L) break
                if (!extractor.advance()) break
            }
            if (totalBytes <= 0L || firstUs < 0L || lastUs <= firstUs || count < 2) {
                return@runCatching null
            }
            // 最后一个样本的时长按平均帧间隔补上，避免码率被高估约 1/N
            val avgStep = (lastUs - firstUs).toDouble() / (count - 1).toDouble()
            val durationUs = (lastUs - firstUs).toDouble() + avgStep
            if (durationUs <= 0.0) return@runCatching null
            (totalBytes * 8.0 * 1_000_000.0 / durationUs).toLong()
        }.getOrNull()
    }
}
