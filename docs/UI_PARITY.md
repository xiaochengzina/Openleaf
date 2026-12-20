# UI 复刻对照表

来源：`base.apk` 的 `resources.arsc` + 172 个 AXML 布局（`D:/App/work/layouts/`，用
`axmldump.py` 解出）+ 旧包在 Android 14 模拟器上的实拍截图。
凡是这里写了数值的，都是从包里读出来的，不是估的。

## 1. Token

| 名字 | 值 | 出处 |
|---|---|---|
| `padding_small` | 4dp | arsc dimen |
| `padding_medium` | 8dp | arsc dimen |
| `padding_large` | 16dp | arsc dimen |
| `padding_large_large` | 32dp | arsc dimen |
| `toolBarHeight` | 64dp | arsc dimen |
| `navigation_rail_width` | 80dp | arsc dimen |
| `searchbar_container_height` | 46dp | arsc dimen |
| `linear_cards_height_small` | 100dp | arsc dimen（横向卡片封面高） |
| 卡片封面宽高比 | 0.69 : 1 | `view_comic_card` `layout_constraintDimensionRatio` |
| `mh_color_1` | #D96CF4 | arsc color |
| `mh_color_2` | #FFB839 | arsc color |
| `mh_color_3` | #9DEAE4 | arsc color（SpeedDial 展开底色） |
| `mh_color_4` | #94E261 | arsc color |
| `mh_color_5` | #DD377B | arsc color |

圆角直接用 Material3 的 `ShapeAppearance.Material3.Corner.*`（旧包按名字引用），
即 medium=12dp、large=16dp；排版用 Material3 的 `TitleLarge/TitleSmall/BodyLarge/
BodySmall/LabelSmall/HeadlineMedium`，与 Compose `MaterialTheme.typography` 同名档位一致。

## 2. 首页 `activity_main` + `fragment_main`

```
ConstraintLayout
├─ NavigationRailView (宽 80dp, menu=main_bottom_navigation, labelVisibilityMode=selected)
├─ 顶部 app 图标 FrameLayout (宽=导轨宽, 高=64dp, 居中)
└─ CoordinatorLayout (marginStart=80dp)
   ├─ AppBarLayout (背景 null, fitsSystemWindows)
   │  └─ SearchBar (高 46dp, 水平 margin 16dp, hint=搜索,
   │        navigationIcon=ic_search, iconTint=?colorOnSurface, menu=main_search_bar,
   │        style=Widget.Material3Expressive.SearchBar)
   ├─ FragmentContainerView (marginStart=80dp)
   ├─ SpeedDialView (右下, 主图标 ▶, 展开底色 mh_color_3, 展开图标 ic_close)
   └─ SearchView (锚到 SearchBar)
```

`fragment_main` 的标题行：

```
[全部]  TitleLarge, 高 64dp, marginStart 16dp
[count] 背景 drawable/count_background, padding 4dp, marginStart 8dp, BodySmall→BodyMedium, 默认 gone
[⋮]     materialIconButtonStyle, icon=ic_more, tint=?colorControlNormal
```

## 3. 漫画卡片

**网格** `item_comic_tree_grids`：`MaterialCardView`（`Widget.Material3.CardView.Filled`，
`checkable=true`，`cardForegroundColor=@color/mh_m3_card_foreground_color`）
→ 封面 `MHImageView`（宽 match，圆角 `Corner.Medium`）
→ 名称 `TitleSmall`，`maxLines=1`，居中，`paddingHorizontal=4dp`，紧接封面下方。

**列表** `view_comic_card`：封面（高 100dp，比例 0.69:1）在左，
名称 `TitleSmall` 最多 2 行在右，底部再叠一行 `BodySmall` 的阅读时间。

## 4. 详情页 `fragment_comic_detail`

```
AppBar: MaterialToolbar(actionBarSize, navigationIcon=ic_back)
      + MaterialButton(Widget.Material3Expressive.Button.IconButton.Filled,
                       icon=ic_favorite, checkable, marginEnd 8dp)
NestedScrollView (内容 paddingHorizontal 16dp, 宽度上限 pad_ui_max_width)
├─ 封面(左) + 名称(TitleLarge, bold, maxLines 10, marginStart 16dp)
├─ 统计行 (marginTop 16dp)：竖分割线居中；左列「更新/值」，右列「阅读/值」
│    标签用 BodySmall，值用 LabelSmall
├─ 简介块 / 标签块
└─ 目录卡片：标题「目录」+「共N章」，章节行见 item_child
底部 FloatingToolbar（胶囊）：设置 / 目录 / ▶(实心圆, primary) / 编辑 / 删除
```

**章节行** `item_child`：`MaterialCardView`（filled，`cardBackgroundColor=
@color/child_card_view_color` 选择器，`checkable`，`checkedIcon=@null`）
→ 名称 `BodyLarge`，`paddingHorizontal=16dp`，最多 2 行。
分组时上面再叠一张标题卡（文字 `?colorPrimary`，同样 `paddingHorizontal=16dp`）。

## 5. 阅读页 `fragment_comic_read`

