package moe.ouom.nerivideo.ui.player

import android.app.Activity
import android.content.Context
import android.content.pm.ActivityInfo
import android.graphics.Color as AndroidColor
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.view.Surface
import android.view.SurfaceView
import android.view.View
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BrightnessHigh
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.C
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.text.Cue
import androidx.media3.exoplayer.video.VideoFrameMetadataListener
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.setSubtitleViewportSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import moe.ouom.neriplayer.data.model.playback.effects.profileFor
import moe.ouom.nerivideo.R
import moe.ouom.nerivideo.data.PlaybackHistoryStore
import moe.ouom.nerivideo.data.SavedSubtitle
import moe.ouom.nerivideo.data.VideoItem
import moe.ouom.nerivideo.data.formatDuration
import moe.ouom.nerivideo.diagnostics.DiagnosticLog
import moe.ouom.nerivideo.effects.EffectsController
import moe.ouom.nerivideo.player.BitrateSample
import moe.ouom.nerivideo.player.HdrKind
import moe.ouom.nerivideo.player.HdrProbe
import moe.ouom.nerivideo.player.PowerMonitor
import moe.ouom.nerivideo.player.PowerSample
import moe.ouom.nerivideo.player.VideoDecoderMode
import moe.ouom.nerivideo.player.VideoPlayerEngine
import moe.ouom.nerivideo.ui.components.formatMultiplier
import moe.ouom.nerivideo.ui.effects.EffectsInlineOverlay
import moe.ouom.nerivideo.ui.effects.SpeedQuickSheet
import moe.ouom.nerivideo.settings.HdrCalibration
import moe.ouom.nerivideo.settings.PlaybackSettingsStore
import moe.ouom.nerivideo.subtitle.PgsSupSubtitle
import moe.ouom.nerivideo.subtitle.SubtitleRepository
import moe.ouom.nerivideo.ui.effects.presetNameRes
import moe.ouom.nerivideo.ui.settings.AudioSyncPanel
import moe.ouom.nerivideo.ui.settings.HdrCalibrationPanel
import moe.ouom.nerivideo.ui.settings.formatAudioDelay
import moe.ouom.nerivideo.ui.settings.SubtitleStylePanel
import moe.ouom.nerivideo.ui.subtitle.PgsSubtitleCanvas
import moe.ouom.nerivideo.ui.subtitle.SubtitleOverlay
import java.io.File
import kotlin.math.roundToInt

private enum class VerticalGestureKind { VOLUME, BRIGHTNESS }

private data class VerticalGestureHint(
    val kind: VerticalGestureKind,
    val progress: Float,
    val text: String,
)

private enum class PlayerPanel { SUBTITLE, AUDIO, DECODER, SCALE, PLAYLIST, MORE }

private enum class VideoScaleMode(val label: String, val resizeMode: Int, val aspectRatio: Float) {
    FIT("适应屏幕", AspectRatioFrameLayout.RESIZE_MODE_FIT, 0f),
    FILL("拉伸铺满", AspectRatioFrameLayout.RESIZE_MODE_FILL, 0f),
    ZOOM("裁剪铺满", AspectRatioFrameLayout.RESIZE_MODE_ZOOM, 0f),
    R16_9("16:9", AspectRatioFrameLayout.RESIZE_MODE_FIXED_WIDTH, 16f / 9f),
    R4_3("4:3", AspectRatioFrameLayout.RESIZE_MODE_FIXED_WIDTH, 4f / 3f),
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    item: VideoItem,
    playlist: List<VideoItem>,
    controller: EffectsController,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenPlaybackSettings: () -> Unit,
    onOpenVideo: (VideoItem, List<VideoItem>) -> Unit,
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val lifecycleOwner = LocalLifecycleOwner.current
    val view = LocalView.current

    val engine = remember { VideoPlayerEngine(context, controller) }
    val player = engine.player
    val settings by controller.settings.collectAsStateWithLifecycle()
    val route by controller.route.collectAsStateWithLifecycle()
    val soundState by controller.sound.collectAsStateWithLifecycle()
    val effectProfile = remember(settings, route) { settings.profileFor(route) }

