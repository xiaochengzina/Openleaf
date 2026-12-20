package com.openleaf.reader.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalView
import com.openleaf.reader.reader.ReaderConfig

/**
 * 阅读页。窗口行为（常亮、方向、沉浸）在这里落地，绘制交给 ReaderCanvas。
 */
class ReaderActivity : ComponentActivity() {

    private var config by mutableStateOf(ReaderConfig())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val comicId = intent.getLongExtra(EXTRA_COMIC_ID, 0L)
        val chapterId = intent.getLongExtra(EXTRA_CHAPTER_ID, 0L)
        if (comicId == 0L) { finish(); return }

        // TODO: 从 DataStore 读取该漫画/全局配置
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    val view = LocalView.current
                    view.keepScreenOn = config.keepScreenOn
                    // TODO: ReaderScreen(comicId, chapterId, config)
                }
            }
        }
    }

    companion object {
        const val EXTRA_COMIC_ID = "comic_id"
        const val EXTRA_CHAPTER_ID = "chapter_id"
    }
}
