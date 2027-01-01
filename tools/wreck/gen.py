"""Обломки корабля для очагов Меркурия и Венеры: три черновых вида, форму выбирает Батыр.

Корабль один, вдоль оси t: нос 0–9, корпус до 34, двигатели до 42. Вид — это куски корабля, повёрнутые и расставленные.
Пустоту внутри корпуса пишем воздухом, снаружи не пишем ничего: там остаётся земля планеты.
Запуск: python -I -X utf8 tools/wreck/gen.py
"""
import gzip, math, random, struct
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / 'src/main/resources/data/vivacore/structure/wreck'
PAD = 7  # столько нижних слоёв шаблона под землёй; в worldgen/structure/ship_wreck.json start_height = 1 - PAD
AIR = 'minecraft:air'
PANEL, DENT, BURNT, VENT = ('vivacore:hull_' + n for n in ('panel', 'panel_dented', 'panel_burnt', 'vent'))
BARREL = 'minecraft:barrel|facing=up,open=false'
LOOT = 'vivacore:chests/ship_wreck'
R = 5.4


def noise(seed):
    rnd = random.Random(seed)
    waves = [(rnd.uniform(.25, .6), rnd.uniform(.25, .6), rnd.uniform(.25, .6), rnd.uniform(0, 6.3)) for _ in range(7)]
    return lambda x, y, z: sum(math.sin(a * x + b * y * (-1) ** i + c * z + d) for i, (a, b, c, d) in enumerate(waves)) / 7


def radius(t):
    if t < 0 or t > 42: return 0
    if t < 9: return 1.2 + (R - 1.2) * math.sin(t / 9 * math.pi / 2)
    if t < 34: return R
    if t < 38: return R - (t - 34) * .35
    return 2.6 + (t - 38) * .45


