package com.openleaf.reader.ui.home

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.openleaf.reader.OpenleafApp
import com.openleaf.reader.data.AppSettings
import com.openleaf.reader.util.CacheStats
import com.openleaf.reader.data.Comic
import com.openleaf.reader.data.Library
import com.openleaf.reader.data.Repository
import com.openleaf.reader.data.Shelf
import kotlinx.coroutines.Job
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
    data class QueryChanged(val text: String) : HomeEvent
    data object ToggleFavorites : HomeEvent
    /** null 表示回到"全部" */
    data class SelectShelf(val id: Long?) : HomeEvent
    data class SelectTag(val id: Long?) : HomeEvent
    data class CreateShelf(val name: String) : HomeEvent
    data class DeleteShelf(val id: Long) : HomeEvent
    data class MoveToShelf(val comicId: Long, val shelfId: Long?) : HomeEvent
    data class DeleteComic(val comicId: Long) : HomeEvent
    data class UpdateAppSettings(val settings: AppSettings) : HomeEvent
    data object ClearArchives : HomeEvent
    data object ClearImages : HomeEvent
    data object DismissMessage : HomeEvent
}

data class HomeUiModel(
    val libraries: List<Library> = emptyList(),
    val shelves: List<Shelf> = emptyList(),
    val comics: List<Comic> = emptyList(),
    val busy: Boolean = false,
    val message: String? = null,
    val query: String = "",
    val favoritesOnly: Boolean = false,
    val shelfId: Long? = null,
    val tagId: Long? = null,
    val appSettings: AppSettings = AppSettings(),
    val archiveBytes: Long = 0L,
    val imageBytes: Long = 0L,
) {
    val filtering: Boolean get() = query.isNotBlank() || favoritesOnly || shelfId != null || tagId != null
}

class HomeViewModel(private val repo: Repository) : ViewModel() {

    private val _state = MutableStateFlow(HomeUiModel(busy = true))
    val state: StateFlow<HomeUiModel> = _state.asStateFlow()

    /** 筛选条件一变就要换数据源，用可取消的 Job 而不是三个并列的 collect */
    private var listJob: Job? = null

    init {
        viewModelScope.launch { repo.observeLibraries().collect { l -> _state.value = _state.value.copy(libraries = l) } }
        viewModelScope.launch { repo.observeShelves().collect { s -> _state.value = _state.value.copy(shelves = s) } }
        viewModelScope.launch { repo.appSettings().collect { a -> _state.value = _state.value.copy(appSettings = a) } }
        applyFilter()
        refreshCacheStats()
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
            is HomeEvent.QueryChanged -> { _state.value = _state.value.copy(query = event.text); applyFilter() }
            HomeEvent.ToggleFavorites -> {
                _state.value = _state.value.copy(favoritesOnly = !_state.value.favoritesOnly)
                applyFilter()
            }
            is HomeEvent.SelectShelf -> {
                _state.value = _state.value.copy(shelfId = event.id, tagId = null)
                applyFilter()
            }
            is HomeEvent.SelectTag -> {
                _state.value = _state.value.copy(tagId = event.id, shelfId = null)
                applyFilter()
            }
            is HomeEvent.CreateShelf -> if (event.name.isNotBlank()) viewModelScope.launch {
                repo.createShelf(event.name.trim())
            }
            is HomeEvent.DeleteShelf -> viewModelScope.launch {
                repo.deleteShelf(event.id)
                if (_state.value.shelfId == event.id) {
                    _state.value = _state.value.copy(shelfId = null)
                    applyFilter()
                }
            }
            is HomeEvent.MoveToShelf -> viewModelScope.launch {
                repo.setComicTab(event.comicId, event.shelfId)
                _state.value = _state.value.copy(message = if (event.shelfId == null) "已移出分栏" else "已移入分栏")
            }
            HomeEvent.ClearArchives -> viewModelScope.launch {
                val n = CacheStats.clearArchives(OpenleafApp.of())
                _state.value = _state.value.copy(message = "已释放 ${n / 1024 / 1024} MB 压缩包缓存")
                refreshCacheStats()
            }
            HomeEvent.ClearImages -> viewModelScope.launch {
                val n = CacheStats.clearImages(OpenleafApp.of())
                _state.value = _state.value.copy(message = "已释放 ${n / 1024 / 1024} MB 图片缓存")
                refreshCacheStats()
            }
            is HomeEvent.UpdateAppSettings -> viewModelScope.launch {
                repo.saveAppSettings(event.settings)
                refreshCacheStats()
            }
            is HomeEvent.DeleteComic -> viewModelScope.launch {
                repo.deleteComic(event.comicId)
                _state.value = _state.value.copy(message = "已从书架删除")
            }
        }
    }

    fun refreshCacheStats() {
        viewModelScope.launch {
            val ctx = OpenleafApp.of()
            _state.value = _state.value.copy(
                archiveBytes = CacheStats.archiveBytes(ctx),
                imageBytes = CacheStats.imageBytes(ctx),
            )
        }
    }

    private fun applyFilter() {
        listJob?.cancel()
        val s = _state.value
        listJob = viewModelScope.launch {
            _state.value = _state.value.copy(busy = true)
            val flow = when {
                s.query.isNotBlank() -> repo.searchComics(s.query.trim())
                s.favoritesOnly -> repo.observeFavorites()
                s.tagId != null -> repo.observeTaggedComics(s.tagId)
                s.shelfId != null -> repo.observeShelfComics(s.shelfId)
                else -> repo.observeRecent(200)
            }
            flow.collect { rows -> _state.value = _state.value.copy(comics = rows, busy = false) }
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
                    applyFilter()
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
