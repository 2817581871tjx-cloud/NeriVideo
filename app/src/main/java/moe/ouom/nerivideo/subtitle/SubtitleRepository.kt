package moe.ouom.nerivideo.subtitle

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction

/** 预处理完成、可以直接挂到 MediaItem 上的外挂字幕 */
data class PreparedSubtitle(
    val fileUri: Uri,
    val mimeType: String,
    val label: String,
    val extension: String,
    /** 是否为 PGS 图形字幕（.sup / .pgs）：由 PlayerScreen 单独按时间懒解码显示，不挂 Media3 文本轨道 */
    val isPgs: Boolean = false,
)

/**
 * 外挂字幕预处理：
 *  1. 通过系统文件选择器拿到 Uri 后读取字节，自动识别编码（UTF-8 / UTF-16 BOM / GB18030），统一转成 UTF-8；
 *  2. 支持 srt / ass / ssa / vtt / ttml / xml 以及文本 MicroDVD .sub（`{起始帧}{结束帧}文本`，按 25fps 转成 SRT）；
 *     VobSub 图形字幕（二进制 .sub/.idx）无法转文本，给出明确提示；
 *  3. 把规范化后的字幕写入应用缓存目录（cacheDir/subtitles），再用 file:// Uri 构造 MediaItem.SubtitleConfiguration。
 *     - .ass / .ssa → text/x-ssa（交给 nextlib 的 libass 原生渲染，保留特效样式）
 *     - .vtt → text/vtt；.ttml/.xml → application/ttml+xml；其余 → application/x-subrip（Media3 文本渲染，套用自定义字幕样式）
 */
object SubtitleRepository {

    private const val MAX_TEXT_BYTES = 32L * 1024 * 1024
    private const val MAX_PGS_BYTES = 300L * 1024 * 1024
    private const val MAX_CACHE_FILES = 12

