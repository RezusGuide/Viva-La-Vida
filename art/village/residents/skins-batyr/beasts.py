"""Лисы и кролик из скинов Батыра (Р5): стереть нарисованные глаза, уши и рот, дорисовать одежду, образцы для живых глаз, ушей, мордочки, хвоста.

Уши, мордочка и хвост — детали модели (client/ResidentHuman), их цвета — в свободных клетках скина:
  лиса:   ухо 3x3x1 с (0,0)-(8,4), посередине передней грани светлая полоска; кончик уха 1x1x1 с (0,4)-(4,6);
          мордочка 3x2x2 с (24,0)-(34,4), передняя грань (26,2)-(29,4), нос сверху посередине;
          хвост: два звена 1x1x3 с (56,16) и (56,20), кончик с (56,24) — в модели увеличены.
  кролик: ухо 2x6x1 с (0,0)-(6,7), передняя грань (1,1)-(3,7) — розовая; мордочка 3x2x1 с (24,0)-(32,3); хвост-помпон с (56,16).
Одежда — на внешнем слое тела, рук и ног: мех под ней остаётся, кисти и ступни видно.
python beasts.py <папка входа> <папка выхода>
"""
import os, sys
from pngio import read, write

CLEAR = (0, 0, 0, 0)


def hexc(h):
    h = h.lstrip('#')
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), 255)


def rect(px, x0, y0, x1, y1, c):
    for y in range(y0, y1):
        for x in range(x0, x1): px[y][x] = c


def box(px, u, v, w, h, d, paint):
    """Раскрасить грани коробки по раскладке Minecraft: paint(грань, x, y, ширина, высота) -> цвет или None (не трогать)."""
    faces = {'top': (u + d, v, w, d), 'bottom': (u + d + w, v, w, d), 'right': (u, v + d, d, h), 'front': (u + d, v + d, w, h),
             'left': (u + d + w, v + d, d, h), 'back': (u + 2 * d + w, v + d, w, h)}
    for name, (fx, fy, fw, fh) in faces.items():
        for y in range(fh):
            for x in range(fw):
                c = paint(name, x, y, fw, fh)
                if c is not None: px[fy + y][fx + x] = c


WEAVE = {}  # цвет ткани -> рисунок: denim, knit, canvas; что не записано — canvas


def tone(c, k):
    return tuple(max(0, min(255, round(v * k))) for v in c[:3]) + (255,)


def tex(c, f, x, y, w, h, seed):
    """Фактура ткани: разброс оттенков, рисунок плетения, тень по краям и снизу, светлый край сверху, боковые грани темнее."""
    if c is None: return None
    n = ((x * 73856093) ^ (y * 19349663) ^ (seed * 83492791) ^ (len(f) * 2654435761)) & 0xffff
    k = 1 + ((n % 13) - 6) * 0.012  # ±7 %
    kind = WEAVE.get(c[:3], 'canvas')
    if kind == 'denim':
        k *= 0.9 if (x + y) % 3 == 0 else 1.05 if (x + y) % 3 == 1 and n % 3 == 0 else 1
    elif kind == 'knit':
        k *= 1.07 if (y % 2 == 0) == (x % 2 == 0) else 0.94  # петли «ёлочкой»
    elif (x * 3 + y * 5 + seed) % 7 == 0:
        k *= 0.93  # мелкое плетение
    if f in ('right', 'left'): k *= 0.92
    if f == 'back': k *= 0.95
    if f in ('front', 'back', 'right', 'left'):
        if y == 0: k *= 1.07
        if y == h - 1: k *= 0.86
        if f in ('front', 'back') and (x == 0 or x == w - 1): k *= 0.92
    return tone(c, k)


def slim(px):
    return px[20][54][3] == 0 or px[20][55][3] == 0  # у тонкой руки клетки 54–55 в строке 20 пустые


def limbs(px, arm, leg, body):
    """Внешний слой: тело (16,32), руки (40,32) и (48,48), ноги (0,32) и (0,48). arm/leg/body — paint-функции; None — пусто."""
    a = 3 if slim(px) else 4
    rect(px, 0, 32, 64, 48, CLEAR)
    rect(px, 0, 48, 16, 64, CLEAR)
    rect(px, 48, 48, 64, 64, CLEAR)
    box(px, 16, 32, 8, 12, 4, lambda f, x, y, w, h: tex(body(f, x, y, w, h), f, x, y, w, h, 1))
    for u, v, side, seed in ((40, 32, 'r', 2), (48, 48, 'l', 3)):
        box(px, u, v, a, 12, 4, lambda f, x, y, w, h, side=side, seed=seed: tex(arm(f, x, y, w, h, side), f, x, y, w, h, seed))
    for u, v, side, seed in ((0, 32, 'r', 4), (0, 48, 'l', 5)):
        box(px, u, v, 4, 12, 4, lambda f, x, y, w, h, side=side, seed=seed: tex(leg(f, x, y, w, h, side), f, x, y, w, h, seed))


