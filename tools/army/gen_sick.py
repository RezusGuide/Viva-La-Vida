"""Больной вид титана и вертолёта: наросты на модели и текстуре здоровой машины (финал обороны, events/Defence).

Запуск: python -I -X utf8 tools/army/gen_sick.py. Берёт geo/entity/<id>.geo.json и текстуры <id>.png, <id>_glowmask.png,
пишет <id>_infected рядом. Кости и имена те же, поэтому анимации общие. Палитра — как у заражённого мех-шагохода.
"""
import copy, json, math, os, random, struct, zlib

R = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', 'src', 'main', 'resources', 'assets', 'vivacore')
PAL = [(43, 15, 16), (74, 28, 28), (122, 47, 47), (168, 73, 74), (212, 122, 107)]
BONE = [(176, 160, 132), (217, 203, 176)]
GLOW = [(255, 120, 60), (255, 170, 90)]


def read(path):
    b = open(path, 'rb').read()
    i, d = 8, b''
    while i < len(b):
        n, t = struct.unpack('>I4s', b[i:i + 8])
        c = b[i + 8:i + 8 + n]
        i += 12 + n
        if t == b'IHDR':
            w, h, bits, kind, _, _, lace = struct.unpack('>IIBBBBB', c)
            assert bits == 8 and lace == 0 and kind in (2, 6), path
        elif t == b'IDAT':
            d += c
    ch = 4 if kind == 6 else 3
    raw, st, prev, px = zlib.decompress(d), w * ch, bytearray(w * ch), []
    for y in range(h):
        f, r = raw[y * (st + 1)], bytearray(raw[y * (st + 1) + 1:(y + 1) * (st + 1)])
        for x in range(st):
            a, u, c = (r[x - ch] if x >= ch else 0), prev[x], (prev[x - ch] if x >= ch else 0)
            if f == 1: r[x] = (r[x] + a) & 255
            elif f == 2: r[x] = (r[x] + u) & 255
            elif f == 3: r[x] = (r[x] + (a + u) // 2) & 255
            elif f == 4:
                p = a + u - c
                pa, pb, pc = abs(p - a), abs(p - u), abs(p - c)
                r[x] = (r[x] + (a if pa <= pb and pa <= pc else u if pb <= pc else c)) & 255
        prev = r
        px.append([tuple(r[x * ch:x * ch + ch]) + ((255,) if ch == 3 else ()) for x in range(w)])
    return px


def write(path, px):
    raw = b''.join(b'\0' + bytes(v for c in row for v in c) for row in px)
    chunk = lambda t, d: struct.pack('>I', len(d)) + t + d + struct.pack('>I', zlib.crc32(t + d))
    with open(path, 'wb') as f:
        f.write(b'\x89PNG\r\n\x1a\n' + chunk(b'IHDR', struct.pack('>IIBBBBB', len(px[0]), len(px), 8, 6, 0, 0, 0))
                + chunk(b'IDAT', zlib.compress(raw, 9)) + chunk(b'IEND', b''))


def cell(x, y, z, seed):
    h = (x * 374761393 + y * 668265263 + z * 2147483647 + seed * 1274126177) & 0xFFFFFFFF
    h = ((h ^ (h >> 13)) * 1103515245) & 0xFFFFFFFF
    return ((h ^ (h >> 16)) & 0xFFFF) / 65535


def noise(p, size, seed):
    """Гладкий шум 0…1: пятна переходят с грани на грань, потому что считаются по месту на машине."""
    q = [v / size for v in p]
    i = [math.floor(v) for v in q]
    f = [(v - k) ** 2 * (3 - 2 * (v - k)) for v, k in zip(q, i)]
    out = 0
    for n in range(8):
        d = [(n >> k) & 1 for k in range(3)]
        w = 1
        for k in range(3): w *= f[k] if d[k] else 1 - f[k]
        out += w * cell(i[0] + d[0], i[1] + d[1], i[2] + d[2], seed)
    return out


def at(cube, face, u, v):
    """Место на грани: u слева направо, v сверху вниз, 0…1."""
    (x, y, z), (a, b, c) = cube['origin'], cube['size']
    return {'north': (x + a * (1 - u), y + b * (1 - v), z), 'south': (x + a * u, y + b * (1 - v), z + c),
            'east': (x + a, y + b * (1 - v), z + c * (1 - u)), 'west': (x, y + b * (1 - v), z + c * u),
            'up': (x + a * u, y + b, z + c * v), 'down': (x + a * u, y, z + c * v)}[face]


NORMAL = {'north': (0, 0, -1), 'south': (0, 0, 1), 'east': (1, 0, 0), 'west': (-1, 0, 0), 'up': (0, 1, 0), 'down': (0, -1, 0)}


def faces(cube):
    """Развёртка по граням; короткую запись Bedrock («uv»: [u, v]) разворачивает сама, модель при этом не меняется."""
    if isinstance(cube['uv'], dict): return cube['uv']
    (u, v), (a, b, c) = cube['uv'], [math.floor(n) for n in cube['size']]
    out = {'east': (u, v + c, c, b), 'north': (u + c, v + c, a, b), 'west': (u + c + a, v + c, c, b), 'south': (u + 2 * c + a, v + c, a, b),
           'up': (u + c, v, a, c), 'down': (u + c + a, v + c, a, -c)}
    return {f: {'uv': [q[0], q[1]], 'uv_size': [q[2], q[3]]} for f, q in out.items() if q[2] and q[3]}


def flesh(p, rnd, seed, grain):
    k = noise(p, grain, seed + 7) * 0.7 + rnd.random() * 0.3
    return PAL[min(4, max(0, int(k * 5.4)))]


def make(name, patch, level, lumps, lump_size, density, skip, seed):
    """patch — размер пятна, level — порог шума (меньше — больше наростов), density — пикселей текстуры на единицу модели."""
    rnd = random.Random(seed)
    geo = json.load(open(os.path.join(R, 'geo', 'entity', name + '.geo.json'), encoding='utf-8'))
    model = geo['minecraft:geometry'][0]
    tex = read(os.path.join(R, 'textures', 'entity', name + '.png'))
    mask = read(os.path.join(R, 'textures', 'entity', name + '_glowmask.png'))
    lights = {(x, y) for y, row in enumerate(mask) for x, c in enumerate(row) if c[3]}
    sick = lambda p: noise(p, patch, seed) * 0.75 + noise(p, patch / 3, seed + 1) * 0.25
    spots = []
    for bone in model['bones']:
        for cube in bone.get('cubes', []):
            for face, uv in faces(cube).items():
                (u0, v0), (du, dv) = uv['uv'], uv['uv_size']
                w, h = abs(round(du)), abs(round(dv))
                for i in range(w):
                    for j in range(h):
                        x, y = int(min(u0, u0 + du)) + i, int(min(v0, v0 + dv)) + j
                        fu, fv = (i + 0.5) / w, (j + 0.5) / h
                        if du < 0: fu = 1 - fu
                        if dv < 0: fv = 1 - fv
                        if not tex[y][x][3] or (x, y) in lights: continue
                        p = at(cube, face, fu, fv)
                        s = sick(p) + (rnd.random() - 0.5) * 0.05
                        if s > level:
                            tex[y][x] = flesh(p, rnd, seed, patch / 4) + (255,)
                            if s > level + 0.04 and rnd.random() < 0.012:
                                c = rnd.choice(GLOW) + (255,)
                                tex[y][x] = mask[y][x] = c
                        elif s > level - 0.05: # край нароста: металл темнеет и ржавеет
                            a = tex[y][x]
                            tex[y][x] = tuple((v + 2 * c) // 3 for v, c in zip(a[:3], PAL[1])) + (255,)
                if bone['name'] in skip: continue
                area = max(1, w * h / density ** 2)
                for _ in range(max(1, int(area * 0.5))):
                    fu, fv = rnd.uniform(0.1, 0.9), rnd.uniform(0.1, 0.9)
                    s = sick(at(cube, face, fu, fv))
                    if s > level: spots.append((s + rnd.random() * 0.25, bone, cube, face, at(cube, face, fu, fv)))
    # полоса нароста в пустом низу текстуры, из неё берут наросты-кубы
    free = max(y for y, row in enumerate(tex) if any(c[3] for c in row)) + 2
    size, height = len(tex[0]), len(tex)
    side = max(8, round(lump_size[1] * density) + 1)
    assert free + side * 2 <= height, 'нет места на текстуре'
    for y in range(free, free + side * 2):
        for x in range(size):
            tex[y][x] = flesh((x, y, 0), rnd, seed, 3 * density) + (255,)
            if y >= free + side and rnd.random() < 0.02: tex[y][x] = mask[y][x] = rnd.choice(GLOW) + (255,)
    spots.sort(key=lambda t: -t[0])
    used, made = [], 0
    for _, bone, cube, face, p in spots:
        if made >= lumps: break
        if any(sum((a - b) ** 2 for a, b in zip(p, q)) < (lump_size[1] * 0.7) ** 2 for q in used): continue
        used.append(p)
        made += 1
        big = rnd.uniform(*lump_size)
        for k in range(rnd.choice((2, 3, 3))): # гроздь: крупный и мелкие рядом
            a = big * (1 if k == 0 else rnd.uniform(0.35, 0.6))
            n = NORMAL[face]
            dim = [round(a * (0.45 if n[i] else rnd.uniform(0.75, 1.1)), 2) for i in range(3)]
            mid = [p[i] + (0 if k == 0 or n[i] else rnd.uniform(-0.7, 0.7) * big) for i in range(3)]
            org = [round(mid[i] - (dim[i] / 2 if not n[i] else dim[i] * (0.25 if n[i] > 0 else 0.75)), 2) for i in range(3)]
            uv = {}
            for f in NORMAL:
                w, h = {'n': (dim[0], dim[1]), 's': (dim[0], dim[1]), 'e': (dim[2], dim[1]), 'w': (dim[2], dim[1])}.get(f[0], (dim[0], dim[2]))
                w, h = max(1, min(side, round(w * density))), max(1, min(side, round(h * density)))
                uv[f] = {'uv': [rnd.randrange(size - w), free + (side if k == 0 and rnd.random() < 0.5 else 0) + rnd.randrange(side - h + 1)], 'uv_size': [w, h]}
            lump = {'origin': org, 'size': dim, 'uv': uv}
            for key in ('pivot', 'rotation'):
                if key in cube: lump[key] = copy.copy(cube[key])
            bone.setdefault('cubes', []).append(lump)
    model['description']['identifier'] = 'geometry.%s_infected' % name
    with open(os.path.join(R, 'geo', 'entity', name + '_infected.geo.json'), 'w', encoding='utf-8', newline='\n') as f:
        json.dump(geo, f, ensure_ascii=False, separators=(',', ':'))
        f.write('\n')
    write(os.path.join(R, 'textures', 'entity', name + '_infected.png'), tex)
    write(os.path.join(R, 'textures', 'entity', name + '_infected_glowmask.png'), mask)
    print(name, 'наростов', made, 'полоса с', free, 'высота', side)


make('mech_titan', patch=11, level=0.6, lumps=46, lump_size=(1.6, 4.2), density=3, skip=(), seed=31)
make('gunship', patch=12, level=0.58, lumps=26, lump_size=(1.5, 3.6), density=1, skip=('rotor_main', 'rotor_tail'), seed=37)
