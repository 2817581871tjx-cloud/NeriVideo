package moe.ouom.nerivideo.player

import android.os.SystemClock
import java.util.ArrayDeque

/**
 * 实时视频码率统计（直接统计 MediaCodec 解码器真实入队样本的字节数）。
 *
 * 在 [NeriVideoRenderer.onQueueInputBuffer] 里读取 DecoderInputBuffer 的真实压缩样本大小，
 * 比 Format.bitrate 标称值/文件平均码率可靠得多（MKV 等容器经常拿不到标称码率，VBR 片源标称值也不代表当前画面）：
 *  - decodeBps：最近约 1 秒真实入队的压缩字节数换算成 bps（随播放/暂停/倍速变化）；
 *  - contentBps：按媒体时间轴最近约 1 秒样本的码率（片源内容本身的实时码率，与倍速无关）。
 *
 * 只在渲染线程写入、每秒读取一次，开销可忽略；不依赖网络/文件系统，纯内存环形样本。
 */
object VideoBitrateMeter {

    private data class Sample(val wallMs: Long, val ptsUs: Long, val bytes: Long)

    private val lock = Any()
    private val samples = ArrayDeque<Sample>()
    private var lastSampleWallMs: Long = 0L

    private const val MAX_KEEP_WALL_MS = 4_000L
    private const val STALE_MS = 1_500L
    private const val MAX_SAMPLES = 1200

    data class Stats(
        val decodeBps: Long,
        val contentBps: Long,
        val valid: Boolean,
    )

    fun reset() {
        synchronized(lock) {
            samples.clear()
            lastSampleWallMs = 0L
        }
    }

    fun recordVideoSample(bytes: Int, ptsUs: Long) {
        if (bytes <= 0) return
        val now = SystemClock.elapsedRealtime()
        synchronized(lock) {
            lastSampleWallMs = now
            samples.addLast(Sample(now, ptsUs, bytes.toLong()))
            while (samples.isNotEmpty() && now - samples.first().wallMs > MAX_KEEP_WALL_MS) {
                samples.removeFirst()
            }
            while (samples.size > MAX_SAMPLES) samples.removeFirst()
        }
    }

    fun snapshot(): Stats {
        val now = SystemClock.elapsedRealtime()
        synchronized(lock) {
            if (samples.isEmpty() || now - lastSampleWallMs > STALE_MS) {
                return Stats(0L, 0L, false)
            }
            val recent = samples.filter { now - it.wallMs <= 1100L }
            if (recent.isEmpty()) return Stats(0L, 0L, false)

            // 1) 实时解码码率：最近约 1 秒入队的压缩字节数 / 实际时间跨度
            val wallBytes = recent.sumOf { it.bytes }
            val firstWall = recent.first().wallMs
            val wallSpanMs = (now - minOf(firstWall, now - 200L)).coerceAtLeast(200L)
            val decodeBps = clampBps(wallBytes * 8000L / wallSpanMs)

            // 2) 内容实时码率：同一批最近入队样本换算到媒体时间轴（bytes / 媒体时间跨度）。
            // 倍速播放时 decodeBps 会随倍速成倍变化，contentBps 保持片源自身码率，方便区分“解码吞吐”与“片源代码率”。
            val withPts = recent.filter {
                it.ptsUs != androidx.media3.common.C.TIME_UNSET && it.ptsUs >= 0L
            }
            val contentBps = if (withPts.size >= 2) {
                val bytes = withPts.sumOf { it.bytes }
                val minPts = withPts.minOf { it.ptsUs }
                val maxPts = withPts.maxOf { it.ptsUs }
                val spanUs = (maxPts - minPts).coerceAtLeast(200_000L)
                clampBps(bytes * 8L * 1_000_000L / spanUs)
            } else {
                decodeBps
            }
            return Stats(
                decodeBps = decodeBps,
                contentBps = contentBps,
                valid = decodeBps > 0L || contentBps > 0L,
            )
        }
    }

    private fun clampBps(v: Long): Long = v.coerceIn(0L, 5_000_000_000L)
}