    var isPlaying by remember { mutableStateOf(false) }
    var playbackState by remember { mutableIntStateOf(Player.STATE_IDLE) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var bufferedMs by remember { mutableLongStateOf(0L) }
    var videoWidth by remember { mutableIntStateOf(0) }
    var videoHeight by remember { mutableIntStateOf(0) }
    var tracksVersion by remember { mutableIntStateOf(0) }

    var controlsVisible by remember { mutableStateOf(true) }
    var locked by remember { mutableStateOf(false) }
    var lockButtonVisible by remember { mutableStateOf(false) }
    var interactionTick by remember { mutableIntStateOf(0) }
    var scrubMs by remember { mutableStateOf<Long?>(null) }
    var seekPreviewMs by remember { mutableStateOf<Long?>(null) }
    var dragBaseMs by remember { mutableLongStateOf(0L) }
    var gestureSeeking by remember { mutableStateOf(false) }
    var wasPlayingBeforeGestureSeek by remember { mutableStateOf(false) }
    var lastGestureSeekAt by remember { mutableLongStateOf(0L) }
    var lastGestureSeekTarget by remember { mutableLongStateOf(-1L) }
    var toastText by remember { mutableStateOf<String?>(null) }
    var fatalError by remember { mutableStateOf<String?>(null) }
    var retryStage by remember { mutableIntStateOf(0) } // 0 未重试 1 已切 FFmpeg 解封装 2 已切 FFmpeg 软解
    var retrySeekOffsetTried by remember { mutableStateOf(false) }
    var retryFromStartTried by remember { mutableStateOf(false) }
    var scaleMode by remember { mutableStateOf(VideoScaleMode.FIT) }
    var panel by remember { mutableStateOf<PlayerPanel?>(null) }
    var showSpeedSheet by remember { mutableStateOf(false) }
    var showEffectsSheet by remember { mutableStateOf(false) }
    var longPressBoostActive by remember { mutableStateOf(false) }
    var longPressSuppressTapUntil by remember { mutableLongStateOf(0L) }
    val playSpeed = soundState.speed
    val hapticFeedback = LocalHapticFeedback.current

    // ---- v1.1.0：播放设置 / 字幕 / HDR / 性能
    val playbackStore = remember { PlaybackSettingsStore.get(context) }
    val playbackSettings by playbackStore.settings.collectAsStateWithLifecycle()
    val decoderStats by engine.decoderStats.collectAsStateWithLifecycle()
    var cues by remember { mutableStateOf<List<Cue>>(emptyList()) }
    // 外挂 PGS 图形字幕（.sup）：独立于 Media3 文本轨道，按播放位置懒解码成原生帧，由 Compose 直接绘制
    var pgsDocument by remember { mutableStateOf<PgsSupSubtitle?>(null) }
    var pgsDisplayName by remember { mutableStateOf<String?>(null) }
    var pgsFrame by remember { mutableStateOf<PgsSupSubtitle.PgsFrame?>(null) }
    var pgsActiveIndex by remember { mutableIntStateOf(-1) }
    var pendingSubtitleUri by remember { mutableStateOf<android.net.Uri?>(null) }
    var subtitleBusy by remember { mutableStateOf(false) }
    var showSubtitleStyleSheet by remember { mutableStateOf(false) }
    var showHdrSheet by remember { mutableStateOf(false) }
    var showSyncSheet by remember { mutableStateOf(false) }
    var showVideoInfo by remember { mutableStateOf(false) }
    var infoTick by remember { mutableIntStateOf(0) }
    val bitrateSamples = remember { mutableStateListOf<BitrateSample>() }
    var powerSample by remember { mutableStateOf<PowerSample?>(null) }
    var inForeground by remember {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    var verticalHint by remember { mutableStateOf<VerticalGestureHint?>(null) }
    var verticalGestureActive by remember { mutableStateOf(false) }
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager }
    var glFallbackTried by remember { mutableStateOf(false) }
    var playerViewRef by remember { mutableStateOf<PlayerView?>(null) }
    var playerSize by remember { mutableStateOf(IntSize.Zero) }
    // v1.2.1：直接测量 PlayerView 里视频 Surface 的布局位置/尺寸，字幕层严格贴合真实视频画面，
    // 不再依赖 VideoSize / pixelWidthHeightRatio / scaleMode 推算（那条路在宽银幕 MKV 上算错过）。
    val videoRectState = remember { mutableStateOf(Rect.Zero) }
    val videoRectTracker = remember { VideoRectTracker(videoRectState) }
    val lastFrameRate = remember { floatArrayOf(0f) }
    val hdrLabel = remember(tracksVersion) { engine.currentVideoHdrKind()?.label }

    val subtitlePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) pendingSubtitleUri = uri
    }
    LaunchedEffect(pendingSubtitleUri) {
        val uri = pendingSubtitleUri ?: return@LaunchedEffect
        subtitleBusy = true
        try {
            val textMode = !playbackStore.settings.value.nativeAssRendering
            val videoUri = engine.currentItem?.uri ?: item.uri
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val displayName = PlaybackHistoryStore.resolveDisplayName(context, uri)
                    // 先复制一份到应用私有目录，下次打开同一视频自动重新加载
                    val savedFile = PlaybackHistoryStore.importSubtitleFile(context, videoUri, uri, displayName)
                    val prepared = SubtitleRepository.prepare(
                        context = context,
                        sourceUri = Uri.fromFile(savedFile),
                        displayNameHint = displayName,
                        textMode = textMode,
                    )
                    val pgsDoc = if (prepared.isPgs) PgsSupSubtitle.parse(savedFile) else null
                    Triple(prepared, SavedSubtitle(filePath = savedFile.absolutePath, displayName = displayName), pgsDoc)
                }
            }
            result.onSuccess { (prepared, saved, pgsDoc) ->
                if (prepared.isPgs) {
                    if (pgsDoc == null) {
                        val msg = "字幕加载失败：PGS 字幕解析为空"
                        toastText = msg
                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                    } else {
                        runCatching {
                            // 切换到 PGS 时移除之前挂载的文本外挂字幕（如有）
                            if (engine.hasExternalSubtitle()) engine.setExternalSubtitle(null)
                            pgsDocument = pgsDoc
                            pgsDisplayName = prepared.label
                            pgsFrame = null
                            pgsActiveIndex = -1
                        }.onSuccess {
                            PlaybackHistoryStore.saveSubtitle(context, videoUri, saved)
                            panel = null
                            val msg = "已加载 PGS 特效字幕：${prepared.label}（已记住，下次自动加载）"
                            toastText = msg
                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                        }.onFailure { error ->
                            val msg = "字幕加载失败：${error.message ?: "无法应用该字幕"}"
                            toastText = msg
                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                        }
                    }
                } else {
                    runCatching {
                        engine.setExternalSubtitle(prepared)
                        pgsDocument = null
                        pgsDisplayName = null
                        pgsFrame = null
                        pgsActiveIndex = -1
                    }
                        .onSuccess {
                            PlaybackHistoryStore.saveSubtitle(context, videoUri, saved)
                            panel = null
                            val msg = "已加载字幕：${prepared.label}（已记住，下次自动加载）"
                            toastText = msg
                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                        }
                        .onFailure { error ->
                            val msg = "字幕加载失败：${error.message ?: "无法应用该字幕"}"
                            toastText = msg
                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                        }
                }
            }.onFailure { error ->
                val msg = "字幕加载失败：${error.message ?: "无法读取该文件"}"
                toastText = msg
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            }
        } finally {
            // 注意：不能在这里之前把 pendingSubtitleUri 置空——LaunchedEffect 以它为 key，
            // 提前置空会立刻取消协程，导致 IO 任务永远不返回、subtitleBusy 卡在 true。
            subtitleBusy = false
            if (pendingSubtitleUri == uri) pendingSubtitleUri = null
        }
    }

    fun touch() {
        interactionTick++
        controlsVisible = true
    }

    fun showToast(text: String) {
        toastText = text
        Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
    }

    val lastSavedPosition = remember { longArrayOf(-1L) }

    fun saveCurrentProgress() {
        val current = engine.currentItem ?: return
        val pos = runCatching { player.currentPosition }.getOrDefault(0L).coerceAtLeast(0L)
        val rawDur = runCatching { player.duration }.getOrDefault(C.TIME_UNSET)
        val dur = if (rawDur == C.TIME_UNSET || rawDur < 0L) current.durationMs else rawDur
        // 写 SharedPreferences 交给后台线程，避免在生命周期回调里卡主线程
        PlaybackHistoryStore.savePositionAsync(context.applicationContext, current.uri, pos, dur)
    }

    fun releaseSurfaceFrameRate() {
        lastFrameRate[0] = 0f
        if (Build.VERSION.SDK_INT >= 30) {
            runCatching {
                val surface = (playerViewRef?.videoSurfaceView as? SurfaceView)?.holder?.surface
                if (surface != null && surface.isValid) surface.clearFrameRate()
            }
        }
    }

    // ------------------------------------------------------------ 初始化 / 切换视频 / 释放
    LaunchedEffect(item.uri) {
        fatalError = null
        retryStage = 0
        retrySeekOffsetTried = false
        retryFromStartTried = false
        glFallbackTried = false
        lastFrameRate[0] = 0f
        val s = playbackStore.settings.value
        val sameItem = engine.currentItem?.uri == item.uri
        // 换视频时清掉上一个视频的 PGS 图形字幕
        pgsDocument = null
        pgsDisplayName = null
        pgsFrame = null
        pgsActiveIndex = -1
        if (!sameItem) {
            // 切换到另一个视频前，先把上一个视频的观看位置存下来
            if (engine.currentItem != null) saveCurrentProgress()
            lastSavedPosition[0] = -1L
        }
        if (!sameItem || player.playbackState == Player.STATE_IDLE || player.playbackState == Player.STATE_ENDED) {
            val reopened = engine.currentItem?.uri == item.uri
            var startPos = 0L
            var subtitleConfigs: List<MediaItem.SubtitleConfiguration>? = if (sameItem) null else emptyList()
            var autoSubtitleLabel: String? = null
            var autoPgsDoc: PgsSupSubtitle? = null
            val savedSubtitle = if (sameItem) null else PlaybackHistoryStore.getSubtitle(context, item.uri)
            // SDR 预探测 + 恢复上次观看位置 + 记忆的外挂字幕预处理，都在 IO 线程做
            val ioPrep = withContext(Dispatchers.IO) {
                val definitelySdr = if (s.sdrBypassGl) {
                    HdrProbe.isDefinitelySdr(context, item.uri)
                } else {
                    false
                }
                val progress = if (reopened) null else PlaybackHistoryStore.getProgress(context, item.uri)
                val preparedSubtitle = savedSubtitle?.let { saved ->
                    runCatching {
                        SubtitleRepository.prepare(
                            context = context,
                            sourceUri = Uri.fromFile(File(saved.filePath)),
                            displayNameHint = saved.displayName,
                            textMode = !s.nativeAssRendering,
                        )
                    }.getOrNull()
                }
                val pgsDoc = if (preparedSubtitle?.isPgs == true) {
                    runCatching { PgsSupSubtitle.parse(File(preparedSubtitle.fileUri.path!!)) }.getOrNull()
                } else {
                    null
                }
                Triple(definitelySdr, progress, preparedSubtitle to pgsDoc)
            }
            val (definitelySdr, progress, subtitleAndPgs) = ioPrep
            val preparedSubtitle = subtitleAndPgs.first
            val preparedPgs = subtitleAndPgs.second
            if (savedSubtitle != null) {
                if (preparedSubtitle != null && (!preparedSubtitle.isPgs || preparedPgs != null)) {
                    if (preparedSubtitle.isPgs) {
                        autoPgsDoc = preparedPgs
                    } else {
                        subtitleConfigs = listOf(SubtitleRepository.toSubtitleConfiguration(preparedSubtitle, selected = true))
                    }
                    autoSubtitleLabel = preparedSubtitle.label
                } else {
                    PlaybackHistoryStore.clearSubtitle(context, item.uri)
                }
            } else if (!sameItem) {
                subtitleConfigs = emptyList()
            }
            if (progress != null) {
                startPos = progress.positionMs
            }
            val needGl = s.hdrToneMapping && !(s.sdrBypassGl && definitelySdr && s.calibration.isNeutral)
            DiagnosticLog.log(
                context,
                "UI_OPEN",
                "sameItem=$sameItem reopened=$reopened startPos=$startPos needGl=$needGl definitelySdr=$definitelySdr savedSubtitle=${savedSubtitle?.displayName} autoSubtitle=$autoSubtitleLabel playlist=${playlist.size} caliberation=${s.calibration} hdrToneMapping=${s.hdrToneMapping}",
            )
            engine.open(
                item = item,
                startPositionMs = startPos,
                useGlPipeline = needGl,
                subtitleConfigurations = subtitleConfigs,
                // 初始不叠加 HDR→SDR 增益，等 onTracksChanged 按真实视频轨 HDR/SDR 动态开启，避免未知 MKV 闪白
                hdrSdrEnhance = false,
                sharpenStrength = if (needGl) s.sharpenStrength else 0f,
            )
            if (autoPgsDoc != null) {
                pgsDocument = autoPgsDoc
                pgsDisplayName = autoSubtitleLabel
                pgsFrame = null
                pgsActiveIndex = -1
            }
            val notes = buildList {
                if (startPos > 0L) add("已定位到上次观看 ${formatDuration(startPos)}")
                if (autoSubtitleLabel != null) add("已自动加载字幕：$autoSubtitleLabel")
            }
            if (notes.isNotEmpty()) showToast(notes.joinToString(" · "))
        }
    }
    DisposableEffect(engine) {
        onDispose {
            saveCurrentProgress()
            engine.release()
        }
    }

    // 设置变化 → 实时更新 HDR 管线 / 校准矩阵（滑块拖动做 90ms 防抖）
    LaunchedEffect(playbackSettings.calibration, playbackSettings.hdrToneMapping, playbackSettings.sharpenStrength) {
        val s = playbackSettings
        delay(90)
        val current = engine.currentItem ?: return@LaunchedEffect
        if (!s.hdrToneMapping) {
            // 关闭色调映射后：仅当校准非中性且当前已在 GL 管线中才保留；否则退出 GL 直通
            val needGl = !s.calibration.isNeutral && engine.glPipelineActive
            engine.updateColorPipeline(
                useGlPipeline = needGl,
                calibration = s.calibration,
                hdrSdrEnhance = false,
                sharpenStrength = if (needGl) s.sharpenStrength else 0f,
            )
            return@LaunchedEffect
        }
        val definitelySdr = if (s.sdrBypassGl) {
            withContext(Dispatchers.IO) { HdrProbe.isDefinitelySdr(context, current.uri) }
        } else {
            false
        }
        val needGl = !(s.sdrBypassGl && definitelySdr && s.calibration.isNeutral)
        engine.updateColorPipeline(
            useGlPipeline = needGl,
            calibration = s.calibration,
            hdrSdrEnhance = needGl && !definitelySdr,
            sharpenStrength = if (needGl) s.sharpenStrength else 0f,
        )
    }

    // ------------------------------------------------------------ 播放器监听：错误自动降级 / 播完自动下一集 / 轨道刷新
    DisposableEffect(engine, item.uri) {
        fun applyVideoSize(videoSize: VideoSize) {
            if (videoSize.width <= 0 || videoSize.height <= 0) return
            val ratio = videoSize.pixelWidthHeightRatio
                .takeIf { it.isFinite() && it > 0f } ?: 1f
            videoWidth = (videoSize.width * ratio).roundToInt().coerceAtLeast(1)
            videoHeight = videoSize.height.coerceAtLeast(1)
        }
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
                if (!playing) saveCurrentProgress()
            }

            override fun onPlaybackStateChanged(state: Int) {
                playbackState = state
                // 兜底同步一次视频显示宽高（有些解码器/软解路径 onVideoSizeChanged 时机早于监听注册或回调不完整）
                runCatching { applyVideoSize(player.videoSize) }
                if (state == Player.STATE_ENDED) {
                    engine.currentItem?.let { PlaybackHistoryStore.clearProgress(context, it.uri) }
                    lastSavedPosition[0] = -1L
                    val list = playlist
                    val index = list.indexOfFirst { it.uri == item.uri }
                    val next = list.getOrNull(index + 1)
                    if (index >= 0 && next != null) {
                        onOpenVideo(next, list)
                    } else {
                        controlsVisible = true
                        interactionTick++
                    }
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                DiagnosticLog.logError(
                    context,
                    "UI_ERROR",
                    "onPlayerError code=${error.errorCodeName}(${error.errorCode}) message=${error.message} cause=${error.cause?.message} retryStage=$retryStage glFallbackTried=$glFallbackTried fatal=$fatalError position=${runCatching { player.currentPosition }.getOrDefault(-1L)} snapshot=${engine.diagnosticSnapshot()}",
                    error,
                )
                // OpenGL 色调映射管线异常（个别机型 GL 驱动问题）→ 关闭 GL 管线直通兜底一次
                val detail = (error.message ?: "") + " " + (error.cause?.message ?: "")
                val glError = engine.glPipelineActive && !glFallbackTried && (
                    error.errorCodeName.contains("VIDEO_FRAME") ||
                        detail.contains("VideoFrameProcessing", true) ||
                        detail.contains("SingleInputVideoGraph", true) ||
                        detail.contains("GlEffect", true) ||
                        detail.contains("VideoGraph", true) ||
                        detail.contains("GlShaderProgram", true) ||
                        detail.contains("OpenGL", true)
                    )
                if (glError) {
                    DiagnosticLog.log(context, "RETRY", "判定为 GL 色彩管线异常，关闭 GL 重开")
                    glFallbackTried = true
                    playbackStore.update { it.copy(hdrToneMapping = false, calibration = HdrCalibration()) }
                    engine.reopenWithoutGl()
                    showToast("OpenGL 色彩管线不可用，已回退硬解直通输出")
                    return
                }
                // MKV 续播定位失败（Media3 MatroskaExtractor: No valid varint length mask found）：
                // 清掉失效的续播进度，改用系统(Media3)解封装从头以当前位置重开，避免直接判死
                val failedPosition = runCatching { player.currentPosition }.getOrDefault(0L)
                val isSeekResumeFailure = !engine.useFfmpegExtractor && failedPosition > 0L && (
                    error.errorCodeName.contains("IO_", ignoreCase = true) ||
                        detail.contains("No valid varint length mask", ignoreCase = true) ||
                        detail.contains("varint", ignoreCase = true)
                    )
                if (isSeekResumeFailure && failedPosition > 15_000L && !retrySeekOffsetTried) {
                    retrySeekOffsetTried = true
                    val adjustedPosition = (failedPosition - 10_000L).coerceAtLeast(0L)
                    DiagnosticLog.log(
                        context,
                        "RETRY",
                        "续播位置 $failedPosition 定位失败（${error.errorCodeName}: ${detail.trim()}），回退 10 秒到 $adjustedPosition 重试",
                    )
                    engine.open(
                        item = item,
                        startPositionMs = adjustedPosition,
                        playWhenReady = true,
                        forceFfmpegExtractor = false,
                        useGlPipeline = engine.glPipelineActive,
                    )
                    showToast("续播定位失败，已回退 10 秒重试")
                    return
                }
                if (isSeekResumeFailure && !retryFromStartTried) {
                    retryFromStartTried = true
                    retryStage = 0
                    DiagnosticLog.log(
                        context,
                        "RETRY",
                        "续播位置 $failedPosition 定位失败（${error.errorCodeName}: ${detail.trim()}），清空续播进度并改用系统解封装从头播放",
                    )
                    runCatching { PlaybackHistoryStore.clearProgress(context, item.uri) }
                    engine.open(
                        item = item,
                        startPositionMs = 0L,
                        playWhenReady = true,
                        forceFfmpegExtractor = false,
                        useGlPipeline = engine.glPipelineActive,
                    )
                    showToast("上次进度定位失败，已从头开始播放")
                    return
                }
                // FFmpeg 解封装不支持 HDR/Dolby Vision 元数据：切回系统解封装 + FFmpeg 软解，避免反复撞同一错误
                val ffmpegExtractorRejectsHdr = engine.useFfmpegExtractor &&
                    (detail.contains("HDR metadata is not supported", ignoreCase = true) ||
                        error.message.orEmpty().contains("HDR metadata", ignoreCase = true))
                if (ffmpegExtractorRejectsHdr) {
                    DiagnosticLog.log(context, "RETRY", "FFmpeg 解封装不支持当前 HDR 片源，切换回系统解封装 + FFmpeg 软解")
                    if (retryStage < 2) {
                        retryStage = 2
                        engine.setVideoDecoderMode(VideoDecoderMode.FFMPEG)
                        engine.setAudioDecoderMode(VideoDecoderMode.FFMPEG)
                        engine.switchExtractor(false)
                        showToast("FFmpeg 解封装不支持 HDR，已切回系统解封装 + FFmpeg 软解")
                        return
                    }
                }
                // 与 NextPlayer 的自动兜底一致：系统解封装失败 -> FFmpeg 解封装 -> FFmpeg 软解 -> 报错
                // HDR/Dolby Vision 片源跳过 FFmpeg 解封装（nextlib 明确拒绝 HDR 元数据），直接进入 FFmpeg 软解尝试
                val currentIsHdr = runCatching { engine.currentVideoHdrKind()?.isHdr == true }.getOrDefault(false)
                if (retryStage < 1 && !engine.useFfmpegExtractor && !currentIsHdr && engine.retryWithFfmpegExtractor()) {
                    retryStage = 1
                    showToast(context.getString(R.string.player_decoder_retry_ffmpeg))
                    return
                }
                if (retryStage < 2) {
                    DiagnosticLog.log(context, "RETRY", "自动降级到 FFmpeg 软解 currentIsHdr=$currentIsHdr extractor=${if (engine.useFfmpegExtractor) "FFmpeg" else "Media3"}")
                    retryStage = 2
                    engine.setVideoDecoderMode(VideoDecoderMode.FFMPEG)
                    engine.setAudioDecoderMode(VideoDecoderMode.FFMPEG)
                    if (engine.useFfmpegExtractor && currentIsHdr) {
                        engine.switchExtractor(false)
                    } else {
                        engine.restartWithVideoDecoder(VideoDecoderMode.FFMPEG)
                    }
                    showToast(context.getString(R.string.player_decoder_retry_decoder))
                    return
                }
                fatalError = "${error.errorCodeName}: ${error.message ?: error.cause?.message ?: ""}"
                DiagnosticLog.logError(context, "FATAL", "自动降级全部失败，停止重试: ${fatalError}")
                controlsVisible = true
            }

            override fun onTracksChanged(tracks: Tracks) {
                tracksVersion++
                runCatching { applyVideoSize(player.videoSize) }
                DiagnosticLog.log(context, "TRACKS", engine.diagnosticSnapshot())
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                // 关键：宽银幕 MKV 常见「编码尺寸 16:9 + SAR/PAR 变形」或 DisplayWidth 裁剪，
                // VideoSize.width/height 只是像素尺寸，必须乘 pixelWidthHeightRatio 才能得到实际显示宽高；
                // 直接用裸宽高会把 2.2:1 / 2.35:1 片源当成 16:9，字幕层就会落到黑边里并被放大。
                applyVideoSize(videoSize)
                DiagnosticLog.log(context, "VIDEO_SIZE", "video=${videoSize.width}x${videoSize.height} pixelRatio=${videoSize.pixelWidthHeightRatio} display=${videoWidth}x${videoHeight}")
            }

            override fun onCues(cueList: MutableList<Cue>) {
                cues = cueList.toList()
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }

    // ------------------------------------------------------------ 进度轮询
    LaunchedEffect(engine) {
        while (true) {
            positionMs = player.currentPosition.coerceAtLeast(0L)
            val d = player.duration
            durationMs = if (d == C.TIME_UNSET || d < 0) 0L else d
            bufferedMs = player.bufferedPosition.coerceAtLeast(0L)
            // 每前进约 4 秒落一次观看进度
            if (player.isPlaying && player.playbackState == Player.STATE_READY) {
                val pos = player.currentPosition
                if (pos >= 0 && (lastSavedPosition[0] < 0 || kotlin.math.abs(pos - lastSavedPosition[0]) >= 4_000L)) {
                    lastSavedPosition[0] = pos
                    saveCurrentProgress()
                }
            }
            delay(200)
        }
    }

    // 诊断日志心跳：手动开启时每 10 秒记录一次播放快照，用于定位「突然无法播放」/卡死
    LaunchedEffect(engine, item.uri) {
        while (true) {
            delay(10_000)
            if (DiagnosticLog.isEnabled(context)) {
                DiagnosticLog.log(context, "HEARTBEAT", engine.diagnosticSnapshot())
            }
        }
    }

    // ------------------------------------------------------------ 外挂 PGS 图形字幕：按播放位置懒解码当前一条
    LaunchedEffect(positionMs, pgsDocument) {
        val doc = pgsDocument
        val idx = if (doc != null) doc.findActiveIndex(positionMs) else -1
        if (idx != pgsActiveIndex) pgsActiveIndex = idx
    }
    LaunchedEffect(pgsDocument, pgsActiveIndex) {
        val doc = pgsDocument
        val idx = pgsActiveIndex
        if (doc == null || idx < 0) {
            pgsFrame = null
            return@LaunchedEffect
        }
        val frame = withContext(Dispatchers.IO) {
            runCatching { doc.decodeFrameAt(idx) }.getOrNull()
        }
        if (pgsDocument === doc && pgsActiveIndex == idx) {
            pgsFrame = frame
        }
    }

    // ------------------------------------------------------------ 视频信息：每秒采样一次码率历史
    LaunchedEffect(showVideoInfo) {
        if (!showVideoInfo) return@LaunchedEffect
        bitrateSamples.clear()
        while (true) {
            val snap = engine.videoInfoSnapshot(playSpeed)
            val now = android.os.SystemClock.elapsedRealtime()
            bitrateSamples.add(
                BitrateSample(
                    timestampMs = now,
                    decodeBps = snap.decodeBitrateBps,
                    inputBps = snap.inputBitrateBps,
                )
            )
            while (bitrateSamples.size > 30) bitrateSamples.removeAt(0)
            infoTick++
            delay(1000)
        }
    }

    // ------------------------------------------------------------ 实时功耗监测（默认关闭；仅开关开启 + 前台时 1Hz 采样）
    LaunchedEffect(playbackSettings.powerMonitorEnabled, inForeground) {
        if (!playbackSettings.powerMonitorEnabled) {
            powerSample = null
            return@LaunchedEffect
        }
        if (!inForeground) return@LaunchedEffect
        while (true) {
            powerSample = runCatching { PowerMonitor.sample(context) }.getOrNull()
            delay(1000)
        }
    }

    // 锁定后边缘锁按钮显示 3 秒自动消失，点屏幕时再呼出
    LaunchedEffect(locked, lockButtonVisible, interactionTick) {
        if (locked && lockButtonVisible) {
            delay(3_000L)
            lockButtonVisible = false
        }
    }

    // ------------------------------------------------------------ 自动隐藏控制栏
    LaunchedEffect(interactionTick, isPlaying, locked, scrubMs, panel, showSpeedSheet, showEffectsSheet, showSubtitleStyleSheet, showHdrSheet, showSyncSheet, showVideoInfo, playbackState) {
        if (isPlaying && !locked && scrubMs == null && panel == null && !showSpeedSheet && !showEffectsSheet && !showSubtitleStyleSheet && !showHdrSheet && !showSyncSheet && !showVideoInfo && playbackState == Player.STATE_READY) {
            delay(3500)
            controlsVisible = false
        }
    }

    // 亮度/音量手势提示：松手后 900ms 自动消失
    LaunchedEffect(verticalGestureActive, verticalHint != null) {
        if (!verticalGestureActive && verticalHint != null) {
            delay(900)
            if (!verticalGestureActive) verticalHint = null
        }
    }

    // 离开播放页时恢复系统亮度（只清除 Activity 级覆盖）
    DisposableEffect(activity) {
        onDispose {
            val w = activity?.window ?: return@onDispose
            runCatching {
                val lp = w.attributes
                lp.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                w.attributes = lp
            }
        }
    }

    // ------------------------------------------------------------ 沉浸式状态栏 + 常亮 + 生命周期暂停
    DisposableEffect(controlsVisible, locked) {
        val window = activity?.window
        val insetsController = window?.let { WindowCompat.getInsetsController(it, view) }
        if (controlsVisible || locked) {
            insetsController?.show(WindowInsetsCompat.Type.systemBars())
        } else {
            insetsController?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            insetsController?.hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {}
    }
    DisposableEffect(controller) {
        onDispose {
            longPressBoostActive = false
            controller.restoreTemporarySpeed()
        }
    }
    LaunchedEffect(locked, panel, showSpeedSheet, showEffectsSheet, showSubtitleStyleSheet, showHdrSheet, showSyncSheet, showVideoInfo) {
        if (locked || panel != null || showSpeedSheet || showEffectsSheet || showSubtitleStyleSheet || showHdrSheet || showSyncSheet || showVideoInfo) {
            if (longPressBoostActive) {
                longPressBoostActive = false
                longPressSuppressTapUntil = android.os.SystemClock.uptimeMillis() + 260L
                controller.restoreTemporarySpeed()
            }
        }
    }

    DisposableEffect(activity) {
        val window = activity?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            window?.let { w ->
                WindowCompat.getInsetsController(w, view).show(WindowInsetsCompat.Type.systemBars())
            }
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            val win = activity?.window
            when (event) {
                // 切到后台时尽早暂停、撤销帧率提示并取消常亮，避免 SurfaceView 销毁瞬间与媒体渲染/刷新率切换打架
                Lifecycle.Event.ON_PAUSE -> {
                    inForeground = false
                    if (longPressBoostActive) {
                        longPressBoostActive = false
                        longPressSuppressTapUntil = android.os.SystemClock.uptimeMillis() + 260L
                        controller.restoreTemporarySpeed()
                    }
                    if (player.isPlaying) player.pause()
                    releaseSurfaceFrameRate()
                    runCatching { win?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
                }
                // v1.1.7：真正退到后台时释放解码器/Surface/GL，防止后台冻结时卡住、黑屏或进程被系统杀掉
                Lifecycle.Event.ON_STOP -> {
                    saveCurrentProgress()
                    engine.stopForBackground()
                }
                // 回前台：重新准备同一片源/字幕并停在上次位置，等待用户点播放
                Lifecycle.Event.ON_RESUME -> {
                    inForeground = true
                    runCatching { win?.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
                    engine.resumeAfterBackgroundPaused()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // ------------------------------------------------------------ v1.1.0：SDR 窗口锁定（不激发全局高亮）
    DisposableEffect(activity, playbackSettings.forceSdrWindow) {
        val window = activity?.window
        if (window != null && playbackSettings.forceSdrWindow) {
            runCatching { window.colorMode = ActivityInfo.COLOR_MODE_DEFAULT }
            if (Build.VERSION.SDK_INT >= 35) {
                runCatching { window.setDesiredHdrHeadroom(0f) }
            }
        }
        onDispose {}
    }

    // ------------------------------------------------------------ v1.1.0：帧率匹配（只在不闪屏时切换）
    DisposableEffect(player, playbackSettings.frameRateMatching) {
        val listener = VideoFrameMetadataListener { presentationTimeUs, _, format, _ ->
            // v1.3.5：无论帧率匹配开关是否开启，都记录实际送显帧 PTS 用于视频信息里的帧率兜底检测
            engine.noteVideoFramePresentation(presentationTimeUs)
            if (!playbackSettings.frameRateMatching) return@VideoFrameMetadataListener
            val sv = playerViewRef?.videoSurfaceView as? SurfaceView ?: return@VideoFrameMetadataListener
            val fps = format.frameRate
            // v1.3.0：低于 48fps 不再向 Surface 提示 24/25/30Hz；
            // 部分 OLED / LTPO 屏即使无缝切到 24Hz 也会出现明显低频闪烁（尤其暗场和画面中央高光），
            // 高帧率（≥48fps）仍提示匹配刷新率以省电，兼顾流畅度/护眼与功耗。
            if (fps.isFinite() && fps in 48f..240f) {
                if (kotlin.math.abs(fps - lastFrameRate[0]) > 0.05f) {
                    lastFrameRate[0] = fps
                    val surface = sv.holder.surface
                    if (surface.isValid) {
                        if (Build.VERSION.SDK_INT >= 31) {
                            runCatching {
                                surface.setFrameRate(fps, Surface.FRAME_RATE_COMPATIBILITY_DEFAULT, Surface.CHANGE_FRAME_RATE_ONLY_IF_SEAMLESS)
                            }
                        } else if (Build.VERSION.SDK_INT >= 30) {
                            runCatching { surface.setFrameRate(fps, Surface.FRAME_RATE_COMPATIBILITY_DEFAULT) }
                        }
                    }
                }
            }
        }
        // 始终挂轻量帧回调：帧率匹配关闭时只做 PTS 统计（每帧一次数组写入），不触碰刷新率
        player.setVideoFrameMetadataListener(listener)
        onDispose {
            player.clearVideoFrameMetadataListener(listener)
            if (Build.VERSION.SDK_INT >= 30) {
                runCatching {
                    val surface = (playerViewRef?.videoSurfaceView as? SurfaceView)?.holder?.surface
                    if (surface != null && surface.isValid) surface.clearFrameRate()
                }
            }
        }
    }

    // ------------------------------------------------------------ v1.3.3：字幕层 / libass 视口严格对齐「真实画面矩形」
    // 不能直接拿 videoSurfaceView 的 bounds：部分解码路径（Surface 全屏 + 解码器内部按比例加黑边，
    // 或 PlayerView 尚未拿到 videoSize 时 contentFrame 撑满）会让 SurfaceView 本身是 4:3 全屏，
    // 实际 2.39:1 画面只是其中间一条。这里在实测 Surface 矩形内再按视频显示宽高比 / 缩放模式裁出画面矩形，
    // 这样无论是哪种解码路径、宽银幕比例还是 16:9 / 4:3 / 拉伸 / 裁剪模式，字幕都只覆盖真实画面。
    val fallbackVideoRect: Rect = remember(playerSize) {
        if (playerSize.width <= 0 || playerSize.height <= 0) Rect.Zero
        else Rect(0f, 0f, playerSize.width.toFloat(), playerSize.height.toFloat())
    }
    val measuredVideoRect = videoRectState.value
    val baseVideoRect = if (measuredVideoRect.width > 1f && measuredVideoRect.height > 1f) {
        measuredVideoRect
    } else {
        fallbackVideoRect
    }
    val activeVideoRect = remember(baseVideoRect, videoWidth, videoHeight, scaleMode) {
        computeVideoContentRect(baseVideoRect, videoWidth, videoHeight, scaleMode)
    }
    LaunchedEffect(activeVideoRect) {
        val r = activeVideoRect
        if (r.width > 1f && r.height > 1f) {
            runCatching {
                player.setSubtitleViewportSize(r.width.roundToInt(), r.height.roundToInt())
            }
        }
    }

    BackHandler {
        when {
            showVideoInfo -> showVideoInfo = false
            locked -> locked = false
            panel != null -> panel = null
            showSpeedSheet -> showSpeedSheet = false
            showEffectsSheet -> showEffectsSheet = false
            showSubtitleStyleSheet -> showSubtitleStyleSheet = false
            showSyncSheet -> showSyncSheet = false
            showHdrSheet -> showHdrSheet = false
            else -> onBack()
        }
    }

    fun seekBy(deltaMs: Long) {
        val total = durationMs
        val target = (player.currentPosition + deltaMs).coerceIn(0L, if (total > 0) total else Long.MAX_VALUE / 2)
        player.seekTo(target)
        positionMs = target
        touch()
    }

    fun togglePlayPause() {
        if (player.playbackState == Player.STATE_ENDED) {
            player.seekTo(0)
            player.play()
        } else if (player.isPlaying) {
            player.pause()
        } else {
            player.play()
        }
        touch()
    }

    fun toggleOrientation() {
        val current = activity?.resources?.configuration?.orientation
        activity?.requestedOrientation = if (current == android.content.res.Configuration.ORIENTATION_LANDSCAPE) {
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        } else {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }
        touch()
    }

    fun setLocked(value: Boolean) {
        locked = value
        lockButtonVisible = value
        activity?.requestedOrientation = if (value) {
            ActivityInfo.SCREEN_ORIENTATION_LOCKED
        } else {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR
        }
        controlsVisible = true
        interactionTick++
    }

    // v1.1.7：手势层从根 Box 挪到独立透明 Box，放在视频/字幕 AndroidView 之上，避免 AndroidView 拦截点击
    val playerGesturesModifier = Modifier
        .fillMaxSize()
    .pointerInput(locked) {
        detectTapGestures(
            onTap = {
                // 长按倍速松手时不再误触发单击（避免把控制栏重新弹出来）
                if (android.os.SystemClock.uptimeMillis() > longPressSuppressTapUntil) {
                    if (locked) {
                        // 锁定时点击画面只呼出边缘锁按钮（不直接解锁，避免误触）
                        lockButtonVisible = true
                        interactionTick++
                    } else {
                        controlsVisible = !controlsVisible
                        interactionTick++
                    }
                }
            },
            onDoubleTap = {
                if (!locked) {
                    togglePlayPause()
                }
            },
        )
    }
    // v1.4.0：长按画面临时 2 倍速，松手恢复原倍速（不写入持久化设置）
    .pointerInput(locked) {
        if (locked) return@pointerInput
        detectDragGesturesAfterLongPress(
            onDragStart = {
                if (player.isPlaying) {
                    hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                    longPressSuppressTapUntil = Long.MAX_VALUE
                    controller.startTemporarySpeed(2.0f)
                    longPressBoostActive = true
                    controlsVisible = false
                    interactionTick++
                }
            },
            onDrag = { change, _ ->
                change.consume()
            },
            onDragEnd = {
                if (longPressBoostActive) {
                    longPressBoostActive = false
                    longPressSuppressTapUntil = android.os.SystemClock.uptimeMillis() + 260L
                    controller.restoreTemporarySpeed()
                    interactionTick++
                }
            },
            onDragCancel = {
                if (longPressBoostActive) {
                    longPressBoostActive = false
                    longPressSuppressTapUntil = android.os.SystemClock.uptimeMillis() + 260L
                    controller.restoreTemporarySpeed()
                    interactionTick++
                }
            },
        )
    }
    .pointerInput(locked, durationMs) {
        if (locked) return@pointerInput
        var totalDx = 0f
        var startPos = 0L
        detectHorizontalDragGestures(
            onDragStart = {
                totalDx = 0f
                startPos = player.currentPosition.coerceAtLeast(0L)
                dragBaseMs = startPos
                seekPreviewMs = startPos
                gestureSeeking = true
                wasPlayingBeforeGestureSeek = player.playWhenReady
                lastGestureSeekAt = 0L
                lastGestureSeekTarget = -1L
                // 拖动期间先暂停，配合节流 seek 让画面随着手指实时刷新到目标帧
                if (wasPlayingBeforeGestureSeek) player.pause()
            },
            onHorizontalDrag = { change, dragAmount ->
                change.consume()
                totalDx += dragAmount
                val width = size.width.coerceAtLeast(1)
                val total = durationMs.coerceAtLeast(1L)
                // 从左边缘滑到右边缘，覆盖时长为总时长的一半（至少 60 秒）
                val spanMs = minOf(total, maxOf(60_000L, total / 2))
                val delta = (totalDx / width * spanMs).toLong()
                val target = (startPos + delta).coerceIn(0L, total)
                seekPreviewMs = target
                positionMs = target
                val now = android.os.SystemClock.uptimeMillis()
                // 约 12fps 节流：既让画面跟随手势，又避免高频 seek 压垮解码器
                if (target != lastGestureSeekTarget && now - lastGestureSeekAt >= 80L) {
                    lastGestureSeekAt = now
                    lastGestureSeekTarget = target
                    player.seekTo(target)
                }
            },
            onDragEnd = {
                val target = seekPreviewMs ?: startPos
                player.seekTo(target)
                positionMs = target
                seekPreviewMs = null
                gestureSeeking = false
                if (wasPlayingBeforeGestureSeek) player.play()
                wasPlayingBeforeGestureSeek = false
                interactionTick++
            },
            onDragCancel = {
                // 手势被系统打断时回到拖动前位置，避免画面停在临时预览帧
                val resume = wasPlayingBeforeGestureSeek
                player.seekTo(startPos)
                positionMs = startPos
                seekPreviewMs = null
                gestureSeeking = false
                wasPlayingBeforeGestureSeek = false
                if (resume) player.play()
                interactionTick++
            },
        )
    }
    // v1.1.3：左侧上下滑 → 亮度，右侧上下滑 → 音量
    .pointerInput(locked) {
        if (locked) return@pointerInput
        var kind = VerticalGestureKind.BRIGHTNESS
        var startFraction = 0.5f
        var totalDy = 0f
        detectVerticalDragGestures(
            onDragStart = { offset ->
                totalDy = 0f
                val width = size.width.coerceAtLeast(1)
                kind = if (offset.x >= width / 2f) VerticalGestureKind.VOLUME else VerticalGestureKind.BRIGHTNESS
                if (kind == VerticalGestureKind.BRIGHTNESS) {
                    val w = activity?.window
                    val cur = w?.attributes?.screenBrightness ?: -1f
                    startFraction = if (cur >= 0f) {
                        cur
                    } else {
                        runCatching {
                            Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128) / 255f
                        }.getOrDefault(0.5f)
                    }.coerceIn(0f, 1f)
                } else {
                    val max = audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: 15
                    val cur = audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 0
                    startFraction = if (max > 0) cur.toFloat() / max else 0f
                }
                verticalGestureActive = true
                verticalHint = when (kind) {
                    VerticalGestureKind.BRIGHTNESS -> VerticalGestureHint(
                        kind = kind,
                        progress = startFraction,
                        text = "亮度 ${(startFraction * 100).roundToInt()}%",
                    )
                    VerticalGestureKind.VOLUME -> {
                        val max = (audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: 15).coerceAtLeast(1)
                        val cur = audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 0
                        VerticalGestureHint(kind = kind, progress = cur.toFloat() / max, text = "音量 $cur/$max")
                    }
                }
            },
            onVerticalDrag = { change, dragAmount ->
                change.consume()
                totalDy += dragAmount
                val height = size.height.coerceAtLeast(1)
                // 上滑增大、下滑减小：整屏高度对应满量程
                val fraction = (startFraction + (-totalDy / height)).coerceIn(0f, 1f)
                if (kind == VerticalGestureKind.VOLUME) {
                    val am = audioManager ?: return@detectVerticalDragGestures
                    val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                    val index = (fraction * max).roundToInt().coerceIn(0, max)
                    runCatching { am.setStreamVolume(AudioManager.STREAM_MUSIC, index, 0) }
                    verticalHint = VerticalGestureHint(
                        kind = VerticalGestureKind.VOLUME,
                        progress = index.toFloat() / max,
                        text = "音量 $index/$max",
                    )
                } else {
                    val w = activity?.window ?: return@detectVerticalDragGestures
                    val value = fraction.coerceIn(0.01f, 1f)
                    runCatching {
                        val lp = w.attributes
                        lp.screenBrightness = value
                        w.attributes = lp
                    }
                    verticalHint = VerticalGestureHint(
                        kind = VerticalGestureKind.BRIGHTNESS,
                        progress = value,
                        text = "亮度 ${(value * 100).roundToInt()}%",
                    )
                }
            },
            onDragEnd = { verticalGestureActive = false },
            onDragCancel = { verticalGestureActive = false },
        )
    }

    // ------------------------------------------------------------ 画面
    val density = LocalDensity.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onSizeChanged { playerSize = it },
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    setShutterBackgroundColor(AndroidColor.BLACK)
                    setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                    setPlayer(engine.player)
                    // v1.1.9：隐藏 PlayerView 内置全屏字幕视图（exo_content_frame 是全屏，会把视频画幅的 ASS 位图
                    // 拉伸到整屏导致巨幅字幕并落到黑边里），改由下方按视频实际显示矩形定位的 SubtitleOverlay 绘制
                    subtitleView?.visibility = View.GONE
                    playerViewRef = this
                    videoRectTracker.attach(this)
                }
            },
            update = { playerView ->
                if (playerView.player !== engine.player) playerView.setPlayer(engine.player)
                videoRectTracker.attach(playerView)
                playerView.keepScreenOn = true
                playerView.subtitleView?.visibility = View.GONE
                // 画面比例 / 缩放：直接作用于 PlayerView 内部的 AspectRatioFrameLayout
                playerView.resizeMode = scaleMode.resizeMode
                playerView.findViewById<AspectRatioFrameLayout?>(androidx.media3.ui.R.id.exo_content_frame)?.let { frame ->
                    frame.resizeMode = scaleMode.resizeMode
                    if (scaleMode.aspectRatio > 0f) frame.setAspectRatio(scaleMode.aspectRatio)
                }
                // SDR 窗口锁定：把视频 SurfaceView 的 HDR headroom 归零（Android 15+）
                if (Build.VERSION.SDK_INT >= 35) {
                    (playerView.videoSurfaceView as? SurfaceView)?.let { sv ->
                        runCatching { sv.setDesiredHdrHeadroom(if (playbackSettings.forceSdrWindow) 0f else 1f) }
                    }
                }
            },
            modifier = Modifier.fillMaxSize(),
        )

        // v1.2.1：字幕层严格覆盖在实测视频 Surface 矩形上（位置+尺寸都对齐），
        // 文本字幕与 ASS 位图字幕都会落在真实画面内，不落黑边、不被整屏拉伸。
        if (activeVideoRect.width > 1f && activeVideoRect.height > 1f) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset {
                        IntOffset(
                            activeVideoRect.left.roundToInt(),
                            activeVideoRect.top.roundToInt(),
                        )
                    }
                    .size(
                        width = (activeVideoRect.width / density.density).dp,
                        height = (activeVideoRect.height / density.density).dp,
                    ),
            ) {
                if (pgsDocument != null) {
                    // PGS 特效字幕：把 PGS 画布等比适配进真实视频画面矩形后原样绘制位图，不再走 SubtitlePainter 的分数宽高
                    PgsSubtitleCanvas(
                        frame = pgsFrame,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    SubtitleOverlay(
                        cues = cues,
                        style = playbackSettings.subtitleStyle,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }

        // v1.1.6：独立手势层（单击呼出/关闭菜单、双击播放暂停、横滑快进、左右半屏上下滑亮度/音量）
        Box(modifier = playerGesturesModifier)

        // 缓冲圈
        if (playbackState == Player.STATE_BUFFERING && fatalError == null) {
            androidx.compose.material3.CircularProgressIndicator(
                color = MaterialTheme.colorScheme.primary,
                strokeWidth = 3.dp,
                modifier = Modifier.align(Alignment.Center).size(44.dp),
            )
        }

        // 亮度 / 音量手势提示
        verticalHint?.let { hint ->
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.Black.copy(alpha = 0.72f))
                    .padding(horizontal = 20.dp, vertical = 14.dp),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.width(170.dp),
                ) {
                    Icon(
                        imageVector = when (hint.kind) {
                            VerticalGestureKind.VOLUME -> if (hint.progress <= 0.01f) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp
                            VerticalGestureKind.BRIGHTNESS -> Icons.Filled.BrightnessHigh
                        },
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(28.dp),
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = hint.text,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { hint.progress.coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = Color.White.copy(alpha = 0.25f),
                    )
                }
            }
        }

        // 手势快进预览
        seekPreviewMs?.let { preview ->
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.Black.copy(alpha = 0.72f))
                    .padding(horizontal = 20.dp, vertical = 12.dp),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "${formatDuration(preview)} / ${formatDuration(durationMs)}",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                    )
                    val delta = preview - dragBaseMs
                    Text(
                        text = (if (delta >= 0) "+" else "−") + formatDuration(kotlin.math.abs(delta)),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }

        // 播放错误
        fatalError?.let { message ->
            Box(
                modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.82f)).padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = stringResource(R.string.player_error_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.player_error_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.75f),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.5f),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        PillButton(text = stringResource(R.string.player_retry)) {
                            DiagnosticLog.log(context, "UI_RETRY", "用户点击错误页重试：恢复默认解码模式并从头重新打开")
                            fatalError = null
                            retryStage = 0
                            retrySeekOffsetTried = true
                            retryFromStartTried = true
                            engine.setVideoDecoderMode(VideoDecoderMode.AUTO)
                            engine.setAudioDecoderMode(VideoDecoderMode.AUTO)
                            runCatching { PlaybackHistoryStore.clearProgress(context, item.uri) }
                            engine.open(
                                item = item,
                                startPositionMs = 0L,
                                playWhenReady = true,
                                forceFfmpegExtractor = null,
                                useGlPipeline = playbackStore.settings.value.hdrToneMapping,
                            )
                        }
                        if (DiagnosticLog.isEnabled(context)) {
                            PillButton(text = "分享日志") {
                                runCatching { DiagnosticLog.share(context) }
                                    .onFailure { showToast("分享失败：${it.message ?: "无法创建文件"}") }
                            }
                        }
                        PillButton(text = stringResource(R.string.action_cancel)) { onBack() }
                    }
                }
            }
        }

        // 控制层
        AnimatedVisibility(visible = !locked && fatalError == null, enter = fadeIn(), exit = fadeOut()) {
            if (!controlsVisible) {
                Box(Modifier.fillMaxSize())
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            androidx.compose.ui.graphics.Brush.verticalGradient(
                                0f to Color.Black.copy(alpha = 0.62f),
                                0.28f to Color.Transparent,
                                0.7f to Color.Transparent,
                                1f to Color.Black.copy(alpha = 0.78f),
                            )
                        )
                        .pointerInput(controlsVisible) {
                            // v1.1.8：控制层显示时，点空白区域直接收起菜单（按钮自身会消费点击，不会误触发）
                            if (controlsVisible) {
                                detectTapGestures(
                                    onTap = {
                                        controlsVisible = false
                                        interactionTick++
                                    },
                                )
                            }
                        },
                ) {
                    // 顶栏
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = { touch(); onBack() }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回", tint = Color.White)
                        }
                        Column(modifier = Modifier.weight(1f).padding(horizontal = 4.dp)) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val parts = buildList {
                                item.resolutionLabel.takeIf { it.isNotBlank() }?.let { add(it) }
                                item.extension.uppercase().takeIf { it.isNotBlank() }?.let { add(it) }
                                hdrLabel?.let { add(it) }
                                if (playbackSettings.powerMonitorEnabled) {
                                    powerSample?.let { sample ->
                                        add("功耗 " + PowerMonitor.formatWatts(sample.powerWatts))
                                    }
                                }
                                add(if (engine.useFfmpegExtractor) stringResource(R.string.player_ffmpeg_extractor) else stringResource(R.string.player_standard_extractor))
                            }
                            Text(
                                text = parts.joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.7f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        TextPillButton(text = stringResource(R.string.player_rotate)) { toggleOrientation() }
                    }

                    // 中央播放控制
                    Row(
                        modifier = Modifier.align(Alignment.Center),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(22.dp),
                    ) {
                        RoundGlassButton(onClick = { seekBy(-10_000L) }) {
                            Text(text = "−10s", style = MaterialTheme.typography.labelMedium, color = Color.White, fontWeight = FontWeight.SemiBold)
                        }
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.5f))
                                .border(1.5.dp, Color.White.copy(alpha = 0.65f), CircleShape)
                                .clickable { togglePlayPause() },
                            contentAlignment = Alignment.Center,
                        ) {
                            PlayPauseGlyph(isPlaying = isPlaying || (gestureSeeking && wasPlayingBeforeGestureSeek), playingState = playbackState == Player.STATE_ENDED, color = Color.White, modifier = Modifier.size(30.dp))
                        }
                        RoundGlassButton(onClick = { seekBy(10_000L) }) {
                            Text(text = "+10s", style = MaterialTheme.typography.labelMedium, color = Color.White, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    // 底部：进度条 + 功能栏
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 14.dp, vertical = 4.dp),
                    ) {
                        val shownPosition = scrubMs ?: positionMs
                        val progress = if (durationMs > 0) (shownPosition.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = formatDuration(shownPosition),
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                modifier = Modifier.padding(end = 8.dp),
                            )
                            Slider(
                                value = progress,
                                onValueChange = { v ->
                                    if (durationMs > 0) {
                                        scrubMs = (v * durationMs).toLong()
                                        interactionTick++
                                    }
                                },
                                onValueChangeFinished = {
                                    scrubMs?.let { target ->
                                        player.seekTo(target)
                                        positionMs = target
                                    }
                                    scrubMs = null
                                    interactionTick++
                                },
                                enabled = durationMs > 0,
                                colors = SliderDefaults.colors(
                                    thumbColor = MaterialTheme.colorScheme.primary,
                                    activeTrackColor = MaterialTheme.colorScheme.primary,
                                    inactiveTrackColor = Color.White.copy(alpha = 0.28f),
                                    disabledThumbColor = Color.White.copy(alpha = 0.5f),
                                    disabledActiveTrackColor = Color.White.copy(alpha = 0.5f),
                                    disabledInactiveTrackColor = Color.White.copy(alpha = 0.24f),
                                ),
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = formatDuration(durationMs),
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.85f),
                                modifier = Modifier.padding(start = 8.dp),
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            // 上一集 / 下一集
                            val index = playlist.indexOfFirst { it.uri == item.uri }
                            if (index > 0) {
                                ControlChip(text = "上一集", active = false) { touch(); onOpenVideo(playlist[index - 1], playlist) }
                            }
                            if (index >= 0 && index < playlist.size - 1) {
                                ControlChip(text = "下一集", active = false) { touch(); onOpenVideo(playlist[index + 1], playlist) }
                            }
                            ControlChip(text = "从头播放", active = false) {
                                touch()
                                PlaybackHistoryStore.clearProgress(context, item.uri)
                                player.seekTo(0)
                                positionMs = 0L
                                lastSavedPosition[0] = 0L
                                showToast("已从头开始播放")
                            }
                            ControlChip(
                                text = "倍速 " + formatMultiplier(playSpeed),
                                active = kotlin.math.abs(playSpeed - 1f) > 0.001f,
                                onClick = { touch(); showSpeedSheet = true },
                            )
                            ControlChip(
                                text = stringResource(R.string.player_effects) + " · " + stringResource(presetNameRes(effectProfile.presetId)),
                                active = effectProfile.enabled,
                                onClick = {
                                    touch()
                                    controlsVisible = false
                                    showEffectsSheet = true
                                },
                            )
                            ControlChip(text = stringResource(R.string.player_subtitle), active = false) { touch(); panel = PlayerPanel.SUBTITLE }
                            ControlChip(text = stringResource(R.string.player_audio_track), active = false) { touch(); panel = PlayerPanel.AUDIO }
                            ControlChip(
                                text = if (playbackSettings.audioDelayMs == 0) "音画同步" else "音画 " + formatAudioDelay(playbackSettings.audioDelayMs),
                                active = playbackSettings.audioDelayMs != 0,
                                onClick = { touch(); showSyncSheet = true },
                            )
                            ControlChip(text = stringResource(R.string.player_decoder), active = false) { touch(); panel = PlayerPanel.DECODER }
                            ControlChip(text = stringResource(R.string.player_scale), active = scaleMode != VideoScaleMode.FIT) { touch(); panel = PlayerPanel.SCALE }
                            ControlChip(
                                text = "HDR/校准",
                                active = !playbackSettings.hdrToneMapping || !playbackSettings.calibration.isNeutral,
                                onClick = { touch(); showHdrSheet = true },
                            )
                            ControlChip(text = stringResource(R.string.player_playlist), active = false) { touch(); panel = PlayerPanel.PLAYLIST }
                            ControlChip(text = "视频信息", active = showVideoInfo) {
                                touch()
                                showVideoInfo = true
                                controlsVisible = false
                            }
                            ControlChip(text = "播放设置", active = false) { touch(); showHdrSheet = false; onOpenPlaybackSettings() }
                        }
                    }
                }
            }
        }

        // 屏幕锁定：左右边缘同一个按钮点按切换锁定/解锁（锁定时常驻，解锁后随控制栏显示）
        if (fatalError == null && ((locked && lockButtonVisible) || (!locked && controlsVisible))) {
            val lockLabel = stringResource(if (locked) R.string.player_unlock else R.string.player_lock)
            val lockButtonModifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(Color.Black.copy(alpha = 0.48f))
                .clickable {
                    hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                    setLocked(!locked)
                }
            val lockIcon = if (locked) Icons.Filled.LockOpen else Icons.Filled.Lock
            Box(
                modifier = lockButtonModifier
                    .align(Alignment.CenterStart)
                    .padding(start = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = lockIcon,
                    contentDescription = lockLabel,
                    tint = Color.White,
                    modifier = Modifier.size(22.dp),
                )
            }
            Box(
                modifier = lockButtonModifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = lockIcon,
                    contentDescription = lockLabel,
                    tint = Color.White,
                    modifier = Modifier.size(22.dp),
                )
            }
        }

        // 长按倍速提示
        if (longPressBoostActive) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 16.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.Black.copy(alpha = 0.68f))
                    .padding(horizontal = 18.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "2.0x 倍速中",
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "松手恢复",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.65f),
                )
            }
        }

        // v1.3.0：视频信息浮层（覆盖控制层与手势层，点击空白不穿透）
        if (showVideoInfo) {
            val infoSnapshot = remember(tracksVersion, infoTick, playSpeed, playbackSettings.hdrToneMapping) {
                engine.videoInfoSnapshot(playSpeed)
            }
            VideoInfoOverlay(
                snapshot = infoSnapshot,
                samples = bitrateSamples.toList(),
                powerEnabled = playbackSettings.powerMonitorEnabled,
                powerSample = powerSample,
                onClose = { showVideoInfo = false },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }

    // ------------------------------------------------------------ 快捷面板
    if (showSpeedSheet) {
        SpeedQuickSheet(
            controller = controller,
            onDismiss = { showSpeedSheet = false; touch() },
            onOpenSettings = {
                showSpeedSheet = false
                controlsVisible = false
                showEffectsSheet = true
            },
        )
    }
    if (showEffectsSheet) {
        EffectsInlineOverlay(
            controller = controller,
            onDismiss = { showEffectsSheet = false; touch() },
        )
    }
    if (showHdrSheet) {
        PlayerOptionsSheet(
            title = "HDR 校准与 SDR 输出",
            onDismiss = { showHdrSheet = false; touch() },
        ) {
            Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                HdrCalibrationPanel(playbackSettings, playbackStore)
            }
        }
    }
    if (showSyncSheet) {
        PlayerOptionsSheet(
            title = "音画同步",
            onDismiss = { showSyncSheet = false; touch() },
        ) {
            Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                AudioSyncPanel(playbackSettings, playbackStore)
            }
        }
    }
    if (showSubtitleStyleSheet) {
        PlayerOptionsSheet(
            title = "字幕样式",
            onDismiss = { showSubtitleStyleSheet = false; touch() },
        ) {
            Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                SubtitleStylePanel(playbackSettings, playbackStore, showPreview = true)
            }
        }
    }
    panel?.let { current ->
        val tracks = remember(current, tracksVersion) {
            when (current) {
                PlayerPanel.SUBTITLE -> engine.tracks(C.TRACK_TYPE_TEXT)
                PlayerPanel.AUDIO -> engine.tracks(C.TRACK_TYPE_AUDIO)
                else -> emptyList()
            }
        }
        PlayerOptionsSheet(
            title = when (current) {
                PlayerPanel.SUBTITLE -> stringResource(R.string.player_subtitle)
                PlayerPanel.AUDIO -> stringResource(R.string.player_audio_track)
                PlayerPanel.DECODER -> stringResource(R.string.player_decoder)
                PlayerPanel.SCALE -> stringResource(R.string.player_scale)
                PlayerPanel.PLAYLIST -> stringResource(R.string.player_playlist)
                else -> ""
            },
            onDismiss = { panel = null; touch() },
        ) {
            when (current) {
                PlayerPanel.SUBTITLE -> {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PillButton(text = if (subtitleBusy) "正在加载…" else "加载外挂字幕") {
                            if (!subtitleBusy) {
                                touch()
                                runCatching { subtitlePicker.launch(arrayOf("*/*")) }
                                    .onFailure { showToast("无法打开文件选择器") }
                            }
                        }
                        TextPillButton(text = "字幕样式") {
                            touch()
                            panel = null
                            showSubtitleStyleSheet = true
                        }
                        if (pgsDocument != null || engine.hasExternalSubtitle()) {
                            TextPillButton(text = "移除外挂") {
                                touch()
                                if (engine.hasExternalSubtitle()) engine.setExternalSubtitle(null)
                                pgsDocument = null
                                pgsDisplayName = null
                                pgsFrame = null
                                pgsActiveIndex = -1
                                engine.currentItem?.let { PlaybackHistoryStore.clearSubtitle(context, it.uri) }
                                showToast("已移除外挂字幕，并清除记忆")
                            }
                        }
                    }
                    Text(
                        text = "支持 SRT / ASS / SSA / SUB / VTT / TTML / XML / SUP(PGS)；PGS 特效字幕按时间懒解码位图，30MB+ 也可加载",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                    )
                    val autoLabel = stringResource(R.string.player_auto_track)
                    SheetOption(label = autoLabel, selected = pgsDocument == null && tracks.none { it.selected }) {
                        if (pgsDocument != null) {
                            pgsDocument = null
                            pgsDisplayName = null
                            pgsFrame = null
                            pgsActiveIndex = -1
                        }
                        engine.selectTrack(null)
                        panel = null
                    }
                    if (pgsDocument != null) {
                        SheetOption(
                            label = "外挂 · ${pgsDisplayName ?: "PGS 字幕"}",
                            selected = true,
                        ) { panel = null }
                    }
                    if (tracks.isEmpty() && pgsDocument == null) {
                        Text(
                            text = "没有检测到字幕轨道，可点上方「加载外挂字幕」",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                        )
                    } else {
                        tracks.forEach { option ->
                            SheetOption(label = option.label, selected = option.selected && pgsDocument == null) {
                                if (pgsDocument != null) {
                                    pgsDocument = null
                                    pgsDisplayName = null
                                    pgsFrame = null
                                    pgsActiveIndex = -1
                                }
                                engine.selectTrack(option)
                                panel = null
                            }
                        }
                    }
                }
                PlayerPanel.AUDIO -> {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextPillButton(text = "音频延迟：" + formatAudioDelay(playbackSettings.audioDelayMs)) {
                            touch()
                            panel = null
                            showSyncSheet = true
                        }
                    }
                    val autoLabel = stringResource(R.string.player_auto_track)
                    SheetOption(label = autoLabel, selected = tracks.none { it.selected }) {
                        engine.selectAudioTrack(null)
                        panel = null
                    }
                    if (tracks.isEmpty()) {
                        Text(
                            text = "没有检测到可选轨道",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                        )
                    } else {
                        tracks.forEach { option ->
                            SheetOption(label = option.label, selected = option.selected) {
                                engine.selectAudioTrack(option)
                                panel = null
                            }
                        }
                    }
                }
                PlayerPanel.DECODER -> {
                    val currentVideoMode = engine.currentVideoDecoderMode()
                    val videoModes = VideoDecoderMode.entries
                    val stats = decoderStats
                    val statsRows = listOf(
                        "视频解码器" to (stats.videoDecoder ?: "—"),
                        "音频解码器" to (stats.audioDecoder ?: "—"),
                        "片源色彩" to (stats.hdrKind?.label ?: "—"),
                        "色彩管线" to when {
                            stats.glPipelineActive -> "OpenGL 色调映射 / 校准"
                            stats.hardwareToneMappingAttempted -> "硬件色调映射直通（SDR 输出）"
                            else -> "SDR 直通（不启用 GL）"
                        },
                        "累计丢帧" to stats.droppedFrames.toString(),
                        "音画同步" to formatAudioDelay(playbackSettings.audioDelayMs),
                    )
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = "解码统计",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(vertical = 6.dp),
                        )
                        statsRows.forEach { (label, value) ->
                            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.width(84.dp),
                                )
                                Text(
                                    text = value,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                    Text(
                        text = stringResource(R.string.player_decoder_video),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                    )
                    videoModes.forEach { mode ->
                        SheetOption(label = mode.label, selected = currentVideoMode == mode) {
                            retryStage = 2
                            fatalError = null
                            engine.restartWithVideoDecoder(mode)
                            panel = null
                        }
                    }
                    Text(
                        text = stringResource(R.string.player_decoder_audio),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                    )
                    videoModes.forEach { mode ->
                        SheetOption(label = mode.label, selected = false) {
                            engine.restartWithAudioDecoder(mode)
                            panel = null
                        }
                    }
                    Text(
                        text = "封装解析",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                    )
                    SheetOption(label = stringResource(R.string.player_standard_extractor), selected = !engine.useFfmpegExtractor) {
                        engine.switchExtractor(false)
                        panel = null
                    }
                    SheetOption(label = stringResource(R.string.player_ffmpeg_extractor), selected = engine.useFfmpegExtractor) {
                        engine.switchExtractor(true)
                        panel = null
                    }
                }
                PlayerPanel.SCALE -> {
                    VideoScaleMode.entries.forEach { mode ->
                        SheetOption(label = mode.label, selected = scaleMode == mode) {
                            scaleMode = mode
                            panel = null
                        }
                    }
                }
                PlayerPanel.PLAYLIST -> {
                    if (playlist.isEmpty()) {
                        Text(
                            text = "播放列表为空",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                        )
                    } else {
                        playlist.forEach { entry ->
                            SheetOption(
                                label = entry.title,
                                selected = entry.uri == item.uri,
                                supporting = listOf(entry.durationLabel, entry.resolutionLabel).filter { it.isNotBlank() }.joinToString(" · "),
                            ) {
                                panel = null
                                if (entry.uri != item.uri) onOpenVideo(entry, playlist) else touch()
                            }
                        }
                    }
                }
                else -> Unit
            }
        }
    }
}

