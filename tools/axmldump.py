"""resources.arsc + AXML -> 可读布局 XML（属性名保留，@ref 解析回 type/name）。

用法:
  python axmldump.py list                # layout / menu 名 -> res 路径
  python axmldump.py dump <layout 名>     # 解码单个布局
  python axmldump.py dumpall <目录>        # 全部导出
"""
import io
import os
import struct
import sys
import zipfile

from arscparse import Arsc

import os
APK = os.environ.get('MH_APK', 'D:/App/base.apk')
RADIX = [0.00390625, 39.0625, 15258.78, 5960464477539.06]

# 框架资源 id -> 名字（布局/图标里最常见的几个）
FRAMEWORK = {
    0x0106000B: 'android:color/black', 0x0106000C: 'android:color/white',
    0x0106000D: 'android:color/transparent', 0x01010000: 'android:attr/alpha',
}


def u16(b, o):
    return struct.unpack_from('<H', b, o)[0]


def u32(b, o):
    return struct.unpack_from('<I', b, o)[0]


def parse_pool(b, off):
    count = u32(b, off + 8)
    flags = u32(b, off + 16)
    base = off + u32(b, off + 20)
    utf8 = bool(flags & (1 << 8))
    out = []
    for i in range(count):
        p = base + u32(b, off + 28 + 4 * i)
        if utf8:
            n = b[p]
            p += 2 if n & 0x80 else 1
            m = b[p]
            if m & 0x80:
                m = ((m & 0x7F) << 8) | b[p + 1]
                p += 2
            else:
                p += 1
            out.append(b[p:p + m].decode('utf-8', 'replace'))
        else:
            n = u16(b, p)
            if n & 0x8000:
                n = ((n & 0x7FFF) << 16) | u16(b, p + 2)
                p += 4
            else:
                p += 2
            out.append(b[p:p + 2 * n].decode('utf-16-le', 'replace'))
    return out


class Resolver:
    def __init__(self, arsc):
        self.by_id = dict(arsc.entries)

    def name(self, rid):
        e = self.by_id.get(rid)
        return '%s/%s' % (e['type'], e['name']) if e else '0x%08x' % rid


def fmt_val(b, datatype, data, raw, pool, res):
    if raw is not None:
        return raw
    if datatype == 0x00:
        return ''
    if datatype == 0x03:
        return pool[data] if data < len(pool) else ''
    if datatype == 0x01:
        if data in FRAMEWORK:
            return '@' + FRAMEWORK[data]
        return '@' + res.name(data) if data else '@null'
    if datatype == 0x02:
        return '?' + res.name(data)
    if datatype == 0x07:
        return '@*' + res.name(data)
    if datatype == 0x08:
        return '?*' + res.name(data)
    if datatype == 0x04:
        return '%g' % struct.unpack('<f', struct.pack('<I', data))[0]
    if datatype == 0x05:
        unit = data & 0x07
        v = (data & 0xFFFFFF00) * RADIX[(data >> 4) & 3]
        return '%g%s' % (v, {0: 'px', 1: 'dip', 2: 'sp', 3: 'pt', 4: 'in', 5: 'mm'}.get(unit, '?'))
    if datatype == 0x06:
        v = (data & 0xFFFFFF00) * RADIX[(data >> 4) & 3]
        return '%.1f%%' % v
    if 0x1C <= datatype <= 0x1E:
        return '#%08X' % data
    if datatype == 0x10:
        return str(struct.unpack('<i', struct.pack('<I', data))[0])
    if datatype == 0x11:
        return '0x%08x' % data
    if datatype == 0x12:
        return 'true' if data else 'false'
    return '%d:%d' % (datatype, data)


