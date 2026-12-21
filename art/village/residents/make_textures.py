"""Текстуры жителей деревни (Д1): образцы ткани, лицо, запасная шерсть. Чистый Python, без PIL.

Пишет assets/vivacore/textures/entity/resident/:
  clothes.png 128×128 — восемь серых образцов 64×32 (места — ResidentClothes.Cloth), цвет даёт код;
  iris.png, face.png 128×128 (сетка 64×64, вдвое мельче) — выражения лица сверху вниз, как ResidentFace.FACES;
  coat.png 64×64 — простая своя шерсть: видна, только если мода кота нет.
"""
import math, os, random, struct, zlib

RES = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', '..', 'src', 'main', 'resources', 'assets', 'vivacore', 'textures')
OUT = os.path.join(RES, 'entity', 'resident')


def write_png(path, px):
    h, w = len(px), len(px[0])
    raw = b''.join(b'\0' + b''.join(bytes(c) for c in row) for row in px)

    def chunk(t, d):
        return struct.pack('>I', len(d)) + t + d + struct.pack('>I', zlib.crc32(t + d))
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'wb') as f:
        f.write(b'\x89PNG\r\n\x1a\n' + chunk(b'IHDR', struct.pack('>IIBBBBB', w, h, 8, 6, 0, 0, 0))
                + chunk(b'IDAT', zlib.compress(raw, 9)) + chunk(b'IEND', b''))


def blank(w, h):
    return [[(0, 0, 0, 0)] * w for _ in range(h)]


def clothes():
    rnd = random.Random(21)
    noise = [[rnd.random() for _ in range(64)] for _ in range(32)]
    swatches = [
        lambda x, y, n: 226 + 14 * ((x + y) % 2) - 22 * (n < 0.12),                                  # сукно
        lambda x, y, n: (244, 214, 186)[(y + (x % 4 in (1, 2))) % 3] - 10 * n,                       # вязка
        lambda x, y, n: 248 - 40 * ((x // 2 + y) % 3 == 0) - 22 * (n < 0.2),                         # солома
        lambda x, y, n: 226 - 34 * (x % 4 == 0) - 26 * (n < 0.16) + 10 * (x % 4 == 2),               # дерево
        lambda x, y, n: 232 - 26 * n - 20 * (n > 0.9),                                               # кожа
        lambda x, y, n: 214 + 40 * ((x + y) % 7 < 2),                                                # металл
        lambda x, y, n: 252 - 34 * (n < 0.3) - 14 * (n > 0.8),                                       # мех
        lambda x, y, n: 250,                                                                         # гладкое
    ]
    px = blank(128, 128)
    for i, f in enumerate(swatches):
        for y in range(32):
            for x in range(64):
                v = max(0, min(255, int(f(x, y, noise[y][x]))))
                px[i // 2 * 32 + y][i % 2 * 64 + x] = (v, v, v, 255)
    return px


# Глаз 6×8 точек (3×4 клетки): W радужка, w она же темнее, # зрачок, * блик, - веко, пусто — шерсть
EYES = {
    'normal': ['.----.', 'WWWWWW', 'WW*#WW', 'WW##WW', 'WW##WW', 'WW##WW', 'wwwwww', '.wwww.'],
    'grumpy': ['--....', '----..', 'W-----', 'WW*#--', 'WW##WW', 'WW##WW', 'wwwwww', '......'],
    'sleepy': ['......', '......', '......', '------', 'WW*#WW', 'WW##WW', '.wwww.', '......'],
    'happy': ['.----.', 'WWWWWW', 'WW##WW', 'W**##W', 'W*###W', 'WW##WW', 'wwwwww', '.wwww.'],
    'closed': ['......', '......', '......', '......', '-....-', '.----.', '......', '......'],
}
DARK, NOSE, BLUSH = (30, 22, 26, 255), (214, 118, 122, 255), (236, 150, 146, 255)


def faces():
    iris, lines = blank(128, 128), blank(128, 128)
    for i, (name, eye) in enumerate(EYES.items()):
        top = i * 16
        for y, row in enumerate(eye):
            for x, c in enumerate(row):
                # левый глаз картинки — как в строке, правый — зеркально; блик у обоих слева
                for px_x, ch in ((2 + x, c), (17 - x, {'*': '#'}.get(c, '*' if x and row[x - 1] == '*' and name != 'happy' else c))):
                    if ch in 'Ww#*':
                        iris[top + 4 + y][px_x] = (255, 255, 255, 255) if ch == 'W' else (206, 196, 190, 255)
                    if ch == '#':
                        lines[top + 4 + y][px_x] = DARK
                    if ch == '*':
                        lines[top + 4 + y][px_x] = (255, 255, 255, 255)
                    if ch == '-':
                        lines[top + 4 + y][px_x] = DARK
        for x in range(8, 12):                                        # нос
            lines[top + 11][x] = NOSE
        for x in (9, 10):
            lines[top + 12][x] = NOSE
        mouth = {'happy': ((7, 13), (8, 14), (9, 14), (10, 14), (11, 14), (12, 13)), 'grumpy': ((7, 15), (8, 14), (9, 14), (10, 14), (11, 14), (12, 15))}
        for x, y in mouth.get(name, ((8, 14), (9, 14), (10, 14), (11, 14))):
            lines[top + y][x] = DARK
        if name == 'happy':
            for x in (2, 3, 4, 15, 16, 17):
                lines[top + 13][x] = BLUSH
    for y in range(8):                                                # розовое в ушах: клетки 32..36, 0..3
        for x in range(64, 72):
            lines[y][x] = BLUSH if y > 1 else NOSE
    return iris, lines


def coat():
    rnd = random.Random(5)
    px = blank(64, 64)
    for y in range(64):
        for x in range(64):
            if (32 <= y < 48) or (y < 16 and x >= 32):
                continue
            v = rnd.randint(-8, 8) - (18 if y % 4 == 0 and x % 5 < 3 else 0)
            c = (150, 146, 150) if y not in (30, 31, 62, 63) else (226, 224, 220)
            px[y][x] = (c[0] + v, c[1] + v, c[2] + v, 255)
    return px


if __name__ == '__main__':
    write_png(os.path.join(OUT, 'clothes.png'), clothes())
    a, b = faces()
    write_png(os.path.join(OUT, 'iris.png'), a)
    write_png(os.path.join(OUT, 'face.png'), b)
    write_png(os.path.join(OUT, 'coat.png'), coat())
