package com.openleaf.reader.ui.detail

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.openleaf.reader.R
import com.openleaf.reader.data.Chapter
import com.openleaf.reader.ui.ComicCoverImage
import com.openleaf.reader.ui.settings.ReaderSettingsPanel
import com.openleaf.reader.ui.theme.Spacing

/**
 * 漫画详情。照旧包 `fragment_comic_detail` 与实拍截图：
 * 顶部只有返回键和收藏圆钮；正文是「封面+书名 / 更新·阅读两列 / 标签 / 目录卡片」；
 * 底部一颗居中的胶囊工具条。
 *
 * 尺寸来自实拍（1dp = 1.75px）：封面 114x174dp、章节行高 60dp、
 * 当前章 #D6C7E1（secondaryContainer）、其余 #E8E0E8（surfaceContainerHighest）。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(
    controller: DetailController,
    onBack: () -> Unit,
    onRead: (chapterId: Long, page: Int, offset: Int) -> Unit,
    onOpenTag: (Long) -> Unit = {},
) {
    val state by controller.state.collectAsStateWithLifecycle()
    var confirmDelete by remember { mutableStateOf(false) }
    var confirmHistory by remember { mutableStateOf(false) }
    var addingTag by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    var settings by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            Row(
                modifier = Modifier.fillMaxWidth().height(Spacing.toolBarHeight),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack, modifier = Modifier.padding(start = Spacing.paddingMedium)) {
                    Icon(painterResource(R.drawable.ic_back), contentDescription = stringResource(R.string.back))
                }
                Spacer(Modifier.weight(1f))
                Surface(
                    onClick = { controller.toggleFavorite() },
                    shape = CircleShape,
                    color = if (state.favorite) MaterialTheme.colorScheme.secondaryContainer
                    else MaterialTheme.colorScheme.surfaceContainerHighest,
                    modifier = Modifier.padding(end = Spacing.paddingMedium).size(40.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            painterResource(if (state.favorite) R.drawable.ic_favorite else R.drawable.ic_favorite_border),
                            contentDescription = stringResource(R.string.favorite),
                        )
                    }
                }
            }
        },
        bottomBar = {
            Box(Modifier.fillMaxWidth().padding(bottom = Spacing.paddingLarge), contentAlignment = Alignment.Center) {
                DetailActionBar(
                    onSettings = { settings = true },
                    onRead = {
                        val ch = state.chapters.getOrNull(state.currentChapterIndex)
                        onRead(ch?.id ?: 0L, state.readPages, state.progress?.startLoc ?: 0)
                    },
                    onRename = { renaming = true },
                    onDelete = { confirmDelete = true },
                    onClearHistory = { confirmHistory = true },
                )
            }
        },
    ) { pad ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.paddingLarge),
        ) {
            Header(state)
            StatsRow(state)
            TagBlock(
                state = state,
                controller = controller,
                onAdd = { addingTag = true },
                onOpenTag = onOpenTag,
            )
            ChapterCard(state = state, onRead = onRead)
            Spacer(Modifier.height(104.dp))
        }
    }

    if (confirmHistory) {
        Confirm(
            title = stringResource(R.string.delete_comic_history),
            body = stringResource(R.string.delete_history_message),
            onDismiss = { confirmHistory = false },
            onConfirm = { confirmHistory = false; controller.clearProgress() },
        )
    }
    if (confirmDelete) {
        Confirm(
            title = stringResource(R.string.delete_comic),
            body = "仅从书架移除本漫画的记录，不会删除磁盘上的文件。",
            onDismiss = { confirmDelete = false },
            onConfirm = { confirmDelete = false; controller.deleteComic(); onBack() },
        )
    }
    if (addingTag) {
        TagDialog(state = state, controller = controller, onDismiss = { addingTag = false })
    }
    if (renaming) {
        RenameDialog(state = state, controller = controller, onDismiss = { renaming = false })
    }
    if (settings) {
        ModalBottomSheet(onDismissRequest = { settings = false }) {
            ReaderSettingsPanel(config = state.config, onChange = { controller.saveConfig(it) })
        }
    }
}

@Composable
private fun Confirm(title: String, body: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(body) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(stringResource(R.string.delete)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun RenameDialog(state: DetailUiState, controller: DetailController, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf(state.comic?.name ?: "") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.rename)) },
        text = { OutlinedTextField(value = text, onValueChange = { text = it }, singleLine = true) },
        confirmButton = {
            TextButton(onClick = { controller.rename(text); onDismiss() }) {
                Text(stringResource(R.string.add))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun TagDialog(state: DetailUiState, controller: DetailController, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.add_tag)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.paddingMedium)) {
                OutlinedTextField(value = text, onValueChange = { text = it }, singleLine = true)
                val mine = state.tags.map { it.id }.toSet()
                val suggestions = state.allTags.filter { it.id !in mine }.take(8)
                if (suggestions.isNotEmpty()) {
                    Text(
                        stringResource(R.string.tag_existing),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.paddingSmall)) {
                        suggestions.forEach { t ->
                            Surface(
                                onClick = { text = t.name },
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            ) {
                                Text(
                                    t.name,
                                    style = MaterialTheme.typography.labelLarge,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (text.isNotBlank()) controller.addTag(text)
                onDismiss()
            }) { Text(stringResource(R.string.add)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** 封面 114x174dp（实拍 200x304px），书名在右侧粗体 */
