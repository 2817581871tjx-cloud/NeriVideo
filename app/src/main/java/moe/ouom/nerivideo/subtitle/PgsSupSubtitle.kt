package moe.ouom.nerivideo.subtitle

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile

/**
 * 外挂 Blu-ray PGS 图形字幕（.sup / .pgs）解析与按时间点懒解码。
 *
 * Media3 自带的 PgsParser 只接受 Matroska/MP4 里已经去掉 13 字节 PGS 段头的单个字幕样本，
 * 不能直接解析几十 MB 的独立 .sup 文件；这里按 PGS 段结构做索引（只记录文件偏移与时间，不常驻原始字节与位图），
 * 播放到对应字幕时再按需解码 RLE 位图并返回带画布坐标的原生帧（PgsFrame），
 * 由界面层在真实视频画面矩形内做等比缩放绘制，不经过 Media3 SubtitlePainter 的分数宽高映射。
 *
 * 参考资料：FFmpeg libavcodec/pgssubdec.c 的段解析 / RLE / 调色板实现。
 */
@OptIn(UnstableApi::class)
class PgsSupSubtitle private constructor(
    private val file: File,
    private val entries: List<Entry>,
) {
    private data class ObjectRange(val offset: Long, val length: Int)

    private data class PgsObject(
        val id: Int,
        val width: Int,
        val height: Int,
        val fragments: List<ObjectRange>,
    )

    private data class Placement(
        val x: Int,
        val y: Int,
        val objectDef: PgsObject,
        val crop: CropRect?,
    )

    data class CropRect(val x: Int, val y: Int, val width: Int, val height: Int)

    /**
     * 解码后的一帧 PGS 图形字幕：位图为裁剪后的合成结果，其余字段均为 PGS 画布坐标（像素）。
     * 界面层把 [canvasWidth] x [canvasHeight] 等比适配进视频显示矩形后再按这些坐标落位，
     * 避免画布与视频宽高比不同时被非等比拉伸。
     */
    class PgsFrame(
        val bitmap: Bitmap,
        val canvasWidth: Int,
        val canvasHeight: Int,
        val left: Int,
        val top: Int,
        val width: Int,
        val height: Int,
    )

    private data class Entry(
        val startMs: Long,
        val width: Int,
        val height: Int,
        val palette: IntArray,
        val placements: List<Placement>,
    ) {
        val isBlank: Boolean get() = placements.isEmpty()
    }

    // 最近 2 个字幕的位图缓存（不主动 recycle，避免 Compose 绘制线程还在用时被回收，交给 GC 处理）
    private val cacheLock = Any()
    private val cache = LinkedHashMap<Int, PgsFrame>()
    private var lastAccessIndex = -1

    /** 返回 positionMs 应该显示的字幕索引；没有字幕时返回 -1。 */
    fun findActiveIndex(positionMs: Long): Int {
        if (entries.isEmpty()) return -1
        var lo = 0
        var hi = entries.size - 1
        var found = -1
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            if (entries[mid].startMs <= positionMs) {
                found = mid
                lo = mid + 1
            } else {
                hi = mid - 1
            }
        }
        if (found < 0) return -1
        // 同一时间戳连续多个显示集时取最后一个
        while (found + 1 < entries.size && entries[found + 1].startMs <= positionMs) found++
        val entry = entries[found]
        if (entry.isBlank) return -1
        val nextStart = entries.getOrNull(found + 1)?.startMs
        if (nextStart != null && positionMs >= nextStart) return -1
        return found
    }

    /** 解码指定索引的字幕为原生帧（含裁剪后的位图与 PGS 画布内精确坐标）。 */
    fun decodeFrameAt(index: Int): PgsFrame? {
        if (index !in entries.indices) return null
        synchronized(cacheLock) {
            cache[index]?.let { frame ->
                lastAccessIndex = index
                return frame
            }
        }
        val entry = entries[index]
        if (entry.isBlank) return null
        val canvasW = entry.width.coerceAtLeast(1)
        val canvasH = entry.height.coerceAtLeast(1)
        var left = Int.MAX_VALUE
        var top = Int.MAX_VALUE
        var right = Int.MIN_VALUE
        var bottom = Int.MIN_VALUE

        val objectBitmaps = HashMap<PgsObject, Bitmap>()
        try {
            RandomAccessFile(file, "r").use { raf ->
                for (placement in entry.placements) {
                    val obj = placement.objectDef
                    val objBmp = objectBitmaps[obj]
                        ?: decodeObject(raf, obj, entry.palette)?.also { objectBitmaps[obj] = it }
                        ?: continue
                    val crop = placement.crop
                    val drawW: Int
                    val drawH: Int
                    if (crop != null && crop.width > 0 && crop.height > 0) {
                        drawW = crop.width
                        drawH = crop.height
                        val sx = crop.x.coerceIn(0, obj.width)
                        val sy = crop.y.coerceIn(0, obj.height)
                        val ex = (crop.x + crop.width).coerceIn(0, obj.width)
                        val ey = (crop.y + crop.height).coerceIn(0, obj.height)
                        if (ex <= sx || ey <= sy) continue
                        val dstW = (ex - sx).coerceAtMost(drawW)
                        val dstH = (ey - sy).coerceAtMost(drawH)
                        left = minOf(left, placement.x)
                        top = minOf(top, placement.y)
                        right = maxOf(right, placement.x + dstW)
                        bottom = maxOf(bottom, placement.y + dstH)
                    } else {
                        drawW = obj.width
                        drawH = obj.height
                        left = minOf(left, placement.x)
                        top = minOf(top, placement.y)
                        right = maxOf(right, placement.x + drawW)
                        bottom = maxOf(bottom, placement.y + drawH)
                    }
                }
                if (left == Int.MAX_VALUE || right <= left || bottom <= top) return null
                left = left.coerceAtLeast(0)
                top = top.coerceAtLeast(0)
                right = right.coerceAtMost(canvasW)
                bottom = bottom.coerceAtMost(canvasH)
                if (right <= left || bottom <= top) return null

                val outW = right - left
                val outH = bottom - top
                val out = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(out)
                val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
                for (placement in entry.placements) {
                    val obj = placement.objectDef
                    val objBmp = objectBitmaps[obj] ?: continue
                    val src: Rect?
                    val dst: Rect
                    val crop = placement.crop
                    if (crop != null && crop.width > 0 && crop.height > 0) {
                        val sx = crop.x.coerceIn(0, obj.width)
                        val sy = crop.y.coerceIn(0, obj.height)
                        val ex = (crop.x + crop.width).coerceIn(0, obj.width)
                        val ey = (crop.y + crop.height).coerceIn(0, obj.height)
                        if (ex <= sx || ey <= sy) continue
                        src = Rect(sx, sy, ex, ey)
                        dst = Rect(
                            placement.x - left,
                            placement.y - top,
                            placement.x - left + (ex - sx),
                            placement.y - top + (ey - sy),
                        )
                    } else {
                        src = null
                        dst = Rect(
                            placement.x - left,
                            placement.y - top,
                            placement.x - left + obj.width,
                            placement.y - top + obj.height,
                        )
                    }
                    canvas.drawBitmap(objBmp, src, dst, paint)
                }
                val frame = PgsFrame(
                    bitmap = out,
                    canvasWidth = canvasW,
                    canvasHeight = canvasH,
                    left = left,
                    top = top,
                    width = outW,
                    height = outH,
                )
                synchronized(cacheLock) {
                    cache[index] = frame
                    lastAccessIndex = index
                    while (cache.size > 2) {
                        val oldest = cache.keys.firstOrNull { it != lastAccessIndex } ?: break
                        cache.remove(oldest)
                    }
                }
                return frame
            }
        } finally {
            // 单个对象位图只是合成过程的中间产物，可以安全回收
            objectBitmaps.values.forEach { runCatching { it.recycle() } }
        }
    }

    private fun decodeObject(raf: RandomAccessFile, obj: PgsObject, palette: IntArray): Bitmap? {
        if (obj.width <= 0 || obj.height <= 0 || obj.width > 4096 || obj.height > 4096) return null
        val total = obj.fragments.sumOf { it.length }
        if (total <= 0) return null
        val rle = ByteArray(total)
        var off = 0
        for (frag in obj.fragments) {
            raf.seek(frag.offset)
            raf.readFully(rle, off, frag.length)
            off += frag.length
        }
        val pixels = IntArray(obj.width * obj.height)
        var srcPos = 0
        var dstPos = 0
        var lineCount = 0
        val totalPixels = pixels.size
        while (srcPos < rle.size && lineCount < obj.height) {
            var color = rle[srcPos++].toInt() and 0xFF
            var run = 1
            if (color == 0) {
                if (srcPos >= rle.size) break
                val flags = rle[srcPos++].toInt() and 0xFF
                run = flags and 0x3F
                if (flags and 0x40 != 0) {
                    if (srcPos >= rle.size) break
                    run = (run shl 8) + (rle[srcPos++].toInt() and 0xFF)
                }
                color = if (flags and 0x80 != 0) {
                    if (srcPos >= rle.size) break
                    rle[srcPos++].toInt() and 0xFF
                } else {
                    0
                }
            }
            if (run == 0) {
                // 换行标记：按 PGS 规范继续下一行
                lineCount++
                continue
            }
            val end = minOf(dstPos + run, totalPixels)
            if (end > dstPos) {
                val argb = if (color == 0) 0 else palette[color and 0xFF]
                if (argb == 0) {
                    dstPos = end
                } else {
                    while (dstPos < end) pixels[dstPos++] = argb
                }
            }
        }
        if (dstPos == 0) return null
        return Bitmap.createBitmap(pixels, obj.width, obj.height, Bitmap.Config.ARGB_8888)
    }

    companion object {
        /** 前 2 字节是否为 PGS 的 "PG" 段头魔数 */
        fun hasPgsMagic(file: File): Boolean = runCatching {
            file.inputStream().use { input ->
                val head = ByteArray(13)
                val n = input.read(head)
                n >= 13 && head[0] == 'P'.code.toByte() && head[1] == 'G'.code.toByte()
            }
        }.getOrDefault(false)

        fun isPgsFile(file: File): Boolean {
            val ext = file.extension.lowercase()
            if (ext != "sup" && ext != "pgs") return false
            return hasPgsMagic(file)
        }

        /**
         * 建立 .sup 索引：顺序扫描所有 PGS 段，只保留每个显示集的对象位置/调色板与文件偏移。
         * 不读取/缓存整份 30–100MB 文件，也不预先解码位图。
         */
        @Throws(IOException::class)
        fun parse(file: File): PgsSupSubtitle {
            if (!file.exists() || file.length() == 0L) throw IOException("字幕文件不存在或为空")
            if (!hasPgsMagic(file)) throw IOException("不是有效的 PGS/Sup 图形字幕（缺少 PG 段头）")

            val palettes = HashMap<Int, IntArray>()
            val objects = HashMap<Int, PgsObject>()
            val partialObjects = HashMap<Int, Pair<PgsObject, MutableList<ObjectRange>>>()
            val entries = ArrayList<Entry>()

            var pcs: PcsInfo? = null
            var currentWidth = 1920
            var currentHeight = 1080

            fun readU16(raf: RandomAccessFile): Int =
                (raf.readUnsignedByte() shl 8) or raf.readUnsignedByte()

            fun readU24(raf: RandomAccessFile): Int =
                (raf.readUnsignedByte() shl 16) or (raf.readUnsignedByte() shl 8) or raf.readUnsignedByte()

            RandomAccessFile(file, "r").use { raf ->
                val len = raf.length()
                while (raf.filePointer + 13 <= len) {
                    val pos = raf.filePointer
                    val b0 = raf.readUnsignedByte()
                    val b1 = raf.readUnsignedByte()
                    if (b0 != 'P'.code || b1 != 'G'.code) {
                        // 损坏或多余字节：向后寻找下一个 PG 段头
                        var found = false
                        raf.seek(pos + 1)
                        val buf = ByteArray(1)
                        while (raf.filePointer + 13 <= len) {
                            val p = raf.filePointer
                            val first = raf.readUnsignedByte()
                            if (first == 'P'.code) {
                                val second = raf.readUnsignedByte()
                                if (second == 'G'.code) {
                                    raf.seek(p)
                                    found = true
                                    break
                                }
                            }
                        }
                        if (!found) break
                        continue
                    }
                    val pts = (raf.readUnsignedByte().toLong() shl 24) or
                        (raf.readUnsignedByte().toLong() shl 16) or
                        (raf.readUnsignedByte().toLong() shl 8) or
                        raf.readUnsignedByte().toLong()
                    raf.skipBytes(4) // DTS
                    val segType = raf.readUnsignedByte()
                    val segSize = readU16(raf)
                    val payloadStart = raf.filePointer
                    val payloadEnd = (payloadStart + segSize).coerceAtMost(len)
                    // END 段（0x80）payload 长度为 0，是合法的，不能当空段跳过
                    if (segSize < 0 || payloadStart > len || (segSize == 0 && segType != 0x80)) {
                        raf.seek(payloadEnd.coerceAtLeast(payloadStart).coerceAtMost(len))
                        continue
                    }

                    when (segType) {
                        0x14 -> { // PDS 调色板定义
                            val data = ByteArray(segSize)
                            raf.readFully(data)
                            if (data.size >= 2) {
                                val paletteId = data[0].toInt() and 0xFF
                                val palette = palettes.getOrPut(paletteId) { IntArray(256) }
                                // byte[1] 是 palette version，跳过
                                var p = 2
                                val useBt709 = currentHeight > 576
                                while (p + 5 <= data.size) {
                                    val idx = data[p].toInt() and 0xFF
                                    val y = data[p + 1].toInt() and 0xFF
                                    val cr = data[p + 2].toInt() and 0xFF
                                    val cb = data[p + 3].toInt() and 0xFF
                                    val alpha = data[p + 4].toInt() and 0xFF
                                    palette[idx] = if (idx == 0 || alpha == 0) 0 else ycbcrToArgb(y, cr, cb, alpha, useBt709)
                                    p += 5
                                }
                            }
                        }
                        0x15 -> { // ODS 对象数据（RLE 压缩位图，可能分片）
                            if (segSize >= 7) {
                                val objectId = readU16(raf)
                                raf.skipBytes(1) // version
                                val seqFlags = raf.readUnsignedByte()
                                val dataLen = readU24(raf)
                                if (seqFlags and 0x80 != 0) {
                                    // 新对象起始片段：后面是 width(2) + height(2) + RLE
                                    if (segSize >= 11) {
                                        val width = readU16(raf)
                                        val height = readU16(raf)
                                        val dataStart = raf.filePointer
                                        val rleLen = (payloadEnd - dataStart).coerceAtLeast(0).toInt()
                                        val isLast = seqFlags and 0x40 != 0
                                        val obj = PgsObject(
                                            id = objectId,
                                            width = width,
                                            height = height,
                                            fragments = listOf(ObjectRange(dataStart, rleLen)),
                                        )
                                        if (isLast) {
                                            if (width > 0 && height > 0 && rleLen > 0) objects[objectId] = obj
                                            partialObjects.remove(objectId)
                                        } else {
                                            partialObjects[objectId] = obj to mutableListOf(ObjectRange(dataStart, rleLen))
                                        }
                                    }
                                } else {
                                    // 续片：把片段拼到前一个分片上
                                    val existing = partialObjects[objectId]
                                    if (existing != null) {
                                        val dataStart = raf.filePointer
                                        val rleLen = (payloadEnd - dataStart).coerceAtLeast(0).toInt()
                                        existing.second.add(ObjectRange(dataStart, rleLen))
                                        if (seqFlags and 0x40 != 0) {
                                            val (def, frags) = existing
                                            val complete = def.copy(fragments = frags.toList())
                                            if (complete.width > 0 && complete.height > 0) objects[objectId] = complete
                                            partialObjects.remove(objectId)
                                        }
                                    }
                                }
                            }
                            raf.seek(payloadEnd)
                        }
                        0x16 -> { // PCS 显示组合
                            val data = ByteArray(segSize)
                            raf.readFully(data)
                            val info = parsePcs(data, pts)
                            if (info != null) {
                                val state = info.state
                                if (state != 0) {
                                    // 非 Normal 状态：旧对象与调色板可释放（对齐 FFmpeg 的 flush_cache）
                                    palettes.clear()
                                    objects.clear()
                                    partialObjects.clear()
                                }
                                pcs = info
                                if (info.width > 0 && info.height > 0) {
                                    currentWidth = info.width
                                    currentHeight = info.height
                                }
                            }
                        }
                        0x80 -> { // END：完成一个显示集
                            val p = pcs
                            if (p != null) {
                                val placements = ArrayList<Placement>()
                                for (ref in p.refs) {
                                    val obj = objects[ref.objectId] ?: continue
                                    placements += Placement(
                                        x = ref.x,
                                        y = ref.y,
                                        objectDef = obj,
                                        crop = if (ref.cropped) CropRect(ref.cropX, ref.cropY, ref.cropW, ref.cropH) else null,
                                    )
                                }
                                val palette = palettes[p.paletteId]?.copyOf() ?: IntArray(256)
                                val startMs = (p.pts / 90L).coerceAtLeast(0L)
                                val newEntry = Entry(
                                    startMs = startMs,
                                    width = p.width.takeIf { it > 0 } ?: currentWidth,
                                    height = p.height.takeIf { it > 0 } ?: currentHeight,
                                    palette = palette,
                                    placements = placements,
                                )
                                if (entries.isNotEmpty() && entries.last().startMs == newEntry.startMs) {
                                    entries[entries.size - 1] = newEntry
                                } else {
                                    entries.add(newEntry)
                                }
                            }
                            pcs = null
                            raf.seek(payloadEnd)
                        }
                        else -> raf.seek(payloadEnd)
                    }
                    if (raf.filePointer != payloadEnd) raf.seek(payloadEnd)
                }
            }
            if (entries.isEmpty()) throw IOException("PGS/Sup 字幕中没有找到可用的字幕显示集")
            return PgsSupSubtitle(file, entries)
        }

        private data class PcsRef(
            val objectId: Int,
            val x: Int,
            val y: Int,
            val cropped: Boolean,
            val cropX: Int,
            val cropY: Int,
            val cropW: Int,
            val cropH: Int,
        )

        private data class PcsInfo(
            val pts: Long,
            val width: Int,
            val height: Int,
            val state: Int,
            val paletteId: Int,
            val refs: List<PcsRef>,
        )

        private fun parsePcs(data: ByteArray, pts: Long): PcsInfo? {
            if (data.size < 11) return null
            val width = u16(data, 0)
            val height = u16(data, 2)
            val state = (data[7].toInt() and 0xFF) ushr 6
            val paletteId = data[9].toInt() and 0xFF
            val count = data[10].toInt() and 0xFF
            var pos = 11
            val refs = ArrayList<PcsRef>(count)
            for (i in 0 until count) {
                if (pos + 8 > data.size) break
                val objectId = u16(data, pos)
                // window_id = data[pos+2]
                val flags = data[pos + 3].toInt() and 0xFF
                val x = u16(data, pos + 4)
                val y = u16(data, pos + 6)
                pos += 8
                var cropped = false
                var cx = 0
                var cy = 0
                var cw = 0
                var ch = 0
                if (flags and 0x80 != 0) {
                    if (pos + 8 > data.size) break
                    cx = u16(data, pos)
                    cy = u16(data, pos + 2)
                    cw = u16(data, pos + 4)
                    ch = u16(data, pos + 6)
                    pos += 8
                    cropped = true
                }
                refs += PcsRef(objectId, x, y, cropped, cx, cy, cw, ch)
            }
            return PcsInfo(pts, width, height, state, paletteId, refs)
        }

        private fun u16(data: ByteArray, offset: Int): Int =
            ((data[offset].toInt() and 0xFF) shl 8) or (data[offset + 1].toInt() and 0xFF)

        private fun ycbcrToArgb(y: Int, cr: Int, cb: Int, alpha: Int, bt709: Boolean): Int {
            val yf = 1.164f * (y - 16).coerceAtLeast(0)
            val crf = cr - 128
            val cbf = cb - 128
            val r: Float
            val g: Float
            val b: Float
            if (bt709) {
                r = yf + 1.7927f * crf
                g = yf - 0.2132f * cbf - 0.5329f * crf
                b = yf + 2.1124f * cbf
            } else {
                r = yf + 1.5960f * crf
                g = yf - 0.3918f * cbf - 0.8130f * crf
                b = yf + 2.0172f * cbf
            }
            val ri = r.toInt().coerceIn(0, 255)
            val gi = g.toInt().coerceIn(0, 255)
            val bi = b.toInt().coerceIn(0, 255)
            return (alpha.coerceIn(0, 255) shl 24) or (ri shl 16) or (gi shl 8) or bi
        }
    }
}
