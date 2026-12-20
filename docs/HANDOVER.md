# 交接说明（HANDOVER）

面向接手这个项目的人。这里写的是**只存在于对话和某台机器上、代码里读不出来的东西**。
代码本身能说明的（模块划分、API）不重复；逐条实测记录在
[`PROGRESS.md`](PROGRESS.md)，UI 复刻依据在 [`UI_PARITY.md`](UI_PARITY.md)，
发布流程在 [`RELEASE.md`](RELEASE.md)。

---

## 1. 这个仓库为什么存在

作者（本项目发起人）原先有一款付费买断的安卓漫画阅读器 **MH-ARK**（包名
`com.mhdh.mh_ark`），**源码和签名密钥都丢了**，但应用还在收费：到期后阅读页黑屏并弹
「生活不易,请支持正版,谢谢!」。

第一阶段尝试**直接改包**去掉校验，结论是走不通，证据链如下（全部是运行时实测，不是推断）：

- 应用会**自己解析自身的 APK Signing Block** 取证书：`zc0.y` → `SignatureInfo(block, offset, size)`
  → `zc0.G/G/L` → 证书 DER 的 hex；同时把 `Signature.toCharsString()` 一起喂给 native 引擎。
- 从进程 spawn 起就把这两处全部 spoof 掉，校验结果仍然是 `-1`。
- 未改动的原包，即使把系统时间调回 2026-09-01（免费期限之内），依然显示「当前版本已到使用期限」
  → 该文案对应的是 **NTP 同步失败分支**，不是日期比较分支。所以"改时间/改日期接口"根本没用。
- 密钥不可恢复（全盘搜过，`.android` 下只有 adb 密钥）。

作者原话是「有这时间能重写一个软件了」，于是**放弃改包，重写一款全新的离线阅读器**：

| 约束（作者定的） | 落地 |
|---|---|
| 只要一样的 UI 和操作体验 | 见 `UI_PARITY.md`，旧包布局已解出到 `docs/reference/` |
| 纯离线 | manifest 里**没有** `INTERNET` 权限，只有 `VIBRATE` |
| 全免费不限制 | 无任何校验、无付费墙、无功能开关 |
| 名字不要旧的、算完全不同的新 app | `Openleaf`，包名 `com.openleaf.reader` |
| MIT + 英文 README | 已按此执行 |

> 接手者请尊重这几条边界。它们不是"暂时没做"，是**明确决定不做**：
> 联网仓库/WebDAV、授权校验、NTP 时间线路、友盟统计与崩溃上报，都不在范围内。

---

## 2. 构建环境（本机实测，别照抄网上的通用步骤）

- **JDK 17**：`D:/App/toolchain/jdk17`。**系统 PATH 上没有 java**，每条 gradle 命令都要带：
  ```bash
  JAVA_HOME="D:/App/toolchain/jdk17" PATH="$JAVA_HOME/bin:$PATH" ./gradlew :app:assembleRelease
  ```
- **SDK**：`D:/App/toolchain/sdk`，platform-tools + platforms;android-35 + build-tools;35.0.0。
- `local.properties` 里 `sdk.dir` **必须用正斜杠**：`sdk.dir=D:/App/toolchain/sdk`。
  写反斜杠时 `\t` 会被 Java properties 解析成制表符，报的错还很难看懂。
- 国内镜像在 `settings.gradle.kts` 里，靠 `OPENLEAF_CN_MIRRORS=true` 打开，
  **默认关闭**，这样仓库对外仍是标准 Gradle 工程。
- `minSdk 29`、`targetSdk 35`、JVM target 17。
- 验证用的设备：**雷电模拟器**（`emulator-5554`，Android 14，1920x1080 @280dpi，
  即 1dp = 1.75px，已开 root，debug 包可 `run-as`）。

### 推送方式（当时网络环境特殊）

`github.com:443` 整段不通、本地代理默认关闭，所以推送走一次性 SSH URL，**没有改 remote**：

```bash
git push git@github.com:xiaochengzina/Openleaf.git main
git ls-remote git@github.com:xiaochengzina/Openleaf.git main     # 必须回读证实
git update-ref refs/remotes/origin/main <sha>                     # 否则 status 会假报 ahead
```

如果你那边 443 是通的，正常 `git push origin main` 即可，上面这套不用学。

### 签名

- 密钥在仓库**外面**：`D:/Dev/openleaf-keystore/release.keystore`（alias `openleaf`，
  RSA 2048，30 年）。口令写在 gitignore 的 `local.properties` 里。
- 证书 SHA-256：`79e255fc5a7097b184651fcb0e38ea8f6b9375240ca9ee419801b4215e09724b`。
- **必须自己备份这个 keystore。** Android 按签名认应用：换密钥只能卸载重装，
  用户书架、进度、书签全部拿不回来。
