package com.openleaf.reader.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ViewportTest {

    private fun strip(h: Int = 4000, w: Int = 1080, vh: Int = 1920, off: Int = 0, zoom: Float = 1f) =
        StripViewport(imageHeight = h, imageWidth = w, viewportHeight = vh, offset = off, zoom = zoom)

    @Test
    fun offsetClampsToScrollableRange() {
        assertEquals(2080, strip().maxOffset)                 // 4000 - 1920
        assertEquals(2080, strip().withOffset(9999).offset)   // 到底
        assertEquals(0, strip(off = 500).withOffset(-100).offset)
    }

    @Test
    fun visibleRangeMapsBackToImageSpace() {
        val v = strip(off = 1000, zoom = 1f)
        assertEquals(1000..2920, v.visibleImageRange())
    }

    @Test
    fun zoomKeepsAnchorFixedOnScreen() {
        // 在屏幕 y=500 处放大到 2x，该点的图片坐标不应改变
        val base = strip(off = 800, zoom = 1f)
        val anchoredImage = (base.offset + 500) / base.zoom
        val zoomed = base.withZoom(2f, anchorScreenY = 500)
        val afterImage = (zoomed.offset + 500) / zoomed.zoom
        assertEquals(anchoredImage, afterImage, 1.5)
        assertEquals(2f, zoomed.zoom, 0.0001)
    }

    @Test
    fun zoomIsCapped() {
        assertEquals(6f, strip().withZoom(99f, 0).zoom, 0.0001)
        assertEquals(1f, strip().withZoom(0.2f, 0).zoom, 0.0001)
    }

    @Test
    fun flipStepFollowsLengthSetting() {
        val v = strip(off = 0)
        assertEquals(1920, v.flipForward(1080, AutoFlipLength.ScreenHeight, 3000).offset)
        assertEquals(960, v.flipForward(1080, AutoFlipLength.HalfScreen, 3000).offset)
        assertEquals(3000, v.flipForward(1080, AutoFlipLength.ImageHeight, 3000).offset)
    }

    @Test
    fun trimProtectLimitsEdgeToTenPercent() {
        assertEquals(400, StripViewport.clampTrim(400, 4000, protect = true))
        assertEquals(900, StripViewport.clampTrim(900, 4000, protect = false))
        // 超过 10% 时压回 400
        assertEquals(400, StripViewport.clampTrim(1500, 4000, protect = true))
    }

    @Test
    fun pagerWalksAndSignalsChapterEdge() {
        val p = Pager(pageCount = 3)
        assertEquals(1, p.next())
        assertEquals(2, p.next())
        // 末尾返回 null -> 交给上层决定是否切章节
        assertEquals(null, p.next())
        assertEquals(1, p.prev())
    }

    @Test
    fun tapRegionsRespectRtlAndDiagonal() {
        val ltr = Pager(pageCount = 5, rtl = false, page = 2)
        // 左右模式：右半前进
        assertEquals(3, ltr.pageForTap(900, 500, 1080, 1920, ClickFlip.LeftRight, false))
        assertEquals(1, ltr.pageForTap(100, 500, 1080, 1920, ClickFlip.LeftRight, false))
        // RTL 镜像
        val rtl = Pager(pageCount = 5, rtl = true, page = 2)
        assertEquals(1, rtl.pageForTap(900, 500, 1080, 1920, ClickFlip.LeftRight, false))
        // 对角(左下-右上)：右上与左下为前进
        val diag = Pager(pageCount = 5, page = 2)
        assertEquals(3, diag.pageForTap(900, 100, 1080, 1920, ClickFlip.DiagonalBL_TR, false))
        assertEquals(3, diag.pageForTap(100, 1800, 1080, 1920, ClickFlip.DiagonalBL_TR, false))
        assertEquals(1, diag.pageForTap(900, 1800, 1080, 1920, ClickFlip.DiagonalBL_TR, false))
        // 关闭时不响应
        assertEquals(null, diag.pageForTap(900, 100, 1080, 1920, ClickFlip.Off, false))
    }

    @Test
    fun horizontalSwipeGateUsesResistance() {
        // 阻力 1：45 度以内算水平
        assertTrue(isHorizontalSwipe(dx = 100, dy = 90, crossResistance = 1f))
        assertFalse(isHorizontalSwipe(dx = 100, dy = 200, crossResistance = 1f))
        // 阻力 3：必须更贴近水平
        assertFalse(isHorizontalSwipe(dx = 100, dy = 90, crossResistance = 3f))
        assertTrue(isHorizontalSwipe(dx = 100, dy = 20, crossResistance = 3f))
    }

    @Test
    fun flingDistanceGrowsWithPowerAndIsBounded() {
        val low = flingTargetDistance(4000f, power = 1f, viewportHeight = 1920)
        val high = flingTargetDistance(4000f, power = 3f, viewportHeight = 1920)
        assertTrue(high > low)
        assertTrue(high <= 1920 * 6)
    }
}
