package com.openleaf.reader.ui.home

import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Snackbar
import androidx.compose.material3.TextButton
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.openleaf.reader.R
import com.openleaf.reader.data.Comic

@Composable
fun HomeScreen(state: HomeUiModel, onEvent: (HomeEvent) -> Unit) {
    // 提示条由状态直接驱动：SnackbarHost 的挂起 API 在 material3 各版本里改过名
    // (showSnackbar -> showMessage)，用状态渲染可以避开这种版本耦合。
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
            ExtendedFloatingActionButton(
                onClick = { onEvent(HomeEvent.PickLibrary) },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.add_local_library)) },
            )
        },
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            when {
                state.comics.isEmpty() && state.busy ->
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))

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
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(state.comics, key = { it.id }) { comic ->
                        ComicCard(comic = comic, onClick = { onEvent(HomeEvent.OpenComic(comic.id)) })
                    }
                }
            }
        }
    }
}

@Composable
private fun ComicCard(comic: Comic, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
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
        }
        Text(
            text = comic.name,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 2,
            modifier = Modifier.padding(horizontal = 2.dp),
        )
    }
}
