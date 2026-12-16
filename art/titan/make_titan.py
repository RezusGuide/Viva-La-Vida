"""Генератор модели мех-титана «Мейсса» (vivacore:mech_titan) — рейдовый босс ОРИОНа.

Делает всё из одного описания:
  * geo/entity/mech_titan.geo.json        — модель GeckoLib (координаты Bedrock, модель смотрит в −Z);
  * animations/entity/mech_titan.animation.json — idle, walk, stomp, charge, beam, missiles, gun, death;
  * textures/entity/mech_titan.png и mech_titan_glowmask.png — текстура 512×512 (3 текселя на пиксель модели);
  * art/models/mech_titan.bbmodel         — тот же титан для Blockbench (формат GeckoLib, x зеркален, как у экспорта).

Модель ростом 64 px (4 блока) — в игре масштаб 7,5 (конфиг army.mech_titan.scale) даёт 30 блоков.
Стволы (pivot костей muzzle_*) повторены в MachineType.muzzles() — сервер моделей не читает.

Запуск: python -I art/titan/make_titan.py  (из корня репозитория; Pillow не нужен).
"""
import base64
import json
import math
import os
import struct
import sys
import uuid
import zlib

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..'))
ASSETS = os.path.join(ROOT, 'src', 'main', 'resources', 'assets', 'vivacore')
ID = 'mech_titan'
TEX = 512
D = 3  # текселей на пиксель модели


# ------------------------------------------------------------------ PNG

def write_png(path, w, h, pixels):
    raw = bytearray()
    for y in range(h):
        raw.append(0)
        for x in range(w):
            raw.extend(pixels[y * w + x])
    def chunk(t, data):
        c = struct.pack('>I', len(data)) + t + data
        return c + struct.pack('>I', zlib.crc32(t + data) & 0xffffffff)
    png = b'\x89PNG\r\n\x1a\n' + chunk(b'IHDR', struct.pack('>IIBBBBB', w, h, 8, 6, 0, 0, 0)) \
        + chunk(b'IDAT', zlib.compress(bytes(raw), 9)) + chunk(b'IEND', b'')
    with open(path, 'wb') as f:
        f.write(png)
    return png


def hexc(h, a=255):
    h = h.lstrip('#')
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)


def shade(c, k):
    return (max(0, min(255, int(c[0] * k))), max(0, min(255, int(c[1] * k))), max(0, min(255, int(c[2] * k))), c[3])


def noise(x, y, salt):
    h = (x * 374761393 + y * 668265263 + salt * 2147483647) & 0xffffffff
    h = ((h ^ (h >> 13)) * 1274126177) & 0xffffffff
    return ((h ^ (h >> 16)) & 0xffff) / 65535.0


# ------------------------------------------------------------------ модель

class Bone:
    def __init__(self, name, parent, pivot):
        self.name, self.parent, self.pivot = name, parent, pivot
        self.cubes = []


BONES = {}
ORDER = []


def bone(name, parent, pivot):
    b = Bone(name, parent, list(pivot))
    BONES[name] = b
    ORDER.append(b)
    return b


def box(b, x, y, z, w, h, d, mat, inflate=0.0):
    b.cubes.append({'origin': [x, y, z], 'size': [w, h, d], 'mat': mat, 'inflate': inflate})


def mirror_x(x, w):
    return -(x + w)


def pair(name_r, name_l, parent_r, parent_l, pivot, cubes):
    """Правая кость (x < 0, как у меха «Саиф») и зеркальная левая."""
    r = bone(name_r, parent_r, pivot)
    l = bone(name_l, parent_l, [-pivot[0], pivot[1], pivot[2]])
    for (x, y, z, w, h, d, mat) in cubes:
        box(r, x, y, z, w, h, d, mat)
        box(l, mirror_x(x, w), y, z, w, h, d, mat)
    return r, l


root = bone('root', None, (0, 0, 0))
body = bone('body', 'root', (0, 30, 0))
box(body, -9, 26, -5, 18, 7, 10, 'frame')          # таз
box(body, -7, 24, -7, 14, 5, 2, 'plate')           # передняя юбка
box(body, -7, 24, 5, 14, 5, 2, 'plate')            # задняя юбка
box(body, -2, 25, -8, 4, 3, 1, 'hazard')

