"""Портреты жителей деревни (Д1), 128×128. Чистый Python, без PIL. Рисунок свой: ни код, ни текстуры мода кота не берутся.

Пишет assets/vivacore/textures/gui/resident/<id>.png. Настоящий портрет кладётся поверх с тем же именем — тогда убрать
жителя из CAST. Проверить один: python make_portraits.py fisher
"""
import math, os, sys
from make_textures import RES, write_png

OUT = os.path.join(RES, 'gui', 'resident')
S, K = 128, 4                                                        # K — сглаживание
INK = (34, 26, 30)


def rgb(h):
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))


def mix(a, b, t):
    t = max(0, min(1, t))
    return tuple(a[i] + (b[i] - a[i]) * t for i in range(3))


class Pic:
    def __init__(self, top, bottom, light):
        n = S * K
        top, bottom, light = rgb(top), rgb(bottom), rgb(light)
        self.p = [[mix(mix(top, bottom, y / n), light, 0.55 - math.hypot(x / K - 100, y / K - 30) / 110) for x in range(n)] for y in range(n)]

    def fill(self, test, box, color, shade=0.0, inside=None):
        """shade — насколько темнее к низу фигуры; inside — рисовать только внутри другой фигуры."""
        x0, y0, x1, y1 = box
        dark = mix(color, (20, 14, 30), shade)
        for y in range(max(0, int(y0 * K)), min(S * K, int(y1 * K) + 1)):
            fy = y / K
            c = mix(color, dark, (fy - y0) / max(1, y1 - y0))
            row = self.p[y]
            for x in range(max(0, int(x0 * K)), min(S * K, int(x1 * K) + 1)):
                fx = x / K
                if test(fx, fy) and (inside is None or inside(fx, fy)):
                    row[x] = c

    def oval(self, x, y, rx, ry, color, shade=0.0, inside=None):
        self.fill(oval(x, y, rx, ry), (x - rx, y - ry, x + rx, y + ry), color, shade, inside)

    def poly(self, pts, color, shade=0.0, inside=None):
        xs, ys = [p[0] for p in pts], [p[1] for p in pts]
        self.fill(poly(pts), (min(xs), min(ys), max(xs), max(ys)), color, shade, inside)

    def line(self, pts, w, color, inside=None):
        for (ax, ay), (bx, by) in zip(pts, pts[1:]):
            dx, dy = bx - ax, by - ay
            d2 = dx * dx + dy * dy or 1

            def near(x, y):
                t = max(0, min(1, ((x - ax) * dx + (y - ay) * dy) / d2))
                return math.hypot(x - ax - t * dx, y - ay - t * dy) <= w / 2
            self.fill(near, (min(ax, bx) - w, min(ay, by) - w, max(ax, bx) + w, max(ay, by) + w), color, 0, inside)

    def arc(self, x, y, rx, ry, a0, a1, w, color):
        self.line([(x + rx * math.cos(math.radians(a0 + (a1 - a0) * i / 14)), y + ry * math.sin(math.radians(a0 + (a1 - a0) * i / 14))) for i in range(15)], w, color)

    def save(self, name):
        out = []
        for y in range(S):
            row = []
            for x in range(S):
                q = [self.p[y * K + j][x * K + i] for j in range(K) for i in range(K)]
                row.append((*(max(0, min(255, int(sum(c[k] for c in q) / len(q)))) for k in range(3)), 255))
            out.append(row)
        write_png(os.path.join(OUT, name + '.png'), out)


def oval(x, y, rx, ry):
    return lambda px, py: ((px - x) / rx) ** 2 + ((py - y) / ry) ** 2 <= 1


def poly(pts):
    def test(x, y):
        odd = False
        for (ax, ay), (bx, by) in zip(pts, pts[1:] + pts[:1]):
            if (ay > y) != (by > y) and x < (bx - ax) * (y - ay) / (by - ay) + ax:
                odd = not odd
        return odd
    return test


