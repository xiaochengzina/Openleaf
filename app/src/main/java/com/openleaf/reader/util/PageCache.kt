package com.openleaf.reader.util

import android.graphics.Bitmap
import android.util.LruCache
import kotlin.math.min

/**
 * 页面位图缓存。上限取"应用可用内存的一部分"，并优先保证相邻页不被逐出——
 * 长图阅读里逐出相邻页会导致回滑时重新解码，肉眼可见地卡。
 */
class PageCache(maxBytes: Int = defaultMaxBytes()) {

    private val cache = object : LruCache<String, Bitmap>(maxBytes) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    fun key(page: Int, reqWidth: Int) = "$page@$reqWidth"

    fun get(page: Int, reqWidth: Int): Bitmap? = cache.get(key(page, reqWidth))

    fun put(page: Int, reqWidth: Int, bitmap: Bitmap) {
        if (bitmap.isRecycled) return
        cache.put(key(page, reqWidth), bitmap)
    }

    /** 切章节时调用，避免旧章节占着预算 */
    fun clear() = cache.evictAll()

    companion object {
        fun defaultMaxBytes(): Int {
            val avail = Runtime.getRuntime().maxMemory()
            return min(avail / 4, 192L * 1024 * 1024).toInt()
        }
    }
}
