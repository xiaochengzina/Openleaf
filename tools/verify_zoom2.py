import os
r"""缩放回归（自包含）：双击放大 -> 锚点预测 -> 拖动钳位 -> 单击复位。"""
import re, subprocess, time
from PIL import Image

ADB = os.environ.get('ADB', 'adb')
DEV = os.environ.get('SERIAL', 'emulator-5554')
W = os.environ.get('SHOT_DIR', 'shots')
AX, AY, S = 1400, 800, 2.0


def sh(*a):
    return subprocess.run([ADB, '-s', DEV] + list(a), capture_output=True, text=True,
                          encoding='utf-8', errors='replace')


def dump():
    sh('shell', 'uiautomator', 'dump', '/sdcard/d.xml')
    return sh('shell', 'cat', '/sdcard/d.xml').stdout


def labels():
    return [l for l in re.findall(r'(?:text|content-desc)="([^"]+)"', dump()) if l]


def bounds(label, attr='text'):
    m = re.search(r'%s="%s"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"' % (attr, re.escape(label)), dump())
    return tuple(map(int, m.groups())) if m else None


def page():
    m = re.search(r'(\d+)\s*/\s*(\d+)', ' '.join(labels()))
    return m.group(0) if m else '?'


def shot(name):
    sh('shell', 'screencap', '-p', '/sdcard/s.png')
    subprocess.run([ADB, '-s', DEV, 'pull', '/sdcard/s.png', W + '/' + name], capture_output=True)
    return Image.open(W + '/' + name).convert('RGB')


def mad(a, b):
    pa, pb = list(a.getdata()), list(b.getdata())
    return sum(abs(u - v) for x, y in zip(pa, pb) for u, v in zip(x, y)) / float(len(pa) * 3)


def dbltap(x, y):
    sh('shell', 'input motionevent DOWN %d %d; input motionevent UP %d %d; sleep 0.1;'
       ' input motionevent DOWN %d %d; input motionevent UP %d %d' % (x, y, x, y, x, y, x, y))


sh('shell', 'am', 'force-stop', 'com.openleaf.reader')
sh('shell', 'am', 'start', '-n', 'com.openleaf.reader/.ui.MainActivity')
time.sleep(3.5)
b = bounds('ziptest') or bounds('testcomic')
sh('shell', 'input', 'tap', str((b[0] + b[2]) // 2), str((b[1] + b[3]) // 2))
time.sleep(3.0)
print('进入阅读页:', page())

base = shot('z_base.png')
dbltap(AX, AY)
time.sleep(1.2)
zoom = shot('z_zoom.png')
k = 1.0 / S
pred = base.transform(base.size, Image.AFFINE, (k, 0, AX * (1 - k), 0, k, AY * (1 - k)), resample=Image.BILINEAR)
print('页码(应不变):', page())
print('  放大 vs 锚点预测: %.2f   原图 vs 预测: %.2f' % (mad(zoom, pred), mad(base, pred)))

prev = zoom
for i in range(1, 6):
    sh('shell', 'input', 'swipe', '960', '200', '960', '1000', '220')
    time.sleep(0.5)
    cur = shot('z_drag%d.png' % i)
    d = mad(prev, cur)
    print('  放大后拖动 %d: %.2f%s' % (i, d, '  <- 钳住' if d < 0.5 else ''), flush=True)
    prev = cur
    if d < 0.5:
        break

sh('shell', 'input', 'tap', '700', '400')
time.sleep(1.2)
reset = shot('z_reset.png')
print('  复位 vs 原图: %.2f  页码: %s' % (mad(base, reset), page()))