def mirror(pts, s):
    return [(64 + s * x, y) for x, y in pts]


HEAD = oval(64, 66, 35, 29)


def cat(p, fur, dark, light, eye, face, pattern, body, ears=True):
    """Плечи, уши, голова, узор, лицо. Одежда рисуется потом (шляпы) и функцией body — до головы."""
    fur, dark, light, eye = rgb(fur), rgb(dark), rgb(light), rgb(eye)
    p.oval(64, 134, 44, 44, fur, 0.35)
    p.oval(64, 118, 17, 24, light, 0.2)
    body(p)
    if ears:
        for s in (-1, 1):
            p.poly(mirror([(35, 58), (33, 20), (26, 23), (8, 43)], s), mix(fur, dark, 0.55), 0.1)
            p.poly(mirror([(30, 50), (29, 28), (25, 30), (14, 43)], s), (226, 146, 148), 0.3)
    p.fill(HEAD, (28, 36, 100, 96), fur, 0.22)
    if pattern == 'tabby':
        for x in (-10, 0, 10):
            p.line([(64 + x, 36), (64 + x * 0.7, 49 - abs(x) * 0.3)], 4, dark, HEAD)
        for s in (-1, 1):
            for y in (64, 73, 82):
                p.line(mirror([(38, y - 3), (28, y)], s), 3, dark, HEAD)
    elif pattern == 'spots':
        for x, y, r in ((-8, 42, 4), (6, 40, 3.4), (0, 48, 2.6), (-30, 62, 3), (30, 60, 3.2), (-31, 74, 3.4), (31, 74, 3), (18, 43, 2.6), (-20, 45, 2.8)):
            p.oval(64 + x, y, r, r * 0.8, dark, 0, HEAD)
    elif pattern == 'mask':
        p.oval(64, 74, 25, 23, dark, 0.1, HEAD)
    elif pattern == 'calico':
        p.oval(40, 46, 23, 21, rgb('d9843b'), 0.1, HEAD)
        p.oval(92, 42, 20, 19, rgb('3b3236'), 0.1, HEAD)
    elif pattern == 'tuxedo':
        p.poly([(64, 46), (56, 70), (72, 70)], light, 0, HEAD)
    for s in (-1, 1):                                                # щёки
        if pattern != 'mask':
            p.oval(64 + s * 9, 82, 13, 9.5, light, 0.08, HEAD)
    if pattern != 'mask':
        p.oval(64, 90, 8, 6, light, 0.12, HEAD)
    for s in (-1, 1):                                                # глаза
        x = 64 + s * 17
        if face == 'sleepy':
            p.arc(x, 63, 10, 3, 180, 360, 2.6, INK)
            half = lambda px, py: py > 62.4
            p.oval(x, 64, 9.6, 7, eye, 0.3, half)
            p.oval(x, 65, 3.4, 6, INK, 0, half)
            p.oval(x - 2, 65, 1.4, 1.4, (255, 255, 255))
        else:
            r = 10.4 if face == 'happy' else 9.6
            p.oval(x, 65, r + 1.4, r + 1.4, INK)
            p.oval(x, 65, r, r, eye, 0.35)
            p.oval(x, 65.4, 5.4 if face == 'happy' else 3.6, 7.6, INK)
            p.oval(x - 3, 61, 2.8, 2.8, (255, 255, 255))
            p.oval(x + 2.6, 69, 1.4, 1.4, (255, 255, 255))
            if face == 'grumpy':
                p.poly(mirror([(3, 52), (32, 48), (32, 60), (5, 66)], s), fur, 0.1, HEAD)
                p.line(mirror([(6, 65), (28, 58.5)], s), 3.2, INK)
        if face == 'happy':
            p.oval(64 + s * 27, 79, 5.4, 3.2, (240, 150, 146), 0, HEAD)
    p.poly([(59.5, 76), (68.5, 76), (64, 81)], (222, 120, 124), 0.1)
    p.line([(64, 80), (64, 83)], 1.4, INK)
    if face == 'grumpy':
        p.arc(64, 90, 7, 5, 200, 340, 1.8, INK)
    else:
        for s in (-1, 1):
            p.arc(64 + s * 4.6, 82, 4.6, 4.4 if face == 'happy' else 3, 0, 180, 1.6, INK)
    whisk = (250, 248, 244) if sum(fur) < 560 or pattern == 'mask' else (120, 108, 104)
    for s in (-1, 1):
        for k in (-1, 0, 1):
            p.line(mirror([(21, 82 + k * 3), (47, 80 + k * 8)], s), 0.8, whisk)


