package com.openleaf.reader.reader

/**
 * EPUB 页面索引。
 *
 * 只做"把 spine 里的图片按阅读顺序排出来"这一件事——漫画 EPUB 基本是一页一张图。
 * 纯文本 EPUB 不在射程内（那是排版引擎的活），这里会退化成"没有图片"。
 *
 * 解析用属性级扫描而不是 DOM：OPF 里属性顺序不固定、命名空间前缀也不固定，
 * 但我们只关心 item/itemref/full-path 这几个属性。
 */
object EpubIndex {

    data class Item(val id: String, val href: String, val mediaType: String)

    private val IMAGE_TYPES = setOf(
        "image/jpeg", "image/jpg", "image/png", "image/webp", "image/gif", "image/bmp", "image/avif",
    )

    fun rootFilePath(containerXml: String): String? =
        attr(containerXml, "full-path") ?: attr(containerXml, "fullpath")

    fun manifest(opf: String): List<Item> {
        val out = ArrayList<Item>()
        for (tag in Regex("<item\\b[^>]*>").findAll(opf)) {
            val t = tag.value
            val id = attr(t, "id") ?: continue
            val href = attr(t, "href") ?: continue
            val type = (attr(t, "media-type") ?: attr(t, "mediatype") ?: "").lowercase()
            out += Item(id, href, type)
        }
        return out
    }

    fun spine(opf: String): List<String> =
        Regex("<itemref\\b[^>]*>").findAll(opf).mapNotNull { attr(it.value, "idref") }.toList()

    /**
     * 按 spine 顺序取图片；zip 里不存在或没有图片时，退回按自然序排列的全部图片条目。
     *
     * @param entries zip 内条目名（原样，含目录前缀）
     */
    fun imagePages(
        opf: String,
        entries: List<String>,
        opfPath: String,
        naturalKey: (String) -> String,
    ): List<String> {
        val byName = entries.associateBy { it.lowercase() }
        val ordered = ArrayList<String>()
        val items = manifest(opf).associateBy { it.id }
        for (idref in spine(opf)) {
            val item = items[idref] ?: continue
            if (item.mediaType.isNotEmpty() && item.mediaType !in IMAGE_TYPES) continue
            val name = resolve(item.href, opfPath)?.lowercase()?.let { byName[it] } ?: continue
            ordered += name
        }
        if (ordered.isNotEmpty()) return ordered.distinct()

        val fallback = entries.filter {
            it.substringAfterLast('.', "").lowercase() in IMAGE_EXTS
        }.sortedBy(naturalKey)
        return fallback
    }

    /** href 可能带 ../、./ 和 URL 转义；相对基准是 OPF 自己所在目录 */
    fun resolve(href: String, opfPath: String): String? {
        val clean = href.substringBefore('#').substringBefore('?')
        if (clean.isEmpty()) return null
        val decoded = runCatching { java.net.URLDecoder.decode(clean, "UTF-8") }.getOrDefault(clean)
        val base = opfPath.substringBeforeLast('/', "")
        val joined = if (base.isEmpty() || decoded.startsWith("/")) decoded else "$base/$decoded"
        val parts = ArrayList<String>()
        for (seg in joined.trimStart('/').split('/')) {
            when {
                seg.isEmpty() || seg == "." -> Unit
                seg == ".." -> parts.removeLastOrNull()
                else -> parts += seg
            }
        }
        return parts.joinToString("/").ifEmpty { null }
    }

    private val IMAGE_EXTS = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "avif")

    private fun attr(tag: String, name: String): String? {
        val m = Regex("\\b$name\\s*=\\s*\"([^\"]*)\"").find(tag)
            ?: Regex("\\b$name\\s*=\\s*'([^']*)'").find(tag)
        return m?.groupValues?.get(1)
    }
}
