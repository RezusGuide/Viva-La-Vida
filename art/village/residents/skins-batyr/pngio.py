"""Чтение и запись PNG без PIL: цвет 2, 3 (палитра, tRNS), 6; 8 бит."""
import struct, zlib


def read(path):
    d = open(path, 'rb').read()
    i = 8; idat = b''; plte = None; trns = None
    while i < len(d):
        n = struct.unpack('>I', d[i:i + 4])[0]; t = d[i + 4:i + 8]; body = d[i + 8:i + 8 + n]
        if t == b'IHDR': w, h, bit, ct = struct.unpack('>IIBB', body[:10])
        elif t == b'PLTE': plte = [tuple(body[j:j + 3]) for j in range(0, n, 3)]
        elif t == b'tRNS': trns = body
        elif t == b'IDAT': idat += body
        i += 12 + n
    assert bit == 8 or ct in (0, 3), bit
    bpp = {2: 3, 3: 1, 6: 4, 0: 1, 4: 2}[ct]
    raw = zlib.decompress(idat); stride = w * bpp if bit == 8 else (w * bit + 7) // 8
    rows = []; prev = bytearray(stride); p = 0
    for y in range(h):
        f = raw[p]; line = bytearray(raw[p + 1:p + 1 + stride]); p += 1 + stride
        for x in range(stride):
            bpp_ = bpp if bit == 8 else 1
            a = line[x - bpp_] if x >= bpp_ else 0; b = prev[x]; c = prev[x - bpp_] if x >= bpp_ else 0
            if f == 1: line[x] = (line[x] + a) & 255
            elif f == 2: line[x] = (line[x] + b) & 255
            elif f == 3: line[x] = (line[x] + (a + b) // 2) & 255
            elif f == 4:
                pa, pb, pc = abs(b - c), abs(a - c), abs(a + b - 2 * c)
                line[x] = (line[x] + (a if pa <= pb and pa <= pc else b if pb <= pc else c)) & 255
        rows.append(line); prev = line
    if bit < 8:  # палитра или серое по 1/2/4 бита: распаковать в байт на точку
        per = 8 // bit; mask = (1 << bit) - 1
        rows = [bytearray(((line[x // per] >> (8 - bit * (x % per + 1))) & mask) * (1 if ct == 3 else 255 // mask) for x in range(w)) for line in rows]
    px = []
    for line in rows:
        r = []
        for x in range(w):
            if ct == 6: r.append(tuple(line[x * 4:x * 4 + 4]))
            elif ct == 2: r.append(tuple(line[x * 3:x * 3 + 3]) + (255,))
            elif ct == 3:
                k = line[x]; r.append(plte[k] + ((trns[k] if trns and k < len(trns) else 255),))
            elif ct == 0: r.append((line[x],) * 3 + (255,))
            elif ct == 4: r.append((line[x * 2],) * 3 + (line[x * 2 + 1],))
        px.append(r)
    return px


def write(path, px):
    h = len(px); w = len(px[0])
    raw = b''.join(b'\x00' + b''.join(struct.pack('BBBB', *p) for p in row) for row in px)
    def chunk(t, d):
        return struct.pack('>I', len(d)) + t + d + struct.pack('>I', zlib.crc32(t + d) & 0xffffffff)
    open(path, 'wb').write(b'\x89PNG\r\n\x1a\n' + chunk(b'IHDR', struct.pack('>IIBBBBB', w, h, 8, 6, 0, 0, 0))
                           + chunk(b'IDAT', zlib.compress(raw, 9)) + chunk(b'IEND', b''))
