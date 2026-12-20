import os
r"""应用设置实测：亮暗、跳过详情、缓存统计与清理。"""
import re, subprocess, time

ADB = os.environ.get('ADB', 'adb')
DEV = os.environ.get('SERIAL', 'emulator-5554')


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


def tap(label, attr='text'):
    b = bounds(label, attr)
    if not b:
        print('  MISS %r  屏幕=%s' % (label, labels()[:14]), flush=True)
        return False
    sh('shell', 'input', 'tap', str((b[0] + b[2]) // 2), str((b[1] + b[3]) // 2))
    print('  tap %r' % label, flush=True)
    time.sleep(1.1)
    return True


def restart():
    sh('shell', 'am', 'force-stop', 'com.openleaf.reader')
    sh('shell', 'am', 'start', '-n', 'com.openleaf.reader/.ui.MainActivity')
    time.sleep(3.5)


def bg_pixel():
    """取左上角背景色，判断亮暗是否真的切换"""
    sh('shell', 'screencap', '-p', '/sdcard/s.png')
    subprocess.run([ADB, '-s', DEV, 'pull', '/sdcard/s.png', 'h_theme.png'], capture_output=True)
    from PIL import Image
    return Image.open('h_theme.png').convert('RGB').getpixel((900, 400))


restart()
print('1) 打开设置')
tap('设置', 'content-desc')
print('   面板:', [l for l in labels() if l][:18])

print('2) 切常暗')
print('   切换前背景:', bg_pixel())
tap('常暗')
time.sleep(1.2)
print('   切换后背景:', bg_pixel())

print('3) 缓存占用')
print('   缓存行:', [l for l in labels() if '缓存' in l or 'MB' in l or 'KB' in l or 'B' == l])

print('4) 跳过详情页')
tap('跳过漫画详情界面')
time.sleep(1.0)
sh('shell', 'input', 'keyevent', '4'); time.sleep(1.0)
restart()
b = bounds('ziptest')
sh('shell', 'input', 'tap', str((b[0] + b[2]) // 2), str((b[1] + b[3]) // 2)); time.sleep(2.5)
print('   现在直接进阅读页:', [l for l in labels()][:5])
sh('shell', 'input', 'keyevent', '4'); time.sleep(1.2)

print('5) 恢复常亮 + 关掉跳过详情')
tap('设置', 'content-desc')
tap('常亮')
tap('跳过漫画详情界面')
time.sleep(0.8)
sh('shell', 'input', 'keyevent', '4'); time.sleep(1.0)
restart()
b = bounds('ziptest')
sh('shell', 'input', 'tap', str((b[0] + b[2]) // 2), str((b[1] + b[3]) // 2)); time.sleep(2.0)
print('   又回到详情:', [l for l in labels()][:6])
print('   重启后主题背景:', bg_pixel())
