package com.openleaf.reader.ui

import android.content.pm.ActivityInfo
import android.content.Intent
import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import com.openleaf.reader.data.AppSettings
import com.openleaf.reader.ui.theme.OpenleafTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.openleaf.reader.OpenleafApp
import com.openleaf.reader.data.Repository
import com.openleaf.reader.ui.reader.ReaderController
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import com.openleaf.reader.ui.reader.ReaderScaffold
import com.openleaf.reader.ui.settings.ReaderSettingsPanel
import com.openleaf.reader.ui.reader.ReaderScreen
import kotlinx.coroutines.launch

class ReaderActivity : ComponentActivity() {

    private val repo: Repository by lazy { Repository(application, OpenleafApp.of().db) }

    private val controller: ReaderController by lazy {
        ViewModelProvider(
            this,
            viewModelFactory {
                initializer { ReaderController(repo) }
            },
        )[ReaderController::class.java]
    }

    private var lastKeepScreenOn: Boolean? = null
    private var lastOrientation: Int? = null

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val comicId = intent.getLongExtra(EXTRA_COMIC_ID, 0L)
        val chapterId = intent.getLongExtra(EXTRA_CHAPTER_ID, -1L).takeIf { it >= 0 }
        // 没传就是"接着上次读"，用 -1 区分"传了 0 页"和"没传"
        val page = intent.getIntExtra(EXTRA_PAGE, -1).takeIf { it >= 0 }
        val offset = intent.getIntExtra(EXTRA_OFFSET, -1).takeIf { it >= 0 }
        if (comicId == 0L) { finish(); return }
        controller.open(comicId, chapterId, page, offset)

        var appSettings by mutableStateOf(AppSettings())
        lifecycleScope.launch { repo.appSettings().collect { appSettings = it } }

        setContent {
            OpenleafTheme(darkMode = appSettings.darkMode) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    val state by controller.state.collectAsStateWithLifecycle()
                    applyWindowFlags(state.config.keepScreenOn, state.config.screenOrientation)
                    var toolbar by remember { mutableStateOf(state.config.showToolbarOnOpen) }
                    var showSettings by remember { mutableStateOf(false) }
                    ReaderScaffold(
                        state = state,
                        toolbarVisible = toolbar,
                        onToggleToolbar = { toolbar = !toolbar },
                        onBack = { finish() },
                        onOpenSettings = { showSettings = true },
                        onBookmark = {
                            val s = controller.state.value
                            lifecycleScope.launch {
                                controller.bookmarkNow(s.comic?.id ?: return@launch,
                                    s.chapter?.id ?: 0L, s.page, s.offset)
                            }
                        },
                        onSelectChapter = { controller.selectChapter(it) },
                        onFirstPage = { controller.requestPage(0) },
                        onLastPage = { controller.requestPage(controller.state.value.pageCount - 1) },
                        onSeekPage = { controller.requestPage(it) },
                        onDetail = {
                            val id = controller.state.value.comic?.id ?: return@ReaderScaffold
                            openDetail(id)
                            finish()
                        },
                    ) {
                        ReaderScreen(
                            controller = controller,
                            state = state,
                            onBack = { finish() },
                            onEdgeTap = { toolbar = !toolbar },
                        )
                    }
                    if (showSettings) {
                        ModalBottomSheet(onDismissRequest = { showSettings = false }) {
                            ReaderSettingsPanel(
                                config = state.config,
                                onChange = { controller.updateConfig(it) },
                            )
                        }
                    }
                }
            }
        }
    }

    /** 只在值变化时改窗口属性，避免每帧重复请求系统窗口 */
    private fun applyWindowFlags(keepScreenOn: Boolean, orientation: Int) {
        if (lastKeepScreenOn != keepScreenOn) {
            if (keepScreenOn) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            lastKeepScreenOn = keepScreenOn
        }
        if (lastOrientation != orientation) {
            requestedOrientation = when (orientation) {
                2 -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                3 -> ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
                else -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
            lastOrientation = orientation
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (controller.state.value.config.volumeKeysFlip && event.action == KeyEvent.ACTION_DOWN) {
            when (event.keyCode) {
                KeyEvent.KEYCODE_VOLUME_DOWN -> { controller.nextPageOrChapter(); return true }
                KeyEvent.KEYCODE_VOLUME_UP -> { controller.prevPageOrChapter(); return true }
            }
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onPause() {
        super.onPause()
        lifecycleScope.launch { controller.flushNow() }
    }

    /** 阅读页的「详情」键：回到书架并直接展开该漫画的详情页 */
    private fun openDetail(comicId: Long) {
        startActivity(
            Intent(this, MainActivity::class.java)
                .putExtra(MainActivity.EXTRA_DETAIL_COMIC, comicId)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP),
        )
    }

    companion object {
        const val EXTRA_COMIC_ID = "comic_id"
        const val EXTRA_CHAPTER_ID = "chapter_id"
        const val EXTRA_PAGE = "page"
        const val EXTRA_OFFSET = "offset"
    }
}
