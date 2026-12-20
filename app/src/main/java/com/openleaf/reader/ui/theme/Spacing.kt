package com.openleaf.reader.ui.theme

import androidx.compose.ui.unit.dp

/**
 * 旧包尺寸 token（从 resources.arsc 直接读出，别改这些数字）。
 */
object Spacing {
    val paddingSmall = 4.dp
    val paddingMedium = 8.dp
    val paddingLarge = 16.dp
    val paddingLargeLarge = 32.dp

    /** activity_main：导航导轨宽 80dp，顶部 app 图标区高 64dp */
    val navigationRailWidth = 80.dp
    val toolBarHeight = 64.dp

    /** SearchBar 容器高 46dp */
    val searchBarHeight = 46.dp

    /** 列表态卡片封面高 100dp，封面宽高比 0.69:1 */
    val linearCoverHeight = 100.dp
    val coverRatio = 0.69f
}