- 没配签名变量时 release 也能构建，只是不签名——CI 上就该这样。

---

## 3. 「实测过」在这份文档里是什么意思

`PROGRESS.md` 表里每一行都对应一次设备上的操作和一组数字，不是"代码看起来对"。典型口径：

- 双击放大：基准帧横线 y = {658,754,850,946,1042} 间距 96，放大后 {516,708,900} 间距 192
  → 倍率正好 2.0；按 `800+(y-800)*2` 预测逐条对齐 → 锚点就是手指处。
- 亮暗样式：同一坐标背景 `(172,168,173) → (14,12,16)`，重启后仍是暗色 → 生效且持久化。
- 32 位解码：渐变页关掉开关后 10.4% 像素变化、平均差 9.29 → 确实落到 `RGB_565`。
- 缓存：`压缩包缓存：448 KB` → 清空 → `0 B` → 重开该 CBZ 自动重建回 `448 KB`。

**没实测过的东西一律写成"未验证"**，不要升级成"已完成"。目前明确未验证的有：
震动反馈的手感（模拟器没有马达）、旧包阅读页工具栏的实拍比对（旧包被锁，进不去）。

---

## 4. 工具（`tools/`，都去掉了硬编码路径）

| 脚本 | 干什么 | 关键用法 |
|---|---|---|
| `arscparse.py` | `resources.arsc` → id/type/name/value | 被其它脚本 import |
| `axmldump.py` | 解 AXML 布局/菜单/矢量为可读 XML | `MH_APK=D:/path/base.apk python tools/axmldump.py dumpall docs/reference/old-layouts` |
| `tokens.py` | 从 arsc 抽 dimen/color token | 需同目录有 `resources.arsc` |
| `measure_old.py` / `measure_detail.py` | 从旧包截图按像素量几何 | 输入是 PNG 路径 |
| `string_clash.py` | 找出被依赖库本地化值盖掉的字符串 | 输入是 `aapt2 dump resources` 的结果 |
| `config_wiring.py` | 逐个配置项查"是否真被阅读链路读到" | 在项目根跑 |
| `feature_audit.py` | 列旧包全部配置项清单 | 读 `docs/strings.xml` |
| `uiautomator_driver.py` | 设备 UI dump / 按文字点击 | 自动找 serial |
| `verify_*.py` | 各功能的设备端回归脚本 | 需要连着模拟器 |
| `make_image_fixtures.py` / `make_epub_fixture.py` | 造测试数据 | 见第 7 节 |

### 用这些脚本时必须知道的 shell 坑（这台机器是 Windows + Git Bash）

- **Git Bash 会改写 PATH 上的参数**：`adb push /d/...` 报 `cannot stat`，要传
  `D:/...` 形式的源路径；同时 `export MSYS_NO_PATHCONV=1`，否则 `/sdcard/...` 会被当成本地路径。
- **`adb shell input tap` 连点两次不算双击**：两次注入间隔约 250ms，超过 Compose 的双击窗口，
  会被判成两次单击。用 `input motionevent DOWN/UP` 连发并在中间 `sleep 0.1`；
  间隔 0（不加 sleep）反而会被并成一个手势。
- **uiautomator 节点里 `text=""` 会把同一标签的 `content-desc` 吃掉**：
  `(text|content-desc)="..."[^>]*?bounds=` 这种正则对图标一律失配。必须逐 `<node>` 标签解析属性。
- **`ModalBottomSheet` 有半展开态**：一次 BACK 可能只收一半，要轮询确认它真的关了。
- 设置面板里**点文字不会切开关**，必须点 Switch 本身（按 y 坐标配对最近的可点击节点）。
- Python 在 Windows 上 `open()` 默认 GBK，读带中文的源码要显式 `encoding='utf-8'`；
  heredoc 会把 `\n`、`\\` 折成真空行/单反斜杠，写脚本文件比塞 heredoc 安全。
- 拉 Room 数据库单独 `cat openleaf.db` 会缺 `-wal` 而报 malformed；
  直接在设备上跑 `run-as <pkg> sqlite3 databases/openleaf.db "..."` 最省事（debug 包才行）。

---

## 5. 旧包 UI 的依据放在哪（换机也不会丢）

`docs/reference/` 是我从 `base.apk` 解出来的原始依据，**不要删**：

- `old-layouts/` —— 172 个布局，属性名和 `@dimen/@color/@style` 引用都还原成了可读形式
- `old-menus/` —— 导航栏、搜索条、阅读工具栏的菜单定义
- `old-drawables/` —— 76 个旧包自己的矢量 drawable（新包的 `ic_home`、`ic_play` 等 36 个图标就是从这里直接复用的，
  不是重画的）
