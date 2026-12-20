package com.openleaf.reader.ui.home

import android.net.Uri
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.BasicTextField
import coil.compose.AsyncImage
import com.openleaf.reader.R
import com.openleaf.reader.data.Comic
import com.openleaf.reader.data.Shelf
import com.openleaf.reader.ui.settings.AppSettingsSheet
import com.openleaf.reader.ui.theme.Spacing

/**
 * 书架首页。结构照旧包 `activity_main` + `fragment_main`：
 * 左侧 80dp 导航导轨（顶部是 app 图标）、导轨右边一条 46dp 搜索胶囊、
 * 再往下是「标题 + 计数 + 更多」64dp 行和内容区，右下角是播放键速度拨号。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    state: HomeUiModel,
    onEvent: (HomeEvent) -> Unit,
    onOpenComic: (Long) -> Unit,
) {
    var page by rememberSaveable { mutableStateOf(0) }        // 0 首页, 1 书架
    var settings by remember { mutableStateOf(false) }

    Scaffold(
        snackbarHost = {
            state.message?.let { msg ->
                Snackbar {
                    Text(msg, maxLines = 2)
                    TextButton(onClick = { onEvent(HomeEvent.DismissMessage) }) { Text("知道了") }
                }
            }
        },
        floatingActionButton = {
            if (page == 0) {
                PlayFab(
                    onLastRead = { onEvent(HomeEvent.OpenLastRead) },
                    onRandom = { onEvent(HomeEvent.OpenRandom) },
                )
            } else {
                ExtendedFloatingActionButton(
                    onClick = { onEvent(HomeEvent.RequestCreateShelf) },
                    icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                    text = { Text(stringResource(R.string.tab_setting_add_tab)) },
                )
            }
        },
    ) { padding ->
        Row(Modifier.fillMaxSize().padding(padding)) {
            // NavigationRail 不自己限宽，不给 width 就会把整行占满
            NavigationRail(
                modifier = Modifier.width(Spacing.navigationRailWidth),
                header = { RailHeader() },
            ) {
                NavigationRailItem(
                    selected = page == 0,
                    onClick = { page = 0 },
                    icon = { Icon(painterResource(R.drawable.ic_home), null) },
                    label = { Text(stringResource(R.string.home)) },
                    alwaysShowLabel = false,
                )
                NavigationRailItem(
                    selected = page == 1,
                    onClick = { page = 1 },
                    icon = { Icon(painterResource(R.drawable.ic_tab), null) },
                    label = { Text(stringResource(R.string.tab)) },
                    alwaysShowLabel = false,
                )
            }

            Column(Modifier.weight(1f)) {
                SearchPill(
                    query = state.query,
                    onQuery = { onEvent(HomeEvent.QueryChanged(it)) },
                    onSettings = { settings = true },
                )
                when (page) {
                    0 -> ComicPage(state = state, onEvent = onEvent, onOpenComic = onOpenComic)
                    else -> ShelfPage(state = state, onEvent = onEvent)
                }
            }
        }
    }

    if (settings) {
        ModalBottomSheet(onDismissRequest = { settings = false }) {
            AppSettingsSheet(
                settings = state.appSettings,
                archiveBytes = state.archiveBytes,
                imageBytes = state.imageBytes,
                libraries = state.libraries,
                onChange = { onEvent(HomeEvent.UpdateAppSettings(it)) },
                onClearArchives = { onEvent(HomeEvent.ClearArchives) },
                onClearImages = { onEvent(HomeEvent.ClearImages) },
                onRefreshLibrary = { onEvent(HomeEvent.RefreshLibrary(it)) },
                onRemoveLibrary = { onEvent(HomeEvent.RemoveLibrary(it)) },
            )
        }
    }
}

/** 导轨顶部：app 图标占 64dp 高，和旧包 app_icon_ly 一致 */
@Composable
private fun RailHeader() {
    Box(
        Modifier.fillMaxWidth().height(Spacing.toolBarHeight),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_launcher_foreground),
            contentDescription = null,
            tint = Color.Unspecified,
            modifier = Modifier.size(40.dp),
        )
    }
}

