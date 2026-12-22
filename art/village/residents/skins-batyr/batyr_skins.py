"""Скины Батыра для новых жителей (Р5): убрать нарисованные глаза, добавить образцы для живых глаз модели, демонам — рога и хвост.

Живые глаза (client/ResidentHuman): белок 2x1 берёт цвет с (56,0)-(60,1), радужка 1x1 — с (60,0)-(62,1), веко — с (56,1)-(60,2), цвет кожи вокруг глаза.
Образцы двойные: у плоской детали задняя грань берёт клетки правее передней, а рисуется тоже. Рога: (0,0)-(4,4) и (24,0)-(32,4); хвост: (56,16)-(64,24), кисточка (56,24)-(64,27).
python batyr_skins.py <папка входа> <папка выхода>
"""
import os, sys
from pngio import read, write


def hexc(h):
    h = h.lstrip('#')
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), 255)


# кто: (файл Батыра, {(x, y лица): цвет кожи}, радужка, демон: (рог, рог светлее, хвост, кисточка) или None)
PLAN = {
    'sedge': ('s8.png', {(1, 5): 'ecb791', (2, 5): 'ecb791', (5, 5): 'ecb791', (6, 5): 'ecb791'}, '#5a3a24', None),
    'barley': ('s7.png', {(0, 4): 'bd9e93', (1, 4): 'bd9e93', (2, 4): 'bd9e93', (5, 4): 'bd9e93', (6, 4): 'bd9e93', (7, 4): 'bd9e93'}, '#3a2a22', None),
    'cinder': ('s10.png', {(0, 4): 'd40b00', (0, 5): 'd40b00', (7, 3): 'd40b00', (7, 4): 'd40b00'}, '#ffb22e',
               ('#2a1a1a', '#4a3434', '#d40b00', '#6a0500')),
    'growl': ('s5.png', {(1, 4): 'a20048', (2, 4): 'a20048', (5, 4): 'a20048', (6, 4): 'a20048'}, '#3fbd7f',
              ('#efe7dc', '#cfc4b4', '#a20048', '#5a0024')),
}
WHITE = (242, 239, 232, 255)


def make(src, fix, iris, demon):
    px = read(src)
    for (x, y), c in fix.items():
        px[8 + y][8 + x] = hexc(c)
        px[8 + y][40 + x] = (0, 0, 0, 0)  # и во втором слое
    for y in range(0, 4):
        for x in range(4, 8): px[y][x] = (0, 0, 0, 0)
    for x in range(56, 60):
        px[0][x] = WHITE
        px[1][x] = hexc(next(iter(fix.values())))  # веко — цвет кожи вокруг глаза
    px[0][60] = px[0][61] = hexc(iris)
    if demon:
        horn, horn2, tail, tip = map(hexc, demon)
        for y in range(4):
            for x in range(24, 32): px[y][x] = horn2 if y == 3 else horn
            for x in range(0, 4): px[y][x] = horn
        for y in range(16, 24):
            for x in range(56, 64): px[y][x] = tail
        for y in range(24, 27):
            for x in range(56, 64): px[y][x] = tip
        for y in range(27, 32):
            for x in range(56, 64): px[y][x] = (0, 0, 0, 0)
    return px


if __name__ == '__main__':
    src, out = sys.argv[1], sys.argv[2]
    for who, (f, fix, iris, demon) in PLAN.items():
        write(os.path.join(out, who + '.png'), make(os.path.join(src, f), fix, iris, demon))
        print('ok', who, f)
