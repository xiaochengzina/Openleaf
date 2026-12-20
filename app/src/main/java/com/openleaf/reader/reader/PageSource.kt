package com.openleaf.reader.reader

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Rect
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.graphics.pdf.PdfRenderer
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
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
    private val config32: Boolean = true,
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
                readBitmap(input, reqWidth, sub, config32)
            }
        } catch (_: Exception) {
            null
        }
    }

    override fun close() = Unit
}

/**
 * PDF 章节。`PdfRenderer` 不是线程安全的，而且同一时刻只允许开一页，
 * 所以预取和当前页解码都要过一把锁。
 */
class PdfPageSource private constructor(
    private val renderer: PdfRenderer,
    private val owned: ParcelFileDescriptor,
) : PageSource {

    private val mutex = Mutex()

    override val pageCount: Int get() = renderer.pageCount

    override suspend fun bounds(page: Int): Pair<Int, Int>? = mutex.withLock {
        val p = openSafely(page) ?: return@withLock null
        try {
            p.width to p.height
        } finally {
            p.close()
        }
    }

    override suspend fun decode(page: Int, reqWidth: Int, sub: Rect?): Bitmap? = mutex.withLock {
        val p = openSafely(page) ?: return@withLock null
        try {
            // PdfRenderer 的宽高是 72dpi 的点，直接渲染会糊，按目标宽度放大
            val w = if (reqWidth > 0) reqWidth else p.width * 2
            val h = (p.height.toFloat() * w / p.width).toInt().coerceAtLeast(1)
            val full = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            full.eraseColor(Color.WHITE)
            p.render(full, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            if (sub == null || sub.isEmpty) full
            else {
                val r = Rect(sub)
                if (!r.intersect(0, 0, full.width, full.height) || r.width() <= 0 || r.height() <= 0) full
                else Bitmap.createBitmap(full, r.left, r.top, r.width(), r.height())
                    .also { if (it !== full) full.recycle() }
            }
        } finally {
            p.close()
        }
    }

    private fun openSafely(page: Int): PdfRenderer.Page? =
        if (page < 0 || page >= renderer.pageCount) null
        else runCatching { renderer.openPage(page) }.getOrNull()

    override fun close() {
        runCatching { renderer.close() }
        runCatching { owned.close() }
    }

    companion object {
        operator fun invoke(context: Context, uriText: String): PdfPageSource? {
            val fd = runCatching {
                context.contentResolver.openFileDescriptor(Uri.parse(uriText), "r")
            }.getOrNull() ?: return null
            return try {
                PdfPageSource(PdfRenderer(fd), fd)
            } catch (_: Exception) {
                runCatching { fd.close() }
                null
            }
        }
    }
}

/**
 * 压缩包章节（zip / cbz）。
 *
 * 不能直接用 /proc/self/fd/N 交给 ZipFile：Android 10 起该路径对应用自身
 * 返回 EACCES，SAF 走 FUSE 时更明显。这里首次访问把包落到缓存目录，
 * 之后按真实文件做随机访问，重复翻页不再重复解压。
 */
class ArchivePageSource private constructor(
    private val zip: ZipFile,
    private val owned: ParcelFileDescriptor?,
    private val entries: List<ZipEntry>,
    private val config32: Boolean = true,
) : PageSource {

    override val pageCount: Int get() = entries.size

    override suspend fun bounds(page: Int): Pair<Int, Int>? {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        entryStream(page)?.use { BitmapFactory.decodeStream(it, null, opts) }
        return if (opts.outWidth > 0) opts.outWidth to opts.outHeight else null
    }

    override suspend fun decode(page: Int, reqWidth: Int, sub: Rect?): Bitmap? =
        entryStream(page)?.use { readBitmap(it, reqWidth, sub, config32) }

    private fun entryStream(page: Int): InputStream? =
        entries.getOrNull(page)?.let { runCatching { zip.getInputStream(it) }.getOrNull() }

    override fun close() {
        try { zip.close() } catch (_: Exception) { }
        owned?.let { try { it.close() } catch (_: Exception) { } }
    }

    companion object {
        operator fun invoke(
            context: Context,
            archiveUri: String,
            maxCacheGb: Int = 2,
            config32: Boolean = true,
        ): ArchivePageSource? {
            val file = ArchiveCache.localCopy(context, archiveUri) ?: return null
            ArchiveCache.enforceLimit(context, maxCacheGb)
            val zip = runCatching { ZipFile(file) }.getOrNull() ?: return null
            val entries = zip.entries().asSequence()
                .filter { !it.isDirectory && it.name.substringAfterLast('.', "").lowercase() in IMAGE_EXTS }
                .sortedWith(compareBy { naturalKey(it.name) })
                .toList()
            return ArchivePageSource(zip, null, entries, config32)
        }

        /** 按给定条目名顺序建源（EPUB 用 spine 定序，而不是按文件名排） */
        fun fromEntries(
            context: Context,
            archiveUri: String,
            entryNames: List<String>,
            maxCacheGb: Int = 2,
            config32: Boolean = true,
        ): ArchivePageSource? {
            if (entryNames.isEmpty()) return null
            val file = ArchiveCache.localCopy(context, archiveUri) ?: return null
            ArchiveCache.enforceLimit(context, maxCacheGb)
            val zip = runCatching { ZipFile(file) }.getOrNull() ?: return null
            val entries = entryNames.mapNotNull { zip.getEntry(it) }
            if (entries.isEmpty()) { runCatching { zip.close() }; return null }
            return ArchivePageSource(zip, null, entries, config32)
        }

        private val IMAGE_EXTS = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "avif")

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
private fun readBitmap(input: InputStream, reqWidth: Int, sub: Rect?, config32: Boolean = true): Bitmap? {
    val bytes = input.readBytes()
    if (bytes.isEmpty()) return null

    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

    val opts = BitmapFactory.Options().apply {
        // 关 32 位就是 RGB_565：省一半内存，代价是渐变带会出现可见色阶
        inPreferredConfig = if (config32) Bitmap.Config.ARGB_8888 else Bitmap.Config.RGB_565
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
