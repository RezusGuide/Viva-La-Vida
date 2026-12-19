"""Заглушка портрета старосты деревни фелинов (задача 24). Чистый Python, без PIL.

Пишет assets/vivacore/textures/gui/elder/neutral.png, 128×128: серый кот с сединой и шарфом у огня. Настоящий портрет
кладётся поверх с тем же именем — этот скрипт тогда не запускать.
"""
import math, os, struct, zlib

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', 'src', 'main', 'resources', 'assets', 'vivacore',
                   'textures', 'gui', 'elder', 'neutral.png')
S = 128
FUR, DARK, LIGHT, EYE, NOSE = (134, 138, 148), (92, 96, 108), (206, 206, 204), (236, 196, 84), (196, 120, 116)
SCARF, SCARF2 = (150, 58, 44), (112, 40, 32)


def mix(a, b, t):
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3))


def triangle(x, y, a, b, c):
    def s(p, q):
        return (x - q[0]) * (p[1] - q[1]) - (p[0] - q[0]) * (y - q[1])
    d = (s(a, b), s(b, c), s(c, a))
    return not (min(d) < 0 < max(d))


def pixel(x, y):
    c = mix((64, 74, 40), (24, 22, 14), y / S)                      # тёплые сумерки
    c = mix(c, (240, 150, 60), max(0, 0.45 - math.hypot(x - 112, y - 118) / 120))  # отсвет костра справа снизу
    fx, fy = x - 64, y - 60
    if y > 88 and (fx / 46) ** 2 + ((y - 132) / 44) ** 2 < 1:        # плечи
        c = mix(FUR, DARK, abs(fx) / 60)
    for side in (-1, 1):                                             # уши
        if triangle(x, y, (64 + side * 34, 50), (64 + side * 30, 12), (64 + side * 8, 36)):
            c = DARK
        if triangle(x, y, (64 + side * 29, 44), (64 + side * 27, 21), (64 + side * 14, 37)):
            c = NOSE
    if (fx / 37) ** 2 + (fy / 31) ** 2 < 1:                          # голова
        c = mix(FUR, DARK, max(0, math.hypot(fx + 8, fy + 10) / 70 - 0.1))
        if fy < -10 and abs(abs(fx) - 9) < 2.2 - (fy + 10) * -0.05 or fy < -8 and abs(fx) < 2:
            c = DARK                                                 # полосы на лбу
    for side in (-1, 1):                                             # седые щёки и брови
        if ((fx - side * 11) / 13) ** 2 + ((fy - 14) / 10) ** 2 < 1:
            c = LIGHT
        if abs(fy + 12 + abs(fx - side * 16) * 0.35) < 1.8 and abs(fx - side * 16) < 9:
            c = LIGHT
        ex, ey = fx - side * 16, fy + 2
        if (ex / 7.5) ** 2 + (ey / 4.6) ** 2 < 1 and ey > -2.6:      # прищуренные глаза
            c = (26, 22, 18) if abs(ex) < 1.6 else EYE
        for k in (-1, 0, 1):                                         # усы
            if 18 < side * fx < 50 and abs(fy - 13 - k * 4 - (side * fx - 18) * 0.14 * k) < 0.7:
                c = (232, 232, 228)
    if triangle(x, y, (59, 68), (69, 68), (64, 74)):
        c = NOSE
    if 14 <= fy < 18 and abs(fx) < 0.8 or 17 < fy < 24 and abs(math.hypot(abs(fx) - 5, fy - 17) - 5) < 1:
        c = DARK                                                     # рот
    if 22 < fy < 46 and (fx / 8) ** 2 + ((fy - 26) / 18) ** 2 < 1 and fy > 25:
        c = mix(LIGHT, (170, 170, 170), (int(x) % 3) / 3)            # борода
    if 90 <= y < 103 and abs(fx) < 40 - (y - 90) * 0.1 and not (abs(fx) < 8 and y < 100):
        c = SCARF if (x + y) % 8 < 6 else SCARF2
    if x in (0, S - 1) or y in (0, S - 1):
        c = (143, 184, 92)
    return c


def main():
    raw = b''
    for y in range(S):
        raw += b'\0'
        for x in range(S):                                           # сглаживание 2×2
            p = [pixel(x + i, y + j) if 0 < x < S - 1 and 0 < y < S - 1 else pixel(x, y) for i in (0, 0.5) for j in (0, 0.5)]
            raw += bytes(sum(q[k] for q in p) // 4 for k in range(3)) + b'\xff'

    def chunk(t, d):
        return struct.pack('>I', len(d)) + t + d + struct.pack('>I', zlib.crc32(t + d))
    os.makedirs(os.path.dirname(OUT), exist_ok=True)
    with open(OUT, 'wb') as f:
        f.write(b'\x89PNG\r\n\x1a\n' + chunk(b'IHDR', struct.pack('>IIBBBBB', S, S, 8, 6, 0, 0, 0))
                + chunk(b'IDAT', zlib.compress(raw, 9)) + chunk(b'IEND', b''))


if __name__ == '__main__':
    main()
