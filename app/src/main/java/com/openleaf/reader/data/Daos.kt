package com.openleaf.reader.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface LibraryDao {
    @Insert suspend fun insert(library: Library): Long
    @Update suspend fun update(library: Library)
    @Delete suspend fun delete(library: Library)

    @Query("SELECT * FROM library ORDER BY id")
    fun observeAll(): Flow<List<Library>>

    @Query("SELECT * FROM library WHERE id = :id")
    suspend fun byId(id: Long): Library?

    @Query("SELECT * FROM library WHERE uri = :uri LIMIT 1")
    suspend fun findByUri(uri: String): Library?

    @Query("UPDATE library SET scanDate = :ts WHERE id = :id")
    suspend fun markScanned(id: Long, ts: Long)
}

@Dao
interface ComicDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insert(comic: Comic): Long
    @Update suspend fun update(comic: Comic)

    @Query("SELECT * FROM comic WHERE libraryId = :libraryId ORDER BY sortName")
    fun observeByLibrary(libraryId: Long): Flow<List<Comic>>

    @Query("SELECT * FROM comic ORDER BY updateDate DESC LIMIT :limit")
    fun observeRecent(limit: Int = 60): Flow<List<Comic>>

    @Query("SELECT * FROM comic WHERE id = :id")
    suspend fun byId(id: Long): Comic?

    @Query("SELECT * FROM comic WHERE libraryId = :libraryId AND uri = :uri LIMIT 1")
    suspend fun findByUri(libraryId: Long, uri: String): Comic?

    @Query(
        "SELECT * FROM comic WHERE name LIKE '%' || :query || '%' OR sortName LIKE '%' || :query || '%' " +
            "ORDER BY updateDate DESC LIMIT 200",
    )
    fun search(query: String): Flow<List<Comic>>

    @Query("DELETE FROM comic WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT * FROM comic WHERE tabId = :tabId ORDER BY updateDate DESC")
    fun observeByTab(tabId: Long): Flow<List<Comic>>

    @Query("UPDATE comic SET tabId = :tabId WHERE id = :id")
    suspend fun setTab(id: Long, tabId: Long?)

    @Query("UPDATE comic SET tabId = NULL WHERE tabId = :tabId")
    suspend fun clearTab(tabId: Long)

    @Query("DELETE FROM comic WHERE libraryId = :libraryId")
    suspend fun clearLibrary(libraryId: Long)
}

@Dao
interface ChapterDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insert(chapter: Chapter): Long
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertAll(chapters: List<Chapter>)

    @Query("SELECT * FROM chapter WHERE comicId = :comicId ORDER BY id")
    fun observeByComic(comicId: Long): Flow<List<Chapter>>

    @Query("SELECT * FROM chapter WHERE comicId = :comicId ORDER BY id")
    suspend fun listByComic(comicId: Long): List<Chapter>

    @Query("SELECT * FROM chapter WHERE id = :id")
    suspend fun byId(id: Long): Chapter?

    @Query("DELETE FROM chapter WHERE comicId = :comicId")
    suspend fun clearComic(comicId: Long)
}

@Dao
interface ProgressDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun save(progress: Progress)

    @Query("SELECT * FROM progress WHERE comicId = :comicId")
    suspend fun byComic(comicId: Long): Progress?

    @Query("SELECT * FROM progress ORDER BY date DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<Progress>>

    @Query("SELECT * FROM progress ORDER BY date DESC LIMIT 1")
    suspend fun latest(): Progress?

    @Query("DELETE FROM progress WHERE comicId = :comicId")
    suspend fun clear(comicId: Long)
}

@Dao
interface BookmarkDao {
    @Insert suspend fun insert(bookmark: Bookmark): Long
    @Delete suspend fun delete(bookmark: Bookmark)

    @Query("SELECT * FROM bookmark WHERE comicId = :comicId ORDER BY chapterId, page")
    fun observeByComic(comicId: Long): Flow<List<Bookmark>>

    @Query("DELETE FROM bookmark WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT COUNT(*) FROM bookmark WHERE comicId = :comicId")
    fun countByComic(comicId: Long): Flow<Int>
}

@Dao
interface ShelfDao {
    @Insert suspend fun insert(shelf: Shelf): Long
    @Update suspend fun update(shelf: Shelf)
    @Delete suspend fun delete(shelf: Shelf)

    @Query("SELECT * FROM shelf ORDER BY id")
    fun observeAll(): Flow<List<Shelf>>

    @Query("DELETE FROM shelf WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface FavoriteDao {
    @Insert(onConflict = androidx.room.OnConflictStrategy.REPLACE)
    suspend fun add(favorite: Favorite)

    @Query("DELETE FROM favorite WHERE comicId = :comicId")
    suspend fun remove(comicId: Long)

    @Query("SELECT comicId FROM favorite WHERE comicId = :comicId LIMIT 1")
    suspend fun find(comicId: Long): Long?

    @Query("SELECT comic.* FROM comic INNER JOIN favorite ON favorite.comicId = comic.id ORDER BY favorite.date DESC")
    fun observeFavorites(): kotlinx.coroutines.flow.Flow<List<Comic>>
}

@Dao
interface TagDao {
    @Insert suspend fun insert(tag: Tag): Long
    @Delete suspend fun delete(tag: Tag)

    @Query("DELETE FROM tag WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT * FROM tag ORDER BY name")
    fun observeAll(): Flow<List<Tag>>

    @Query("SELECT * FROM tag WHERE name = :name LIMIT 1")
    suspend fun byName(name: String): Tag?

    @Query("SELECT tag.* FROM tag INNER JOIN tag_link ON tag_link.tagId = tag.id WHERE tag_link.comicId = :comicId ORDER BY tag.name")
    fun observeByComic(comicId: Long): Flow<List<Tag>>

    @Query("SELECT COUNT(*) FROM tag_link WHERE tagId = :tagId")
    suspend fun linkCount(tagId: Long): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun link(link: TagLink)

    @Query("DELETE FROM tag_link WHERE tagId = :tagId AND comicId = :comicId")
    suspend fun unlink(tagId: Long, comicId: Long)

    @Transaction
    @Query("SELECT comic.* FROM comic INNER JOIN tag_link ON tag_link.comicId = comic.id WHERE tag_link.tagId = :tagId")
    fun observeComicsByTag(tagId: Long): Flow<List<Comic>>
}
