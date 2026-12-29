package moe.ouom.nerivideo.player

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Timeline
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.LoadControl
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.analytics.PlayerId
import androidx.media3.exoplayer.drm.DrmSessionManagerProvider
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.TrackGroupArray
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.exoplayer.trackselection.ExoTrackSelection
import androidx.media3.exoplayer.upstream.Allocator
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.DecoderManager
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.DecoderMode as NextDecoderMode
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.FfmpegMediaSourceFactory
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.FfmpegSubtitleExtractorsFactory
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.withFfmpegSubtitles
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import moe.ouom.neriplayer.data.model.playback.effects.AudioOutputRoute
import moe.ouom.nerivideo.data.VideoItem
import moe.ouom.nerivideo.diagnostics.DiagnosticLog
import moe.ouom.nerivideo.effects.EffectsController
import moe.ouom.nerivideo.settings.HdrCalibration
import moe.ouom.nerivideo.settings.PlaybackSettings
import moe.ouom.nerivideo.settings.PlaybackSettingsStore

/** 视频 / 音频解码后端，语义对齐 NextPlayer 的 DecoderMode */
enum class VideoDecoderMode(val label: String) {
    AUTO("自动（优先硬件）"),
    HARDWARE("硬件解码（MediaCodec）"),
    FFMPEG("FFmpeg 软解");

    val nextMode: NextDecoderMode
        get() = when (this) {
            AUTO -> NextDecoderMode.AUTO
            HARDWARE -> NextDecoderMode.SYSTEM
            FFMPEG -> NextDecoderMode.FFMPEG
        }

    companion object {
        fun fromName(name: String?): VideoDecoderMode = entries.firstOrNull { it.name == name } ?: AUTO
    }
}

/** 当前播放会话的解码 / 渲染状态（用于播放器解码面板与性能面板展示） */
data class DecoderStats(
    val videoDecoder: String? = null,
    val audioDecoder: String? = null,
    val videoFrameRate: Float = 0f,
    val droppedFrames: Int = 0,
    val hdrKind: HdrKind? = null,
    val glPipelineActive: Boolean = false,
    val hardwareToneMappingAttempted: Boolean = false,
)

/**
 * 视频容器 + 字幕：
 *  - 默认走 Media3 解封装（DefaultMediaSourceFactory + nextlib 的 FFmpeg 字幕抽取器）；
 *    ASS / SSA 外挂与内嵌字幕交给 nextlib 的 libass（withFfmpegSubtitles）原生渲染，保留特效字幕；
 *    SRT / VTT / TTML 以及关闭「ASS 原生渲染」后的外挂字幕走 Media3 文本解析；
 *  - AVI / WMV / RMVB 等交给 nextlib 的 FFmpeg 解封装；解析失败时上层调用 retryWithFfmpegExtractor 重试。
 */
@OptIn(UnstableApi::class)
class NeriMediaSourceFactory(context: Context) : MediaSource.Factory {

    private val appContext = context.applicationContext
    private val dataSources = DefaultDataSource.Factory(appContext)

    /** libass 路径：FFmpeg 字幕抽取器 + withFfmpegSubtitles（外挂 ASS/SSA 用 AssFileExtractor + libass） */
    private val libassBase = DefaultMediaSourceFactory(appContext, FfmpegSubtitleExtractorsFactory())
        .setDataSourceFactory(dataSources)
    private val libassFactory: MediaSource.Factory = libassBase.withFfmpegSubtitles(dataSources)

    /** 纯文本路径：只用 Media3 内置解析（SRT / VTT / TTML / SSA 文本） */
    private val textFactory = DefaultMediaSourceFactory(appContext).setDataSourceFactory(dataSources)

    /** FFmpeg 容器解封装（AVI / WMV / FLV 旧格式等） */
    private val ffmpegFactory = FfmpegMediaSourceFactory(dataSources)

    @Volatile
    private var ffmpegForced = false

    @Volatile
    private var nativeAss = false

    var lastFactoryName: String = "Media3"
        private set

    fun setFfmpegExtractor(force: Boolean) {
        ffmpegForced = force
    }

    fun setNativeAssRendering(enabled: Boolean) {
        nativeAss = enabled
    }

    override fun createMediaSource(mediaItem: MediaItem): MediaSource {
        return when {
            ffmpegForced -> {
                lastFactoryName = "FFmpeg 解封装"
                ffmpegFactory.createMediaSource(mediaItem)
            }
            nativeAss -> {
                lastFactoryName = "Media3 + libass 字幕"
                libassFactory.createMediaSource(mediaItem)
            }
            else -> {
                lastFactoryName = "Media3 + 文本字幕"
                textFactory.createMediaSource(mediaItem)
            }
        }
    }

    override fun setDrmSessionManagerProvider(drmProvider: DrmSessionManagerProvider): MediaSource.Factory {
        libassBase.setDrmSessionManagerProvider(drmProvider)
        textFactory.setDrmSessionManagerProvider(drmProvider)
        return this
    }

    override fun setLoadErrorHandlingPolicy(loadErrorPolicy: LoadErrorHandlingPolicy): MediaSource.Factory {
        libassBase.setLoadErrorHandlingPolicy(loadErrorPolicy)
        textFactory.setLoadErrorHandlingPolicy(loadErrorPolicy)
        return this
    }

    override fun getSupportedTypes(): IntArray = textFactory.supportedTypes
}

@UnstableApi
class VideoPlayerEngine(context: Context, private val effects: EffectsController) {

    private val appContext = context.applicationContext
    private val settingsStore = PlaybackSettingsStore.get(appContext)
    val decoderManager = DecoderManager()
    val mediaSourceFactory = NeriMediaSourceFactory(appContext)
    val trackSelector = DefaultTrackSelector(appContext).apply {
    }
    private val renderersFactory = NeriRenderersFactory(appContext, decoderManager)

