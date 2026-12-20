package com.openleaf.reader.ui.home

import android.net.Uri
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import com.openleaf.reader.ui.settings.AppSettingsSheet
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.openleaf.reader.R
import com.openleaf.reader.data.Comic

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(state: HomeUiModel, onEvent: (HomeEvent) -> Unit) {
    var search by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    // 提示条由状态直接驱动：SnackbarHost 的挂起 API 在 material3 各版本里改过名
    // (showSnackbar -> showMessage)，用状态渲染可以避开这种版本耦合。
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    if (search) {
                        OutlinedTextField(
                            value = state.query,
                            onValueChange = { onEvent(HomeEvent.QueryChanged(it)) },
                            placeholder = { Text(stringResource(R.string.search_hint)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { search = true }),
                        )
                    } else {
                        Text(stringResource(R.string.home_title))
                    }
                },
                actions = {
                    if (search) {
                        IconButton(onClick = {
                            onEvent(HomeEvent.QueryChanged(""))
                            search = false
                        }) { Icon(Icons.Filled.Close, contentDescription = "关闭搜索") }
                    } else {
                        IconButton(onClick = { search = true }) {
                            Icon(Icons.Filled.Search, contentDescription = "搜索")
                        }
                        IconButton(onClick = { showSettings = true }) {
                            Icon(Icons.Filled.Settings, contentDescription = "设置")
                        }
                    }
                },
            )
        },
        snackbarHost = {
            state.message?.let { msg ->
                Snackbar {
                    Text(msg, maxLines = 2)
                    TextButton(onClick = { onEvent(HomeEvent.DismissMessage) }) { Text("知道了") }
                }
            }
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { onEvent(HomeEvent.PickLibrary) },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.add_local_library)) },
            )
        },
    ) { padding ->
        if (showSettings) {
            ModalBottomSheet(onDismissRequest = { showSettings = false }) {
                AppSettingsSheet(
                    settings = state.appSettings,
                    archiveBytes = state.archiveBytes,
                    imageBytes = state.imageBytes,
                    libraries = state.libraries,
                    onRefreshLibrary = { onEvent(HomeEvent.RefreshLibrary(it)) },
                    onRemoveLibrary = { onEvent(HomeEvent.RemoveLibrary(it)) },
                    onChange = { onEvent(HomeEvent.UpdateAppSettings(it)) },
                    onClearArchives = { onEvent(HomeEvent.ClearArchives) },
                    onClearImages = { onEvent(HomeEvent.ClearImages) },
                )
            }
        }
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            ShelfBar(state = state, onEvent = onEvent)
            Box(Modifier.fillMaxSize()) {
                when {
                    state.busy && state.comics.isEmpty() ->
                        CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))

                    state.comics.isEmpty() && state.filtering -> Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) { Text(stringResource(R.string.empty_filtered)) }

                    state.comics.isEmpty() -> Column(
                        modifier = Modifier.align(Alignment.Center),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(stringResource(R.string.empty_library_hint), style = MaterialTheme.typography.bodyLarge)
                        Text(stringResource(R.string.empty_library_sub), style = MaterialTheme.typography.bodySmall)
                    }

                    else -> LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 108.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(12.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(state.comics, key = { it.id }) { comic ->
                            ComicCard(
                                comic = comic,
                                shelves = state.shelves,
                                onClick = { onEvent(HomeEvent.OpenComic(comic.id)) },
                                onMove = { shelfId -> onEvent(HomeEvent.MoveToShelf(comic.id, shelfId)) },
                                onDelete = { onEvent(HomeEvent.DeleteComic(comic.id)) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ShelfBar(state: HomeUiModel, onEvent: (HomeEvent) -> Unit) {
    var creating by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    LazyRow(
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            FilterChip(
                selected = state.favoritesOnly,
                onClick = { onEvent(HomeEvent.ToggleFavorites) },
                label = { Text(stringResource(R.string.filter_favorite)) },
            )
        }
        item {
            FilterChip(
                selected = state.shelfId == null && !state.favoritesOnly,
                onClick = { onEvent(HomeEvent.SelectShelf(null)) },
                label = { Text(stringResource(R.string.filter_all)) },
            )
        }
        items(state.shelves, key = { it.id }) { shelf ->
            FilterChip(
                selected = state.shelfId == shelf.id,
                onClick = { onEvent(HomeEvent.SelectShelf(if (state.shelfId == shelf.id) null else shelf.id)) },
                label = { Text(shelf.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            )
        }
        item {
            FilterChip(selected = false, onClick = { creating = true }, label = { Text("新建分栏") })
        }
        // 标签筛选是从详情页点进来的，得有个地方退出去
        if (state.tagId != null) {
            item {
                FilterChip(
                    selected = true,
                    onClick = { onEvent(HomeEvent.SelectTag(null)) },
                    label = { Text("标签筛选") },
                    trailingIcon = { Icon(Icons.Filled.Close, contentDescription = "退出标签筛选") },
                )
            }
        }
    }
    if (creating) {
        AlertDialog(
            onDismissRequest = { creating = false },
            title = { Text("新建分栏") },
            text = {
                OutlinedTextField(value = name, onValueChange = { name = it }, singleLine = true, label = { Text("名称") })
            },
            confirmButton = {
                TextButton(onClick = {
                    onEvent(HomeEvent.CreateShelf(name))
                    name = ""; creating = false
                }) { Text("创建") }
            },
            dismissButton = {
                TextButton(onClick = { name = ""; creating = false }) { Text("取消") }
            },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ComicCard(
    comic: Comic,
    shelves: List<com.openleaf.reader.data.Shelf>,
    onClick: () -> Unit,
    onMove: (Long?) -> Unit,
    onDelete: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = { menu = true }),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.7f)
                .clip(MaterialTheme.shapes.medium),
            contentAlignment = Alignment.Center,
        ) {
            val cover = comic.cover
            if (cover != null) {
                AsyncImage(
                    model = Uri.parse(cover),
                    contentDescription = comic.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Text(comic.name.take(1), style = MaterialTheme.typography.headlineMedium)
            }
            Box(Modifier.width(1.dp)) {
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text("移出分栏") }, onClick = { menu = false; onMove(null) })
                    shelves.forEach { s ->
                        DropdownMenuItem(text = { Text("移入 ${s.name}") }, onClick = { menu = false; onMove(s.id) })
                    }
                    DropdownMenuItem(text = { Text("从书架删除") }, onClick = { menu = false; onDelete() })
                }
            }
        }
        Text(
            text = comic.name,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 2,
            modifier = Modifier.padding(horizontal = 2.dp),
        )
    }
}