class Site:
    def __init__(self, seed):
        self.b, self.doors, self.rnd, self.n, self.m = {}, set(), random.Random(seed), noise(seed), noise(seed + 99)

    def part(self, at, yaw=0, pitch=0, roll=0, t0=0, t1=42, tear0=0, tear1=0, holes=.62, walls=(), whole=(0, 0), deck=True, fins=True):
        """Кусок корабля от t0 до t1; середина куска стоит в at. tear — насколько рваный край, walls — переборки с проходом,
        whole — отсек без пробоин: закрыл проход, и он держит воздух (дело Венеры)."""
        ya, pi, ro = (math.radians(a) for a in (yaw, pitch, roll))
        mid, half = (t0 + t1) / 2, (t1 - t0) / 2 + 9
        cy, sy, cp, sp, cr, sr = math.cos(ya), math.sin(ya), math.cos(pi), math.sin(pi), math.cos(ro), math.sin(ro)
        for x in range(int(at[0] - half), int(at[0] + half) + 1):
            for y in range(int(at[1] - half), int(at[1] + half) + 1):
                for z in range(int(at[2] - half), int(at[2] + half) + 1):
                    dx, dy, dz = x - at[0], y - at[1], z - at[2]
                    dx, dz = dx * cy + dz * sy, -dx * sy + dz * cy
                    dx, dy = dx * cp + dy * sp, -dx * sp + dy * cp
                    v, w = dy * cr + dz * sr, -dy * sr + dz * cr
                    t = dx + mid
                    a, r = math.atan2(v, w), math.hypot(v, w)
                    edge = math.sin(a * 3 + t0) * .5 + math.sin(a * 7) * .3
                    lo, hi = t0 + tear0 * (edge + .5), t1 - tear1 * (edge + .5)
                    if not lo <= t <= hi: continue
                    big = radius(t)
                    fin = fins and 33 < t < 42 and big < r < big + 4 - abs(t - 38) * .5 and min(abs(v), abs(w)) < .6
                    if fin: self.b[x, y, z] = DENT if self.n(x, y, z) > .2 else PANEL; continue
                    if r > big: continue
                    near = min(t - lo if tear0 else 99, hi - t if tear1 else 99)
                    shell = r > big - 1.15 or t < 1.2 or 37 < t < 38.2
                    if shell:
                        if t > 38 and r < big - 1.15: continue
                        if self.n(x, y, z) > holes and 9 < t < 34 and not whole[0] <= t <= whole[1]: self.b[x, y, z] = AIR; continue
                        self.b[x, y, z] = self.skin(x, y, z, t, near)
                    elif any(abs(t - k) < .55 for k in walls):
                        self.b[x, y, z] = self.door(x, y, z) if abs(w) < 1.1 and -2.4 < v < .6 else self.skin(x, y, z, t, 9)
                    elif deck and v < -2.4:
                        self.b[x, y, z] = VENT if abs(w) < .6 else self.skin(x, y, z, 1, near)
                    elif t < 38: self.b[x, y, z] = AIR

    def door(self, x, y, z):
        self.doors.add((x, y, z))
        return AIR

    def skin(self, x, y, z, t, near):
        k = self.m(x, y, z) + self.rnd.uniform(-.12, .12)
        if near < 2.2 and self.rnd.random() < .75 or t > 38 or k > .42: return BURNT
        if 9 < t < 34 and int(t) % 8 == 0: return VENT
        return DENT if k > .05 else PANEL

    def breach(self, at, r):
        """Пробоина: вход с земли."""
        for p, v in self.b.items():
            if v.startswith('vivacore:hull') and math.dist(p, at) < r: self.b[p] = AIR

    def scrap(self, at, spread, count, ground):
        """Мелочь вокруг: куски обшивки, наполовину в земле."""
        for _ in range(count):
            a, r = self.rnd.uniform(0, 6.3), spread * math.sqrt(self.rnd.uniform(.1, 1))
            x, z = int(at[0] + math.cos(a) * r), int(at[1] + math.sin(a) * r)
            for i in range(self.rnd.randint(1, 4)):
                p = (x + self.rnd.randint(0, 1), ground + self.rnd.randint(-1, 0), z + self.rnd.randint(0, 1))
                if p not in self.b: self.b[p] = self.rnd.choice((BURNT, DENT, DENT, PANEL))

    def furnish(self, crates, consoles, lamps, cables):
        """Обстановка: на полу под крышей, у стен."""
        solid = lambda p: self.b.get(p, AIR).startswith('vivacore:hull')
        floors = [p for p, v in self.b.items() if v == AIR and solid((p[0], p[1] - 1, p[2])) and self.b.get((p[0], p[1] + 1, p[2])) == AIR
                  and any(solid((p[0], p[1] + i, p[2])) for i in range(2, 10))]
        floors.sort(); self.rnd.shuffle(floors)
        side = {'north': (0, 0, 1), 'south': (0, 0, -1), 'west': (1, 0, 0), 'east': (-1, 0, 0)}  # facing — от стены
        def wall(p): return [f for f, d in side.items() if solid((p[0] + d[0], p[1], p[2] + d[2]))]
        for name, n in (('supply_crate', crates), ('dead_console', consoles)):
            for p in [p for p in floors if wall(p) and self.b[p] == AIR][:n]:
                self.b[p] = 'vivacore:' + name + ('' if name == 'supply_crate' else '|facing=' + wall(p)[0])
        self.b[[p for p in floors if wall(p) and self.b[p] == AIR][-1]] = BARREL  # одна на обломок (решение Геймдизайнера)
        high = sorted(p for p, v in self.b.items() if v == AIR and wall(p) and self.b.get((p[0], p[1] - 1, p[2])) == AIR and self.b.get((p[0], p[1] - 2, p[2])) == AIR)
        self.rnd.shuffle(high)
        for name, n in (('emergency_light_red', lamps), ('cable_bundle', cables)):
            for p in high[:n]: self.b[p] = f'vivacore:{name}|facing={wall(p)[0]}'
            high = high[n:]

    def save(self, name):
        keep = {p: v for p, v in self.b.items() if p[1] >= 0}
        lo = [min(p[i] for p in keep) for i in (0, 2)]
        blocks = {(x - lo[0], y, z - lo[1]): v for (x, y, z), v in keep.items()}
        size = [max(p[i] for p in blocks) + 1 for i in range(3)]
        assert max(size) <= 48, (name, size)
        palette = sorted(set(blocks.values()))
        text = lambda s: struct.pack('>H', len(s.encode())) + s.encode()
        tag = lambda t, n, body: bytes([t]) + text(n) + body
        ints = lambda v: b'\x03' + struct.pack('>i', len(v)) + struct.pack('>%di' % len(v), *v)
        def state(v):
            n, _, props = v.partition('|')
            out = tag(8, 'Name', text(n))
            if props: out += tag(10, 'Properties', b''.join(tag(8, *(lambda k, w: (k, text(w)))(*q.split('='))) for q in props.split(',')) + b'\0')
            return out + b'\0'
        chest = tag(10, 'nbt', tag(8, 'id', text('minecraft:barrel')) + tag(8, 'LootTable', text(LOOT)) + b'\0')
        body = tag(3, 'DataVersion', struct.pack('>i', 3955)) + tag(9, 'size', ints(size)) + tag(9, 'entities', b'\0' + struct.pack('>i', 0))
        body += tag(9, 'palette', b'\x0a' + struct.pack('>i', len(palette)) + b''.join(state(v) for v in palette))
        body += tag(9, 'blocks', b'\x0a' + struct.pack('>i', len(blocks)) + b''.join(
            tag(9, 'pos', ints(p)) + tag(3, 'state', struct.pack('>i', palette.index(v))) + (chest if v == BARREL else b'') + b'\0' for p, v in sorted(blocks.items())))
        OUT.mkdir(parents=True, exist_ok=True)
        (OUT / f'{name}.nbt').write_bytes(gzip.compress(tag(10, '', body + b'\0'), mtime=0))
        print(name, size, len([v for v in blocks.values() if v != AIR]), 'блоков')
        return blocks, size


