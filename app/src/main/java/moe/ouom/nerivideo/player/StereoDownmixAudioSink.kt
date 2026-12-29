package moe.ouom.nerivideo.player

import android.media.AudioFormat as PlatformAudioFormat
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.ForwardingAudioSink
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.tanh
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** 最近一次被下混的片源声道布局（供界面提示用） */
data class StereoDownmixInfo(val channelCount: Int)

/** 当前是否有片源正在走「多声道 → 立体声」下混，播放线程写入、界面线程读取 */
object StereoDownmixState {
    private val _info = MutableStateFlow<StereoDownmixInfo?>(null)
    val info: StateFlow<StereoDownmixInfo?> = _info.asStateFlow()

    internal fun update(value: StereoDownmixInfo?) {
        if (_info.value != value) _info.value = value
    }
}

/**
 * 多声道片源自动下混为立体声（ITU-R BS.775 风格系数），放在 NeriPlayer 音效 Sink 之外层。
 *
 * 为什么需要：NeriPlayer 的 native DSP 只接受 1–2 声道 PCM（Engine::configure 限制 channelCount ≤ 2），
 * 电影常见的 5.1 / 7.1 音轨（AAC 5.1、AC3/EAC3 解码后、DTS 等）会被判为 UNSUPPORTED_FORMAT 而整个旁路。
 * 这里在 configure 阶段把多声道 PCM 格式改写成 2.0 立体声，并在每个缓冲送入前做下混：
 *   左 = FL + 0.707·FC + 0.707·(BL/SL) + 0.5·LFE (+ 0.5·BC …)
 *   右 = FR + 0.707·FC + 0.707·(BR/SR) + 0.5·LFE (+ 0.5·BC …)
 * 之后 DSP 拿到的就是普通双声道 PCM，均衡器 / 空间 / 动态 / 扬声器优化 / 倍速全部正常生效。
 *
 * 不改变采样率与采样编码（16bit/float/24bit/32bit 原样保持），不做重采样；输出电平超过 0.8 时用软限幅收尾，
 * 既不降低对白响度，也避免下混叠加导致硬削波。
 */
@UnstableApi
internal class StereoDownmixAudioSink(delegate: AudioSink) : ForwardingAudioSink(delegate) {

    private class Plan(
        val inChannels: Int,
        val encoding: Int,
        val sampleBytes: Int,
        val coeffLeft: FloatArray,
        val coeffRight: FloatArray,
    ) {
        val inFrameBytes: Int = inChannels * sampleBytes
        val outFrameBytes: Int = 2 * sampleBytes
    }

    private var plan: Plan? = null
    private var pendingInput: ByteBuffer? = null
    private var converted: ByteBuffer = EMPTY
    private var converterScratch: ByteBuffer = EMPTY

    override fun configure(config: AudioSink.AudioSinkConfig) {
        clearPending()
        val format = config.format
        val plan = buildPlan(format)
        if (plan == null) {
            this.plan = null
            StereoDownmixState.update(null)
            super.configure(config)
            return
        }
        this.plan = plan
        StereoDownmixState.update(StereoDownmixInfo(format.channelCount))
        val stereoFormat = format.buildUpon()
            .setChannelCount(2)
            .setChannelMask(PlatformAudioFormat.CHANNEL_OUT_STEREO)
            .build()
        val newConfig = AudioSink.AudioSinkConfig.Builder(stereoFormat)
            .setPreferredBufferSizeOverride(config.preferredBufferSizeOverride)
            .setOutputChannelMapping(config.outputChannelMapping)
            .setTimeline(config.timeline)
            .setMediaPeriodId(config.mediaPeriodId)
            .build()
        super.configure(newConfig)
    }

    override fun flush() {
        clearPending()
        super.flush()
    }

    override fun reset() {
        clearPending()
        plan = null
        StereoDownmixState.update(null)
        super.reset()
    }

    override fun release() {
        clearPending()
        plan = null
        StereoDownmixState.update(null)
        super.release()
    }

    override fun handleBuffer(buffer: ByteBuffer, presentationTimeUs: Long, encodedAccessUnitCount: Int): Boolean {
        val plan = plan ?: return super.handleBuffer(buffer, presentationTimeUs, encodedAccessUnitCount)
        if (pendingInput !== buffer) {
            if (!downmix(buffer, plan)) {
                // 只有内存分配失败等极端情况才会走到这里：原样交给下游，绝不丢数据
                return super.handleBuffer(buffer, presentationTimeUs, encodedAccessUnitCount)
            }
            pendingInput = buffer
        }
        if (!super.handleBuffer(converted, presentationTimeUs, encodedAccessUnitCount)) return false
        buffer.position(buffer.limit())
        pendingInput = null
        return true
    }

    private fun clearPending() {
        pendingInput = null
    }