    // 固定一套 LoadControl（创建引擎时按当前设置二选一）。
    // 注意：不能在播放中把 LoadControl 在两个 DefaultLoadControl 实例之间切换——Media3 1.11 的
    // DefaultLoadControl 用 loadingStates 记录每个 playerId 的状态，没走过 onPrepared/onTracksSelected 的
    // 实例收到 shouldContinueLoading 会直接 NPE。切换低功耗缓冲设置后，下次进入播放器生效。
    private val deviceTier = DeviceProfile.detect(appContext)
    private val loadControl: LoadControl = run {
        val builder = DefaultLoadControl.Builder()
        if (settingsStore.settings.value.lowPowerBuffering) {
            // v1.3.0：按设备内存/核心数自适应均衡缓冲，不再用 15s/30s/500ms 的激进省电值：
            // 500ms 起播 + 0 回退缓冲在 4K 高码率本地片源上容易造成解码器饥饿、画面闪烁/卡顿；
            // 保留 2s 回看缓冲便于拖动进度时不重新解码，同时仍明显低于 Media3 默认 50s 预读。
            builder.setBufferDurationsMs(
                deviceTier.minBufferMs,
                deviceTier.maxBufferMs,
                deviceTier.bufferForPlaybackMs,
                deviceTier.bufferForPlaybackAfterRebufferMs,
            )
                .setPrioritizeTimeOverSizeThresholds(deviceTier.prioritizeTimeOverSize)
                .setBackBuffer(deviceTier.backBufferMs, true)
        }
        builder.build()
    }

    val player: ExoPlayer = ExoPlayer.Builder(appContext)
        .setRenderersFactory(renderersFactory)
        .setTrackSelector(trackSelector)
        .setMediaSourceFactory(mediaSourceFactory)
        .setLoadControl(loadControl)
        .setSeekParameters(SeekParameters.CLOSEST_SYNC)
        .setHandleAudioBecomingNoisy(true)
        .build()

    var currentItem: VideoItem? = null
        private set
    var useFfmpegExtractor: Boolean = false
        private set

    /** 是否已经启用过 OpenGL 视频效果管线（一旦启用无法完全关闭，只能置为空效果） */
    var glPipelineActive: Boolean = false
        private set

    private var pendingSelectSubtitleId: String? = null
    private var externalSubtitleConfigs: List<MediaItem.SubtitleConfiguration> = emptyList()

    /** 唯一的效果实例：GL 管线一旦挂上一辈子复用这一个对象，校准只改它内部的矩阵 */
    private var calibrationEffect: HdrCalibrationEffect? = null
    /** v1.1.7：GL 管线内锐化效果（与校准效果一起只挂载一次，强度可热更新） */
    private var sharpenEffect: SharpenEffect? = null
    private var sharpenStrengthActive: Float = 0.30f
    /** v1.1.7：当前参数下是否对 HDR→SDR 片源叠加亮度/饱和度补偿 */
    private var hdrSdrEnhanceActive: Boolean = false
    /** v1.1.7：退后台（ON_STOP）时停止解码器并记住位置，回前台暂停在原位置 */
    private var backgroundStoppedPosition: Long? = null
    /** 是否已经调用过 player.setVideoEffects（只用这一个稳定实例调用一次） */
    private var glEffectsAttached: Boolean = false

    private val _decoderStats = MutableStateFlow(DecoderStats())
    val decoderStats: StateFlow<DecoderStats> = _decoderStats.asStateFlow()

    /** v1.3.5：MediaExtractor 补全探测（帧率 / 音频码率），后台线程一次探测并按 Uri 缓存 */
    @Volatile
    private var probedMediaInfo: MediaInfoProbe.Result? = null
    @Volatile
    private var probeUriKey: String? = null

    private fun startMediaInfoProbe(item: VideoItem) {
        val key = item.uri.toString()
        synchronized(this) {
            if (probeUriKey == key) return
            probeUriKey = key
            probedMediaInfo = null
        }
        Thread {
            val result = runCatching { MediaInfoProbe.probe(appContext, item.uri) }.getOrNull()
            synchronized(this) {
                if (probeUriKey == key) probedMediaInfo = result
            }
        }.apply {
            name = "NeriMediaInfoProbe"
            isDaemon = true
            start()
        }
    }

    /**
     * v1.3.5：用实际送显的视频帧 PTS 动态估算帧率（最后 48 帧的最小二乘/首尾跨度），
     * 作为容器/解码器都不给 frameRate 时的最终兜底；每帧只做一次轻量环形写入，可忽略开销。
     */
    @Volatile
    private var liveVideoFrameRate: Float = 0f
    private val framePtsLock = Any()
    private val framePtsRing = LongArray(48)
    private var framePtsCount = 0
    private var framePtsNext = 0
    private var framePtsLast = Long.MIN_VALUE

    fun noteVideoFramePresentation(presentationTimeUs: Long) {
        if (presentationTimeUs <= 0L) return
        synchronized(framePtsLock) {
            if (framePtsLast != Long.MIN_VALUE) {
                val delta = presentationTimeUs - framePtsLast
                // 跳转、重播或长时间暂停会破坏连续性，重新累积
                if (delta <= 0L || delta > 2_000_000L) {
                    framePtsCount = 0
                    framePtsNext = 0
                }
            }
            framePtsLast = presentationTimeUs
            framePtsRing[framePtsNext] = presentationTimeUs
            framePtsNext = (framePtsNext + 1) % framePtsRing.size
            if (framePtsCount < framePtsRing.size) framePtsCount++
            if (framePtsCount >= 16) {
                var mn = Long.MAX_VALUE
                var mx = Long.MIN_VALUE
                for (i in 0 until framePtsCount) {
                    val v = framePtsRing[i]
                    if (v < mn) mn = v
                    if (v > mx) mx = v
                }
                val span = mx - mn
                if (span > 200_000L) {
                    val fps = (framePtsCount - 1).toFloat() * 1_000_000f / span.toFloat()
                    if (fps.isFinite() && fps in 1f..240f) liveVideoFrameRate = fps
                }
            }
        }
    }