// ------------------------------------------------------------------ 小控件

@Composable
private fun PillButton(text: String, onClick: () -> Unit) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = Color.White,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.85f))
            .clickable(onClick = onClick)
            .padding(horizontal = 22.dp, vertical = 11.dp),
    )
}

@Composable
private fun TextPillButton(text: String, onClick: () -> Unit) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = Color.White,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(Color.White.copy(alpha = 0.14f))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
    )
}

@Composable
private fun RoundGlassButton(onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .size(52.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.42f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
private fun ControlChip(text: String, active: Boolean, onClick: () -> Unit) {
    val primary = MaterialTheme.colorScheme.primary
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = if (active) primary else Color.White,
        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
        maxLines = 1,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (active) primary.copy(alpha = 0.2f) else Color.White.copy(alpha = 0.12f))
            .border(1.dp, if (active) primary.copy(alpha = 0.6f) else Color.White.copy(alpha = 0.16f), RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    )
}

/** 自绘播放 / 暂停 / 重播图标，避免依赖完整图标包 */
@Composable
private fun PlayPauseGlyph(isPlaying: Boolean, playingState: Boolean, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        when {
            playingState -> {
                // 重播：环形箭头
                drawArc(color = color, startAngle = -60f, sweepAngle = 300f, useCenter = false, style = Stroke(width = w * 0.12f, cap = StrokeCap.Round))
                val p = Path().apply {
                    moveTo(w * 0.62f, h * 0.02f)
                    lineTo(w * 0.94f, h * 0.16f)
                    lineTo(w * 0.62f, h * 0.34f)
                    close()
                }
                drawPath(p, color)
            }
            isPlaying -> {
                val barW = w * 0.26f
                val radius = androidx.compose.ui.geometry.CornerRadius(barW * 0.22f)
                drawRoundRect(color = color, topLeft = Offset(w * 0.16f, h * 0.08f), size = Size(barW, h * 0.84f), cornerRadius = radius)
                drawRoundRect(color = color, topLeft = Offset(w * 0.58f, h * 0.08f), size = Size(barW, h * 0.84f), cornerRadius = radius)
            }
            else -> {
                val path = Path().apply {
                    moveTo(w * 0.2f, h * 0.06f)
                    lineTo(w * 0.9f, h * 0.5f)
                    lineTo(w * 0.2f, h * 0.94f)
                    close()
                }
                drawPath(path, color)
            }
        }
    }
}

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlayerOptionsSheet(title: String, onDismiss: () -> Unit, content: @Composable () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
        dragHandle = { BottomSheetDefaults.DragHandle(color = MaterialTheme.colorScheme.outlineVariant) },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 14.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
            )
            Column(modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
                content()
            }
        }
    }
}

