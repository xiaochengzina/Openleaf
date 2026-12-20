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
import com.openleaf.reader.util.PageCache
import com.openleaf.reader.util.EdgeAnalysis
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
    /** 位图缓存由控制器持有：切章节、改配置都要整体失效 */
    val cache = PageCache()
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
        val offset = _state.value.offset
        restoreTarget = (page to offset).takeIf { page > 0 || offset > 0 }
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

    /**
     * 取一页的最终显示位图：解码 -> 按配置裁白边 -> 入缓存。
     * 缓存键包含裁剪相关配置，否则改完开关会读到上一次的图。
     */
    suspend fun pageBitmap(page: Int, reqWidth: Int, cfg: ReaderConfig): Bitmap? {
        val key = cacheKey(page, reqWidth, cfg)
        cache.get(key)?.let { return it }
        val raw = source?.decode(page, reqWidth, null) ?: return null
        val out = if (cfg.trimWhiteEdges) {
            val ins = EdgeAnalysis.measure(raw, cfg.trimBlur, cfg.trimIgnoreSides, cfg.trimProtect)
            if (ins != null && !ins.isEmpty) {
                val w = raw.width - ins.left - ins.right
                val h = raw.height - ins.top - ins.bottom
                if (w > 0 && h > 0) Bitmap.createBitmap(raw, ins.left, ins.top, w, h)
                    .also { if (it !== raw) raw.recycle() }
                else raw
            } else raw
        } else raw
        cache.put(key, out)
        return out
    }

    private fun cacheKey(page: Int, reqWidth: Int, cfg: ReaderConfig): String =
        "$page@$reqWidth#${if (cfg.trimWhiteEdges) "t${cfg.trimBlur}_${cfg.trimIgnoreSides}${cfg.trimProtect}" else "0"}"

    /**
     * 一次性恢复目标。不能用 state.page 驱动恢复：列表首次布局会先上报
     * (0, 0)，把待恢复的页码覆盖掉，实测会跳到错误的深度。
     */
    private var restoreTarget: Pair<Int, Int>? = null

    fun takeRestoreTarget(): Pair<Int, Int>? = restoreTarget.also { restoreTarget = null }

    /** 换配置或换章节时清掉位图缓存，避免旧裁剪结果占着预算 */
    fun invalidateBitmaps() = cache.clear()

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
        val old = _state.value.config
        _state.value = _state.value.copy(config = c)
        // 影响画面结果的开关一变，旧位图就不能再复用
        if (old.trimWhiteEdges != c.trimWhiteEdges || old.trimBlur != c.trimBlur ||
            old.trimIgnoreSides != c.trimIgnoreSides || old.trimProtect != c.trimProtect ||
            old.showOriginalImage != c.showOriginalImage
        ) cache.clear()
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
        cache.clear()
        source?.close()
        source = null
        super.onCleared()
    }
}