    fun resetLiveVideoFrameRate() {
        synchronized(framePtsLock) {
            framePtsCount = 0
            framePtsNext = 0
            framePtsLast = Long.MIN_VALUE
            liveVideoFrameRate = 0f
        }
    }

    private val analyticsListener = object : AnalyticsListener {
        override fun onVideoDecoderInitialized(
            eventTime: AnalyticsListener.EventTime,
            decoderName: String,
            initializedTimestampMs: Long,
            initializationDurationMs: Long,
        ) {
            updateStats { it.copy(videoDecoder = decoderName) }
            DiagnosticLog.log(appContext, "DECODER", "视频解码器已初始化: $decoderName (耗时 ${initializationDurationMs}ms)")
        }

        override fun onAudioDecoderInitialized(
            eventTime: AnalyticsListener.EventTime,
            decoderName: String,
            initializedTimestampMs: Long,
            initializationDurationMs: Long,
        ) {
            updateStats { it.copy(audioDecoder = decoderName) }
            DiagnosticLog.log(appContext, "DECODER", "音频解码器已初始化: $decoderName (耗时 ${initializationDurationMs}ms)")
        }

        override fun onDroppedVideoFrames(eventTime: AnalyticsListener.EventTime, droppedFrames: Int, elapsedMs: Long) {
            if (droppedFrames > 0) {
                updateStats { it.copy(droppedFrames = it.droppedFrames + droppedFrames) }
                if (droppedFrames >= 5) {
                    DiagnosticLog.log(appContext, "DECODER", "丢帧 droppedFrames=$droppedFrames elapsedMs=$elapsedMs")
                }
            }
        }

        override fun onVideoInputFormatChanged(
            eventTime: AnalyticsListener.EventTime,
            format: Format,
            decoderReuseEvaluation: androidx.media3.exoplayer.DecoderReuseEvaluation?,
        ) {
            val fr = format.frameRate
            updateStats {
                it.copy(
                    hdrKind = format.hdrKind(),
                    videoFrameRate = if (fr.isFinite() && fr in 1f..240f) fr else it.videoFrameRate,
                )
            }
            DiagnosticLog.log(
                appContext,
                "VIDEO_FORMAT",
                format.toDiagnosticString(),
            )
        }

        override fun onIsPlayingChanged(eventTime: AnalyticsListener.EventTime, isPlaying: Boolean) {
            DiagnosticLog.log(appContext, "STATE", "isPlaying=$isPlaying position=${player.currentPosition}")
        }

        override fun onPlaybackStateChanged(eventTime: AnalyticsListener.EventTime, state: Int) {
            val name = when (state) {
                androidx.media3.common.Player.STATE_IDLE -> "IDLE"
                androidx.media3.common.Player.STATE_BUFFERING -> "BUFFERING"
                androidx.media3.common.Player.STATE_READY -> "READY"
                androidx.media3.common.Player.STATE_ENDED -> "ENDED"
                else -> "STATE_$state"
            }
            DiagnosticLog.log(
                appContext,
                "STATE",
                "playbackState=$name position=${runCatching { player.currentPosition }.getOrDefault(-1L)} buffered=${runCatching { player.bufferedPosition }.getOrDefault(-1L)} playWhenReady=${player.playWhenReady}",
            )
        }

        override fun onPlayerError(eventTime: AnalyticsListener.EventTime, error: androidx.media3.common.PlaybackException) {
            DiagnosticLog.logError(
                appContext,
                "PLAYBACK_ERROR",
                "code=${error.errorCodeName} errorCode=${error.errorCode} message=${error.message} position=${runCatching { player.currentPosition }.getOrDefault(-1L)} playbackState=${player.playbackState} playWhenReady=${player.playWhenReady} ffmpegExtractor=$useFfmpegExtractor glPipeline=$glPipelineActive decoderMode=${currentVideoDecoderMode()} stats=${_decoderStats.value}",
                error,
            )
        }
    }

    private fun Format.toDiagnosticString(): String = buildString {
        append("codec=").append(codecs)
        append(" mime=").append(sampleMimeType)
        append(" ").append(width).append("x").append(height)
        append(" frameRate=").append(frameRate)
        append(" bitrate=").append(bitrate)
        append(" color=").append(colorInfo?.let { "t=${it.colorTransfer} s=${it.colorSpace} r=${it.colorRange}" })
        append(" hdr=").append(hdrKind().label)
        if (language != null) append(" lang=").append(language)
    }

    private val tracksListener = object : androidx.media3.common.Player.Listener {
        override fun onTracksChanged(tracks: Tracks) {
            handlePendingSubtitleSelection(tracks)
            val selectedVideo = selectedVideoFormat(tracks)
            if (selectedVideo != null) {
                val kind = selectedVideo.hdrKind()
                updateStats { it.copy(hdrKind = kind) }
                // v1.3.0：以 Media3 解析出的真实轨道类型为准决定是否叠加 HDR→SDR 亮度/饱和度补偿。
                // 预探测把元数据缺失的片源保守归为“需要 GL”，但实际可能是 SDR；
                // 轨道解析完成后立刻纠正，避免给 SDR 画面错误套 1.38x 增益导致闪白/过曝。
                val shouldEnhance = kind.isHdr &&
                    settingsStore.settings.value.hdrToneMapping &&
                    glPipelineActive
                if (hdrSdrEnhanceActive != shouldEnhance) {
                    hdrSdrEnhanceActive = shouldEnhance
                    calibrationEffect?.setHdrSdrEnhance(shouldEnhance)
                }
            }
        }
    }

    /** DecoderManager 是否已成功接管播放器（attach 失败时解码模式切换自动降级为无声旁路，不再闪退） */
    private var decoderManagerAttached: Boolean = false

