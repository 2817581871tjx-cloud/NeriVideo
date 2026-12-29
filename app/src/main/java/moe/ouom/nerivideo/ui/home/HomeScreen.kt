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
import android.widget.Toast
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import moe.ouom.neriplayer.data.model.playback.effects.profileFor
import moe.ouom.nerivideo.R
import moe.ouom.nerivideo.data.VideoFolder
import moe.ouom.nerivideo.data.VideoItem
import moe.ouom.nerivideo.data.VideoRepository
import moe.ouom.nerivideo.diagnostics.DiagnosticLog
import moe.ouom.nerivideo.effects.EffectsController
import moe.ouom.nerivideo.ui.components.NeriCard
import moe.ouom.nerivideo.ui.components.Note
import moe.ouom.nerivideo.ui.components.SectionIntro
import moe.ouom.nerivideo.ui.components.SmallActionButton
import moe.ouom.nerivideo.ui.components.SwitchRow
import org.json.JSONArray
import org.json.JSONObject

/** 首页：按文件夹展示本地视频库（MediaStore bucket），点进文件夹后再选视频 */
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
    var showSearch by rememberSaveable { mutableStateOf(false) }
    var gridMode by rememberSaveable { mutableStateOf(false) }
    var folders by remember { mutableStateOf<List<VideoFolder>>(emptyList()) }
    var selectedFolderId by rememberSaveable { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(true) }
    var refreshTick by remember { mutableIntStateOf(0) }
    var showSettingsHub by remember { mutableStateOf(false) }
    var diagEnabled by remember { mutableStateOf(DiagnosticLog.isEnabled(context)) }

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

    // 回到前台（例如授权后返回、或从播放器返回）时刷新文件夹与视频列表
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                permission.value = hasVideoPermission(context)
                refreshTick++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(refreshTick, permission.value) {
        loading = true
        folders = withContext(Dispatchers.IO) {
            if (hasVideoPermission(context)) VideoRepository.queryFolders(context) else emptyList()
        }
        loading = false
    }

    val selectedFolder = selectedFolderId?.let { id -> folders.firstOrNull { it.bucketId == id } }
    val trimmedQuery = query.trim()
    val filteredFolders = remember(folders, trimmedQuery) {
        if (trimmedQuery.isBlank()) folders
        else folders.filter { folder ->
            folder.name.contains(trimmedQuery, ignoreCase = true) ||
                folder.videos.any { it.title.contains(trimmedQuery, ignoreCase = true) || it.fileName.contains(trimmedQuery, ignoreCase = true) }
        }
    }
    val folderVideos = remember(selectedFolder, trimmedQuery) {
        val all = selectedFolder?.videos.orEmpty()
        if (trimmedQuery.isBlank()) all
        else all.filter { it.title.contains(trimmedQuery, ignoreCase = true) || it.fileName.contains(trimmedQuery, ignoreCase = true) }
    }

    BackHandler(enabled = selectedFolder != null) {
        selectedFolderId = null
        query = ""
        showSearch = false
    }

    val launchDocumentPicker = {
        runCatching { documentLauncher.launch(arrayOf("video/*", "application/octet-stream")) }
        Unit
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 顶部标题栏：文件夹 / 返回文件夹名 + 搜索、视图切换、设置
            if (selectedFolder == null) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 6.dp, top = 8.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.home_folders_title),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = {
                        showSearch = !showSearch
                        if (!showSearch) query = ""
                    }) {
                        Icon(Icons.Filled.Search, contentDescription = stringResource(R.string.home_search_hint), tint = MaterialTheme.colorScheme.onSurface)
                    }
                    IconButton(onClick = { gridMode = !gridMode }) {
                        Icon(
                            imageVector = if (gridMode) Icons.Filled.ViewList else Icons.Filled.GridView,
                            contentDescription = stringResource(if (gridMode) R.string.home_view_list else R.string.home_view_grid),
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    IconButton(onClick = { showSettingsHub = true }) {
                        Icon(Icons.Filled.Settings, contentDescription = "设置", tint = MaterialTheme.colorScheme.onSurface)
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 6.dp, top = 6.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = {
                        selectedFolderId = null
                        query = ""
                        showSearch = false
                    }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.home_back), tint = MaterialTheme.colorScheme.onSurface)
                    }
                    Column(modifier = Modifier.weight(1f).padding(start = 2.dp)) {
                        Text(
                            text = selectedFolder.name,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = stringResource(R.string.home_folder_count, selectedFolder.count),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = {
                        showSearch = !showSearch
                        if (!showSearch) query = ""
                    }) {
                        Icon(Icons.Filled.Search, contentDescription = stringResource(R.string.home_search_hint), tint = MaterialTheme.colorScheme.onSurface)
                    }
                    IconButton(onClick = { showSettingsHub = true }) {
                        Icon(Icons.Filled.Settings, contentDescription = "设置", tint = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }

            // 搜索框（点击顶部搜索图标后展开）
            if (showSearch) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = if (query.isNotEmpty()) {
                        {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = "清除")
                            }
                        }
                    } else null,
                    placeholder = {
                        Text(stringResource(if (selectedFolder == null) R.string.home_search_folder_hint else R.string.home_search_video_hint))
                    },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                )
            }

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

            when {
                loading && folders.isEmpty() && permission.value -> {
                    Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                }

                selectedFolder == null -> {
                    if (filteredFolders.isEmpty()) {
                        Column(
                            modifier = Modifier.fillMaxWidth().weight(1f).padding(horizontal = 32.dp, vertical = 36.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = stringResource(R.string.home_folder_empty_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(Modifier.height(6.dp))
                            Note(stringResource(R.string.home_folder_empty_desc))
                            Spacer(Modifier.height(10.dp))
                            SmallActionButton(text = stringResource(R.string.home_open_file), onClick = launchDocumentPicker)
                        }
                    } else if (gridMode) {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            modifier = Modifier.fillMaxWidth().weight(1f),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                                start = 12.dp, end = 12.dp, top = 8.dp, bottom = 96.dp,
                            ),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(count = filteredFolders.size, key = { filteredFolders[it].bucketId }) { index ->
                                FolderGridCard(folder = filteredFolders[index]) {
                                    selectedFolderId = filteredFolders[index].bucketId
                                    query = ""
                                    showSearch = false
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxWidth().weight(1f),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(top = 6.dp, bottom = 96.dp),
                        ) {
                            items(count = filteredFolders.size, key = { filteredFolders[it].bucketId }) { index ->
                                val folder = filteredFolders[index]
                                FolderRow(folder = folder) {
                                    selectedFolderId = folder.bucketId
                                    query = ""
                                    showSearch = false
                                }
                            }
                        }
                    }
                }

                else -> {
                    if (folderVideos.isEmpty()) {
                        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                            Note(stringResource(R.string.home_folder_no_match))
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxWidth().weight(1f),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(top = 4.dp, bottom = 96.dp),
                        ) {
                            items(count = folderVideos.size, key = { folderVideos[it].uri.toString() }) { index ->
                                val item = folderVideos[index]
                                VideoRow(item = item, onClick = { onOpenVideo(item, folderVideos) })
                            }
                        }
                    }
                }
            }
        }

        // 右下角播放按钮：直接选择本地视频文件播放
        FloatingActionButton(
            onClick = launchDocumentPicker,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 20.dp, bottom = 20.dp),
            shape = CircleShape,
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
        ) {
            Icon(Icons.Filled.PlayArrow, contentDescription = stringResource(R.string.home_open_file_desc))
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
                    launchDocumentPicker()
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
                SwitchRow(
                    title = "诊断日志",
                    description = "手动开关，默认关闭。开启后记录播放事件、解码器、轨道与错误堆栈，复现「突然无法播放」后回来分享日志",
                    checked = diagEnabled,
                    onCheckedChange = { enabled ->
                        diagEnabled = enabled
                        DiagnosticLog.setEnabled(context, enabled)
                        Toast.makeText(context, if (enabled) "诊断日志已开启" else "诊断日志已关闭", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
                SettingsHubRow(
                    title = "分享诊断日志",
                    subtitle = if (diagEnabled) "正在记录中 · 导出并分享日志文件" else "未开启记录，将导出已有日志或生成占位说明",
                ) {
                    runCatching { DiagnosticLog.share(context) }
                        .onFailure { Toast.makeText(context, "分享失败：${it.message ?: "无法创建日志文件"}", Toast.LENGTH_SHORT).show() }
                }
            }
        }
    }
}

@Composable
private fun FolderRow(folder: VideoFolder, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Filled.Folder,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
            modifier = Modifier.size(58.dp),
        )
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = folder.name,
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 20.sp, lineHeight = 26.sp),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = stringResource(R.string.home_folder_count, folder.count),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun FolderGridCard(folder: VideoFolder, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = Icons.Filled.Folder,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
            modifier = Modifier.size(62.dp),
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = folder.name,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = stringResource(R.string.home_folder_count, folder.count),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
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