package com.openleaf.reader.ui.reader

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.openleaf.reader.data.Chapter

/**
 * 带工具栏的阅读外壳。工具栏默认隐藏，点击屏幕中部切换——
 * 与旧包"打开漫画时默认弹出工具栏UI"开关配合使用。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderScaffold(
    state: ReaderUiState,
    toolbarVisible: Boolean,
    onToggleToolbar: () -> Unit,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onBookmark: () -> Unit,
    onSelectChapter: (Int) -> Unit,
    content: @Composable () -> Unit,
) {
    var showChapters by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxWidth()) {
        content()

        if (toolbarVisible) {
            TopAppBar(
                title = { Text(state.comic?.name ?: "", maxLines = 1) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    TextButton(onClick = { showChapters = true }) {
                        Text("${state.chapterIndex + 1}/${state.chapters.size}")
                    }
                    IconButton(onClick = onBookmark) {
                        Icon(Icons.Filled.BookmarkAdd, contentDescription = "书签")
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Filled.Settings, contentDescription = "设置")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Black.copy(alpha = 0.55f),
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White,
                    actionIconContentColor = Color.White,
                ),
                modifier = Modifier.align(Alignment.TopCenter),
            )
        }
    }

    if (showChapters) {
        ModalBottomSheet(onDismissRequest = { showChapters = false }) {
            Text(
                "目录",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
            Column(
                modifier = Modifier
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                state.chapters.forEachIndexed { index, ch ->
                    ChapterRow(
                        chapter = ch,
                        current = index == state.chapterIndex,
                        onClick = { onSelectChapter(index); showChapters = false },
                    )
                }
            }
        }
    }
}

@Composable
private fun ChapterRow(chapter: Chapter, current: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            chapter.name,
            color = if (current) MaterialTheme.colorScheme.primary else Color.Unspecified,
        )
        Text("${chapter.imageCount} 页", style = MaterialTheme.typography.labelMedium)
    }
}