def split():
    """Разломан пополам: корпус лёг на брюхо, хвост отвернуло в сторону."""
    s = Site(11)
    s.part((14, PAD + 2, 14), yaw=8, pitch=-4, t0=0, t1=22, tear1=3, walls=(15,), whole=(0, 15.6))
    s.part((36, PAD + 2.4, 21), yaw=38, pitch=5, roll=14, t0=24, t1=42, tear0=3, holes=.6)
    s.scrap((27, 16), 9, 16, PAD)
    s.furnish(4, 3, 5, 8)
    return s


def nose():
    """Воткнулся носом: корпус торчит из земли, рядом кусок двигателей."""
    s = Site(23)
    s.part((12, PAD + 9, 14), yaw=20, pitch=62, t0=0, t1=31, tear1=5, walls=(11, 21), whole=(0, 21.6), holes=.55, deck=False)
    s.breach((6, PAD + 1, 17), 2.6)
    s.part((33, PAD + 1.6, 20), yaw=70, pitch=6, roll=30, t0=30, t1=42, tear0=3, holes=.7)
    s.scrap((20, 16), 14, 22, PAD)
    s.furnish(3, 2, 6, 8)
    return s


def pods():
    """Рассыпался на отсеки: нос, жилой отсек и двигатели лежат порознь."""
    s = Site(37)
    s.part((9, PAD + 1.5, 9), yaw=-30, pitch=-7, t0=0, t1=13, tear1=2, holes=.7)
    s.part((25, PAD + 2.2, 24), yaw=25, pitch=2, roll=8, t0=13, t1=27, tear0=1, tear1=2.5, walls=(14.5, 23.5), whole=(14, 24))
    s.part((38, PAD + 1.8, 9), yaw=80, pitch=9, roll=-20, t0=29, t1=42, tear0=3, holes=.6)
    s.scrap((24, 15), 17, 30, PAD)
    s.furnish(5, 3, 6, 9)
    return s


if __name__ == '__main__':
    for make in (split, nose, pods):
        make().save(make.__name__)