def clean_head(px, front, fixes):
    rect(px, 32, 0, 56, 8, CLEAR)  # второй слой головы: там уши и глаза
    rect(px, 32, 8, 64, 16, CLEAR)
    fur = lambda c, x, y: tone(hexc(c), 1 + ((((x * 7919) ^ (y * 104729)) % 9) - 4) * 0.012)  # мех не ровный: ±5 %
    for y, row in enumerate(front):
        for x, c in enumerate(row): px[8 + y][8 + x] = fur(c, 8 + x, 8 + y)
    for (x, y), c in fixes.items(): px[y][x] = fur(c, x, y)


def eyes(px, skin, iris):
    rect(px, 56, 0, 64, 8, CLEAR)
    rect(px, 56, 0, 60, 1, (242, 239, 232, 255))
    rect(px, 56, 1, 60, 2, hexc(skin))
    rect(px, 60, 0, 62, 1, hexc(iris))


def fox(px, fur, light, tip, nose, iris):
    eyes(px, fur, iris)
    F, L, T, N = hexc(fur), hexc(light), hexc(tip), hexc(nose)
    rect(px, 0, 0, 8, 8, CLEAR)
    rect(px, 0, 0, 8, 4, F)
    rect(px, 2, 2, 3, 4, L)  # ухо изнутри — светлая полоска
    rect(px, 0, 4, 4, 6, T)
    rect(px, 24, 0, 40, 8, CLEAR)
    box(px, 24, 0, 3, 2, 2, lambda f, x, y, w, h: N if f == 'front' and y == 0 and x == 1 else
        F if f == 'top' or f in ('right', 'left') and y == 0 else L)
    rect(px, 56, 16, 64, 32, CLEAR)
    rect(px, 56, 16, 64, 24, F)
    rect(px, 56, 24, 64, 27, L)


def rabbit(px, fur, inner, nose, iris):
    eyes(px, fur, iris)
    F, I, N = hexc(fur), hexc(inner), hexc(nose)
    rect(px, 0, 0, 8, 8, CLEAR)
    box(px, 0, 0, 2, 6, 1, lambda f, x, y, w, h: I if f == 'front' and y > 0 else F)
    rect(px, 24, 0, 40, 8, CLEAR)
    box(px, 24, 0, 3, 2, 1, lambda f, x, y, w, h: N if f == 'front' and y == 0 and x == 1 else F)
    rect(px, 56, 16, 64, 32, CLEAR)
    rect(px, 56, 16, 64, 24, F)


def trail(px):
    """Тропка, рыжая лиса: дорожная куртка, ремень сумки через плечо, штаны; хвост — рыжий с белым кончиком."""
    clean_head(px, [
        'dc7a4b dc7a4b dc7a4b dc7a4b dc7a4b dc7a4b dc7a4b dc7a4b'.split(),
        'dc7a4b dc7a4b dc7a4b dc7a4b dc7a4b dc7a4b dc7a4b dc7a4b'.split(),
        'dc7a4b dc7a4b dc7a4b dc7a4b dc7a4b dc7a4b dc7a4b dc7a4b'.split(),
        'dc7a4b dc7a4b da8963 da8963 da8963 da8963 dc7a4b dc7a4b'.split(),
        'dc7a4b dc7a4b dc7a4b dc7a4b dc7a4b dc7a4b dc7a4b dc7a4b'.split(),
        'dc7a4b dc7a4b dc7a4b dc7a4b dc7a4b dc7a4b dc7a4b dc7a4b'.split(),
        'd36d44 f5ddcf f5ddcf f5ddcf f5ddcf f5ddcf f5ddcf d36d44'.split(),
        'f5ddcf faebdf faebdf faebdf faebdf faebdf faebdf f5ddcf'.split()],
        {(8 + x, 7): 'dc7a4b' for x in (0, 1, 6, 7)} | {(7, 8 + y): 'dc7a4b' for y in range(3)} | {(16, 8 + y): 'dc7a4b' for y in range(3)})
    J, D, S, P = hexc('#4f6b3a'), hexc('#3a5129'), hexc('#7a5230'), hexc('#4b3c30')
    WEAVE.update({P[:3]: 'denim'})  # плотные штаны — тот же косой рубчик

    def body(f, x, y, w, h):
        if f == 'bottom': return None
        if f == 'top': return J
        if f == 'front' and x == y - 1 or f == 'back' and x == w - y: return S  # ремень сумки наискось
        if y == 8: return hexc('#5a3a1e')  # пояс
        if f == 'front' and x in (3, 4) and y < 8: return D  # застёжка
        return J if y < 11 else D

    lap = lambda f, x, y, w, h, s: None if f == 'bottom' or y > 7 else (D if y == 7 else J)
    leg = lambda f, x, y, w, h, s: None if f == 'bottom' or y > 9 else (P if f != 'top' else P)
    limbs(px, lap, leg, body)
    fox(px, '#dc7a4b', '#f5ddcf', '#3a2926', '#2a1d1b', '#6b3b16')
    return px


