package com.openleaf.reader.data

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.openleaf.reader.scan.LibraryScanner
import com.openleaf.reader.util.NaturalSort
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 首页需要的数据。 */
data class HomeUiState(
    val libraries: List<Library> = emptyList(),
    val comics: List<Comic> = emptyList(),
    val loading: Boolean = false,
    val message: String? = null,
)

class Repository(private val context: Context, private val db: OpenleafDb) {

    private val settings = SettingsStore(context)

    fun appSettings() = settings.appSettings
    suspend fun saveAppSettings(s: AppSettings) = settings.setAppSettings(s)
    fun readerConfig(comicId: Long?) = settings.readerConfig(comicId)
    suspend fun saveReaderConfig(comicId: Long?, c: com.openleaf.reader.reader.ReaderConfig) =
        settings.setReaderConfig(comicId, c)

    /**
     * 绑定一个 SAF 目录树并入库。持久化 URI 权限由调用方（Activity）在
     * 拿到返回结果时 takePersistableUriPermission 完成。
     */
    suspend fun addLibrary(treeUri: Uri): Result<Int> = runCatching {
        val doc = DocumentFile.fromTreeUri(context, treeUri)
            ?: error("无法访问该目录")
        val name = doc.name ?: "未命名仓库"
        val uriText = treeUri.toString()
        // 同一目录重复选择时按刷新处理，否则会插出第二个仓库和一份重复书架
        val existing = db.libraryDao().findByUri(uriText)
        val id = existing?.id ?: db.libraryDao().insert(
            Library(name = name, uri = uriText),
        )
        if (existing != null) db.comicDao().clearLibrary(id)
        val comics = LibraryScanner(context).scan(treeUri)
        comics.forEach { sc ->
            val comicId = db.comicDao().insert(
                Comic(
                    libraryId = id,
                    state = 1,
                    uri = sc.uri,
                    name = sc.name,
                    sortName = sc.sortName,
                    cover = sc.coverUri,
                    updateDate = System.currentTimeMillis(),
                ),
            )
            if (comicId == -1L) return@forEach
            sc.chapters.forEach { ch ->
                db.chapterDao().insert(
                    Chapter(
                        comicId = comicId,
                        type = ch.type,
                        path = ch.path,
                        name = ch.name,
                        imageCount = ch.imageCount,
                    ),
                )
            }
        }
        db.libraryDao().markScanned(id, System.currentTimeMillis())
        comics.size
    }

    /** 重新扫描某个仓库：清掉旧的漫画与章节再重建。 */
    suspend fun refreshLibrary(libraryId: Long): Result<Int> = runCatching {
        val lib = db.libraryDao().byId(libraryId) ?: error("仓库不存在")
        db.comicDao().clearLibrary(libraryId)
        db.libraryDao().delete(lib)
        addLibrary(Uri.parse(lib.uri)).getOrThrow()
    }

    suspend fun removeLibrary(libraryId: Long) {
        db.libraryDao().byId(libraryId)?.let { db.libraryDao().delete(it) }
    }

    fun observeLibraries() = db.libraryDao().observeAll()
    fun observeComics(libraryId: Long) = db.comicDao().observeByLibrary(libraryId)
    fun observeRecent(limit: Int = 60) = db.comicDao().observeRecent(limit)
    fun observeChapters(comicId: Long) = db.chapterDao().observeByComic(comicId)
    fun observeShelves() = db.shelfDao().observeAll()
    fun observeTags() = db.tagDao().observeAll()
    fun observeBookmarks(comicId: Long) = db.bookmarkDao().observeByComic(comicId)

    suspend fun comic(id: Long) = db.comicDao().byId(id)
    suspend fun chapters(comicId: Long) = db.chapterDao().listByComic(comicId)
    suspend fun progress(comicId: Long) = db.progressDao().byComic(comicId)

