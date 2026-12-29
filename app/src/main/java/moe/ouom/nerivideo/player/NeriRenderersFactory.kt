package moe.ouom.nerivideo.player

import android.content.Context
import android.media.MediaFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.mediacodec.MediaCodecAdapter
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.video.MediaCodecVideoRenderer
import androidx.media3.exoplayer.video.VideoRendererEventListener
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.DecoderManager
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.FfmpegVideoRenderer
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.NextRenderersFactory
import moe.ouom.neriplayer.core.player.audio.effects.AudioEffectsAudioSink
import moe.ouom.nerivideo.settings.PlaybackSettingsStore

/**
 * 播放器渲染器工厂（参考 anilbeesetti/nextplayer 的 NextRenderersFactory + NeriPlayer 的 ReactiveRenderersFactory）。
 *
 *  - 视频/音频解码：nextlib（FFmpeg）接管，DecoderManager 负责硬件 / FFmpeg 软解切换；
 *    这里额外打开扩展渲染器，保证 FFmpeg 软解码器始终存在、可作为硬件解码失败时的真实兜底
 *  - 视频渲染：使用 [NeriVideoRenderer]，支持硬件解码器色调映射请求 + OpenGL 色调映射兜底
 *  - 多声道下混：最外层 StereoDownmixAudioSink 把 5.1 / 7.1 等电影音轨按 ITU 系数下混成 2.0 立体声，
 *    因为 NeriPlayer 原生 DSP 只接受 1–2 声道 PCM，不做下混会导致多声道片源整个旁路音效
 *  - 音频输出：在 DefaultAudioSink 外包一层 NeriPlayer 的 AudioEffectsAudioSink，
 *    视频里的音轨与音乐走完全相同的 104 参数原生 DSP 链路
 *  - 关闭 AudioTrack PlaybackParams 与浮点输出，让 Media3 Sonic 统一完成 0.1x–4.0x 变速与 0.25–2.0 变调
 */
