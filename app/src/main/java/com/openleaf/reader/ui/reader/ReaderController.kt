package com.openleaf.reader.ui.reader

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Rect
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.openleaf.reader.OpenleafApp
import com.openleaf.reader.data.Chapter
import com.openleaf.reader.data.Comic
import com.openleaf.reader.data.Repository
import com.openleaf.reader.reader.PageSource
import com.openleaf.reader.reader.PageSourceFactory
import com.openleaf.reader.reader.ReaderConfig
import com.openleaf.reader.reader.ScrollMode
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class ReaderUiState(
    val loading: Boolean = true,
    val comic: Comic? = null,
    val chapters: List<Chapter> = emptyList(),
    val chapterIndex: Int = 0,
    val pageCount: Int = 0,
    val page: Int = 0,
    /** 垂直长图模式下的图片空间偏移 */
    val offset: Int = 0,
    val config: ReaderConfig = ReaderConfig(),
    val error: String? = null,
) {
    val chapter: Chapter? get() = chapters.getOrNull(chapterIndex)
    val isVertical: Boolean get() = config.scrollMode == ScrollMode.VerticalContinuous
    val canPrevChapter: Boolean get() = chapterIndex > 0
    val canNextChapter: Boolean get() = chapterIndex < chapters.lastIndex
}

class ReaderController(private val repo: Repository) : ViewModel() {

    private val context: Context get() = OpenleafApp.of()

    private val _state = MutableStateFlow(ReaderUiState())
    val state: StateFlow<ReaderUiState> = _state.asStateFlow()

    private var source: PageSource? = null
    private var saveJob: Job? = null
    private var comicId: Long = 0L

    init {
        // v1 只用全局阅读配置。按漫画覆盖需要"以全局为基底再叠加"的合并语义，
        // 现在接上去会让没配过的漫画退回默认值，反而丢全局设置，故留到有合并实现时再接。
        viewModelScope.launch {
            repo.readerConfig(null).collect { cfg ->
                _state.value = _state.value.copy(config = cfg)
            }
        }
    }

    fun open(comicId: Long, chapterId: Long? = null) {
        this.comicId = comicId
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, error = null)
            val comic = repo.comic(comicId)
            if (comic == null) {
                _state.value = _state.value.copy(loading = false, error = "找不到这本漫画")
                return@launch
            }
            val chapters = repo.chapters(comicId)
            if (chapters.isEmpty()) {
                _state.value = _state.value.copy(loading = false, comic = comic, error = "没有可阅读的章节")
                return@launch
            }
            val saved = repo.progress(comicId)
            val idx = chapterId?.let { id -> chapters.indexOfFirst { it.id == id }.takeIf { it >= 0 } }
                ?: saved?.let { s -> chapters.indexOfFirst { it.id == s.chapterId }.takeIf { it >= 0 } }
                ?: 0
            _state.value = _state.value.copy(
                comic = comic,
                chapters = chapters,
                chapterIndex = idx,
                page = saved?.page ?: 0,
                offset = saved?.startLoc ?: 0,
            )
            loadChapter()
        }
    }

    fun selectChapter(index: Int) {
        if (index !in _state.value.chapters.indices || index == _state.value.chapterIndex) return
        _state.value = _state.value.copy(chapterIndex = index, page = 0, offset = 0, loading = true)
        viewModelScope.launch { loadChapter() }
    }

    fun nextChapter() = selectChapter(_state.value.chapterIndex + 1)
    fun prevChapter() = selectChapter(_state.value.chapterIndex - 1)

    /**
     * 外部（音量键、章节列表）请求跳页。UI 侧消费后清空，避免重组时重复滚动。
     */
    private val _scrollTarget = MutableStateFlow<Int?>(null)
    val scrollTarget: StateFlow<Int?> = _scrollTarget.asStateFlow()

    fun requestPage(page: Int) { _scrollTarget.value = page }
    fun consumeScrollTarget() { _scrollTarget.value = null }

    fun nextPageOrChapter() {
        val s = _state.value
        when {
            s.page + 1 < s.pageCount -> requestPage(s.page + 1)
            s.canNextChapter -> nextChapter()
        }
    }

    fun prevPageOrChapter() {
        val s = _state.value
        when {
            s.page - 1 >= 0 -> requestPage(s.page - 1)
            s.canPrevChapter -> prevChapter()
        }
    }

    private suspend fun loadChapter() {
        val ch = _state.value.chapter
        if (ch == null) {
            _state.value = _state.value.copy(loading = false, error = "章节不存在")
            return
        }
        val cfg = _state.value.config
        val src = PageSourceFactory.create(
            context = context,
            type = ch.type,
            path = ch.path,
            loadNestedImages = cfg.loadNestedImages,
        )
        source?.close()
        source = src
        val page = _state.value.page.coerceIn(0, maxOf(0, src.pageCount - 1))
        _state.value = _state.value.copy(
            loading = false,
            pageCount = src.pageCount,
            page = page,
            error = if (src.pageCount == 0) "该章节没有图片" else null,
        )
    }

    /** 供 UI 解码一页；reqWidth <= 0 表示原图（对应"原图显示"） */
    suspend fun decode(page: Int, reqWidth: Int, sub: Rect?): Bitmap? =
        source?.decode(page, reqWidth, sub)

    suspend fun bounds(page: Int): Pair<Int, Int>? = source?.bounds(page)

    fun onPage(page: Int, offset: Int) {
        val s = _state.value
        if (page == s.page && offset == s.offset) return
        _state.value = s.copy(page = page, offset = offset)
        scheduleSave()
    }

    suspend fun bookmarkNow(comicId: Long, chapterId: Long, page: Int, offset: Int) {
        repo.addBookmark(comicId, chapterId, page, offset, source?.let { "p$page" })
    }

    /** 退到后台时立即落库，不等防抖窗口 */
    /** 设置面板改动即写回全局配置；Flow 会把它推回 state */
    fun updateConfig(c: ReaderConfig) {
        _state.value = _state.value.copy(config = c)
        viewModelScope.launch { repo.saveReaderConfig(null, c) }
    }

    suspend fun flushNow() {
        saveJob?.cancel()
        val s = _state.value
        val id = s.comic?.id ?: return
        repo.saveProgress(id, s.chapter?.id ?: 0L, s.page, s.offset)
    }

    private fun scheduleSave() {
        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            delay(600)   // 滚动过程中不频繁写库
            val s = _state.value
            val id = s.comic?.id ?: return@launch
            repo.saveProgress(id, s.chapter?.id ?: 0L, s.page, s.offset)
        }
    }

    override fun onCleared() {
        saveJob?.cancel()
        source?.close()
        source = null
        super.onCleared()
    }
}