# ноги: бедро — голень — стопа (правая x < 0)
pair('leg_right', 'leg_left', 'body', 'body', (-9, 29, 0), [
    (-14, 25, -3, 3, 7, 6, 'piston'),        # шарнир бедра сбоку
    (-13, 17, -4, 8, 11, 8, 'plate'),        # бедро
    (-12, 19, -5, 6, 6, 1, 'accent'),        # щиток бедра
    (-11, 16, 4, 4, 8, 2, 'frame'),          # гидравлика сзади
])
pair('shin_right', 'shin_left', 'leg_right', 'leg_left', (-9, 17, 0), [
    (-12, 13, -6, 6, 6, 3, 'plate'),         # наколенник
    (-12, 4, -4, 6, 13, 8, 'plate'),         # голень
    (-11, 6, 4, 4, 10, 2, 'piston'),         # поршень сзади
    (-13, 9, -3, 1, 6, 6, 'vent'),           # решётка сбоку
    (-11, 10, -5, 4, 2, 1, 'glow'),          # огонёк голени
])
pair('foot_right', 'foot_left', 'shin_right', 'shin_left', (-9, 4, 0), [
    (-11, 2, -2, 4, 3, 4, 'frame'),          # голеностоп
    (-14, 0, -8, 10, 3, 13, 'plate'),        # стопа
    (-14, 0, -12, 3, 2, 4, 'frame'),         # когти
    (-10.5, 0, -12, 3, 2, 4, 'frame'),
    (-7, 0, -12, 3, 2, 4, 'frame'),
    (-11, 0, 5, 4, 2, 3, 'frame'),           # шпора
    (-13, 3, -7, 8, 1, 4, 'hazard'),
])

torso = bone('torso', 'body', (0, 33, 0))
box(torso, -6, 32, -4, 12, 5, 8, 'frame')           # поясной шарнир
box(torso, -13, 37, -8, 26, 14, 16, 'plate')        # грудь
box(torso, -11, 39, -10, 7, 10, 2, 'plate')         # грудные пластины
box(torso, 4, 39, -10, 7, 10, 2, 'plate')
box(torso, -4, 40, -12, 8, 9, 4, 'frame')           # кожух лучевого ядра
box(torso, -3, 41.5, -13, 6, 6, 1, 'glow')          # линза ядра
box(torso, -10, 49, -9, 20, 2, 2, 'accent')         # воротник
box(torso, -9, 35, -7, 18, 2, 1, 'hazard')          # пояс
box(torso, -8, 38, 8, 16, 12, 5, 'frame')           # реактор на спине
box(torso, -6, 41, 13, 12, 6, 1, 'vent')
box(torso, -5, 48, 13, 10, 1, 1, 'glow')
box(torso, -9, 39, 9, 1, 10, 3, 'piston')
box(torso, 8, 39, 9, 1, 10, 3, 'piston')
box(torso, -14, 41, -6, 1, 6, 12, 'vent')           # боковые решётки
box(torso, 13, 41, -6, 1, 6, 12, 'vent')
bone('muzzle_core', 'torso', (0, 44.5, -13.5))

head = bone('head', 'torso', (0, 51, -2))
box(head, -3, 51, -5, 6, 2, 6, 'frame')
box(head, -5, 52, -9, 10, 6, 10, 'plate')
box(head, -4, 54, -10, 8, 2, 1, 'glow')             # визор
box(head, -5, 57, -9, 10, 1, 6, 'accent')
box(head, 3, 58, -3, 1, 6, 1, 'frame')              # антенны
box(head, -4, 58, -1, 1, 4, 1, 'frame')
box(head, 3, 63, -3, 1, 1, 1, 'glow')

# наплечники с ракетными блоками
pair('shoulder_right', 'shoulder_left', 'torso', 'torso', (-17, 48, 0), [
    (-24, 43, -7, 10, 9, 14, 'plate'),
    (-25, 45, -6, 1, 5, 12, 'hazard'),
])
pod_r, pod_l = pair('pod_right', 'pod_left', 'shoulder_right', 'shoulder_left', (-19, 52, 4), [
    (-24, 52, -6, 10, 7, 12, 'frame'),
    (-24, 59, -5, 10, 1, 10, 'hazard'),
    (-23, 53, -7, 8, 5, 1, 'frame'),
    (-22.5, 55, -7.5, 2, 2, 1, 'glow'),
    (-20, 55, -7.5, 2, 2, 1, 'glow'),
    (-17.5, 55, -7.5, 2, 2, 1, 'glow'),
])
POD_MUZZLES_R = [(-21.5, 56, -8), (-19, 56, -8), (-16.5, 56, -8)]
for i, (x, y, z) in enumerate(POD_MUZZLES_R):
    bone('muzzle_pod_r%d' % (i + 1), 'pod_right', (x, y, z))
for i, (x, y, z) in enumerate(POD_MUZZLES_R):
    bone('muzzle_pod_l%d' % (i + 1), 'pod_left', (-x, y, z))

# правая рука — кулак-молот, левая — ротационный пулемёт
arm_r = bone('arm_right', 'torso', (-18, 46, 0))
box(arm_r, -22, 34, -4, 8, 11, 8, 'plate')
box(arm_r, -23, 40, -3, 1, 4, 6, 'piston')
fore_r = bone('forearm_right', 'arm_right', (-18, 34, 0))
box(fore_r, -21, 31, -4, 6, 4, 8, 'frame')
box(fore_r, -23, 19, -6, 10, 12, 11, 'plate')
box(fore_r, -22, 16, -7, 8, 4, 10, 'frame')
box(fore_r, -24, 23, -5, 1, 6, 9, 'hazard')

