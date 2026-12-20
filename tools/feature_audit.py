r"""旧包功能面 vs 新包实际接线。

判定口径：一个配置项算"已接"，必须在 ReaderConfig/设置面板之外
真正被阅读链路读到（grep 命中且不是声明/存储本身）。
"""
import io
import re
import subprocess

STRINGS = 'docs/strings.xml'
SRC = 'app/src/main/java'

s = io.open(STRINGS, encoding='utf-8', errors='replace').read()
items = re.findall(r'name="(mh_config_item_\d+)"[^>]*>([^<]*)<', s)
app_items = re.findall(r'name="(app_config_item_\d+)"[^>]*>([^<]*)<', s)
extra = re.findall(r'name="(config_[^"]+|double_page[^"]+|show_type[^"]+|mh_config_category_\d+)"[^>]*>([^<]*)<', s)

print('旧包阅读配置项 %d 个：' % len(items))
for k, v in items:
    print('  %-22s %s' % (k, v))
print('\n旧包应用级配置 %d 个：' % len(app_items))
for k, v in app_items:
    print('  %-22s %s' % (k, v))
print('\n其它配置相关文案 %d 条' % len(extra))
for k, v in extra[:30]:
    print('  %-40s %s' % (k, v))
