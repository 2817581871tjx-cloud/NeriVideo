package moe.ouom.nerivideo.player

import android.content.Context
import androidx.media3.common.util.UnstableApi
import androidx.media3.decoder.DecoderInputBuffer
import androidx.media3.exoplayer.video.MediaCodecVideoRenderer
import androidx.media3.exoplayer.video.PlaybackVideoGraphWrapper
import androidx.media3.exoplayer.video.VideoFrameReleaseControl

/**
 * 自定义视频渲染器：在 Media3 的 OpenGL 视频效果管线（PlaybackVideoGraphWrapper）里
 * 打开「OpenGL 色调映射」开关。
 *
 *  - 当片源是 HDR、而硬件解码器没有按 KEY_COLOR_TRANSFER_REQUEST 输出 SDR（例如解码器不支持、
 *    Dolby Vision、或系统低于 Android 12）时，Media3 会在 GL 管线内完成 HDR→SDR 色调映射，
 *    最终仍以 SDR BT.709 输出到 SurfaceView，不会触发系统/屏幕的 HDR 全局高亮；
 *  - 如果硬件解码器已经直接输出了 SDR 帧，这里只是把输出色域固定为 SDR_BT709_LIMITED，
 *    不会再做二次色调映射；
 *  - 只有开启 HDR 色调映射（hdrToneMapping）时才会请求 OpenGL 色调映射；关闭时保持原样。
 */
@UnstableApi
class NeriVideoRenderer(
    builder: MediaCodecVideoRenderer.Builder,
    private val toneMappingRequested: () -> Boolean,
) : MediaCodecVideoRenderer(builder) {

    /**
     * v1.3.1：MediaCodec 每入队一个压缩视频样本就统计其字节数（调用时 DecoderInputBuffer 已 flip，
     * data.remaining() 即当前样本大小），供视频信息面板计算实时视频码率。
     */
    override fun onQueueInputBuffer(buffer: DecoderInputBuffer) {
        super.onQueueInputBuffer(buffer)
        val data = buffer.data ?: return
        val size = runCatching { data.remaining() }.getOrDefault(0)
        if (size > 0) {
            VideoBitrateMeter.recordVideoSample(size, buffer.timeUs)
        }
    }

    override fun createPlaybackVideoGraphWrapper(
        context: Context,
        videoFrameReleaseControl: VideoFrameReleaseControl,
    ): PlaybackVideoGraphWrapper {
        val wrapper = super.createPlaybackVideoGraphWrapper(context, videoFrameReleaseControl)
        if (toneMappingRequested()) {
            wrapper.setRequestOpenGlToneMapping(true)
            wrapper.setIsInputSdrToneMapped(false)
        }
        return wrapper
    }
}