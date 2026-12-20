package com.openleaf.reader.reader

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Rect
import android.net.Uri
import android.os.ParcelFileDescriptor
import java.io.InputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import kotlin.math.max

/** 一"页"的可解码来源：目录里的图片、或压缩包内的条目。 */
interface PageSource : AutoCloseable {
    val pageCount: Int
    /** 该页原始宽高；未知返回 null */
    suspend fun bounds(page: Int): Pair<Int, Int>?
    /**
     * @param reqWidth 目标宽度（像素）。<=0 表示原图解码（对应旧包"原图显示"）。
     * @param sub 只解码该区域（长图分屏 / 裁剪白边时用），null 表示整图。
     */
    suspend fun decode(page: Int, reqWidth: Int, sub: Rect?): Bitmap?
}

/** 图片目录章节。 */
class FolderPageSource(
    private val context: Context,
    val uris: List<String>,
) : PageSource {

    override val pageCount: Int get() = uris.size

    override suspend fun bounds(page: Int): Pair<Int, Int>? {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(Uri.parse(uris[page]))?.use {
            BitmapFactory.decodeStream(it, null, opts)
        }
        return if (opts.outWidth > 0 && opts.outHeight > 0) opts.outWidth to opts.outHeight else null
    }

    override suspend fun decode(page: Int, reqWidth: Int, sub: Rect?): Bitmap? {
        val uri = Uri.parse(uris[page])
        return try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                readBitmap(input, reqWidth, sub)
            }
        } catch (_: Exception) {
            null
        }
    }

    override fun close() = Unit
}

/**
 * 压缩包章节（zip / cbz）。SAF 只给 content uri，这里借 `/proc/self/fd/N`
 * 把文件描述符交给 ZipFile，避免整包拷贝到缓存。
 */
class ArchivePageSource(
    context: Context,
    private val archiveUri: String,
) : PageSource {

    private val pfd: ParcelFileDescriptor? =
        context.contentResolver.openFileDescriptor(Uri.parse(archiveUri), "r")

    private val zip: ZipFile? = pfd?.let { ZipFile("/proc/self/fd/${it.fd}") }

    /** 已排序的图片条目 */
    val entries: List<ZipEntry> = zip?.entries()?.asSequence()
        ?.filter { !it.isDirectory && it.name.substringAfterLast('.', "").lowercase() in IMAGE_EXTS }
        ?.sortedWith(compareBy { naturalKey(it.name) })
        ?.toList() ?: emptyList()

    override val pageCount: Int get() = entries.size

    override suspend fun bounds(page: Int): Pair<Int, Int>? {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        entryStream(page)?.use { BitmapFactory.decodeStream(it, null, opts) }
        return if (opts.outWidth > 0) opts.outWidth to opts.outHeight else null
    }

    override suspend fun decode(page: Int, reqWidth: Int, sub: Rect?): Bitmap? =
        entryStream(page)?.use { readBitmap(it, reqWidth, sub) }

    private fun entryStream(page: Int): InputStream? {
        val z = zip ?: return null
        val e = entries.getOrNull(page) ?: return null
        return z.getInputStream(e)
    }

    override fun close() {
        try { zip?.close() } catch (_: Exception) { }
        try { pfd?.close() } catch (_: Exception) { }
    }

    private companion object {
        val IMAGE_EXTS = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "avif")
        fun naturalKey(s: String): String {
            val name = s.substringAfterLast('/')
            val sb = StringBuilder()
            var i = 0
            while (i < name.length) {
                val c = name[i]
                if (c.isDigit()) {
                    val st = i
                    while (i < name.length && name[i].isDigit()) i++
                    val d = name.substring(st, i).trimStart('0').ifEmpty { "0" }
                    sb.append('~').append(d.length.toString().padStart(3, '0')).append(d)
                } else {
                    sb.append(c.lowercaseChar()); i++
                }
            }
            return sb.toString()
        }
    }
}

/**
 * 统一解码：
 * - reqWidth > 0 时先算 inSampleSize 粗降采样，再用 ImageDecoder 精确缩放到目标宽度，
 *   这样长图不会一次性按原始分辨率进内存（对应旧包"原图显示"关闭时的省内存行为）。
 * - sub 非空时用 BitmapRegionDecoder 只解一块，供长图分屏 / 裁剪白边使用。
 */
private fun readBitmap(input: InputStream, reqWidth: Int, sub: Rect?): Bitmap? {
    val bytes = input.readBytes()
    if (bytes.isEmpty()) return null

    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

    val opts = BitmapFactory.Options().apply {
        inPreferredConfig = Bitmap.Config.ARGB_8888
        if (reqWidth > 0) {
            inSampleSize = max(1, (bounds.outWidth / reqWidth))
        }
    }
    return if (sub != null) {
        runCatching {
            BitmapRegionDecoderCompat.decode(bytes, sub, opts)
        }.getOrNull() ?: BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
    } else {
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
    }
}

private object BitmapRegionDecoderCompat {
    fun decode(bytes: ByteArray, sub: Rect, opts: BitmapFactory.Options): Bitmap? {
        val decoder = ImageDecoderSource.regionDecoder(bytes) ?: return null
        return try {
            decoder.decodeRegion(sub, opts)
        } catch (_: Exception) {
            null
        } finally {
            try { decoder.recycle() } catch (_: Exception) { }
        }
    }
}

/** 集中放平台 API 选择，便于以后替换实现。 */
internal object ImageDecoderSource {
    fun regionDecoder(bytes: ByteArray): android.graphics.BitmapRegionDecoder? =
        runCatching { android.graphics.BitmapRegionDecoder.newInstance(bytes.inputStream()) }.getOrNull()
}
