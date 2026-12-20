package com.openleaf.reader.reader

import android.content.Context
import android.net.Uri
import java.io.File

/**
 * 把 SAF 压缩包落到应用缓存，供 ZipFile 随机访问。
 * 以 uri 哈希 + 大小为键，重复打开同一包不再复制。
 */
object ArchiveCache {

    private const val DIR = "archives"

    fun localCopy(context: Context, uriText: String): File? {
        val uri = Uri.parse(uriText)
        val size = querySize(context, uri)
        val key = "${uri.encodedPath?.hashCode()?.and(0x7FFFFFF)?.toString(16)}_${size ?: 0}"
        val dir = File(context.cacheDir, DIR).apply { mkdirs() }
        val ext = uri.lastPathSegment?.substringAfterLast('.', "zip")?.lowercase() ?: "zip"
        val out = File(dir, "$key.$ext")

        if (out.isFile && out.length() > 0 && (size == null || out.length() == size)) return out

        return runCatching {
            val tmp = File(dir, "$key.tmp")
            context.contentResolver.openInputStream(uri)?.use { input ->
                tmp.outputStream().use { out2 -> input.copyTo(out2, 128 * 1024) }
            } ?: return@runCatching null
            if (size != null && tmp.length() != size) {
                tmp.delete()
                return@runCatching null
            }
            out.delete()
            if (!tmp.renameTo(out)) {
                tmp.delete()
                return@runCatching null
            }
            out
        }.getOrElse {
            runCatching { out.delete() }
            null
        }
    }

    private fun querySize(context: Context, uri: Uri): Long? = runCatching {
        context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.SIZE), null, null, null)
            ?.use { c ->
                if (c.moveToFirst() && !c.isNull(0)) c.getLong(0) else null
            }
    }.getOrNull()

    /** 缓存上限（GB），超过时按最久未用删除 */
    fun enforceLimit(context: Context, maxGb: Int) =
        trim(File(context.cacheDir, DIR), maxGb.coerceAtLeast(1) * 1024L * 1024L * 1024L)

    /**
     * 保留最近的文件直到累计不超过预算，超出的删掉。当前正在读的那个包刚被
     * 访问过、lastModified 最新，所以不会被自己挤掉。
     */
    fun trim(dir: File, budgetBytes: Long) {
        val files = dir.listFiles()?.sortedByDescending { it.lastModified() } ?: return
        var used = 0L
        for (f in files) {
            used += f.length()
            if (used > budgetBytes) f.delete()
        }
    }
}
