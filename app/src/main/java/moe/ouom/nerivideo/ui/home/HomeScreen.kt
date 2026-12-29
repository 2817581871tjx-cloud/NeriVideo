package moe.ouom.nerivideo.ui.home

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.LruCache
import android.util.Size
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import moe.ouom.neriplayer.data.model.playback.effects.profileFor
import moe.ouom.nerivideo.R
import moe.ouom.nerivideo.data.VideoItem
import moe.ouom.nerivideo.data.VideoRepository
import moe.ouom.nerivideo.effects.EffectsController
import moe.ouom.nerivideo.ui.components.NeriCard
import moe.ouom.nerivideo.ui.components.Note
import moe.ouom.nerivideo.ui.components.SectionIntro
import moe.ouom.nerivideo.ui.components.SmallActionButton
import org.json.JSONArray
import org.json.JSONObject

/** 首页：本地视频库（MediaStore）+ 最近播放 + 打开文件 + 权限引导 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    controller: EffectsController,
    onOpenVideo: (VideoItem, List<VideoItem>) -> Unit,
    onOpenDocument: (Uri) -> Unit,
    onOpenEffectsDirectly: () -> Unit,
    onOpenPlaybackSettings: () -> Unit,
) {
    val context = LocalContext.current
    val settings by controller.settings.collectAsStateWithLifecycle()
    val route by controller.route.collectAsStateWithLifecycle()
    val profile = remember(route, settings) { settings.profileFor(route) }
    val permission = remember { mutableStateOf(hasVideoPermission(context)) }
    var query by rememberSaveable { mutableStateOf("") }
    var videos by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var refreshTick by remember { mutableIntStateOf(0) }
    var recent by remember { mutableStateOf(RecentStore.load(context)) }
    var showSettingsHub by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        permission.value = granted || hasVideoPermission(context)
        refreshTick++
        if (!granted && !hasVideoPermission(context)) {
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
        }
    }
    val documentLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            onOpenDocument(uri)
        }
    }

    // 回到前台（例如授权后返回、或从播放器返回）时刷新列表与最近记录
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                permission.value = hasVideoPermission(context)
                recent = RecentStore.load(context)
                refreshTick++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(refreshTick, permission.value) {
        loading = true
        videos = withContext(Dispatchers.IO) {
            if (hasVideoPermission(context)) VideoRepository.queryVideos(context) else emptyList()
        }
        loading = false
    }

    val filtered = remember(videos, query) {
        if (query.isBlank()) videos else videos.filter {
            it.title.contains(query.trim(), ignoreCase = true) || it.fileName.contains(query.trim(), ignoreCase = true)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
    ) {
        // 标题行
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 10.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = stringResource(R.string.home_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            // v1.3.0：打开文件 / 音效与倍速 / 播放设置统一收进一个「设置」入口
            IconButton(onClick = { showSettingsHub = true }) {
                Icon(Icons.Filled.Settings, contentDescription = "设置", tint = MaterialTheme.colorScheme.onSurface)
            }
        }

        // 音效状态条
        NeriCard {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(8.dp)
                        .clip(RoundedCornerShape(50))
                        .background(if (profile.enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline),
                )
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (profile.enabled) stringResource(R.string.home_effect_on) else stringResource(R.string.home_effect_off),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.settings_audio_effects_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        // 搜索
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            singleLine = true,
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            placeholder = { Text(stringResource(R.string.home_search_hint)) },
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        )

        if (!permission.value && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            NeriCard {
                SectionIntro(
                    title = stringResource(R.string.home_permission_title),
                    description = stringResource(R.string.home_permission_desc),
                )
                Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), horizontalArrangement = Arrangement.End) {
                    SmallActionButton(text = stringResource(R.string.home_permission_grant), onClick = {
                        permissionLauncher.launch(videoPermission())
                    })
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(top = 4.dp, bottom = 28.dp),
        ) {
            if (recent.isNotEmpty()) {
                item(key = "recent_title") {
                    Text(
                        text = stringResource(R.string.home_recent),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                    )
                }
                items(recent, key = { "recent_${it.uri}" }) { item ->
                    VideoRow(item = item, onClick = { onOpenVideo(item, recent) })
                }
                item(key = "all_title") {
                    Text(
                        text = stringResource(R.string.home_video_count, videos.size),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 6.dp),
                    )
                }
            }
            when {
                loading && videos.isEmpty() && permission.value -> item(key = "loading") {
                    Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                }
                filtered.isEmpty() -> item(key = "empty") {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 36.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = stringResource(R.string.home_empty_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(Modifier.height(6.dp))
                        Note(stringResource(R.string.home_empty_desc))
                        Spacer(Modifier.height(10.dp))
                        SmallActionButton(text = stringResource(R.string.home_open_file), onClick = {
                            runCatching { documentLauncher.launch(arrayOf("video/*", "application/octet-stream")) }
                        })
                    }
                }
                else -> items(filtered, key = { it.uri.toString() }) { item ->
                    VideoRow(item = item, onClick = { onOpenVideo(item, filtered) })
                }
            }
        }
    }

    if (showSettingsHub) {
        ModalBottomSheet(
            onDismissRequest = { showSettingsHub = false },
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
                    text = "设置",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                )
                SettingsHubRow(
                    title = "打开文件",
                    subtitle = "选择本地视频文件播放",
                ) {
                    showSettingsHub = false
                    runCatching { documentLauncher.launch(arrayOf("video/*", "application/octet-stream")) }
                }
                SettingsHubRow(
                    title = "音效与倍速",
                    subtitle = "当前" + (if (profile.enabled) "已开启" else "未开启") + " · 均衡器、空间音效、扬声器优化、倍速与变调",
                ) {
                    showSettingsHub = false
                    onOpenEffectsDirectly()
                }
                SettingsHubRow(
                    title = "播放、字幕与性能",
                    subtitle = "HDR 校准、字幕样式、音画同步、解码与性能功耗",
                ) {
                    showSettingsHub = false
                    onOpenPlaybackSettings()
                }
            }
        }
    }
}

@Composable
private fun SettingsHubRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        Text(
            text = "›",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 10.dp),
        )
    }
}

@Composable
private fun VideoRow(item: VideoItem, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        VideoThumbnail(item)
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = listOf(item.durationLabel, item.resolutionLabel, item.extension.uppercase(), item.sizeLabel)
                    .filter { it.isNotBlank() }
                    .joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun VideoThumbnail(item: VideoItem) {
    val context = LocalContext.current
    val bitmap by produceState<ImageBitmap?>(initialValue = ThumbnailCache.get(item.uri.toString()), item.uri) {
        if (value == null) {
            value = withContext(Dispatchers.IO) { loadThumbnail(context, item.uri) }
            value?.let { ThumbnailCache.put(item.uri.toString(), it) }
        }
    }
    Box(
        modifier = Modifier
            .width(112.dp)
            .height(63.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        contentAlignment = Alignment.Center,
    ) {
        val image = bitmap
        if (image != null) {
            Image(bitmap = image, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(
            text = item.durationLabel,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(4.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(Color.Black.copy(alpha = 0.62f))
                .padding(horizontal = 4.dp, vertical = 1.dp),
        )
    }
}

private object ThumbnailCache {
    private val cache = LruCache<String, ImageBitmap>(80)
    fun get(key: String): ImageBitmap? = cache.get(key)
    fun put(key: String, value: ImageBitmap) { cache.put(key, value) }
    fun clear() = cache.evictAll()
}

private fun loadThumbnail(context: Context, uri: Uri): ImageBitmap? = runCatching {
    val bitmap: Bitmap? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        context.contentResolver.loadThumbnail(uri, Size(320, 180), null)
    } else {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            retriever.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: retriever.frameAtTime
        } finally {
            retriever.release()
        }
    }
    bitmap?.asImageBitmap()
}.getOrNull()

private fun videoPermission(): String =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) Manifest.permission.READ_MEDIA_VIDEO else Manifest.permission.READ_EXTERNAL_STORAGE

private fun hasVideoPermission(context: Context): Boolean =
    context.checkSelfPermission(videoPermission()) == PackageManager.PERMISSION_GRANTED

/** 「最近播放」本地持久化（JSON，最多 20 条） */
object RecentStore {
    private const val PREFS = "neri_video_recent"
    private const val KEY = "items"
    private const val LIMIT = 20

