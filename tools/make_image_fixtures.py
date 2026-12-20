"""生成用于验证缩放/分屏的测试页：大号页码 + 细网格 + 浅色边距。"""
import os, sys
from PIL import Image, ImageDraw

out = sys.argv[1] if len(sys.argv) > 1 else 'testcomic/ch01'
os.makedirs(out, exist_ok=True)
W, H = 1080, 1526
for i in range(1, 9):
    im = Image.new('RGB', (W, H), (250, 250, 250))
    d = ImageDraw.Draw(im)
    # 浅色边距 40px（验证白边裁剪）
    d.rectangle([40, 40, W - 40, H - 40], fill=(255, 255, 255))
    for x in range(40, W - 39, 40):
        d.line([x, 40, x, H - 40], fill=(225, 225, 225), width=1)
    for y in range(40, H - 39, 40):
        d.line([40, y, W - 40, y], fill=(225, 225, 225), width=1)
    # 只有左上/右下有色块，放大后能看出锚点是否跟着手指
    d.rectangle([80, 80, 320, 320], fill=(200, 60, 60))
    d.rectangle([W - 320, H - 320, W - 80, H - 80], fill=(60, 90, 200))
    d.ellipse([W // 2 - 220, H // 2 - 220, W // 2 + 220, H // 2 + 220], outline=(20, 20, 20), width=8)
    d.text((W // 2 - 60, H // 2 - 40), str(i), fill=(20, 20, 20))
    im.save(os.path.join(out, 'p%d.png' % i))
print('wrote', len(os.listdir(out)), 'files to', out)