@UnstableApi
class NeriRenderersFactory(
    context: Context,
    private val decoderManagerRef: DecoderManager? = null,
) : NextRenderersFactory(context) {

    init {
        // 让 NextRenderersFactory 追加 FfmpegVideoRenderer / FfmpegAudioRenderer（扩展渲染器模式 ON）
        // 关键：必须把 DecoderManager 注册给 NextRenderersFactory。
        // createRenderers 时会调用 controller.wrapRenderers 把「解码器模式切换」托管到 controller 上；
        // 不注册的话 controller 不持有 renderers，之后 DecoderManager.attach(player) 会直接抛
        // IllegalStateException("Set this DecoderManager on NextRenderersFactory before building the player") → 进播放页闪退。
        decoderManagerRef?.let { setDecoderManager(it) }
        // setDecoderManager 内部已经打开扩展渲染器（EXTENSION_RENDERER_MODE_ON）并启用解码器回退；
        // 没有传 DecoderManager 时这里兜底保持 FFmpeg 渲染器可用
        setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON)
    }

    /**
     * HDR 视频硬件色调映射：在 Android 12+ 上给解码器 MediaFormat 加 KEY_COLOR_TRANSFER_REQUEST=SDR_VIDEO，
     * 让各厂商硬件解码器（高通 / 联发科 / 三星 / 华为 / Google 等）尽量直接输出 SDR 帧（零 GPU 开销、不触发屏幕 HDR 全局高亮）。
     * 若当前解码器拒绝该请求则移除 key 回退原始创建，后续由 OpenGL 色调映射兜底。
     */
    override fun getCodecAdapterFactory(): MediaCodecAdapter.Factory {
        val delegate = super.getCodecAdapterFactory()
        return MediaCodecAdapter.Factory { configuration ->
            val settings = PlaybackSettingsStore.settings.value
            val hdrSource = runCatching { configuration.format.hdrKind().isHdr }.getOrDefault(false)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && settings.hdrToneMapping && hdrSource) {
                val mediaFormat = configuration.mediaFormat
                val requested = runCatching {
                    mediaFormat.setInteger(
                        MediaFormat.KEY_COLOR_TRANSFER_REQUEST,
                        MediaFormat.COLOR_TRANSFER_SDR_VIDEO,
                    )
                    true
                }.getOrDefault(false)
                if (requested) {
                    try {
                        return@Factory delegate.createAdapter(configuration)
                    } catch (_: Exception) {
                        // 解码器不支持 COLOR_TRANSFER_REQUEST：恢复原始 MediaFormat 再创建一次
                        runCatching { mediaFormat.removeKey(MediaFormat.KEY_COLOR_TRANSFER_REQUEST) }
                    }
                }
            }
            delegate.createAdapter(configuration)
        }
    }

    override fun buildVideoRenderers(
        context: Context,
        extensionRendererMode: Int,
        mediaCodecSelector: MediaCodecSelector,
        enableDecoderFallback: Boolean,
        eventHandler: Handler,
        eventListener: VideoRendererEventListener,
        allowedVideoJoiningTimeMs: Long,
        out: ArrayList<Renderer>,
    ) {
        val selector = wrapSelectorWithDecoderManager(mediaCodecSelector)
        val builder = MediaCodecVideoRenderer.Builder(context)
            .setCodecAdapterFactory(getCodecAdapterFactory())
            .setMediaCodecSelector(selector)
            .setAllowedJoiningTimeMs(allowedVideoJoiningTimeMs)
            .setEnableDecoderFallback(enableDecoderFallback)
            .setEventHandler(eventHandler)
            .setEventListener(eventListener)
            .setMaxDroppedFramesToNotify(50)
        out.add(
            NeriVideoRenderer(builder) {
                PlaybackSettingsStore.settings.value.hdrToneMapping
            }
        )

        if (extensionRendererMode == EXTENSION_RENDERER_MODE_OFF) return
        var index = out.size
        if (extensionRendererMode == EXTENSION_RENDERER_MODE_PREFER) index -= 1
        try {
            out.add(index, FfmpegVideoRenderer(allowedVideoJoiningTimeMs, eventHandler, eventListener, 50))
        } catch (e: Exception) {
            throw RuntimeException("Error instantiating Ffmpeg extension", e)
        }
    }

    override fun buildAudioSink(
        context: Context,
        enableFloatOutput: Boolean,
        enableAudioTrackPlaybackParams: Boolean,
    ): AudioSink {
        val systemSink = DefaultAudioSink.Builder(context)
            .setAudioProcessors(arrayOf<AudioProcessor>())
            // 与 NeriPlayer 一致：不走平台 PlaybackParams，避免极低倍速下的电音 / 颗粒化失真
            .setEnableAudioOutputPlaybackParameters(false)
            // 统一 16 位输出：FFmpeg 解码器给出的浮点 PCM 也能被 Sonic 正确处理变速与变调
            .setEnableFloatOutput(false)
            .build()
        // 最外层：自定义音频延迟（音画同步），支持 ±3000ms，播放中拖动即时生效
        return AudioDelayAudioSink(
            delegate = StereoDownmixAudioSink(AudioEffectsAudioSink(systemSink)),
            delayMsProvider = { PlaybackSettingsStore.settings.value.audioDelayMs },
        )
    }

    /**
     * 复刻 NextRenderersFactory 内部逻辑：把用户传入的 MediaCodecSelector 包装成
     * nextlib 的 DecoderMediaCodecSelector，使 DecoderManager 的 AUTO / HARDWARE / FFMPEG 模式切换生效。
     * 该类在 nextlib 中是 Kotlin internal，这里通过反射构造，失败时退回原始 selector。
     */
    private fun wrapSelectorWithDecoderManager(fallback: MediaCodecSelector): MediaCodecSelector {
        val manager = decoderManagerRef ?: return fallback
        return runCatching {
            val controller = manager.javaClass.methods
                .firstOrNull { it.name.startsWith("getController") && it.parameterCount == 0 }
                ?.invoke(manager)
                ?: return fallback
            val controllerClass = Class.forName(
                "io.github.anilbeesetti.nextlib.media3ext.ffdecoder.DecoderRendererController"
            )
            val selectorClass = Class.forName(
                "io.github.anilbeesetti.nextlib.media3ext.ffdecoder.DecoderMediaCodecSelector"
            )
            val ctor = selectorClass.getConstructor(controllerClass, MediaCodecSelector::class.java)
            ctor.newInstance(controller, fallback) as MediaCodecSelector
        }.getOrDefault(fallback)
    }
}
