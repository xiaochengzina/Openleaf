package com.openleaf.reader.scan

/** 扫描结果：一部漫画由若干章节组成，章节由若干"页"组成。 */
data class ScannedComic(
    val name: String,
    /** 用于排序的稳定键，对应旧包 sort_name 的角色 */
    val sortName: String,
    val uri: String,
    /** 封面：目录内第一张图或压缩包内第一张图，缺失为 null */
    val coverUri: String?,
    val chapters: List<ScannedChapter>,
)

data class ScannedChapter(
    val name: String,
    /** 0 = 目录, 1 = 压缩包, 2 = PDF, 3 = EPUB */
    val type: Int,
    val path: String,
    val pages: List<String>,
) {
    val imageCount: Int get() = pages.size
}

enum class ChapterType(val id: Int) {
    Folder(0), Archive(1), Pdf(2), Epub(3);

    companion object {
        fun of(ext: String): ChapterType = when (ext.lowercase()) {
            "pdf" -> Pdf
            "epub" -> Epub
            "zip", "cbz", "cbr" -> Archive
            else -> Folder
        }
    }
}