/** 旧包用 SearchBar：46dp 高、全圆角、左右 16dp 外边距、左侧放大镜、右侧设置键 */
@Composable
private fun SearchPill(query: String, onQuery: (String) -> Unit, onSettings: () -> Unit) {
    var editing by remember { mutableStateOf(query.isNotEmpty()) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.paddingLarge, vertical = Spacing.paddingMedium)
            .height(Spacing.searchBarHeight)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(enabled = !editing) { editing = true },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_search),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(start = Spacing.paddingLarge).size(24.dp),
        )
        if (editing) {
            BasicTextField(
                value = query,
                onValueChange = onQuery,
                singleLine = true,
                modifier = Modifier.weight(1f).padding(horizontal = Spacing.paddingMedium),
                textStyle = MaterialTheme.typography.bodyLarge,
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                decorationBox = { inner ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) {
                            Text(
                                stringResource(R.string.search_hint),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        inner()
                    }
                },
            )
            IconButton(onClick = { onQuery(""); editing = false }) {
                Icon(painterResource(R.drawable.ic_close), contentDescription = "关闭搜索")
            }
        } else {
            Text(
                text = stringResource(R.string.search_hint),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f).padding(horizontal = Spacing.paddingMedium),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(onClick = onSettings) {
            Icon(
                painter = painterResource(R.drawable.ic_setting_2),
                contentDescription = stringResource(R.string.search_bar_setting),
                tint = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

/** 标题行：标题 64dp 高 + 计数胶囊 + 更多菜单（显示样式 / 排序依据） */
@Composable
private fun TitleRow(title: String, count: Int, onEvent: (HomeEvent) -> Unit) {
    var menu by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier.fillMaxWidth().height(Spacing.toolBarHeight),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = Spacing.paddingLarge),
        )
        if (count > 0) {
            Box(
                modifier = Modifier
                    .padding(start = Spacing.paddingMedium)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                    .padding(horizontal = Spacing.paddingMedium, vertical = Spacing.paddingSmall),
            ) {
                Text("$count", style = MaterialTheme.typography.bodyMedium)
            }
        }
        Spacer(Modifier.weight(1f))
        Box {
            IconButton(onClick = { menu = true }) {
                Icon(
                    painter = painterResource(R.drawable.ic_more),
                    contentDescription = stringResource(R.string.filter),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                MenuHeader(stringResource(R.string.comic_list_show_type))
                ShowTypeLabels.forEach { (type, labelId) ->
                    DropdownMenuItem(
                        text = { Text(stringResource(labelId)) },
                        onClick = { menu = false; onEvent(HomeEvent.SetShowType(type)) },
                    )
                }
                MenuHeader(stringResource(R.string.comic_list_sort_type))
                SortTypeLabels.forEach { (type, labelId) ->
                    DropdownMenuItem(
                        text = { Text(stringResource(labelId)) },
                        onClick = { menu = false; onEvent(HomeEvent.SetSortType(type)) },
                    )
                }
            }
        }
    }
}

@Composable
private fun MenuHeader(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
    )
}

private val ShowTypeLabels = listOf(
    ComicShowType.GridLarge to R.string.comic_show_type_grid_large,
    ComicShowType.GridMedium to R.string.comic_show_type_grid_medium,
    ComicShowType.GridSmall to R.string.comic_show_type_grid_small,
    ComicShowType.List to R.string.comic_show_type_list,
)

private val SortTypeLabels = listOf(
    ComicSortType.UpdateDown to R.string.comic_list_sort_type_update_down,
    ComicSortType.UpdateUp to R.string.comic_list_sort_type_update_up,
    ComicSortType.NameUp to R.string.comic_list_sort_type_name_up,
    ComicSortType.NameDown to R.string.comic_list_sort_type_name_down,
    ComicSortType.HistoryDown to R.string.comic_list_sort_type_add_history_down,
    ComicSortType.FavoriteDown to R.string.comic_list_sort_type_add_favorite_down,
)

