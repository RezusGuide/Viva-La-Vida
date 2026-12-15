"""Заглушки портретов Живы для окна реплик (задача 19, п. 12). Чистый Python, без PIL.

Пишет assets/vivacore/textures/gui/zhiva/{before,after}/<повод>.png, 128×128: силуэт и знак настроения.
Настоящие портреты (5–8 «до правды» и 5–8 «после») кладутся поверх с теми же именами — этот скрипт тогда не запускать.
Поводы, которые шлёт сервер: neutral (всегда нужен), happy (новый уровень близости), worried (предупреждение о
ивенте), gift (подарок), sad, thinking — запас для будущих реплик.
"""
import math, os, struct, sys, zlib

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', 'src', 'main', 'resources', 'assets',
                    'vivacore', 'textures', 'gui', 'zhiva')
S = 128
OCCASIONS = ['neutral', 'happy', 'worried', 'gift', 'sad', 'thinking']
LOOKS = {  # фон сверху, фон снизу, силуэт, знак
    'before': ((70, 46, 24), (28, 18, 10), (220, 168, 92), (255, 232, 180)),
    'after': ((14, 50, 64), (6, 14, 22), (80, 210, 226), (200, 250, 255)),
}


def png(path, px):
    raw = b''.join(b'\0' + bytes(c for p in px[y * S:(y + 1) * S] for c in p) for y in range(S))
    def chunk(t, d):
        return struct.pack('>I', len(d)) + t + d + struct.pack('>I', zlib.crc32(t + d))
    data = (b'\x89PNG\r\n\x1a\n' + chunk(b'IHDR', struct.pack('>IIBBBBB', S, S, 8, 6, 0, 0, 0))
            + chunk(b'IDAT', zlib.compress(raw, 9)) + chunk(b'IEND', b''))
    with open(path, 'wb') as f:
        f.write(data)


def mix(a, b, t):
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3))


def mouth(occ, x, y):
    """Рот/знак настроения в координатах относительно центра лица (0,0), лицо r≈26."""
    if occ in ('happy', 'gift'):
        return abs(math.hypot(x, y + 4) - 11) < 1.6 and y > 2
    if occ in ('sad', 'worried'):
        return abs(math.hypot(x, y - 20) - 11) < 1.6 and y < 12 and y > 6
    if occ == 'thinking':
        return abs(y - 9) < 1.3 and -6 < x < 8
    return abs(y - 9) < 1.3 and -8 < x < 8


def draw(look, occ):
    top, bottom, body, mark = LOOKS[look]
    px = []
    for y in range(S):
        for x in range(S):
            c = mix(top, bottom, y / S)
            fx, fy = x - 64, y - 52
            face = math.hypot(fx, fy) < 26
            shoulders = y > 86 and ((x - 64) / 52) ** 2 + ((y - 128) / 42) ** 2 < 1
            if face or shoulders:
                c = mix(body, (0, 0, 0), 0.15 + 0.25 * (y / S))
            if face and (math.hypot(fx + 9, fy + 4) < 3 or math.hypot(fx - 9, fy + 4) < 3):
                c = mark
            if face and mouth(occ, fx, fy):
                c = mark
            if occ == 'gift' and 92 < x < 116 and 96 < y < 120:
                c = mark if (abs(x - 104) < 2 or abs(y - 108) < 2) else (190, 60, 60)
            if occ == 'worried' and 98 < x < 104 and 12 < y < 40:
                c = (230, 70, 50) if y < 32 or y > 35 else c
            if occ == 'thinking' and math.hypot(x - 100, y - 24) < 6 - (0 if y > 20 else 2):
                c = mark
            if x in (0, S - 1) or y in (0, S - 1):
                c = mark
            px.append(c + (255,))
    return px


def main():
    for look in LOOKS:
        os.makedirs(os.path.join(ROOT, look), exist_ok=True)
        for occ in OCCASIONS:
            png(os.path.join(ROOT, look, occ + '.png'), draw(look, occ))
    print('portraits:', len(LOOKS) * len(OCCASIONS))


if __name__ == '__main__':
    sys.exit(main())
