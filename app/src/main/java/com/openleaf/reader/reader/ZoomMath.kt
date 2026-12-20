package com.openleaf.reader.reader

import kotlin.math.abs
import kotlin.math.max

/**
 * 图片缩放与平移的纯计算。放外面是因为最容易出错的就是"放大后拖出黑边"
 * 和"双击锚点跑到别处"，这两条都能脱离设备单测。
 *
 * 坐标约定和 `Modifier.graphicsLayer` 一致：**以视口中心为缩放原点**，
 * 位移 x/y 也是叠加在中心之上的屏幕像素。用左上角解算锚点会漂
 * `(中心坐标) * (1 - 旧倍率/新倍率)`，2 倍时能差出半屏。
 */
object ZoomMath {

    data class Transform(val scale: Float, val x: Float, val y: Float)

    /** 屏幕上一点对应的内容坐标（相对视口中心） */
    fun contentPoint(t: Transform, px: Float, py: Float, viewportW: Float, viewportH: Float): Pair<Float, Float> =
        ((px - viewportW / 2f) - t.x) / t.scale to ((py - viewportH / 2f) - t.y) / t.scale

    /** 内容坐标映射回屏幕坐标 */
    fun screenPoint(t: Transform, ix: Float, iy: Float, viewportW: Float, viewportH: Float): Pair<Float, Float> =
        ix * t.scale + viewportW / 2f + t.x to iy * t.scale + viewportH / 2f + t.y

    /**
     * 以屏幕坐标 (px, py) 为锚点缩放到 newScale。
     * 锚点在缩放前后必须落在同一处图片内容上。
     *
     * contentW/H 是内容按当前布局铺到屏幕上的尺寸（未缩放），
     * 等于视口时就是"整屏内容"，大于视口时（长图按宽铺满）可平移范围更大。
     */
    fun zoomAt(
        t: Transform,
        newScale: Float,
        px: Float,
        py: Float,
        viewportW: Float,
        viewportH: Float,
        contentW: Float = viewportW,
        contentH: Float = viewportH,
        minScale: Float = 1f,
        maxScale: Float = 6f,
    ): Transform {
        val s = newScale.coerceIn(minScale, maxScale)
        if (s == t.scale) return t
        val (ix, iy) = contentPoint(t, px, py, viewportW, viewportH)
        return clamp(
            Transform(s, px - viewportW / 2f - ix * s, py - viewportH / 2f - iy * s),
            viewportW, viewportH, contentW, contentH,
        )
    }

    fun clamp(
        t: Transform,
        viewportW: Float,
        viewportH: Float,
        contentW: Float = viewportW,
        contentH: Float = viewportH,
    ): Transform {
        val maxX = max(0f, (contentW * t.scale - viewportW) / 2f)
        val maxY = max(0f, (contentH * t.scale - viewportH) / 2f)
        return t.copy(x = t.x.coerceIn(-maxX, maxX), y = t.y.coerceIn(-maxY, maxY))
    }

    /** 回到 1x 时位移必须归零，否则下次放大起点是歪的 */
    fun resetIfIdentity(t: Transform): Transform =
        if (abs(t.scale - 1f) < 0.001f) Transform(1f, 0f, 0f) else t

    /** 双击目标倍率：当前为 1x -> 放大到 factor；否则回到 1x */
    fun toggleScale(current: Float, factor: Float): Float =
        if (current > 1.01f) 1f else factor.coerceIn(1f, 6f)

    /**
     * 拖动平移。不在回到 1x 时自动归零：长页在 1x 下也要能纵向拖到页尾，
     * 钳位本身已经保证拖不出黑边。
     */
    fun pan(
        t: Transform,
        dx: Float,
        dy: Float,
        viewportW: Float,
        viewportH: Float,
        contentW: Float = viewportW,
        contentH: Float = viewportH,
    ): Transform = clamp(
        t.copy(x = t.x + dx, y = t.y + dy), viewportW, viewportH, contentW, contentH,
    )
}
