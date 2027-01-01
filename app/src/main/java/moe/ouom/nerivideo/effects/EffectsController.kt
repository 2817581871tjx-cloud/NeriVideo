package moe.ouom.nerivideo.effects

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import androidx.media3.common.PlaybackParameters
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import moe.ouom.neriplayer.core.player.audio.effects.AudioEffectsRuntimeState
import moe.ouom.neriplayer.data.model.playback.DEFAULT_PLAYBACK_PITCH
import moe.ouom.neriplayer.data.model.playback.DEFAULT_PLAYBACK_SPEED
import moe.ouom.neriplayer.data.model.playback.MAX_PLAYBACK_PITCH
import moe.ouom.neriplayer.data.model.playback.MIN_PLAYBACK_PITCH
import moe.ouom.neriplayer.data.model.playback.PlaybackSoundState
import moe.ouom.neriplayer.data.model.playback.effects.AudioEffectsRuntimeContext
import moe.ouom.neriplayer.data.model.playback.effects.AudioEffectsRuntimeStats
import moe.ouom.neriplayer.data.model.playback.effects.AudioEffectsSettings
import moe.ouom.neriplayer.data.model.playback.effects.AudioEffectsSettingsCodec
import moe.ouom.neriplayer.data.model.playback.effects.AudioOutputRoute
import moe.ouom.neriplayer.data.model.playback.effects.normalized
import moe.ouom.neriplayer.data.model.playback.effects.resolveDsp
import moe.ouom.neriplayer.data.model.playback.normalizePlaybackPitch
import moe.ouom.neriplayer.data.model.playback.normalizePlaybackSpeed

/**
 * 音效与倍速的统一状态容器（对应 NeriPlayer 的 PlayerManager + AudioEffectsOwner + PlaybackSoundOwner）。
 *
 *  - 设置：AudioEffectsSettings（NeriPlayer 原样模型）持久化到 SharedPreferences
 *  - 音效：每次设置变化都 resolveDsp() 生成 104 个 float 的 native 参数并发布到 AudioEffectsRuntimeState
 *  - 倍速：把 speed / pitch 直接下发给 ExoPlayer 的 PlaybackParameters（Media3 Sonic 变速变调）
 */
