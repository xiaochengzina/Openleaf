import os
r"""长按放大实测（独立脚本，避免 exec 把别的用例一起跑掉）。"""
import re, subprocess, time
from PIL import Image

ADB = os.environ.get('ADB', 'adb')
DEV = os.environ.get('SERIAL', 'emulator-5554')
W = os.environ.get('SHOT_DIR', 'shots')
AX, AY = 1400, 800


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


def switch_state(label):
    s = dump()
    row = bounds(label)
    if not row:
        return None, None
    best = None
    for tag in re.findall(r'<node\b[^>]*>', s):
        a = dict(re.findall(r'([\w-]+)="([^"]*)"', tag))
        if a.get('checkable') != 'true':
            continue
        m = re.search(r'\[(\d+),(\d+)\]\[(\d+),(\d+)\]', a['bounds'])
        x1, y1, x2, y2 = map(int, m.groups())
        d = abs(y1 - row[1])
        if best is None or d < best[0]:
            best = (d, (x1 + x2) // 2, (y1 + y2) // 2, a.get('checked'))
    return best[3], best[1:]


sh('shell', 'am', 'force-stop', 'com.openleaf.reader')
sh('shell', 'am', 'start', '-n', 'com.openleaf.reader/.ui.MainActivity')
time.sleep(3.5)
b = bounds('ziptest')
sh('shell', 'input', 'tap', str((b[0] + b[2]) // 2), str((b[1] + b[3]) // 2))
time.sleep(3.0)
print('1 进阅读页:', page(), ' 可见:', labels()[:4])

# 打开长按放大
sh('shell', 'input', 'tap', '960', '540'); time.sleep(1.2)
sb = bounds('设置', 'content-desc')
sh('shell', 'input', 'tap', str((sb[0] + sb[2]) // 2), str((sb[1] + sb[3]) // 2)); time.sleep(1.5)
for _ in range(4):
    if bounds('长按放大'):
        break
    sh('shell', 'input', 'swipe', '960', '900', '960', '400', '300'); time.sleep(0.7)
st, pos = switch_state('长按放大')
print('2 长按放大 =', st)
if st != 'true' and pos:
    sh('shell', 'input', 'tap', str(pos[0]), str(pos[1])); time.sleep(1.0)
    print('   改后 =', switch_state('长按放大')[0])

# ModalBottomSheet 有半展开态，BACK 可能只收一半；点顶部遮罩 + 轮询确认
for _ in range(3):
    sh('shell', 'input', 'keyevent', '4')
    time.sleep(1.2)
    if page() != '?':
        break
print('3 面板已关:', page() != '?', ' 页码:', page())

time.sleep(2.5)   # 改配置会清位图缓存，等重解码完成再取基准帧
base = shot('n_base.png')
sh('shell', 'input motionevent DOWN %d %d' % (AX, AY))
time.sleep(0.9)
sh('shell', 'input motionevent UP %d %d' % (AX, AY))
time.sleep(1.4)
z = shot('n_zoom.png')
k = 0.5
pred = base.transform(base.size, Image.AFFINE, (k, 0, AX * (1 - k), 0, k, AY * (1 - k)), resample=Image.BILINEAR)
print('4 长按后 页码:', page())
print('   放大 vs 锚点预测: %.2f   原图 vs 预测: %.2f' % (mad(z, pred), mad(base, pred)))

sh('shell', 'input', 'tap', '700', '400'); time.sleep(1.3)
r = shot('n_reset.png')
print('5 单击复位 vs 原图: %.2f  页码: %s' % (mad(base, r), page()))