arm_l = bone('arm_left', 'torso', (18, 46, 0))
box(arm_l, 14, 34, -4, 8, 11, 8, 'plate')
box(arm_l, 22, 40, -3, 1, 4, 6, 'piston')
fore_l = bone('forearm_left', 'arm_left', (18, 34, 0))
box(fore_l, 15, 31, -4, 6, 4, 8, 'frame')
box(fore_l, 13, 24, -12, 10, 9, 18, 'plate')        # корпус пулемёта
box(fore_l, 23, 25, -6, 3, 7, 8, 'accent')          # короб с лентой
box(fore_l, 15, 26, -22, 6, 6, 10, 'barrel')        # блок стволов
box(fore_l, 16, 27, -23, 4, 4, 1, 'glow')
box(fore_l, 14, 33, -10, 8, 1, 12, 'hazard')
bone('muzzle_gun', 'forearm_left', (18, 29, -23.5))

# ------------------------------------------------------------------ развёртка (полки)

FACES = ['north', 'south', 'east', 'west', 'up', 'down']


def face_size(c, f):
    w, h, d = c['size']
    if f in ('north', 'south'):
        return w, h
    if f in ('east', 'west'):
        return d, h
    return w, d


rects = []
for b in ORDER:
    for c in b.cubes:
        c['uv'] = {}
        for f in FACES:
            fw, fh = face_size(c, f)
            tw, th = max(1, int(math.ceil(fw * D))), max(1, int(math.ceil(fh * D)))
            rects.append((th, tw, c, f))
rects.sort(key=lambda r: (-r[0], -r[1]))
x = y = shelf = 0
for th, tw, c, f in rects:
    if x + tw > TEX:
        x, y, shelf = 0, y + shelf, 0
    c['uv'][f] = (x, y, tw, th)
    x += tw
    shelf = max(shelf, th)
if y + shelf > TEX:
    sys.exit('развёртка не помещается: %d > %d' % (y + shelf, TEX))
print('развёртка: занято по высоте %d из %d' % (y + shelf, TEX))

# ------------------------------------------------------------------ текстура

tex = [(0, 0, 0, 0)] * (TEX * TEX)
glow = [(0, 0, 0, 0)] * (TEX * TEX)

PAL = {
    'plate': hexc('#6B727D'), 'plate_line': hexc('#474C55'), 'plate_hi': hexc('#9CA3AD'),
    'frame': hexc('#2E3138'), 'frame_line': hexc('#1B1D22'),
    'accent': hexc('#E0B12A'), 'accent_dark': hexc('#9C7A17'),
    'dark': hexc('#17181C'), 'bolt': hexc('#B9BFC7'),
    'glow': hexc('#FF3B2E'), 'glow_hot': hexc('#FFD9CC'),
    'piston': hexc('#A9B0B9'), 'barrel': hexc('#25282E'),
}


def put(px, py, col, g=None):
    if 0 <= px < TEX and 0 <= py < TEX:
        tex[py * TEX + px] = col
        if g is not None:
            glow[py * TEX + px] = g


