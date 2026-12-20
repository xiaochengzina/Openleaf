package com.openleaf.reader.scan

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.openleaf.reader.util.NaturalSort
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext

/**
 * 扫描一个 SAF 目录树，得到漫画与章节列表。规则：
 *
 * - 树下的**目录** = 一部漫画；树下的**压缩包 / PDF / EPUB 文件** = 单本漫画。
 * - 漫画目录下若存在子目录，则每个子目录 / 压缩包是一个章节；
 *   若没有子目录，则整个目录算一个章节。
 * - `loadNestedImages = true` 时，章节内的更深目录也会被收进来（旧包同名配置项）。
 */
class LibraryScanner(
    private val context: Context,
    private val loadNestedImages: Boolean = false,
) {

    suspend fun scan(treeUri: Uri): List<ScannedComic> = withContext(Dispatchers.IO) {
        val root = DocumentFile.fromTreeUri(context, treeUri) ?: return@withContext emptyList()
        val children = root.listFiles().toList()

        val fromFolders = children.filter { it.isDirectory }
            .mapNotNull { scanComic(it, treeUri.toString()) }

        val fromFiles = children.filter { !it.isDirectory && isComicFile(it.name) }
            .mapNotNull { file ->
                val name = file.name ?: return@mapNotNull null
                val type = ChapterType.of(ext(name))
                val pages = listOfNotNull(file.uri.toString())
                ScannedComic(
                    name = baseName(name),
                    sortName = NaturalSort.key(baseName(name)),
                    uri = file.uri.toString(),
                    coverUri = null,
                    chapters = listOf(ScannedChapter(baseName(name), type.id, file.uri.toString(), pages)),
                )
            }

        (fromFolders + fromFiles).sortedBy { it.sortName }
    }

    private suspend fun scanComic(dir: DocumentFile, treeUri: String): ScannedComic? {
        coroutineContext.ensureActive()
        val dirName = dir.name ?: return null
        val children = dir.listFiles().toList()

        val subDirs = children.filter { it.isDirectory }.sortedWith(compareBy { NaturalSort.key(it.name ?: "") })
        val looseImages = children.filter { it.isFile && isImage(it.name) }
            .sortedWith(compareBy { NaturalSort.key(it.name ?: "") })

        val chapters = mutableListOf<ScannedChapter>()

        if (subDirs.isNotEmpty()) {
            for (sub in subDirs) {
                val pages = collectImages(sub)
                if (pages.isNotEmpty()) {
                    chapters += ScannedChapter(sub.name ?: "", ChapterType.Folder.id,
                        sub.uri.toString(), pages)
                }
            }
            // 目录下的压缩包也是章节
            children.filter { it.isFile && isArchiveLike(it.name) }
                .sortedWith(compareBy { NaturalSort.key(it.name ?: "") })
                .forEach { f ->
                    chapters += ScannedChapter(
                        baseName(f.name ?: ""),
                        ChapterType.of(ext(f.name ?: "")).id,
                        f.uri.toString(),
                        listOf(f.uri.toString()),
                    )
                }
        }
        if (chapters.isEmpty() && looseImages.isNotEmpty()) {
            chapters += ScannedChapter(dirName, ChapterType.Folder.id,
                dir.uri.toString(), looseImages.map { it.uri.toString() })
        }
        if (chapters.isEmpty()) return null

        return ScannedComic(
            name = dirName,
            sortName = NaturalSort.key(dirName),
            uri = dir.uri.toString(),
            coverUri = chapters.firstOrNull()?.pages?.firstOrNull(),
            chapters = chapters,
        )
    }

    private suspend fun collectImages(dir: DocumentFile): List<String> {
        val files = dir.listFiles()
        val images = files.filter { it.isFile && isImage(it.name) }
            .sortedWith(compareBy { NaturalSort.key(it.name ?: "") })
            .map { it.uri.toString() }
        if (images.isNotEmpty() && !loadNestedImages) return images

        val nested = files.filter { it.isDirectory }
            .sortedWith(compareBy { NaturalSort.key(it.name ?: "") })
            .flatMap { collectImages(it) }
        return images + nested
    }

    private fun isImage(name: String?) = name != null && ext(name) in NaturalSort.IMAGE_EXTS
    private fun isArchiveLike(name: String?) = name != null && ext(name) in NaturalSort.ARCHIVE_EXTS
    private fun isComicFile(name: String?) = name != null && ext(name) in NaturalSort.ARCHIVE_EXTS
    private fun ext(name: String) = name.substringAfterLast('.', "").lowercase()
    private fun baseName(name: String) = name.substringBeforeLast('.')
}
