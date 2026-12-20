package com.openleaf.reader.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.openleaf.reader.reader.AutoFlipLength
import com.openleaf.reader.reader.ClickFlip
import com.openleaf.reader.reader.ReaderConfig
import com.openleaf.reader.reader.ScrollMode

/**
 * 阅读设置面板。v1 先覆盖影响渲染结果的项（这些必须真正生效），
 * 其余配置项在 P2/P3 逐个接入，避免一次铺开后大量项是"能改不生效"。
 */
@Composable
fun ReaderSettingsPanel(
    config: ReaderConfig,
    onChange: (ReaderConfig) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("滑动模式", style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ScrollMode.entries.forEach { mode ->
                OutlinedButton(onClick = { onChange(config.copy(scrollMode = mode)) }) {
                    Text(mode.label())
                }
            }
        }

        Text("垂直滑动时翻页高度", style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AutoFlipLength.entries.forEach { len ->
                OutlinedButton(onClick = { onChange(config.copy(autoFlipLength = len)) }) {
                    Text(len.label())
                }
            }
        }

        Text("点击翻页类型", style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ClickFlip.entries.forEach { cf ->
                OutlinedButton(onClick = { onChange(config.copy(clickFlip = cf)) }) {
                    Text(cf.label())
                }
            }
        }

        ToggleRow("原图显示", "关闭后宽度大于屏幕的图片会缩到屏宽，更省内存", config.showOriginalImage) {
            onChange(config.copy(showOriginalImage = it))
        }
        ToggleRow("启用 32 位颜色解码", "颜色质量更高，内存占用也更高", config.decode32BitColor) {
            onChange(config.copy(decode32BitColor = it))
        }
        ToggleRow("裁剪白边", config.trimAlgorithm.label(), config.trimWhiteEdges) {
            onChange(config.copy(trimWhiteEdges = it))
        }
        ToggleRow("检测白边时忽略左右两侧", "防止条漫裁两侧后内容对不齐", config.trimIgnoreSides) {
            onChange(config.copy(trimIgnoreSides = it))
        }
        ToggleRow("裁剪保护", "单边裁剪不超过图片长度的 10%", config.trimProtect) {
            onChange(config.copy(trimProtect = it))
        }
        ToggleRow("宽度大于高度的图片才分割", "长图分屏", config.splitWideImages) {
            onChange(config.copy(splitWideImages = it))
        }
        ToggleRow("开始阅读时显示点击翻页范围", "", config.showClickRegionsOnOpen) {
            onChange(config.copy(showClickRegionsOnOpen = it))
        }
        ToggleRow("页数显示", "", config.showPageNumber) { onChange(config.copy(showPageNumber = it)) }
        ToggleRow("阅读时屏幕常亮", "", config.keepScreenOn) { onChange(config.copy(keepScreenOn = it)) }
        ToggleRow("音量键翻页", "", config.volumeKeysFlip) { onChange(config.copy(volumeKeysFlip = it)) }
        ToggleRow("双击放大", "", config.doubleTapZoom) { onChange(config.copy(doubleTapZoom = it)) }
        ToggleRow("长按放大", "", config.longPressZoom) { onChange(config.copy(longPressZoom = it)) }
        ToggleRow("翻页动画", "非滑动触发的翻页是否显示动画", config.flipAnimation) {
            onChange(config.copy(flipAnimation = it))
        }
        ToggleRow("触摸震动反馈", "", config.hapticFeedback) { onChange(config.copy(hapticFeedback = it)) }
    }
}

@Composable
private fun ToggleRow(title: String, sub: String, value: Boolean, onValue: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title)
            if (sub.isNotEmpty()) {
                Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Switch(checked = value, onCheckedChange = onValue)
    }
}

private fun ScrollMode.label() = when (this) {
    ScrollMode.VerticalContinuous -> "垂直连贯"
    ScrollMode.HorizontalLeft -> "水平左滑"
    ScrollMode.HorizontalRight -> "水平右滑"
}

private fun AutoFlipLength.label() = when (this) {
    AutoFlipLength.ImageHeight -> "图片高度"
    AutoFlipLength.HalfScreen -> "半屏高度"
    AutoFlipLength.ScreenHeight -> "一屏高度"
}

private fun ClickFlip.label() = when (this) {
    ClickFlip.Off -> "关闭"
    ClickFlip.LeftRight -> "左右"
    ClickFlip.DiagonalBL_TR -> "对角(左下-右上)"
    ClickFlip.DiagonalTL_BR -> "对角(左上-右下)"
}

private fun com.openleaf.reader.reader.TrimAlgorithm.label() = when (this) {
    com.openleaf.reader.reader.TrimAlgorithm.Speed -> "速度优先"
    com.openleaf.reader.reader.TrimAlgorithm.Accuracy -> "精度优先"
}
