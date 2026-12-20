package com.openleaf.reader.reader

/**
 * 阅读器行为配置。每一项都对应旧包里已验证存在的配置项（见 docs/screens.md 的
 * mh_config_item_*），用来保证"操作体验一致"。
 */
data class ReaderConfig(
    // ---- 滑动 / 翻页 ----
    /** 1 垂直连贯, 2 水平左滑, 3 水平右滑 */
    val scrollMode: ScrollMode = ScrollMode.VerticalContinuous,
    /** 松手后惯性动力，数值越大滑得越远 */
    val flingPower: Float = 1.0f,
    /** 水平滑动时垂直方向阻力：越大越要求手势趋于水平 */
    val crossAxisResistance: Float = 1.0f,
    /** 非滑动触发的翻页是否播放动画 */
    val flipAnimation: Boolean = true,
    val flipAnimationMs: Int = 200,
    val volumeKeysFlip: Boolean = false,
    val mouseWheelFlip: Boolean = false,
    /** 垂直滑动时翻页高度：1 图片高度 / 2 半屏 / 3 一屏 */
    val autoFlipLength: AutoFlipLength = AutoFlipLength.ScreenHeight,

    // ---- 点击区域 ----
    /** 1 点击翻页关闭, 2 左右, 3 对角(左下-右上), 4 对角(左上-右下) */
    val clickFlip: ClickFlip = ClickFlip.LeftRight,
    val clickFlipSwapVertical: Boolean = false,
    val showClickRegionsOnOpen: Boolean = true,

    // ---- 缩放 ----
    val doubleTapZoom: Boolean = true,
    val longPressZoom: Boolean = false,
    val zoomFactor: Float = 2.0f,
    /** 放大后锚点：1 点击坐标 2 坐标移向中心 3 屏幕中心 4 图片左上 5 图片右上 */
    val zoomAnchor: ZoomAnchor = ZoomAnchor.TapPoint,
    /** 双击时横向/纵向分别的缩放模式 */
    val doubleTapHScale: Int = 0,
    val doubleTapVScale: Int = 0,

    // ---- 长图分屏 ----
    /** 宽度大于高度的图片才会被分割 */
    val splitWideImages: Boolean = false,
    val splitCount: Int = 2,
    /** 首张图片显示类型 */
    val firstImageMode: Int = 0,

    // ---- 裁剪白边 ----
    val trimWhiteEdges: Boolean = false,
    /** 1 速度优先 / 2 精度优先 */
    val trimAlgorithm: TrimAlgorithm = TrimAlgorithm.Speed,
    /** 越大越容易把内容识别为白边 */
    val trimBlur: Float = 1.0f,
    /** 检测时忽略左右两侧（防止条漫裁后对不齐） */
    val trimIgnoreSides: Boolean = true,
    /** 单边裁剪不超过图片长度的 10% */
    val trimProtect: Boolean = true,

    // ---- 渲染 / 内存 ----
    /** 关闭后宽度大于屏幕的图片会缩到屏宽，省内存 */
    val showOriginalImage: Boolean = false,
    val decode32BitColor: Boolean = true,
    /** 预加载系数，以屏幕尺寸百分比表示：1 = 预加载一屏，0 = 不预加载 */
    val prefetchUpFactor: Float = 1.0f,
    val prefetchDownFactor: Float = 1.0f,
    val imageScaleMode: ImageScale = ImageScale.FitWidth,
    val sideMarginDp: Int = 0,
    val readerBackground: ReaderBackground = ReaderBackground.Black,
    /** 1 跟随系统 / 2 竖 / 3 横 */
    val screenOrientation: Int = 1,
    val keepScreenOn: Boolean = true,
    val showPageNumber: Boolean = true,

    // ---- 文件与目录 ----
    /** 存在文件内目录时，加载所有目录内图片 */
    val loadNestedImages: Boolean = false,
    /** PDF 渲染质量（决定渲染位图宽高倍率） */
    val pdfQuality: Float = 2.0f,

    // ---- 交互反馈 ----
    val hapticFeedback: Boolean = true,
    /** 打开漫画时默认弹出工具栏 */
    val showToolbarOnOpen: Boolean = false,
    /** 点击漫画直接进入阅读，跳过详情页 */
    val skipDetailPage: Boolean = false,
)

enum class ScrollMode { VerticalContinuous, HorizontalLeft, HorizontalRight }
enum class AutoFlipLength { ImageHeight, HalfScreen, ScreenHeight }
enum class ClickFlip { Off, LeftRight, DiagonalBL_TR, DiagonalTL_BR }
enum class ZoomAnchor { TapPoint, TapPointToCenter, ScreenCenter, ImageTopLeft, ImageTopRight }
enum class TrimAlgorithm { Speed, Accuracy }
enum class ImageScale { FitWidth, Center }
enum class ReaderBackground { Black, White, Gray, Custom }