    private fun downmix(buffer: ByteBuffer, plan: Plan): Boolean {
        val source = buffer.duplicate().order(ByteOrder.nativeOrder())
        val frames = source.remaining() / plan.inFrameBytes
        if (frames <= 0) return false
        val outBytes = frames * plan.outFrameBytes
        if (converted.capacity() < outBytes) {
            val target = maxOf(outBytes, converted.capacity() * 2)
            converted = try {
                ByteBuffer.allocateDirect(target).order(ByteOrder.nativeOrder())
            } catch (_: OutOfMemoryError) {
                return false
            }
        }
        converted.clear()
        val out = converted
        val cL = plan.coeffLeft
        val cR = plan.coeffRight
        val channels = plan.inChannels
        when (plan.encoding) {
            C.ENCODING_PCM_16BIT -> {
                for (frame in 0 until frames) {
                    var l = 0f
                    var r = 0f
                    for (ch in 0 until channels) {
                        val s = source.short.toFloat() * (1f / 32768f)
                        l += s * cL[ch]
                        r += s * cR[ch]
                    }
                    out.putShort((softLimit(l) * 32767f).toInt().coerceIn(-32768, 32767).toShort())
                    out.putShort((softLimit(r) * 32767f).toInt().coerceIn(-32768, 32767).toShort())
                }
            }
            C.ENCODING_PCM_FLOAT -> {
                for (frame in 0 until frames) {
                    var l = 0f
                    var r = 0f
                    for (ch in 0 until channels) {
                        val s = source.float
                        l += s * cL[ch]
                        r += s * cR[ch]
                    }
                    out.putFloat(softLimit(l))
                    out.putFloat(softLimit(r))
                }
            }
            C.ENCODING_PCM_32BIT -> {
                for (frame in 0 until frames) {
                    var l = 0f
                    var r = 0f
                    for (ch in 0 until channels) {
                        val s = source.int.toFloat() * (1f / 2147483648f)
                        l += s * cL[ch]
                        r += s * cR[ch]
                    }
                    out.putInt((softLimit(l) * 2147483647f).toLong().toInt())
                    out.putInt((softLimit(r) * 2147483647f).toLong().toInt())
                }
            }
            C.ENCODING_PCM_24BIT -> {
                for (frame in 0 until frames) {
                    var l = 0f
                    var r = 0f
                    for (ch in 0 until channels) {
                        val s = read24(source) * (1f / 8388608f)
                        l += s * cL[ch]
                        r += s * cR[ch]
                    }
                    write24(out, softLimit(l))
                    write24(out, softLimit(r))
                }
            }
            else -> return false
        }
        converted.limit(outBytes)
        converted.position(0)
        return true
    }

    private fun read24(buffer: ByteBuffer): Int {
        val b0 = buffer.get().toInt() and 0xFF
        val b1 = buffer.get().toInt() and 0xFF
        val b2 = buffer.get().toInt()
        return (b2 shl 16) or (b1 shl 8) or b0
    }

    private fun write24(buffer: ByteBuffer, value: Float) {
        val v = (value * 8388607f).toInt().coerceIn(-8388608, 8388607)
        buffer.put((v and 0xFF).toByte())
        buffer.put(((v shr 8) and 0xFF).toByte())
        buffer.put(((v shr 16) and 0xFF).toByte())
    }