def dump_axml(blob, res):
    pool = []
    pos = u16(blob, 2)          # XML chunk headerSize，字符串池从这之后开始
    depth = 0
    out = []

    def s(i):
        return pool[i] if 0 <= i < len(pool) else None

    while pos + 8 <= len(blob):
        ctype = u16(blob, pos)
        csize = u32(blob, pos + 4)
        if csize == 0:
            break
        if ctype == 0x0001:
            if not pool:
                pool = parse_pool(blob, pos)
        elif ctype == 0x0102:                     # START_TAG
            name = s(u32(blob, pos + 20))
            attr_start = u16(blob, pos + 24)
            attr_count = u16(blob, pos + 28)
            attrs = []
            for i in range(attr_count):
                a = pos + 16 + attr_start + 20 * i
                ns = u32(blob, a)
                aname = u32(blob, a + 4)
                araw = u32(blob, a + 8)
                adt = blob[a + 15]
                adata = u32(blob, a + 16)
                if ns == 0xFFFFFFFF:
                    prefix = ''                                  # 无命名空间：style、id 等
                elif 'apk/res/android' in (s(ns) or ''):
                    prefix = 'android:'
                else:
                    prefix = 'app:'                              # res-auto / 自定义属性
                key = prefix + (s(aname) or 'attr#%08x' % aname)
                raw = s(araw) if araw != 0xFFFFFFFF else None
                attrs.append('%s="%s"' % (key, fmt_val(blob, adt, adata, raw, pool, res)))
            out.append('%s<%s%s%s>' % ('  ' * depth, name,
                                        ' ' if attrs else '', ' '.join(attrs)))
            depth += 1
        elif ctype == 0x0103:                     # END_TAG
            depth = max(0, depth - 1)
            out.append('%s</%s>' % ('  ' * depth, s(u32(blob, pos + 20))))
        elif ctype in (0x0104, 0x010C):           # TEXT / CDATA
            t = (s(u32(blob, pos + 24)) or '').strip()
            if t:
                out.append('%s%s' % ('  ' * depth, t))
        pos += csize
    return '\n'.join(out)


def load():
    z = zipfile.ZipFile(APK)
    arsc = Arsc(z.read('resources.arsc'))
    res = Resolver(arsc)
    tables = {}
    for rid, e in arsc.entries.items():
        if e['type'] in ('layout', 'menu', 'xml', 'style', 'drawable', 'color') and isinstance(e['value'], str):
            tables.setdefault(e['type'], {})[e['name']] = e['value']
    return z, res, tables


if __name__ == '__main__':
    z, res, tables = load()
    cmd = sys.argv[1] if len(sys.argv) > 1 else 'list'
    if cmd == 'list':
        for t in ('layout', 'menu'):
            d = tables.get(t, {})
            print('== %s: %d' % (t, len(d)))
            for n in sorted(d):
                print('  %-44s %s' % (n, d[n]))
    elif cmd == 'dump':
        path = tables['layout'][sys.argv[2]]
        print('# %s -> %s' % (sys.argv[2], path))
        print(dump_axml(z.read(path), res))
    elif cmd == 'dumpdraw':
        outdir = sys.argv[2]
        os.makedirs(outdir, exist_ok=True)
        d = tables.get('drawable', {})
        n_ok = 0
        for n, path in sorted(d.items()):
            if not path.endswith('.xml') or path.startswith('res/color'):
                continue
            try:
                io.open(os.path.join(outdir, n + '.xml'), 'w', encoding='utf-8').write(
                    dump_axml(z.read(path), res))
                n_ok += 1
            except Exception as ex:
                print('FAIL', n, ex)
        print('wrote %d vector drawables to %s' % (n_ok, outdir))
    elif cmd == 'dumpall':
        outdir = sys.argv[2]
        kind = sys.argv[3] if len(sys.argv) > 3 else 'layout'
        os.makedirs(outdir, exist_ok=True)
        table = tables.get(kind, {})
        bad = 0
        for n, path in sorted(table.items()):
            try:
                txt = dump_axml(z.read(path), res)
                if len(txt) < 5:
                    bad += 1
                io.open(os.path.join(outdir, n + '.xml'), 'w', encoding='utf-8').write(txt)
            except Exception as ex:
                bad += 1
                print('FAIL', n, ex)
        print('wrote %d %s files (%d suspicious) to %s' % (len(table), kind, bad, outdir))
