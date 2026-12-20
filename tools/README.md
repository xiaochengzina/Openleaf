# tools/

产出本项目文档和验证结论的脚本。**都不参与构建**，删了不影响 app 编译。

## 环境变量

| 变量 | 默认 | 用在 |
|---|---|---|
| `MH_APK` | `D:/App/base.apk` | 旧包路径，`axmldump.py` / `tokens.py` 需要 |
| `ADB` | `adb`（需在 PATH 上） | 所有 `verify_*.py`、`uiautomator_driver.py` |
| `SERIAL` | `emulator-5554` | 设备号 |
| `SHOT_DIR` | `shots` | 验证脚本存截图的目录，自己建一下 |

## 分类

**解旧包资源**（产出 `docs/reference/`）
- `arscparse.py` —— `resources.arsc` → id / type / name / value
- `axmldump.py` —— AXML → 可读 XML；`list` / `dump <名>` / `dumpall <目录> [类型]` / `dumpdraw <目录>`
- `tokens.py` —— 抽 dimen / color token
- `feature_audit.py` —— 列旧包全部配置项
- `string_clash.py` —— 找被依赖库本地化值盖掉的字符串（`tab` 那次就是这么抓到的）

**量旧包截图**
- `measure_old.py` —— 首页：卡片、搜索条、导轨
- `measure_detail.py` —— 详情页：封面、章节行、底部胶囊

**查新包接线**
- `config_wiring.py` —— 每个配置项是否真被阅读链路读到（只在声明/存储/面板出现的算未接）

**设备端回归**（需要连着模拟器，且当前 APK 是 debug 才能 `run-as`）
- `uiautomator_driver.py` —— dump / 按文字或 content-desc 点击
- `verify_reader.py` —— 三种模式翻页、缩放、复位
- `verify_zoom2.py` / `verify_anchor.py` / `verify_longpress.py` —— 放大倍率与锚点（仿射预测比对）
- `verify_home.py` / `verify_detail.py` / `verify_tags.py` / `verify_settings.py` / `verify_epub.py`
- `verify_release.py` —— release 包全新安装后的 SAF 导入冒烟

**造测试数据**
- `make_image_fixtures.py` —— 带 40px 浅色边距、红蓝角块的页面，用于裁剪/分屏/锚点
- `make_epub_fixture.py` —— spine 故意打乱文件名顺序的图片型 EPUB

## 跑设备脚本前

Windows + Git Bash 下必须：

```bash
export MSYS_NO_PATHCONV=1        # 否则 /sdcard/... 会被改写成本地路径
adb push "D:/path/x.png" "/sdcard/path/"    # 源用 Windows 路径，目标用设备路径
```

`adb shell input tap` 连点两次**不构成双击**（间隔 ~250ms 超出 Compose 双击窗口）。
要发 `input motionevent DOWN/UP` 并在两次之间 `sleep 0.1`。
