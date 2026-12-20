"""旧包 token 抽取：把布局里出现的 @dimen / @color / @style 全解析成具体值。"""
import io
import os
import re
import struct

from arscparse import Arsc

RADIX = [0.00390625, 39.0625, 15258.78, 5960464477539.06]
UNITS = {0: 'px', 1: 'dp', 2: 'sp', 3: 'pt', 4: 'in', 5: 'mm'}

a = Arsc(io.open(os.path.join(os.path.dirname(APK), 'resources.arsc'), 'rb').read())
gpool = a.global_pool


def decode(tname, dtype, data):
    if dtype == 0x03:
        return gpool[data] if data < len(gpool) else ''
    if dtype == 0x05:
        unit = data & 0x07
        v = (data & 0xFFFFFF00) * RADIX[(data >> 4) & 3]
        return '%g%s' % (v, UNITS.get(unit, '?'))
    if dtype == 0x06:
        v = (data & 0xFFFFFF00) * RADIX[(data >> 4) & 3]
        return '%.1f%%' % v
    if 0x1C <= dtype <= 0x1E:
        return '#%08X' % data
    if dtype == 0x11:
        return '0x%08x' % data
    if dtype == 0x12:
        return 'true' if data else 'false'
    if dtype == 0x10:
        return str(struct.unpack('<i', struct.pack('<I', data))[0])
    return 'dt%02x:%d' % (dtype, data)


by_name = {}
for rid, e in a.entries.items():
    by_name.setdefault(e['type'], {})[e['name']] = decode(e['type'], e['dtype'], e['data'])

# 收集所有布局里引用到的 token
refs = {'dimen': set(), 'color': set(), 'style': set(), 'drawable': set(), 'string': set()}
for fn in os.listdir('docs/reference/old-layouts'):
    s = io.open('docs/reference/old-layouts/' + fn, encoding='utf-8').read()
    for kind, pat in (('dimen', r'@dimen/([\w.]+)'), ('color', r'@color/([\w.]+)'),
                      ('style', r'@style/([\w.]+)'), ('drawable', r'@drawable/([\w.]+)'),
                      ('string', r'@string/([\w.]+)')):
        refs[kind] |= set(re.findall(pat, s))

APP = re.compile(r'^(mh_|padding_|toolBar|navigation_rail|linear_cards|searchbar|child_card|main_|config_|dialog_)')
print('== 布局用到的 dimen ==')
for n in sorted(refs['dimen']):
    v = by_name['dimen'].get(n)
    if v is not None and (APP.match(n) or 'card' in n):
        print('  %-42s %s' % (n, v))
print('== 布局用到的 mh_* color ==')
for n in sorted(refs['color']):
    if n.startswith('mh_') or n in ('child_card_view_color', 'black', 'white'):
        print('  %-42s %s' % (n, by_name['color'].get(n)))
print('== 布局用到的 app style ==')
for n in sorted(refs['style']):
    if not n.startswith(('Widget.Material3', 'TextAppearance.Material3', 'ShapeAppearance.Material3')):
        print('  %-42s %s' % (n, by_name['style'].get(n)))
print('== 主题相关 color ==')
for n in sorted(by_name.get('color', {})):
    if re.match(r'^(mh_m3|mdt|m3_)', n) and 'system' not in n:
        pass
for n in ('mh_color_1', 'mh_color_2', 'mh_color_3', 'mh_color_4', 'mh_color_5', 'mh_color_6',
          'child_card_view_color', 'mh_m3_card_foreground_color'):
    print('  %-34s %s' % (n, by_name['color'].get(n)))
