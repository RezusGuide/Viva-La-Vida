#!/usr/bin/env python3
"""Текстуры планшета знаний (задача 13). Чистый Python, без библиотек.

    python art/tablet/make_tablet.py [путь к vlv-models/gui/tablet_screen.png]

Пишет спрайты в src/main/resources/assets/vivacore/textures/gui/sprites/tablet/{warm,tech}, кадры «маска спадает»
в textures/gui/tablet/, предмет в textures/item и контактный лист art/tablet/preview.png.
Стиль — по образцу интерфейса кота «Боря», рисунок свой: мотивы Живы (лист, колос, росток, солнце).
Технический вид собран из tablet_screen.png (агент моделей, ноябрь 2026).
"""
import json, math, os, random, struct, sys, zlib

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..'))
TEX = os.path.join(ROOT, 'src/main/resources/assets/vivacore/textures')
# с задачи 20 репозиторий в C:\dev\viva-core, а vlv-models остался в OneDrive
_VLV = [os.path.join(ROOT, '..', 'vlv-models'),
        os.path.join(os.path.expanduser('~'), 'OneDrive', 'Документы', 'Minecraft Projects', 'Viva La Vida', 'vlv-models')]
TECH_SRC = sys.argv[1] if len(sys.argv) > 1 else next(
    (os.path.join(d, 'gui', 'tablet_screen.png') for d in _VLV if os.path.isdir(d)),
    os.path.join(_VLV[0], 'gui', 'tablet_screen.png'))


def c(s, a=255):
    s = s.lstrip('#')
    return int(s[0:2], 16), int(s[2:4], 16), int(s[4:6], 16), a


def mix(a, b, t):
    return tuple(round(a[i] + (b[i] - a[i]) * t) for i in range(4))


