package com.openleaf.reader.ui.home

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.openleaf.reader.OpenleafApp
import com.openleaf.reader.data.Comic
import com.openleaf.reader.data.Library
import com.openleaf.reader.data.Repository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface HomeEvent {
    /** UI 层拉起 SAF 目录选择器 */
    data object PickLibrary : HomeEvent
    data class Picked(val uri: Uri) : HomeEvent
    data class OpenComic(val comicId: Long) : HomeEvent
    data class RemoveLibrary(val id: Long) : HomeEvent
    data class RefreshLibrary(val id: Long) : HomeEvent
    data object DismissMessage : HomeEvent
}

data class HomeUiModel(
    val libraries: List<Library> = emptyList(),
    val comics: List<Comic> = emptyList(),
    val busy: Boolean = false,
    val message: String? = null,
)

class HomeViewModel(private val repo: Repository) : ViewModel() {

    private val _state = MutableStateFlow(HomeUiModel(busy = true))
    val state: StateFlow<HomeUiModel> = _state.asStateFlow()

    init {
        viewModelScope.launch { repo.observeLibraries().collect { libs -> _state.value = _state.value.copy(libraries = libs) } }
        viewModelScope.launch { repo.observeRecent(120).collect { rows -> _state.value = _state.value.copy(comics = rows, busy = false) } }
    }

    fun on(event: HomeEvent) {
        when (event) {
            HomeEvent.PickLibrary, is HomeEvent.OpenComic -> Unit // 需要 Activity，UI 层自行处理
            HomeEvent.DismissMessage -> _state.value = _state.value.copy(message = null)
            is HomeEvent.RemoveLibrary -> viewModelScope.launch {
                repo.removeLibrary(event.id)
                _state.value = _state.value.copy(message = "已删除仓库")
            }
            is HomeEvent.RefreshLibrary -> runLibraryJob(event.id, refreshing = true)
            is HomeEvent.Picked -> runLibraryJob(null, refreshing = false, uri = event.uri)
        }
    }

    private fun runLibraryJob(libraryId: Long?, refreshing: Boolean, uri: Uri? = null) {
        viewModelScope.launch {
            _state.value = _state.value.copy(busy = true)
            val result = when {
                refreshing && libraryId != null -> repo.refreshLibrary(libraryId)
                uri != null -> repo.addLibrary(uri)
                else -> Result.success(0)
            }
            result
                .onSuccess { n ->
                    _state.value = _state.value.copy(
                        busy = false,
                        message = if (refreshing) "更新完成，$n 部漫画" else "已导入 $n 部漫画",
                    )
                }
                .onFailure { e ->
                    _state.value = _state.value.copy(busy = false, message = "失败：${e.message ?: "未知错误"}")
                }
        }
    }

    companion object {
        fun factory() = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                val app = OpenleafApp.of()
                return HomeViewModel(Repository(app, app.db)) as T
            }
        }
    }
}
