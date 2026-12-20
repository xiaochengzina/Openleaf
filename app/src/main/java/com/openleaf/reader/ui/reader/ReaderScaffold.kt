package com.openleaf.reader.ui.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.openleaf.reader.R
import com.openleaf.reader.data.Chapter
import com.openleaf.reader.ui.theme.Spacing
import kotlin.math.roundToInt

/**
 * 阅读页外壳。照旧包 `fragment_comic_read` + `view_mh_read_util` + `view_read_page`：
 *
 * - 顶部 MaterialToolbar（56dp，返回键 + 详情）
 * - 底部一张描边卡片（Corner.Large，左右 16dp）：整宽滑条 + 五个图标键
 *   `ic_first_page · ic_setting · ic_add_bookmark · ic_comic_list · ic_last_page`
 * - 页码是带描边的居中文本，工具栏收起时贴在底部
 *
 * 工具栏和底部卡片在旧包是同一个 Group 控制的，这里也一起显隐。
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
    onFirstPage: () -> Unit,
    onLastPage: () -> Unit,
    onSeekPage: (Int) -> Unit,
    onDetail: () -> Unit,
    content: @Composable () -> Unit,
) {
    var showSheet by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize()) {
        content()

        if (toolbarVisible) {
            ReaderTopBar(
                state = state,
                onBack = onBack,
                onDetail = onDetail,
                modifier = Modifier.align(Alignment.TopCenter),
            )
            ReadUtilBar(
                state = state,
                onFirstPage = onFirstPage,
                onLastPage = onLastPage,
                onSettings = onOpenSettings,
                onBookmark = onBookmark,
                onCatalog = { showSheet = true },
                onSeekPage = onSeekPage,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        } else if (state.config.showPageNumber && state.pageCount > 0) {
            PageNumberText(
                text = "${(state.page + 1).coerceAtMost(state.pageCount)} / ${state.pageCount}",
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }

    if (showSheet) {
        ModalBottomSheet(onDismissRequest = { showSheet = false }) {
            ChapterSheet(
                state = state,
                onSelectChapter = {
                    onSelectChapter(it)
                    showSheet = false
                },
            )
        }
    }
}

/** 旧包用 AppBarLayout + MaterialToolbar，底色是主题 surface，不是黑色遮罩 */
@Composable
private fun ReaderTopBar(
    state: ReaderUiState,
    onBack: () -> Unit,
    onDetail: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surface) {
        Row(
            Modifier.height(56.dp).padding(horizontal = Spacing.paddingSmall),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    painter = painterResource(R.drawable.ic_back),
                    contentDescription = string(R.string.back),
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
            Text(
                text = state.comic?.name ?: "",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
                maxLines = 1,
            )
            // menu_read_bar 只有一项：详情
            IconButton(onClick = onDetail) {
                Icon(
                    painter = painterResource(R.drawable.ic_about),
                    contentDescription = string(R.string.detail),
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@Composable
private fun ReadUtilBar(
    state: ReaderUiState,
    onFirstPage: () -> Unit,
    onLastPage: () -> Unit,
    onSettings: () -> Unit,
    onBookmark: () -> Unit,
    onCatalog: () -> Unit,
    onSeekPage: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val pages = state.pageCount.coerceAtLeast(1)
    OutlinedCard(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.paddingLarge, vertical = Spacing.paddingMedium),
        shape = RoundedCornerShape(16.dp),
        colors = androidx.compose.material3.CardDefaults.outlinedCardColors(),
    ) {
        Column {
            Slider(
                value = state.page.toFloat().coerceIn(0f, (pages - 1).toFloat()),
                onValueChange = { onSeekPage(it.roundToInt()) },
                valueRange = 0f..(pages - 1).toFloat(),
                steps = if (pages > 2) pages - 2 else 0,
                modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.paddingMedium),
            )
            Row(
                Modifier.fillMaxWidth().padding(horizontal = Spacing.paddingMedium),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                UtilIcon(R.drawable.ic_first_page, "第一页", onFirstPage, Modifier.padding(start = Spacing.paddingMedium))
                Box(Modifier.weight(1f)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        UtilIcon(R.drawable.ic_setting, string(R.string.search_bar_setting), onSettings)
                        UtilIcon(R.drawable.ic_add_bookmark, string(R.string.add_bookmark), onBookmark)
                        UtilIcon(R.drawable.ic_comic_list, string(R.string.catalog), onCatalog)
                    }
                }
                UtilIcon(R.drawable.ic_last_page, "最后一页", onLastPage, Modifier.padding(end = Spacing.paddingMedium))
            }
        }
    }
}

@Composable
private fun UtilIcon(icon: Int, desc: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(onClick = onClick, modifier = modifier.size(44.dp)) {
        Icon(
            painter = painterResource(icon),
            contentDescription = desc,
            tint = MaterialTheme.colorScheme.onSurface,
        )
    }
}

/**
 * 页码。旧包是 MHStrokedTextView——描边字，所以在黑白页面上都看得清。
 * 这里用「深色描边 + 浅色填充」近似（Compose 没有直接的 stroke 文本）。
 */
@Composable
private fun PageNumberText(text: String, modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.paddingLargeLarge)
            .padding(bottom = Spacing.paddingMedium),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            color = Color.White,
            modifier = Modifier
                .background(Color(0x99000000), RoundedCornerShape(6.dp))
                .padding(horizontal = Spacing.paddingMedium, vertical = 2.dp),
        )
    }
}

