# 旧包功能面（从 `docs/strings.xml` 提取，共 83 条）

这份清单是逐项核对新包是否接线的依据，重跑 `python tools/feature_audit.py` 可再生。

## 阅读配置项（38）

| key | 文案 |
|---|---|
| `mh_config_item_1` | 滑动模式 |
| `mh_config_item_2` | 双击放大 |
| `mh_config_item_3` | 惯性滑动动力 |
| `mh_config_item_4` | 触发翻页时垂直方向阻力 |
| `mh_config_item_5` | 长按放大 |
| `mh_config_item_6` | 图片放大倍数 |
| `mh_config_item_7` | 滑动速度放大倍数 |
| `mh_config_item_8` | 放大后焦点位置 |
| `mh_config_item_9` | 放大倍数 |
| `mh_config_item_50` | 页数显示 |
| `mh_config_item_51` | 阅读时屏幕常亮 |
| `mh_config_item_53` | 原图显示 |
| `mh_config_item_54` | 启用32位颜色解码 |
| `mh_config_item_55` | 阅读时屏幕方向 |
| `mh_config_item_56` | 阅读时图片两侧边距 |
| `mh_config_item_57` | 阅读时背景 |
| `mh_config_item_58` | 图片缩放模式 |
| `mh_config_item_59` | 首张图片显示类型 |
| `mh_config_item_60` | 图片显示类型 |
| `mh_config_item_62` | 跳过空白页 |
| `mh_config_item_100` | 上张图片预加载系数 |
| `mh_config_item_101` | 下张图片预加载系数 |
| `mh_config_item_150` | 裁剪白边 |
| `mh_config_item_151` | 算法类型 |
| `mh_config_item_152` | 白边识别强度 |
| `mh_config_item_153` | 检测白边时忽略左右两侧 |
| `mh_config_item_154` | 裁剪保护 |
| `mh_config_item_200` | 音量键翻页 |
| `mh_config_item_201` | 垂直滑动时翻页高度 |
| `mh_config_item_202` | 点击翻页 |
| `mh_config_item_203` | 开始阅读时显示点击翻页范围 |
| `mh_config_item_204` | 鼠标滚轮翻页 |
| `mh_config_item_205` | 点击翻页区域上下页互换 |
| `mh_config_item_206` | 翻页动画 |
| `mh_config_item_207` | 翻页动画时长 |
| `mh_config_item_250` | PDF加载质量 |
| `mh_config_item_251` | EPUB快速解析 |
| `mh_config_item_300` | 文件内目录加载所有图片 |

## 应用级配置（8）

| key | 文案 |
|---|---|
| `app_config_item_1` | 亮暗样式 |
| `app_config_item_2` | 触摸震动反馈 |
| `app_config_item_4` | 同步时间线路 |
| `app_config_item_5` | 软件缓存 |
| `app_config_item_6` | 跳过漫画详情界面 |
| `app_config_item_7` | 最大缓存(G) |
| `app_config_item_8` | 主题颜色 |
| `app_config_item_9` | 打开漫画时默认弹出工具栏UI |

## 配置分组（9）

| key | 文案 |
|---|---|
| `mh_config_category_1` | 双击手势设置 |
| `mh_config_category_2` | 长按手势设置 |
| `mh_config_category_3` | 滑动设置 |
| `mh_config_category_4` | 显示设置 |
| `mh_config_category_5` | 预加载设置 |
| `mh_config_category_6` | 裁剪白边设置 |
| `mh_config_category_7` | 翻页设置 |
| `mh_config_category_8` | 文件加载设置 |
| `mh_config_category_9` | 图片设置 |

## 双页 / 排序 / 配置管理相关（28）

| key | 文案 |
|---|---|
| `comic_list_show_type` | 列表显示样式 |
| `comic_list_sort_type` | 排序依据 |
| `comic_list_sort_type_add_bookmarks_down` | 添加书签时间(从新到旧) |
| `comic_list_sort_type_add_bookmarks_up` | 添加书签时间(从旧到新) |
| `comic_list_sort_type_add_favorite_down` | 添加收藏时间(从新到旧) |
| `comic_list_sort_type_add_favorite_up` | 添加收藏时间(从旧到新) |
| `comic_list_sort_type_add_history_down` | 阅读时间(从新到旧) |
| `comic_list_sort_type_add_history_up` | 阅读时间(从旧到新) |
| `comic_list_sort_type_add_tab_down` | 添加书架时间(从新到旧) |
| `comic_list_sort_type_add_tab_up` | 添加书架时间(从旧到新) |
| `comic_list_sort_type_name_down` | 名称(从Z到A) |
| `comic_list_sort_type_name_up` | 名称(从A到Z) |
| `comic_list_sort_type_update_down` | 更新时间(从新到旧) |
| `comic_list_sort_type_update_up` | 更新时间(从旧到新) |
| `config_setting_default_h_config` | 设为默认横屏配置 |
| `config_setting_default_h_config_for_apply_all` | 所有漫画 |
| `config_setting_default_h_config_for_apply_null` | 未设置横屏配置的漫画 |
| `config_setting_default_h_config_message` | 作为横屏配置使用时将忽略此配置中关于屏幕方向相关配置项 |
| `config_setting_remove_config` | 删除配置 |
| `config_setting_remove_default_h_config` | 移除默认横屏配置 |
| `double_page_setting_1` | 正常 |
| `double_page_setting_2` | 双页分割 |
| `double_page_setting_3` | 双页显示 |
| `double_page_show_type_1_and_2` | 首张图片显示为单页 |
| `double_page_show_type_2_summary` | 多章节时只有首章生效 |
| `double_page_show_type_3` | 首张图片显示为双页 |
| `show_type_double_page_tip` | 宽度小于高度的两张图片才会被组合 |
| `show_type_split_tip` | 宽度大于高度的图片才会被分割 |
