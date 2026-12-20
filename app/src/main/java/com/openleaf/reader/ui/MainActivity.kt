package com.openleaf.reader.ui

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.ViewModelProvider
import com.openleaf.reader.OpenleafApp
import com.openleaf.reader.R
import com.openleaf.reader.data.Repository
import com.openleaf.reader.ui.detail.DetailController
import com.openleaf.reader.ui.detail.DetailScreen
import com.openleaf.reader.ui.home.HomeEvent
import com.openleaf.reader.ui.home.HomeScreen
import com.openleaf.reader.ui.home.HomeViewModel
import com.openleaf.reader.ui.theme.OpenleafTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val vm: HomeViewModel by lazy {
        ViewModelProvider(this, HomeViewModel.factory())[HomeViewModel::class.java]
    }

    private val detailVm: DetailController by lazy {
        ViewModelProvider(this, DetailController.factory())[DetailController::class.java]
    }

    /** 详情页是应用内切换而不是新 Activity：返回键和转场都由首页这层管 */
    private var detailComicId by mutableStateOf<Long?>(null)
    private var skipDetail by mutableStateOf(false)

    private val pickTree = registerForActivityResult(
        ActivityResultContracts.OpenDocumentTree(),
    ) { uri: Uri? ->
        if (uri == null) return@registerForActivityResult
        // 不申请持久化权限的话，重启后 URI 就失效了
        runCatching {
            contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        }
        vm.on(HomeEvent.Picked(uri))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        lifecycleScope.launch {
            Repository(this@MainActivity, OpenleafApp.of().db).appSettings()
                .collect { skipDetail = it.skipDetail }
        }
        // 「上次阅读 / 随机」由 ViewModel 选好书，这里只负责拉起
        lifecycleScope.launch {
            vm.pendingOpen.collect { id ->
                if (id != null) {
                    vm.consumePendingOpen()
                    openComic(id)
                }
            }
        }
        intent.getLongExtra(EXTRA_DETAIL_COMIC, -1L).takeIf { it >= 0 }?.let {
            detailComicId = it
            detailVm.open(it)
        }

        setContent {
            val home by vm.state.collectAsStateWithLifecycle()
            OpenleafTheme(darkMode = home.appSettings.darkMode) {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    val open = detailComicId
                    if (open != null) {
                        // 不加这条，系统返回键会直接 finish 整个 Activity 而不是回书架
                        BackHandler { detailComicId = null }
                        DetailScreen(
                            controller = detailVm,
                            onBack = { detailComicId = null },
                            onRead = { chapterId, page, offset -> openReader(open, chapterId, page, offset) },
                            onOpenTag = {
                                detailComicId = null
                                vm.on(HomeEvent.SelectTag(it))
                            },
                        )
                    } else {
                        BackHandler { finish() }
                        HomeScreen(
                            state = home,
                            onOpenComic = { openComic(it) },
                            onEvent = { event ->
                                when (event) {
                                    HomeEvent.PickLibrary -> pickTree.launch(null)
                                    is HomeEvent.OpenComic -> openComic(event.comicId)
                                    else -> vm.on(event)
                                }
                            },
                        )
                    }
                }
            }
        }
    }

    private fun openComic(comicId: Long) {
        if (skipDetail) { openReader(comicId, -1L, 0, 0); return }
        detailComicId = comicId
        detailVm.open(comicId)
    }

    override fun onResume() {
        super.onResume()
        if (detailComicId != null) detailVm.reloadProgress()
    }

    companion object {
        const val EXTRA_DETAIL_COMIC = "detail_comic"
    }

    private fun openReader(comicId: Long, chapterId: Long, page: Int, offset: Int) {
        startActivity(
            Intent(this, ReaderActivity::class.java)
                .putExtra(ReaderActivity.EXTRA_COMIC_ID, comicId)
                .putExtra(ReaderActivity.EXTRA_CHAPTER_ID, chapterId)
                .putExtra(ReaderActivity.EXTRA_PAGE, page)
                .putExtra(ReaderActivity.EXTRA_OFFSET, offset),
        )
    }
}