- `old-config-items.md` —— 旧包 38 个阅读配置项 + 8 个应用级配置的完整清单，
  第 8 节的功能缺口就是照着它逐项对出来的

工具本身的用法、环境变量和 shell 坑见 [`tools/README.md`](../tools/README.md)。

要重新生成：

```bash
MH_APK=/path/to/base.apk python tools/axmldump.py dumpall docs/reference/old-layouts
MH_APK=/path/to/base.apk python tools/axmldump.py dumpall docs/reference/old-menus menu
MH_APK=/path/to/base.apk python tools/axmldump.py dumpdraw docs/reference/old-drawables
```

### 解 AXML 时的两个协议坑（我第一次就踩了）

- **`TYPE_REFERENCE = 0x01`、`TYPE_DIMENSION = 0x05`**，不是 0x02/0x08。用错表会让所有引用变成
  `1:2131166241` 这种裸数字。
- **dimension 不是 float 位模式**，要用 AOSP 的 RADIX 公式：
  `value = (data & 0xFFFFFF00) * [0.00390625, 39.0625, 15258.78, 5960464477539.06][(data >> 4) & 3]`，
  单位取 `data & 0x07`。按 float 读会得到 `8.6e-42dip` 这种垃圾。
- 解出来的矢量 XML 还要补两件事才能编过：加 `xmlns:android` 声明；
  把 `strokeLineCap="1"` / `strokeLineJoin="1"` 这类 int 枚举换成 `round`/`miter` 等名字，
  否则 aapt2 直接报 incompatible。
- 旧包是 release 构建，**资源路径被混淆**成 `res/27.xml`；名字只在 `resources.arsc` 里。

---

## 6. 架构上几个"为什么这样"

- **`ReaderController` 只用全局阅读配置**，没有做 per-comic 覆盖。原因：per-comic 需要
  "以全局为基底再叠加"的合并语义，直接切到 per-comic 会让没配过的书退回默认值，反而丢全局设置。
  旧包是有这个功能的（`mh_view_config`），要补就得先把合并语义定清楚。
- **进度存的是"源页"而不是"显示页"**。开了长图分屏后显示页数会变，存显示页会漂移。
- **恢复位置是一次性的 `restoreTarget`**，不能用 `state.page` 驱动：列表首次布局会先上报
  `(0, 0)`，把待恢复的页码覆盖掉——实测会跳到错误深度。
- **位图缓存键必须包含每一个会改变像素的配置**（裁剪参数、分屏、32 位、目标宽度）。
  漏掉任何一个的后果都是"改了开关画面不变"，而且很难查。
- **裁剪和分屏的顺序固定为先裁再分**，否则会把白边切进每一段。
- **压缩包不能直接用 SAF 的 fd**：`ZipFile("/proc/self/fd/N")` 在 Android 10+ 返回 EACCES，
  所以先复制到 `cacheDir/archives/`，键是 uri 哈希 + 大小，重复打开不再复制。
- **PDF 用 `PdfRenderer` 且串行加锁**：它不是线程安全的，同一时刻只能开一页。
- **EPUB 只支持图片型**：按 `spine` 顺序取图片，纯文本 EPUB 会退化成"包内图片"。
  排版引擎不在范围内。
- **封面按类型分流**：扫描器对"一个压缩包即一部漫画"会把 `cover` 存成 `.cbz` 本身，
  直接丢给 Coil 会静默失败（logcat 是 `Failed to create image decoder`）。
  现在图片 uri 走 Coil，容器走 PageSource 解第一页。
- **提交历史里的错方向和来回微调是刻意保留的**，不要 squash/amend 已推送的提交。
  文字写错了才补正（且仅限未推送时）。

---

## 7. 测试数据怎么重建

设备侧（`tools/` 里两个脚本生成，然后 push）：

| 名字 | 内容 | 用来验什么 |
|---|---|---|
| `testcomic/ch01,ch02` | 8+8 张 1080x1526，带 40px 浅色边距、红蓝角块 | 裁剪、分屏、缩放锚点 |
| `landcomic` | 3 张 2400x1200 横图 | 长图分屏（开关后 3 页变 6 显示页） |
| `ziptest/comic.cbz` | 8 张 800x1200 JPG | 压缩包、封面分流 |
| `pdftest.pdf` | 3 页 900x1300 | PDF |
| `epubtest.epub` | spine 故意打乱文件名顺序（03→xhtml→01→02），三色页 | EPUB 按 spine 定序 |
| `gradcomic` | 三色线性渐变 | 32 位/16 位色深差异 |

