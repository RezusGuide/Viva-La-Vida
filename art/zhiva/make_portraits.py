"""Заглушки портретов Живы для окна реплик (задача 19, п. 12). Чистый Python, без PIL.

Пишет assets/vivacore/textures/gui/zhiva/{before,after}/<повод>.png, 128×128: силуэт и знак настроения.
Настоящие портреты (5–8 «до правды» и 5–8 «после») кладутся поверх с теми же именами — этот скрипт тогда не запускать.
Поводы (заметка 18, промпт 19, п. 12): neutral — обычный (всегда нужен: им заменяется любой недостающий),
happy — радость (новый уровень), worried — тревога (предупреждение о ивенте), gift — подарок, care — забота (низкое
здоровье), thinking — совет/задумчивость, fear — страх/гнев (машины ОРИОНа, Spore), warm — тепло (высокая близость).
Подпись внизу — имя повода, чтобы заглушку было видно в игре.
"""
import math, os, struct, sys, zlib

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', 'src', 'main', 'resources', 'assets',
                    'vivacore', 'textures', 'gui', 'zhiva')
S = 128
OCCASIONS = ['neutral', 'happy', 'worried', 'gift', 'care', 'thinking', 'fear', 'warm']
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


FONT = {  # 5×5, '#' — пиксель
    'A': ['.###.', '#...#', '#####', '#...#', '#...#'], 'C': ['.####', '#....', '#....', '#....', '.####'],
    'D': ['####.', '#...#', '#...#', '#...#', '####.'], 'E': ['#####', '#....', '####.', '#....', '#####'],
    'F': ['#####', '#....', '####.', '#....', '#....'], 'G': ['.####', '#....', '#..##', '#...#', '.###.'],
    'H': ['#...#', '#...#', '#####', '#...#', '#...#'], 'I': ['#####', '..#..', '..#..', '..#..', '#####'],
    'K': ['#...#', '#..#.', '###..', '#..#.', '#...#'], 'L': ['#....', '#....', '#....', '#....', '#####'],
    'M': ['#...#', '##.##', '#.#.#', '#...#', '#...#'], 'N': ['#...#', '##..#', '#.#.#', '#..##', '#...#'],
    'O': ['.###.', '#...#', '#...#', '#...#', '.###.'], 'P': ['####.', '#...#', '####.', '#....', '#....'],
    'R': ['####.', '#...#', '####.', '#..#.', '#...#'], 'T': ['#####', '..#..', '..#..', '..#..', '..#..'],
    'U': ['#...#', '#...#', '#...#', '#...#', '.###.'], 'W': ['#...#', '#...#', '#.#.#', '##.##', '#...#'],
    'Y': ['#...#', '.#.#.', '..#..', '..#..', '..#..'],
}


def caption(occ):
    """Пиксели подписи (x, y) по центру внизу, масштаб 2."""
    text, scale = occ.upper(), 2
    width = len(text) * 6 * scale - scale
    x0, y0, out = (S - width) // 2, S - 5 * scale - 5, set()
    for i, ch in enumerate(text):
        for gy, row in enumerate(FONT[ch]):
            for gx, cell in enumerate(row):
                if cell == '#':
                    for dx in range(scale):
                        for dy in range(scale):
                            out.add((x0 + (i * 6 + gx) * scale + dx, y0 + gy * scale + dy))
    return out


def mouth(occ, x, y):
    """Рот/знак настроения в координатах относительно центра лица (0,0), лицо r≈26."""
    if occ in ('happy', 'gift', 'warm'):
        return abs(math.hypot(x, y + 4) - 11) < 1.6 and y > 2
    if occ == 'fear':
        return math.hypot(x, (y - 10) * 1.4) < 5
    if occ in ('care', 'worried'):
        return abs(math.hypot(x, y - 20) - 11) < 1.6 and y < 12 and y > 6
    if occ == 'thinking':
        return abs(y - 9) < 1.3 and -6 < x < 8
    return abs(y - 9) < 1.3 and -8 < x < 8


def draw(look, occ):
    top, bottom, body, mark = LOOKS[look]
    text = caption(occ)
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
            if occ == 'warm' and math.hypot(fx + 15, fy - 6) < 4 or occ == 'warm' and math.hypot(fx - 15, fy - 6) < 4:
                c = (230, 120, 120)
            if occ == 'care' and (abs(x - 104) < 2 and 14 < y < 34 or abs(y - 24) < 2 and 94 < x < 114):
                c = (230, 90, 90)
            if occ == 'fear' and (abs(fx - fy * 0.6 + 4) < 1.2 and -24 < fy < -14 or abs(fx + fy * 0.6 - 4) < 1.2 and -24 < fy < -14):
                c = mark
            if y > S - 20 and y < S - 3:
                c = mix(c, (0, 0, 0), 0.55)
            if (x, y) in text:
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
