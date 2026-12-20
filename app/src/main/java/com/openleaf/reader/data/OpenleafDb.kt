package com.openleaf.reader.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        Library::class, Comic::class, Chapter::class, Progress::class,
        Bookmark::class, Shelf::class, Favorite::class, Tag::class, TagLink::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class OpenleafDb : RoomDatabase() {
    abstract fun libraryDao(): LibraryDao
    abstract fun comicDao(): ComicDao
    abstract fun chapterDao(): ChapterDao
    abstract fun progressDao(): ProgressDao
    abstract fun bookmarkDao(): BookmarkDao
    abstract fun shelfDao(): ShelfDao
    abstract fun tagDao(): TagDao
    abstract fun favoriteDao(): FavoriteDao

    companion object {
        @Volatile private var instance: OpenleafDb? = null

        fun get(context: Context): OpenleafDb = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, OpenleafDb::class.java, "openleaf.db")
                .fallbackToDestructiveMigration()
                .build().also { instance = it }
        }
    }
}
