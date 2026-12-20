import os
r"""重新导入 /sdcard/MHTEST 并验证 EPUB 按 spine 定序。"""
import re, subprocess, time
from PIL import Image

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


def tapn(name, wait=2.0):
    for t, x, y in nodes():
        if t == name:
            sh('shell', 'input', 'tap', str(x), str(y))
            time.sleep(wait)
            return True
    print('  MISS %r %s' % (name, labs()[:10]), flush=True)
    return False


print('导入仓库')
sh('shell', 'am', 'force-stop', 'com.openleaf.reader')
sh('shell', 'am', 'start', '-n', 'com.openleaf.reader/.ui.MainActivity')
time.sleep(3.5)
sh('shell', 'input', 'tap', '1755', '1003')          # FAB
time.sleep(3.0)
tapn('MHTEST', 2.0)
tapn('使用此文件夹', 2.0)
tapn('允许', 3.0)
for _ in range(12):
    time.sleep(1.0)
    if 'epubtest' in labs():
        break
print('书架:', labs()[:14])

print('打开 epubtest')
tapn('epubtest', 2.5)
print(' 详情:', labs()[:8])
(tapn('开始阅读', 3.5) or tapn('继续阅读', 3.5))
print(' 阅读页:', labs()[:6])

NAMES = {(40, 80, 220): '蓝 03', (220, 40, 40): '红 01', (40, 180, 60): '绿 02'}
seen = []
for i in range(3):
    sh('shell', 'screencap', '-p', '/sdcard/s.png')
    subprocess.run([ADB, '-s', DEV, 'pull', '/sdcard/s.png', 'ep%d.png' % i], capture_output=True)
    c = Image.open('ep%d.png' % i).convert('RGB').getpixel((960, 540))
    seen.append(NAMES.get(c, str(c)))
    sh('shell', 'input', 'swipe', '1500', '540', '400', '540', '220')
    time.sleep(1.6)
print(' 页面顺序:', seen, ' 期望 [蓝 03, 红 01, 绿 02]')
print(' 页码:', labs()[:3])
