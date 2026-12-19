"""Иконки журнала 16×16 (заготовки, Батыр может перерисовать). Запуск: python -I tools/journal/gen_textures.py"""
import os, struct, zlib

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', 'src', 'main', 'resources', 'assets', 'vivacore', 'textures', 'item')
PAL = {'.': None, 'k': '17181c', 'd': '2b2d34', 'g': '454852', 'l': '6b6f7c', 'y': 'f2b417', 'o': 'b87a0c', 'r': 'ff4a3c', 'w': 'fff1b8',
       'b': '2e4668', 'B': '3f5f8c', 'n': '1d2c44', 'p': 'e9dfc3', 'P': 'cbbd97', 's': '8c7f5e', 'c': 'c9a24a',
       'h': '4a3a2c', 'H': '63503c', 'e': '2f241b', 'm': '8a2f3f', 'M': 'b8485a', 'v': '5c1c2b', 't': 'd98a86'}
ART = {
    'memory_module': '''
................
...kkkkkkkkkk...
..kggggggggggk..
..kglllllllldk..
..kgyyyyyyyydk..
..kgykkkkkkydk..
..kgykrrwrkydk..
..kgykkkkkkydk..
..kgyyyyyyyydk..
..kgddddddoodk..
..kgdldldldldk..
..kgddddddoodk..
..kddddddddddk..
...kykykykyyk...
...kokokokook...
................''',
    'crew_diary': '''
................
...nnnnnnnnnn...
..nBBBBBBBBBbn..
..nBbbbbbbbbbnP.
..nBbccccccbbnp.
..nBbcppppcbbnP.
..nBbcpsspcbbnp.
..nBbccccccbbnP.
..nBbbbbbbbbbnp.
..nBbbbbbbbbbnP.
..nBbbccccbbbnp.
..nBbbbbbbbbbnP.
..nbbbbbbbbbbnp.
..nPpPpPpPpPpPp.
...nnnnnnnnnn...
................''',
    'infected_diary': '''
................
...eeeeeeeeee...
..eHHHHHHHHmMe..
..eHhhhhhmMMtMP.
..eHhppphhmMMmp.
..eHhpsshhhmmvP.
..eHhhhhhhhhhes.
..eHmhhhhhhhheP.
..emMmhhhhhhhes.
..eMtMmhhhmhheP.
..emMMvhhmMmhes.
..evmmhhhhvhheP.
..ehhhhhhhhhhes.
..ePsPpPsPpPmPp.
...eeeeeeeevmv..
................''',
}
for name, art in ART.items():
    rows = art.strip('\n').split('\n')
    assert len(rows) == 16 and all(len(r) == 16 for r in rows), (name, [len(r) for r in rows])
    raw = b''
    for r in rows:
        raw += b'\0'
        for ch in r:
            c = PAL[ch]
            raw += b'\0\0\0\0' if c is None else bytes.fromhex(c) + b'\xff'
    chunk = lambda t, d: struct.pack('>I', len(d)) + t + d + struct.pack('>I', zlib.crc32(t + d))
    with open(os.path.join(OUT, name + '.png'), 'wb') as f:
        f.write(b'\x89PNG\r\n\x1a\n' + chunk(b'IHDR', struct.pack('>IIBBBBB', 16, 16, 8, 6, 0, 0, 0)) + chunk(b'IDAT', zlib.compress(raw, 9)) + chunk(b'IEND', b''))
    with open(os.path.join(OUT, '..', '..', 'models', 'item', name + '.json'), 'w', encoding='utf-8', newline='\n') as f:
        f.write('{\n  "parent": "minecraft:item/generated",\n  "textures": {\n    "layer0": "vivacore:item/%s"\n  }\n}\n' % name)
