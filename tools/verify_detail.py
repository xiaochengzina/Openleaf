import os
r"""详情页实测：进入/章节跳转/书签/收藏/删除记录。"""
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
    return re.findall(r'(?:text|content-desc)="([^"]+)"', dump())


def bounds(label, attr='text'):
    m = re.search(r'%s="%s"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"' % (attr, re.escape(label)), dump())
    return tuple(map(int, m.groups())) if m else None


def tap(label, attr='text'):
    b = bounds(label, attr)
    if not b:
        print('  MISS %r  屏幕=%s' % (label, labels()[:12]), flush=True)
        return False
    sh('shell', 'input', 'tap', str((b[0] + b[2]) // 2), str((b[1] + b[3]) // 2))
    print('  tap %r' % label, flush=True)
    time.sleep(1.2)
    return True


def back():
    sh('shell', 'input', 'keyevent', '4'); time.sleep(1.2)


sh('shell', 'am', 'force-stop', 'com.openleaf.reader')
sh('shell', 'am', 'start', '-n', 'com.openleaf.reader/.ui.MainActivity')
time.sleep(3.5)

print('1) 点漫画应进详情')
tap('ziptest')
print('   详情内容:', [l for l in labels() if l][:16])

print('2) 点第二章应进阅读页且是该章')
if tap('ch02'):
    print('   阅读页:', [l for l in labels() if l][:6])
    back()
    print('   回到详情:', [l for l in labels() if l][:8])

print('3) 收藏')
if tap('收藏', 'content-desc'):
    fav = [t for t in re.findall(r'<node\b[^>]*>', dump()) if 'content-desc="收藏"' in t]
    print('   收藏按钮存在:', bool(fav))
    b = bounds('收藏', 'content-desc')
    print('   再点一次取消')
    if b:
        sh('shell', 'input', 'tap', str((b[0] + b[2]) // 2), str((b[1] + b[3]) // 2)); time.sleep(1.0)

print('4) 进阅读页加书签')
tap('继续阅读') if bounds('继续阅读') else tap('开始阅读')
time.sleep(1.5)
tap_xy = (960, 540)
sh('shell', 'input', 'tap', *map(str, tap_xy)); time.sleep(1.0)
tap('书签', 'content-desc')
time.sleep(1.0)
back()
print('   详情书签:', [l for l in labels() if l][:14])

print('5) 删除阅读记录')
tap('更多', 'content-desc')
if tap('删除阅读记录'):
    tap('删除')
    print('   结果:', [l for l in labels() if l][:12])
