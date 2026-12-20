package com.openleaf.reader.ui

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.openleaf.reader.OpenleafApp
import com.openleaf.reader.data.Comic
import com.openleaf.reader.reader.PageSourceFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.withContext
import android.util.LruCache

/**
 * 漫画封面。
 *
 * 目录漫画的 cover 是首张图的 uri，Coil 直接能读；压缩包 / PDF / EPUB 的封面在容器
 * 里，Coil 读不了，所以走和阅读页同一套 PageSource 解第一页。
 */
object CoverLoader {

    private val memory = LruCache<Long, Bitmap>(80)
    private val inFlight = HashMap<Long, Boolean>()

    /** 同时最多解 3 张，避免一进书架就把 IO 打满 */
    private val gate = Semaphore(3)

    suspend fun load(comicId: Long): Bitmap? {
        memory.get(comicId)?.let { if (!it.isRecycled) return it }
        if (inFlight.put(comicId, true) != null) return null
        try {
            gate.acquire()
            return withContext(Dispatchers.IO) { decode(comicId) }
                .also { if (it != null) memory.put(comicId, it) }
        } finally {
            gate.release()
            inFlight.remove(comicId)
        }
    }

    private suspend fun decode(comicId: Long): Bitmap? {
        val ctx = OpenleafApp.of()
        val db = OpenleafApp.of().db
        val comic = db.comicDao().byId(comicId) ?: return null
        // 扫描时目录漫画的 cover 就是首张图；但"一个压缩包即一部漫画"时
        // cover 会指向 .cbz 本身，Coil 解不了，得走下面的 PageSource 路径
        val cover = directCoverUri(comic)
        if (cover != null) {
            // 目录漫画：直接按 uri 解一张缩略图
            return runCatching {
                ctx.contentResolver.openInputStream(Uri.parse(cover))?.use { input ->
                    val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    android.graphics.BitmapFactory.decodeStream(input, null, bounds)
                    val sample = maxOf(1, maxOf(bounds.outWidth, bounds.outHeight) / 640)
                    android.graphics.BitmapFactory.decodeStream(
                        ctx.contentResolver.openInputStream(Uri.parse(cover)),
                        null,
                        android.graphics.BitmapFactory.Options().apply { inSampleSize = sample },
                    )
                }
            }.getOrNull()
        }
        val chapter = db.chapterDao().listByComic(comicId).firstOrNull() ?: return null
        val source = PageSourceFactory.create(ctx, chapter.type, chapter.path) ?: return null
        return try {
            runCatching { source.decode(0, 360, null) }.getOrNull()
        } finally {
            runCatching { source.close() }
        }
    }

    /** 只有真指向图片文件的 cover 才能交给 Coil；指向压缩包时要走 PageSource */
    fun directCoverUri(comic: Comic): String? {
        val cover = comic.cover ?: return null
        return cover.takeIf { it.substringAfterLast('.', "").lowercase() in IMAGE_EXT }
    }

    private val IMAGE_EXT = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "jfif")

    fun clear() = memory.evictAll()
}

@Composable
fun ComicCoverImage(comic: Comic, modifier: Modifier = Modifier) {
    var bitmap by remember(comic.id) { mutableStateOf<Bitmap?>(null) }
    val direct = CoverLoader.directCoverUri(comic)
    LaunchedEffect(comic.id, comic.cover) {
        if (direct == null) bitmap = CoverLoader.load(comic.id)
    }
    Box(modifier, contentAlignment = Alignment.Center) {
        when {
            direct != null -> AsyncImage(
                model = Uri.parse(direct),
                contentDescription = comic.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )

            bitmap != null -> Image(
                bitmap = bitmap!!.asImageBitmap(),
                contentDescription = comic.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )

            else -> Text(comic.name.take(1), style = MaterialTheme.typography.headlineMedium)
        }
    }
}
