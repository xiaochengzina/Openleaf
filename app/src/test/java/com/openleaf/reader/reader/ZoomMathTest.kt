package com.openleaf.reader.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ZoomMathTest {

    private val vpW = 1080f
    private val vpH = 1920f
    private val identity = ZoomMath.Transform(1f, 0f, 0f)

    private fun anchorOf(t: ZoomMath.Transform, px: Float, py: Float) =
        ZoomMath.contentPoint(t, px, py, vpW, vpH)

    @Test
    fun anchorStaysOnSameContentPoint() {
        val t = ZoomMath.zoomAt(identity, 2f, 300f, 800f, viewportW = vpW, viewportH = vpH)
        val before = anchorOf(identity, 300f, 800f)
        val after = anchorOf(t, 300f, 800f)
        assertEquals(before.first, after.first, 0.5f)
        assertEquals(before.second, after.second, 0.5f)
        assertEquals(2f, t.scale, 0.0001f)
    }

    /** 锚点解算必须相对视口中心：用左上角会在 2 倍时漂掉半屏 */
    @Test
    fun anchorOffsetIsRelativeToCenter() {
        val t = ZoomMath.zoomAt(identity, 2f, vpW / 2f, vpH / 2f, viewportW = vpW, viewportH = vpH)
        assertEquals(0f, t.x, 0.001f)
        assertEquals(0f, t.y, 0.001f)

        val edge = ZoomMath.zoomAt(identity, 2f, 0f, 0f, viewportW = vpW, viewportH = vpH)
        assertEquals(vpW / 2f, edge.x, 0.5f)
        assertEquals(vpH / 2f, edge.y, 0.5f)
    }

    @Test
    fun screenAndContentPointsRoundTrip() {
        val t = ZoomMath.Transform(2.5f, -120f, 340f)
        val (ix, iy) = anchorOf(t, 777f, 1234f)
        val (sx, sy) = ZoomMath.screenPoint(t, ix, iy, vpW, vpH)
        assertEquals(777f, sx, 0.5f)
        assertEquals(1234f, sy, 0.5f)
    }

    @Test
    fun scaleIsCapped() {
        val t = ZoomMath.zoomAt(identity, 99f, 500f, 500f, viewportW = vpW, viewportH = vpH)
        assertEquals(6f, t.scale, 0.0001f)
        val low = ZoomMath.zoomAt(ZoomMath.Transform(3f, 0f, 0f), 0.1f, 500f, 500f, viewportW = vpW, viewportH = vpH)
        assertEquals(1f, low.scale, 0.0001f)
    }

    @Test
    fun panCannotRevealBlackEdge() {
        val zoomed = ZoomMath.Transform(2f, 0f, 0f)
        val dragged = ZoomMath.pan(zoomed, 99999f, 99999f, vpW, vpH)
        // 内容刚好铺满视口时，2x 最多可平移 (1080*2-1080)/2 = 540
        assertEquals(540f, dragged.x, 0.5f)
        assertEquals(960f, dragged.y, 0.5f)
        val other = ZoomMath.pan(zoomed, -99999f, -99999f, vpW, vpH)
        assertEquals(-540f, other.x, 0.5f)
        assertEquals(-960f, other.y, 0.5f)
    }

    /** 长图按宽铺满时内容比视口高得多，纵向可平移范围要按内容算，否则拖不到页尾 */
    @Test
    fun tallContentPansFurtherVerticallyThanHorizontally() {
        val zoomed = ZoomMath.Transform(2f, 0f, 0f)
        val dragged = ZoomMath.pan(zoomed, 0f, -99999f, vpW, vpH, contentW = vpW, contentH = 4000f)
        assertEquals(-(4000f * 2f - vpH) / 2f, dragged.y, 0.5f)
        assertEquals(0f, dragged.x, 0.001f)
    }

    /** 1x 下也要能纵向拖到页尾；内容不超高时位移被钳成 0 */
    @Test
    fun tallContentPansAtOneTimes() {
        val one = ZoomMath.Transform(1f, 0f, 0f)
        val panned = ZoomMath.pan(one, 0f, -600f, vpW, vpH, contentW = vpW, contentH = 4000f)
        assertEquals(-600f, panned.y, 0.5f)
        assertEquals(1f, panned.scale, 0.001f)

        val fits = ZoomMath.pan(one, 0f, -600f, vpW, vpH)
        assertEquals(0f, fits.y, 0.001f)
    }

    @Test
    fun returningToOneClearsTranslation() {
        val t = ZoomMath.Transform(1.0001f, 120f, 300f)
        val r = ZoomMath.resetIfIdentity(t)
        assertEquals(0f, r.x, 0.0001f)
        assertEquals(0f, r.y, 0.0001f)
    }

    @Test
    fun toggleAlternatesBetweenOneAndFactor() {
        assertEquals(2.5f, ZoomMath.toggleScale(1f, 2.5f), 0.0001f)
        assertEquals(1f, ZoomMath.toggleScale(2.5f, 2.5f), 0.0001f)
        // 非法倍率被夹回可用区间
        assertEquals(1f, ZoomMath.toggleScale(1f, 0.2f), 0.0001f)
        assertEquals(6f, ZoomMath.toggleScale(1f, 40f), 0.0001f)
    }

    @Test
    fun noZoomPanIsNoOp() {
        val t = ZoomMath.pan(identity, 400f, 900f, vpW, vpH)
        assertEquals(0f, t.x, 0.0001f)
        assertEquals(0f, t.y, 0.0001f)
    }

    @Test
    fun clampKeepsValuesWithinBounds() {
        val t = ZoomMath.Transform(3f, 99999f, -99999f)
        val c = ZoomMath.clamp(t, vpW, vpH)
        assertTrue(c.x <= (vpW * 3 - vpW) / 2f + 0.5f)
        assertTrue(c.y >= -(vpH * 3 - vpH) / 2f - 0.5f)
    }
}