    init {
        decoderManagerAttached = runCatching {
            decoderManager.attach(player)
            true
        }.getOrDefault(false)
        if (!decoderManagerAttached) {
            // 极端兜底：把 controller 注册失败记录到日志，不影响基础播放
            android.util.Log.w("NeriVideo", "DecoderManager.attach failed; hardware codec switching disabled")
            DiagnosticLog.logError(appContext, "ENGINE", "DecoderManager.attach failed; hardware codec switching disabled")
        } else {
            DiagnosticLog.log(appContext, "ENGINE", "VideoPlayerEngine 初始化完成 · ${DiagnosticLog.deviceSummary(appContext)}")
        }
        runCatching { effects.attachPlayer(player) }
        player.addAnalyticsListener(analyticsListener)
        player.addListener(tracksListener)
    }

    private inline fun updateStats(transform: (DecoderStats) -> DecoderStats) {
        _decoderStats.value = transform(_decoderStats.value)
    }

    fun open(
        item: VideoItem,
        startPositionMs: Long = 0L,
        playWhenReady: Boolean = true,
        forceFfmpegExtractor: Boolean? = null,
        useGlPipeline: Boolean = true,
        subtitleConfigurations: List<MediaItem.SubtitleConfiguration>? = null,
        hdrSdrEnhance: Boolean? = null,
        sharpenStrength: Float? = null,
    ) {
        if (hdrSdrEnhance != null) hdrSdrEnhanceActive = hdrSdrEnhance
        if (sharpenStrength != null) sharpenStrengthActive = sharpenStrength.coerceIn(0f, 1f)
        backgroundStoppedPosition = null
        val settings = settingsStore.settings.value
        if (subtitleConfigurations != null) {
            externalSubtitleConfigs = subtitleConfigurations
            pendingSelectSubtitleId = subtitleConfigurations.firstOrNull()?.id
            if (subtitleConfigurations.isEmpty()) pendingSelectSubtitleId = null
        }
        currentItem = item
        startMediaInfoProbe(item)
        resetLiveVideoFrameRate()
        VideoBitrateMeter.reset()
        val ffmpeg = forceFfmpegExtractor ?: !isMedia3Container(item)
        useFfmpegExtractor = ffmpeg
        mediaSourceFactory.setFfmpegExtractor(ffmpeg)
        mediaSourceFactory.setNativeAssRendering(settings.nativeAssRendering)

        applyVideoPipelineForOpen(useGlPipeline, settings.calibration, hdrSdrEnhanceActive, sharpenStrengthActive)

        DiagnosticLog.log(
            appContext,
            "OPEN",
            "item=${item.fileName} uri=${item.uri} size=${item.sizeBytes} duration=${item.durationMs} resolution=${item.width}x${item.height} mime=${item.mimeType} startPos=$startPositionMs playWhenReady=$playWhenReady extractor=${if (ffmpeg) "FFmpeg" else "Media3"} glPipeline=$useGlPipeline glActive=$glPipelineActive decoderMode=${currentVideoDecoderMode()} hdrToneMapping=${settings.hdrToneMapping} forceSdrWindow=${settings.forceSdrWindow} sdrBypassGl=${settings.sdrBypassGl} nativeAss=${settings.nativeAssRendering} lowPowerBuffer=${settings.lowPowerBuffering} subtitleConfigs=${externalSubtitleConfigs.size}",
        )

        player.setMediaItem(buildMediaItem(item, externalSubtitleConfigs))
        player.prepare()
        if (startPositionMs > 0L) player.seekTo(startPositionMs)
        player.playWhenReady = playWhenReady
        updateStats { DecoderStats(hdrKind = it.hdrKind, glPipelineActive = glPipelineActive) }
    }

    /**
     * 打开/重开时应用 OpenGL 视频效果管线：
     *  - useGlPipeline=true：挂上校准效果（即使校准为中性也保留一个 RgbMatrix，用来触发并承载 HDR→SDR 色调映射）；
     *  - useGlPipeline=false：如果此前从未启用过管线，则完全不调用 setVideoEffects（零 GL 开销直通路径）；
     *    如果此前启用过，则退化为空效果保持中性。
     */
    private fun applyVideoPipelineForOpen(
        useGlPipeline: Boolean,
        calibration: HdrCalibration,
        hdrSdrEnhance: Boolean,
        sharpenStrength: Float,
    ) {
        val effect = calibrationEffect ?: HdrCalibrationEffect(calibration).also { calibrationEffect = it }
        val sharpen = sharpenEffect ?: SharpenEffect(sharpenStrength).also { sharpenEffect = it }
        if (useGlPipeline) {
            effect.update(calibration)
            effect.setHdrSdrEnhance(hdrSdrEnhance)
            sharpen.update(sharpenStrength)
            if (!glEffectsAttached) {
                // 只在从未挂过效果链时调用一次 setVideoEffects（此时 videoSink 还未创建，播放线程不会阻塞）
                runCatching { player.setVideoEffects(listOf(effect, sharpen)) }
                    .onSuccess {
                        glEffectsAttached = true
                        glPipelineActive = true
                        updateStats { it.copy(glPipelineActive = true) }
                    }
            } else {
                // 已挂过：绝不再次 setVideoEffects，校准/锐化变化只通过 effect.update 在 GL 线程按帧生效
                glPipelineActive = true
                updateStats { it.copy(glPipelineActive = true) }
            }
        } else if (glPipelineActive) {
            // 效果链挂上后无法在运行中安全摘除（会触发 Media3 输入流重注册阻塞/崩溃），
            // 这里把校准矩阵复位为中性、锐化强度归零（恒等核），避免触碰 player.setVideoEffects
            effect.setHdrSdrEnhance(false)
            effect.update(HdrCalibration())
            sharpen.update(0f)
        }
    }

