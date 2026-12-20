package com.openleaf.reader.ui.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.openleaf.reader.OpenleafApp
import com.openleaf.reader.data.Bookmark
import com.openleaf.reader.data.Chapter
import com.openleaf.reader.data.Comic
import com.openleaf.reader.data.Progress
import com.openleaf.reader.data.Repository
import com.openleaf.reader.reader.ReaderConfig
import com.openleaf.reader.data.Tag
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class DetailUiState(
    val loading: Boolean = true,
    val comic: Comic? = null,
    val chapters: List<Chapter> = emptyList(),
    val progress: Progress? = null,
    val favorite: Boolean = false,
    val bookmarks: List<Bookmark> = emptyList(),
    val tags: List<Tag> = emptyList(),
    val allTags: List<Tag> = emptyList(),
    val config: ReaderConfig = ReaderConfig(),
    val message: String? = null,
) {
    /** 阅读记录落在哪一章；找不到（章节被删）时按第一章算 */
    val currentChapterIndex: Int
        get() = progress?.chapterId?.let { id -> chapters.indexOfFirst { it.id == id } }?.takeIf { it >= 0 } ?: 0
    val readPages: Int get() = progress?.page ?: 0
}

class DetailController(private val repo: Repository) : ViewModel() {

    private val _state = MutableStateFlow(DetailUiState())
    val state: StateFlow<DetailUiState> = _state.asStateFlow()

    private var comicId: Long = 0L

    fun open(id: Long) {
        if (comicId == id) return
        comicId = id
        viewModelScope.launch {
            _state.value = DetailUiState()
            _state.value = _state.value.copy(comic = repo.comic(id), loading = false)
            repo.observeChapters(id).collect { ch -> _state.value = _state.value.copy(chapters = ch) }
        }
        viewModelScope.launch { repo.observeBookmarks(id).collect { b -> _state.value = _state.value.copy(bookmarks = b) } }
        viewModelScope.launch { repo.observeComicTags(id).collect { t -> _state.value = _state.value.copy(tags = t) } }
        viewModelScope.launch { repo.observeTags().collect { t -> _state.value = _state.value.copy(allTags = t) } }
        viewModelScope.launch { repo.readerConfig(null).collect { c -> _state.value = _state.value.copy(config = c) } }
    }

    /** 进度是阅读页写的，这里每次回到详情都重新读一次 */
    fun reloadProgress() {
        viewModelScope.launch {
            val id = comicId
            if (id == 0L) return@launch
            _state.value = _state.value.copy(
                progress = repo.progress(id),
                favorite = repo.isFavorite(id),
            )
        }
    }

    fun toggleFavorite() = viewModelScope.launch {
        val id = comicId
        if (id == 0L) return@launch
        _state.value = _state.value.copy(favorite = repo.toggleFavorite(id))
    }

    fun deleteBookmark(id: Long) = viewModelScope.launch { repo.deleteBookmark(id) }

    fun clearProgress() = viewModelScope.launch {
        repo.clearProgress(comicId)
        _state.value = _state.value.copy(progress = null, message = "已删除阅读记录")
    }

    /** 返回 false 表示取消，UI 自己弹确认 */
    fun deleteComic(): Boolean {
        val id = comicId
        if (id == 0L) return false
        viewModelScope.launch { repo.deleteComic(id) }
        return true
    }

    fun saveConfig(c: ReaderConfig) = viewModelScope.launch { repo.saveReaderConfig(null, c) }

    fun rename(name: String) = viewModelScope.launch {
        if (comicId != 0L && name.isNotBlank()) repo.renameComic(comicId, name.trim())
    }

    fun chapterName(chapterId: Long): String? = _state.value.chapters.firstOrNull { it.id == chapterId }?.name

    fun addTag(name: String) = viewModelScope.launch {
        val id = comicId
        if (id == 0L) return@launch
        repo.addTagToComic(id, name)
    }

    fun removeTag(tagId: Long) = viewModelScope.launch { repo.removeTagFromComic(tagId, comicId) }

    fun consumeMessage() { _state.value = _state.value.copy(message = null) }

    companion object {
        fun factory() = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                DetailController(Repository(OpenleafApp.of(), OpenleafApp.of().db)) as T
        }
    }
}