def paint(c, f, rect, salt):
    u, v, w, h = rect
    mat = c['mat']
    top_k = {'up': 1.12, 'down': 0.78}.get(f, 1.0)
    for j in range(h):
        for i in range(w):
            n = noise(u + i, v + j, salt)
            edge = i == 0 or j == 0 or i == w - 1 or j == h - 1
            if mat == 'plate':
                col = shade(PAL['plate'], top_k * (0.94 + n * 0.1))
                if (i % 16 == 15 or j % 14 == 13) and w > 10 and h > 10:
                    col = PAL['plate_line']
                if j == 1 and not edge:
                    col = shade(PAL['plate_hi'], top_k)
                if edge:
                    col = shade(PAL['plate_line'], 0.9)
                if w >= 8 and h >= 8 and (i in (2, w - 3)) and (j in (2, h - 3)):
                    col = PAL['bolt']
                if n > 0.985:
                    col = shade(col, 0.75)  # царапины
            elif mat == 'frame':
                col = shade(PAL['frame'], top_k * (0.92 + n * 0.12))
                if (i + j) % 7 == 0 and w > 4 and h > 4:
                    col = shade(PAL['frame'], 0.85)
                if edge:
                    col = PAL['frame_line']
                if w >= 6 and h >= 6 and i % 6 == 3 and j % 6 == 3:
                    col = shade(PAL['bolt'], 0.7)
            elif mat == 'accent':
                col = shade(PAL['accent'], top_k * (0.92 + n * 0.12))
                if edge:
                    col = PAL['accent_dark']
            elif mat == 'hazard':
                col = PAL['accent'] if ((i + j) // 4) % 2 == 0 else PAL['dark']
                col = shade(col, 0.95 + n * 0.08)
            elif mat == 'vent':
                col = PAL['dark'] if j % 3 == 1 else shade(PAL['frame'], 0.95 + n * 0.1)
                if edge:
                    col = PAL['frame_line']
            elif mat == 'piston':
                k = 0.75 + 0.35 * math.sin(math.pi * (i + 0.5) / max(1, w))
                col = shade(PAL['piston'], k * (0.96 + n * 0.06))
            elif mat == 'barrel':
                col = shade(PAL['barrel'], 0.9 + n * 0.15)
                if f in ('north', 'south') and (i % 4 in (1, 2)) and (j % 4 in (1, 2)):
                    col = PAL['dark']
                elif j % 5 == 0 or i % 5 == 0:
                    col = shade(PAL['barrel'], 0.7)
            elif mat == 'glow':
                cx, cy = (w - 1) / 2, (h - 1) / 2
                r = math.hypot((i - cx) / max(1, cx + 0.5), (j - cy) / max(1, cy + 0.5))
                t = max(0.0, 1.0 - r)
                col = tuple(int(PAL['glow'][k] + (PAL['glow_hot'][k] - PAL['glow'][k]) * t * t) for k in range(3)) + (255,)
                put(u + i, v + j, col, col)
                continue
            else:
                col = (255, 0, 255, 255)
            put(u + i, v + j, col)


salt = 1
for b in ORDER:
    for c in b.cubes:
        for f in FACES:
            paint(c, f, c['uv'][f], salt)
            salt += 1

# ------------------------------------------------------------------ geo.json

def r4(v):
    return round(v, 4)


geo_bones = []
for b in ORDER:
    jb = {'name': b.name, 'pivot': [r4(p) for p in b.pivot]}
    if b.parent:
        jb['parent'] = b.parent
    cubes = []
    for c in b.cubes:
        jc = {'origin': [r4(v) for v in c['origin']], 'size': [r4(v) for v in c['size']], 'uv': {}}
        if c['inflate']:
            jc['inflate'] = c['inflate']
        for f in FACES:
            u, v, w, h = c['uv'][f]
            jc['uv'][f] = {'uv': [u, v], 'uv_size': [w, h]}
        cubes.append(jc)
    if cubes:
        jb['cubes'] = cubes
    geo_bones.append(jb)

geo = {'format_version': '1.12.0', 'minecraft:geometry': [{
    'description': {'identifier': 'geometry.' + ID, 'texture_width': TEX, 'texture_height': TEX,
                    'visible_bounds_width': 4, 'visible_bounds_height': 4.5, 'visible_bounds_offset': [0, 2, 0]},
    'bones': geo_bones}]}

# ------------------------------------------------------------------ анимации (в координатах Bedrock, градусы и px)

def kf(frames):
    return {('%.4f' % t).rstrip('0').rstrip('.') if t else '0.0': {'post': {'vector': [r4(a) for a in v]}, 'lerp_mode': 'catmullrom'}
            for t, v in frames}


def cyc(length, n, fn):
    """Ключи по циклу: n точек, fn(фаза 0..1) → вектор."""
    return [(length * k / n, fn(k / n)) for k in range(n + 1)]


S = math.sin
P2 = 2 * math.pi
anims = {}

# idle: дыхание, лёгкий поворот головы
L = 4.0
anims['idle'] = {'loop': True, 'animation_length': L, 'bones': {
    'body': {'position': kf(cyc(L, 8, lambda p: [0, -0.4 * S(P2 * p), 0]))},
    'torso': {'rotation': kf(cyc(L, 8, lambda p: [0.8 * S(P2 * p), 0, 0]))},
    'head': {'rotation': kf(cyc(L, 8, lambda p: [0, 10 * S(P2 * p), 0]))},
    'arm_right': {'rotation': kf(cyc(L, 8, lambda p: [1.2 * S(P2 * p + 1), 0, 0]))},
    'arm_left': {'rotation': kf(cyc(L, 8, lambda p: [1.2 * S(P2 * p + 2), 0, 0]))},
}}

# walk: тяжёлый шаг, цикл 3 с; бедро вперёд — отрицательный x (как у меха «Саиф»)
L = 3.0
def leg(p, ph):
    return [-22 * S(P2 * (p + ph)), 0, 0]
def shin(p, ph):
    s = S(P2 * (p + ph) + 1.2)
    return [max(0.0, s) * 30, 0, 0]
def foot(p, ph):
    return [22 * S(P2 * (p + ph)) - max(0.0, S(P2 * (p + ph) + 1.2)) * 20, 0, 0]
anims['walk'] = {'loop': True, 'animation_length': L, 'bones': {
    'body': {'position': kf(cyc(L, 12, lambda p: [0, -1.4 * abs(S(P2 * p)), 0]))},
    'torso': {'rotation': kf(cyc(L, 12, lambda p: [1.5, 6 * S(P2 * p), 2.5 * S(P2 * p)]))},
    'leg_right': {'rotation': kf(cyc(L, 12, lambda p: leg(p, 0)))},
    'shin_right': {'rotation': kf(cyc(L, 12, lambda p: shin(p, 0)))},
    'foot_right': {'rotation': kf(cyc(L, 12, lambda p: foot(p, 0)))},
    'leg_left': {'rotation': kf(cyc(L, 12, lambda p: leg(p, 0.5)))},
    'shin_left': {'rotation': kf(cyc(L, 12, lambda p: shin(p, 0.5)))},
    'foot_left': {'rotation': kf(cyc(L, 12, lambda p: foot(p, 0.5)))},
    'arm_right': {'rotation': kf(cyc(L, 12, lambda p: [14 * S(P2 * (p + 0.5)), 0, 0]))},
    'arm_left': {'rotation': kf(cyc(L, 12, lambda p: [14 * S(P2 * p), 0, 0]))},
}}

# stomp: поднять правую ногу и вбить в землю (удар на 0,7 с — в коде stomp.windupTicks = 14)
anims['stomp'] = {'animation_length': 1.4, 'bones': {
    'leg_right': {'rotation': kf([(0, [0, 0, 0]), (0.35, [-38, 0, 0]), (0.55, [-42, 0, 0]), (0.7, [2, 0, 0]), (1.0, [0, 0, 0]), (1.4, [0, 0, 0])])},
    'shin_right': {'rotation': kf([(0, [0, 0, 0]), (0.35, [45, 0, 0]), (0.55, [50, 0, 0]), (0.7, [0, 0, 0]), (1.4, [0, 0, 0])])},
    'foot_right': {'rotation': kf([(0, [0, 0, 0]), (0.35, [-8, 0, 0]), (0.7, [0, 0, 0]), (1.4, [0, 0, 0])])},
    'body': {'position': kf([(0, [0, 0, 0]), (0.35, [0, 1.5, 0]), (0.7, [0, -2.5, 0]), (0.85, [0, -1, 0]), (1.4, [0, 0, 0])])},
    'torso': {'rotation': kf([(0, [0, 0, 0]), (0.35, [-6, 0, 4]), (0.7, [8, 0, -2]), (0.85, [4, 0, 0]), (1.4, [0, 0, 0])])},
    'arm_right': {'rotation': kf([(0, [0, 0, 0]), (0.35, [-20, 0, -10]), (0.7, [10, 0, 0]), (1.4, [0, 0, 0])])},
    'arm_left': {'rotation': kf([(0, [0, 0, 0]), (0.35, [-20, 0, 10]), (0.7, [10, 0, 0]), (1.4, [0, 0, 0])])},
}}

# charge: упор, корпус откинут, дрожь (цикл 1 с, играет 5 с зарядки)
def jitter(p, a):
    return [a * S(P2 * p * 7), a * S(P2 * p * 5 + 1), 0]
anims['charge'] = {'loop': True, 'animation_length': 1.0, 'bones': {
    'torso': {'rotation': kf(cyc(1.0, 10, lambda p: [-7 + jitter(p, 0.6)[0], jitter(p, 0.6)[1], 0]))},
    'body': {'position': kf(cyc(1.0, 10, lambda p: [0, -2.0, 0]))},
    'leg_right': {'rotation': kf(cyc(1.0, 2, lambda p: [-8, 0, 6]))},
    'shin_right': {'rotation': kf(cyc(1.0, 2, lambda p: [14, 0, 0]))},
    'foot_right': {'rotation': kf(cyc(1.0, 2, lambda p: [-6, 0, -6]))},
    'leg_left': {'rotation': kf(cyc(1.0, 2, lambda p: [-8, 0, -6]))},
    'shin_left': {'rotation': kf(cyc(1.0, 2, lambda p: [14, 0, 0]))},
    'foot_left': {'rotation': kf(cyc(1.0, 2, lambda p: [-6, 0, 6]))},
    'arm_right': {'rotation': kf(cyc(1.0, 2, lambda p: [-12, 0, -14]))},
    'arm_left': {'rotation': kf(cyc(1.0, 2, lambda p: [-12, 0, 14]))},
    'head': {'rotation': kf(cyc(1.0, 2, lambda p: [6, 0, 0]))},
}}

# beam: отдача луча (цикл 0,3 с, играет 3 с)
anims['beam'] = {'loop': True, 'animation_length': 0.3, 'bones': {
    'torso': {'rotation': kf(cyc(0.3, 4, lambda p: [-4 + 1.2 * S(P2 * p), 0.8 * S(P2 * p * 2), 0])),
              'position': kf(cyc(0.3, 4, lambda p: [0, 0, 0.6 + 0.5 * S(P2 * p)]))},
    'body': {'position': kf(cyc(0.3, 2, lambda p: [0, -2.0, 0]))},
    'leg_right': {'rotation': kf(cyc(0.3, 2, lambda p: [-8, 0, 6]))},
    'shin_right': {'rotation': kf(cyc(0.3, 2, lambda p: [14, 0, 0]))},
    'foot_right': {'rotation': kf(cyc(0.3, 2, lambda p: [-6, 0, -6]))},
    'leg_left': {'rotation': kf(cyc(0.3, 2, lambda p: [-8, 0, -6]))},
    'shin_left': {'rotation': kf(cyc(0.3, 2, lambda p: [14, 0, 0]))},
    'foot_left': {'rotation': kf(cyc(0.3, 2, lambda p: [-6, 0, 6]))},
    'arm_right': {'rotation': kf(cyc(0.3, 2, lambda p: [-12, 0, -14]))},
    'arm_left': {'rotation': kf(cyc(0.3, 2, lambda p: [-12, 0, 14]))},
}}

# missiles: блоки на плечах поднимаются и вздрагивают от пусков
anims['missiles'] = {'animation_length': 1.6, 'bones': {
    'pod_right': {'rotation': kf([(0, [0, 0, 0]), (0.25, [-18, 0, 0]), (0.4, [-15, 0, 0]), (0.55, [-19, 0, 0]), (0.7, [-15, 0, 0]),
                                  (0.85, [-19, 0, 0]), (1.25, [-18, 0, 0]), (1.6, [0, 0, 0])])},
    'pod_left': {'rotation': kf([(0, [0, 0, 0]), (0.25, [-18, 0, 0]), (0.45, [-15, 0, 0]), (0.6, [-19, 0, 0]), (0.75, [-15, 0, 0]),
                                 (0.9, [-19, 0, 0]), (1.25, [-18, 0, 0]), (1.6, [0, 0, 0])])},
    'torso': {'rotation': kf([(0, [0, 0, 0]), (0.3, [-2, 0, 0]), (1.6, [0, 0, 0])])},
}}

# gun: отдача пулемёта
anims['gun'] = {'animation_length': 0.5, 'bones': {
    'forearm_left': {'position': kf([(0, [0, 0, 0]), (0.05, [0, 0, 1.2]), (0.15, [0, 0, 0.3]), (0.2, [0, 0, 1.0]), (0.3, [0, 0, 0.2]), (0.5, [0, 0, 0])]),
                     'rotation': kf([(0, [0, 0, 0]), (0.05, [-2, 0, 0]), (0.2, [-1.5, 0, 0]), (0.5, [0, 0, 0])])},
    'arm_left': {'rotation': kf([(0, [-10, 0, 0]), (0.5, [0, 0, 0])])},
}}

# death: титан рассыпается — дрожь, отваливаются блоки, голова, руки; ноги подламываются, корпус падает
anims['death'] = {'loop': 'hold_on_last_frame', 'animation_length': 5.0, 'bones': {
    'torso': {'rotation': kf([(0, [0, 0, 0]), (0.2, [-3, 2, -2]), (0.4, [2, -2, 2]), (0.6, [-3, 3, -1]), (0.8, [2, -1, 2]),
                              (2.0, [6, 4, -6]), (3.2, [28, 8, -10]), (4.0, [55, 10, -14]), (5.0, [58, 10, -14])]),
              'position': kf([(0, [0, 0, 0]), (2.0, [0, -1, 0]), (3.2, [0, -6, -4]), (4.0, [0, -14, -10]), (5.0, [0, -15, -10])])},
    'body': {'position': kf([(0, [0, 0, 0]), (2.4, [0, -2, 0]), (3.4, [0, -10, 0]), (4.0, [0, -18, 0]), (5.0, [0, -19, 0])])},
    'leg_right': {'rotation': kf([(0, [0, 0, 0]), (2.4, [-4, 0, 4]), (3.4, [-35, 0, 12]), (4.0, [-60, 0, 18]), (5.0, [-62, 0, 18])])},
    'shin_right': {'rotation': kf([(0, [0, 0, 0]), (2.4, [6, 0, 0]), (3.4, [55, 0, 0]), (4.0, [95, 0, 0]), (5.0, [96, 0, 0])])},
    'leg_left': {'rotation': kf([(0, [0, 0, 0]), (2.6, [-2, 0, -4]), (3.6, [-28, 0, -10]), (4.2, [-50, 0, -16]), (5.0, [-52, 0, -16])])},
    'shin_left': {'rotation': kf([(0, [0, 0, 0]), (2.6, [4, 0, 0]), (3.6, [50, 0, 0]), (4.2, [88, 0, 0]), (5.0, [90, 0, 0])])},
    'pod_right': {'position': kf([(0, [0, 0, 0]), (0.9, [0, 0, 0]), (1.1, [-3, 4, 1]), (1.6, [-10, -14, 3]), (2.0, [-13, -40, 4]), (2.2, [-14, -44, 4]), (5.0, [-14, -44, 4])]),
                  'rotation': kf([(0, [0, 0, 0]), (0.9, [0, 0, 0]), (1.6, [30, 0, 40]), (2.0, [70, 0, 90]), (2.2, [80, 0, 95]), (5.0, [80, 0, 95])])},
    'pod_left': {'position': kf([(0, [0, 0, 0]), (1.3, [0, 0, 0]), (1.5, [3, 4, -1]), (2.0, [9, -15, -2]), (2.4, [12, -40, -3]), (2.6, [12, -44, -3]), (5.0, [12, -44, -3])]),
                 'rotation': kf([(0, [0, 0, 0]), (1.3, [0, 0, 0]), (2.0, [-20, 0, -40]), (2.4, [-60, 0, -85]), (2.6, [-65, 0, -90]), (5.0, [-65, 0, -90])])},
    'head': {'position': kf([(0, [0, 0, 0]), (1.6, [0, 0, 0]), (1.8, [0, 3, -2]), (2.4, [2, -20, -8]), (2.9, [3, -40, -12]), (3.1, [3, -42, -12]), (5.0, [3, -42, -12])]),
             'rotation': kf([(0, [0, 0, 0]), (1.6, [0, 0, 0]), (2.4, [60, 20, 10]), (2.9, [110, 30, 15]), (5.0, [110, 30, 15])])},
    'arm_right': {'position': kf([(0, [0, 0, 0]), (2.2, [0, 0, 0]), (2.4, [-2, 2, 0]), (3.0, [-6, -20, 0]), (3.4, [-8, -24, 0]), (5.0, [-8, -24, 0])]),
                  'rotation': kf([(0, [0, 0, 0]), (2.2, [0, 0, 0]), (3.0, [20, 0, -50]), (3.4, [30, 0, -80]), (5.0, [30, 0, -80])])},
    'arm_left': {'position': kf([(0, [0, 0, 0]), (2.6, [0, 0, 0]), (2.8, [2, 2, 0]), (3.4, [6, -18, 0]), (3.8, [8, -22, 0]), (5.0, [8, -22, 0])]),
                 'rotation': kf([(0, [0, 0, 0]), (2.6, [0, 0, 0]), (3.4, [10, 0, 50]), (3.8, [20, 0, 80]), (5.0, [20, 0, 80])])},
}}

animation = {'format_version': '1.8.0', 'animations': {}}
for name, a in anims.items():
    out = {}
    if a.get('loop') is True:
        out['loop'] = True
    elif a.get('loop'):
        out['loop'] = a['loop']
    out['animation_length'] = a['animation_length']
    out['bones'] = a['bones']
    animation['animations']['animation.%s.%s' % (ID, name)] = out

# ------------------------------------------------------------------ .bbmodel (Blockbench, формат GeckoLib)

def uid(name):
    return str(uuid.uuid5(uuid.NAMESPACE_URL, 'vivacore/mech_titan/' + name))


def bb_vec(v):
    return [-v[0], v[1], v[2]]


elements, groups, nodes = [], [], {}
for b in ORDER:
    is_locator = b.name.startswith('muzzle_')
    if is_locator:
        el = {'name': b.name, 'position': bb_vec(b.pivot), 'rotation': [0, 0, 0], 'ignore_inherited_scale': False,
              'visibility': True, 'locked': False, 'scope': 0, 'uuid': uid(b.name), 'type': 'locator'}
        elements.append(el)
        nodes[b.name] = {'uuid': None, 'locator': el['uuid'], 'children': []}
        continue
    g = {'name': b.name, 'origin': bb_vec(b.pivot), 'color': 0, 'rotation': [0, 0, 0], 'reset': False, 'shade': True,
         'mirror_uv': False, 'selected': False, 'visibility': True, 'export': True, 'autouv': 0, 'isOpen': False,
         'locked': False, 'scope': 0, 'uuid': uid('group/' + b.name), 'primary_selected': False}
    groups.append(g)
    node = {'uuid': g['uuid'], 'children': []}
    nodes[b.name] = node
    for k, c in enumerate(b.cubes):
        ox, oy, oz = c['origin']
        w, h, d = c['size']
        faces = {}
        for f in FACES:
            u, v, tw, th = c['uv'][f]
            bf = {'east': 'west', 'west': 'east'}.get(f, f)  # x зеркален
            faces[bf] = {'uv': [u, v, u + tw, v + th], 'texture': 0}
        el = {'name': '%s_%d' % (b.name, k), 'box_uv': False, 'render_order': 'default', 'locked': False,
              'allow_mirror_modeling': True, 'from': [-(ox + w), oy, oz], 'to': [-ox, oy + h, oz + d],
              'autouv': 0, 'color': k % 8, 'origin': bb_vec(b.pivot), 'faces': faces, 'type': 'cube',
              'uuid': uid('cube/%s/%d' % (b.name, k))}
        if c['inflate']:
            el['inflate'] = c['inflate']
        elements.append(el)
        node['children'].append(el['uuid'])
outliner = []
for b in ORDER:
    n = nodes[b.name]
    item = n['locator'] if n.get('locator') else n
    if b.parent is None:
        outliner.append(item)
    else:
        nodes[b.parent]['children'].append(item)


def strip(n):
    if isinstance(n, str):
        return n
    return {'uuid': n['uuid'], 'isOpen': False, 'children': [strip(c) for c in n['children']]}


outliner = [strip(n) for n in outliner]

tex_png = write_png(os.path.join(ASSETS, 'textures', 'entity', ID + '.png'), TEX, TEX, tex)
write_png(os.path.join(ASSETS, 'textures', 'entity', ID + '_glowmask.png'), TEX, TEX, glow)

bb_anims = []
for name, a in anims.items():
    animators = {}
    for bname, chans in a['bones'].items():
        kfs = []
        for ch, frames in chans.items():
            for t, val in frames.items():
                vec = val['post']['vector']
                if ch == 'rotation':
                    vec = [-vec[0], -vec[1], vec[2]]
                else:
                    vec = [-vec[0], vec[1], vec[2]]
                kfs.append({'channel': ch, 'data_points': [{'x': str(vec[0]), 'y': str(vec[1]), 'z': str(vec[2])}],
                            'uuid': uid('kf/%s/%s/%s/%s' % (name, bname, ch, t)), 'time': float(t), 'color': -1,
                            'interpolation': 'catmullrom'})
        animators[uid('group/' + bname)] = {'name': bname, 'type': 'bone', 'rotation_global': False,
                                            'quaternion_interpolation': False, 'keyframes': kfs}
    loop = a.get('loop')
    bb_anims.append({'uuid': uid('anim/' + name), 'name': 'animation.%s.%s' % (ID, name),
                     'loop': 'loop' if loop is True else ('hold' if loop else 'once'), 'override': False,
                     'length': a['animation_length'], 'snapping': 24, 'selected': False, 'saved': True, 'path': '',
                     'anim_time_update': '', 'blend_weight': '', 'start_delay': '', 'loop_delay': '',
                     'animators': animators})

bbmodel = {
    'meta': {'format_version': '5.0', 'model_format': 'geckolib_model', 'box_uv': False},
    'name': ID, 'model_identifier': ID, 'visible_box': [4, 4.5, 2], 'variable_placeholders': '',
    'variable_placeholder_buttons': [], 'timeline_setups': [], 'unhandled_root_fields': {},
    'geckolib_modid': 'vivacore', 'geckolib_model_type': 'entity', 'geckolib_filepath_cache': {},
    'resolution': {'width': TEX, 'height': TEX}, 'elements': elements, 'groups': groups, 'outliner': outliner,
    'textures': [{'name': ID, 'path': '', 'folder': '', 'namespace': '', 'id': '0', 'group': '', 'scope': 0,
                  'width': TEX, 'height': TEX, 'uv_width': TEX, 'uv_height': TEX, 'particle': False,
                  'use_as_default': False, 'layers_enabled': False, 'sync_to_project': '', 'file_format': 'png',
                  'render_mode': 'default', 'render_sides': 'auto', 'wrap_mode': 'limited', 'pbr_channel': 'color',
                  'fps': 7, 'frame_time': 1, 'frame_order_type': 'loop', 'frame_order': '', 'frame_interpolate': False,
                  'visible': True, 'internal': True, 'saved': False, 'uuid': uid('texture'),
                  'source': 'data:image/png;base64,' + base64.b64encode(tex_png).decode('ascii')}],
    'animations': bb_anims,
}

with open(os.path.join(ASSETS, 'geo', 'entity', ID + '.geo.json'), 'w', encoding='utf-8') as f:
    json.dump(geo, f, indent=1)
with open(os.path.join(ASSETS, 'animations', 'entity', ID + '.animation.json'), 'w', encoding='utf-8') as f:
    json.dump(animation, f, indent=1)
with open(os.path.join(ROOT, 'art', 'models', ID + '.bbmodel'), 'w', encoding='utf-8') as f:
    json.dump(bbmodel, f)

cubes = sum(len(b.cubes) for b in ORDER)
top = max(c['origin'][1] + c['size'][1] for b in ORDER for c in b.cubes)
print('костей %d, кубов %d, высота модели %.1f px; анимации: %s' % (len(ORDER), cubes, top, ', '.join(anims)))
for b in ORDER:
    if b.name.startswith('muzzle_'):
        print('  %s %s' % (b.name, b.pivot))
