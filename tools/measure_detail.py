r"""量旧包详情页：封面、统计行、目录卡片、章节行、底部胶囊工具条。"""
import sys
from PIL import Image

p = sys.argv[1] if len(sys.argv) > 1 else 'shot_detail.png'
im = Image.open(p).convert('RGB')
W, H = im.size
px = im.load()


def dp(v):
    return round(v / 1.75, 1)


def runs_y(x, y0=0, y1=None, tol=14):
    y1 = y1 or H
    out, prev = [], None
    for y in range(y0, y1):
        c = px[x, y]
        if prev is not None and sum(abs(a - b) for a, b in zip(c, prev)) > tol:
            out.append((y, prev, c))
        prev = c
    return out


def runs_x(y, x0=0, x1=None, tol=14):
    x1 = x1 or W
    out, prev = [], None
    for x in range(x0, x1):
        c = px[x, y]
        if prev is not None and sum(abs(a - b) for a, b in zip(c, prev)) > tol:
            out.append((x, prev, c))
        prev = c
    return out


print('图', W, H, '1dp =', 1.75, 'px')
print('== x=365 竖切（穿过封面/目录卡/章节行）==')
for y, a, b in runs_y(365, 100, 1080):
    print('  y=%4d (%sdp) %s -> %s' % (y, dp(y), a, b))
print('== y=1000 横切（穿过底部胶囊）==')
for x, a, b in runs_x(1000, 400, 1500):
    print('  x=%4d (%sdp) %s -> %s' % (x, dp(x), a, b))
print('== y=760 横切（穿过 ch01 行）==')
for x, a, b in runs_x(760, 100, 1900, 20):
    print('  x=%4d (%sdp) %s -> %s' % (x, dp(x), a, b))
