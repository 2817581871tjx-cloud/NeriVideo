package moe.ouom.nerivideo.data

import android.content.ContentUris
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.MediaStore
import android.provider.OpenableColumns

/** 本地视频库：MediaStore 扫描（按文件夹聚合）+ SAF / Intent 传入的单个文件解析 */
object VideoRepository {

    private val projections = arrayOf(
        MediaStore.Video.Media._ID,
        MediaStore.Video.Media.DISPLAY_NAME,
        MediaStore.Video.Media.DURATION,
        MediaStore.Video.Media.SIZE,
        MediaStore.Video.Media.DATE_ADDED,
        MediaStore.Video.Media.WIDTH,
        MediaStore.Video.Media.HEIGHT,
        MediaStore.Video.Media.MIME_TYPE,
        MediaStore.Video.Media.BUCKET_ID,
        MediaStore.Video.Media.BUCKET_DISPLAY_NAME,
    )

    private data class Entry(val item: VideoItem, val bucketId: String, val bucketName: String)

    private fun queryEntries(context: Context): List<Entry> {
        val result = ArrayList<Entry>()
        val collection = MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        runCatching {
            context.contentResolver.query(
                collection,
                projections,
                null,
                null,
                "${MediaStore.Video.Media.DATE_ADDED} DESC",
            )?.use { cursor ->
                val idIndex = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val nameIndex = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
                val durationIndex = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
                val sizeIndex = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
                val dateIndex = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED)
                val widthIndex = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.WIDTH)
                val heightIndex = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.HEIGHT)
                val mimeIndex = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.MIME_TYPE)
                val bucketIdIndex = cursor.getColumnIndex(MediaStore.Video.Media.BUCKET_ID)
                val bucketNameIndex = cursor.getColumnIndex(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idIndex)
                    val name = cursor.getString(nameIndex) ?: "未命名视频"
                    val uri = ContentUris.withAppendedId(collection, id)
                    val item = VideoItem(
                        uri = uri,
                        title = name.substringBeforeLast('.').ifBlank { name },
                        fileName = name,
                        durationMs = cursor.getLong(durationIndex),
                        sizeBytes = cursor.getLong(sizeIndex),
                        dateAddedSec = cursor.getLong(dateIndex),
                        width = cursor.getInt(widthIndex),
                        height = cursor.getInt(heightIndex),
                        mimeType = cursor.getString(mimeIndex),
                    )
                    val bucketId = if (bucketIdIndex >= 0) cursor.getString(bucketIdIndex) else null
                    val bucketName = if (bucketNameIndex >= 0) cursor.getString(bucketNameIndex) else null
                    result += Entry(
                        item = item,
                        bucketId = bucketId?.takeIf { it.isNotBlank() } ?: "unknown",
                        bucketName = bucketName?.takeIf { it.isNotBlank() } ?: "未知文件夹",
                    )
                }
            }
        }
        return result
    }

    fun queryVideos(context: Context): List<VideoItem> = queryEntries(context).map { it.item }

    /** 按 MediaStore bucket（文件夹）聚合全部本地视频，文件夹按名称排序 */
    fun queryFolders(context: Context): List<VideoFolder> {
        return queryEntries(context)
            .groupBy { it.bucketId }
            .map { (bucketId, entries) ->
                VideoFolder(
                    bucketId = bucketId,
                    name = entries.first().bucketName,
                    videos = entries.map { it.item },
                )
            }
            .sortedWith(compareBy({ it.name.lowercase() }, { it.bucketId }))
    }

    /** 解析通过「打开文件」或外部 Intent 传入的 Uri（SAF content:// 或 file://） */
    fun resolveDocument(context: Context, uri: Uri): VideoItem {
        var displayName: String? = null
        var size = 0L
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (nameIndex >= 0) displayName = cursor.getString(nameIndex)
                        if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) size = cursor.getLong(sizeIndex)
                    }
                }
        }
        val fallbackName = uri.lastPathSegment?.substringAfterLast('/') ?: "视频"
        val fileName = displayName?.takeIf { it.isNotBlank() } ?: fallbackName
        var duration = 0L
        var width = 0
        var height = 0
        val retriever = MediaMetadataRetriever()
        runCatching {
            retriever.setDataSource(context, uri)
            duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
        }
        runCatching { retriever.release() }
        return VideoItem(
            uri = uri,
            title = fileName.substringBeforeLast('.').ifBlank { fileName },
            fileName = fileName,
            durationMs = duration,
            sizeBytes = size,
            width = width,
            height = height,
            mimeType = context.contentResolver.getType(uri),
        )
    }
}