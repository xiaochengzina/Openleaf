package com.openleaf.reader.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

/**
 * 亮暗样式：0 跟随系统 / 1 常亮 / 2 常暗（旧包 app_config_item_1 的三档）。
 * 配色沿用 Material3 基线，和旧包观感一致。
 */
@Composable
fun OpenleafTheme(darkMode: Int, content: @Composable () -> Unit) {
    val dark = when (darkMode) {
        1 -> false
        2 -> true
        else -> isSystemInDarkTheme()
    }
    MaterialTheme(
        colorScheme = if (dark) darkColorScheme() else lightColorScheme(),
        content = content,
    )
}
