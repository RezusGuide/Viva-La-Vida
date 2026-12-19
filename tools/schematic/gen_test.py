# -*- coding: utf-8 -*-
"""Тестовый чертёж Create «Навес у дороги» 5×5×5 (задача 23, п. 5). Запуск: python -I -X utf8 tools/schematic/gen_test.py"""
import gzip, os, struct

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', 'src', 'main', 'resources', 'data', 'vivacore', 'schematics', 'vlv_shelter.nbt')
s = lambda t: struct.pack('>H', len(t.encode())) + t.encode()


def tag(v):
    """(тип, байты) значения NBT: int, str, list, dict."""
    if isinstance(v, int): return 3, struct.pack('>i', v)
    if isinstance(v, str): return 8, s(v)
    if isinstance(v, list):
        items = [tag(x) for x in v]
        return 9, bytes([items[0][0] if items else 0]) + struct.pack('>i', len(items)) + b''.join(b for _, b in items)
    return 10, b''.join(bytes([t]) + s(k) + b for k, (t, b) in ((k, tag(x)) for k, x in v.items())) + b'\0'


palette, blocks = [], []


def put(x, y, z, name, **props):
    e = {'Name': 'minecraft:' + name, **({'Properties': {k: str(v) for k, v in props.items()}} if props else {})}
    if e not in palette: palette.append(e)
    blocks.append({'pos': [x, y, z], 'state': palette.index(e)})


for x in range(5):
    for z in range(5):
        put(x, 0, z, 'cobblestone')
        put(x, 4, z, 'spruce_slab', type='bottom', waterlogged='false')
for x in (0, 4):
    for z in (0, 4):
        for y in (1, 2, 3): put(x, y, z, 'oak_log', axis='y')
put(2, 3, 2, 'lantern', hanging='true', waterlogged='false')
for x in (1, 2, 3): put(x, 1, 4, 'oak_stairs', facing='south', half='bottom', shape='straight', waterlogged='false')
put(4, 1, 2, 'barrel', facing='up', open='false')
t, b = tag({'DataVersion': 3955, 'size': [5, 5, 5], 'palette': palette, 'blocks': blocks, 'entities': []})
with open(OUT, 'wb') as f:
    f.write(gzip.compress(bytes([t]) + s('') + b, mtime=0))
print('блоков:', len(blocks))