```
ConstraintLayout
├─ MHView (match_parent)                     页面本体
├─ MHReadPageView (底部居中, wrap)            页码
├─ MHClickFlipTipView (match, 默认 gone)      点击范围提示
├─ MHReadUtilView (底部, match 宽, wrap 高, marginHorizontal 16dp)
├─ AppBarLayout > MaterialToolbar (actionBarSize, navigationIconTint=?colorOnSurface)
├─ FloatingToolbarLayout (左边缘, 垂直居中, 默认 gone)
└─ Guideline vertical @ 0.85
```

**底部工具卡** `view_mh_read_util`：`MaterialCardView`
（`Widget.Material3.CardView.Outlined` + `Corner.Large`）里竖排放

1. `Slider`（`stepSize=1`，整宽）——页码进度条
2. 一行 5 个 `materialIconButtonStyle` 按钮，`iconTint=?attr/colorOnSurface`：
   `ic_first_page`(左, marginStart 16dp) · `ic_setting` · `ic_add_bookmark` ·
   `ic_comic_list` · `ic_last_page`(右, marginEnd 16dp)

**页码** `view_read_page`：`MHStrokedTextView`（带描边）居中，
`paddingHorizontal=32dp`，样式 `TextAppearance.Material3.TitleSmall.Emphasized`。

## 6. 点击翻页范围提示（和现在的实现差别最大）

`view_click_flip_tip_left_and_right`：**不是左右各 50%**，而是

| 区域 | 范围 | 颜色 | 文案 |
|---|---|---|---|
| 左 | 0 – 35% | `?colorTertiary` | 上一页 |
| 中 | 35 – 65% | 无（点它出工具栏） | — |
| 右 | 65 – 100% | `?colorPrimary` | 下一页 |

两块 alpha 都是 **0.95**，文案 `HeadlineMedium` 居中。

`view_click_flip_tip_diagonal`：横向仍是 35/65，纵向加 30/70 两条线，切成
上(30%, colorTertiary, 上一页) / 中左(colorPrimary, 下一页) / 中右(colorTertiary, 上一页)
/ 下(30%, colorPrimary, 下一页)。

> 命中判定也要跟着改成 35/65，否则提示和实际手感不一致。

## 7. 章节 / 书签面板 `bottom_sheet_child`

```
MaterialToolbar (navigationIcon=ic_close)
MaterialButtonToggleGroup (居中, singleSelection, selectionRequired)
   [章节列表] [文件章节(gone)] [书签]
RecyclerView
```

阅读配置面板顶部另有一组 toggle：`[竖屏配置] [横屏配置]`。

## 8. 复刻进度

| 屏 | 状态 | 实测 |
|---|---|---|
| 首页外壳 | 已改 | 导轨 80dp + 顶部图标 64dp + 搜索胶囊 46dp + 「全部 6」计数 + 更多菜单 + 播放键；六张卡片封面全部真图（含 CBZ/PDF/EPUB） |
| 漫画卡片 | 已改 | 封面 0.69:1 满宽、`Corner.Medium` 圆角、filled 卡片、名称单行居中——与实拍 274x398px 一致 |
| 详情页 | 已改 | 返回键 + 收藏圆钮、封面 114x174dp、更新/阅读两列带竖分割线、目录描边卡、章节行 60dp、底部胶囊 |
| 章节行高亮 | 已改 | 高亮的是 **▶ 的续读目标章**（未读时即第一章），和实拍一致，而不是"有记录的那章" |
| 阅读页外壳 | 已改 | 顶栏（返回 + 简介）+ 底部描边卡（整宽滑条 + 第一页/设置/添加书签/目录/最后一页）+ 描边页码 |
| 点击范围提示 | 已改 | 35% / 30% / 35%，左右用 colorTertiary / colorPrimary、alpha 0.95、HeadlineMedium 文案；命中区同步改成中段 35–65% 唤工具栏 |
| 目录面板 | 已改 | 关闭键 + 「目录 / 书签」单选切换 + 章节列表（带页数）；书签页显示 `还没有书签` |

实测（release 包，1920x1080 模拟器）：左滑 `2/8 -> 3/8`、点 80% 前进、点 20% 后退、点中段收放工具栏、
双击放大后页码不变、拖动钳位、单击复位；底部「最后一页」`-> 8 / 8`、「第一页」`-> 1 / 8`。

## 9. 刻意保留的偏差

| 项 | 旧包 | 新包 | 原因 |
|---|---|---|---|
| 详情胶囊第二枚 | 目录（滚到章节卡片） | 删除阅读记录 | 新包详情页本身就带章节卡片，滚过去没有意义；空着不如放一个真功能 |
| 阅读页左侧 FloatingToolbarLayout | 布局里有，代码填内容，默认 gone | 未实现 | 旧包该项的按钮集只能从 smali 推断，没有实拍依据，不做猜测式复刻 |
| 搜索条红点徽标 | 有（数字 1） | 未实现 | 语义未确认（疑似新版本提示），不照抄一个不知道含义的角标 |
| 空书架插画 | Lottie（`MHEmptyView`） | 纯文字 | 旧包的 .lottie 资源在 `res/*.lottie`，需要额外播放器 |
| 页码描边 | `MHStrokedTextView` 真描边 | 深色圆角底 + 白字 | Compose 没有现成的描边文本；视觉上都能压在黑白页面上 |
