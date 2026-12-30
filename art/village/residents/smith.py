"""Кузнец-енот (заметка 37): скин целиком, портрет для окна разговора и лист-предмет. Своё, без чужих картинок.

Раскладка та же, что у лис (skins-batyr/beasts.py): ухо 3x2x1 с (0,0), светлый верх уха 1x1x1 с (0,4), мордочка 3x2x2 с (24,0), хвост с (56,16),
(56,20), (56,24) — полосы поперёк; живые глаза с (56,0). Запуск: python smith.py
"""
import os, random, sys
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, 'skins-batyr'))
from pngio import read, write
from beasts import CLEAR, WEAVE, box, eyes, hexc, rect, tex, tone

TEX = os.path.join(HERE, '..', '..', '..', 'src', 'main', 'resources', 'assets', 'vivacore', 'textures')
G, GL, GD, K, W, N = (hexc(c) for c in ('#7d7a78', '#969290', '#5f5b5a', '#2b2726', '#e9e2d6', '#161313'))


def fur(c, x, y, seed=0):
    """Мех клочками: разброс оттенков сильнее, чем у ткани, и редкие тёмные и светлые волоски."""
    n = ((x * 73856093) ^ (y * 19349663) ^ (seed * 83492791)) & 0xffff
    k = 1 + ((n % 15) - 7) * 0.014
    if n % 11 == 0: k *= 0.86
    if n % 13 == 0: k *= 1.12
    return tone(c, k)


FACE = ['GGLGGLGG', 'GLGKKGLG', 'WWGKKGWW', 'KWWKKWWK', 'KKKKKKKK', 'KKKKKKKK', 'WWKWWKWW', 'GWWWWWWG']
CODE = {'G': G, 'L': GL, 'D': GD, 'K': K, 'W': W}


def skin():
    px = [[CLEAR] * 64 for _ in range(64)]
    for y in range(8):
        for x in range(8):
            px[8 + y][8 + x] = fur(CODE[FACE[y][x]], x, y, 1)
            px[y][8 + x] = fur(GL if (x + y) % 5 == 0 else G, x, y, 2)      # макушка
            px[y][16 + x] = fur(W if 1 < x < 6 else G, x, y, 3)              # под подбородком
            px[8 + y][24 + x] = fur(GD if y > 5 else G, x, y, 4)             # затылок
            for u, near in ((0, 7 - x), (16, x)):                            # щёки: маска заходит за глаза, под ней светлая полоса
                c = K if 4 <= y <= 5 and near < 3 else W if y in (3, 6) and near < 4 else G
                px[8 + y][u + x] = fur(c, x, y, 5 + u)
    eyes(px, '#2b2726', '#b9772a')
    rect(px, 0, 0, 8, 8, CLEAR)
    box(px, 0, 0, 3, 2, 1, lambda f, x, y, w, h: K if f == 'front' and x == 1 and y == 1 else GD if f == 'back' else G)
    rect(px, 0, 4, 4, 6, W)
    rect(px, 24, 0, 40, 8, CLEAR)
    box(px, 24, 0, 3, 2, 2, lambda f, x, y, w, h: N if f == 'front' and y == 0 and x == 1 else K if f == 'top' and x == 1 else W)
    rect(px, 56, 16, 64, 32, CLEAR)
    for v, d in ((16, 3), (20, 3)):                                          # звенья 1x1x3: тёмное кольцо, два серых
        box(px, 56, v, 1, 1, d, lambda f, x, y, w, h: None)
        for y in range(4):
            for x in range(8): px[v + y][56 + x] = fur(K if (y if y < 3 and 3 <= x < 5 else x % 4) == 1 else G, x, y, v)
    rect(px, 56, 24, 64, 27, K)
    # тело, лапы, ноги: мех; кисти и ступни чёрные — у енота так и есть
    box(px, 16, 16, 8, 12, 4, lambda f, x, y, w, h: fur(W if f == 'front' and 1 < x < 6 else G, x, y, 20))
    for u, v, s in ((40, 16, 21), (32, 48, 22)):
        box(px, u, v, 4, 12, 4, lambda f, x, y, w, h, s=s: fur(K if f == 'bottom' or f != 'top' and y > 8 else GD if f != 'top' and y > 6 else G, x, y, s))
    for u, v, s in ((0, 16, 23), (16, 48, 24)):
        box(px, u, v, 4, 12, 4, lambda f, x, y, w, h, s=s: fur(K if f == 'bottom' or f != 'top' and y > 9 else G, x, y, s))
    # одежда на внешнем слое: рубаха с закатанными рукавами, кожаный фартук с подпалинами, штаны
    L, Ld, A, Ad, S, P, Pd, Bk = (hexc(c) for c in ('#b9ab8c', '#978a6c', '#7a4c2a', '#5a361d', '#3a2413', '#454b58', '#363b46', '#c8a24a'))
    WEAVE.update({P[:3]: 'denim', Pd[:3]: 'denim'})
    burn = {(2, 6), (5, 9), (1, 10), (6, 4)}

    def body(f, x, y, w, h):
        if f == 'bottom': return None
        if f == 'top': return A if x in (1, 6) else L
        if y == 8: return Bk if f == 'front' and x in (3, 4) else S           # пояс с пряжкой
        if f == 'front':
            if (x, y) in burn: return S                                       # искры прожгли
            if y < 3: return A if x in (1, 6) else Ld if (x, y) == (3, 1) else L
            return Ad if x in (0, 7) else A
        if f == 'back': return A if x == y or x == 7 - y else L if y < 9 else P
        return L if y < 9 else P

    arm = lambda f, x, y, w, h: None if f == 'bottom' or y > 4 else Ld if y in (3, 4) else L
    leg = lambda side: lambda f, x, y, w, h: None if f == 'bottom' or y > 9 else (
        Ad if y == 4 else A) if f == 'front' and y < 5 else Pd if y == 9 else P  # фартук спускается на ноги
    box(px, 16, 32, 8, 12, 4, lambda f, x, y, w, h: tex(body(f, x, y, w, h), f, x, y, w, h, 1))
    for u, v, s in ((40, 32, 2), (48, 48, 3)): box(px, u, v, 4, 12, 4, lambda f, x, y, w, h, s=s: tex(arm(f, x, y, w, h), f, x, y, w, h, s))
    for u, v, s in ((0, 32, 4), (0, 48, 5)): box(px, u, v, 4, 12, 4, lambda f, x, y, w, h, s=s: tex(leg(s)(f, x, y, w, h), f, x, y, w, h, s))
    return px


