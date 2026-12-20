import os
r"""阅读页回归：垂直/水平翻页、双击放大锚点、拖动钳位、单击复位。"""
import re, subprocess, time
from PIL import Image

ADB = os.environ.get('ADB', 'adb')
DEV = os.environ.get('SERIAL', 'emulator-5554')
W = os.environ.get('SHOT_DIR', 'shots')
AX, AY, S = 1400, 800, 2.0


def sh(*a):
    return subprocess.run([ADB, '-s', DEV] + list(a), capture_output=True, text=True,
                          encoding='utf-8', errors='replace')


def ui():
    sh('shell', 'uiautomator', 'dump', '/sdcard/d.xml')
    s = sh('shell', 'cat', '/sdcard/d.xml').stdout
    return re.findall(r'(?:text|content-desc)="([^"]+)"', s)


def bounds_of(label, attr='text'):
    sh('shell', 'uiautomator', 'dump', '/sdcard/d.xml')
    s = sh('shell', 'cat', '/sdcard/d.xml').stdout
    m = re.search(r'%s="%s"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"' % (attr, re.escape(label)), s)
    return tuple(map(int, m.groups())) if m else None


def page():
    m = re.search(r'^(\d+)\s*/\s*(\d+)$', '\n'.join(ui()), re.M)
    return m.group(0) if m else '?'


def shot(name):
    sh('shell', 'screencap', '-p', '/sdcard/s.png')
    subprocess.run([ADB, '-s', DEV, 'pull', '/sdcard/s.png', W + '/' + name], capture_output=True)
    return Image.open(W + '/' + name).convert('RGB')


def mad(a, b):
    pa, pb = list(a.getdata()), list(b.getdata())
    return sum(abs(u - v) for x, y in zip(pa, pb) for u, v in zip(x, y)) / float(len(pa) * 3)


def open_reader():
    sh('shell', 'am', 'force-stop', 'com.openleaf.reader')
    sh('shell', 'am', 'start', '-n', 'com.openleaf.reader/.ui.MainActivity')
    time.sleep(3.5)
    sh('shell', 'input', 'tap', '330', '203')
    time.sleep(2.5)


def dbltap(x, y):
    sh('shell', 'input motionevent DOWN %d %d; input motionevent UP %d %d; sleep 0.1;'
       ' input motionevent DOWN %d %d; input motionevent UP %d %d' % (x, y, x, y, x, y, x, y))


def set_mode(label):
    sh('shell', 'input', 'tap', '960', '540'); time.sleep(1.0)
    b = bounds_of('设置', 'content-desc')
    if not b:
        print('  no settings icon'); return False
    sh('shell', 'input', 'tap', str((b[0] + b[2]) // 2), str((b[1] + b[3]) // 2)); time.sleep(1.2)
    for _ in range(4):
        if bounds_of(label):
            break
        sh('shell', 'input', 'swipe', '960', '900', '960', '400', '300'); time.sleep(0.7)
    b = bounds_of(label)
    if not b:
        print('  MISS', label); sh('shell', 'input', 'keyevent', '4'); return False
    sh('shell', 'input', 'tap', str((b[0] + b[2]) // 2), str((b[1] + b[3]) // 2))
    time.sleep(1.0)
    sh('shell', 'input', 'keyevent', '4')          # 收面板
    time.sleep(1.0)
    return True


print('== 水平模式 ==')
open_reader()
if not set_mode('水平右滑'):
    raise SystemExit(1)
open_reader()
print('open page:', page())
base = shot('r_base.png')

sh('shell', 'input', 'swipe', '1500', '540', '500', '540', '200'); time.sleep(1.0)
print('swipe left  ->', page())
sh('shell', 'input', 'swipe', '500', '540', '1500', '540', '200'); time.sleep(1.0)
print('swipe right ->', page())
sh('shell', 'input', 'tap', '1600', '540'); time.sleep(1.2)
print('tap right   ->', page())
sh('shell', 'input', 'tap', '300', '540'); time.sleep(1.2)
print('tap left    ->', page())

open_reader()
base = shot('r_base.png')
dbltap(AX, AY); time.sleep(1.2)
zoom = shot('r_zoom.png')
k = 1.0 / S
pred = base.transform(base.size, Image.AFFINE, (k, 0, AX * (1 - k), 0, k, AY * (1 - k)), resample=Image.BILINEAR)
print('page after dbltap:', page())
print('  放大 vs 锚点预测 : %.2f / 255' % mad(zoom, pred))
print('  原图 vs 锚点预测 : %.2f / 255  (作为参照上界)' % mad(base, pred))

prev = zoom
for i in range(1, 7):
    sh('shell', 'input', 'swipe', '960', '200', '960', '1000', '200'); time.sleep(0.45)
    cur = shot('r_drag%d.png' % i)
    d = mad(prev, cur)
    print('  drag %d delta %.2f%s' % (i, d, '  <- 已钳住' if d < 0.5 else ''), flush=True)
    prev = cur
    if d < 0.5:
        break

sh('shell', 'input', 'tap', '700', '400'); time.sleep(1.2)
reset = shot('r_reset.png')
print('单击复位 vs 原图: %.2f  (0=精确)  page=%s' % (mad(base, reset), page()))

print('== 垂直模式 ==')
if set_mode('垂直连贯'):
    open_reader()
    v0 = shot('r_v0.png')
    print('open page:', page())
    sh('shell', 'input', 'tap', '1700', '540'); time.sleep(1.4)
    print('tap right ->', page())
    v1 = shot('r_v1.png')
    print('  画面变化: %.2f' % mad(v0, v1))
    sh('shell', 'input', 'tap', '200', '540'); time.sleep(1.4)
    print('tap left  ->', page())
    sh('shell', 'input', 'swipe', '960', '900', '960', '200', '250'); time.sleep(1.0)
    print('swipe up  ->', page())