    /** 「上次阅读」按钮的目标；漫画已被删就返回 null */
    suspend fun lastRead(): Comic? =
        db.progressDao().latest()?.let { db.comicDao().byId(it.comicId) }

    suspend fun saveProgress(comicId: Long, chapterId: Long, page: Int, startLoc: Int) {
        db.progressDao().save(
            Progress(comicId = comicId, chapterId = chapterId, page = page,
                startLoc = startLoc, date = System.currentTimeMillis()),
        )
    }

    suspend fun addBookmark(comicId: Long, chapterId: Long, page: Int, startLoc: Int, image: String?) {
        db.bookmarkDao().insert(
            Bookmark(comicId = comicId, chapterId = chapterId, page = page,
                startLoc = startLoc, image = image, date = System.currentTimeMillis()),
        )
    }

    /** 收藏切换：已收藏则取消，否则记录时间。 */
    suspend fun toggleFavorite(comicId: Long): Boolean {
        if (db.comicDao().byId(comicId) == null) return false
        val dao = db.favoriteDao()
        return if (dao.find(comicId) != null) {
            dao.remove(comicId); false
        } else {
            dao.add(Favorite(comicId = comicId, date = System.currentTimeMillis())); true
        }
    }

    fun observeFavorites() = db.favoriteDao().observeFavorites()
    fun observeBookmarkCount(comicId: Long) = db.bookmarkDao().countByComic(comicId)
    fun searchComics(query: String) = db.comicDao().search(query)

    suspend fun deleteBookmark(id: Long) = db.bookmarkDao().deleteById(id)

    /** 只删库里的记录，不动磁盘上的文件——离线阅读器的"删除漫画"就该是这个语义 */
    suspend fun deleteComic(comicId: Long) {
        db.chapterDao().clearComic(comicId)
        db.progressDao().clear(comicId)
        db.favoriteDao().remove(comicId)
        db.comicDao().deleteById(comicId)
    }

    suspend fun clearProgress(comicId: Long) = db.progressDao().clear(comicId)

    suspend fun isFavorite(comicId: Long) = db.favoriteDao().find(comicId) != null

    suspend fun renameComic(comicId: Long, name: String) {
        val c = db.comicDao().byId(comicId) ?: return
        db.comicDao().update(c.copy(name = name, sortName = NaturalSort.key(name)))
    }

    fun observeShelfComics(tabId: Long) = db.comicDao().observeByTab(tabId)
    fun observeComicTags(comicId: Long) = db.tagDao().observeByComic(comicId)
    fun observeTaggedComics(tagId: Long) = db.tagDao().observeComicsByTag(tagId)

    /** 同名标签复用，不重复建 */
    suspend fun addTagToComic(comicId: Long, name: String): Boolean {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return false
        val dao = db.tagDao()
        val tag = dao.byName(trimmed) ?: Tag(name = trimmed).let {
            it.copy(id = dao.insert(it))
        }
        dao.link(TagLink(tagId = tag.id, comicId = comicId))
        return true
    }

    /** 标签不再挂任何漫画时顺手删掉，免得筛选条里出现空标签 */
    suspend fun removeTagFromComic(tagId: Long, comicId: Long) {
        db.tagDao().unlink(tagId, comicId)
        if (db.tagDao().linkCount(tagId) == 0) db.tagDao().deleteById(tagId)
    }

    /** tabId == null 表示"移出分栏"，回到全部列表 */
    suspend fun setComicTab(comicId: Long, tabId: Long?) = db.comicDao().setTab(comicId, tabId)

    suspend fun createShelf(name: String): Long =
        db.shelfDao().insert(Shelf(name = name))

    /** 删分栏不删漫画：漫画记录还在，只是不再属于任何分栏 */
    suspend fun deleteShelf(shelfId: Long) {
        db.comicDao().clearTab(shelfId)
        db.shelfDao().deleteById(shelfId)
    }

    companion object {
        fun sortKey(name: String) = NaturalSort.key(name)
    }
}