# ---------------------------------------------------------------- одежда

def shoulders(p, color, shade=0.3):
    p.oval(64, 138, 47, 44, rgb(color), shade)


def scarf(p, a, b):
    p.oval(64, 100, 34, 11, rgb(a), 0.35)
    for x in range(34, 96, 9):
        p.line([(x, 92), (x + 5, 109)], 2.4, rgb(b), oval(64, 100, 34, 11))
    p.poly([(76, 104), (90, 102), (94, 128), (78, 128)], rgb(a), 0.2)
    p.line([(78, 122), (94, 122)], 2.4, rgb(b))


def straps(p, color, buckle='e8b93c'):
    for s in (-1, 1):
        p.line(mirror([(24, 98), (20, 128)], s), 8, rgb(color))
        p.oval(64 + s * 21, 117, 3, 3, rgb(buckle), 0.3)


def fisher(p):
    cat(p, 'ef9038', 'b04a1c', 'fff0d4', '6fc25a', 'happy', 'tabby', lambda q: (straps(q, '3e6390'), q.poly([(42, 116), (86, 116), (90, 129), (38, 129)], rgb('3e6390'), 0.2)))
    p.oval(64, 41, 54, 10, rgb('b98d3e'), 0.3)
    p.oval(64, 38.5, 54, 9.5, rgb('e9c76c'), 0.12)
    p.poly([(38, 38), (43, 14), (85, 14), (90, 38)], rgb('efd07a'), 0.18)
    p.oval(64, 14, 21, 5, rgb('f4da8c'))
    p.poly([(39, 32), (89, 32), (90, 39), (38, 39)], rgb('3f6fa8'), 0.15)
    for x in range(-46, 50, 8):
        p.line([(64 + x, 40), (64 + x * 0.8, 35)], 0.8, rgb('c79c48'))


def counter(p):
    cat(p, 'fbf3e6', '3b3236', 'ffffff', '5ab8d8', 'normal', 'calico', lambda q: q.line([(30, 96), (92, 130)], 7, rgb('7a4b2a')))
    scarf(p, '9a78c8', 'c9b2e6')
    p.poly([(88, 26), (112, 20), (116, 46), (92, 52)], rgb('fdf7e4'), 0.08)          # листок со счётом
    for i in range(4):
        p.line([(94 + i * 4, 30 - i), (96 + i * 4, 44 - i)], 1.5, INK)
    p.line([(91, 40), (112, 32)], 1.5, rgb('c0392b'))


def grumbler(p):
    def body(q):
        for s in (-1, 1):
            q.poly(mirror([(12, 98), (40, 102), (46, 130), (18, 130)], s), rgb('6b4a2e'), 0.25)
        q.oval(48, 114, 2.4, 2.4, rgb('e8b93c'))
        q.oval(47, 124, 2.4, 2.4, rgb('e8b93c'))
    cat(p, '3a3842', '222028', 'f4f1ea', 'e0a030', 'grumpy', 'tuxedo', body)
    p.fill(oval(64, 44, 34, 30), (28, 12, 100, 42), rgb('7b8290'), 0.2)
    p.poly([(29, 36), (99, 36), (101, 47), (27, 47)], rgb('8e96a4'), 0.2)
    for x in range(31, 100, 6):
        p.line([(x, 37), (x, 46)], 1.4, rgb('656c79'))
    p.poly([(82, 16), (94, 20), (90, 32), (79, 29)], rgb('a86f4c'), 0.1)            # заплатка
    p.line([(81, 19), (91, 30)], 1, rgb('e9d9c0'))


