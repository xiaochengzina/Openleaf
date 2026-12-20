# 旧包解出的原始依据

这些文件**不是本项目的资源**，是从原作者上一款应用 `base.apk` 里解出来的参照物，
用来支撑 `docs/UI_PARITY.md` 里每一个数。删掉它们，那些数就变成无法复核的口述。

| 目录 | 内容 | 数量 |
|---|---|---|
| `old-layouts/` | 布局 XML（属性名、`@dimen/@color/@style` 引用都已还原） | 172 |
| `old-menus/` | 导航栏 / 搜索条 / 工具栏菜单定义 | 15 |
| `old-drawables/` | 矢量 drawable（其中 36 个被新包直接复用为 `app/src/main/res/drawable/ic_*.xml`） | 246 |
| `old-config-items.md` | 旧包功能面：38 个阅读配置项 + 8 个应用级配置 + 分组与双页/排序文案 | 83 条 |

## 为什么需要它

旧包是 release 构建，资源文件路径被混淆成 `res/27.xml` 这种，**名字只存在于
`resources.arsc` 里**。所以不能靠翻 APK 目录看布局，必须 arsc + AXML 一起解。

## 重新生成

```bash
MH_APK=/path/to/base.apk python tools/axmldump.py dumpall docs/reference/old-layouts
MH_APK=/path/to/base.apk python tools/axmldump.py dumpall docs/reference/old-menus menu
MH_APK=/path/to/base.apk python tools/axmldump.py dumpdraw docs/reference/old-drawables
```

需要 `tools/arscparse.py` 在同 PYTHONPATH 下（脚本里是 `from arscparse import Arsc`）。

## 值类型的两个坑（改工具前先看）

- `TYPE_REFERENCE = 0x01`、`TYPE_DIMENSION = 0x05`（不是 0x02 / 0x08）。
- dimension 用 AOSP 的 RADIX 公式解，不能按 float 位模式读：
  `value = (data & 0xFFFFFF00) * [0.00390625, 39.0625, 15258.78, 5960464477539.06][(data >> 4) & 3]`，
  单位取 `data & 0x07`（0=px 1=dp 2=sp）。
- 命名空间：`ns == -1` 的属性（`style`、`id`）保持裸名；`apk/res/android` → `android:`；
  其余（res-auto）→ `app:`。

## 从这些 XML 到能编译的 drawable

`old-drawables/` 里的文件**不能直接丢进工程**，要补两件事：

1. 根标签加 `xmlns:android="http://schemas.android.com/apk/res/android"`
   （AXML 里命名空间是索引，不在文本中）。
2. `strokeLineCap="1"` / `strokeLineJoin="1"` / `tintMode="0"` 这类 int 枚举换成名字
   （`round` / `miter` / `butt` / `src_in` …），否则 aapt2 报 incompatible value。

`app/src/main/res/drawable/` 里那 36 个已经处理过，可以照它们的做法。
