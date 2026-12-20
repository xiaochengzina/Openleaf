package com.openleaf.reader.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.openleaf.reader.OpenleafApp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn

data class HomeState(
    val libraries: List<LibraryRow> = emptyList(),
    val comics: List<ComicRow> = emptyList(),
    val loading: Boolean = true,
)

data class LibraryRow(val id: Long, val name: String, val comicCount: Int)
data class ComicRow(val id: Long, val name: String, val coverUri: String?, val chapterCount: Int)

sealed interface HomeEvent {
    data object AddLibrary : HomeEvent
    data class OpenComic(val comicId: Long) : HomeEvent
    data class RemoveLibrary(val id: Long) : HomeEvent
}

class HomeViewModel : ViewModel() {

    private val app get() = OpenleafApp.of()
    private val db get() = app.db

    val state = MutableStateFlow(HomeState())

    init {
        refresh()
    }

    fun on(event: HomeEvent) {
        when (event) {
            HomeEvent.AddLibrary -> { /* TODO: 拉起 SAF OpenDocumentTree 并入库 */ }
            is HomeEvent.RemoveLibrary -> { /* TODO: 删除仓库并级联清理 */ }
            is HomeEvent.OpenComic -> { /* TODO: 跳详情页或直接进阅读（取决于 skipDetailPage） */ }
        }
    }
}