def gardener(p):
    cat(p, '8b6b4a', '4c3524', 'efe0c4', '8cc84a', 'happy', 'tabby', lambda q: (straps(q, '5e8f4c'), q.poly([(40, 114), (88, 114), (92, 129), (36, 129)], rgb('5e8f4c'), 0.2)))
    p.fill(lambda x, y: oval(64, 58, 37, 31)(x, y) and y < 46, (26, 26, 102, 46), rgb('c8553d'), 0.2)
    for x, y in ((40, 40), (52, 33), (64, 41), (76, 33), (88, 40)):
        p.oval(x, y, 2.2, 2.2, rgb('f6dcc0'))
    for i in range(6):                                                              # цветок
        a = math.radians(60 * i)
        p.oval(94 + 7 * math.cos(a), 40 + 7 * math.sin(a), 5, 5, rgb('f7a9c9'), 0.1)
    p.oval(94, 40, 4.4, 4.4, rgb('ffd84a'))
    p.line([(108, 128), (106, 106)], 2, rgb('4e8a3e'))
    p.oval(100, 110, 6, 3, rgb('6fb058'))
    p.oval(112, 106, 6, 3, rgb('6fb058'))


def painter(p):
    def body(q):
        shoulders(q, 'ede6d6')
        for x, y, r, c in ((34, 118, 4, '3e7cc4'), (44, 125, 3, 'e05a3c'), (92, 116, 4, 'f2c53d'), (84, 124, 3, '58a85a')):
            q.oval(x, y, r, r * 0.8, rgb(c))
        q.poly([(48, 98), (80, 98), (64, 116)], rgb('3e7cc4'), 0.25)
    cat(p, 'f0dfc4', '6a4a3a', 'f8ecd8', '4aa0e8', 'normal', 'mask', body)
    p.oval(56, 34, 40, 13, rgb('8e2f4a'), 0.3)
    p.oval(50, 30, 30, 9, rgb('a63e5c'), 0.1)
    p.line([(54, 23), (57, 16)], 3.4, rgb('8e2f4a'))
    p.line([(116, 126), (100, 98)], 3.4, rgb('c08a4a'))                              # кисть
    p.line([(101, 100), (98, 95)], 5, rgb('b8bec8'))
    p.oval(96.5, 91.5, 3.6, 5, rgb('e05a3c'))
    p.oval(86, 79, 3.2, 2, rgb('3e7cc4'))                                           # мазок на щеке


def reader(p):
    cat(p, 'f6f4f2', 'cfc8cc', 'ffffff', '58b0c0', 'sleepy', 'none', lambda q: None)
    scarf(p, '2f5fa0', '7ea6d8')
    for s in (-1, 1):
        p.arc(64 + s * 17, 65, 13.4, 12, 0, 360, 2.4, rgb('d9a93a'))
        p.line(mirror([(30, 62), (35, 59)], s), 2.2, rgb('d9a93a'))
    p.arc(64, 65, 4, 3, 180, 360, 2.2, rgb('d9a93a'))
    p.poly([(28, 112), (63, 118), (63, 129), (24, 129)], rgb('fdf7e4'), 0.12)        # раскрытая книга
    p.poly([(100, 112), (65, 118), (65, 129), (104, 129)], rgb('fdf7e4'), 0.12)
    p.line([(26, 111), (64, 117.5), (102, 111)], 2.6, rgb('8c3a34'))


