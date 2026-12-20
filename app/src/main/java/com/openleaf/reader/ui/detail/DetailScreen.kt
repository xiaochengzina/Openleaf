package com.openleaf.reader.ui.detail

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.openleaf.reader.data.Chapter

/**
 * 漫画详情：封面 + 进度 + 书签 + 章节列表。文案沿用旧包（共%d章 / 共%d书签 / 简介 / 收藏），
 * 保持"操作体验一致"。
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
    var menu by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var confirmHistory by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(state.comic?.name ?: "", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回") }
                },
                actions = {
                    IconButton(onClick = { controller.toggleFavorite() }) {
                        Icon(
                            if (state.favorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                            contentDescription = "收藏",
                        )
                    }
                    IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, contentDescription = "更多") }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text("删除阅读记录") }, onClick = { menu = false; confirmHistory = true })
                        DropdownMenuItem(text = { Text("删除漫画") }, onClick = { menu = false; confirmDelete = true })
                    }
                },
            )
        },
    ) { pad ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(pad),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { Header(state) }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(onClick = {
                        val ch = state.chapters.getOrNull(state.currentChapterIndex)
                        onRead(ch?.id ?: 0L, state.readPages, state.progress?.startLoc ?: 0)
                    }) {
                        Text(if (state.progress == null) "开始阅读" else "继续阅读")
                    }
                    OutlinedButton(onClick = onBack) { Text("返回") }
                }
            }
            item { TagBlock(state = state, controller = controller, onOpenTag = onOpenTag) }
            state.comic?.summary?.takeIf { it.isNotBlank() }?.let { sum ->
                item { SectionTitle("简介"); Text(sum, style = MaterialTheme.typography.bodyMedium) }
            }
            if (state.bookmarks.isNotEmpty()) {
                item { SectionTitle("书签（共${state.bookmarks.size}书签）") }
                items(state.bookmarks, key = { it.id }) { bm ->
                    BookmarkRow(
                        chapter = controller.chapterName(bm.chapterId) ?: "-",
                        page = bm.page,
                        onDelete = { controller.deleteBookmark(bm.id) },
                        onOpen = {
                            val ch = state.chapters.firstOrNull { it.id == bm.chapterId }
                            onRead(ch?.id ?: 0L, bm.page, bm.startLoc)
                        },
                    )
                }
            }
            item { SectionTitle("章节（共${state.chapters.size}章）") }
            items(state.chapters, key = { it.id }) { ch ->
                ChapterRow(
                    chapter = ch,
                    current = ch.id == state.progress?.chapterId,
                    onClick = { onRead(ch.id, 0, 0) },
                )
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }

    if (confirmHistory) {
        Confirm(
            title = "删除阅读记录",
            body = "此操作将删除本漫画阅读记录",
            onDismiss = { confirmHistory = false },
            onConfirm = { confirmHistory = false; controller.clearProgress() },
        )
    }
    if (confirmDelete) {
        Confirm(
            title = "删除漫画",
            body = "仅从书架移除本漫画的记录，不会删除磁盘上的文件。",
            onDismiss = { confirmDelete = false },
            onConfirm = { confirmDelete = false; controller.deleteComic(); onBack() },
        )
    }
}

@Composable
private fun TagBlock(state: DetailUiState, controller: DetailController, onOpenTag: (Long) -> Unit) {
    var adding by remember { mutableStateOf(false) }
    var text by remember { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SectionTitle("标签")
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            state.tags.forEach { tag ->
                FilterChip(
                    selected = false,
                    onClick = { onOpenTag(tag.id) },
                    label = { Text(tag.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    trailingIcon = {
                        Icon(
                            Icons.Filled.Close,
                            contentDescription = "移除标签",
                            modifier = Modifier.size(16.dp).clickable { controller.removeTag(tag.id) },
                        )
                    },
                )
            }
            OutlinedButton(onClick = { adding = true }) { Text("添加标签") }
        }
        if (state.tags.isEmpty()) {
            Text("还没有标签", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    if (adding) {
        AlertDialog(
            onDismissRequest = { adding = false },
            title = { Text("添加标签") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = text, onValueChange = { text = it }, singleLine = true, label = { Text("名称") })
                    val suggestions = state.allTags.filter { it.id !in state.tags.map { t -> t.id } }.take(8)
                    if (suggestions.isNotEmpty()) {
                        Text("已有", style = MaterialTheme.typography.bodySmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            suggestions.forEach { t ->
                                FilterChip(selected = false, onClick = { text = t.name }, label = { Text(t.name) })
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (text.isNotBlank()) controller.addTag(text)
                    text = ""; adding = false
                }) { Text("添加") }
            },
            dismissButton = { TextButton(onClick = { text = ""; adding = false }) { Text("取消") } },
        )
    }
}

@Composable
private fun Confirm(title: String, body: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(onDismissRequest = onDismiss, title = { Text(title) }, text = { Text(body) },
        confirmButton = { TextButton(onClick = onConfirm) { Text("删除") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } })
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall)
}

@Composable
private fun Header(state: DetailUiState) {
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(
            Modifier.size(width = 96.dp, height = 132.dp).clip(RoundedCornerShape(6.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
            val cover = state.comic?.cover
            if (cover != null) {
                AsyncImage(
                    model = Uri.parse(cover),
                    contentDescription = "封面",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(state.comic?.name ?: "", style = MaterialTheme.typography.titleMedium)
            Text("共${state.chapters.size}章", style = MaterialTheme.typography.bodyMedium)
            val total = state.chapters.getOrNull(state.currentChapterIndex)?.imageCount ?: 0
            Text(
                text = if (state.progress == null) "未阅读"
                else "已读 ${state.readPages + 1}" + if (total > 0) " / $total" else "",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ChapterRow(chapter: Chapter, current: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            chapter.name,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = if (current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        )
        Text("${chapter.imageCount}页", style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun BookmarkRow(chapter: String, page: Int, onDelete: () -> Unit, onOpen: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onOpen).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("章节  :  $chapter", maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("页数  :  ${page + 1}", style = MaterialTheme.typography.bodySmall)
        }
        IconButton(onClick = onDelete) { Icon(Icons.Filled.Delete, contentDescription = "删除书签") }
    }
}