    @Throws(IOException::class)
    fun prepare(
        context: Context,
        sourceUri: Uri,
        displayNameHint: String? = null,
        textMode: Boolean = false,
    ): PreparedSubtitle {
        val resolver = context.contentResolver
        val name = displayNameHint?.takeIf { it.isNotBlank() }
            ?: queryDisplayName(resolver, sourceUri)
            ?: "外挂字幕"
        val ext = name.substringAfterLast('.', "").lowercase()

        // PGS 图形字幕（.sup / .pgs，蓝光特效字幕常见几十 MB）：不能按文本解码，也不能套 8MB 限制。
        // 直接返回原文件/已导入文件给 PlayerScreen 的 PgsSupSubtitle 按需解析，不在这里二次复制。
        val pgsCandidate = ext == "sup" || ext == "pgs" || sourceUri.lastPathSegment?.substringAfterLast('.', "")?.lowercase() in setOf("sup", "pgs")
        if (pgsCandidate) {
            val file = sourceUri.takeIf { it.scheme == "file" }?.path?.let { File(it) }
            if (file != null && file.exists() && file.length() > 0L && PgsSupSubtitle.hasPgsMagic(file)) {
                if (file.length() > MAX_PGS_BYTES) throw IOException("PGS 字幕文件过大（超过 300MB）")
                return PreparedSubtitle(
                    fileUri = Uri.fromFile(file),
                    mimeType = MimeTypes.APPLICATION_PGS,
                    label = name,
                    extension = "sup",
                    isPgs = true,
                )
            }
            // .sup 但不是 PGS 魔数：若内容可当文本则继续走下面文本分支；否则给出明确错误
            val fileForCheck = sourceUri.takeIf { it.scheme == "file" }?.path?.let { File(it) }
            if (fileForCheck != null && fileForCheck.exists()) {
                val head = fileForCheck.inputStream().use { inp -> ByteArray(512).also { inp.read(it) } }
                val looksBinary = head.take(512).any { it == 0.toByte() }
                if (looksBinary) throw IOException("不是有效的 PGS/Sup 字幕（缺少 PG 段头）")
            }
        }

        val raw = resolver.openInputStream(sourceUri)?.use { input ->
            val bytes = readBytesLimited(input, MAX_TEXT_BYTES, "字幕文本过大（超过 32MB）")
            bytes
        } ?: throw IOException("无法读取字幕文件")
        if (raw.isEmpty()) throw IOException("字幕文件为空")

        var text = decodeText(raw)
        var outExt = ext
        val mime: String
        when (ext) {
            "ass", "ssa" -> {
                if (textMode) {
                    // 用户关闭「ASS 原生渲染」：把外挂 ASS/SSA 转成纯文本 SRT，走 Media3 文本渲染以套用自定义字幕样式
                    val converted = assToSrt(text) ?: throw IOException("无法解析该 ASS/SSA 字幕")
                    text = converted
                    outExt = "srt"
                    mime = MimeTypes.APPLICATION_SUBRIP
                } else {
                    mime = MimeTypes.TEXT_SSA
                }
            }
            "vtt" -> {
                mime = MimeTypes.TEXT_VTT
            }
            "ttml", "xml", "dfxp" -> {
                mime = MimeTypes.APPLICATION_TTML
            }
            "sub" -> {
                // VobSub 是 MPEG-PS 二进制容器（前 256 字节内会出现 0x00），文本 .sub 是 MicroDVD
                if (raw.take(512).any { it == 0.toByte() }) {
                    throw IOException("暂不支持 VobSub 图形字幕（.sub/.idx），请改用文本字幕 srt / ass")
                }
                val converted = microDvdToSrt(text)
                    ?: throw IOException("无法识别该 .sub 字幕格式（仅支持文本 MicroDVD）")
                text = converted
                outExt = "srt"
                mime = MimeTypes.APPLICATION_SUBRIP
            }
            "srt", "txt", "" -> {
                // 有些 .srt 实际可能是 ASS 内容，按内容嗅探一下
                if (text.contains("[Script Info]", ignoreCase = true) && text.contains("[Events]", ignoreCase = true)) {
                    outExt = "ass"
                    mime = MimeTypes.TEXT_SSA
                } else {
                    outExt = "srt"
                    mime = MimeTypes.APPLICATION_SUBRIP
                }
            }
            else -> {
                // 未知扩展名：尝试按 SRT 处理
                outExt = "srt"
                mime = MimeTypes.APPLICATION_SUBRIP
            }
        }

        val dir = File(context.cacheDir, "subtitles").apply { mkdirs() }
        cleanOldFiles(dir)
        val base = name.substringBeforeLast('.')
            .replace(Regex("[^\\w\\u4e00-\\u9fa5.-]"), "_")
            .take(40)
            .ifBlank { "subtitle" }
        val outFile = File(dir, "${System.currentTimeMillis()}_$base.$outExt")
        outFile.writeText(text, Charsets.UTF_8)
        return PreparedSubtitle(Uri.fromFile(outFile), mime, name, outExt)
    }

    @OptIn(UnstableApi::class)
    fun toSubtitleConfiguration(prepared: PreparedSubtitle, selected: Boolean = true): MediaItem.SubtitleConfiguration =
        MediaItem.SubtitleConfiguration.Builder(prepared.fileUri)
            .setId("external:${prepared.fileUri}")
            .setMimeType(prepared.mimeType)
            .setLabel(prepared.label)
            .setSelectionFlags(if (selected) C.SELECTION_FLAG_DEFAULT else 0)
            .build()

    /** 根据字幕文件名字符串判断 MIME（供 UI 展示 / 测试用） */
    fun mimeForName(name: String): String = when (name.substringAfterLast('.', "").lowercase()) {
        "ass", "ssa" -> MimeTypes.TEXT_SSA
        "vtt" -> MimeTypes.TEXT_VTT
        "ttml", "xml", "dfxp" -> MimeTypes.APPLICATION_TTML
        "sup", "pgs" -> MimeTypes.APPLICATION_PGS
        else -> MimeTypes.APPLICATION_SUBRIP
    }

