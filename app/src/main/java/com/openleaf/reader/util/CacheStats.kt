package com.openleaf.reader.util

import android.content.Context
import java.io.File

/**
 * 缓存占用统计与清理。分两类是旧包的口径：
 * 压缩包落盘副本（可重建）和图片磁盘缓存（可重建），删了都只是重新下载/解码一次。
 */
object CacheStats {

    fun archiveDir(context: Context): File = File(context.cacheDir, "archives")

    /** Coil 的磁盘缓存目录名随版本变过，按前缀找比写死可靠 */
    fun imageDirs(context: Context): List<File> =
        context.cacheDir.listFiles()?.filter {
            it.isDirectory && it.name.startsWith("image")
        }.orEmpty()

    fun sizeOf(dir: File): Long = if (!dir.exists()) 0L else dir.walkBottomUp().filter { it.isFile }.sumOf { it.length() }

    fun archiveBytes(context: Context) = sizeOf(archiveDir(context))

    fun imageBytes(context: Context) = imageDirs(context).sumOf { sizeOf(it) }

    /** 返回释放的字节数 */
    fun clearArchives(context: Context): Long {
        val dir = archiveDir(context)
        val n = sizeOf(dir)
        dir.deleteRecursively()
        return n
    }

    fun clearImages(context: Context): Long {
        var n = 0L
        imageDirs(context).forEach { n += sizeOf(it); it.deleteRecursively() }
        return n
    }
}