@Composable
private fun Header(state: DetailUiState) {
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.paddingLarge)) {
        val comic = state.comic
        Box(
            Modifier
                .width(114.dp)
                .height(174.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        ) {
            if (comic != null) ComicCoverImage(comic = comic, modifier = Modifier.fillMaxSize())
        }
        Text(
            text = state.comic?.name ?: "",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            maxLines = 6,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = Spacing.paddingSmall),
        )
    }
}

/** 两列统计，中间一条竖分割线：更新 / 阅读 */
@Composable
private fun StatsRow(state: DetailUiState) {
    val total = state.chapters.getOrNull(state.currentChapterIndex)?.imageCount ?: 0
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = Spacing.paddingLarge),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Stat(
            label = stringResource(R.string.comic_update),
            value = state.comic?.let { relativeTime(it.updateDate) } ?: "-",
            modifier = Modifier.weight(1f),
        )
        Box(
            Modifier
                .width(1.dp)
                .height(28.dp)
                .background(MaterialTheme.colorScheme.outlineVariant),
        )
        Stat(
            label = stringResource(R.string.history_read),
            value = if (state.progress == null) stringResource(R.string.unread)
            else "${state.readPages + 1}" + if (total > 0) " / $total" else "",
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun Stat(label: String, value: String, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            value,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun relativeTime(ts: Long): String {
    val diff = System.currentTimeMillis() - ts
    return when {
        diff < 60_000 -> stringNow()
        diff < 3_600_000 -> "${diff / 60_000} 分钟前"
        diff < 86_400_000 -> "${diff / 3_600_000} 小时前"
        diff < 30L * 86_400_000 -> "${diff / 86_400_000} 天前"
        else -> "${diff / (30L * 86_400_000)} 个月前"
    }
}

private fun stringNow(): String = "刚刚"

/** 目录卡片：外框描边，标题「目录」+「共N章」，章节行是 filled 小卡 */
@Composable
private fun ChapterCard(state: DetailUiState, onRead: (chapterId: Long, page: Int, offset: Int) -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().padding(top = Spacing.paddingLarge),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(Modifier.padding(Spacing.paddingMedium)) {
            Text(
                stringResource(R.string.catalog),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(
                stringResource(R.string.child_count, state.chapters.size),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(
                    top = Spacing.paddingSmall,
                    bottom = Spacing.paddingMedium,
                ),
            )
            val resumeId = state.chapters.getOrNull(state.currentChapterIndex)?.id
            state.chapters.forEach { ch ->
                ChapterRow(
                    chapter = ch,
                    current = ch.id == resumeId,
                    onClick = { onRead(ch.id, 0, 0) },
                )
            }
        }
    }
}

@Composable
private fun ChapterRow(chapter: Chapter, current: Boolean, onClick: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.paddingSmall),
        shape = RoundedCornerShape(12.dp),
        color = if (current) MaterialTheme.colorScheme.secondaryContainer
        else MaterialTheme.colorScheme.surfaceContainerHighest,
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(60.dp)
                .clickable(onClick = onClick)
                .padding(horizontal = Spacing.paddingLarge),
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(
                text = chapter.name,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun TagBlock(
    state: DetailUiState,
    controller: DetailController,
    onAdd: () -> Unit,
    onOpenTag: (Long) -> Unit,
) {
    Column(Modifier.padding(top = Spacing.paddingLarge)) {
        Text(
            stringResource(R.string.tag_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = Spacing.paddingSmall),
            horizontalArrangement = Arrangement.spacedBy(Spacing.paddingSmall),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            state.tags.forEach { tag ->
                Surface(
                    onClick = { onOpenTag(tag.id) },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    Row(
                        Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(tag.name, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                        Icon(
                            Icons.Filled.Close,
                            contentDescription = stringResource(R.string.tag_remove),
                            modifier = Modifier
                                .padding(start = Spacing.paddingSmall)
                                .size(16.dp)
                                .clickable { controller.removeTag(tag.id) },
                        )
                    }
                }
            }
            Surface(
                onClick = onAdd,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Row(
                    Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.paddingSmall),
                ) {
                    Icon(painterResource(R.drawable.ic_add), null, Modifier.size(18.dp))
                    Text(stringResource(R.string.add_tag), style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

/**
 * 底部胶囊工具条。旧包五枚：设置 / 目录 / 播放 / 编辑 / 删除。
 * 「目录」在旧包是滚到章节卡片，这里页面本身就带章节卡片，所以把
 * 它接成「删除阅读记录」的入口会误导，宁可少一枚——见 docs/UI_PARITY.md。
 */
@Composable
private fun DetailActionBar(
    onSettings: () -> Unit,
    onRead: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onClearHistory: () -> Unit,
) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = Spacing.paddingMedium, vertical = Spacing.paddingSmall),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.paddingSmall),
        ) {
            PillIcon(R.drawable.ic_mhview_setting, stringResource(R.string.search_bar_setting), onSettings)
            PillIcon(R.drawable.ic_history, stringResource(R.string.delete_comic_history), onClearHistory)
            Surface(
                onClick = onRead,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(48.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(painterResource(R.drawable.ic_play), stringResource(R.string.history_read))
                }
            }
            PillIcon(R.drawable.ic_edit, stringResource(R.string.rename), onRename)
            PillIcon(R.drawable.ic_delete, stringResource(R.string.delete), onDelete)
        }
    }
}

@Composable
private fun PillIcon(icon: Int, desc: String, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(44.dp)) {
        Icon(painterResource(icon), contentDescription = desc)
    }
}