    /**
     * 播放中校准 / HDR 设置变更：
     *  - 管线已激活：直接 setVideoEffects 热更新校准矩阵（无需重启解码）；
     *  - 管线未激活但新设置需要 GL（HDR 片源或校准非中性）：保留当前位置与播放状态，重启一次启用管线。
     */
    fun updateColorPipeline(
        useGlPipeline: Boolean,
        calibration: HdrCalibration,
        hdrSdrEnhance: Boolean = false,
        sharpenStrength: Float = 0f,
    ) {
        // 以当前已解析的真实视频轨 HDR 类型为准，避免预探测/调用方传参把 SDR 误当 HDR 套增益
        val actualKind = runCatching { selectedVideoFormat(player.currentTracks)?.hdrKind() }.getOrNull()
        val effectiveEnhance = if (actualKind != null) actualKind.isHdr else hdrSdrEnhance
        hdrSdrEnhanceActive = effectiveEnhance
        sharpenStrengthActive = sharpenStrength.coerceIn(0f, 1f)
        val needGl = useGlPipeline || !calibration.isNeutral
        if (glPipelineActive) {
            // 热更新只改 HdrCalibrationEffect 内部矩阵与 SharpenEffect 卷积核（GL 线程按帧读取），
            // 不调用 setVideoEffects，无需重启解码器，也不会卡住播放线程
            calibrationEffect?.setHdrSdrEnhance(if (needGl && useGlPipeline) effectiveEnhance else false)
            calibrationEffect?.update(if (needGl) calibration else HdrCalibration())
            sharpenEffect?.update(if (needGl) sharpenStrengthActive else 0f)
            return
        }
        if (!needGl) return
        val item = currentItem ?: return
        val position = player.currentPosition.coerceAtLeast(0L)
        val play = player.playWhenReady || player.playbackState == ExoPlayer.STATE_READY
        val ffmpeg = useFfmpegExtractor
        player.stop()
        open(
            item = item,
            startPositionMs = position,
            playWhenReady = play,
            forceFfmpegExtractor = ffmpeg,
            useGlPipeline = true,
            hdrSdrEnhance = effectiveEnhance,
            sharpenStrength = sharpenStrengthActive,
        )
    }

    /**
     * v1.1.7：真正退到后台（ON_STOP）时停止播放并释放硬件解码器 / Surface / GL 资源，
     * 避免后台被系统冻结时占着 MediaCodec 导致画面卡住、黑屏或进程被 LMK 杀掉。
     */
    fun stopForBackground() {
        val item = currentItem ?: return
        val pos = runCatching { player.currentPosition }.getOrDefault(0L).coerceAtLeast(0L)
        DiagnosticLog.log(appContext, "LIFECYCLE", "退到后台停止解码 item=${item.fileName} position=$pos")
        backgroundStoppedPosition = pos
        runCatching { player.playWhenReady = false }
        runCatching { player.stop() }
    }

    /**
     * 回到前台（ON_RESUME）时如果后台期间已停止，则重新准备同一片源、同一外挂字幕并定位到原时间点，
     * 保持暂停状态，由用户点播放继续（避免一回来就突然出声）。
     */
    fun resumeAfterBackgroundPaused() {
        val item = currentItem ?: return
        val pos = backgroundStoppedPosition ?: return
        backgroundStoppedPosition = null
        if (player.playbackState != ExoPlayer.STATE_IDLE) return
        DiagnosticLog.log(appContext, "LIFECYCLE", "回到前台恢复播放准备 item=${item.fileName} position=$pos")
        val settings = settingsStore.settings.value
        mediaSourceFactory.setFfmpegExtractor(useFfmpegExtractor)
        mediaSourceFactory.setNativeAssRendering(settings.nativeAssRendering)
        pendingSelectSubtitleId = externalSubtitleConfigs.firstOrNull()?.id
        VideoBitrateMeter.reset()
        player.setMediaItem(buildMediaItem(item, externalSubtitleConfigs))
        player.prepare()
        if (pos > 0L) player.seekTo(pos)
        player.playWhenReady = false
    }

    /** 解析失败时改用 FFmpeg 解封装重试，保留播放位置与播放状态 */
    fun retryWithFfmpegExtractor(): Boolean {
        val item = currentItem ?: return false
        if (useFfmpegExtractor) return false
        val position = player.currentPosition.coerceAtLeast(0L)
        val play = player.playWhenReady || player.playbackState == ExoPlayer.STATE_READY
        DiagnosticLog.log(appContext, "RETRY", "系统解封装失败，切换 FFmpeg 解封装重试: position=$position play=$play")
        open(item, position, play, forceFfmpegExtractor = true, useGlPipeline = glPipelineActive)
        return true
    }

    fun setVideoDecoderMode(mode: VideoDecoderMode) {
        if (!decoderManagerAttached) return
        runCatching { decoderManager.selectVideoDecoder(mode.nextMode) }
    }

    fun setAudioDecoderMode(mode: VideoDecoderMode) {
        if (!decoderManagerAttached) return
        runCatching { decoderManager.selectAudioDecoder(mode.nextMode) }
    }

    fun currentVideoDecoderMode(): VideoDecoderMode = when (decoderManager.activeVideoMode) {
        NextDecoderMode.FFMPEG -> VideoDecoderMode.FFMPEG
        NextDecoderMode.SYSTEM, NextDecoderMode.HARDWARE -> VideoDecoderMode.HARDWARE
        else -> VideoDecoderMode.AUTO
    }

    /** 切换解码方式后重建解码器：先记住位置，重新 prepare 再恢复 */
    fun restartWithVideoDecoder(mode: VideoDecoderMode) {
        val item = currentItem ?: return
        val position = player.currentPosition.coerceAtLeast(0L)
        val play = player.playWhenReady
        val ffmpeg = useFfmpegExtractor
        DiagnosticLog.log(appContext, "RETRY", "重建视频解码器 mode=$mode position=$position play=$play ffmpegExtractor=$ffmpeg")
        player.stop()
        setVideoDecoderMode(mode)
        open(item, position, play, forceFfmpegExtractor = ffmpeg, useGlPipeline = glPipelineActive)
    }

