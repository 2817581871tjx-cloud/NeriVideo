package moe.ouom.nerivideo.data

import android.net.Uri

data class VideoItem(
    val uri: Uri,
    val title: String,
    val fileName: String,
    val durationMs: Long = 0L,
    val sizeBytes: Long = 0L,
    val dateAddedSec: Long = 0L,
    val width: Int = 0,
    val height: Int = 0,
    val mimeType: String? = null,
) {
    val extension: String
        get() = fileName.substringAfterLast('.', "").lowercase()

    val resolutionLabel: String
        get() = if (width > 0 && height > 0) "${width}×${height}" else ""

    val durationLabel: String
        get() = formatDuration(durationMs)

    val sizeLabel: String
        get() = formatSize(sizeBytes)
}

fun formatDuration(ms: Long): String {
    if (ms <= 0L) return "--:--"
    val totalSeconds = ms / 1000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        String.format(java.util.Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(java.util.Locale.US, "%02d:%02d", minutes, seconds)
    }
}

fun formatSize(bytes: Long): String {
    if (bytes <= 0L) return ""
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    val gb = mb / 1024.0
    return when {
        gb >= 1.0 -> String.format(java.util.Locale.US, "%.2f GB", gb)
        mb >= 1.0 -> String.format(java.util.Locale.US, "%.1f MB", mb)
        else -> String.format(java.util.Locale.US, "%.0f KB", kb)
    }
}