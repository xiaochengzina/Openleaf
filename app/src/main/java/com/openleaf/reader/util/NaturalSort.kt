package com.openleaf.reader.util

/**
 * 页码 / 章节名排序。漫画目录常见 `1.jpg … 10.jpg`，纯字典序会把 10 排在 2 前面，
 * 所以按"数字段按数值比较、其余按字符比较"生成排序键。
 */
object NaturalSort {

    fun key(input: String): String {
        if (input.isEmpty()) return ""
        val sb = StringBuilder(input.length + 8)
        var i = 0
        while (i < input.length) {
            val c = input[i]
            if (c.isDigit()) {
                val start = i
                while (i < input.length && input[i].isDigit()) i++
                // 去掉前导零后按长度再按字典序，等价于按数值排序
                val digits = input.substring(start, i).trimStart('0').ifEmpty { "0" }
                sb.append('~')                       // 分隔符，保证与字母段可区分
                sb.append(digits.length.toString().padStart(3, '0'))
                sb.append(digits)
            } else {
                sb.append(c.lowercaseChar())
                i++
            }
        }
        return sb.toString()
    }

    fun compare(a: String, b: String): Int = key(a).compareTo(key(b))

    /** 图片扩展名，顺序即优先级 */
    val IMAGE_EXTS = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "avif", "jfif")
    val ARCHIVE_EXTS = setOf("zip", "cbz", "cbr", "epub", "pdf", "mobi", "azw3")
}