    fun restartWithAudioDecoder(mode: VideoDecoderMode) {
        val item = currentItem ?: return
        val position = player.currentPosition.coerceAtLeast(0L)
        val play = player.playWhenReady
        val ffmpeg = useFfmpegExtractor
        DiagnosticLog.log(appContext, "RETRY", "重建音频解码器 mode=$mode position=$position play=$play ffmpegExtractor=$ffmpeg")
        player.stop()
        setAudioDecoderMode(mode)
        open(item, position, play, forceFfmpegExtractor = ffmpeg, useGlPipeline = glPipelineActive)
    }

    /** 手动切换封装解析：系统解封装 <-> FFmpeg 解封装，保留播放位置 */
    fun switchExtractor(forceFfmpeg: Boolean) {
        val item = currentItem ?: return
        if (forceFfmpeg == useFfmpegExtractor) return
        val position = player.currentPosition.coerceAtLeast(0L)
        val play = player.playWhenReady || player.playbackState == ExoPlayer.STATE_READY
        DiagnosticLog.log(appContext, "SWITCH", "切换解封装 forceFfmpeg=$forceFfmpeg position=$position play=$play")
        player.stop()
        open(item, position, play, forceFfmpegExtractor = forceFfmpeg, useGlPipeline = glPipelineActive)
    }

    /** 失败兜底：把校准矩阵复位为中性后重开（效果链不能运行中摘除，否则会触发 Media3 阻塞/崩溃） */
    fun reopenWithoutGl() {
        calibrationEffect?.update(HdrCalibration())
        val item = currentItem ?: return
        val position = player.currentPosition.coerceAtLeast(0L)
        val play = player.playWhenReady || player.playbackState == ExoPlayer.STATE_READY
        val ffmpeg = useFfmpegExtractor
        DiagnosticLog.log(appContext, "RETRY", "关闭 GL 色彩管线并重开: position=$position play=$play ffmpegExtractor=$ffmpeg")
        player.stop()
        open(item, position, play, forceFfmpegExtractor = ffmpeg, useGlPipeline = false)
    }

    fun release() {
        DiagnosticLog.log(appContext, "ENGINE", "释放播放器 currentItem=${currentItem?.fileName}")
        runCatching { effects.detachPlayer(player) }
        if (decoderManagerAttached) runCatching { decoderManager.detach() }
        decoderManagerAttached = false
        player.removeAnalyticsListener(analyticsListener)
        player.removeListener(tracksListener)
        player.release()
    }

    // ------------------------------------------------------------ 外挂字幕

    /**
     * 设置/清除外挂字幕（重新挂 MediaItem 并保留播放位置与播放状态）。
     * 传入 null 表示清除所有外挂字幕，回到内嵌字幕。
     */
    fun setExternalSubtitle(prepared: moe.ouom.nerivideo.subtitle.PreparedSubtitle?) {
        val item = currentItem ?: return
        DiagnosticLog.log(appContext, "SUBTITLE", "设置外挂字幕: ${prepared?.label ?: "清除（回到内嵌字幕）"}")
        externalSubtitleConfigs = if (prepared == null) {
            pendingSelectSubtitleId = null
            emptyList()
        } else {
            val config = moe.ouom.nerivideo.subtitle.SubtitleRepository.toSubtitleConfiguration(prepared, selected = true)
            pendingSelectSubtitleId = config.id
            listOf(config)
        }
        reloadCurrentMediaItem(item)
    }

    fun hasExternalSubtitle(): Boolean = externalSubtitleConfigs.isNotEmpty()

    private fun reloadCurrentMediaItem(item: VideoItem) {
        VideoBitrateMeter.reset()
        val position = player.currentPosition.coerceAtLeast(0L)
        val play = player.playWhenReady || player.playbackState == ExoPlayer.STATE_READY
        val settings = settingsStore.settings.value
        mediaSourceFactory.setNativeAssRendering(settings.nativeAssRendering)
        player.setMediaItem(buildMediaItem(item, externalSubtitleConfigs), position)
        player.prepare()
        player.playWhenReady = play
    }