@Composable
private fun SheetOption(label: String, selected: Boolean, supporting: String? = null, onClick: () -> Unit) {
    val primary = MaterialTheme.colorScheme.primary
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = if (selected) primary else MaterialTheme.colorScheme.onSurface,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (!supporting.isNullOrBlank()) {
                Text(text = supporting, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (selected) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(primary),
            )
        }
    }
}

/**
 * 在给定容器矩形（通常是实测 SurfaceView bounds，或整个播放区域的兜底矩形）内，
 * 按视频实际显示宽高比与缩放模式计算画面真正占据的矩形。
 * - FIT：按视频宽高比等比适配（可能上下或左右留黑边）；
 * - FILL / ZOOM：铺满容器（ZOOM 时 Surface 本身会超出容器，由 PlayerView 裁剪）；
 * - 16:9 / 4:3：按固定画幅比例适配。
 * 当容器本身就是正确比例时返回原矩形；当 SurfaceView 是全屏而画面被解码器/播放器居中加黑边时，
 * 返回剔除黑边后的画面矩形，字幕不再被拉到黑边里或按全屏高度纵向拉伸。
 */
private fun computeVideoContentRect(
    container: Rect,
    videoWidth: Int,
    videoHeight: Int,
    scaleMode: VideoScaleMode,
): Rect {
    val cw = container.width
    val ch = container.height
    if (cw <= 1f || ch <= 1f) return Rect.Zero
    val containerAspect = cw / ch
    val contentAspect = when (scaleMode) {
        VideoScaleMode.FILL, VideoScaleMode.ZOOM -> containerAspect
        VideoScaleMode.R16_9 -> 16f / 9f
        VideoScaleMode.R4_3 -> 4f / 3f
        VideoScaleMode.FIT -> if (videoWidth > 0 && videoHeight > 0) {
            videoWidth.toFloat() / videoHeight.toFloat()
        } else {
            containerAspect
        }
    }
    if (!contentAspect.isFinite() || contentAspect <= 0f) return container
    var outW = cw
    var outH = ch
    if (contentAspect > containerAspect) {
        outH = cw / contentAspect
    } else {
        outW = ch * contentAspect
    }
    val left = container.left + (cw - outW) / 2f
    val top = container.top + (ch - outH) / 2f
    return Rect(left, top, left + outW, top + outH)
}