def portrait(px, size):
    """Голова и плечи спереди из самого скина, клетка на клетку: 16x16, увеличено без размытия."""
    a = [[None] * 16 for _ in range(16)]
    glow = lambda x, y: tone(hexc('#6a3a1c'), 1.25 - 0.05 * abs(x - 7.5) - 0.045 * abs(y - 9))  # отсвет горна
    for y in range(16):
        for x in range(16): a[y][x] = glow(x, y)
    for y in range(8):
        for x in range(8): a[4 + y][4 + x] = px[8 + y][8 + x]
    for s in (3, 10):                                                        # уши
        for y in range(2):
            for x in range(3): a[2 + y][s + x] = px[1 + y][1 + x]
        a[1][s + 1] = W
    for white, iris in ((5, 6), (10, 9)): a[8][white] = hexc('#f2efe8'); a[8][iris] = hexc('#b9772a')  # глаза
    for y in range(2):
        for x in range(3): a[10 + y][6 + x + (x > 1)] = px[2 + y][26 + x]     # мордочка
    a[10][7] = a[10][8] = N
    a[11][7] = a[11][8] = W
    for y in range(4):
        for x in range(12):
            c = px[36 + y][44 + (x - 9) % 4] if x > 9 or x < 2 else px[36 + y][20 + x - 2]
            a[12 + y][2 + x] = c if c[3] else G
    k = size // 16
    return [[a[y // k][x // k] for x in range(size)] for y in range(size)]


def sheet():
    """Лист 16x16: бумага со строчками, загнутый угол, мокрое пятно и след лапы."""
    rnd = random.Random(7)
    P, E, I, Wt = hexc('#e8dcb8'), hexc('#a08a5c'), hexc('#6b5a44'), hexc('#a9b4ae')
    a = [[CLEAR] * 16 for _ in range(16)]
    for y in range(1, 15):
        for x in range(3, 13):
            if x + (14 - y) > 23: continue
            edge = y in (1, 14) or x in (3, 12)
            a[y][x] = tone(E if edge else P, 0.95 + rnd.random() * 0.1)
    for y in (3, 5, 7, 9, 11):
        for x in range(5, 11 if y != 11 else 8): a[y][x] = I if (x * 7 + y) % 6 else P
    for x, y in ((9, 11), (10, 11), (9, 12), (10, 12), (11, 12), (10, 13), (8, 12), (10, 10)): a[y][x] = Wt
    for x, y in ((9, 10), (11, 10), (11, 11)): a[y][x] = tone(Wt, 0.8)
    return a


if __name__ == '__main__':
    px = skin()
    write(os.path.join(TEX, 'entity', 'resident', 'smith.png'), px)
    os.makedirs(os.path.join(TEX, 'gui', 'resident', 'small'), exist_ok=True)
    write(os.path.join(TEX, 'gui', 'resident', 'smith.png'), portrait(px, 192))
    write(os.path.join(TEX, 'gui', 'resident', 'small', 'smith.png'), portrait(px, 64))
    write(os.path.join(TEX, 'item', 'smith_sheet.png'), sheet())
    if len(sys.argv) > 1:  # просмотр крупно
        big = lambda im, k: [[im[y // k][x // k] for x in range(len(im[0]) * k)] for y in range(len(im) * k)]
        write(os.path.join(sys.argv[1], 'smith_skin_big.png'), big(px, 10))
        write(os.path.join(sys.argv[1], 'smith_face_big.png'), portrait(px, 384))
        write(os.path.join(sys.argv[1], 'smith_sheet_big.png'), big(sheet(), 20))
