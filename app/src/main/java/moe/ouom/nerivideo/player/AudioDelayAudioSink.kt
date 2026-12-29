package moe.ouom.nerivideo.player

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.ForwardingAudioSink
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * 自定义音频延迟（音画同步）Sink，套在整条音频链路最外层。
 *
 * 原理（不改变采样率、不重采样、不做时间伸缩，只挪动音频在时间轴上的位置）：
 *  - 正延迟（音频比画面慢 N ms）：在下一段要送出的 PCM 之前插入 N ms 静音帧。
 *  - 负延迟（音频比画面快 N ms）：裁掉接下来 N ms 的 PCM 样本。
 *  - configure / flush / reset 时状态归零。
 *
 * v1.2.1 稳定性修复：
 *  - 静音缓冲一旦交给下游，如果下游返回 false，必须把【同一个 ByteBuffer】再次交给它，
 *    不能像旧实现那样重新 allocate 一个新 buffer 丢掉旧 buffer（旧实现会导致 Media3 AudioSink
 *    内部 pending buffer 状态错乱，拖动滑块时卡顿甚至直接崩溃）。
 *  - 每次 handleBuffer 最多推进一个静音块；静音未喂完就返回 false 让渲染器带同一输入缓冲重试，
 *    不再在一个回调里连续灌几十次 handleBuffer。
 *  - 正/负延迟待处理量双向互相抵消，快速来回拖动滑块不会让静音/裁剪量失控增长。
 */