/**
 * 跟踪 PlayerView 内部视频 SurfaceView 在 PlayerView 坐标系里的实际布局矩形。
 * Media3 的 AspectRatioFrameLayout 已经按 resizeMode / 视频 PAR 把 Surface 摆到了正确位置，
 * 直接读取它的 bounds 比用 VideoSize 自己推算更可靠。
 */
private class VideoRectTracker(
    private val state: MutableState<Rect>,
) : View.OnLayoutChangeListener {
    private var rootView: View? = null
    private var surfaceView: View? = null

    fun attach(playerView: PlayerView) {
        if (rootView !== playerView) {
            rootView?.removeOnLayoutChangeListener(this)
            rootView = playerView
            playerView.addOnLayoutChangeListener(this)
        }
        val sv = playerView.videoSurfaceView
        if (surfaceView !== sv) {
            surfaceView?.removeOnLayoutChangeListener(this)
            surfaceView = sv
            sv?.addOnLayoutChangeListener(this)
        }
        sync()
    }

    private fun sync() {
        val root = rootView ?: return
        val surface = surfaceView ?: return
        val w = surface.width
        val h = surface.height
        if (w <= 0 || h <= 0) return
        val surfaceLoc = IntArray(2)
        val rootLoc = IntArray(2)
        surface.getLocationInWindow(surfaceLoc)
        root.getLocationInWindow(rootLoc)
        val left = (surfaceLoc[0] - rootLoc[0]).toFloat()
        val top = (surfaceLoc[1] - rootLoc[1]).toFloat()
        val next = Rect(left, top, left + w, top + h)
        if (state.value != next) state.value = next
    }

    override fun onLayoutChange(
        v: View,
        left: Int,
        top: Int,
        right: Int,
        bottom: Int,
        oldLeft: Int,
        oldTop: Int,
        oldRight: Int,
        oldBottom: Int,
    ) {
        sync()
    }
}