导入方式：应用内「添加本地仓库」→ SAF 选目录 → 点「使用此文件夹」→「允许」。
**必须走 SAF**，因为不申请持久化权限的话重启后 URI 就失效了。

---

## 8. 已知缺口（接手后建议的顺序）

### 8.1 一个真 bug，先修

扫描器的 `ARCHIVE_EXTS` 包含 `cbr / mobi / azw3`，但 `PageSourceFactory` 没有对应分支
→ 这些文件会被导入书架，点开是「该章节没有图片」。**要么补解码，要么扫描时就不收。**
10 分钟的事，但不修就是假可用。

### 8.2 配置项存在但没接线（10 个）

`flingPower`、`crossAxisResistance`、`mouseWheelFlip`、`zoomAnchor`、`splitCount`、
`firstImageMode`、`trimAlgorithm`、`imageScaleMode`、`pdfQuality`，以及一个**死字段**
`ReaderConfig.skipDetailPage`（真正生效的是 `AppSettings.skipDetail`，这个重复项没人读）。

用 `python tools/config_wiring.py` 可以重跑这份判定——它的口径是：
只在 `ReaderConfig` 声明 / `SettingsStore` 存取 / 设置面板开关这三处出现的，算未接线。
这些字段都**没有**出现在设置面板里，所以不会骗用户，但功能上确实缺。

### 8.3 旧包有、新包没有的功能

1. 格式：CBR / MOBI / AZW3（旧包带 `libarchive-jni.so`、`liblibmobi.so`、`libpdfium.so`）
2. 双页显示（左右两页并排）+ 首张单/双页 —— 我只做了"分割"没做"并排"
3. 阅读配置管理：多套命名配置、应用到所有漫画、设为默认横屏配置
4. 漫画管理页：多选批量移书架 / 删除 / 随机阅读
5. 缓存管理页：按单本漫画、按仓库分别清理
6. 搜索历史（近期搜索）
7. 书架加密：密码 / 指纹 / 快速加密 / 隐藏书架内漫画
   （实体里留了 `hideType`、`hidePassword` 字段，逻辑和 UI 都没有）
8. 关于页 + 开源许可清单
9. 扫描进度界面
10. 主题颜色（`themeAccent` 只存不用）
11. 跳过空白页、EPUB 快速解析
12. 垂直连贯模式的缩放（`StripViewport.withZoom` 有单测，UI 没接——长图放大要同时改滚动语义）

### 8.4 已知行为偏差（不是 bug，是取舍）

- 垂直模式把"首个可见项"当当前页，带像素偏移恢复时会有 **±1 页**偏差。
  要消除得改成"占视口面积最多的项"或把页内偏移作为主指标。
- 预加载系数只影响 `beyondViewportPageCount` 的档位（0/1/2/3），没按"屏幕百分比"精确预取。
- 分屏段数按宽高比取 2..4，没做旧包可能的自定义份数。
- `EdgeAnalysis` 对整页降采样测量在协程里跑，书多时可能拖慢首屏；
  目前只缓存了裁剪后的位图，没缓存测量结果。
- UI 上刻意不复刻的几处（左侧浮动工具栏、搜索条红点徽标、Lottie 空态、真描边页码）
  理由写在 `UI_PARITY.md` 第 9 节。

---

## 9. 明确否决过的方向（别再提）

- **只替换 `.so` / 用 C++ NDK 重写引擎**：改包阶段定过，随逆向失败一起作废。
- **继续尝试破解旧包校验**：证书钉扎 + NTP 的结论已经用运行时证据钉死，密钥不可恢复。
- **联网仓库 / WebDAV / 同步时间线路 / 友盟统计 / 崩溃上报**：与"纯离线、全免费"冲突。
- **给设置面板加"能改不生效"的开关**：只列真正接线的项，这是刻意的产品纪律。
- **squash / amend 已推送的历史**：错方向也要留在历史里。

---

## 10. 当前状态快照

- 远端：`github.com/xiaochengzina/Openleaf` 分支 `main`
- 单元测试 **44 项全绿**（`:app:testDebugUnitTest`）
- release 包 **4.67 MB**，已签名，全新安装走完 SAF 导入 → 详情 → 三种模式翻页 → 缩放 → EPUB/PDF
- 成品包位置（本机）：`D:/Dev/openleaf-release/openleaf-0.1.0-c22d89a.apk`
  - SHA-256 `efbbbc5de25b60832da868d138256ff4f5254569f3538ea9da5a0f3b26a77d42`
- 工作区干净，无未推送提交

接手第一周建议：跑一遍 `:app:testDebugUnitTest` 和 `:app:assembleRelease` 确认环境通，
然后按 8.1 → 8.2 收尾，再决定 8.3 里哪几项要做。
