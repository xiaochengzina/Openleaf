package com.openleaf.reader.util

import android.graphics.Bitmap

/**
 * 位图边缘分析。先缩到 <=256 再检测，避免在滚动线程上对 4000px 长图做全图扫描。
 * 结果以原图坐标返回，可直接交给 BitmapRegionDecoder。
 */
object EdgeAnalysis {

    private const val MAX_SAMPLE = 256

    /**
     * @return 四边白边像素数（原图坐标）；无法分析返回 null
     */
    fun measure(source: Bitmap, blur: Float, ignoreSides: Boolean, protect: Boolean): WhiteEdgeTrim.Insets? {
        val w = source.width
        val h = source.height
        if (w <= 0 || h <= 0) return null

        val down = maxOf(1, maxOf(w, h) / MAX_SAMPLE)
        val sw = maxOf(1, w / down)
        val sh = maxOf(1, h / down)

        val scaled = try {
            Bitmap.createScaledBitmap(source, sw, sh, true)
        } catch (_: Exception) {
            return null
        }

        val px = IntArray(sw * sh)
        scaled.getPixels(px, 0, sw, 0, 0, sw, sh)
        if (scaled !== source) scaled.recycle()

        val ins = WhiteEdgeTrim.detect(px, sw, sh, blur, ignoreSides, protect)
        return WhiteEdgeTrim.Insets(
            top = ins.top * down,
            bottom = ins.bottom * down,
            left = ins.left * down,
            right = ins.right * down,
        )
    }
}