class Img:
    def __init__(self, w, h, fill=(0, 0, 0, 0)):
        self.w, self.h = w, h
        self.p = [[fill] * w for _ in range(h)]

    def set(self, x, y, col):
        if 0 <= x < self.w and 0 <= y < self.h:
            self.p[y][x] = col

    def get(self, x, y):
        return self.p[y][x] if 0 <= x < self.w and 0 <= y < self.h else (0, 0, 0, 0)

    def rect(self, x, y, w, h, col):
        for j in range(y, y + h):
            for i in range(x, x + w):
                self.set(i, j, col)

    def paste(self, o, x, y):
        for j in range(o.h):
            for i in range(o.w):
                q = o.p[j][i]
                if q[3] == 255:
                    self.set(x + i, y + j, q)
                elif q[3]:
                    b = self.get(x + i, y + j)
                    k = q[3] / 255
                    self.set(x + i, y + j, (*(round(b[n] * (1 - k) + q[n] * k) for n in range(3)), max(b[3], q[3])))

    def art(self, x, y, rows, pal):
        for j, r in enumerate(rows):
            for i, ch in enumerate(r):
                if ch in pal:
                    self.set(x + i, y + j, pal[ch])
        return self

    def scale(self, k):
        o = Img(self.w * k, self.h * k)
        for j in range(o.h):
            for i in range(o.w):
                o.p[j][i] = self.p[j // k][i // k]
        return o

    def quad(self, fn):
        """Четыре угла одинаковые: fn рисует левый верхний, остальные — отражения."""
        fn(self)
        for j in range((self.h + 1) // 2):
            for i in range((self.w + 1) // 2):
                q = self.p[j][i]
                self.p[j][self.w - 1 - i] = q
                self.p[self.h - 1 - j][i] = q
                self.p[self.h - 1 - j][self.w - 1 - i] = q
        return self

    def save(self, path):
        os.makedirs(os.path.dirname(path), exist_ok=True)
        raw = b''.join(b'\0' + bytes(v for px in row for v in px) for row in self.p)

        def chunk(t, d):
            return struct.pack('>I', len(d)) + t + d + struct.pack('>I', zlib.crc32(t + d))
        with open(path, 'wb') as f:
            f.write(b'\x89PNG\r\n\x1a\n' + chunk(b'IHDR', struct.pack('>IIBBBBB', self.w, self.h, 8, 6, 0, 0, 0))
                    + chunk(b'IDAT', zlib.compress(raw, 9)) + chunk(b'IEND', b''))


def load(path):
    with open(path, 'rb') as f:
        d = f.read()
    pos, idat, pal, trns = 8, b'', b'', b''
    while pos < len(d):
        n, t = struct.unpack('>I4s', d[pos:pos + 8])
        body = d[pos + 8:pos + 8 + n]
        if t == b'IHDR':
            w, h, depth, ct, _, _, il = struct.unpack('>IIBBBBB', body)
            assert depth == 8 and il == 0, 'нужен 8-битный PNG без чересстрочности'
        elif t == b'IDAT':
            idat += body
        elif t == b'PLTE':
            pal = body
        elif t == b'tRNS':
            trns = body
        pos += 12 + n
    bpp = {0: 1, 2: 3, 3: 1, 4: 2, 6: 4}[ct]
    raw, out, prev, stride = zlib.decompress(idat), Img(w, h), bytearray(w * bpp), w * bpp
    for y in range(h):
        f = raw[y * (stride + 1)]
        line = bytearray(raw[y * (stride + 1) + 1:(y + 1) * (stride + 1)])
        for i in range(stride):
            a = line[i - bpp] if i >= bpp else 0
            b, e = prev[i], prev[i - bpp] if i >= bpp else 0
            if f == 1:
                line[i] = (line[i] + a) & 255
            elif f == 2:
                line[i] = (line[i] + b) & 255
            elif f == 3:
                line[i] = (line[i] + (a + b) // 2) & 255
            elif f == 4:
                q = a + b - e
                pa, pb, pc = abs(q - a), abs(q - b), abs(q - e)
                line[i] = (line[i] + (a if pa <= pb and pa <= pc else b if pb <= pc else e)) & 255
        prev = line
        for x in range(w):
            q = line[x * bpp:x * bpp + bpp]
            if ct == 6:
                v = tuple(q)
            elif ct == 2:
                v = (*q, 255)
            elif ct == 3:
                v = (*pal[q[0] * 3:q[0] * 3 + 3], trns[q[0]] if q[0] < len(trns) else 255)
            elif ct == 4:
                v = (q[0],) * 3 + (q[1],)
            else:
                v = (q[0],) * 3 + (255,)
            out.p[y][x] = v
    return out


# ------------------------------------------------------------------ палитра

K = c('120d0a')  # контур
W0, W1, W2, W3 = c('3a2013'), c('5a331d'), c('7a4a29'), c('95603a')  # дерево
G0, G1, G2, G3, G4 = c('6b4a1c'), c('9c7430'), c('c9a24a'), c('f0c860'), c('fff0b0')  # латунь
F0, F1, F2, F3 = c('1a2d22'), c('24402f'), c('2c4a37'), c('375c44')  # сукно
T0, T1, T2, T3 = c('14594d'), c('3fbfa8'), c('8ef0dc'), c('e4fff8')  # бирюза камней
L0, L1, L2 = c('2f5a24'), c('5fa03c'), c('a5dc62')  # листья
B0, B1, B2 = c('3b2415'), c('5c3a20'), c('7d5230')  # тёплый коричневый
S0, S1, S2 = c('2a2624'), c('4a4440'), c('77706a')  # серый (закрыто)
X = c('0b1712')
Q0, Q1, Q2, Q3, Q4 = c('06161c'), c('0a2229'), c('123840'), c('1f7a80'), c('41e0d8')  # технический вид

SPR = {}  # (тема, имя) -> (картинка, рамка nine_slice или None)


def put(theme, name, img, border=None):
    SPR[theme, name] = (img, border)


def cloth(x, y):
    """Сукно: мелкая диагональная фактура, повтор 48 пикселей."""
    x, y = x % 48, y % 48
    col = F1 if (x + y) % 4 in (0, 1) else F2
    r = random.Random(x * 733 + y * 1291).random()
    if r < .10:
        col = mix(col, F0, .45)
    elif r > .93:
        col = mix(col, F3, .6)
    return col


def wood(along, across):
    """Доска: along — вдоль волокон, across — поперёк (0 — наружу)."""
    r = random.Random((along // 5) * 91 + across * 17).random()
    base = (W3, W2, W2, W1, W2, W1, W1, W0)[min(across, 7)]
    if r < .25:
        base = mix(base, W0, .35)
    if along % 48 == 23:
        base = W0
    if along % 48 == 24:
        base = mix(base, W3, .5)
    return base


# ------------------------------------------------------------------ тёплый вид

def warm_frame():
    n, o = 96, Img(96, 96)
    for y in range(n):
        for x in range(n):
            d = min(x, y, n - 1 - x, n - 1 - y)
            along = x if min(y, n - 1 - y) <= min(x, n - 1 - x) else y
            if d in (0, 8):
                col = K
            elif d <= 7:
                col = wood(along, d - 1)
            elif d == 9:
                col = G2
            elif d == 10:
                col = G0
            elif d == 11:
                col = X
            elif d == 12:
                col = mix(cloth(x, y), X, .55)
            elif d == 15 and along % 8 < 5:
                col = mix(F3, G1, .35)  # пунктирная строчка
            else:
                col = cloth(x, y)
            o.p[y][x] = col

    def corner(i):
        # латунная накладка: два плеча и ромб с камнем
        for (w, h) in ((23, 9), (9, 23)):
            i.rect(0, 0, w, h, K)
            for y in range(1, h - 1):
                for x in range(1, w - 1):
                    i.set(x, y, G3 if y == 1 or x == 1 else G1 if y == h - 2 or x == w - 2 else G2)
        # гравировка — лист на каждом плече
        i.art(14, 2, ['..d..', '.dld.', 'dlldd', '.dd..'], {'d': G0, 'l': G4})
        i.art(2, 14, ['.d..', 'dld.', 'dlld', '.ddd', '..d.'], {'d': G0, 'l': G4})
        i.set(21, 4, G0)
        i.set(4, 21, G0)
        for y in range(15):
            for x in range(15):
                d = abs(x - 7) + abs(y - 7)
                if d > 7:
                    continue
                if d in (7, 4):
                    col = K
                elif d > 4:
                    col = G3 if x + y < 14 else G1
                else:
                    col = T3 if (x, y) == (6, 6) else T2 if x + y < 13 else T1 if x + y < 16 else T0
                i.set(x, y, col)
    put('warm', 'frame', o.quad(corner), 24)


def bevel(w, h, edge, light, dark, fill, outline=K, corner=None):
    o = Img(w, h)
    for y in range(h):
        for x in range(w):
            d = min(x, y, w - 1 - x, h - 1 - y)
            if d == 0:
                col = outline
            elif d == 1:
                col = edge
            elif d == 2:
                col = light if y == 2 or x == 2 and y < h - 2 else dark
            else:
                col = fill(x, y) if callable(fill) else fill
            o.p[y][x] = col
    if corner:
        for x, y in ((1, 1), (w - 2, 1), (1, h - 2), (w - 2, h - 2)):
            o.set(x, y, corner)
    return o


def octagon(size, cut, ring, ring_hi, ring_lo, fill, fill_hi):
    o, n = Img(size, size), size - 1
    for y in range(size):
        for x in range(size):
            a, b = min(x, n - x), min(y, n - y)
            d = min(a, b, a + b - cut)
            if d < 0:
                continue
            if d in (0, 3):
                col = K
            elif d == 1:
                col = ring_hi if x + y < n else ring
            elif d == 2:
                col = ring if x + y < n else ring_lo
            else:
                col = fill_hi if y < size * .45 else fill
            o.p[y][x] = col
    return o


def glow(size, cut, a, b):
    o, n = Img(size, size), size - 1
    for y in range(size):
        for x in range(size):
            q, r = min(x, n - x), min(y, n - y)
            d = min(q, r, q + r - cut)
            if d in (0, 1):
                o.p[y][x] = a if d == 0 else b
            elif d == 2:
                o.p[y][x] = (*b[:3], 110)
    return o


def plaque():
    """Табличка заголовка: тёмное дерево в латуни, срезанные углы."""
    w, h, o = 48, 24, Img(48, 24)
    for y in range(h):
        for x in range(w):
            a, b = min(x, w - 1 - x), min(y, h - 1 - y)
            d = min(a, b, a + b - 4)
            if d < 0:
                continue
            if d in (0, 2):
                col = K
            elif d == 1:
                col = G3 if y < h // 2 else G1
            else:
                col = mix(B0, K, .25 + .12 * ((x // 6 + y // 5) % 2))
            o.p[y][x] = col
    return o


LOCK = ['..kkkk..', '.kg44gk.', '.k4kk4k.', '.kgkkgk.', 'kkkkkkkk', 'k443333k', 'k33kk32k', 'k33kk22k', 'k222222k', 'kkkkkkkk']
QUESTION = ['.kkkkkk.', 'kqqqqqqk', 'kqqkkqqk', '.kkkqqqk', '..kqqqk.', '..kqqk..', '..kkkk..', '..kqqk..', '..kqqk..', '..kkkk..']
FEATHER = ['........kkk', '......kkwwk', '.....kwwwgk', '....kwwgwk.', '...kwwgwwk.', '..kwwgwgk..', '..kwgwwk...',
           '..kgwgk....', '.kgkkk.....', 'kgk........', 'kk.........']
LENS = ['..kkkk...', '.kbbbbk..', 'kbttttbk.', 'kbtttabk.', 'kbttttbk.', 'kbtttabk.', '.kbbbbkk.', '..kkkkbbk', '......kbk']
BOOK = ['.kkkk.kkkk.', 'kwwwwkwwwwk', 'kwggwkwggwk', 'kwwwwkwwwwk', 'kwggwkwggwk', 'kwwwwkwwwwk', 'kkkkkkkkkkk', '.kbbbbbbbk.']

STAGE = {  # значки стадий 16×16: росток, следы, шестерня с глазом, солнце, звезда
    1: ['................', '................', '...kkk....kkk...', '..kLlLk..kLllk..', '..klllLkkLlldk..', '..kdlllkklLldk..', '...kddlkkldkk...',
        '....kkdkkdk.....', '......kldk......', '......kldk......', '.....kkldkk.....', '...kkbBldBbkk...', '..kBbbBbbBbbBk..', '.kbbBbbbBbbbbbk.',
        '.kkkkkkkkkkkkkk.', '................'],
    2: ['................', '..kkk...........', '.kgGGk..........', '.kGGGk..........', '.kGGGk...kkk....', '.kgGGk..kgGGk...', '..kGk...kGGGk...',
        '..kkk...kGGGk...', '.kgGk...kgGGk...', '.kkkk....kGk....', '.........kkk....', '........kgGk....', '........kkkk....', '..l..l......l...',
        '.lLllLll..lLll..', '................'],
    3: ['................', '......kkkk......', '..kk.kGGGgk.kk..', '.kGGkkGggGkkGgk.', '.kGGGGGGGGGGGgk.', '..kGGkkkkkkGGk..', '.kkGkWWttWWkGkk.',
        'kGGGkWtkktWkGGgk', 'kGggkWtkktWkGggk', '.kkGkWWttWWkGkk.', '..kGGkkkkkkGgk..', '.kGGGGGGGGGGGgk.', '.kGgkkGggGkkggk.', '..kk.kGgggk.kk..',
        '......kkkk......', '................'],
    4: ['................', '.......kk.......', '..k...kYYk...k..', '.kYk..kYYk..kYk.', '..kYk.kkkk.kYk..', '...kkYYYYYYkk...', '....kYWWYYYk....',
        '.kkkYWWYYYYYkkk.', 'kYYkYWYYYYGYkYYk', '.kkkYYYYYYGYkkk.', '....kYYYGGYk....', '...kkYYYYYYkk...', '..kYk.kkkk.kYk..', '.kYk..kYYk..kYk.',
        '..k...kYYk...k..', '.......kk.......'],
    5: ['................', '.......kk.......', '......kWWk......', '......kWtk......', '.....kWWtTk.....', '.kkkkkWWtTkkkkk.', 'kWWWWWWtttTTTTTk',
        '.kkWWWWttTTTTkk.', '...kkWWttTTkk...', '....kWWttTTk....', '...kWWttkTTTk...', '...kWttkkkTTk...', '..kWtkk..kkTTk..', '..kkk......kkk..',
        '................', '................'],
}
STAGE_PAL = {'k': K, 'l': L1, 'L': L2, 'd': L0, 'b': B1, 'B': B2, 'G': G2, 'g': G1, 'Y': G3, 'W': T3, 't': T2, 'T': T1}

EMBLEM = {  # символ Живы, 21×21: 1 — ветвь, 2 — солнце и росток, 3 — колосья
    1: ['..........g..........', '.........gYg.........', '........gYLYg........', '........gLlLg........', '........gLlLg........', '...gg...gLlLg...gg...',
        '..gLLgg..gLg..ggLLg..', '..gLlLLg.gYg.gLLlLg..', '...gLllLggYggLllLg...', '....ggLLgYYYgLLgg....', '......ggggYgggg......', '..ggg....gYg....ggg..',
        '.gLLLgg..gYg..ggLLLg.', '.gLlllLg.gYg.gLlllLg.', '..ggLLlLggYggLlLLgg..', '....gggLgYYYgLggg....', '.......gggYggg.......', '.........gYg.........',
        '.........gYg.........', '........gYYYg........', '.........ggg.........'],
    2: ['..........Y..........', '....Y.....Y.....Y....', '.....Y...ggg...Y.....', '......gggYYYggg......', '.....gYYYYYYYYYg.....', '....gYYgggggggYYg....',
        '...gYYg.......gYYg...', '...gYg..LL.LL..gYg...', '...gYg.LllLllL.gYg...', '..gYYg.LllLllL.gYYg..', 'YYgYYg..LLlLL..gYYgYY', '..gYYg....l....gYYg..',
        '...gYg....l....gYg...', '...gYg....l....gYg...', '...gYYg..blb..gYYg...', '....gYYgbbbbbgYYg....', '.....gYYYYYYYYYg.....', '......gggYYYggg......',
        '.....Y...ggg...Y.....', '....Y.....Y.....Y....', '..........Y..........'],
    3: ['..g...............g..', '.gYg.............gYg.', '.gYYg...........gYYg.', '..gYYg.gg...gg.gYYg..', '.ggYYg.gYg.gYg.gYYgg.', 'gYYggYg.gg.gg.gYggYYg',
        '.gYYgYYg..L..gYYgYYg.', '..gggYYg.LlL.gYYggg..', '.gYYggYgLlllLgYggYYg.', '..gYYgYYgLlLgYYgYYg..', '...gggYYg.l.gYYggg...', '.....gggYglgYggg.....',
        '....gYYYgYYYgYYYg....', '.....gggYYYYYggg.....', '........gYYYg........', '.......gYgYgYg.......', '......gYg.g.gYg......', '.....gYg.....gYg.....',
        '.....gg.......gg.....', '.....................', '.....................'],
}
EMBLEM_PAL = {'g': G0, 'Y': G3, 'L': L2, 'l': L1, 'b': B2}


def banner(rows):
    """Знамя Живы: полотно, латунная перекладина, символ."""
    o = Img(33, 46)
    o.rect(0, 2, 33, 4, K)
    o.rect(1, 3, 31, 1, G3)
    o.rect(1, 4, 31, 1, G1)
    for x in (0, 29):
        o.rect(x, 1, 4, 6, K)
        o.rect(x + 1, 2, 2, 4, G3)
    for y in range(6, 46):
        cut = max(0, y - 36)
        for x in range(3 + cut, 30 - cut):
            e = min(x - 3 - cut, 29 - cut - x)
            if e == 0 or y == 45:
                col = K
            elif e == 1:
                col = G2
            else:
                col = mix(c('2f4f86') if (x // 3) % 2 else c('38599a'), K, .15 * (x % 3 == 0))
            o.set(x, y, col)
    for x in (7, 22):
        o.rect(x, 1, 4, 8, K)
        o.rect(x + 1, 2, 2, 6, c('5a7cc0'))
    return o.art(6, 11, rows, EMBLEM_PAL)


def tree():
    """Арка с древом жизни — для пустой страницы."""
    o, cx = Img(72, 64), 35.5
    for y in range(60):
        for x in range(72):
            d = math.hypot(x - cx, max(0, 34 - y))
            if d > 35:
                continue
            if d > 34 or 30 < d <= 31:
                col = K
            elif d > 31:
                col = G2 if d > 32.6 else G1
            else:
                t = max(0, 1 - math.hypot(x - cx, y - 26) / 40)
                col = mix(c('3a4a2a'), c('d9b45c'), round(t * 5) / 5 * .75)
                if y > 48:
                    col = mix(F1, L0, .6) if (x + y) % 3 else L0
            o.set(x, y, col)
    o.rect(0, 59, 72, 5, K)
    o.rect(1, 60, 70, 1, G3)
    o.rect(1, 61, 70, 2, G1)
    for x0, y0, x1, y1, t in ((35, 50, 35, 30, 3), (35, 36, 26, 26, 2), (36, 36, 45, 25, 2), (35, 32, 35, 18, 2), (30, 30, 22, 30, 1), (41, 30, 50, 31, 1)):
        n = max(abs(x1 - x0), abs(y1 - y0))
        for s in range(n + 1):
            x, y = round(x0 + (x1 - x0) * s / n), round(y0 + (y1 - y0) * s / n)
            for q in range(-t // 2 + 1, t // 2 + 1):
                o.set(x + q, y, B1 if q <= 0 else B2)
    for x, y in ((33, 50), (38, 50), (32, 51), (39, 51), (31, 51), (40, 51)):
        o.set(x, y, B1)
    rnd = random.Random(5)
    for bx, by, r in ((35, 15, 9), (24, 22, 8), (47, 21, 8), (19, 30, 5), (52, 30, 5), (30, 18, 7), (41, 17, 7)):
        for y in range(by - r, by + r + 1):
            for x in range(bx - r, bx + r + 1):
                if math.hypot(x - bx, (y - by) * 1.15) <= r - rnd.random() * 1.6:
                    s = (x - bx) + (y - by)
                    o.set(x, y, L2 if s < -r * .5 else L0 if s > r * .55 else L1)
    for x, y in ((28, 14), (40, 12), (47, 19), (22, 24), (35, 20), (53, 30), (18, 31), (31, 25), (43, 25)):
        o.art(x, y, ['.w.', 'wyw', '.w.'], {'w': c('ffe3ec'), 'y': G3})
    return o


def warm():
    warm_frame()
    put('warm', 'plaque', plaque(), 8)
    put('warm', 'panel', bevel(60, 60, G1, mix(F0, X, .4), mix(F0, X, .2), lambda x, y: mix(cloth(x, y), X, .42), corner=G3), 6)
    put('warm', 'slot', bevel(18, 18, F0, X, F3, mix(F1, X, .45)), 3)
    put('warm', 'button', bevel(32, 20, G1, F3, F0, F2), 4)
    put('warm', 'button_hover', bevel(32, 20, G3, mix(F3, G4, .25), F1, F3), 4)
    put('warm', 'button_pressed', bevel(32, 20, G3, B0, B2, B1), 4)
    put('warm', 'button_disabled', bevel(32, 20, S1, S1, S0, mix(F1, S0, .6)), 4)
    put('warm', 'tab', bevel(32, 18, G0, F2, F0, mix(F1, X, .3)), 4)
    put('warm', 'tab_hover', bevel(32, 18, G2, F3, F0, F2), 4)
    put('warm', 'tab_selected', bevel(32, 18, G3, B2, B0, B1, corner=G4), 4)
    put('warm', 'medal_known', octagon(24, 7, c('6fc444'), c('b4f07a'), c('3c7a26'), c('1f3a22'), c('2b4c2c')))
    put('warm', 'medal_open', octagon(24, 7, G1, G2, G0, c('33281d'), c('413325')))
    put('warm', 'medal_locked', octagon(24, 7, S2, c('9c958d'), S1, S0, c('363130')))
    put('warm', 'medal_selected', glow(24, 7, G4, G3))
    put('warm', 'bar', bevel(32, 7, G1, X, X, X), 3)
    o = Img(16, 3)
    for y, col in enumerate((L2, L1, L0)):
        o.rect(0, y, 16, 1, col)
    put('warm', 'bar_fill', o, 1)
    put('warm', 'field', bevel(32, 18, G1, X, F1, mix(F0, X, .5)), 4)
    put('warm', 'field_focused', bevel(32, 18, G3, X, F1, mix(F0, X, .5), corner=G4), 4)
    put('warm', 'feather', Img(11, 11).art(0, 0, FEATHER, {'k': K, 'w': c('f4f0e2'), 'g': c('bdb6a0')}))
    put('warm', 'lens', Img(9, 9).art(0, 0, LENS, {'k': K, 'b': G2, 't': T1, 'a': T3}))
    put('warm', 'book', Img(11, 8).art(0, 0, BOOK, {'k': K, 'w': c('f3e6c0'), 'g': c('a88f5c'), 'b': c('8c3433')}))
    put('warm', 'lock', Img(8, 10).art(0, 0, LOCK, {'k': K, 'g': G1, '4': G4, '3': G3, '2': G1}))
    put('warm', 'question', Img(8, 10).art(0, 0, QUESTION, {'k': K, 'q': G3}))
    put('warm', 'gem', Img(9, 9).art(0, 0, ['....k....', '...kgk...', '..kgtgk..', '.kgtwtgk.', 'kgtwtttgk', '.kgtttgk.', '..kgtgk..', '...kgk...', '....k....'],
                                     {'k': K, 'g': G2, 't': T1, 'w': T3}))
    o = Img(16, 3)
    for y, col in enumerate((K, G1, X)):
        o.rect(0, y, 16, 1, col)
    put('warm', 'line', o, 1)
    put('warm', 'track', bevel(6, 16, F0, X, X, X, outline=X), 2)
    put('warm', 'thumb', bevel(6, 16, G2, G4, G1, G2), 2)
    for n, rows in STAGE.items():
        put('warm', f'stage_{n}', Img(16, 16).art(0, 0, rows, STAGE_PAL))
    for n, rows in EMBLEM.items():
        put('warm', f'emblem_{n}', Img(21, 21).art(0, 0, rows, EMBLEM_PAL))
        put('warm', f'banner_{n}', banner(rows))
    put('warm', 'scene', tree())


# ------------------------------------------------------------------ технический вид

def tech_box(w, h, edge, fill, corner=None):
    o = Img(w, h)
    for y in range(h):
        for x in range(w):
            d = min(x, y, w - 1 - x, h - 1 - y)
            o.p[y][x] = edge if d == 0 else fill(x, y) if callable(fill) else fill
    if corner:
        for sx in (0, 1):
            for sy in (0, 1):
                for k in range(3):
                    o.set((w - 1) * sx + (-k if sx else k), (h - 1) * sy, corner)
                    o.set((w - 1) * sx, (h - 1) * sy + (-k if sy else k), corner)
    return o


def mono(img, lines=False):
    """Тот же рисунок голограммой: яркость → бирюза."""
    o = Img(img.w, img.h)
    for y in range(img.h):
        for x in range(img.w):
            q = img.p[y][x]
            if not q[3]:
                continue
            col = mix(Q0, Q4, min(1, (q[0] * .3 + q[1] * .59 + q[2] * .11) / 255 * 1.35))
            o.p[y][x] = mix(col, Q0, .35) if lines and y % 2 else col
    return o


def tech(src):
    def screen(x, y):
        return mix(Q1, Q0, .5) if y % 2 else Q1
    o = Img(256, 220)
    for y in range(220):
        for x in range(256):
            # корпус — как в исходной картинке; экран пустой, содержимое рисует код
            o.p[y][x] = src.get(x, y) if min(x, y, 255 - x, 219 - y) < 11 else screen(x, y)
    put('tech', 'frame', o, 24)
    put('tech', 'plaque', tech_box(48, 24, Q3, screen, Q4), 6)
    put('tech', 'panel', tech_box(60, 60, mix(Q3, Q2, .4), lambda x, y: mix(Q0, Q1, .35) if y % 2 else Q0, Q4), 6)
    put('tech', 'slot', tech_box(18, 18, Q2, Q0), 3)
    put('tech', 'button', tech_box(32, 20, Q3, Q2), 4)
    put('tech', 'button_hover', tech_box(32, 20, Q4, mix(Q2, Q3, .4), T3), 4)
    put('tech', 'button_pressed', tech_box(32, 20, Q4, Q3), 4)
    put('tech', 'button_disabled', tech_box(32, 20, Q2, Q1), 4)
    put('tech', 'tab', tech_box(32, 18, Q2, Q1), 4)
    put('tech', 'tab_hover', tech_box(32, 18, Q3, Q2), 4)
    put('tech', 'tab_selected', tech_box(32, 18, Q4, mix(Q2, Q3, .35), T3), 4)
    put('tech', 'medal_known', octagon(24, 7, Q3, Q4, Q3, Q1, Q2))
    put('tech', 'medal_open', octagon(24, 7, Q2, Q3, Q2, Q0, Q1))
    put('tech', 'medal_locked', octagon(24, 7, c('2a3b40'), c('3c5157'), c('1d2a2e'), Q0, Q0))
    put('tech', 'medal_selected', glow(24, 7, T3, Q4))
    put('tech', 'bar', tech_box(32, 7, Q3, Q0), 2)
    o = Img(16, 3)
    for x in range(16):
        o.rect(x, 0, 1, 3, Q4 if x % 4 else Q3)
    put('tech', 'bar_fill', o, 1)
    put('tech', 'field', tech_box(32, 18, Q3, Q0), 4)
    put('tech', 'field_focused', tech_box(32, 18, Q4, Q0, T3), 4)
    put('tech', 'feather', Img(11, 11).art(0, 0, FEATHER, {'w': Q4, 'g': Q3}))
    put('tech', 'lens', Img(9, 9).art(0, 0, LENS, {'b': Q4, 't': Q1, 'a': Q3}))
    put('tech', 'book', Img(11, 8).art(0, 0, BOOK, {'w': Q4, 'g': Q2, 'b': Q3}))
    put('tech', 'lock', Img(8, 10).art(0, 0, LOCK, {'k': Q0, 'g': Q3, '4': Q4, '3': Q3, '2': Q3}))
    put('tech', 'question', Img(8, 10).art(0, 0, QUESTION, {'k': Q0, 'q': Q4}))
    put('tech', 'gem', Img(9, 9).art(0, 0, ['....t....', '...t.t...', '..t...t..', '.t..t..t.', 't..ttt..t', '.t..t..t.', '..t...t..', '...t.t...', '....t....'], {'t': Q4}))
    o = Img(16, 3)
    o.rect(0, 1, 16, 1, Q3)
    put('tech', 'line', o, 1)
    put('tech', 'track', tech_box(6, 16, Q2, Q0), 2)
    put('tech', 'thumb', tech_box(6, 16, Q4, Q3), 2)
    for n, rows in STAGE.items():
        put('tech', f'stage_{n}', mono(Img(16, 16).art(0, 0, rows, STAGE_PAL)))
    for n, rows in EMBLEM.items():
        put('tech', f'emblem_{n}', mono(Img(21, 21).art(0, 0, rows, EMBLEM_PAL)))
        put('tech', f'banner_{n}', mono(banner(rows), lines=True))
    put('tech', 'scene', mono(SPR['warm', 'scene'][0], lines=True))


# ------------------------------------------------------------------ предмет

ITEM_WARM = ['................', '..kkkkkkkkkkkk..', '.kYGkWwwwwwkGYk.', '.kGkwwwwwwwwkGk.', '.kkkkkkkkkkkkkk.', '.kwkffffffffkwk.', '.kwkffffLLffkwk.',
             '.kwkfLLfLlLfkwk.', '.kwkfLlLLlLfkwk.', '.kwkffLllLffkwk.', '.kwkfffllfffkwk.', '.kwkfffldfffkwk.', '.kkkkkkkkkkkkkk.', '.kGkwwwTtwwwkGk.',
             '.kYGkwwkkwwkGYk.', '..kkkkkkkkkkkk..']
ITEM_TECH = ['................', '..kkkkkkkkkkkk..', '.kMmmmmmmmmmmsk.', '.kmkkkkkkkkkksk.', '.kmkqqqqqqqqksk.', '.kmkqCCCqqCqksk.', '.kmkqqqqqqqqksk.',
             '.kmkqCqCCCCqksk.', '.kmkqqqqqqqqksk.', '.kmkqCqCCCqqksk.', '.kmkqqqqqqqqksk.', '.kmkqCqCCqqqksk.', '.kmkqqqqqqqqksk.', '.kmkkkkkkkkkksk.',
             '.kmsssssCCssssk.', '..kkkkkkkkkkkk..']


def items():
    pal = {'k': K, 'Y': G3, 'G': G2, 'w': W2, 'W': W3, 'f': F2, 'L': L2, 'l': L1, 'd': L0, 'T': T2, 't': T1}
    return (Img(16, 16).art(0, 0, ITEM_WARM, pal),
            Img(16, 16).art(0, 0, ITEM_TECH, {'k': K, 'M': c('d7dde2'), 'm': c('a9b2ba'), 's': c('78828b'), 'q': Q1, 'C': Q4}))


# ------------------------------------------------------------------ сборка

def nine(img, b, w, h):
    """Растянуть nine_slice повтором — как это делает игра. Для контактного листа и кадров."""
    def src(i, n, size):
        if i < b:
            return i
        if i >= n - b:
            return size - (n - i)
        return b + (i - b) % (size - 2 * b)
    o = Img(w, h)
    for y in range(h):
        sy = src(y, h, img.h)
        for x in range(w):
            o.p[y][x] = img.p[sy][src(x, w, img.w)]
    return o


def crack_frames():
    """«Маска спадает»: 1–3 — трещины поверх тёплого вида, 4–6 — осколки поверх технического."""
    w, h, rnd = 256, 224, random.Random(13)
    cx, cy, pts = 150, 96, []
    for ring, n in ((10, 5), (34, 9), (66, 12), (104, 15), (150, 16)):
        for i in range(n):
            a = (i + rnd.random() * .7) / n * math.tau
            pts.append((cx + math.cos(a) * ring * (.8 + rnd.random() * .4), cy + math.sin(a) * ring * (.75 + rnd.random() * .35)))
    near = [[None] * w for _ in range(h)]
    for y in range(h):
        for x in range(w):
            best, second, idx = 1e9, 1e9, 0
            for i, (px, py) in enumerate(pts):
                d = (px - x) ** 2 + (py - y) ** 2
                if d < best:
                    second, best, idx = best, d, i
                elif d < second:
                    second = d
            near[y][x] = (idx, math.sqrt(second) - math.sqrt(best), math.hypot(x - cx, y - cy))
    frames = []
    for radius in (38, 88, 190):
        o = Img(w, h)
        for y in range(h):
            for x in range(w):
                _, edge, dist = near[y][x]
                if dist > radius + edge * 3:
                    continue
                if edge < 1.3:
                    o.p[y][x] = X if dist > radius * .55 else T3
                elif edge < 2.6:
                    o.p[y][x] = (*Q4[:3], 190 if dist < radius * .6 else 110)
                elif edge < 5 and dist < radius * .5:
                    o.p[y][x] = (*Q4[:3], 50)
        frames.append(o)
    warm_img = nine(*SPR['warm', 'frame'], w, h)
    order = sorted(range(len(pts)), key=lambda i: math.hypot(pts[i][0] - cx, pts[i][1] - cy) + rnd.random() * 34)
    for part in (.25, .55, .85):
        gone = set(order[:int(len(order) * part)])
        o = Img(w, h)
        for y in range(h):
            for x in range(w):
                i, edge, _ = near[y][x]
                if i not in gone:
                    o.p[y][x] = Q4 if edge < 1.2 else X if edge < 2.4 else warm_img.p[y][x]
        frames.append(o)
    return frames


def preview(frames, item_imgs):
    o = Img(560, 640, c('2b2b2b'))
    for col, theme in ((8, 'warm'), (300, 'tech')):
        def s(n):
            return SPR[theme, n]
        o.paste(nine(*s('frame'), 250, 150), col, 8)
        o.paste(nine(*s('plaque'), 110, 22), col + 70, 2)
        o.paste(nine(*s('panel'), 100, 84), col + 20, 32)
        o.paste(s('scene')[0], col + 34, 42)
        for i, b in enumerate(('button', 'button_hover', 'button_pressed', 'button_disabled')):
            o.paste(nine(*s(b), 50, 18), col + 126 + i % 2 * 52, 34 + i // 2 * 20)
        for i, b in enumerate(('tab', 'tab_hover', 'tab_selected')):
            o.paste(nine(*s(b), 33, 16), col + 126 + i * 35, 76)
        o.paste(nine(*s('field'), 102, 16), col + 126, 95)
        o.paste(s('feather')[0], col + 130, 97)
        o.paste(nine(*s('bar'), 102, 7), col + 126, 114)
        o.paste(nine(*s('bar_fill'), 60, 3), col + 128, 116)
        o.paste(nine(*s('line'), 210, 3), col + 20, 126)
        o.paste(s('gem')[0], col + 120, 123)
        y = 166
        for i, b in enumerate(('medal_known', 'medal_open', 'medal_locked')):
            o.paste(s(b)[0], col + i * 30, y)
        o.paste(s('question')[0], col + 38, y + 7)
        o.paste(s('lock')[0], col + 68, y + 7)
        o.paste(s('medal_known')[0], col + 90, y)
        o.paste(s('medal_selected')[0], col + 90, y)
        for i, b in enumerate(('slot', 'lens', 'book', 'gem')):
            o.paste(s(b)[0], col + 124 + i * 22, y + 4)
        for i in range(1, 6):
            o.paste(s(f'stage_{i}')[0].scale(2), col + (i - 1) * 38, y + 32)
    for i, rows in enumerate(EMBLEM.values()):
        o.paste(banner(rows).scale(2), 8 + i * 74, 234)
    for i, im in enumerate(item_imgs):
        o.paste(im.scale(4), 240 + i * 74, 246)
    for n in range(1, 4):
        o.paste(SPR['tech', f'emblem_{n}'][0].scale(2), 400 + (n - 1) * 48, 256)
    back_w, back_t = nine(*SPR['warm', 'frame'], 256, 224), nine(*SPR['tech', 'frame'], 256, 224)
    for i, f in enumerate(frames):
        full = Img(256, 224)
        full.paste(back_w if i < 3 else back_t, 0, 0)
        full.paste(f, 0, 0)
        small = Img(168, 147)
        for y in range(147):
            for x in range(168):
                small.p[y][x] = full.p[y * 224 // 147][x * 256 // 168]
        o.paste(small, 8 + i % 3 * 184, 334 + i // 3 * 152)
    return o


def main():
    warm()
    tech(load(TECH_SRC))
    for (theme, name), (img, border) in SPR.items():
        p = os.path.join(TEX, 'gui/sprites/tablet', theme, name + '.png')
        img.save(p)
        if border:
            with open(p + '.mcmeta', 'w', encoding='utf8', newline='\n') as f:
                json.dump({'gui': {'scaling': {'type': 'nine_slice', 'width': img.w, 'height': img.h, 'border': border}}}, f)
    frames = crack_frames()
    for i, f in enumerate(frames, 1):
        f.save(os.path.join(TEX, f'gui/tablet/mask_{i}.png'))
    a, b = items()
    a.save(os.path.join(TEX, 'item/tablet.png'))
    b.save(os.path.join(TEX, 'item/tablet_tech.png'))
    preview(frames, (a, b)).scale(2).save(os.path.join(ROOT, 'art/tablet/preview.png'))
    for (theme, name), (img, border) in SPR.items():
        for y, row in enumerate(img.p):
            assert len(row) == img.w, (theme, name, y)
    print('спрайтов', len(SPR), 'кадров', len(frames))


main()
