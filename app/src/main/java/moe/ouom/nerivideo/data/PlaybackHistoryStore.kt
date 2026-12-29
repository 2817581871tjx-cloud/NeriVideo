package moe.ouom.nerivideo.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.Executors

data class PlaybackProgress(
    val positionMs: Long,
    val durationMs: Long,
    val updatedAtMs: Long,
)

data class SavedSubtitle(
    val filePath: String,
    val displayName: String,
)

/**
 * 播放记录与外挂字幕记忆：
 *  - positions：按视频 Uri 记录上次观看位置（position / duration / 更新时间）；
 *  - subtitles：按视频 Uri 记录上次选择的外挂字幕。真实字幕文件会被复制到应用私有目录
 *    （filesDir/subtitles/<videoHash>/<原文件名>），重启后不依赖 SAF 临时授权也能自动重新加载。
 */
object PlaybackHistoryStore {

    private const val PREFS = "neri_video_history"
    private const val KEY_POSITIONS = "positions"
    private const val KEY_SUBTITLES = "subtitles"

    private const val MIN_SAVE_MS = 1_500L
    private const val END_MARGIN_MS = 5_000L
    private const val MAX_POSITION_ENTRIES = 300
    private const val MAX_SUBTITLE_BYTES = 300L * 1024 * 1024

    /** 进度写入放到后台单线程执行，避免在 onStop / 暂停回调里占用主线程做 SharedPreferences 读写 */
    private val ioExecutor = Executors.newSingleThreadExecutor()

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun readObject(context: Context, key: String): JSONObject = runCatching {
        JSONObject(prefs(context).getString(key, "{}") ?: "{}")
    }.getOrDefault(JSONObject())

    private fun writeObject(context: Context, key: String, obj: JSONObject) {
        prefs(context).edit().putString(key, obj.toString()).apply()
    }

