# Progress

状态以"在 Android 14 模拟器上实测过"为准，没测过的不写成完成。

## 已验证可用

| 能力 | 验证方式 |
|---|---|
| 构建链 | JDK 17 (Corretto) + Gradle 8.9 + SDK 35 + build-tools 35.0.0；`assembleDebug` 通过 |
| 单元测试 | `:app:testDebugUnitTest` 18 项全绿（视口/翻页/裁剪/分屏/边距） |
| 添加本地仓库 | SAF 选目录 → 提示"已导入 N 部漫画"，书架出现卡片 |
| 图片目录漫画 | `testcomic` 打开后 `1 / 8`，页面真实解码渲染 |
| CBZ 压缩包 | `ziptest/comic.cbz` 打开后 `1 / 8`（见下方坑） |
| 点击翻页 | 垂直模式右三下 1→2、左两下 2→1 |
| 工具栏 | 屏幕中心 40% 区域点击唤出/隐藏 |
| 章节切换 | 目录面板列出 `ch01 8页 / ch02 8页`，选 ch02 后计数 `2/2` |
| 去重导入 | 同一目录重复选择不再产生第二份仓库 |
| 设置面板 | 滑动模式/翻页高度/点击类型等分组渲染，点「水平右滑」即时生效 |
| 水平翻页 | 左滑 `1/8 -> 2/8`，右滑 `2/8 -> 1/8` |
| 配置持久化 | `am force-stop` 重开后再滑动仍是水平模式（DataStore 生效） |

## 踩到并已修的坑（别再犯）

- **`/proc/self/fd/N` 不能给 `ZipFile`**：Android 10+ 对 SAF fd 返回 `EACCES`。改为首次访问复制到缓存再随机访问。
- **`local.properties` 里的 `sdk.dir` 不能用反斜杠**：`\t` 会被 Java properties 解析成制表符。用正斜杠。
- **`Signature.toCharsString()` 在 Android 14 返回整张证书 DER 的 hex**，不是 MD5（本项目已不涉及，但记录以免再查）。
- **uiautomator 在 Compose FAB / documentsui 动画期间会返回空 text**：驱动要轮询，且点击优先精确匹配再退子串（否则"允许"会命中"要允许X访问…"标题）。

## 待办

### P1 收尾
- [x] 水平左滑 / 水平右滑模式实测
- [ ] 双击放大 / 长按放大 / 缩放锚点
- [ ] 音量键翻页实测
- [ ] 进度恢复实测（退出再进应回到上次的页与偏移）
- [ ] 书签列表与跳转
- [ ] 设置项写回后驱动渲染（目前仅全局配置生效，per-comic 覆盖未接）

### P2 书架体系
- [ ] 详情页（`skipDetail` 关闭时应先停在详情）
- [x] 设置界面（已覆盖影响渲染的主要项；其余项待接）
- [ ] 分栏 / 标签 / 收藏 / 搜索
- [ ] 缓存管理与 `ArchiveCache.enforceLimit` 接线
- [ ] 主题色与亮暗

### P3 格式与打磨
- [ ] PDF（`PdfRenderer`）
- [ ] EPUB
- [ ] 裁剪白边接入解码链路（算法已有单测，尚未在 `PageImage` 调用）
- [ ] 长图分屏接入（`splitRanges` 已有单测）
- [ ] 翻页动画与震动反馈

### P4 可选
- [ ] MOBI / CBR（需 NDK + libmobi / libarchive）

## 已知缺口（诚实记录）

- 垂直模式下 `autoFlipLength = 图片高度` 目前按视口高度滚动，未按单张图片高度。
- 白边裁剪、分屏、预加载系数：算法与单测齐备（`EdgeAnalysis` 已提供降采样测量入口），
  但尚未接进 `PageImage` 的解码路径，改这些开关目前不会改变画面。
- `ReaderConfig` 的 per-comic 覆盖未接（需要先实现"以全局为基底叠加"的合并语义）。