@Composable
private fun ComicPage(
    state: HomeUiModel,
    onEvent: (HomeEvent) -> Unit,
    onOpenComic: (Long) -> Unit,
) {
    val title = when {
        state.query.isNotEmpty() -> stringResource(R.string.search_hint)
        state.favoritesOnly -> stringResource(R.string.favorite)
        state.tagId != null -> stringResource(R.string.tag_filter_title)
        state.shelfId != null ->
            state.shelves.firstOrNull { it.id == state.shelfId }?.name ?: stringResource(R.string.tab)
        else -> stringResource(R.string.all)
    }
    Column(Modifier.fillMaxSize()) {
        TitleRow(title = title, count = state.comics.size, onEvent = onEvent)
        FilterRow(state = state, onEvent = onEvent)
        Box(Modifier.fillMaxSize()) {
            when {
                state.busy && state.comics.isEmpty() ->
                    CircularProgressIndicator(Modifier.align(Alignment.Center))

                state.comics.isEmpty() -> EmptyHint(state, onEvent)

                state.showType == ComicShowType.List -> LazyColumn(
                    contentPadding = PaddingValues(Spacing.paddingLarge),
                    verticalArrangement = Arrangement.spacedBy(Spacing.paddingMedium),
                ) {
                    items(state.comics, key = { it.id }) { comic ->
                        ComicListCard(comic) { onOpenComic(comic.id) }
                    }
                }

                else -> LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = state.showType.columnMin),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.paddingMedium),
                    verticalArrangement = Arrangement.spacedBy(Spacing.paddingMedium),
                    contentPadding = PaddingValues(Spacing.paddingLarge),
                ) {
                    items(state.comics, key = { it.id }) { comic ->
                        ComicGridCard(
                            comic = comic,
                            shelves = state.shelves,
                            onClick = { onOpenComic(comic.id) },
                            onMove = { onEvent(HomeEvent.MoveToShelf(comic.id, it)) },
                            onDelete = { onEvent(HomeEvent.DeleteComic(comic.id)) },
                        )
                    }
                }
            }
        }
    }
}

private val ComicShowType.columnMin: Dp
    get() = when (this) {
        ComicShowType.GridLarge -> 160.dp
        ComicShowType.GridMedium -> 120.dp
        ComicShowType.GridSmall -> 90.dp
        ComicShowType.List -> 120.dp
    }

@Composable
private fun FilterRow(state: HomeUiModel, onEvent: (HomeEvent) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.paddingLarge),
        horizontalArrangement = Arrangement.spacedBy(Spacing.paddingMedium),
    ) {
        Chip(
            text = stringResource(R.string.filter_all),
            selected = !state.favoritesOnly && state.shelfId == null && state.tagId == null,
            onClick = { onEvent(HomeEvent.ClearFilters) },
        )
        Chip(
            text = stringResource(R.string.filter_favorite),
            selected = state.favoritesOnly,
            onClick = { onEvent(HomeEvent.ToggleFavorites) },
        )
        state.shelves.take(4).forEach { shelf ->
            Chip(
                text = shelf.name,
                selected = state.shelfId == shelf.id,
                onClick = {
                    onEvent(HomeEvent.SelectShelf(if (state.shelfId == shelf.id) null else shelf.id))
                },
            )
        }
    }
}

@Composable
private fun Chip(text: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (selected) MaterialTheme.colorScheme.secondaryContainer
        else MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = if (selected) MaterialTheme.colorScheme.onSecondaryContainer
        else MaterialTheme.colorScheme.onSurfaceVariant,
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun EmptyHint(state: HomeUiModel, onEvent: (HomeEvent) -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(Spacing.paddingLargeLarge),
        verticalArrangement = Arrangement.spacedBy(Spacing.paddingMedium),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            stringResource(if (state.filtering) R.string.empty_filtered else R.string.empty_library_hint),
            style = MaterialTheme.typography.bodyLarge,
        )
        if (!state.filtering) {
            Text(stringResource(R.string.empty_library_sub), style = MaterialTheme.typography.bodySmall)
            androidx.compose.material3.Button(onClick = { onEvent(HomeEvent.PickLibrary) }) {
                Text(stringResource(R.string.add_local_library))
            }
        }
    }
}

