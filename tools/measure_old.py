r"""按颜色定位：卡片面板、封面、名称带、导轨、搜索条。"""
import sys
from PIL import Image

p = sys.argv[1] if len(sys.argv) > 1 else 'shot_lib.png'
im = Image.open(p).convert('RGB')
W, H = im.size
px = im.load()


def close(a, b, tol=10):
    return all(abs(x - y) <= tol for x, y in zip(a, b))


def bbox(color, tol=12, x0=0, y0=0, x1=None, y1=None):
    x1 = x1 or W
    y1 = y1 or H
    minx, miny, maxx, maxy = 10**9, 10**9, -1, -1
    for y in range(y0, y1, 2):
        for x in range(x0, x1, 2):
            if close(px[x, y], color, tol):
                minx = min(minx, x); maxx = max(maxx, x)
                miny = min(miny, y); maxy = max(maxy, y)
    return (minx, miny, maxx, maxy) if maxx >= 0 else None


def dp(px_):
    return round(px_ / 1.75, 1)


print('页面底色', px[10, 700])
print('搜索条内', px[700, 100])
print('卡片面板（名称带内）', px[300, 683])
print('封面内', px[300, 300])

panel = bbox(px[300, 683], 8, 100, 200, 700, 800)
cover = bbox(px[300, 300], 10, 100, 200, 700, 700)
bar = bbox(px[700, 100], 6, 150, 40, 1900, 180)
rail_sel = bbox(px[80, 460], 10, 0, 380, 170, 560)
print('卡片面板 bbox', panel, '=> %sx%s dp  左上(%s,%s)' % (
    dp(panel[2] - panel[0]), dp(panel[3] - panel[1]), dp(panel[0]), dp(panel[1])))
print('封面     bbox', cover, '=> %sx%s dp' % (dp(cover[2] - cover[0]), dp(cover[3] - cover[1])))
print('搜索条   bbox', bar, '=> %sx%s dp  左上(%s,%s)' % (
    dp(bar[2] - bar[0]), dp(bar[3] - bar[1]), dp(bar[0]), dp(bar[1])))
print('导轨选中胶囊', rail_sel, '=> %sx%s dp' % (
    dp(rail_sel[2] - rail_sel[0]), dp(rail_sel[3] - rail_sel[1])))
print('封面与面板间距: 左 %s dp  上 %s dp' % (dp(cover[0] - panel[0]), dp(cover[1] - panel[1])))
print('名称带高度: %s dp' % dp(panel[3] - cover[3]))
