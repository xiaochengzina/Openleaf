package com.openleaf.reader.reader

import org.junit.Assert.assertEquals
import org.junit.Test

class ChapterLayoutTest {

    private val cfg = ReaderConfig(splitWideImages = true)

    @Test
    fun portraitPagesStaySingle() {
        val layout = ChapterLayout.build(List(5) { 1080 to 2400 }, cfg)
        assertEquals(5, layout.size)
        assertEquals(listOf(0, 1, 2, 3, 4), layout.map { it.sourcePage })
        assertTrueAllSingle(layout)
    }

    @Test
    fun landscapePagesAreSplit() {
        val layout = ChapterLayout.build(List(2) { 2400 to 1200 }, cfg)
        // 2:1 的横图 -> 每页 2 段
        assertEquals(4, layout.size)
        assertEquals(listOf(0, 0, 1, 1), layout.map { it.sourcePage })
        assertEquals(listOf(0, 1, 0, 1), layout.map { it.part })
        assertTrueAll(layout) { it.parts == 2 }
    }

    @Test
    fun splitDisabledKeepsOneToOne() {
        val layout = ChapterLayout.build(List(3) { 2400 to 600 }, cfg.copy(splitWideImages = false))
        assertEquals(3, layout.size)
        assertTrueAll(layout) { it.parts == 1 }
    }

    @Test
    fun unknownBoundsAreNotSplit() {
        val layout = ChapterLayout.build(listOf(null, 2400 to 800), cfg)
        // null 尺寸保守地不分屏(1 段)，2400x800 比例 3 -> 3 段，合计 4
        assertEquals(4, layout.size)
        assertEquals(PageRef(0, 0, 1), layout[0])
        assertEquals(listOf(1, 1, 1), layout.drop(1).map { it.sourcePage })
        assertEquals(listOf(0, 1, 2), layout.drop(1).map { it.part })
    }

    @Test
    fun partCountIsCapped() {
        val layout = ChapterLayout.build(listOf(4000 to 200), cfg)   // 比例 20
        assertEquals(4, layout.size)                                  // 上限 4 段
    }

    @Test
    fun indexHelpersRoundTrip() {
        val layout = ChapterLayout.build(List(2) { 2400 to 1200 }, cfg)
        assertEquals(1, ChapterLayout.sourceIndexOf(layout, 3))
        assertEquals(2, ChapterLayout.displayIndexOfSource(layout, 1))
        assertEquals(null, ChapterLayout.sourceIndexOf(layout, 99))
    }

    private fun assertTrueAll(list: List<PageRef>, p: (PageRef) -> Boolean) {
        org.junit.Assert.assertTrue(list.all(p))
    }

    private fun assertTrueAllSingle(list: List<PageRef>) {
        org.junit.Assert.assertTrue(list.all { it.isWhole })
    }
}
