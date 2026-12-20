package com.openleaf.reader.ui

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.ViewModelProvider
import com.openleaf.reader.R
import com.openleaf.reader.ui.home.HomeEvent
import com.openleaf.reader.ui.home.HomeScreen
import com.openleaf.reader.ui.home.HomeViewModel

class MainActivity : ComponentActivity() {

    private val vm: HomeViewModel by lazy {
        ViewModelProvider(this, HomeViewModel.factory())[HomeViewModel::class.java]
    }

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
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    val state by vm.state.collectAsStateWithLifecycle()
                    HomeScreen(
                        state = state,
                        onEvent = { event ->
                            when (event) {
                                HomeEvent.PickLibrary -> pickTree.launch(null)
                                is HomeEvent.OpenComic -> openReader(event.comicId)
                                else -> vm.on(event)
                            }
                        },
                    )
                }
            }
        }
    }

    private fun openReader(comicId: Long) {
        startActivity(
            Intent(this, ReaderActivity::class.java).putExtra(ReaderActivity.EXTRA_COMIC_ID, comicId),
        )
    }
}
