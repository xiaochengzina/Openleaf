import os
r"""release 包冒烟：SAF 导入 -> 阅读 -> 翻页 -> 缩放 -> 退出。"""
import re, subprocess, time
from PIL import Image

ADB = os.environ.get('ADB', 'adb')
DEV = os.environ.get('SERIAL', 'emulator-5554')
W = os.environ.get('SHOT_DIR', 'shots')


def sh(*a):
    return subprocess.run([ADB, '-s', DEV] + list(a), capture_output=True, text=True,
                          encoding='utf-8', errors='replace')


def dump():
    sh('shell', 'uiautomator', 'dump', '/sdcard/d.xml')
    return sh('shell', 'cat', '/sdcard/d.xml').stdout


def nodes():
    out = []
    for tag in re.findall(r'<node\b[^>]*>', dump()):
        a = dict(re.findall(r'([\w-]+)="([^"]*)"', tag))
        m = re.search(r'\[(\d+),(\d+)\]\[(\d+),(\d+)\]', a.get('bounds', ''))
        if not m:
            continue
        x1, y1, x2, y2 = map(int, m.groups())
        out.append((a.get('text') or a.get('content-desc'), (x1 + x2) // 2, (y1 + y2) // 2))
    return out


def tap(label, exact=True, wait=1.2):
    end = time.time() + 8
    while time.time() < end:
        ns = nodes()
        for n in ns:
            if n[0] == label:
                sh('shell', 'input', 'tap', str(n[1]), str(n[2]))
                print('  tap %r @%d,%d' % (label, n[1], n[2]), flush=True)
                time.sleep(wait)
                return True
        if not exact:
            for n in ns:
                if label in (n[0] or ''):
                    sh('shell', 'input', 'tap', str(n[1]), str(n[2]))
                    print('  tap ~%r' % label, flush=True)
                    time.sleep(wait)
                    return True
        time.sleep(0.5)
    print('  MISS %r  屏幕=%s' % (label, [t for t, _, _ in nodes() if t][:14]), flush=True)
    return False


def page():
    m = re.search(r'(\d+)\s*/\s*(\d+)', ' '.join(t for t, _, _ in nodes() if t))
    return m.group(0) if m else '?'


print('启动 release 版')
sh('shell', 'am', 'start', '-n', 'com.openleaf.reader/.ui.MainActivity')
time.sleep(4)
print('空书架提示:', [t for t, _, _ in nodes() if t][:5])

ns=[n for n in nodes() if n[0]]
fab=[n for n in nodes() if n[2]>850 and n[1]>1400]
print('右下区域节点:', fab)
sh('shell','input','tap','1740','965'); time.sleep(2.5)
time.sleep(2.5)
print('SAF 首屏:', [t for t, _, _ in nodes() if t][:10])
tap('MHTEST', wait=2.0)
tap('允许', wait=1.5)
tap('导入到这个目录', wait=1.0) or tap('选择', wait=1.0)
time.sleep(6)
print('导入结果:', [t for t, _, _ in nodes() if t][:8])

print('打开漫画:', page())
sh('shell', 'input', 'tap', '960', '540')
time.sleep(1.2)
for _ in range(2):
    if page() != '?':
        break
    tap('ziptest')
    time.sleep(2.0)
print('阅读页:', page())
sh('shell', 'input', 'swipe', '1500', '540', '400', '540', '220'); time.sleep(1.4)
print(' 滑动 ->', page())
sh('shell', 'input motionevent DOWN 1400 800; input motionevent UP 1400 800; sleep 0.1;'
   ' input motionevent DOWN 1400 800; input motionevent UP 1400 800')
time.sleep(1.3)
print(' 双击放大后页码:', page())
sh('shell', 'input', 'tap', '700', '400'); time.sleep(1.2)
print(' 单击复位后页码:', page())
sh('shell', 'input', 'keyevent', '4'); time.sleep(1.2)
print('返回后:', [t for t, _, _ in nodes() if t][:6])