    companion object {
        private val EMPTY: ByteBuffer = ByteBuffer.allocateDirect(0).order(ByteOrder.nativeOrder())

        private const val CENTER = 0.70710678f
        private const val SURROUND = 0.70710678f
        private const val LFE = 0.5f
        private const val BACK_CENTER = 0.5f
        private const val OTHER = 0.5f

        /** 与下混后电平超过该值时启用软限幅 */
        private const val KNEE = 0.8f

        private fun softLimit(x: Float): Float = when {
            x > KNEE -> KNEE + (1f - KNEE) * tanh((x - KNEE) / (1f - KNEE))
            x < -KNEE -> -KNEE + (1f - KNEE) * tanh((x + KNEE) / (1f - KNEE))
            else -> x
        }

        private fun sampleBytesOf(encoding: Int): Int = when (encoding) {
            C.ENCODING_PCM_16BIT -> 2
            C.ENCODING_PCM_24BIT -> 3
            C.ENCODING_PCM_32BIT, C.ENCODING_PCM_FLOAT -> 4
            else -> 0
        }

        /** 未带 channelMask（或与声道数不匹配）时，按 Media3 / 系统惯例推断标准布局 */
        private fun defaultMask(channels: Int): Int = when (channels) {
            1 -> PlatformAudioFormat.CHANNEL_OUT_MONO
            2 -> PlatformAudioFormat.CHANNEL_OUT_STEREO
            3 -> PlatformAudioFormat.CHANNEL_OUT_STEREO or PlatformAudioFormat.CHANNEL_OUT_FRONT_CENTER
            4 -> PlatformAudioFormat.CHANNEL_OUT_FRONT_LEFT or PlatformAudioFormat.CHANNEL_OUT_FRONT_RIGHT or
                PlatformAudioFormat.CHANNEL_OUT_BACK_LEFT or PlatformAudioFormat.CHANNEL_OUT_BACK_RIGHT
            5 -> PlatformAudioFormat.CHANNEL_OUT_FRONT_LEFT or PlatformAudioFormat.CHANNEL_OUT_FRONT_RIGHT or
                PlatformAudioFormat.CHANNEL_OUT_FRONT_CENTER or PlatformAudioFormat.CHANNEL_OUT_BACK_LEFT or
                PlatformAudioFormat.CHANNEL_OUT_BACK_RIGHT
            6 -> PlatformAudioFormat.CHANNEL_OUT_FRONT_LEFT or PlatformAudioFormat.CHANNEL_OUT_FRONT_RIGHT or
                PlatformAudioFormat.CHANNEL_OUT_FRONT_CENTER or PlatformAudioFormat.CHANNEL_OUT_LOW_FREQUENCY or
                PlatformAudioFormat.CHANNEL_OUT_BACK_LEFT or PlatformAudioFormat.CHANNEL_OUT_BACK_RIGHT
            7 -> PlatformAudioFormat.CHANNEL_OUT_FRONT_LEFT or PlatformAudioFormat.CHANNEL_OUT_FRONT_RIGHT or
                PlatformAudioFormat.CHANNEL_OUT_FRONT_CENTER or PlatformAudioFormat.CHANNEL_OUT_LOW_FREQUENCY or
                PlatformAudioFormat.CHANNEL_OUT_BACK_LEFT or PlatformAudioFormat.CHANNEL_OUT_BACK_RIGHT or
                PlatformAudioFormat.CHANNEL_OUT_BACK_CENTER
            8 -> PlatformAudioFormat.CHANNEL_OUT_FRONT_LEFT or PlatformAudioFormat.CHANNEL_OUT_FRONT_RIGHT or
                PlatformAudioFormat.CHANNEL_OUT_FRONT_CENTER or PlatformAudioFormat.CHANNEL_OUT_LOW_FREQUENCY or
                PlatformAudioFormat.CHANNEL_OUT_BACK_LEFT or PlatformAudioFormat.CHANNEL_OUT_BACK_RIGHT or
                PlatformAudioFormat.CHANNEL_OUT_SIDE_LEFT or PlatformAudioFormat.CHANNEL_OUT_SIDE_RIGHT
            else -> 0
        }

        private fun buildPlan(format: Format): Plan? {
            if (format.sampleMimeType != MimeTypes.AUDIO_RAW) return null
            val channels = format.channelCount
            if (channels <= 2 || channels > 8) return null
            val encoding = format.pcmEncoding
            val sampleBytes = sampleBytesOf(encoding)
            if (sampleBytes == 0) return null

            val declared = format.channelMask
            val mask = if (declared != 0 && Integer.bitCount(declared) == channels) declared else defaultMask(channels)
            if (mask == 0 || Integer.bitCount(mask) != channels) return null

            val cL = FloatArray(channels)
            val cR = FloatArray(channels)
            var index = 0
            var bit = 1
            while (bit != 0 && index < channels) {
                if (mask and bit != 0) {
                    when (bit) {
                        PlatformAudioFormat.CHANNEL_OUT_FRONT_LEFT -> { cL[index] = 1f }
                        PlatformAudioFormat.CHANNEL_OUT_FRONT_RIGHT -> { cR[index] = 1f }
                        PlatformAudioFormat.CHANNEL_OUT_FRONT_CENTER -> { cL[index] = CENTER; cR[index] = CENTER }
                        PlatformAudioFormat.CHANNEL_OUT_LOW_FREQUENCY -> { cL[index] = LFE; cR[index] = LFE }
                        PlatformAudioFormat.CHANNEL_OUT_BACK_LEFT -> { cL[index] = SURROUND }
                        PlatformAudioFormat.CHANNEL_OUT_BACK_RIGHT -> { cR[index] = SURROUND }
                        PlatformAudioFormat.CHANNEL_OUT_SIDE_LEFT -> { cL[index] = SURROUND }
                        PlatformAudioFormat.CHANNEL_OUT_SIDE_RIGHT -> { cR[index] = SURROUND }
                        PlatformAudioFormat.CHANNEL_OUT_FRONT_LEFT_OF_CENTER -> { cL[index] = CENTER }
                        PlatformAudioFormat.CHANNEL_OUT_FRONT_RIGHT_OF_CENTER -> { cR[index] = CENTER }
                        PlatformAudioFormat.CHANNEL_OUT_BACK_CENTER -> { cL[index] = BACK_CENTER; cR[index] = BACK_CENTER }
                        else -> { cL[index] = OTHER; cR[index] = OTHER }
                    }
                    index++
                }
                bit = bit shl 1
            }
            return Plan(channels, encoding, sampleBytes, cL, cR)
        }
    }
}