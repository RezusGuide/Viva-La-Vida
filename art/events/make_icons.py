"""Иконки плашек ивентов (задача 14): кровавая луна 16×16. Чистый Python, без PIL: python art/events/make_icons.py.

Остальные иконки плашек — предметы игры (голова зомби, знамя разбойников, яйцо босса) и символ Живы из Летописи.
"""
import math
import os
import struct
import zlib

ROOT = os.path.join(os.path.dirname(__file__), '..', '..', 'src', 'main', 'resources', 'assets', 'vivacore', 'textures', 'gui', 'sprites', 'event')


def save(path, px, w, h):
    raw = b''.join(b'\0' + bytes(v for p in px[y * w:(y + 1) * w] for v in p) for y in range(h))

    def chunk(t, d):
        return struct.pack('>I', len(d)) + t + d + struct.pack('>I', zlib.crc32(t + d))
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'wb') as f:
        f.write(b'\x89PNG\r\n\x1a\n' + chunk(b'IHDR', struct.pack('>IIBBBBB', w, h, 8, 6, 0, 0, 0))
                + chunk(b'IDAT', zlib.compress(raw, 9)) + chunk(b'IEND', b''))


def blood_moon():
    w = h = 16
    px = [(0, 0, 0, 0)] * (w * h)
    cx = cy = 7.5
    craters = [(5.5, 5.5, 1.6), (9.5, 9.0, 2.0), (9.8, 4.6, 1.0), (5.0, 10.4, 1.1)]
    for y in range(h):
        for x in range(w):
            d = math.hypot(x - cx, y - cy)
            if d > 7.2:
                # ореол
                if d < 8.2:
                    px[y * w + x] = (200, 30, 30, 70)
                continue
            # свет слева сверху, тень справа снизу
            light = 1.0 - 0.45 * max(0.0, ((x - cx) + (y - cy)) / 10.0)
            r, g, b = 205, 42, 36
            for kx, ky, kr in craters:
                if math.hypot(x - kx, y - ky) < kr:
                    r, g, b = 150, 22, 24
            if d > 6.2:
                r, g, b = int(r * 0.75), int(g * 0.7), int(b * 0.7)
            px[y * w + x] = (min(255, int(r * light)), int(g * light), int(b * light), 255)
    save(os.path.join(ROOT, 'blood_moon.png'), px, w, h)


if __name__ == '__main__':
    blood_moon()
    print('ok')