    private fun handlePendingSubtitleSelection(tracks: Tracks) {
        val targetId = pendingSelectSubtitleId ?: return
        for (group in tracks.groups) {
            if (group.type != C.TRACK_TYPE_TEXT) continue
            for (trackIndex in 0 until group.length) {
                val format = group.getTrackFormat(trackIndex)
                if (format.id == targetId) {
                    val builder = trackSelector.buildUponParameters()
                        .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, trackIndex))
                    trackSelector.setParameters(builder)
                    pendingSelectSubtitleId = null
                    return
                }
            }
        }
    }

    private fun selectedVideoFormat(tracks: Tracks): Format? {
        for (group in tracks.groups) {
            if (group.type != C.TRACK_TYPE_VIDEO) continue
            for (i in 0 until group.length) {
                if (group.isTrackSelected(i)) return group.getTrackFormat(i)
            }
        }
        return null
    }

    /** 当前选中的视频/音频/字幕轨道（用于视频信息面板） */
    data class SelectedFormats(
        val video: Format?,
        val audio: Format?,
        val text: Format?,
    )

    fun selectedFormats(): SelectedFormats {
        val groups = runCatching { player.currentTracks.groups.toList() }.getOrDefault(emptyList())
        fun pick(type: Int, fallbackFirst: Boolean): Format? {
            var first: Format? = null
            for (group in groups) {
                if (group.type != type) continue
                for (trackIndex in 0 until group.length) {
                    if (!group.isTrackSupported(trackIndex)) continue
                    val fmt = group.getTrackFormat(trackIndex)
                    if (first == null) first = fmt
                    if (group.isTrackSelected(trackIndex)) return fmt
                }
            }
            return if (fallbackFirst) first else null
        }
        return SelectedFormats(
            video = pick(C.TRACK_TYPE_VIDEO, fallbackFirst = true),
            audio = pick(C.TRACK_TYPE_AUDIO, fallbackFirst = true),
            text = pick(C.TRACK_TYPE_TEXT, fallbackFirst = true),
        )
    }

    /** 供诊断日志心跳/错误记录使用的当前播放快照（仅手动开启日志时调用） */
    fun diagnosticSnapshot(): String {
        val formats = selectedFormats()
        val videoGroups = runCatching { player.currentTracks.groups.count { it.type == C.TRACK_TYPE_VIDEO } }.getOrDefault(-1)
        val audioGroups = runCatching { player.currentTracks.groups.count { it.type == C.TRACK_TYPE_AUDIO } }.getOrDefault(-1)
        val textGroups = runCatching { player.currentTracks.groups.count { it.type == C.TRACK_TYPE_TEXT } }.getOrDefault(-1)
        val pos = runCatching { player.currentPosition }.getOrDefault(-1L)
        val dur = runCatching { player.duration }.getOrDefault(C.TIME_UNSET)
        val buf = runCatching { player.bufferedPosition }.getOrDefault(-1L)
        return "item=${currentItem?.fileName} pos=$pos dur=$dur buffered=$buf " +
            "state=${player.playbackState} playWhenReady=${player.playWhenReady} " +
            "decoderMode=${currentVideoDecoderMode()} decoderAttached=$decoderManagerAttached " +
            "videoDecoder=${_decoderStats.value.videoDecoder} audioDecoder=${_decoderStats.value.audioDecoder} dropped=${_decoderStats.value.droppedFrames} " +
            "extractor=${if (useFfmpegExtractor) "FFmpeg" else "Media3"} glPipeline=$glPipelineActive glAttached=$glEffectsAttached " +
            "video=${formats.video?.toDiagnosticString()} audio=${formats.audio?.toDiagnosticString()} " +
            "tracks(v/a/t)=$videoGroups/$audioGroups/$textGroups"
    }

    /**
     * 帧率解析优先级：当前选中视频 Format.frameRate → 其它视频轨道 Format.frameRate
     * → MediaExtractor 探测到的容器帧率 → 解码器输入 Format/视频帧回调给出的帧率。
     */
    private fun resolvedVideoFrameRate(video: Format?, stats: DecoderStats): Float? {
        fun valid(fr: Float?): Float? = fr?.takeIf { it.isFinite() && it in 1f..240f }
        valid(video?.frameRate)?.let { return it }
        val groups = runCatching { player.currentTracks.groups }.getOrNull()
        if (groups != null) {
            for (group in groups) {
                if (group.type != C.TRACK_TYPE_VIDEO) continue
                for (i in 0 until group.length) {
                    valid(runCatching { group.getTrackFormat(i).frameRate }.getOrNull())?.let { return it }
                }
            }
        }
        valid(probedMediaInfo?.videoFrameRate)?.let { return it }
        valid(liveVideoFrameRate)?.let { return it }
        valid(stats.videoFrameRate)?.let { return it }
        return null
    }

    fun videoInfoSnapshot(playbackSpeed: Float = 1f): VideoInfoSnapshot {
        val item = currentItem
        val formats = selectedFormats()
        val video = formats.video
        val audio = formats.audio
        val text = formats.text
        val stats = _decoderStats.value
        val durationMs = item?.durationMs?.takeIf { it > 0L }
            ?: runCatching { player.duration }.getOrDefault(C.TIME_UNSET).takeIf { it > 0L }
            ?: 0L
        val fileSize = item?.sizeBytes ?: 0L
        val fileBitrate = if (durationMs > 0L && fileSize > 0L) fileSize * 8L * 1000L / durationMs else 0L
        val probe = probedMediaInfo
        val videoBps = video?.bitrate?.takeIf { it > 0 }?.toLong() ?: 0L
        // v1.3.5：MKV/E-AC3 的 Format.bitrate 常为 -1，回退到 MediaExtractor 实测的音频轨压缩字节码率
        val audioBps = audio?.bitrate?.takeIf { it > 0 }?.toLong()
            ?: probe?.audioBitrateBps?.takeIf { it > 0L }
            ?: 0L
        val nominalInputBps = when {
            videoBps > 0L || audioBps > 0L -> videoBps + audioBps
            else -> fileBitrate
        }
        val speed = playbackSpeed.takeIf { it.isFinite() && it > 0f } ?: 1f
        val measured = VideoBitrateMeter.snapshot()
        val measuredVideoContent = measured.contentBps.takeIf { measured.valid && it > 0L }
        val inputBps = if (measuredVideoContent != null) {
            measuredVideoContent + audioBps
        } else {
            nominalInputBps
        }
        val decodeBps = if (measured.valid && measured.decodeBps > 0L) {
            measured.decodeBps + (audioBps * speed).toLong()
        } else {
            (nominalInputBps * speed).toLong()
        }
        val bitrateSource = when {
            measuredVideoContent != null -> "实测（Media3 解码器真实样本字节）"
            videoBps > 0L || audioBps > 0L -> "轨道标称（当前解码器未上报样本字节）"
            fileBitrate > 0L -> "文件大小 / 时长估算"
            else -> "—"
        }
        val width = video?.width?.takeIf { it > 0 } ?: item?.width ?: 0
        val height = video?.height?.takeIf { it > 0 } ?: item?.height ?: 0
        val container = buildString {
            if (!item?.extension.isNullOrBlank()) append(item!!.extension.uppercase())
            if (engineMediaSourceName().isNotBlank()) {
                if (isNotEmpty()) append(" · ")
                append(engineMediaSourceName())
            }
        }.ifBlank { "—" }
        val glText = when {
            stats.glPipelineActive -> "OpenGL 色调映射 / 校准"
            stats.hardwareToneMappingAttempted -> "硬件色调映射直通（SDR）"
            else -> "SDR 直通（零 GL）"
        }
        return VideoInfoSnapshot(
            videoCodec = VideoInfoFormatter.codecLabel(video?.sampleMimeType, video?.codecs),
            videoLanguage = VideoInfoFormatter.languageLabel(video?.language),
            videoResolution = if (width > 0 && height > 0) "${width}×${height}" else "—",
            videoFrameRate = resolvedVideoFrameRate(video, stats)?.let {
                String.format(java.util.Locale.US, "%.3f", it)
            } ?: "—",
            videoBitrateKbps = ((measuredVideoContent ?: videoBps) / 1000L),
            videoHdr = video?.hdrKind()?.label ?: stats.hdrKind?.label ?: "—",
            videoDecoder = stats.videoDecoder ?: "—",
            audioCodec = VideoInfoFormatter.codecLabel(audio?.sampleMimeType, audio?.codecs, fallback = "无音轨"),
            audioLanguage = VideoInfoFormatter.languageLabel(audio?.language),
            audioChannels = audio?.let { VideoInfoFormatter.channelsLabel(it.channelCount) } ?: "—",
            audioSampleRate = audio?.sampleRate?.takeIf { it > 0 }?.let { "$it Hz" } ?: "—",
            audioBitrateKbps = audioBps / 1000L,
            audioDecoder = stats.audioDecoder ?: "—",
            textCodec = VideoInfoFormatter.textLabel(text),
            textLanguage = if (text == null) "—" else VideoInfoFormatter.languageLabel(text.language),
            container = container,
            fileName = item?.fileName ?: "",
            fileSize = item?.sizeLabel?.takeIf { it.isNotBlank() } ?: "—",
            duration = if (durationMs > 0L) moe.ouom.nerivideo.data.formatDuration(durationMs) else "—",
            inputBitrateBps = inputBps,
            decodeBitrateBps = decodeBps,
            droppedFrames = stats.droppedFrames,
            glPipelineText = glText,
            bitrateSource = bitrateSource,
        )
    }

    private fun engineMediaSourceName(): String = mediaSourceFactory.lastFactoryName

    fun currentVideoHdrKind(): HdrKind? {
        return runCatching { selectedVideoFormat(player.currentTracks)?.hdrKind() }.getOrNull()
            ?: _decoderStats.value.hdrKind
    }

    // ------------------------------------------------------------ 音轨 / 字幕轨

    data class TrackOption(
        val groupIndex: Int,
        val trackIndex: Int,
        val label: String,
        val selected: Boolean,
        val isExternal: Boolean = false,
    )

    fun tracks(type: Int): List<TrackOption> {
        val groups = player.currentTracks.groups
        val out = ArrayList<TrackOption>()
        groups.forEachIndexed { groupIndex, group ->
            if (group.type != type) return@forEachIndexed
            for (trackIndex in 0 until group.length) {
                if (!group.isTrackSupported(trackIndex)) continue
                val format = group.getTrackFormat(trackIndex)
                val external = format.id?.startsWith("external:") == true
                out += TrackOption(
                    groupIndex = groupIndex,
                    trackIndex = trackIndex,
                    label = format.trackLabel(type, out.size + 1),
                    selected = group.isTrackSelected(trackIndex),
                    isExternal = external,
                )
            }
        }
        return out
    }

    fun selectTrack(option: TrackOption?) {
        val builder = trackSelector.buildUponParameters()
        if (option == null) {
            builder.clearOverridesOfType(C.TRACK_TYPE_TEXT)
        } else {
            val group = player.currentTracks.groups.getOrNull(option.groupIndex) ?: return
            builder.setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, option.trackIndex))
        }
        trackSelector.setParameters(builder)
    }

    fun selectAudioTrack(option: TrackOption?) {
        val builder = trackSelector.buildUponParameters()
        if (option == null) {
            builder.clearOverridesOfType(C.TRACK_TYPE_AUDIO)
        } else {
            val group = player.currentTracks.groups.getOrNull(option.groupIndex) ?: return
            builder.setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, option.trackIndex))
        }
        trackSelector.setParameters(builder)
    }

    private fun buildMediaItem(
        item: VideoItem,
        subtitles: List<MediaItem.SubtitleConfiguration>,
    ): MediaItem = MediaItem.Builder()
        .setUri(item.uri)
        .setMediaId(item.uri.toString())
        .setMediaMetadata(MediaMetadata.Builder().setTitle(item.title).build())
        .apply {
            if (subtitles.isNotEmpty()) setSubtitleConfigurations(subtitles)
        }
        .build()

    companion object {
        private val MEDIA3_CONTAINER_EXTENSIONS = setOf(
            "mp4", "m4v", "mov", "mkv", "webm", "ts", "m2ts", "mts", "flv",
            "mpg", "mpeg", "vob", "3gp", "3g2", "ogv", "ogg", "f4v", "mka", "mks"
        )
        private val MEDIA3_CONTAINER_MIME = setOf(
            "video/mp4", "video/x-matroska", "video/webm", "video/mpeg", "video/mp2p",
            "video/mp2t", "video/x-flv", "video/3gpp", "video/ogg", "video/quicktime"
        )

        fun isMedia3Container(item: VideoItem): Boolean {
            val ext = item.extension
            if (ext.isNotEmpty()) return ext in MEDIA3_CONTAINER_EXTENSIONS
            val mime = item.mimeType?.lowercase()
            return mime != null && mime in MEDIA3_CONTAINER_MIME
        }
    }
}

private fun Format.trackLabel(type: Int, ordinal: Int): String {
    val language = language?.takeIf { it != "und" }?.let { " · $it" } ?: ""
    return when (type) {
        C.TRACK_TYPE_AUDIO -> {
            val channels = if (channelCount > 0) {
                when (channelCount) {
                    1 -> " 单声道"
                    2 -> " 立体声"
                    else -> " ${channelCount}声道"
                }
            } else ""
            val codec = sampleMimeType?.substringAfter('/')?.uppercase() ?: "音轨"
            "$codec$channels$language"
        }
        C.TRACK_TYPE_TEXT -> {
            val external = id?.startsWith("external:") == true
            val base = label ?: language.removePrefix(" · ").ifBlank { null } ?: "字幕 ${ordinal}"
            val name = if (external) "外挂 · $base" else base
            if (label != null && language.isNotEmpty()) "$name$language" else name
        }
        else -> label ?: "轨道 $ordinal"
    }
}