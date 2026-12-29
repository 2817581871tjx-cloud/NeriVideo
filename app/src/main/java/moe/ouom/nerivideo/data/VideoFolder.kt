package moe.ouom.nerivideo.data

/** 首页按文件夹聚合后的视频集合 */
data class VideoFolder(
    val bucketId: String,
    val name: String,
    val videos: List<VideoItem>,
) {
    val count: Int get() = videos.size
    val latestDateAddedSec: Long get() = videos.maxOfOrNull { it.dateAddedSec } ?: 0L
}