def trader(p):
    def body(q):
        for s in (-1, 1):
            q.poly(mirror([(12, 98), (40, 102), (46, 130), (18, 130)], s), rgb('7a2f3a'), 0.25)
        q.oval(47, 112, 2.6, 2.6, rgb('e8b93c'))
    cat(p, 'dda452', '6b3d1c', 'fbe9c8', 'b8d048', 'happy', 'spots', body)
    p.fill(oval(64, 40, 35, 27), (28, 12, 100, 38), rgb('2f5d62'), 0.2)
    p.poly([(30, 34), (98, 34), (100, 42), (28, 42)], rgb('264b50'))
    p.oval(64, 43, 32, 6, rgb('1f3f44'), 0.2)
    p.oval(64, 28, 6, 6, rgb('e8b93c'), 0.2)
    p.poly([(64, 23), (67.4, 28), (64, 33), (60.6, 28)], rgb('3fae6a'))
    p.poly([(104, 96), (113, 107), (104, 120), (95, 107)], rgb('35b56b'), 0.3)       # изумруд
    p.poly([(104, 96), (108, 107), (104, 120), (100, 107)], rgb('7fe0a2'), 0.2)


def elder(p):
    def body(q):
        shoulders(q, '8c2a2a')
        q.oval(64, 100, 44, 13, rgb('f4f1ea'), 0.18)
    cat(p, '8a8e98', '5c606c', 'd8d8d6', 'f0c040', 'sleepy', 'tabby', body)
    white = rgb('f7f4ee')
    for x, y, r in ((44, 88, 9), (54, 94, 11), (64, 98, 13), (74, 94, 11), (84, 88, 9), (64, 109, 9)):   # борода
        p.oval(x, y, r, r, white, 0.14)
    p.oval(64, 81, 9, 5, rgb('d8d8d6'))
    p.poly([(59.5, 76), (68.5, 76), (64, 81)], (222, 120, 124), 0.1)
    p.arc(64, 82, 6, 4, 0, 180, 1.8, INK)
    for s in (-1, 1):
        p.line(mirror([(8, 55), (18, 51), (29, 56)], s), 5, white)                   # брови
    p.poly([(32, 42), (40, 20), (70, 6), (94, 16), (92, 24), (90, 42)], rgb('c22f2b'), 0.25)
    p.poly([(82, 13), (100, 20), (106, 34), (96, 34), (88, 26)], rgb('a82522'), 0.1)
    p.oval(103, 38, 8, 8, white, 0.14)
    for x in range(30, 100, 10):
        p.oval(x, 42, 7.4, 6.4, white, 0.14)
    p.line([(17, 129), (17, 58)], 4.6, rgb('8a5e36'))                                # посох с фонарём
    p.arc(12, 60, 5.5, 8, 180, 340, 3, rgb('8a5e36'))
    p.oval(9, 76, 13, 13, rgb('6a5a34'))
    p.poly([(4, 68), (14, 68), (15, 84), (3, 84)], rgb('ffd27a'), 0.05)
    p.line([(2, 67.5), (16, 67.5)], 2.6, rgb('e8b93c'))
    p.line([(2, 84.5), (16, 84.5)], 2.6, rgb('e8b93c'))


CAST = {                                                             # фон: верх, низ, свет
    fisher: ('6fa8c8', '2d5f7c', 'ffe9b0'), counter: ('b49ac8', '5e4a78', 'ffe0d0'), grumbler: ('7d7466', '3c362f', 'd8b070'),
    gardener: ('9cc47a', '3f6b3a', 'fff2b0'), painter: ('e0b48a', '7c5140', 'fff0d0'), reader: ('6a7aa8', '2b3258', 'ffd890'),
    trader: ('c49a5c', '5e3f24', 'ffe6a8'), elder: ('4a5a3a', '1c1e16', 'f0a040'),
}

if __name__ == '__main__':
    for draw, back in CAST.items():
        if len(sys.argv) > 1 and draw.__name__ not in sys.argv[1:]:
            continue
        pic = Pic(*back)
        draw(pic)
        pic.save(draw.__name__)