    private fun readBytesLimited(input: java.io.InputStream, maxBytes: Long, message: String): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(64 * 1024)
        var total = 0L
        while (true) {
            val n = input.read(buf)
            if (n < 0) break
            total += n
            if (total > maxBytes) throw IOException(message)
            out.write(buf, 0, n)
        }
        return out.toByteArray()
    }

    private fun queryDisplayName(resolver: ContentResolver, uri: Uri): String? = runCatching {
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index >= 0) cursor.getString(index) else null
            } else {
                null
            }
        }
    }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/')

    private fun cleanOldFiles(dir: File) {
        val files = dir.listFiles()?.sortedByDescending { it.lastModified() } ?: return
        files.drop(MAX_CACHE_FILES - 1).forEach { runCatching { it.delete() } }
    }

    /** 编码探测：BOM → 严格 UTF-8 → GB18030 → 宽松 UTF-8 */
    fun decodeText(raw: ByteArray): String {
        if (raw.size >= 3 && raw[0] == 0xEF.toByte() && raw[1] == 0xBB.toByte() && raw[2] == 0xBF.toByte()) {
            return String(raw, 3, raw.size - 3, Charsets.UTF_8)
        }
        if (raw.size >= 2 && raw[0] == 0xFF.toByte() && raw[1] == 0xFE.toByte()) {
            return String(raw, 2, raw.size - 2, Charsets.UTF_16LE)
        }
        if (raw.size >= 2 && raw[0] == 0xFE.toByte() && raw[1] == 0xFF.toByte()) {
            return String(raw, 2, raw.size - 2, Charsets.UTF_16BE)
        }
        // UTF-16 无 BOM 的常见特征：大量 0x00 字节
        val sample = raw.take(512)
        val zeros = sample.count { it == 0.toByte() }
        if (sample.size >= 16 && zeros > sample.size / 5) {
            val evenZeros = sample.filterIndexed { i, _ -> i % 2 == 0 }.count { it == 0.toByte() }
            val oddZeros = sample.filterIndexed { i, _ -> i % 2 == 1 }.count { it == 0.toByte() }
            val charset = if (evenZeros > oddZeros) Charsets.UTF_16BE else Charsets.UTF_16LE
            return String(raw, charset)
        }
        strictDecode(raw, Charsets.UTF_8)?.let { return it }
        runCatching { strictDecode(raw, Charset.forName("GB18030")) }.getOrNull()?.let { return it }
        return String(raw, Charsets.UTF_8)
    }

    private fun strictDecode(raw: ByteArray, charset: Charset): String? = try {
        val decoder = charset.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
        decoder.decode(ByteBuffer.wrap(raw)).toString()
    } catch (_: CharacterCodingException) {
        null
    }

    /**
     * MicroDVD 文本字幕 → SRT：
     *   {起始帧}{结束帧}第一行|第二行{样式标签}
     * 帧率按 25fps 折算（MicroDVD 常见默认值；个位数误差在可接受范围内，避免让用户再输帧率）。
     */
    fun microDvdToSrt(text: String, fps: Float = 25f): String? {
        val lineRegex = Regex("^\\{(\\d+)\\}\\{(\\d+)\\}(.*)$")
        val sb = StringBuilder()
        var index = 1
        text.lineSequence().forEach { rawLine ->
            val line = rawLine.trim()
            val match = lineRegex.matchEntire(line) ?: return@forEach
            val startFrame = match.groupValues[1].toLongOrNull() ?: return@forEach
            val endFrame = match.groupValues[2].toLongOrNull() ?: return@forEach
            var content = match.groupValues[3]
            // 去掉行内样式标签 {y:i} {Y:b} {C:$...} 等
            content = content.replace(Regex("\\{[^}]*\\}"), "")
            content = content.replace("|", "\n").trim()
            if (content.isEmpty()) return@forEach
            val safeFps = if (fps > 1f) fps else 25f
            val startMs = (startFrame * 1000.0 / safeFps).toLong().coerceAtLeast(0L)
            val endMs = (endFrame * 1000.0 / safeFps).toLong().coerceAtLeast(startMs + 200L)
            sb.append(index++).append('\n')
            sb.append(formatSrtTime(startMs)).append(" --> ").append(formatSrtTime(endMs)).append('\n')
            sb.append(content).append("\n\n")
        }
        return if (index > 1) sb.toString().trimEnd() + "\n" else null
    }

    /**
     * ASS / SSA → SRT 纯文本转换（用于「关闭 libass 原生渲染」时套用自定义字幕样式）。
     * 解析 [Events] 的 Format 行确定 Start / End / Text 列，去掉 {\...} 特效标签，\N 换行转为 SRT 换行。
     */
    fun assToSrt(text: String): String? {
        var startCol = 1
        var endCol = 2
        var textCol = 9
        val timeRegex = Regex("^(\\d+):(\\d{2}):(\\d{2})[.:](\\d{1,3})$")
        fun parseTimeMs(raw: String): Long? {
            val t = raw.trim()
            val m = timeRegex.matchEntire(t) ?: return null
            val h = m.groupValues[1].toLong()
            val min = m.groupValues[2].toLong()
            val sec = m.groupValues[3].toLong()
            val fracRaw = m.groupValues[4]
            val ms = when (fracRaw.length) {
                1 -> fracRaw.toLong() * 100
                2 -> fracRaw.toLong() * 10
                else -> fracRaw.toLong()
            }
            return h * 3_600_000 + min * 60_000 + sec * 1000 + ms
        }
        val sb = StringBuilder()
        var index = 1
        var inEvents = false
        text.lineSequence().forEach { rawLine ->
            val line = rawLine.trim()
            when {
                line.startsWith("[", ignoreCase = true) -> {
                    inEvents = line.equals("[Events]", ignoreCase = true)
                }
                inEvents && line.startsWith("Format:", ignoreCase = true) -> {
                    val columns = line.substringAfter("Format:").split(',').map { it.trim().lowercase() }
                    columns.indexOf("start").takeIf { it >= 0 }?.let { startCol = it }
                    columns.indexOf("end").takeIf { it >= 0 }?.let { endCol = it }
                    columns.indexOf("text").takeIf { it >= 0 }?.let { textCol = it }
                }
                inEvents && line.startsWith("Dialogue:", ignoreCase = true) -> {
                    val body = line.substringAfter("Dialogue:").trimStart()
                    val parts = body.split(',', limit = textCol + 1)
                    if (parts.size <= maxOf(startCol, endCol, textCol)) return@forEach
                    val startMs = parseTimeMs(parts[startCol]) ?: return@forEach
                    val endMs = parseTimeMs(parts[endCol]) ?: return@forEach
                    var content = parts[textCol]
                        .replace(Regex("\\{[^}]*\\}"), "")
                        .replace("\\N", "\n")
                        .replace("\\n", "\n")
                        .replace("\\h", " ")
                        .trim()
                    if (content.isEmpty()) return@forEach
                    sb.append(index++).append('\n')
                    sb.append(formatSrtTime(startMs)).append(" --> ").append(formatSrtTime(endMs.coerceAtLeast(startMs + 200L))).append('\n')
                    sb.append(content).append("\n\n")
                }
            }
        }
        return if (index > 1) sb.toString().trimEnd() + "\n" else null
    }

    private fun formatSrtTime(ms: Long): String {
        val h = ms / 3_600_000
        val m = (ms % 3_600_000) / 60_000
        val s = (ms % 60_000) / 1000
        val milli = ms % 1000
        return String.format(java.util.Locale.US, "%02d:%02d:%02d,%03d", h, m, s, milli)
    }
}