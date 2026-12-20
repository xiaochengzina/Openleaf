r"""逐个配置项查"是否真的被阅读链路读到"。

命中位置若只有三处之一 —— ReaderConfig 声明、SettingsStore 存取、
ReaderSettingsPanel 开关 —— 就判定为未接线（能改不生效）。
"""
import io
import subprocess

FIELDS = {
    'scrollMode': '滑动模式',
    'flingPower': '惯性滑动动力',
    'crossAxisResistance': '垂直方向阻力',
    'flipAnimation': '翻页动画',
    'flipAnimationMs': '翻页动画时长',
    'volumeKeysFlip': '音量键翻页',
    'mouseWheelFlip': '鼠标滚轮翻页',
    'autoFlipLength': '垂直翻页高度',
    'clickFlip': '点击翻页',
    'clickFlipSwapVertical': '上下页互换',
    'showClickRegionsOnOpen': '显示点击范围',
    'doubleTapZoom': '双击放大',
    'longPressZoom': '长按放大',
    'zoomFactor': '放大倍数',
    'zoomAnchor': '放大锚点',
    'splitWideImages': '长图分屏',
    'splitCount': '分屏份数',
    'firstImageMode': '首张图片显示类型',
    'trimWhiteEdges': '裁剪白边',
    'trimAlgorithm': '裁剪算法类型',
    'trimBlur': '白边识别强度',
    'trimIgnoreSides': '忽略左右两侧',
    'trimProtect': '裁剪保护',
    'showOriginalImage': '原图显示',
    'decode32BitColor': '32位解码',
    'prefetchUpFactor': '上预加载',
    'prefetchDownFactor': '下预加载',
    'imageScaleMode': '图片缩放模式',
    'sideMarginDp': '两侧边距',
    'readerBackground': '阅读背景',
    'screenOrientation': '屏幕方向',
    'keepScreenOn': '屏幕常亮',
    'showPageNumber': '页数显示',
    'loadNestedImages': '文件内目录',
    'pdfQuality': 'PDF加载质量',
    'hapticFeedback': '震动反馈',
    'showToolbarOnOpen': '默认弹工具栏',
    'skipDetailPage': '跳过详情',
}

BENIGN = ('reader/ReaderConfig.kt', 'data/SettingsStore.kt', 'ui/settings/ReaderSettingsPanel.kt')

for field, label in FIELDS.items():
    out = subprocess.run(
        ['grep', '-rn', '--include=*.kt', field, 'app/src/main/java'],
        capture_output=True, text=True, encoding='utf-8', errors='replace',
    ).stdout
    files = set()
    for line in out.splitlines():
        path = line.split(':', 1)[0]
        rel = path.split('com/openleaf/reader/')[-1]
        files.add(rel)
    extra = files - set(BENIGN)
    mark = '已接' if extra else '未接'
    print('%-4s %-22s %s' % (mark, field, label))
