r"""找出被依赖库 zh-rCN 文案盖掉的字符串。

aapt2 dump 的每个资源块形如：
    resource 0x7f0f016e string/tab
      () "书架"
      (zh-rCN) "标签页"
"""
import io
import re

dump = io.open('D:/App/work/apkres.txt', encoding='utf-8', errors='replace').read()
mine = {}
src = io.open('D:/Dev/openleaf/app/src/main/res/values/strings.xml', encoding='utf-8').read()
for name, val in re.findall(r'<string name="([^"]+)"[^>]*>([^<]*)</string>', src):
    mine[name] = val.strip()

blocks = re.findall(r'resource 0x[0-9a-f]+ string/(\S+)\n((?:\s+\(.*\n)+)', dump)
clash = []
for name, body in blocks:
    if name not in mine:
        continue
    zh = re.search(r'\(zh-rCN\)\s+"([^"]*)"', body)
    default = re.search(r'\(\)\s+"([^"]*)"', body)
    if zh and default and zh.group(1).strip() != (default.group(1) or '').strip():
        clash.append((name, mine[name], default.group(1), zh.group(1)))

print('我定义的字符串 %d 个，被库的 zh-rCN 覆盖的 %d 个：' % (len(mine), len(clash)))
for name, my, dflt, zh in clash:
    print('  %-28s 默认=%-14s zh-rCN=%s' % (name, dflt, zh))