    @Synchronized
    fun load(context: Context): List<VideoItem> {
        val raw = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { index ->
                val obj = array.optJSONObject(index) ?: return@mapNotNull null
                val uri = obj.optString("uri").takeIf { it.isNotBlank() } ?: return@mapNotNull null
                VideoItem(
                    uri = Uri.parse(uri),
                    title = obj.optString("title"),
                    fileName = obj.optString("fileName"),
                    durationMs = obj.optLong("durationMs"),
                    sizeBytes = obj.optLong("sizeBytes"),
                    width = obj.optInt("width"),
                    height = obj.optInt("height"),
                    mimeType = obj.optString("mimeType").takeIf { it.isNotBlank() },
                )
            }
        }.getOrDefault(emptyList())
    }

    @Synchronized
    fun add(context: Context, item: VideoItem) {
        val current = load(context).filterNot { it.uri == item.uri }
        val next = (listOf(item) + current).take(LIMIT)
        val array = JSONArray()
        next.forEach { v ->
            array.put(JSONObject().apply {
                put("uri", v.uri.toString())
                put("title", v.title)
                put("fileName", v.fileName)
                put("durationMs", v.durationMs)
                put("sizeBytes", v.sizeBytes)
                put("width", v.width)
                put("height", v.height)
                put("mimeType", v.mimeType ?: "")
            })
        }
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, array.toString()).apply()
    }
}