class EffectsController private constructor(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _settings = MutableStateFlow(loadSettings())
    val settings: StateFlow<AudioEffectsSettings> = _settings.asStateFlow()

    private val _route = MutableStateFlow(AudioOutputRoute.SPEAKER)
    val route: StateFlow<AudioOutputRoute> = _route.asStateFlow()

    private val _sound = MutableStateFlow(PlaybackSoundState())
    val sound: StateFlow<PlaybackSoundState> = _sound.asStateFlow()

    val stats: StateFlow<AudioEffectsRuntimeStats> get() = AudioEffectsRuntimeState.stats

    private var player: ExoPlayer? = null
    private var persistJob: Job? = null
    private var temporarySpeedActive = false
    private var temporarySpeedBase: PlaybackSoundState? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) = refreshRoute()
        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) = refreshRoute()
    }

    init {
        _route.value = detectRoute()
        publishDsp(_settings.value)
        runCatching {
            val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            audioManager.registerAudioDeviceCallback(deviceCallback, mainHandler)
        }
    }

    // ---------------------------------------------------------------- 设置

    fun update(transform: (AudioEffectsSettings) -> AudioEffectsSettings) {
        val next = transform(_settings.value).normalized()
        if (next == _settings.value) return
        _settings.value = next
        publishDsp(next)
        schedulePersist()
    }

    // ---------------------------------------------------------------- 倍速 / 音调

    fun attachPlayer(exoPlayer: ExoPlayer) {
        player = exoPlayer
        val s = _settings.value
        val state = if (s.speedEnabled) {
            val speed = normalizePlaybackSpeed(s.storedSpeed)
            val pitch = if (s.speedPitchLinked) {
                speed.coerceIn(MIN_PLAYBACK_PITCH, MAX_PLAYBACK_PITCH)
            } else {
                normalizePlaybackPitch(s.storedPitch)
            }
            PlaybackSoundState(speed = speed, pitch = pitch)
        } else {
            PlaybackSoundState()
        }
        applySound(state)
    }

    fun detachPlayer(exoPlayer: ExoPlayer?) {
        if (player === exoPlayer) {
            player = null
            temporarySpeedActive = false
            temporarySpeedBase = null
        }
    }

    /**
     * 长按倍速：临时把播放速度切到 multiplier（不改持久化设置、不覆盖用户原本的倍速/音调），
     * 松手后调用 restoreTemporarySpeed() 恢复原状态。
     */
    fun startTemporarySpeed(multiplier: Float = 2.0f) {
        if (temporarySpeedActive) return
        val base = _sound.value
        temporarySpeedBase = base
        temporarySpeedActive = true
        val speed = normalizePlaybackSpeed(multiplier)
        val pitch = if (_settings.value.speedPitchLinked) {
            speed.coerceIn(MIN_PLAYBACK_PITCH, MAX_PLAYBACK_PITCH)
        } else {
            base.pitch
        }
        applySound(PlaybackSoundState(speed = speed, pitch = pitch))
    }

    fun restoreTemporarySpeed() {
        val base = temporarySpeedBase ?: return
        temporarySpeedActive = false
        temporarySpeedBase = null
        applySound(base)
    }

    /** 与 NeriPlayer AudioEffectsEditor.speed 相同：联动时音调跟随倍速（唱片效果） */
    fun changeSpeed(rawSpeed: Float, linked: Boolean) {
        if (temporarySpeedActive) restoreTemporarySpeed()
        val speed = normalizePlaybackSpeed(rawSpeed)
        val pitch = if (linked) {
            speed.coerceIn(MIN_PLAYBACK_PITCH, MAX_PLAYBACK_PITCH)
        } else {
            _sound.value.pitch
        }
        applySound(PlaybackSoundState(speed = speed, pitch = pitch))
        update { it.copy(storedSpeed = speed, storedPitch = pitch) }
    }

    fun setPitch(rawPitch: Float) {
        val pitch = normalizePlaybackPitch(rawPitch)
        applySound(_sound.value.copy(pitch = pitch))
        update { it.copy(storedPitch = pitch) }
    }

    fun resetSpeedAndPitch() {
        if (temporarySpeedActive) {
            temporarySpeedActive = false
            temporarySpeedBase = null
        }
        update { it.copy(storedSpeed = DEFAULT_PLAYBACK_SPEED, storedPitch = DEFAULT_PLAYBACK_PITCH) }
        applySound(PlaybackSoundState())
    }

    /** 关闭「倍速」分区：恢复 1.0x 原速，但保留之前调好的数值 */
    fun setSpeedSectionEnabled(enabled: Boolean) {
        val current = _settings.value
        if (current.speedEnabled == enabled) return
        if (enabled) {
            val speed = normalizePlaybackSpeed(current.storedSpeed)
            val pitch = if (current.speedPitchLinked) {
                speed.coerceIn(MIN_PLAYBACK_PITCH, MAX_PLAYBACK_PITCH)
            } else {
                normalizePlaybackPitch(current.storedPitch)
            }
            update { it.copy(speedEnabled = true) }
            applySound(PlaybackSoundState(speed = speed, pitch = pitch))
        } else {
            val applied = _sound.value
            update { it.copy(speedEnabled = false, storedSpeed = applied.speed, storedPitch = applied.pitch) }
            applySound(PlaybackSoundState())
        }
    }

    private fun applySound(state: PlaybackSoundState) {
        _sound.value = state
        val exo = player ?: return
        runCatching {
            exo.playbackParameters = PlaybackParameters(state.speed, state.pitch)
        }
    }

    // ---------------------------------------------------------------- DSP 发布

    private fun refreshRoute() {
        val next = detectRoute()
        if (next != _route.value) {
            _route.value = next
            publishDsp(_settings.value)
        }
    }

    private fun publishDsp(settings: AudioEffectsSettings) {
        val route = _route.value
        val resolution = settings.resolveDsp(AudioEffectsRuntimeContext(route = route))
        AudioEffectsRuntimeState.publish(resolution, usbNativeAllowed = true, route = route)
    }

    private fun detectRoute(): AudioOutputRoute {
        val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val devices = runCatching { audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS) }.getOrDefault(emptyArray())
        var wired = false
        var bluetooth = false
        var usb = false
        var hdmi = false
        for (device in devices) {
            when (device.type) {
                AudioDeviceInfo.TYPE_USB_DEVICE,
                AudioDeviceInfo.TYPE_USB_HEADSET,
                AudioDeviceInfo.TYPE_USB_ACCESSORY -> usb = true

                AudioDeviceInfo.TYPE_HDMI,
                AudioDeviceInfo.TYPE_HDMI_ARC,
                AudioDeviceInfo.TYPE_HDMI_EARC -> hdmi = true

                AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
                AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
                AudioDeviceInfo.TYPE_BLE_HEADSET,
                AudioDeviceInfo.TYPE_BLE_SPEAKER,
                AudioDeviceInfo.TYPE_BLE_BROADCAST -> bluetooth = true

                AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
                AudioDeviceInfo.TYPE_WIRED_HEADSET,
                AudioDeviceInfo.TYPE_LINE_ANALOG,
                AudioDeviceInfo.TYPE_LINE_DIGITAL,
                AudioDeviceInfo.TYPE_AUX_LINE -> wired = true
            }
        }
        return when {
            usb -> AudioOutputRoute.USB
            hdmi -> AudioOutputRoute.HDMI
            bluetooth -> AudioOutputRoute.BLUETOOTH
            wired -> AudioOutputRoute.WIRED
            else -> AudioOutputRoute.SPEAKER
        }
    }

    // ---------------------------------------------------------------- 持久化

    private fun loadSettings(): AudioEffectsSettings =
        AudioEffectsSettingsCodec.decodeOrNull(prefs.getString(KEY_SETTINGS, null)) ?: AudioEffectsSettings()

    private fun schedulePersist() {
        persistJob?.cancel()
        persistJob = scope.launch {
            delay(300)
            prefs.edit().putString(KEY_SETTINGS, AudioEffectsSettingsCodec.encode(_settings.value)).apply()
        }
    }

    companion object {
        private const val PREFS_NAME = "neri_video_effects"
        private const val KEY_SETTINGS = "audio_effects_settings_v2"

        @Volatile
        private var instance: EffectsController? = null

        fun get(context: Context): EffectsController =
            instance ?: synchronized(this) {
                instance ?: EffectsController(context.applicationContext).also { instance = it }
            }
    }
}