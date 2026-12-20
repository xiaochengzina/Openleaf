package com.openleaf.reader.ui.reader

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.runtime.rememberCoroutineScope
import com.openleaf.reader.reader.AutoFlipLength
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.first
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.openleaf.reader.reader.PageRef
import com.openleaf.reader.reader.Pager
import com.openleaf.reader.reader.ReaderBackground
import com.openleaf.reader.reader.ReaderConfig
import com.openleaf.reader.reader.ScrollMode
import kotlinx.coroutines.launch

@Composable
fun ReaderScreen(
    controller: ReaderController,
    state: ReaderUiState,
    onBack: () -> Unit,
    onEdgeTap: () -> Unit = {},
) {
    when {
        state.loading -> Center { CircularProgressIndicator() }

        state.error != null -> Center {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(state.error ?: "")
                TextButton(onClick = onBack) { Text("返回") }
            }
        }

        state.isVertical -> VerticalReader(controller, state, onEdgeTap)
        else -> HorizontalReader(controller, state, onEdgeTap)
    }
}

@Composable
private fun Center(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center, content = { content() })
}

@Composable
private fun VerticalReader(controller: ReaderController, state: ReaderUiState, onEdgeTap: () -> Unit) {
    val listState = rememberLazyListState()
    var viewport by remember { mutableStateOf(IntSize.Zero) }
    val marginPx = with(LocalDensity.current) { state.config.sideMarginDp.dp.toPx().toInt() }
    val width = contentWidth(viewport.width, marginPx)

    // 恢复已保存位置：等列表真正布局完再跳，且只消费一次
    LaunchedEffect(state.chapter?.id, state.loading, state.pageCount) {
        if (state.loading || state.pageCount == 0) return@LaunchedEffect
        snapshotFlow { listState.layoutInfo.visibleItemsInfo.isNotEmpty() }
            .first { it }
        val target = controller.takeRestoreTarget() ?: return@LaunchedEffect
            listState.scrollToItem(target.first.coerceIn(0, state.pageCount - 1), target.second.coerceAtLeast(0))
    }

    LaunchedEffect(listState, state.pageCount) {
        snapshotFlow {
            val info = listState.layoutInfo.visibleItemsInfo.firstOrNull()
            (info?.index ?: 0) to (info?.let { -it.offset } ?: 0)
        }.collect { (index, offsetPx) -> controller.onPage(index, offsetPx) }
    }

    val target by controller.scrollTarget.collectAsStateWithLifecycle()
    LaunchedEffect(target) {
        val t = target ?: return@LaunchedEffect
        listState.animateScrollToItem(t.coerceIn(0, (state.pageCount - 1).coerceAtLeast(0)))
        controller.consumeScrollTarget()
    }

    val scope = rememberCoroutineScope()

    Box(
        Modifier
            .fillMaxSize()
            .background(bg(state.config))
            .onSizeChanged { viewport = it }
            .pointerInput(state.pageCount, state.config.clickFlip, viewport.width, viewport.height) {
                detectTapGestures { pos ->
                    if (viewport.width == 0 || viewport.height == 0) return@detectTapGestures
                    if (inCenterBand(pos.x, pos.y, viewport.width, viewport.height)) {
                        onEdgeTap(); return@detectTapGestures
                    }
                    val step = when (state.config.autoFlipLength) {
                        AutoFlipLength.ImageHeight -> viewport.height
                        AutoFlipLength.HalfScreen -> viewport.height / 2
                        AutoFlipLength.ScreenHeight -> viewport.height
                    }
                    val forward = Pager(
                        pageCount = state.pageCount,
                        rtl = false,
                        page = state.page,
                    ).pageForTap(
                        pos.x.toInt(), pos.y.toInt(), viewport.width, viewport.height,
                        state.config.clickFlip, state.config.clickFlipSwapVertical,
                    ) ?: return@detectTapGestures
                    val delta = if (forward > state.page) step else -step
                    scope.launch { listState.scrollBy(delta.toFloat()) }
                }
            },
    ) {
        LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
            items(count = state.pageCount) { page ->
                state.layout.getOrNull(page)?.let { ref ->
                    PageImage(
                        controller = controller,
                        ref = ref,
                        widthPx = width,
                        config = state.config,
                        horizontalPadding = state.config.sideMarginDp.dp,
                    )
                }
            }
        }
        PageNumber(state, Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
private fun HorizontalReader(controller: ReaderController, state: ReaderUiState, onEdgeTap: () -> Unit) {
    val pagerState = rememberPagerState(initialPage = state.page) { state.pageCount }
    val scope = rememberCoroutineScope()
    var viewport by remember { mutableStateOf(IntSize.Zero) }
    val marginPx = with(LocalDensity.current) { state.config.sideMarginDp.dp.toPx().toInt() }
    val width = contentWidth(viewport.width, marginPx)

    LaunchedEffect(pagerState, state.pageCount) {
        snapshotFlow { pagerState.currentPage }.collect { p -> controller.onPage(p, 0) }
    }

    val target by controller.scrollTarget.collectAsStateWithLifecycle()
    LaunchedEffect(target, state.pageCount) {
        val t = target ?: return@LaunchedEffect
        if (t in 0 until state.pageCount) pagerState.animateScrollToPage(t)
        controller.consumeScrollTarget()
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(bg(state.config))
            .onSizeChanged { viewport = it }
            .pointerInput(state.pageCount, state.config.clickFlip, viewport.width, viewport.height) {
                detectTapGestures { pos ->
                    if (viewport.width == 0 || viewport.height == 0) return@detectTapGestures
                    if (inCenterBand(pos.x, pos.y, viewport.width, viewport.height)) {
                        onEdgeTap(); return@detectTapGestures
                    }
                    val rtl = state.config.scrollMode == ScrollMode.HorizontalLeft
                    val target = Pager(state.pageCount, rtl, pagerState.currentPage).pageForTap(
                        x = pos.x.toInt(), y = pos.y.toInt(),
                        w = viewport.width, h = viewport.height,
                        mode = state.config.clickFlip,
                        swapVertical = state.config.clickFlipSwapVertical,
                    ) ?: return@detectTapGestures
                    when {
                        target in 0 until state.pageCount -> scope.launch { pagerState.animateScrollToPage(target) }
                        target < 0 && state.canPrevChapter -> controller.prevChapter()
                        target >= state.pageCount && state.canNextChapter -> controller.nextChapter()
                    }
                }
            },
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
            beyondViewportPageCount = prefetchPages(state.config),
            pageSpacing = state.config.sideMarginDp.dp,
        ) { page ->
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                state.layout.getOrNull(page)?.let { ref ->
                    PageImage(
                        controller = controller,
                        ref = ref,
                        widthPx = width,
                        config = state.config,
                        horizontalPadding = 0.dp,
                    )
                }
            }
        }
        PageNumber(state, Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
private fun PageImage(
    controller: ReaderController,
    ref: PageRef,
    widthPx: Int,
    config: ReaderConfig,
    horizontalPadding: Dp,
) {
    var bitmap by remember(ref, widthPx) { mutableStateOf<Bitmap?>(null) }
    // reqWidth == 0 表示原图解码（旧包"原图显示"）
    val reqWidth = if (config.showOriginalImage) 0 else widthPx

    LaunchedEffect(ref, reqWidth, config.trimWhiteEdges, config.trimBlur,
        config.trimIgnoreSides, config.trimProtect, config.splitWideImages) {
        if (reqWidth < 0) return@LaunchedEffect
        if (reqWidth == 0 && widthPx == 0) return@LaunchedEffect
        bitmap = controller.pageBitmap(ref, reqWidth, config)
    }

    val bmp = bitmap
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding),
        contentAlignment = Alignment.Center,
    ) {
        if (bmp == null) {
            Box(Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(strokeWidth = 2.dp)
            }
        } else {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = null,
                contentScale = if (config.showOriginalImage) ContentScale.None else ContentScale.FillWidth,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun PageNumber(state: ReaderUiState, modifier: Modifier) {
    if (!state.config.showPageNumber || state.pageCount == 0) return
    Text(
        text = "${(state.page + 1).coerceAtMost(state.pageCount)} / ${state.pageCount}",
        color = if (state.config.readerBackground == ReaderBackground.White) Color.DarkGray else Color.White.copy(alpha = 0.7f),
        modifier = modifier.padding(12.dp),
    )
}

/** 屏幕中间 40% 区域用于唤出/隐藏工具栏，避免和点击翻页冲突 */
private fun inCenterBand(x: Float, y: Float, w: Int, h: Int): Boolean =
    x > w * 0.3f && x < w * 0.7f && y > h * 0.3f && y < h * 0.7f

/** 内容宽度 = 视口宽度 - 两侧边距；边距非正时回退为整个视口 */
private fun contentWidth(viewportPx: Int, sideMarginPx: Int): Int {
    if (viewportPx <= 0) return 0
    val w = viewportPx - 2 * sideMarginPx.coerceAtLeast(0)
    return if (w <= 0) viewportPx else w
}

private fun bg(config: ReaderConfig): Color = when (config.readerBackground) {
    ReaderBackground.White -> Color.White
    ReaderBackground.Gray -> Color(0xFF202124)
    ReaderBackground.Custom -> Color(0xFF101010)
    else -> Color.Black
}

/** 预加载系数 -> 需要保留在视口两侧的页数 */
private fun prefetchPages(config: ReaderConfig): Int = when {
    maxOf(config.prefetchUpFactor, config.prefetchDownFactor) <= 0f -> 0
    maxOf(config.prefetchUpFactor, config.prefetchDownFactor) <= 1f -> 1
    maxOf(config.prefetchUpFactor, config.prefetchDownFactor) <= 2f -> 2
    else -> 3
}
