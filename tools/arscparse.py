"""Parse resources.arsc -> resource id / type / entry name / value."""
import struct

RES_STRING_POOL = 0x0001
RES_TABLE_PACKAGE = 0x0200
RES_TABLE_TYPE = 0x0201
RES_TABLE_TYPE_SPEC = 0x0202


def u16(b, o):
    return struct.unpack_from('<H', b, o)[0]


def u32(b, o):
    return struct.unpack_from('<I', b, o)[0]


def parse_pool(b, off):
    size = u32(b, off + 4)
    count = u32(b, off + 8)
    flags = u32(b, off + 16)
    sstart = u32(b, off + 20)
    utf8 = bool(flags & (1 << 8))
    base = off + sstart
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
    return out, size


TYPE_NAMES = {0x03: 'string', 0x04: 'color'}


class Arsc:
    def __init__(self, b):
        self.b = b
        assert u16(b, 0) == 0x0002, 'not a RES_TABLE'
        hdr = u16(b, 2)
        self.global_pool, psz = parse_pool(b, hdr)
        p = hdr + psz
        self.entries = {}
        while p < len(b):
            if u16(b, p) != RES_TABLE_PACKAGE:
                break
            pkg_size = u32(b, p + 4)
            pkg_id = u32(b, p + 8)
            pkgname = b[p + 12:p + 12 + 256].decode('utf-16-le').split('\0')[0]
            type_strings_off = u32(b, p + 268)
            key_strings_off = u32(b, p + 276)
            tpool, _ = parse_pool(b, p + type_strings_off)
            kpool, _ = parse_pool(b, p + key_strings_off)
            r = p + u16(b, p + 2)
            while r < p + pkg_size:
                ctype = u16(b, r)
                csize = u32(b, r + 4)
                if csize == 0:
                    break
                if ctype == RES_TABLE_TYPE:
                    self._type(r, pkg_id, pkgname, tpool, kpool)
                r += csize
            p += pkg_size

    def _type(self, o, pkg_id, pkgname, tpool, kpool):
        hsz = u16(self.b, o + 2)
        type_id = self.b[o + 8]
        entry_count = u32(self.b, o + 12)
        entries_start = u32(self.b, o + 16)
        tname = tpool[type_id - 1] if type_id - 1 < len(tpool) else str(type_id)
        offsets = [u32(self.b, o + hsz + 4 * i) for i in range(entry_count)]
        for i, off in enumerate(offsets):
            if off in (0xFFFFFFFF, 0):
                continue
            d = o + entries_start + off
            flags = u16(self.b, d + 2)
            key = u32(self.b, d + 4)
            name = kpool[key] if key < len(kpool) else '#%d' % key
            vd = d + 8
            vsz = u16(self.b, vd)
            dtype = self.b[vd + 3]
            data = u32(self.b, vd + 4)
            if dtype == 0x03:
                val = self.global_pool[data] if data < len(self.global_pool) else None
            elif dtype == 0x08:
                val = kpool[data] if data < len(kpool) else data
            elif dtype in (0x01, 0x10, 0x10 | 0x02, 0x11, 0x12):
                val = data
            else:
                val = 'dt%02x:%d' % (dtype, data)
            self.entries[(pkg_id << 24) | (type_id << 16) | i] = dict(
                pkg=pkgname, type=tname, name=name, value=val, dtype=dtype, data=data, flags=flags)

    def find_value(self, needle):
        return [(rid, e) for rid, e in self.entries.items() if isinstance(e['value'], str) and needle in e['value']]


if __name__ == '__main__':
    import io, sys
    a = Arsc(open('resources.arsc', 'rb').read())
    print('entries parsed:', len(a.entries))
    strs = {rid: e for rid, e in a.entries.items() if e['type'] == 'string'}
    print('string resources:', len(strs))
    io.open('strmap.txt', 'w', encoding='utf-8').write(
        '\n'.join('0x%08x %d %s %s' % (rid, rid, e['name'], e['value']) for rid, e in sorted(strs.items())))
    for kw in sys.argv[1:]:
        for rid, e in a.find_value(kw):
            print('%s -> 0x%08x (%d) %s = %s' % (kw, rid, rid, e['name'], e['value']))
