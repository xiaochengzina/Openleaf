package com.openleaf.reader.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 数据模型对齐旧包（mh_warehouse / mh_root / mh_child / mh_history / mh_bookmarks /
 * mh_tab / mh_view_config / mh_favorite / mh_tag / mh_tag_link），
 * 但去掉远程仓库与授权相关字段，只保留离线阅读需要的部分。
 */

@Entity(tableName = "library")
data class Library(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    /** SAF tree document uri */
    val uri: String,
    /** 0 = 图片目录仓库, 1 = 压缩包仓库 */
    val type: Int = 0,
    val isOpen: Boolean = true,
    val scanDate: Long = 0,
    val coverName: String? = null,
    val threadCount: Int = 4,
)

@Entity(
    tableName = "comic",
    foreignKeys = [ForeignKey(entity = Library::class, parentColumns = ["id"],
        childColumns = ["libraryId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("libraryId"), Index("tabId")],
)
data class Comic(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val libraryId: Long,
    /** 与旧包 state 对齐：0 未读 / 1 已扫描 / >=100 特殊态 */
    val state: Int = 0,
    val uri: String,
    val name: String,
    val sortName: String,
    val isOffprint: Boolean = false,
    val cover: String? = null,
    val updateDate: Long = 0,
    val tabId: Long? = null,
    val addedTabDate: Long? = null,
    val configId: Long? = null,
    val summary: String? = null,
)

@Entity(
    tableName = "chapter",
    foreignKeys = [ForeignKey(entity = Comic::class, parentColumns = ["id"],
        childColumns = ["comicId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("comicId")],
)
data class Chapter(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val comicId: Long,
    /** 0 = 目录, 1 = zip/cbz, 2 = pdf, 3 = epub */
    val type: Int,
    val path: String,
    val name: String,
    val imageCount: Int = 0,
    val appendInfo: String? = null,
)

@Entity(
    tableName = "progress",
    primaryKeys = ["comicId"],
    foreignKeys = [ForeignKey(entity = Comic::class, parentColumns = ["id"],
        childColumns = ["comicId"], onDelete = ForeignKey.CASCADE)],
)
data class Progress(
    val comicId: Long,
    val chapterId: Long = 0,
    val page: Int = 0,
    /** 长图模式下的纵向偏移 */
    val startLoc: Int = 0,
    val date: Long = 0,
)

@Entity(
    tableName = "bookmark",
    foreignKeys = [ForeignKey(entity = Chapter::class, parentColumns = ["id"],
        childColumns = ["chapterId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("comicId")],
)
data class Bookmark(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val comicId: Long,
    val chapterId: Long,
    val page: Int,
    val startLoc: Int = 0,
    val image: String? = null,
    val note: String? = null,
    val date: Long = 0,
)

@Entity(tableName = "shelf")
data class Shelf(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val sortType: Int = 0,
    val showType: Int = 0,
    val isShowCardBackground: Boolean = true,
    val isOnlyShowCover: Boolean = false,
    val comicNameSize: Int = 1,
    val isNameDoubleLine: Boolean = false,
    val hideType: Int = 0,
    val hidePassword: String? = null,
)

@Entity(tableName = "favorite")
data class Favorite(
    @PrimaryKey val comicId: Long,
    val date: Long = 0,
)

@Entity(tableName = "tag")
data class Tag(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
)

@Entity(
    tableName = "tag_link",
    foreignKeys = [ForeignKey(entity = Comic::class, parentColumns = ["id"],
        childColumns = ["comicId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("tagId"), Index("comicId")],
)
data class TagLink(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val tagId: Long,
    val comicId: Long,
    val sortId: Int = 0,
)
