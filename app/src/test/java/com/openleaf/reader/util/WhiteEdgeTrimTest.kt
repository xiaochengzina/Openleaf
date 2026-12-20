package com.openleaf.reader.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WhiteEdgeTrimTest {

    /** 生成 w*h 像素：外圈 border 像素为白色，内部为深色内容 */
    private fun framed(w: Int, h: Int, border: Int, content: Int = 0xFF202020.toInt()): IntArray {
        val px = IntArray(w * h) { content }
        for (y in 0 until h) for (x in 0 until w) {
            if (y < border || y >= h - border || x < border || x >= w - border) px[y * w + x] = 0xFFFFFFFF.toInt()
        }
        return px
    }

    @Test
    fun trimsTopAndBottomWhiteRows() {
        val px = framed(64, 200, border = 10)
        val ins = WhiteEdgeTrim.detect(px, 64, 200, blur = 1f, ignoreSides = true, protect = true)
        assertEquals(10, ins.top)
        assertEquals(10, ins.bottom)
        assertEquals(0, ins.left)   // 忽略两侧
        assertEquals(0, ins.right)
    }

    @Test
    fun ignoreSidesSkipsLeftRightDetection() {
        val px = framed(200, 64, border = 12)
        val withSides = WhiteEdgeTrim.detect(px, 200, 64, blur = 1f, ignoreSides = false, protect = true)
        assertEquals(12, withSides.left)
        assertEquals(12, withSides.right)
        val without = WhiteEdgeTrim.detect(px, 200, 64, blur = 1f, ignoreSides = true, protect = true)
        assertEquals(0, without.left)
        assertEquals(0, without.right)
    }

    @Test
    fun protectCapsTrimAtTenPercent() {
        // 150 高的图，前 60 行都是白 -> 无保护会裁 40%，有保护只能裁 15
        val px = IntArray(32 * 150) { if (it / 32 < 60) 0xFFFFFFFF.toInt() else 0xFF101010.toInt() }
        val capped = WhiteEdgeTrim.detect(px, 32, 150, blur = 1f, ignoreSides = true, protect = true)
        assertEquals(15, capped.top)
        val uncapped = WhiteEdgeTrim.detect(px, 32, 150, blur = 1f, ignoreSides = true, protect = false)
        assertTrue(uncapped.top > capped.top)
    }

    @Test
    fun contentHeavyImageIsNotTrimmed() {
        val px = IntArray(64 * 64) { i -> ((i * 2654435761L) and 0xFFFFFF).toInt() }
        val ins = WhiteEdgeTrim.detect(px, 64, 64, blur = 1f, ignoreSides = false, protect = true)
        assertTrue(ins.isEmpty)
    }

    @Test
    fun higherBlurToleranceTrimsMore() {
        // 顶部 8 行是"接近白但有轻微噪声"，低强度认不出、高强度认得出
        val px = framed(64, 200, border = 8)
        for (i in 0 until 8 * 64) px[i] = (0xFF - (i % 12)).let { 0xFF000000.toInt() or (it shl 16) or (it shl 8) or it }
        val strict = WhiteEdgeTrim.detect(px, 64, 200, blur = 0.3f, ignoreSides = true, protect = true)
        val loose = WhiteEdgeTrim.detect(px, 64, 200, blur = 6f, ignoreSides = true, protect = true)
        assertTrue(loose.top >= strict.top)
    }

    @Test
    fun splitRangesCoverWholeImage() {
        val parts = WhiteEdgeTrim.splitRanges(1000, 3)
        assertEquals(3, parts.size)
        assertEquals(0, parts.first().first)
        assertEquals(1000, parts.last().last + 1)
        assertEquals(1000, parts.sumOf { it.last - it.first + 1 })
    }

    @Test
    fun splitWideOnlyForLandscapeImages() {
        assertTrue(WhiteEdgeTrim.shouldSplit(4000, 1080, enabled = true))   // 宽>高才分
        assertFalse(WhiteEdgeTrim.shouldSplit(1080, 4000, enabled = true))  // 竖图不分
        assertFalse(WhiteEdgeTrim.shouldSplit(1080, 400, enabled = false))  // 开关关掉
    }

    @Test
    fun fitWidthKeepsAspect() {
        val (w, h) = WhiteEdgeTrim.fitWidth(2160, 3240, 1080)
        assertEquals(1080, w)
        assertEquals(1620, h)
    }
}
