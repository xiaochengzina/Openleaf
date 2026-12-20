import os
r"""标签实测：加标签 -> 详情显示 -> 点标签回书架筛选 -> 移除后空标签不再出现在库里。"""
import re, subprocess, time

ADB = os.environ.get('ADB', 'adb')
DEV = os.environ.get('SERIAL', 'emulator-5554')


def sh(*a):
    return subprocess.run([ADB, '-s', DEV] + list(a), capture_output=True, text=True,
                          encoding='utf-8', errors='replace')


def nodes():
    sh('shell', 'uiautomator', 'dump', '/sdcard/d.xml')
    s = sh('shell', 'cat', '/sdcard/d.xml').stdout
    out = []
    for tag in re.findall(r'<node\b[^>]*>', s):
        a = dict(re.findall(r'([\w-]+)="([^"]*)"', tag))
        m = re.search(r'\[(\d+),(\d+)\]\[(\d+),(\d+)\]', a.get('bounds', ''))
        if m:
            x1, y1, x2, y2 = map(int, m.groups())
            out.append((a.get('text') or a.get('content-desc'), (x1 + x2) // 2, (y1 + y2) // 2))
    return out


def labs():
    return [t for t, _, _ in nodes() if t]


def tapn(name, wait=1.4):
    for t, x, y in nodes():
        if t == name:
            sh('shell', 'input', 'tap', str(x), str(y))
            time.sleep(wait)
            return True
    print('  MISS %r  %s' % (name, labs()[:12]), flush=True)
    return False


COMICS = ('ziptest', 'testcomic', 'landcomic', 'pdftest', 'epubtest')


def shelf():
    return [l for l in labs() if l in COMICS]


sh('shell', 'am', 'force-stop', 'com.openleaf.reader')
sh('shell', 'am', 'start', '-n', 'com.openleaf.reader/.ui.MainActivity')
time.sleep(3.5)
print('书架:', shelf())

print('1) 给 testcomic 加标签')
tapn('testcomic', 2.5)
print('   详情:', labs()[:8])
tapn('添加标签', 1.5)
sh('shell', 'input', 'tap', '960', '470')      # 文本框
time.sleep(0.6)
sh('shell', 'input', 'text', 'action')
time.sleep(0.6)
tapn('添加', 2.0)
print('   标签区:', labs()[:10])

print('2) 给 landcomic 加同名标签')
sh('shell', 'input', 'keyevent', '4'); time.sleep(1.2)
tapn('landcomic', 2.5)
tapn('添加标签', 1.5)
sh('shell', 'input', 'tap', '960', '470'); time.sleep(0.6)
sh('shell', 'input', 'text', 'action'); time.sleep(0.6)
tapn('添加', 2.0)
print('   标签区:', labs()[:10])

print('3) 点标签 -> 书架按标签筛选')
tapn('action', 2.0)
print('   筛选结果:', shelf(), ' 退出芯片:', '标签筛选' in labs())

print('4) 退出筛选')
tapn('标签筛选', 1.5)
print('   书架:', shelf())

print('5) 移除标签后库内不留空标签')
tapn('testcomic', 2.5)
x = [n for n in nodes() if n[0] == '移除标签']
print('   移除按钮:', len(x))
if x:
    sh('shell', 'input', 'tap', str(x[0][1]), str(x[0][2])); time.sleep(1.5)
print('   标签区:', labs()[:8])
sh('shell', 'input', 'keyevent', '4'); time.sleep(1.2)
tapn('landcomic', 2.5)
x2 = [n for n in nodes() if n[0] == '移除标签']
if x2:
    sh('shell', 'input', 'tap', str(x2[0][1]), str(x2[0][2])); time.sleep(1.5)
sh('shell', 'input', 'keyevent', '4'); time.sleep(1.2)
print('   数据库 tag 表:', sh('shell',
      'run-as com.openleaf.reader sqlite3 databases/openleaf.db "select id,name from tag"').stdout.strip())
