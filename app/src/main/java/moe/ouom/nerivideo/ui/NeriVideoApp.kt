package moe.ouom.nerivideo.ui

import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.activity.compose.BackHandler
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import moe.ouom.nerivideo.data.VideoItem
import moe.ouom.nerivideo.data.VideoRepository
import moe.ouom.nerivideo.diagnostics.DiagnosticLog
import moe.ouom.nerivideo.effects.EffectsController
import moe.ouom.nerivideo.ui.effects.EffectsSettingsScreen
import moe.ouom.nerivideo.ui.home.HomeScreen
import moe.ouom.nerivideo.ui.home.RecentStore
import moe.ouom.nerivideo.ui.player.PlayerScreen
import moe.ouom.nerivideo.ui.settings.PlaybackSettingsScreen

/** 外部 Intent（ACTION_VIEW）或「打开文件」传入的待解析 Uri */
object IntentRouter {
    val pendingUri = MutableStateFlow<Uri?>(null)

    fun submit(uri: Uri?) {
        if (uri != null) pendingUri.value = uri
    }
}

sealed interface AppScreen {
    data object Home : AppScreen
    data class Player(val item: VideoItem, val playlist: List<VideoItem>) : AppScreen
}

/** 跨 Activity 重建保留的页面状态 */
internal object PlayerSession {
    val screenState = mutableStateOf<AppScreen>(AppScreen.Home)
    val settingsOverPlayer = mutableStateOf(false)
    val settingsOverHome = mutableStateOf(false)
    val playbackOverPlayer = mutableStateOf(false)
    val playbackOverHome = mutableStateOf(false)
}

@Composable
fun NeriVideoApp() {
    val context = LocalContext.current
    val controller = remember { EffectsController.get(context) }
    val screen by PlayerSession.screenState
    val settingsOverPlayer by PlayerSession.settingsOverPlayer
    val settingsOverHome by PlayerSession.settingsOverHome
    val playbackOverPlayer by PlayerSession.playbackOverPlayer
    val playbackOverHome by PlayerSession.playbackOverHome
    val pendingUri by IntentRouter.pendingUri.collectAsStateWithLifecycle()
    var resolving by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        DiagnosticLog.log(context, "APP", "应用启动 · ${DiagnosticLog.deviceSummary(context)}")
    }

    // 解析「打开文件」或外部播放请求
    LaunchedEffect(pendingUri) {
        val uri = pendingUri ?: return@LaunchedEffect
        IntentRouter.pendingUri.value = null
        resolving = true
        DiagnosticLog.log(context, "APP", "收到外部播放请求 uri=$uri")
        val item = withContext(Dispatchers.IO) {
            runCatching { VideoRepository.resolveDocument(context.applicationContext, uri) }.getOrNull()
        }
        resolving = false
        if (item != null) {
            DiagnosticLog.log(context, "APP", "外部播放文件解析成功 title=${item.title} fileName=${item.fileName} size=${item.sizeBytes} duration=${item.durationMs}")
            RecentStore.add(context, item)
            PlayerSession.settingsOverPlayer.value = false
            PlayerSession.settingsOverHome.value = false
            PlayerSession.playbackOverPlayer.value = false
            PlayerSession.playbackOverHome.value = false
            PlayerSession.screenState.value = AppScreen.Player(item, listOf(item))
        } else {
            DiagnosticLog.logError(context, "APP", "无法读取外部播放文件 uri=$uri")
            Toast.makeText(context, "无法读取这个文件", Toast.LENGTH_SHORT).show()
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        when (val current = screen) {
            AppScreen.Home -> HomeScreen(
                controller = controller,
                onOpenVideo = { item, playlist ->
                    DiagnosticLog.log(context, "APP", "打开视频 title=${item.title} fileName=${item.fileName} playlist=${playlist.size}")
                    RecentStore.add(context, item)
                    PlayerSession.screenState.value = AppScreen.Player(item, playlist)
                },
                onOpenDocument = { uri -> IntentRouter.pendingUri.value = uri },
                onOpenEffectsDirectly = { PlayerSession.settingsOverHome.value = true },
                onOpenPlaybackSettings = { PlayerSession.playbackOverHome.value = true },
            )

            is AppScreen.Player -> PlayerScreen(
                item = current.item,
                playlist = current.playlist,
                controller = controller,
                onBack = {
                    PlayerSession.settingsOverPlayer.value = false
                    PlayerSession.playbackOverPlayer.value = false
                    PlayerSession.screenState.value = AppScreen.Home
                },
                onOpenSettings = { PlayerSession.settingsOverPlayer.value = true },
                onOpenPlaybackSettings = { PlayerSession.playbackOverPlayer.value = true },
                onOpenVideo = { next, playlist ->
                    RecentStore.add(context, next)
                    PlayerSession.screenState.value = AppScreen.Player(next, playlist)
                },
            )
        }

        // 从首页进入「音效与倍速」
        if (settingsOverHome && screen is AppScreen.Home) {
            BackHandler { PlayerSession.settingsOverHome.value = false }
            Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                Box(Modifier.statusBarsPadding()) {
                    EffectsSettingsScreen(controller = controller, onBack = { PlayerSession.settingsOverHome.value = false })
                }
            }
        }

        // 从播放器进入「音效与倍速」：叠在播放器之上，视频继续播放，调节实时可听
        if (settingsOverPlayer && screen is AppScreen.Player) {
            BackHandler { PlayerSession.settingsOverPlayer.value = false }
            Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                Box(Modifier.statusBarsPadding()) {
                    EffectsSettingsScreen(controller = controller, onBack = { PlayerSession.settingsOverPlayer.value = false })
                }
            }
        }

        // 从首页进入「播放、字幕与性能」
        if (playbackOverHome && screen is AppScreen.Home) {
            BackHandler { PlayerSession.playbackOverHome.value = false }
            Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                Box(Modifier.statusBarsPadding()) {
                    PlaybackSettingsScreen(onBack = { PlayerSession.playbackOverHome.value = false })
                }
            }
        }

        // 从播放器进入「播放、字幕与性能」：叠在播放器之上，HDR 校准 / 字幕样式实时生效
        if (playbackOverPlayer && screen is AppScreen.Player) {
            BackHandler { PlayerSession.playbackOverPlayer.value = false }
            Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                Box(Modifier.statusBarsPadding()) {
                    PlaybackSettingsScreen(onBack = { PlayerSession.playbackOverPlayer.value = false })
                }
            }
        }

        if (resolving) {
            Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.4f)), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}