/** 网格卡片：filled 卡片 + 满宽封面（0.69:1）+ 下方单行居中名称 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ComicGridCard(
    comic: Comic,
    shelves: List<Shelf>,
    onClick: () -> Unit,
    onMove: (Long?) -> Unit,
    onDelete: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    Card(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        ),
        elevation = CardDefaults.cardElevation(0.dp),
    ) {
        Column {
            Box(
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(Spacing.coverRatio)
                    .clip(RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Cover(comic)
            }
            Text(
                text = comic.name,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Spacing.paddingSmall)
                    .combinedClickable(onClick = onClick, onLongClick = { menu = true }),
            )
            Box(Modifier.size(1.dp)) {
                ShelfMenu(menu, shelves, { menu = false }, { menu = false; onMove(it) },
                    { menu = false; onDelete() })
            }
        }
    }
}

/** 列表卡片：封面在左（100dp 高、0.69 比例），名称最多两行，下面一行阅读时间 */
@Composable
private fun ComicListCard(comic: Comic, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest),
        elevation = CardDefaults.cardElevation(0.dp),
    ) {
        Row(Modifier.padding(Spacing.paddingMedium), verticalAlignment = Alignment.Top) {
            Box(
                Modifier
                    .height(Spacing.linearCoverHeight)
                    .aspectRatio(Spacing.coverRatio)
                    .clip(RoundedCornerShape(12.dp)),
            ) { Cover(comic) }
            Column(Modifier.padding(start = Spacing.paddingLarge)) {
                Text(
                    comic.name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(R.string.just_now),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun Cover(comic: Comic) {
    val cover = comic.cover
    if (cover != null) {
        AsyncImage(
            model = Uri.parse(cover),
            contentDescription = comic.name,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
    } else {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(comic.name.take(1), style = MaterialTheme.typography.headlineMedium)
        }
    }
}

@Composable
private fun ShelfMenu(
    expanded: Boolean,
    shelves: List<Shelf>,
    onDismiss: () -> Unit,
    onMove: (Long?) -> Unit,
    onDelete: () -> Unit,
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        DropdownMenuItem(text = { Text(stringResource(R.string.remove_tab)) },
            onClick = { onDismiss(); onMove(null) })
        shelves.forEach { s ->
            DropdownMenuItem(
                text = { Text("${stringResource(R.string.insert_tab)} ${s.name}") },
                onClick = { onDismiss(); onMove(s.id) },
            )
        }
        DropdownMenuItem(text = { Text(stringResource(R.string.delete_comic)) },
            onClick = { onDismiss(); onDelete() })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ShelfPage(state: HomeUiModel, onEvent: (HomeEvent) -> Unit) {
    var creating by remember { mutableStateOf(state.creatingShelf) }
    var name by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize()) {
        TitleRow(title = stringResource(R.string.tab), count = state.shelves.size, onEvent = onEvent)
        LazyColumn(
            contentPadding = PaddingValues(Spacing.paddingLarge),
            verticalArrangement = Arrangement.spacedBy(Spacing.paddingMedium),
        ) {
            items(state.shelves, key = { it.id }) { shelf ->
                Card(
                    onClick = { onEvent(HomeEvent.SelectShelf(shelf.id)) },
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    ),
                    elevation = CardDefaults.cardElevation(0.dp),
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(Spacing.paddingLarge),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            shelf.name,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = { onEvent(HomeEvent.DeleteShelf(shelf.id)) }) {
                            Icon(
                                painterResource(R.drawable.ic_delete),
                                contentDescription = stringResource(R.string.tab_setting_remove_tab),
                            )
                        }
                    }
                }
            }
        }
    }
    if (creating) {
        AlertDialog(
            onDismissRequest = { creating = false; onEvent(HomeEvent.StopCreateShelf) },
            title = { Text(stringResource(R.string.tab_setting_add_tab)) },
            text = { OutlinedTextField(value = name, onValueChange = { name = it }, singleLine = true) },
            confirmButton = {
                TextButton(onClick = {
                    if (name.isNotBlank()) onEvent(HomeEvent.CreateShelf(name))
                    name = ""; creating = false; onEvent(HomeEvent.StopCreateShelf)
                }) { Text(stringResource(R.string.add)) }
            },
            dismissButton = {
                TextButton(onClick = { creating = false; onEvent(HomeEvent.StopCreateShelf) }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}

/** 右下角播放键：旧包是 SpeedDialView，展开成「上次阅读 / 随机」两项 */
@Composable
private fun PlayFab(onLastRead: () -> Unit, onRandom: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    Column(
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(Spacing.paddingMedium),
    ) {
        if (open) {
            DialAction(R.drawable.ic_random, stringResource(R.string.random_read)) {
                open = false; onRandom()
            }
            DialAction(R.drawable.ic_history, stringResource(R.string.last_read)) {
                open = false; onLastRead()
            }
        }
        Surface(
            onClick = { open = !open },
            shape = RoundedCornerShape(16.dp),
            // 旧包展开态底色 mh_color_3、图标黑色
            color = if (open) Color(0xFF9DEAE4) else MaterialTheme.colorScheme.primaryContainer,
            contentColor = if (open) Color.Black else MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(56.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    painter = painterResource(if (open) R.drawable.ic_close else R.drawable.ic_play),
                    contentDescription = stringResource(R.string.history_read),
                )
            }
        }
    }
}

@Composable
private fun DialAction(icon: Int, label: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.paddingSmall),
        ) {
            Icon(painterResource(icon), null, Modifier.size(20.dp))
            Text(label, style = MaterialTheme.typography.labelLarge)
        }
    }
}
