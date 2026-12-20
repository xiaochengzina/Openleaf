package com.openleaf.reader.reader

/**
 * 一页"源图"可能因为分屏被拆成多个显示页。用 (源页, 序号, 总份数) 表示一个显示页。
 */
data class PageRef(val sourcePage: Int, val part: Int = 0, val parts: Int = 1) {
    val isWhole get() = parts == 1
}

/**
 * 根据每页原始尺寸和配置生成分页表。
 *
 * 分屏只在"宽 > 高"且开关打开时生效（与旧包 `show_type_split_tip` 描述一致）。
 */
object ChapterLayout {

    fun build(bounds: List<Pair<Int, Int>?>, config: ReaderConfig): List<PageRef> {
        val out = ArrayList<PageRef>(bounds.size)
        bounds.forEachIndexed { index, b ->
            val parts = if (b != null && config.splitWideImages && b.first > b.second) {
                // 份数按宽高比推算，至少 2，最多 4，避免切出细条
                (b.first / maxOf(1, b.second)).coerceIn(2, 4)
            } else 1
            for (p in 0 until parts) out += PageRef(index, p, parts)
        }
        return out
    }

    /** 显示页序号 -> 源页序号（跳章节时用） */
    fun sourceIndexOf(layout: List<PageRef>, displayIndex: Int): Int? =
        layout.getOrNull(displayIndex)?.sourcePage

    /** 源页 -> 该页第一个显示页 */
    fun displayIndexOfSource(layout: List<PageRef>, sourcePage: Int): Int =
        layout.indexOfFirst { it.sourcePage == sourcePage }
}
