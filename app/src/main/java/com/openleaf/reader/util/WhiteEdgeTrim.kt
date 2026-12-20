package com.openleaf.reader.util

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * 白边裁剪。旧包对应的配置项：算法类型、白边识别强度、忽略左右两侧、裁剪保护。
 *
 * 这里做成纯函数（输入像素数组），因为位图获取是平台相关、检测算法是纯逻辑，
 * 分开才能单测。
 */
object WhiteEdgeTrim {

    data class Insets(val top: Int, val bottom: Int, val left: Int, val right: Int) {
        val isEmpty get() = top == 0 && bottom == 0 && left == 0 && right == 0
    }

    /**
     * @param pixels ARGB 像素，行优先，长度 >= w*h
     * @param blur 识别强度：越大越容易把内容判成白边（等价于放宽"均匀"的判定带宽）
     * @param ignoreSides 条漫场景下跳过左右检测，避免裁完两侧对不齐
     * @param protect 单边裁剪不超过该方向长度的 10%
     */
    fun detect(
        pixels: IntArray,
        w: Int,
        h: Int,
        blur: Float = 1f,
        ignoreSides: Boolean = true,
        protect: Boolean = true,
    ): Insets {
        if (w <= 0 || h <= 0 || pixels.size < w * h) return Insets(0, 0, 0, 0)

        // 均匀度阈值随强度放宽：blur=1 -> 18，blur=4 -> 72
        val tol = (18f * blur.coerceIn(0.2f, 8f)).toInt().coerceIn(6, 180)

        var top = 0
        while (top < h / 3 && isUniformRow(pixels, w, h, top, horizontal = true, tol = tol)) top++
        var bottom = 0
        while (bottom < h / 3 && isUniformRow(pixels, w, h, h - 1 - bottom, horizontal = true, tol = tol)) bottom++

        var left = 0
        var right = 0
        if (!ignoreSides) {
            while (left < w / 3 && isUniformRow(pixels, w, h, left, horizontal = false, tol = tol)) left++
            while (right < w / 3 && isUniformRow(pixels, w, h, w - 1 - right, horizontal = false, tol = tol)) right++
        }

        if (protect) {
            top = min(top, h / 10)
            bottom = min(bottom, h / 10)
            left = min(left, w / 10)
            right = min(right, w / 10)
        }
        // 别把整张图裁没
        if (top + bottom >= h) return Insets(0, 0, left, right)
        if (left + right >= w) return Insets(top, bottom, 0, 0)
        return Insets(top, bottom, left, right)
    }

    /**
     * 一行（或一列）是否"像白边"：要么整体接近纯白/纯黑，要么整行几乎同色。
     * 采样步长随尺寸放大，保证大图也是 O(常数) 开销。
     */
    private fun isUniformRow(pixels: IntArray, w: Int, h: Int, index: Int, horizontal: Boolean, tol: Int): Boolean {
        val len = if (horizontal) w else h
        val step = max(1, len / 128)
        var mn = 0xFFFFFF
        var mx = 0
        var bright = 0
        var dark = 0
        var n = 0
        var i = 0
        while (i < len) {
            val px = if (horizontal) pixels[index * w + i] else pixels[i * w + index]
            val r = (px shr 16) and 0xFF
            val g = (px shr 8) and 0xFF
            val b = px and 0xFF
            val lum = (r * 3892 + g * 15138 + b * 1544) shr 14
            mn = min(mn, lum)
            mx = max(mx, lum)
            if (lum > 235) bright++
            if (lum < 20) dark++
            n++
            i += step
        }
        if (n == 0) return false
        val spread = mx - mn
        // 整行同色（spread 小）或整体接近纯白/纯黑
        return spread <= tol || bright * 100 / n >= 92 || dark * 100 / n >= 92
    }

    /** 供调用方把裁剪结果换算成实际区域 */
    fun cropRect(w: Int, h: Int, ins: Insets): IntArray =
        intArrayOf(ins.left, ins.top, max(ins.left, w - ins.right), max(ins.top, h - ins.bottom))

    /** 计算缩放后应落在屏幕上的位置，用于"图片宽度铺满屏宽" */
    fun fitWidth(srcW: Int, srcH: Int, targetW: Int): Pair<Int, Int> {
        if (srcW <= 0 || targetW <= 0) return srcW to srcH
        val outW = min(srcW, targetW)
        val outH = max(1, (srcH.toLong() * outW / srcW).toInt())
        return outW to outH
    }

    /** 长图分屏：按份数切，误差控制在 1px 内 */
    fun splitRanges(height: Int, parts: Int): List<IntRange> {
        if (height <= 0 || parts <= 1) return listOf(0 until max(height, 0))
        val step = height / parts
        val out = ArrayList<IntRange>(parts)
        var start = 0
        for (i in 0 until parts) {
            val end = if (i == parts - 1) height else min(height, start + step)
            if (end > start) out += start until end
            start = end
        }
        return out
    }

    /** 相邻边界差异，用于判断"这张图需不需要分割"（宽度大于高度才分） */
    fun shouldSplit(w: Int, h: Int, enabled: Boolean): Boolean =
        enabled && w > h && abs(w - h) > 0
}
