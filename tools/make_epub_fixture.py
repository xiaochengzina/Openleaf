"""生成一个 spine 顺序与文件名顺序不同的图片型 EPUB，用来验证按 spine 定序。"""
import os
import zipfile
from PIL import Image

d = 'epubsrc'
os.makedirs(d + '/META-INF', exist_ok=True)
os.makedirs(d + '/OEBPS/img', exist_ok=True)
os.makedirs(d + '/OEBPS/text', exist_ok=True)

colors = {'01.png': (220, 40, 40), '02.png': (40, 180, 60), '03.png': (40, 80, 220)}
for n, c in colors.items():
    Image.new('RGB', (800, 1200), c).save(d + '/OEBPS/img/' + n)

open(d + '/OEBPS/text/chap1.xhtml', 'w').write('<html><body><p>text page</p></body></html>')
open(d + '/META-INF/container.xml', 'w').write(
    '<?xml version="1.0"?>\n<container xmlns="urn:oasis:names:tc:opendocument:xmlns:container" version="1.0">'
    '<rootfiles><rootfile full-path="OEBPS/content.opf" media-type="application/oebps-package+xml"/>'
    '</rootfiles></container>')
open(d + '/OEBPS/content.opf', 'w').write(
    '<?xml version="1.0"?>\n<package xmlns="http://www.idpf.org/2007/opf" version="3.0" unique-identifier="id">'
    '<metadata xmlns:dc="http://purl.org/dc/elements/1.1/"><dc:title>EPUBTEST</dc:title>'
    '<dc:identifier id="id">x</dc:identifier><dc:language>en</dc:language></metadata>'
    '<manifest>'
    '<item id="t1" href="text/chap1.xhtml" media-type="application/xhtml+xml"/>'
    '<item id="p1" href="img/01.png" media-type="image/png"/>'
    '<item id="p2" href="img/02.png" media-type="image/png"/>'
    '<item id="p3" href="img/03.png" media-type="image/png"/>'
    '</manifest>'
    '<spine><itemref idref="p3"/><itemref idref="t1"/><itemref idref="p1"/><itemref idref="p2"/></spine>'
    '</package>')

out = 'epubtest.epub'
sep = os.sep
with zipfile.ZipFile(out, 'w', zipfile.ZIP_DEFLATED) as z:
    z.writestr('mimetype', 'application/epub+zip', compress_type=zipfile.ZIP_STORED)
    for root, _, files in os.walk(d):
        for f in files:
            p = os.path.join(root, f)
            z.write(p, os.path.relpath(p, d).replace(sep, '/'))
print('built', out, os.path.getsize(out))
