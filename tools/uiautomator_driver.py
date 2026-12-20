import os
r"""Tiny uiautomator driver: dump screen, tap by text, wait."""
import subprocess, sys, re, time

ADB = os.environ.get('ADB', 'adb')
LOCAL = os.environ.get('DUMP_XML', 'ui_dump.xml')


def _serial():
    out = subprocess.run([ADB, 'devices'], capture_output=True, text=True).stdout
    for ln in out.splitlines()[1:]:
        parts = ln.split()
        if len(parts) >= 2 and parts[1] == 'device':
            return parts[0]
    return None


SERIAL = _serial()
SER = ['-s', SERIAL] if SERIAL else []


def sh(args):
    return subprocess.run([ADB] + SER + args, capture_output=True, text=True)


def dump():
    sh(['shell', 'uiautomator', 'dump', '/sdcard/d.xml'])
    sh(['pull', '/sdcard/d.xml', LOCAL])
    try:
        return open(LOCAL, encoding='utf-8', errors='replace').read()
    except FileNotFoundError:
        return ''


def nodes(s=None):
    s = s if s is not None else dump()
    out = []
    for m in re.finditer(
        r'(?:text|content-desc)="([^"]*)"[^>]*?bounds="(\[(\d+),(\d+)\]\[(\d+),(\d+)\])"', s,
    ):
        out.append((m.group(1),
                    (int(m.group(3)) + int(m.group(5))) // 2,
                    (int(m.group(4)) + int(m.group(6))) // 2))
    return out


def _do_tap(t, x, y):
    sh(['shell', 'input', 'tap', str(x), str(y)])
    print('  tap %r (%d,%d)' % (t, x, y), flush=True)
    return True


def tap(sub, timeout=10.0):
    end = time.time() + timeout
    while time.time() < end:
        ns = nodes()
        # 先精确匹配，再退到子串匹配：否则「允许」会命中「要允许X访问…」这种标题
        for exact in (True, False):
            for t, x, y in ns:
                if not t:
                    continue
                if (t == sub) if exact else (sub in t):
                    return _do_tap(t, x, y)
        time.sleep(0.8)
    print('  MISS %r ; screen=%s' % (sub, [n[0] for n in nodes()][:12]), flush=True)
    return False


def focus():
    r = sh(['shell', 'dumpsys window'])
    for ln in (r.stdout or '').splitlines():
        if 'mCurrentFocus' in ln:
            return ln.strip()
    return '?'


def screen():
    print('focus:', focus(), flush=True)
    for t, x, y in nodes():
        if t:
            print('   %-32r (%d,%d)' % (t, x, y), flush=True)


if __name__ == '__main__':
    print('serial:', SERIAL, flush=True)
    cmd = sys.argv[1] if len(sys.argv) > 1 else 'screen'
    if cmd == 'screen':
        screen()
    elif cmd == 'tap':
        tap(sys.argv[2])
    elif cmd == 'focus':
        print(focus())
