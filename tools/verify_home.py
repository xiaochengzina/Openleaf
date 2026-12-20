import os
r"""书架筛选实测：搜索 / 收藏 / 分栏 / 移入分栏 / 从书架删除。"""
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


def comics():
    return [l for l in labels() if l in ('ziptest', 'testcomic', 'landcomic', 'newshelf')]


def restart():
    sh('shell', 'am', 'force-stop', 'com.openleaf.reader')
    sh('shell', 'am', 'start', '-n', 'com.openleaf.reader/.ui.MainActivity')
    time.sleep(3.5)


restart()
print('初始书架:', comics())

print('1) 搜索 ziptest')
tap('搜索', 'content-desc')
sh('shell', 'input', 'text', 'zip')
time.sleep(1.5)
print('   结果:', comics(), ' 提示:', [l for l in labels() if '搜索' in l or '没有' in l][:3])
tap('关闭搜索', 'content-desc')
print('   回到全部:', comics())

print('2) 收藏过滤')
tap('收藏')
print('   收藏内:', comics())
tap('收藏')
tap('全部')

print('3) 新建分栏并移入')
tap('新建分栏')
sh('shell', 'input', 'tap', '960', '500'); time.sleep(0.6)
sh('shell', 'input', 'text', 'newshelf')
time.sleep(0.5)
tap('创建')
print('   分栏条:', [l for l in labels() if l in ('newshelf', '新建分栏', '全部', '收藏')])

print('4) 长按卡片移入分栏')
b = bounds('testcomic')
sh('shell', 'input', 'swipe', str((b[0] + b[2]) // 2), str((b[1] + b[3]) // 2),
   str((b[0] + b[2]) // 2), str((b[1] + b[3]) // 2 + 1), '1200')   # 长按
time.sleep(1.2)
print('   菜单:', [l for l in labels() if '移入' in l or '移出' in l or '删除' in l])
tap('移入 newshelf')
print('   提示:', [l for l in labels() if '分栏' in l][:3])

print('5) 进入该分栏')
tap('newshelf')
print('   分栏内容:', comics())

print('6) 删除漫画（只删记录）')
tap('全部')
b = bounds('landcomic')
if b:
    sh('shell', 'input', 'swipe', str((b[0] + b[2]) // 2), str((b[1] + b[3]) // 2),
       str((b[0] + b[2]) // 2), str((b[1] + b[3]) // 2 + 1), '1200')
    time.sleep(1.2)
    tap('从书架删除')
    print('   删除后:', comics())

print('7) 重启后仍在')
restart()
print('   书架:', comics())
