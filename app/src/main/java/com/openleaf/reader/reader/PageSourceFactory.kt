package com.openleaf.reader.reader

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.openleaf.reader.util.NaturalSort
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 章节只存了 path/type（与旧包 mh_child 一致），页列表在打开时按 path 还原：
 * 目录章节要重新列举 SAF 子项，压缩包章节直接按条目建索引。
 */
object PageSourceFactory {

    const val TYPE_FOLDER = 0
    const val TYPE_ARCHIVE = 1
    const val TYPE_PDF = 2
    const val TYPE_EPUB = 3

    suspend fun create(
        context: Context,
        type: Int,
        path: String,
        loadNestedImages: Boolean = false,
        maxArchiveCacheGb: Int = 2,
        config32: Boolean = true,
    ): PageSource = when (type) {
        TYPE_FOLDER -> FolderPageSource(context, pagesOfFolder(context, path, loadNestedImages), config32)
        TYPE_ARCHIVE -> ArchivePageSource(context, path, maxArchiveCacheGb, config32)
            ?: FolderPageSource(context, emptyList())
        TYPE_PDF -> PdfPageSource(context, path) ?: FolderPageSource(context, emptyList())
        TYPE_EPUB -> EpubPageSource(context, path, maxArchiveCacheGb, config32)
            ?: FolderPageSource(context, emptyList())
        else -> FolderPageSource(context, emptyList())
    }

    private suspend fun pagesOfFolder(
        context: Context,
        folderUri: String,
        nested: Boolean,
    ): List<String> = withContext(Dispatchers.IO) {
        val dir = DocumentFile.fromTreeUri(context, Uri.parse(folderUri)) ?: return@withContext emptyList()
        collect(dir, nested)
    }

    private fun collect(dir: DocumentFile, nested: Boolean): List<String> {
        val children = dir.listFiles().toList()
        val images = children.filter { it.isFile && isImage(it.name) }
            .sortedWith(compareBy { NaturalSort.key(it.name ?: "") })
            .map { it.uri.toString() }
        if (images.isNotEmpty() && !nested) return images
        val sub = children.filter { it.isDirectory }
            .sortedWith(compareBy { NaturalSort.key(it.name ?: "") })
            .flatMap { collect(it, nested = true) }
        return images + sub
    }

    private fun isImage(name: String?) =
        name != null && name.substringAfterLast('.', "").lowercase() in NaturalSort.IMAGE_EXTS
}
