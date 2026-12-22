#!/usr/bin/env python3
"""Бумаги кота-строителя (Р2): лист, печать с лапой, галочки, предметы и бумага на стене. Чистый Python.

    python art/village/make_papers.py
"""
import json, math, os, random, struct, zlib

TEX = os.path.join(os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..')), 'src/main/resources/assets/vivacore/textures')
CLEAR = (0, 0, 0, 0)


def c(s, a=255):
    return int(s[0:2], 16), int(s[2:4], 16), int(s[4:6], 16), a


INK, EDGE, DARK, PAPER, LIGHT = c('5a3f26'), c('8a6a43'), c('d3b884'), c('ecd9ab'), c('f6e9c6')
WAX, WAX_D, WAX_L, WAX_O = c('b8432f'), c('8d2d20'), c('d9684b'), c('5e1a14')
WOOD, WOOD_D, WOOD_L, WOOD_O = c('a8743f'), c('7c5229'), c('c9935a'), c('4a2f16')

# лапа: четыре пальца и пятка, 9×8
PAW = [
    '.##...##.',
    '.##...##.',
    '#.......#',
    '##.###.##',
    '..#####..',
    '.#######.',
    '.#######.',
    '..##.##..',
]
# крупная, для печати, 13×12
BIG = [
    '...##...##...',
    '..###...###..',
    '..###...###..',
    '..##.....##..',
    '##.........##',
    '###..###..###',
    '##..#####..##',
    '...#######...',
    '..#########..',
    '..#########..',
    '..#########..',
    '...###.###...',
]


class Img:
    def __init__(self, w, h):
        self.w, self.h, self.p = w, h, [[CLEAR] * w for _ in range(h)]

    def set(self, x, y, col):
        if 0 <= x < self.w and 0 <= y < self.h:
            self.p[y][x] = col

    def rect(self, x, y, w, h, col):
        for j in range(y, y + h):
            for i in range(x, x + w):
                self.set(i, j, col)

    def art(self, x, y, rows, col, k=1):
        for j, r in enumerate(rows):
            for i, ch in enumerate(r):
                if ch == '#':
                    self.rect(x + i * k, y + j * k, k, k, col)
        return self

    def save(self, name, border=None):
        path = os.path.join(TEX, name)
        os.makedirs(os.path.dirname(path), exist_ok=True)
        raw = b''.join(b'\0' + bytes(v for px in row for v in px) for row in self.p)

        def chunk(t, d):
            return struct.pack('>I', len(d)) + t + d + struct.pack('>I', zlib.crc32(t + d))
        with open(path, 'wb') as f:
            f.write(b'\x89PNG\r\n\x1a\n' + chunk(b'IHDR', struct.pack('>IIBBBBB', self.w, self.h, 8, 6, 0, 0, 0))
                    + chunk(b'IDAT', zlib.compress(raw, 9)) + chunk(b'IEND', b''))
        if border:
            with open(path + '.mcmeta', 'w', encoding='utf8', newline='\n') as f:
                json.dump({'gui': {'scaling': {'type': 'nine_slice', 'width': self.w, 'height': self.h, 'border': border}}}, f)


def sheet():
    """Лист: рваный край, рамка чернилами, в углах — лапы."""
    n, o, rnd = 96, Img(96, 96), random.Random(22)
    cut = [[rnd.choice([0, 0, 1, 1, 2]) for _ in range(n)] for _ in range(4)]
    for y in range(n):
        for x in range(n):
            d = min(x - cut[0][y], n - 1 - x - cut[1][y], y - cut[2][x], n - 1 - y - cut[3][x])
            if d < 0:
                continue
            o.p[y][x] = EDGE if d == 0 else DARK if d < 3 else PAPER
    # середина тянется плиткой 9-slice, поэтому пятна только у краёв
    for _ in range(90):
        x, y = rnd.randrange(4, n - 4), rnd.randrange(4, n - 4)
        if min(x, y, n - 1 - x, n - 1 - y) < 18 and o.p[y][x] == PAPER:
            o.p[y][x] = rnd.choice([LIGHT, DARK])
    a, b = 7, n - 8
    for i in range(20, n - 20):
        for q in (a, b):
            o.p[q][i] = o.p[i][q] = EDGE
        for q in (a + 2, b - 2):
            o.p[q][i] = o.p[i][q] = DARK
    for x, y in ((a, a), (b - 8, a), (a, b - 7), (b - 8, b - 7)):
        o.art(x, y, PAW, EDGE)
    return o


def seal(size, k):
    """Сургуч с отпечатком лапы."""
    o, mid = Img(size, size), (size - 1) / 2
    for y in range(size):
        for x in range(size):
            dx, dy = x - mid, y - mid
            r = mid * (0.93 + 0.06 * math.sin(math.atan2(dy, dx) * 9 + 0.7))
            d = math.hypot(dx, dy)
            if d > r:
                continue
            lit = dx + dy < 0
            o.p[y][x] = WAX_O if d > r - 1.2 else (WAX_L if lit else WAX_D) if d > r - 3 or abs(d - mid * 0.72) < 0.7 else WAX
    x, y = round((size - 13 * k) / 2), round((size - 12 * k) / 2) - 1
    o.art(x + 1, y + 1, BIG, WAX_L, k)
    o.art(x, y, BIG, WAX_O, k)
    return o


def mark(rows, col):
    o = Img(9, 9)
    return o.art(0, 0, rows, col)


def sheet_item(stamped, paw):
    o = Img(16, 16)
    for y in range(1, 15):
        for x in range(2, 14):
            edge = x in (2, 13) or y in (1, 14)
            o.p[y][x] = EDGE if edge else PAPER
    o.p[1][2] = o.p[14][13] = CLEAR
    o.rect(3, 2, 10, 1, LIGHT)
    if paw:
        o.art(4, 4, PAW, DARK)
        return o
    for y, w in ((4, 6), (6, 8), (8, 7), (10, 4)):
        o.rect(4, y, w, 1, EDGE if y > 4 else INK)
    if stamped:
        o.rect(8, 9, 5, 5, WAX)
        for x, y in ((8, 9), (12, 9), (8, 13), (12, 13)):
            o.p[y][x] = WAX_D
        o.p[10][9] = o.p[10][11] = o.p[12][10] = o.p[11][10] = WAX_O
    return o


def stamp_item():
    o = Img(16, 16)
    for y, x0, x1 in ((1, 6, 9), (2, 5, 10), (3, 5, 10), (4, 5, 10), (5, 6, 9), (6, 7, 8), (7, 7, 8), (8, 6, 9), (9, 4, 11), (10, 3, 12), (11, 3, 12)):
        for x in range(x0, x1 + 1):
            o.p[y][x] = WOOD_O if x in (x0, x1) or y == 1 else WOOD_L if x == x0 + 1 else WOOD_D if x == x1 - 1 else WOOD
    o.rect(3, 12, 10, 1, WAX_O)
    o.rect(3, 13, 10, 1, WAX)
    o.rect(4, 14, 8, 1, WAX_D)
    return o


def main():
    g = 'gui/sprites/paper/'
    sheet().save(g + 'sheet.png', 20)
    seal(48, 2).save(g + 'seal.png')
    mark([r for r in PAW], c('4f7a2c')).save(g + 'yes.png')
    mark(['.........', '.........', '...###...', '..#...#..', '..#...#..', '..#...#..', '...###...', '.........'], EDGE).save(g + 'no.png')
    sheet_item(False, True).save('item/builder_blank.png')
    sheet_item(False, False).save('item/builder_paper.png')
    sheet_item(True, False).save('item/builder_paper_stamped.png')
    stamp_item().save('item/builder_stamp.png')


main()
