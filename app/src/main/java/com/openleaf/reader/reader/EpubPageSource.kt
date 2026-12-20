package com.openleaf.reader.reader

import android.content.Context
import java.io.File
import java.util.zip.ZipFile

/**
 * EPUB 章节。漫画型 EPUB 的 spine 就是一串图片，按 spine 顺序交给
 * [ArchivePageSource] 解码；纯文本 EPUB 会退化成按自然序取包内图片。
 */
object EpubPageSource {

    operator fun invoke(context: Context, archiveUri: String, maxCacheGb: Int = 2, config32: Boolean = true): PageSource? {
        val file = ArchiveCache.localCopy(context, archiveUri) ?: return null
        ArchiveCache.enforceLimit(context, maxCacheGb)

        val pages = runCatching { pagesOf(file) }.getOrDefault(emptyList())
        return ArchivePageSource.fromEntries(context, archiveUri, pages, maxCacheGb, config32)
            ?: ArchivePageSource(context, archiveUri, maxCacheGb, config32)
    }

    /** container.xml -> OPF -> spine 图片；缺件或无图时返回空表 */
    internal fun pagesOf(file: File): List<String> = ZipFile(file).use { zip ->
        val entries = zip.entries().asSequence().filter { !it.isDirectory }.map { it.name }.toList()
        val containerName = entries.firstOrNull { it.equals("META-INF/container.xml", ignoreCase = true) }
            ?: return@use emptyList()
        val opfPath = EpubIndex.rootFilePath(zip.readText(containerName)) ?: return@use emptyList()
        val opfName = entries.firstOrNull { it.equals(opfPath, ignoreCase = true) }
            ?: entries.firstOrNull { it.endsWith("/" + opfPath.substringAfterLast('/'), ignoreCase = true) }
            ?: return@use emptyList()
        EpubIndex.imagePages(zip.readText(opfName), entries, opfName, ArchivePageSource::naturalKey)
    }

    private fun ZipFile.readText(name: String): String =
        runCatching { getEntry(name)?.let { e -> getInputStream(e).bufferedReader().use { it.readText() } } }
            .getOrNull().orEmpty()
}