/** 目录 / 书签面板：旧包 bottom_sheet_child 顶部是「关闭 + 目录|书签 切换」 */
@Composable
private fun ChapterSheet(state: ReaderUiState, onSelectChapter: (Int) -> Unit) {
    var tab by rememberSaveable { mutableStateOf(0) }   // 0 目录, 1 书签
    Column(Modifier.padding(bottom = Spacing.paddingLarge)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = Spacing.paddingMedium),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = { /* 由 ModalBottomSheet 的下滑/外部点击关闭 */ }) {
                Icon(painterResource(R.drawable.ic_close), contentDescription = string(R.string.close))
            }
            Text(
                text = state.comic?.name ?: "",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
                maxLines = 1,
            )
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = Spacing.paddingLarge),
            horizontalArrangement = Arrangement.Center,
        ) {
            // 旧包这里是 MaterialButtonToggleGroup（单选、必选）
            Segment(
                text = string(R.string.child_list),
                selected = tab == 0,
                first = true,
                onClick = { tab = 0 },
            )
            Segment(
                text = string(R.string.bookmarks),
                selected = tab == 1,
                first = false,
                onClick = { tab = 1 },
            )
        }
        Column(
            Modifier
                .height(420.dp)
                .verticalScroll(rememberScrollState())
                .padding(top = Spacing.paddingMedium),
        ) {
            if (tab == 0) {
                state.chapters.forEachIndexed { index, ch ->
                    ChapterRow(
                        chapter = ch,
                        current = index == state.chapterIndex,
                        onClick = { onSelectChapter(index) },
                    )
                }
            } else {
                if (state.bookmarks.isEmpty()) {
                    Text(
                        string(R.string.bookmark_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(Spacing.paddingLarge),
                    )
                }
                state.bookmarks.forEach { bm ->
                    BookmarkRow(
                        chapter = state.chapters.firstOrNull { it.id == bm.chapterId }?.name ?: "-",
                        page = bm.page,
                        onClick = { onSelectChapter(state.chapters.indexOfFirst { it.id == bm.chapterId }) },
                    )
                }
            }
        }
    }
}

@Composable
private fun Segment(text: String, selected: Boolean, first: Boolean, onClick: () -> Unit) {
    val shape = if (first) RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp)
    else RoundedCornerShape(topEnd = 20.dp, bottomEnd = 20.dp)
    Surface(
        onClick = onClick,
        shape = shape,
        color = if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
        contentColor = if (selected) MaterialTheme.colorScheme.onSecondaryContainer
        else MaterialTheme.colorScheme.onSurfaceVariant,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
        )
    }
}

@Composable
private fun ChapterRow(chapter: Chapter, current: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = Spacing.paddingLarge, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            chapter.name,
            style = MaterialTheme.typography.bodyLarge,
            color = if (current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            modifier = Modifier.weight(1f),
        )
        Text(
            "${chapter.imageCount}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun BookmarkRow(chapter: String, page: Int, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = Spacing.paddingLarge, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_bookmarks),
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Column(Modifier.padding(start = Spacing.paddingLarge)) {
            Text("$chapter", style = MaterialTheme.typography.bodyMedium, maxLines = 1)
            Text(
                "${string(R.string.bookmark_page)} ${page + 1}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun string(id: Int): String = stringResource(id)
