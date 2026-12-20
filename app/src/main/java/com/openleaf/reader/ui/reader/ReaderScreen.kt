package com.openleaf.reader.ui.reader

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.openleaf.reader.reader.AutoFlipLength
import com.openleaf.reader.reader.ClickFlip
import com.openleaf.reader.reader.PageRef
import com.openleaf.reader.reader.Pager
import com.openleaf.reader.reader.ReaderBackground
import com.openleaf.reader.reader.ReaderConfig
import com.openleaf.reader.reader.ScrollMode
import com.openleaf.reader.reader.ZoomMath
import androidx.compose.animation.core.tween
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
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
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { content() }
}

@Composable
private fun VerticalReader(controller: ReaderController, state: ReaderUiState, onEdgeTap: () -> Unit) {
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    var showRegions by remember(state.chapter?.id) { mutableStateOf(state.config.showClickRegionsOnOpen) }
    val listState = rememberLazyListState()
    var viewport by remember { mutableStateOf(IntSize.Zero) }
    val marginPx = with(LocalDensity.current) { state.config.sideMarginDp.dp.toPx().toInt() }
    val width = contentWidth(viewport.width, marginPx)

    LaunchedEffect(showRegions, state.chapter?.id) {
        if (showRegions) {
            delay(1600)
            showRegions = false
        }
    }

    // 恢复已保存位置：等列表真正布局完再跳，且只消费一次
    LaunchedEffect(state.chapter?.id, state.loading, state.pageCount) {
        if (state.loading || state.pageCount == 0) return@LaunchedEffect
        snapshotFlow { listState.layoutInfo.visibleItemsInfo.isNotEmpty() }.first { it }
        val target = controller.takeRestoreTarget() ?: return@LaunchedEffect
        listState.scrollToItem(target.first.coerceIn(0, state.pageCount - 1), target.second.coerceAtLeast(0))
    }

    LaunchedEffect(listState, state.pageCount) {
        snapshotFlow {
            val info = listState.layoutInfo.visibleItemsInfo.firstOrNull()
            (info?.index ?: 0) to (info?.let { -it.offset } ?: 0)
        }.collect { (index, offsetPx) -> controller.onPage(index, offsetPx) }
    }

    val scrollTarget by controller.scrollTarget.collectAsStateWithLifecycle()
    LaunchedEffect(scrollTarget) {
        val t = scrollTarget ?: return@LaunchedEffect
        listState.animateScrollToItem(t.coerceIn(0, (state.pageCount - 1).coerceAtLeast(0)))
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
                    showRegions = false
                    if (inCenterBand(pos.x, pos.y, viewport.width, viewport.height)) {
                        onEdgeTap(); return@detectTapGestures
                    }
                    val step = when (state.config.autoFlipLength) {
                        AutoFlipLength.ImageHeight -> viewport.height
                        AutoFlipLength.HalfScreen -> viewport.height / 2
                        AutoFlipLength.ScreenHeight -> viewport.height
                    }
                    val target = Pager(state.pageCount, false, state.page).pageForTap(
                        pos.x.toInt(), pos.y.toInt(), viewport.width, viewport.height,
                        state.config.clickFlip, state.config.clickFlipSwapVertical,
                    ) ?: return@detectTapGestures
                    val delta = if (target > state.page) step else -step
                    if (state.config.hapticFeedback) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    scope.launch {
                        if (state.config.flipAnimation) {
                            listState.animateScrollBy(delta.toFloat(), tween(state.config.flipAnimationMs))
                        } else {
                            listState.scrollBy(delta.toFloat())
                        }
                    }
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
            if (showRegions) {
                ClickRegionOverlay(
                    mode = state.config.clickFlip,
                    rtl = state.config.scrollMode == ScrollMode.HorizontalLeft,
                    swap = state.config.clickFlipSwapVertical,
                )
            }
        PageNumber(state, Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
private fun HorizontalReader(controller: ReaderController, state: ReaderUiState, onEdgeTap: () -> Unit) {
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    var showRegions by remember(state.chapter?.id) { mutableStateOf(state.config.showClickRegionsOnOpen) }
    val pagerState = rememberPagerState(initialPage = state.page) { state.pageCount }
    var viewport by remember { mutableStateOf(IntSize.Zero) }
    var transform by remember { mutableStateOf(ZoomMath.Transform(1f, 0f, 0f)) }
    var zoomedPage by remember { mutableStateOf<Int?>(null) }
    /** 当前页内容在屏幕上的尺寸（未缩放），决定能平移多远 */
    var contentSize by remember { mutableStateOf(IntSize.Zero) }
    val marginPx = with(LocalDensity.current) { state.config.sideMarginDp.dp.toPx().toInt() }
    val width = contentWidth(viewport.width, marginPx)

    LaunchedEffect(pagerState, state.pageCount) {
        snapshotFlow { pagerState.currentPage }.collect { p ->
            // 放大/拖动都是这一页的状态，翻页后一律清零
            if (zoomedPage != null || transform != ZoomMath.Transform(1f, 0f, 0f)) {
                transform = ZoomMath.Transform(1f, 0f, 0f)
                zoomedPage = null
            }
            contentSize = IntSize.Zero
            controller.onPage(p, 0)
        }
    }

    LaunchedEffect(showRegions, state.chapter?.id) {
        if (showRegions) {
            delay(1600)
            showRegions = false
        }
    }

    val scrollTarget by controller.scrollTarget.collectAsStateWithLifecycle()
    LaunchedEffect(scrollTarget, state.pageCount) {
        val t = scrollTarget ?: return@LaunchedEffect
        if (t in 0 until state.pageCount) pagerState.animateScrollToPage(t)
        controller.consumeScrollTarget()
    }

    /** 内容尺寸要等解码完才知道，未知时保守地按视口算 */
    fun contentW() = if (contentSize.width > 0) contentSize.width.toFloat() else viewport.width.toFloat()
    fun contentH() = if (contentSize.height > 0) contentSize.height.toFloat() else viewport.height.toFloat()

    /** 双击/长按共用：已放大就回到 1x，否则以手指为锚点放大到设定倍率 */
    fun zoomAt(px: Float, py: Float) {
        if (viewport.width == 0 || viewport.height == 0) return
        val page = pagerState.currentPage
        val cur = if (zoomedPage == page) transform else ZoomMath.Transform(1f, 0f, 0f)
        val next = ZoomMath.toggleScale(cur.scale, state.config.zoomFactor)
        if (next <= 1.01f) {
            transform = ZoomMath.Transform(1f, 0f, 0f)
            zoomedPage = null
        } else {
            transform = ZoomMath.zoomAt(
                cur, next, px, py,
                viewport.width.toFloat(), viewport.height.toFloat(),
                contentW(), contentH(),
            )
            zoomedPage = page
        }
    }

    /** 点击/音量键翻页统一走这里，好让「翻页动画」和「震动反馈」两个开关真正生效 */
    fun flipTo(target: Int) {
        if (state.config.hapticFeedback) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
        scope.launch {
            if (state.config.flipAnimation) {
                pagerState.animateScrollToPage(target, animationSpec = tween(state.config.flipAnimationMs))
            } else {
                pagerState.scrollToPage(target)
            }
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(bg(state.config))
            .onSizeChanged { viewport = it }
            .pointerInput(
                state.pageCount, state.config.clickFlip, state.config.doubleTapZoom,
                state.config.zoomFactor, viewport.width, viewport.height,
            ) {
                detectTapGestures(
                    onTap = { pos ->
                        if (viewport.width == 0 || viewport.height == 0) return@detectTapGestures
                        showRegions = false
                        // 放大状态下第一下用来复位，避免和点击翻页抢手势
                        if (transform.scale > 1.01f) {
                            transform = ZoomMath.Transform(1f, 0f, 0f)
                            zoomedPage = null
                            return@detectTapGestures
                        }
                        if (inCenterBand(pos.x, pos.y, viewport.width, viewport.height)) {
                            onEdgeTap(); return@detectTapGestures
                        }
                        val rtl = state.config.scrollMode == ScrollMode.HorizontalLeft
                        val target = Pager(state.pageCount, rtl, pagerState.currentPage).pageForTap(
                            pos.x.toInt(), pos.y.toInt(), viewport.width, viewport.height,
                            state.config.clickFlip, state.config.clickFlipSwapVertical,
                        ) ?: return@detectTapGestures
                        when {
                            target in 0 until state.pageCount -> flipTo(target)
                            target < 0 && state.canPrevChapter -> controller.prevChapter()
                            target >= state.pageCount && state.canNextChapter -> controller.nextChapter()
                        }
                    },
                    onDoubleTap = { pos -> if (state.config.doubleTapZoom) zoomAt(pos.x, pos.y) },
                    onLongPress = { pos -> if (state.config.longPressZoom) zoomAt(pos.x, pos.y) },
                )
            }
            .pointerInput(viewport.width, viewport.height) {
                detectDragGestures { change, drag ->
                    // 1x 也允许拖：长页纵向超出视口时，拖不到页尾就读不完。
                    // 内容刚好铺满视口时钳位把位移压成 0，等于没有这个手势。
                    val moved = ZoomMath.pan(
                        transform, drag.x, drag.y,
                        viewport.width.toFloat(), viewport.height.toFloat(),
                        contentW(), contentH(),
                    )
                    if (moved != transform) change.consume()
                    transform = moved
                }
            },
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
            // 放大时让拖动走平移而不是翻页
            userScrollEnabled = zoomedPage == null,
            beyondViewportPageCount = prefetchPages(state.config),
            pageSpacing = state.config.sideMarginDp.dp,
        ) { page ->
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                state.layout.getOrNull(page)?.let { ref ->
                    // 位移/放大只作用于当前页；预取页保持原样
                    val active = if (page == pagerState.currentPage) transform
                    else ZoomMath.Transform(1f, 0f, 0f)
                    PageImage(
                        controller = controller,
                        ref = ref,
                        widthPx = width,
                        config = state.config,
                        horizontalPadding = 0.dp,
                        onContentSize = { if (page == pagerState.currentPage) contentSize = it },
                        modifier = Modifier.graphicsLayer {
                            scaleX = active.scale
                            scaleY = active.scale
                            translationX = active.x
                            translationY = active.y
                        },
                    )
                }
            }
        }
            if (showRegions) {
                ClickRegionOverlay(
                    mode = state.config.clickFlip,
                    rtl = state.config.scrollMode == ScrollMode.HorizontalLeft,
                    swap = state.config.clickFlipSwapVertical,
                )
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
    modifier: Modifier = Modifier,
    onContentSize: ((IntSize) -> Unit)? = null,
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
    val contentSize = bmp?.let { drawnSize(it, widthPx, config) }
    LaunchedEffect(contentSize) {
        if (contentSize != null) onContentSize?.invoke(contentSize)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding),
        contentAlignment = Alignment.Center,
    ) {
        if (bmp == null || contentSize == null) {
            Box(Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(strokeWidth = 2.dp)
            }
        } else {
            val (wp, hp) = with(LocalDensity.current) {
                contentSize.width.toDp() to contentSize.height.toDp()
            }
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.FillWidth,
                // 按内容真实尺寸布局：Image 默认的固有高度是"位图像素/density"，
                // 比按宽铺满的高度小得多，会把整页裁掉一截（放大后就是黑边）。
                // requiredSize 是为了不被翻页容器的视口高度夹回去。
                modifier = modifier.requiredSize(wp, hp),
            )
        }
    }
}

/** 位图铺到屏幕上占的尺寸：原图模式按像素，否则按可用宽度等比放大 */
private fun drawnSize(bmp: Bitmap, widthPx: Int, config: ReaderConfig): IntSize {
    if (config.showOriginalImage) return IntSize(bmp.width, bmp.height)
    val w = if (widthPx > 0) widthPx else bmp.width
    val h = (w.toFloat() * bmp.height / bmp.width).toInt().coerceAtLeast(1)
    return IntSize(w, h)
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

/**
 * 打开漫画时短暂显示点击翻页范围（旧包 config_item_203）。几何必须和
 * `Pager.pageForTap` 一致，否则提示就是骗人的。
 *
 * 用黑色半透明而不是白色：漫画页底色常常接近白，白叠白看不见。
 */
@Composable
private fun ClickRegionOverlay(mode: ClickFlip, rtl: Boolean, swap: Boolean) {
    if (mode == ClickFlip.Off) return
    val nextColor = Color(0x59000000)
    val prevColor = Color(0x1F000000)
    // 默认"下一页"落在右侧 / 右下 / 右上，与 Pager.pageForTap 同侧
    val forwardRight = when (mode) {
        ClickFlip.LeftRight -> if (rtl) false else true
        else -> true
    }
    val (right, left) = if (swap) prevColor to nextColor else nextColor to prevColor
    val (nextSide, prevSide) = if (forwardRight) right to left else left to right
    Box(Modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            when (mode) {
                ClickFlip.LeftRight -> {
                    drawRect(prevSide, size = Size(w / 2f, h))
                    drawRect(nextSide, topLeft = Offset(w / 2f, 0f), size = Size(w / 2f, h))
                }
                // 线从左下到右上：右下半是 nextSide
                ClickFlip.DiagonalBL_TR -> {
                    drawPath(Path().apply { moveTo(w, 0f); lineTo(w, h); lineTo(0f, h); close() }, nextSide)
                    drawPath(Path().apply { moveTo(0f, 0f); lineTo(w, 0f); lineTo(0f, h); close() }, prevSide)
                }
                // 线从左上到右下：右上半是 nextSide
                ClickFlip.DiagonalTL_BR -> {
                    drawPath(Path().apply { moveTo(0f, 0f); lineTo(w, 0f); lineTo(w, h); close() }, nextSide)
                    drawPath(Path().apply { moveTo(0f, 0f); lineTo(w, h); lineTo(0f, h); close() }, prevSide)
                }
                ClickFlip.Off -> Unit
            }
        }
        when (mode) {
            ClickFlip.LeftRight -> {
                RegionLabel("上一页", Modifier.align(Alignment.CenterStart))
                RegionLabel("下一页", Modifier.align(Alignment.CenterEnd))
            }
            else -> {
                RegionLabel("上一页", Modifier.align(if (forwardRight) Alignment.TopStart else Alignment.BottomEnd))
                RegionLabel("下一页", Modifier.align(if (forwardRight) Alignment.BottomEnd else Alignment.TopStart))
            }
        }
    }
}

@Composable
private fun RegionLabel(text: String, modifier: Modifier) {
    Text(
        text = text,
        color = Color.White,
        style = MaterialTheme.typography.labelLarge,
        modifier = modifier
            .padding(28.dp)
            .background(Color(0x99000000), RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 6.dp),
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

/** 预加载系数 -> 视口两侧需要保留的页数 */
private fun prefetchPages(config: ReaderConfig): Int {
    val f = maxOf(config.prefetchUpFactor, config.prefetchDownFactor)
    return when {
        f <= 0f -> 0
        f <= 1f -> 1
        f <= 2f -> 2
        else -> 3
    }
}
