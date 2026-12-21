"""Текстура шапки старосты (21.12): слева красное сукно, справа белый мех. Без PIL: png собирается вручную.
Запуск: python art/elder/make_hat.py → src/main/resources/assets/vivacore/textures/entity/elder_hat.png"""
import struct, zlib, random, pathlib

W, H = 64, 32
random.seed(7)
rows = []
for y in range(H):
    row = bytearray([0])
    for x in range(W):
        if x < 32:
            base = (176, 38, 40) if (x + y) % 5 else (150, 28, 32)  # сукно с косой полосой
        else:
            base = (238, 234, 226)
        n = random.randint(-8, 8)
        row += bytes(max(0, min(255, c + n)) for c in base) + b'\xff'
    rows.append(bytes(row))

def chunk(t, d):
    return struct.pack('>I', len(d)) + t + d + struct.pack('>I', zlib.crc32(t + d) & 0xffffffff)

png = b'\x89PNG\r\n\x1a\n' + chunk(b'IHDR', struct.pack('>IIBBBBB', W, H, 8, 6, 0, 0, 0)) \
    + chunk(b'IDAT', zlib.compress(b''.join(rows), 9)) + chunk(b'IEND', b'')
out = pathlib.Path(__file__).resolve().parents[2] / 'src/main/resources/assets/vivacore/textures/entity/elder_hat.png'
out.write_bytes(png)
print(out, len(png))
