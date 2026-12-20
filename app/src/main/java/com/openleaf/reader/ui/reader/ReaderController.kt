package com.openleaf.reader.ui.reader

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Rect
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.openleaf.reader.OpenleafApp
import com.openleaf.reader.data.Bookmark
import com.openleaf.reader.data.Chapter
import com.openleaf.reader.data.Comic
import com.openleaf.reader.data.Repository
import com.openleaf.reader.reader.ChapterLayout
import com.openleaf.reader.reader.PageRef
import com.openleaf.reader.reader.PageSource
import com.openleaf.reader.reader.PageSourceFactory
import com.openleaf.reader.reader.ReaderConfig
import com.openleaf.reader.reader.ScrollMode
import com.openleaf.reader.util.EdgeAnalysis
import com.openleaf.reader.util.PageCache
import com.openleaf.reader.util.WhiteEdgeTrim
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ReaderUiState(
    val loading: Boolean = true,
    val comic: Comic? = null,
    val chapters: List<Chapter> = emptyList(),
    val chapterIndex: Int = 0,
    /** 显示页映射；分屏后会多于源页数 */
    val layout: List<PageRef> = emptyList(),
    val pageCount: Int = 0,
    val page: Int = 0,
    /** 垂直长图模式的图片空间偏移 */
    val offset: Int = 0,
    val config: ReaderConfig = ReaderConfig(),
    val bookmarks: List<Bookmark> = emptyList(),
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

    /** 位图缓存由控制器持有：切章节或改配置时整体失效 */
    val cache = PageCache()

    private var source: PageSource? = null
    private var saveJob: Job? = null
    private var comicId: Long = 0L

    /**
     * 一次性恢复目标。不能用 state.page 驱动恢复：列表首次布局会先上报
     * (0, 0)，把待恢复的页码覆盖掉，实测会跳到错误深度。
     */
    private var restoreTarget: Pair<Int, Int>? = null
    fun takeRestoreTarget(): Pair<Int, Int>? = restoreTarget.also { restoreTarget = null }

    private val _scrollTarget = MutableStateFlow<Int?>(null)
    val scrollTarget: StateFlow<Int?> = _scrollTarget.asStateFlow()

    /** 压缩包落盘上限，来自应用级设置 */
    private var maxArchiveCacheGb = 2

    init {
        viewModelScope.launch {
            repo.appSettings().collect { maxArchiveCacheGb = it.maxCacheGb }
        }
        // v1 只用全局阅读配置。按漫画覆盖需要"以全局为基底再叠加"的合并语义，
        // 直接切到 per-comic 会让没配过的书退回默认值，反而丢全局设置。
        viewModelScope.launch {
            repo.observeBookmarks(comicId).collect { b ->
                _state.value = _state.value.copy(bookmarks = b)
            }
        }
        viewModelScope.launch {
            repo.readerConfig(null).collect { cfg ->
                val changed = visualKey(_state.value.config) != visualKey(cfg)
                _state.value = _state.value.copy(config = cfg)
                if (changed) cache.clear()
            }
        }
    }

    /** 会影响解码结果的配置项；这些变了，缓存的位图就不能再用 */
    private fun visualKey(c: ReaderConfig) =
        "${c.trimWhiteEdges}|${c.trimBlur}|${c.trimIgnoreSides}|${c.trimProtect}" +
            "|${c.showOriginalImage}|${c.splitWideImages}|${c.scrollMode}"

    fun open(comicId: Long, chapterId: Long? = null, page: Int? = null, offset: Int? = null) {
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
                // 书签/章节跳转传进来的位置优先于历史记录
                page = page ?: saved?.page ?: 0,
                offset = offset ?: saved?.startLoc ?: 0,
            )
            loadChapter()
        }
    }

    fun selectChapter(index: Int) {
        if (index !in _state.value.chapters.indices || index == _state.value.chapterIndex) return
        _state.value = _state.value.copy(chapterIndex = index, page = 0, offset = 0, loading = true)
        cache.clear()
        viewModelScope.launch { loadChapter() }
    }

    fun nextChapter() = selectChapter(_state.value.chapterIndex + 1)
    fun prevChapter() = selectChapter(_state.value.chapterIndex - 1)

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
            maxArchiveCacheGb = maxArchiveCacheGb,
            config32 = cfg.decode32BitColor,
        )
        source?.close()
        source = src

        // 分屏需要每页原始尺寸；bounds 只读文件头，不解码像素
        val bounds = withContext(Dispatchers.IO) {
            (0 until src.pageCount).map { runCatching { src.bounds(it) }.getOrNull() }
        }
        val layout = ChapterLayout.build(bounds, cfg)
        val page = _state.value.page.coerceIn(0, maxOf(0, layout.size - 1))
        val offset = _state.value.offset
        restoreTarget = (page to offset).takeIf { page > 0 || offset > 0 }

        _state.value = _state.value.copy(
            loading = false,
            layout = layout,
            pageCount = layout.size,
            page = page,
            error = if (layout.isEmpty()) "该章节没有图片" else null,
        )
    }

    /**
     * 取一个显示页的最终位图：解码 -> 裁白边 -> 分屏 -> 入缓存。
     * 顺序固定为先裁再分，否则会把白边切进每一段。
     */
    suspend fun pageBitmap(ref: PageRef, reqWidth: Int, cfg: ReaderConfig): Bitmap? {
        val key = cacheKey(ref, reqWidth, cfg)
        cache.get(key)?.let { return it }
        val raw = source?.decode(ref.sourcePage, reqWidth, null) ?: return null

        val trimmed: Bitmap = if (cfg.trimWhiteEdges) {
            val ins = EdgeAnalysis.measure(raw, cfg.trimBlur, cfg.trimIgnoreSides, cfg.trimProtect)
            val cropped = ins?.takeIf { !it.isEmpty }?.let { i ->
                val w = raw.width - i.left - i.right
                val h = raw.height - i.top - i.bottom
                if (w > 0 && h > 0) Bitmap.createBitmap(raw, i.left, i.top, w, h) else null
            }
            if (cropped != null) {
                raw.recycle()
                cropped
            } else raw
        } else raw

        val out: Bitmap = if (ref.parts > 1) {
            val ranges = WhiteEdgeTrim.splitRanges(trimmed.height, ref.parts)
            val r = ranges.getOrNull(ref.part)
            if (r != null && r.last >= r.first) {
                Bitmap.createBitmap(trimmed, 0, r.first, trimmed.width, r.last - r.first + 1)
            } else trimmed
        } else trimmed

        if (out !== trimmed && !trimmed.isRecycled) trimmed.recycle()
        cache.put(key, out)
        return out
    }

    private fun cacheKey(ref: PageRef, reqWidth: Int, cfg: ReaderConfig): String =
        "${ref.sourcePage}.${ref.part}/${ref.parts}@$reqWidth#" +
            (if (cfg.trimWhiteEdges) "t${cfg.trimBlur}_${cfg.trimIgnoreSides}${cfg.trimProtect}" else "0") +
            (if (cfg.splitWideImages) "s" else "")

    /** 需要直接拿源页（例如详情页缩略）时用 */
    suspend fun decode(page: Int, reqWidth: Int, sub: Rect?): Bitmap? =
        source?.decode(page, reqWidth, sub)

    fun onPage(page: Int, offset: Int) {
        val s = _state.value
        if (page == s.page && offset == s.offset) return
        _state.value = s.copy(page = page, offset = offset)
        scheduleSave()
    }

    fun updateConfig(c: ReaderConfig) {
        val changed = visualKey(_state.value.config) != visualKey(c)
        _state.value = _state.value.copy(config = c)
        if (changed) cache.clear()
        viewModelScope.launch { repo.saveReaderConfig(null, c) }
    }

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

    suspend fun bookmarkNow(comicId: Long, chapterId: Long, page: Int, offset: Int) {
        val src = _state.value.layout.getOrNull(page)
        repo.addBookmark(comicId, chapterId, src?.sourcePage ?: page, offset, null)
    }

    /** 退到后台时立即落库，不等防抖窗口。存的是源页，避免分屏后语义漂移 */
    suspend fun flushNow() {
        saveJob?.cancel()
        val s = _state.value
        val id = s.comic?.id ?: return
        val src = s.layout.getOrNull(s.page)
        repo.saveProgress(id, s.chapter?.id ?: 0L, src?.sourcePage ?: s.page, s.offset)
    }

    private fun scheduleSave() {
        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            delay(600)
            flushNow()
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