    private fun sha1(text: String): String = try {
        MessageDigest.getInstance("SHA-1").digest(text.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
    } catch (_: Exception) {
        text.hashCode().toUInt().toString(16)
    }

    // ------------------------------------------------------------ 播放进度

    fun savePositionAsync(context: Context, videoUri: Uri, positionMs: Long, durationMs: Long) {
        val appContext = context.applicationContext
        runCatching {
            ioExecutor.execute { savePosition(appContext, videoUri, positionMs, durationMs) }
        }
    }

    @Synchronized
    fun savePosition(context: Context, videoUri: Uri, positionMs: Long, durationMs: Long) {
        val key = videoUri.toString()
        // 位置还没准备出来 / 刚切视频时的瞬时 0 值：不覆盖已有记录（清记录走 clearProgress 或播完/从头播放）
        if (positionMs < MIN_SAVE_MS) return
        val map = readObject(context, KEY_POSITIONS)
        val nearEnd = durationMs > 0 && durationMs - positionMs <= END_MARGIN_MS
        if (nearEnd) {
            map.remove(key)
        } else {
            map.put(key, JSONObject().apply {
                put("p", positionMs.coerceAtLeast(0L))
                put("d", durationMs.coerceAtLeast(0L))
                put("t", System.currentTimeMillis())
            })
            if (map.length() > MAX_POSITION_ENTRIES) {
                // 超出上限时，按更新时间淘汰最旧的一条
                val keys = map.keys().asSequence().toList()
                val oldest = keys.minByOrNull { k ->
                    map.optJSONObject(k)?.optLong("t", 0L) ?: 0L
                }
                if (oldest != null) map.remove(oldest)
            }
        }
        writeObject(context, KEY_POSITIONS, map)
    }

    @Synchronized
    fun getProgress(context: Context, videoUri: Uri): PlaybackProgress? {
        val obj = readObject(context, KEY_POSITIONS).optJSONObject(videoUri.toString()) ?: return null
        val position = obj.optLong("p", 0L)
        val duration = obj.optLong("d", 0L)
        val updated = obj.optLong("t", 0L)
        if (position < MIN_SAVE_MS) return null
        if (duration > 0 && duration - position <= END_MARGIN_MS) return null
        return PlaybackProgress(position, duration, updated)
    }

    @Synchronized
    fun clearProgress(context: Context, videoUri: Uri) {
        val map = readObject(context, KEY_POSITIONS)
        if (map.remove(videoUri.toString()) != null) {
            writeObject(context, KEY_POSITIONS, map)
        }
    }

    // ------------------------------------------------------------ 外挂字幕记忆

    @Synchronized
    fun saveSubtitle(context: Context, videoUri: Uri, subtitle: SavedSubtitle) {
        val map = readObject(context, KEY_SUBTITLES)
        map.put(videoUri.toString(), JSONObject().apply {
            put("path", subtitle.filePath)
            put("name", subtitle.displayName)
            put("t", System.currentTimeMillis())
        })
        writeObject(context, KEY_SUBTITLES, map)
    }

    @Synchronized
    fun getSubtitle(context: Context, videoUri: Uri): SavedSubtitle? {
        val obj = readObject(context, KEY_SUBTITLES).optJSONObject(videoUri.toString()) ?: return null
        val path = obj.optString("path")
        if (path.isBlank()) return null
        if (!File(path).exists()) {
            val map = readObject(context, KEY_SUBTITLES)
            map.remove(videoUri.toString())
            writeObject(context, KEY_SUBTITLES, map)
            return null
        }
        val name = obj.optString("name").takeIf { it.isNotBlank() } ?: File(path).name
        return SavedSubtitle(filePath = path, displayName = name)
    }

    @Synchronized
    fun clearSubtitle(context: Context, videoUri: Uri) {
        val map = readObject(context, KEY_SUBTITLES)
        val old = map.remove(videoUri.toString())
        writeObject(context, KEY_SUBTITLES, map)
        val path = (old as? JSONObject)?.optString("path").orEmpty()
        if (path.isNotBlank()) {
            val filesDir = context.applicationContext.filesDir.canonicalPath
            runCatching { File(path).canonicalPath.startsWith(filesDir) && File(path).delete() }
        }
    }

    /** 把用户选择的外挂字幕复制到应用私有目录，返回持久化后的文件 */
    @Throws(IOException::class)
    fun importSubtitleFile(context: Context, videoUri: Uri, sourceUri: Uri, displayName: String): File {
        val resolver = context.contentResolver
        val cleanName = displayName.substringAfterLast('/').substringAfterLast('\\')
            .replace(Regex("[^\\w\\u4e00-\\u9fa5.-]"), "_")
            .take(80)
            .ifBlank { "subtitle.srt" }
        val dir = File(context.applicationContext.filesDir, "subtitles/${sha1(videoUri.toString())}")
        if (!dir.exists() && !dir.mkdirs()) throw IOException("无法创建字幕目录")
        // 换字幕时清掉该视频上一次的字幕副本，避免残留
        runCatching { dir.listFiles()?.forEach { it.delete() } }
        val outFile = File(dir, cleanName)
        val tmpFile = File(dir, "$cleanName.tmp")
        // 流式复制：PGS .sup 常见 30–100MB，不能 readBytes() 整包进内存，也不设 8MB 限制
        var total = 0L
        resolver.openInputStream(sourceUri)?.use { input ->
            tmpFile.outputStream().use { output ->
                val buf = ByteArray(64 * 1024)
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    total += n
                    if (total > MAX_SUBTITLE_BYTES) {
                        tmpFile.delete()
                        throw IOException("字幕文件过大（超过 300MB）")
                    }
                    output.write(buf, 0, n)
                }
            }
        } ?: throw IOException("无法读取字幕文件")
        if (total == 0L) {
            tmpFile.delete()
            throw IOException("字幕文件为空")
        }
        if (outFile.exists()) outFile.delete()
        if (!tmpFile.renameTo(outFile)) {
            tmpFile.copyTo(outFile, overwrite = true)
            tmpFile.delete()
        }
        return outFile
    }

    /** 从 SAF Uri 解析显示名称（含扩展名） */
    fun resolveDisplayName(context: Context, uri: Uri): String = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index >= 0) cursor.getString(index) else null
            } else null
        }
    }.getOrNull()?.takeIf { it.isNotBlank() }
        ?: uri.lastPathSegment?.substringAfterLast('/')
        ?: "外挂字幕"
}