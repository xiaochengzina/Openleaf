package com.openleaf.reader.reader

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

/**
 * 长图（垂直连贯）模式的视口换算。纯计算、无 Android 依赖，便于单测。
 *
 * 坐标系约定：图片空间以像素为单位，原点在图片左上角；视口是屏幕上可见的窗口。
 */
data class StripViewport(
    /** 图片总高度 */
    val imageHeight: Int,
    /** 图片有效宽度（裁剪白边后） */
    val imageWidth: Int,
    /** 可视区高度（像素） */
    val viewportHeight: Int,
    /** 当前顶部在图片空间中的偏移 */
    val offset: Int = 0,
    /** 显示倍率：1 = 图片宽度铺满屏幕宽度 */
    val zoom: Float = 1f,
) {
    /** 图片按当前倍率映射到屏幕后的总高度 */
    val scaledImageHeight: Int
        get() = ceil(imageHeight * scaleFactor).toInt()

    /** 图片宽度铺满视口宽度时对应的倍率基准（这里以 1f 为铺满） */
    private val scaleFactor: Float get() = zoom

    val maxOffset: Int get() = max(0, scaledImageHeight - viewportHeight)

    val normalizedOffset: Int get() = offset.coerceIn(0, maxOffset)

    /** 当前可见区域映射回图片空间的 Rect（top, bottom） */
    fun visibleImageRange(): IntRange {
        if (scaledImageHeight == 0) return 0..0
        val top = (normalizedOffset / scaleFactor).toInt().coerceAtLeast(0)
        val bottom = ((normalizedOffset + viewportHeight) / scaleFactor).toInt()
            .coerceAtMost(imageHeight)
        return top..max(top, bottom)
    }

    fun scrolledBy(dy: Int): StripViewport = copy(offset = normalizedOffset + dy)

    fun withOffset(newOffset: Int): StripViewport = copy(offset = newOffset.coerceIn(0, maxOffset))

    fun withZoom(newZoom: Float, anchorScreenY: Int): StripViewport {
        val z = newZoom.coerceIn(MIN_ZOOM, MAX_ZOOM)
        if (z == zoom) return this
        // 保持锚点在屏幕上不动：先算锚点对应的图片坐标，再反推新偏移
        val anchorImage = (offset + anchorScreenY) / zoom
        val newOffset = (anchorImage * z - anchorScreenY).toInt().coerceIn(0, max(0, ceil(imageHeight * z).toInt() - viewportHeight))
        return copy(zoom = z, offset = newOffset)
    }

    /** 翻一"屏"；length 决定步长来自哪个配置（图片高度 / 半屏 / 一屏） */
    fun flipForward(viewportWidth: Int, length: AutoFlipLength, pageImageHeight: Int): StripViewport {
        val step = when (length) {
            AutoFlipLength.ImageHeight -> pageImageHeight.coerceAtLeast(1)
            AutoFlipLength.HalfScreen -> viewportHeight / 2
            AutoFlipLength.ScreenHeight -> viewportHeight
        }
        return withOffset(normalizedOffset + step)
    }

    companion object {
        const val MIN_ZOOM = 1f
        const val MAX_ZOOM = 6f

        /** 白边裁剪保护：单边不超过图片长度的 10%（旧包同名行为） */
        fun clampTrim(edgePx: Int, imageLengthPx: Int, protect: Boolean): Int =
            if (!protect) edgePx else min(edgePx, imageLengthPx / 10)
    }
}

/**
 * 分页（水平）模式下的页序与相邻页计算。
 */
class Pager(
    val pageCount: Int,
    val rtl: Boolean = false,
    var page: Int = 0,
) {
    val hasNext: Boolean get() = page < pageCount - 1
    val hasPrev: Boolean get() = page > 0

    /** 返回翻页后的新页码；越界返回 null 表示需要切换章节 */
    fun next(): Int? = if (hasNext) ++page else null
    fun prev(): Int? = if (hasPrev) --page else null

    /**
     * 点击区域判定。对角模式的命名指**分割线经过的两个角**：
     *  - DiagonalBL_TR: 线从左下到右上，划出「左上三角」与「右下三角」
     *  - DiagonalTL_BR: 线从左上到右下，划出「右上三角」与「左下三角」
     * 约定靠右下/右上的那一侧为下一页（与 LTR 阅读方向一致）。
     */
    fun pageForTap(x: Int, y: Int, w: Int, h: Int, mode: ClickFlip, swapVertical: Boolean): Int? {
        if (mode == ClickFlip.Off || w <= 0 || h <= 0) return null
        var forward: Boolean = when (mode) {
            ClickFlip.LeftRight -> if (rtl) x < w / 2 else x >= w / 2
            // x/w + y/h > 1 等价于点在左下-右上连线的右下方
            ClickFlip.DiagonalBL_TR -> x.toLong() * h + y.toLong() * w > w.toLong() * h
            // x/w > y/h 等价于点在左上-右下连线的右上方
            ClickFlip.DiagonalTL_BR -> x.toLong() * h > y.toLong() * w
            ClickFlip.Off -> return null
        }
        if (rtl && mode == ClickFlip.LeftRight) forward = forward
        val dir = if (swapVertical) !forward else forward
        return if (dir) page + 1 else page - 1
    }
}

/** 惯性滑动的落点：初速度越大滑得越远，对应旧包"惯性滑动动力"。 */
fun flingTargetDistance(velocityPxPerSec: Float, power: Float, viewportHeight: Int): Int {
    val base = abs(velocityPxPerSec) / 8f
    return (base * power.coerceIn(0.2f, 5f)).toInt().coerceAtMost(viewportHeight * 6)
}

/**
 * 水平翻页时"手势必须够水平"的判定：垂直方向阻力越大，越接近水平才允许翻页。
 */
fun isHorizontalSwipe(dx: Int, dy: Int, crossResistance: Float): Boolean {
    val ax = abs(dx.toFloat())
    val ay = abs(dy.toFloat())
    if (ax < 1f) return false
    return ay / ax <= 1f / max(crossResistance, 0.01f)
}
