package com.openleaf.reader.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.openleaf.reader.data.AppSettings
import com.openleaf.reader.data.Library

/** 应用级设置面板（对应旧包 app_config_item_*）。未接线的项一律不列，避免"能改不生效"。 */
@Composable
fun AppSettingsSheet(
    settings: AppSettings,
    archiveBytes: Long,
    imageBytes: Long,
    libraries: List<Library>,
    onChange: (AppSettings) -> Unit,
    onClearArchives: () -> Unit,
    onClearImages: () -> Unit,
    onRefreshLibrary: (Long) -> Unit,
    onRemoveLibrary: (Long) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("仓库", style = MaterialTheme.typography.titleSmall)
        if (libraries.isEmpty()) Text("还没有仓库", style = MaterialTheme.typography.bodySmall)
        libraries.forEach { lib ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(lib.name, maxLines = 1, modifier = Modifier.weight(1f))
                OutlinedButton(onClick = { onRefreshLibrary(lib.id) }) { Text("更新") }
                OutlinedButton(onClick = { onRemoveLibrary(lib.id) }) { Text("删除") }
            }
        }

        Text("亮暗样式", style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(0 to "跟随系统", 1 to "常亮", 2 to "常暗").forEach { (v, label) ->
                FilterChip(
                    selected = settings.darkMode == v,
                    onClick = { onChange(settings.copy(darkMode = v)) },
                    label = { Text(label) },
                )
            }
        }

        Text("最大缓存(G)", style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(1, 2, 4, 8).forEach { g ->
                FilterChip(
                    selected = settings.maxCacheGb == g,
                    onClick = { onChange(settings.copy(maxCacheGb = g)) },
                    label = { Text("${g}G") },
                )
            }
        }

        SwitchRow("跳过漫画详情界面", settings.skipDetail) { onChange(settings.copy(skipDetail = it)) }
        SwitchRow("打开漫画时默认弹出工具栏UI", settings.toolbarOnOpen) { onChange(settings.copy(toolbarOnOpen = it)) }
        SwitchRow("触摸震动反馈", settings.haptic) { onChange(settings.copy(haptic = it)) }

        Text("软件缓存", style = MaterialTheme.typography.titleSmall)
        CacheRow("压缩包缓存", archiveBytes, "清空", onClearArchives)
        CacheRow("图片缓存", imageBytes, "清空图片缓存", onClearImages)
        Text(
            "图片显示后的临时缓存，比如封面、阅读时对图片的裁剪白边、双页分割等，如有图片显示错误可尝试清空此缓存",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun CacheRow(label: String, bytes: Long, action: String, onAction: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text("$label：${humanBytes(bytes)}")
        OutlinedButton(onClick = onAction) { Text(action) }
    }
}

@Composable
private fun SwitchRow(label: String, value: Boolean, onValue: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label)
        Switch(checked = value, onCheckedChange = onValue)
    }
}

fun humanBytes(bytes: Long): String = when {
    bytes >= 1024L * 1024 * 1024 -> "%.2f GB".format(bytes / 1024.0 / 1024 / 1024)
    bytes >= 1024L * 1024 -> "%.1f MB".format(bytes / 1024.0 / 1024)
    bytes >= 1024L -> "%.0f KB".format(bytes / 1024.0)
    else -> "$bytes B"
}