def dawn(px):
    """Зорька, розовая лиса: жёлтая вязаная кофта с пуговицами, бирюзовый шарф, синяя юбка."""
    clean_head(px, [
        'f4a5a1 f4a5a1 f4a5a1 f4a5a1 f4a5a1 f4a5a1 f4a5a1 f4a5a1'.split(),
        'f4a5a1 f4a5a1 f4a5a1 f4a5a1 f4a5a1 f4a5a1 f4a5a1 f4a5a1'.split(),
        'f4a5a1 f4a5a1 f4a5a1 f7a8a1 f7a8a1 f4a5a1 f4a5a1 f4a5a1'.split(),
        'f9ada1 f9ada1 f9b0a1 f7a8a1 f7a8a1 f9b5a1 f9ada1 f9ada1'.split(),
        'f9ada1 f9b0a1 f9b0a1 f9b0a1 f9b0a1 f9b0a1 f9b5a1 f9ada1'.split(),
        'f9b5a1 f4b5e8 f9b0a1 f9aaa1 f9aaa1 f9b0a1 f4b5e8 f9b5a1'.split(),
        'e8e0d9 e8e0d9 ebe3dc f4a5a1 f4a5a1 ebe3dc e8e0d9 e8e0d9'.split(),
        'e8e0d9 ebe3dc ebe3dc ebe3dc ebe3dc ebe3dc ebe3dc e8e0d9'.split()], {})
    K, Kd, B, Sc, Sk = hexc('#d9a441'), hexc('#b8862f'), hexc('#7a4a20'), hexc('#3f8f8a'), hexc('#3b4a6b')
    WEAVE.update({K[:3]: 'knit', Kd[:3]: 'knit', Sc[:3]: 'knit'})

    def body(f, x, y, w, h):
        if f == 'bottom': return None
        if f == 'top' or y < 2: return Sc  # шарф
        if f == 'front' and y == 2 and x in (5, 6): return Sc  # конец шарфа
        if f == 'front' and y == 3 and x == 6: return Sc
        if y >= 10: return Sk  # юбка
        if f == 'front' and x == 4 and y in (4, 6, 8): return B  # пуговицы
        if f == 'front' and x == 3: return Kd
        return K  # вязка — рисунок петель даёт фактура

    arm = lambda f, x, y, w, h, s: None if f == 'bottom' or y > 9 else (Kd if y == 9 else K)
    leg = lambda f, x, y, w, h, s: None if f == 'bottom' or y > 4 else (hexc('#2f3b56') if y == 4 else Sk)
    limbs(px, arm, leg, body)
    fox(px, '#f4a5a1', '#f1e9e2', '#d98a86', '#5a2a2a', '#6a3a8a')
    return px


def clover(px):
    """Клевер, кролик-огородник: зелёная рубашка с коротким рукавом, джинсовый комбинезон с лямками и морковкой в кармане."""
    W = 'f9f4f3'
    clean_head(px, [[W] * 8 for _ in range(6)] + ['f9f4f3 f9f4f3 efe6e1 efe6e1 efe6e1 efe6e1 f9f4f3 f9f4f3'.split(), ['efe6e1'] * 8],
               {(8 + x, y): W for x in range(8) for y in range(4)} | {(24 + x, 8 + y): W for x in range(8) for y in range(5)}
               | {(0, 8 + y): W for y in range(5)} | {(23, 8 + y): W for y in range(5)})
    Sh, Shd, Dn, Dd, Bt, Cr, Gr = (hexc(c) for c in ('#8fb36a', '#6f9150', '#4a6a8f', '#3a5574', '#d8c070', '#e07a2a', '#4f8a3a'))
    WEAVE.update({Dn[:3]: 'denim', Dd[:3]: 'denim'})

    def body(f, x, y, w, h):
        if f == 'bottom': return None
        if f == 'top': return Sh if x not in (1, 6) else Dn  # лямки на плечах
        if f in ('front', 'back') and y < 5:
            if x in (1, 6): return Dn  # лямки
            if f == 'front' and y == 1 and x in (1, 6): return Bt
            return Sh
        if f in ('right', 'left') and y < 6: return Sh
        if f == 'front' and y == 5 and x in (1, 6): return Bt  # пуговицы лямок
        if f == 'front' and 6 <= y <= 7 and 2 <= x <= 5:  # карман и морковка
            return Gr if (y, x) == (6, 4) else Cr if (y, x) in ((6, 3), (7, 3)) else Dd
        return Dn

    arm = lambda f, x, y, w, h, s: None if f == 'bottom' or y > 4 else (Shd if y == 4 else Sh)
    leg = lambda f, x, y, w, h, s: None if f == 'bottom' or y > 9 else (Dd if y == 9 else Dn)
    limbs(px, arm, leg, body)
    rabbit(px, '#f9f4f3', '#f8a6bd', '#f688ac', '#7a2030')
    return px


PLAN = {'trail': ('fox-orange.png', trail), 'dawn': ('fox-pink.png', dawn), 'clover': ('rabbit.png', clover)}

if __name__ == '__main__':
    src, out = sys.argv[1], sys.argv[2]
    for who, (f, make) in PLAN.items():
        write(os.path.join(out, who + '.png'), make(read(os.path.join(src, f))))
        print('ok', who, f)
