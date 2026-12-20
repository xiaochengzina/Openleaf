import os
r"""把"锚点是否跟着手指"变成可算的数：
用 base 截图按锚点做 2x 仿射放大，和真机放大截图比像素差。
差得越小，说明缩放倍率与锚点都对。
"""
import subprocess, time
from PIL import Image

ADB = os.environ.get('ADB', 'adb')
DEV = os.environ.get('SERIAL', 'emulator-5554')
W = os.environ.get('SHOT_DIR', 'shots')
AX, AY, S = 1400, 800, 2.0


def sh(*a):
    return subprocess.run([ADB, '-s', DEV] + list(a), capture_output=True, text=True,
                          encoding='utf-8', errors='replace')


def shot(name):
    sh('shell', 'screencap', '-p', '/sdcard/s.png')
    subprocess.run([ADB, '-s', DEV, 'pull', '/sdcard/s.png', W + '/' + name], capture_output=True)
    return Image.open(W + '/' + name).convert('RGB')


def mad(a, b):
    px1, px2 = list(a.getdata()), list(b.getdata())
    return sum(abs(u - v) for p, q in zip(px1, px2) for u, v in zip(p, q)) / float(len(px1) * 3)


sh('shell', 'am', 'force-stop', 'com.openleaf.reader')
sh('shell', 'am', 'start', '-n', 'com.openleaf.reader/.ui.MainActivity')
time.sleep(3.5)
sh('shell', 'input', 'tap', '330', '203')
time.sleep(2.5)
base = shot('w_base.png')

sh('shell', 'input motionevent DOWN %d %d; input motionevent UP %d %d; sleep 0.1;'
   ' input motionevent DOWN %d %d; input motionevent UP %d %d' % (AX, AY, AX, AY, AX, AY, AX, AY))
time.sleep(1.2)
zoom = shot('w_zoom.png')

k = 1.0 / S
cxA = AX * (1 - k)
cyA = AY * (1 - k)
pred = base.transform(base.size, Image.AFFINE, (k, 0, cxA, 0, k, cyA), resample=Image.BILINEAR)
pred.save(W + '/w_pred.png')
print('放大截图 vs 「按锚点 2x 仿射预测」 平均像素差: %.2f / 255' % mad(zoom, pred))
print('对照：原图 vs 预测(未放大时应接近 0): %.2f' % mad(base, pred))

# 钳位：一直同向拖，越界后画面应不再变化
prev = zoom
for i in range(1, 9):
    sh('shell', 'input', 'swipe', '960', '200', '960', '1000', '200')
    time.sleep(0.45)
    cur = shot('w_drag%d.png' % i)
    print('  drag %d: delta=%.2f' % (i, mad(prev, cur)), flush=True)
    prev = cur
