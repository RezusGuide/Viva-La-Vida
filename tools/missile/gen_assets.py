"""Модели и текстуры ракеты, боеголовки и снаряда-перехватчика (задача 22, п. A). Запуск: python -I tools/missile/gen_assets.py"""
import json, os, random, struct, zlib

R = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..", "src", "main", "resources", "assets", "vivacore")
random.seed(22)


class Image:
    """Ровно то, что нужно от картинки: пиксели RGBA и запись PNG (Pillow на машине нет)."""

    def __init__(self, size, fill=(0, 0, 0, 0)):
        self.size = size
        self.px = [[fill] * size[0] for _ in range(size[1])]

    @staticmethod
    def new(mode, size, fill=(0, 0, 0, 0)):
        return Image(size, fill)

    def putpixel(self, at, c):
        self.px[at[1]][at[0]] = c

    def save(self, path):
        raw = b"".join(b"\0" + bytes(v for c in row for v in c) for row in self.px)
        chunk = lambda t, d: struct.pack(">I", len(d)) + t + d + struct.pack(">I", zlib.crc32(t + d))
        with open(path, "wb") as f:
            f.write(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", *self.size, 8, 6, 0, 0, 0))
                    + chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b""))


def save(img, *p):
    path = os.path.join(R, "textures", *p)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    img.save(path)


def noisy(base, spread=8, size=16):
    img = Image.new("RGBA", (size, size))
    for x in range(size):
        for y in range(size):
            d = random.randint(-spread, spread)
            img.putpixel((x, y), tuple(max(0, min(255, c + d)) for c in base) + (255,))
    return img


body = noisy((92, 98, 104))
for y in (0, 8, 15):
    for x in range(16):
        body.putpixel((x, y), (58, 62, 68, 255))
for x in (2, 13):
    for y in (2, 6, 10, 13):
        body.putpixel((x, y), (140, 146, 150, 255))
save(body, "block", "missile_body.png")

nose = noisy((150, 38, 30), 10)
for x in range(16):
    nose.putpixel((x, 15), (90, 20, 18, 255))
save(nose, "block", "missile_nose.png")

band = Image.new("RGBA", (16, 16))
for x in range(16):
    for y in range(16):
        d = random.randint(-8, 8)
        c = (222, 168, 34) if (x + y) // 4 % 2 == 0 else (34, 34, 38)
        band.putpixel((x, y), tuple(max(0, min(255, v + d)) for v in c) + (255,))
save(band, "block", "missile_band.png")

fin = noisy((66, 70, 78), 6)
for i in range(16):
    fin.putpixel((i, 0), (150, 38, 30, 255))
    fin.putpixel((i, 1), (150, 38, 30, 255))
save(fin, "block", "missile_fin.png")

# предмет: бронебойная гильза с голубой головкой наведения, по диагонали
item = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
pal = {"o": (34, 36, 44), "b": (176, 120, 54), "B": (222, 168, 92), "s": (120, 126, 134), "S": (172, 178, 186), "g": (60, 190, 220), "G": (170, 240, 255)}
rows = ["............oo..", "...........oGgo.", "..........oGggo.", ".........oSsgo..", "........oSSsso..", ".......oSSsso...",
        "......oSSsso....", ".....oBSsso.....", "....oBBbso......", "...oBBbbo.......", "..oBBbbo........", ".oBBbbo.........",
        ".obbbo..........", "..obo...........", "...o............", "................"]
for y, row in enumerate(rows):
    for x, ch in enumerate(row):
        if ch in pal:
            item.putpixel((x, y), pal[ch] + (255,))
save(item, "item", "interceptor_round.png")


def box(a, b, tex, rot=None):
    w, hgt, d = b[0] - a[0], b[1] - a[1], b[2] - a[2]
    fit = lambda v: max(1, min(16, v))
    side = lambda wide: {"texture": tex, "uv": [0, 0, fit(wide), fit(hgt)]}
    e = {"from": a, "to": b, "faces": {"north": side(w), "south": side(w), "east": side(d), "west": side(d),
                                       "up": {"texture": tex, "uv": [0, 0, fit(w), fit(d)]}, "down": {"texture": tex, "uv": [0, 0, fit(w), fit(d)]}}}
    if rot:
        e["rotation"] = rot
    return e


def missile(y0, nose_on, rot=None):
    """Корпус носом вниз, низ корпуса на высоте y0."""
    els = []
    if nose_on:
        els += [box([6.5, y0 - 8, 6.5], [9.5, y0 - 5, 9.5], "#nose"), box([5, y0 - 5, 5], [11, y0, 11], "#nose")]
    els += [box([4, y0, 4], [12, y0 + 12, 12], "#body", rot), box([3.8, y0 + 4, 3.8], [12.2, y0 + 7, 12.2], "#band", rot),
            box([4.5, y0 + 12, 4.5], [11.5, y0 + 18, 11.5], "#body", rot),
            box([7.5, y0 + 11, 0], [8.5, y0 + 21, 16], "#fin", rot), box([0, y0 + 11, 7.5], [16, y0 + 21, 8.5], "#fin", rot),
            box([5.5, y0 + 18, 5.5], [10.5, y0 + 20, 10.5], "#fin", rot)]
    return els


TEX = {k: f"vivacore:block/missile_{k}" for k in ("body", "nose", "band", "fin")}


def dump(obj, *p):
    path = os.path.join(R, *p)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        json.dump(obj, f, indent=2)
        f.write("\n")


tilt = {"origin": [8, 0, 8], "axis": "x", "angle": 22.5}
dump({"textures": {**TEX, "particle": "vivacore:block/missile_body"}, "elements": missile(4, True)}, "models", "block", "ballistic_missile.json")
dump({"parent": "minecraft:block/block", "render_type": "minecraft:cutout", "textures": {**TEX, "particle": "vivacore:block/missile_body", "dirt": "minecraft:block/coarse_dirt"},
      "elements": missile(-2, False, tilt) + [box([1, 0, 1], [15, 1.5, 15], "#dirt"), box([3, 1.5, 3], [13, 2.5, 13], "#dirt")],
      "display": {"gui": {"rotation": [30, 225, 0], "translation": [0, -3, 0], "scale": [0.45, 0.45, 0.45]}}}, "models", "block", "unexploded_warhead.json")
dump({"variants": {f"facing={f}": {"model": "vivacore:block/unexploded_warhead", **({"y": y} if y else {})}
                   for f, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270))}}, "blockstates", "unexploded_warhead.json")
dump({"parent": "vivacore:block/unexploded_warhead"}, "models", "item", "unexploded_warhead.json")
dump({"parent": "minecraft:item/generated", "textures": {"layer0": "vivacore:item/interceptor_round"}}, "models", "item", "interceptor_round.json")