@OptIn(UnstableApi::class)
internal class AudioDelayAudioSink(
    delegate: AudioSink,
    private val delayMsProvider: () -> Int,
) : ForwardingAudioSink(delegate) {

    private var bytesPerFrame: Int = 4          // 默认 2ch × 16bit
    private var sampleRate: Int = 48_000

    /** 已应用到流上的偏移（毫秒） */
    private var appliedDelayMs: Int = 0
    /** 还欠下游的静音字节数（正延迟） */
    private var pendingSilenceBytes: Long = 0L
    /** 还要从输入裁掉的字节数（负延迟） */
    private var pendingSkipBytes: Long = 0L
    /** flush/configure 之后的首个缓冲：需要记录锚点时间戳并按目标值初始化偏移 */
    private var priming: Boolean = true
    private var anchorPtsUs: Long = 0L
    /** 首个真正送到下游的真实音频缓冲要把时间戳锚定到裁剪/静音前的起点 */
    private var anchorOverridePending: Boolean = false

    /** 正在等待下游消费的静音缓冲；下游返回 false 时必须原样重试同一对象 */
    private var pendingSilenceBuffer: ByteBuffer? = null
    private var pendingSilenceChunkBytes: Int = 0

    override fun configure(config: AudioSink.AudioSinkConfig) {
        resetDelayState()
        val format = config.format
        val channels = format.channelCount.coerceAtLeast(1)
        val bytesPerSample = when (format.pcmEncoding) {
            C.ENCODING_PCM_8BIT -> 1
            C.ENCODING_PCM_FLOAT -> 4
            C.ENCODING_PCM_24BIT -> 3
            C.ENCODING_PCM_32BIT -> 4
            else -> 2
        }
        bytesPerFrame = (channels * bytesPerSample).coerceAtLeast(2)
        sampleRate = if (format.sampleRate > 0) format.sampleRate else 48_000
        super.configure(config)
    }

    override fun flush() {
        resetDelayState()
        super.flush()
    }

    override fun reset() {
        resetDelayState()
        super.reset()
    }

    override fun release() {
        resetDelayState()
        super.release()
    }

    private fun resetDelayState() {
        appliedDelayMs = 0
        pendingSilenceBytes = 0L
        pendingSkipBytes = 0L
        priming = true
        anchorOverridePending = false
        pendingSilenceBuffer = null
        pendingSilenceChunkBytes = 0
    }

    private fun clampDelay(ms: Int): Int =
        ms.coerceIn(PlaybackSettingsLimits.MIN_AUDIO_DELAY_MS, PlaybackSettingsLimits.MAX_AUDIO_DELAY_MS)

    private fun msToBytes(ms: Int): Long {
        val frames = (sampleRate.toLong() * ms) / 1000L
        return frames * bytesPerFrame
    }

    private fun cancelOppositeIfPossible() {
        val cancel = minOf(pendingSilenceBytes, pendingSkipBytes)
        if (cancel > 0L) {
            pendingSilenceBytes -= cancel
            pendingSkipBytes -= cancel
        }
    }

    /** 读取最新目标值：与已应用值有差异时调整待补静音 / 待裁剪样本量 */
    private fun syncTargetDelay() {
        val target = clampDelay(delayMsProvider())
        if (target == appliedDelayMs) return
        val delta = target - appliedDelayMs
        appliedDelayMs = target
        if (delta > 0) {
            pendingSilenceBytes += msToBytes(delta)
        } else {
            pendingSkipBytes += msToBytes(-delta)
        }
        cancelOppositeIfPossible()
    }

    /** 创建下一个待喂给下游的静音块（只会创建一个，直到它被下游完全消费） */
    private fun ensureSilenceChunk() {
        if (pendingSilenceBuffer != null) return
        if (pendingSilenceBytes <= 0L) return
        var bytes = minOf(pendingSilenceBytes, MAX_SILENCE_CHUNK_BYTES.toLong())
            .coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        // 对齐到完整帧，避免采样错位
        bytes -= bytes % bytesPerFrame
        if (bytes <= 0) {
            pendingSilenceBytes = 0L
            return
        }
        val silence = try {
            ByteBuffer.allocateDirect(bytes).order(ByteOrder.nativeOrder()).apply { limit(bytes) }
        } catch (_: OutOfMemoryError) {
            pendingSilenceBytes = 0L
            return
        } catch (_: Throwable) {
            pendingSilenceBytes = 0L
            return
        }
        pendingSilenceBuffer = silence
        pendingSilenceChunkBytes = bytes
    }

    override fun handleBuffer(buffer: ByteBuffer, presentationTimeUs: Long, encodedAccessUnitCount: Int): Boolean {
        if (priming) {
            priming = false
            anchorPtsUs = presentationTimeUs
            anchorOverridePending = true
        }
        syncTargetDelay()

        // 1) 补静音（正延迟 / 增大延迟）。每次最多推进一个静音块，失败时保留同一个 buffer 重试。
        ensureSilenceChunk()
        val silence = pendingSilenceBuffer
        if (silence != null) {
            val pts = if (anchorOverridePending) anchorPtsUs else presentationTimeUs
            val accepted = super.handleBuffer(silence, pts, encodedAccessUnitCount)
            if (!accepted) return false
            pendingSilenceBuffer = null
            pendingSilenceBytes = (pendingSilenceBytes - pendingSilenceChunkBytes).coerceAtLeast(0L)
            pendingSilenceChunkBytes = 0
            if (pendingSilenceBytes > 0L) return false // 下一轮再用同一个输入缓冲接着补
        }

        // 2) 跳过开头若干样本（负延迟 / 减小延迟）
        if (pendingSkipBytes > 0L) {
            val remaining = buffer.remaining()
            if (remaining <= 0) return true
            val skip = minOf(pendingSkipBytes, remaining.toLong()).toInt()
            buffer.position(buffer.position() + skip)
            pendingSkipBytes -= skip
            if (!buffer.hasRemaining()) {
                // 整个缓冲都被裁掉，视为已消费
                buffer.position(buffer.limit())
                return true
            }
        }

        // 3) 交给下游；首个通过的真实缓冲把时间戳锚定回裁剪前的起点
        val pts = if (anchorOverridePending) anchorPtsUs else presentationTimeUs
        val accepted = super.handleBuffer(buffer, pts, encodedAccessUnitCount)
        if (accepted) anchorOverridePending = false
        return accepted
    }

    private companion object {
        const val MAX_SILENCE_CHUNK_BYTES = 64 * 1024
    }
}

/** 音频延迟的合法范围（毫秒），设置存取与 Sink 共用 */
object PlaybackSettingsLimits {
    const val MIN_AUDIO_DELAY_MS = -3000
    const val MAX_AUDIO_DELAY_MS = 3000
}
