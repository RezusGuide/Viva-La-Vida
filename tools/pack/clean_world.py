"""Чистый мир к запуску: КОПИЯ мира без следов игроков пробной игры. Исходный мир только читает.

  python -I -X utf8 tools/pack/clean_world.py <мир> <новая папка>      # копия и чистка
  python -I -X utf8 tools/pack/clean_world.py --scan <мир>             # только показать, где остались игроки

Остаются: ландшафт, постройки, деревня с жителями, место крушения, дальняя прорисовка. Подробно: docs/launch-archives.md.
"""
import gzip, re, shutil, struct, sys, zlib
from pathlib import Path

INST = 'PrismLauncher/instances'
# Целиком: данные игроков, команды, квесты, скины, добыча Lootr, очередь событий, заказы.
REMOVE = ['playerdata', 'advancements', 'stats', 'quickskin', 'ftbquests', 'astages/player', 'astages/username_to_uuid.json',
          'astages/uuid_to_username.json', 'data/lootr', 'data/borya_local_companions.dat', 'data/vivacore_story_events.dat', 'data/vivacore_events.dat',
          'data/vivacore_event_rewards.dat', 'data/vivacore_orders.dat', 'data/vivacore_homes.dat', 'data/vivacore_feats.dat', 'data/vivacore_papers.dat',
          'data/create_mobile_packages_player_name_cache.dat', 'level.dat_old', 'session.lock']
# Данные Viva Core, которые остаются (часть — после правки ниже). Все прочие data/vivacore_*.dat убираются: стадия, события, бумаги и
# назначение строителя, программа ОРИОНа, Нексус и фронт, проект, стержни, гарнизон, дружба — в новом мире всё начинается с нуля.
VIVA_KEEP = {'vivacore_structures': 'места крушения, лаборатории, трюма и Нексуса', 'vivacore_residents': 'жители и их кровати',
             'vivacore_village': 'точка, границы и дом старосты', 'vivacore_reputation': 'здания и дорожки деревни', 'vivacore_shop': 'прилавок'}
# Чужие файлы, где данных игроков нет (смотрел 23.12). Чего нет ни здесь, ни в REMOVE — скрипт назовёт, а не удалит молча.
KNOWN = ['ftbteams/', 'ftbchunks/', 'region/', 'entities/', 'poi/', 'dimensions/', 'DIM-1/', 'DIM1/', 'vss-lod/', 'sublevels/', 'datapacks/', 'serverconfig/', 'aeroclaims/', 'level.dat',
         'mfix_stronghold_cache_v2.nbt', 'kubejs_persistent_data.nbt', 'astages/server/', 'data/mezz_config/', 'data/collective/', 'data/lss-timestamps.bin']
KNOWN += ['data/' + n for n in '''Difficulty aeronautics_unloaded_balloons alexscaves_citadel_world_data alexsmobs_world_data beltborne_lanterns_belts
    blueprint_storage borya_local_placed_resources borya_local_placement_owners chromeware_mimics chunks create_aeronautics_automated_logistics_runtime
    create_aeronautics_automated_logistics_ship_body_directory create_mobile_packages_robo_manager create_sa_mapvars diagnostic_tablet drivebysable_network
    gadgets_graphs gadgetsngizmos_guided_tutorial_world irons_lib_data luminous_nether_mapvars neoforge_data_attachments perks raids random_sequences
    ritchiesprojectilelib_chunk_manager sable_sub_level_force_load_tickets scoreboard ship-control-maps tablet_friends'''.split()]
# Квадрат у спавна (vanilla forceload, чанки x −4…9, z −8…5): его ставит Spore Inquisition и при старте поставит снова, docs/load-test.md.
FORCED_X, FORCED_Z = range(-4, 10), range(-8, 6)


class Nbt:
    """Чтение и запись NBT с сохранением типов: значение — [тип, данные]."""

    def __init__(self, raw):
        self.b, self.p = raw, 0
        t = self.u('b')
        self.name = self.s()
        self.root = [t, self.v(t)]

    def u(self, f):
        n = struct.calcsize('>' + f)
        r = struct.unpack('>' + f, self.b[self.p:self.p + n])[0]
        self.p += n
        return r

    def raw(self, n):
        self.p += n
        return self.b[self.p - n:self.p]

    def s(self):
        return self.raw(self.u('H'))

    def v(self, t):
        if t in SIZE:
            return self.raw(SIZE[t])
        if t in ARR:
            n = self.u('i')
            return struct.pack('>i', n) + self.raw(n * ARR[t])
        if t == 8:
            return self.s()
        if t == 9:
            e = self.u('b')
            return [e, [self.v(e) for _ in range(self.u('i'))]]
        o = {}
        while k := self.u('b'):
            n = self.s().decode('utf8', 'surrogateescape')
            o[n] = [k, self.v(k)]
        return o

    def bytes(self):
        return struct.pack('>b', self.root[0]) + struct.pack('>H', len(self.name)) + self.name + dump(*self.root)


SIZE, ARR = {1: 1, 2: 2, 3: 4, 4: 8, 5: 4, 6: 8}, {7: 1, 11: 4, 12: 8}


def dump(t, v):
    if t in SIZE or t in ARR:
        return v
    if t == 8:
        return struct.pack('>H', len(v)) + v
    if t == 9:
        return struct.pack('>bi', v[0], len(v[1])) + b''.join(dump(v[0], x) for x in v[1])
    return b''.join(struct.pack('>bH', x[0], len(k.encode('utf8', 'surrogateescape'))) + k.encode('utf8', 'surrogateescape') + dump(*x) for k, x in v.items()) + b'\0'


def edit(path, change):
    n = Nbt(gzip.decompress(path.read_bytes()))
    assert n.bytes() == gzip.decompress(path.read_bytes()), f'{path.name}: запись не повторяет чтение'
    change(n.root[1])
    path.write_bytes(gzip.compress(n.bytes()))
    print('  исправлено:', path.name)


def players(world):
    ids = {f.stem for d in ('playerdata', 'stats', 'advancements') for f in (world / d).glob('*') if re.fullmatch(r'[0-9a-f-]{36}', f.stem)}
    names = set()
    f = world / 'astages/uuid_to_username.json'
    if f.exists():
        names = set(re.findall(r': ?"(\w+)"', f.read_text(encoding='utf8')))
    return ids, names


def chunks(path):
    """Распакованные записи файла .mca (сущности, блоки)."""
    b = path.read_bytes()
    for i in range(min(1024, len(b) // 4)):
        at = int.from_bytes(b[i * 4:i * 4 + 3], 'big') * 4096
        if at and at + 5 <= len(b):
            n, kind = struct.unpack('>ib', b[at:at + 5])
            part = b[at + 5:at + 4 + n]
            try:
                yield i, zlib.decompress(part) if kind == 2 else gzip.decompress(part) if kind == 1 else part
            except (zlib.error, OSError):
                print('  не распаковалось:', path.name, i)


def scan(world, ids, names):
    """Где в мире ещё упомянуты игроки. Кроме чанков region — их миллионы блоков, смотрим entities и всё мелкое."""
    needles = [n.encode() for n in ids | names]
    for i in ids:
        h = bytes.fromhex(i.replace('-', ''))
        needles += [h, i.replace('-', '').encode()]
    rx = re.compile(b'|'.join(re.escape(n) for n in needles))
    found = []
    for f in sorted(x for x in world.rglob('*') if x.is_file()):
        rel = f.relative_to(world).as_posix()
        if rel.startswith(('region/', 'vss-lod/', 'poi/')) or f.stat().st_size > 50_000_000:
            continue
        if f.suffix == '.mca':
            for i, b in chunks(f):
                for m in rx.finditer(b):
                    near = b[max(0, m.start() - 3000):m.end() + 3000]
                    found.append((f'{rel} чанк {i}', sorted(set(re.findall(rb'id\x00.([a-z_]+:[a-z_/]+)', near)))[:6]))
        else:
            b = f.read_bytes()
            if b[:2] == b'\x1f\x8b':
                b = gzip.decompress(b)
            if n := len(rx.findall(b)):
                found.append((rel, n))
    for x in found:
        print('  упомянут игрок:', *x)
    print('  мест:', len(found), '(в data/borya_local_placement_owners.dat так и надо: кот не разбирает поставленное руками)')
    return found


def main():
    if sys.argv[1] == '--scan':
        w = Path(sys.argv[2])
        ids, names = players(w)
        print('Игроки:', len(ids), names)
        scan(w, ids, names)
        return
    src, dst = Path(sys.argv[1]), Path(sys.argv[2])
    if dst.exists():
        sys.exit('Папка уже есть: ' + str(dst))
    if INST in dst.resolve().as_posix():
        sys.exit('В инстанс не пишу: сделай копию рядом и перенеси руками')
    ids, names = players(src)
    print('Копирую', src)
    shutil.copytree(src, dst, ignore=shutil.ignore_patterns('session.lock'))
    for r in REMOVE:
        p = dst / r
        if p.is_dir():
            shutil.rmtree(p)
        elif p.exists():
            p.unlink()
        else:
            continue
        print('  убрано:', r)
    server = {f.stem for f in (dst / 'ftbteams/server').glob('*')}  # команда «сервера»: её приваты и загрузка чанков остаются
    for d in ('ftbteams', 'ftbchunks'):
        for f in [x for x in (dst / d).rglob('*') if x.is_file() and x.stem not in server and x.name != 'ftbteams.snbt']:
            f.unlink()
            print('  убрано:', f.relative_to(dst).as_posix())
    print('  приваты команды «сервера»:', ', '.join(server) or 'таких команд в мире нет')
    for f in sorted((dst / 'data').glob('vivacore_*.dat')):
        if f.stem not in VIVA_KEEP:
            f.unlink()
            print('  убрано: data/' + f.name)
    stage = dst / 'astages/server/permanent/server.json'
    if stage.exists() and stage.read_text(encoding='utf8').split() != ['[', '"rozhdenie"', ']']:
        print('  стадия сервера была', ' '.join(stage.read_text(encoding='utf8').split()), '— теперь первая')
        stage.write_text('[\n  "rozhdenie"\n]', encoding='utf8')
    empty = [9, [0, []]]

    def village(root):
        d = root['data'][1]
        for k in ('arrived', 'met', 'introduced', 'again', 'bedGiven', 'plots', 'lands', 'newcomers', 'nextPlot', 'level', 'levelDay'):
            d.pop(k, None)  # нет ключа — мод берёт пустое: рост деревни, участки и новые жители начинаются заново

    def residents(root):
        d = root['data'][1]
        for k in ('morning', 'moves', 'moved', 'came', 'nether'):
            d.pop(k, None)
        for r in d.values():
            if r[0] == 10 and 'home' in r[1]:
                r[1]['home'] = [4, struct.pack('>q', 0)]
                r[1].pop('lodge', None)

    def shop(root):
        d = root['data'][1]
        d['day'], d['used'] = [4, struct.pack('>q', 0)], [10, {}]

    def forced(root):
        d = root['data'][1]
        at = [x for (x,) in struct.iter_unpack('>q', d['Forced'][1][4:])] if 'Forced' in d else []
        xz = {v: ((v & 0xffffffff ^ 0x80000000) - 0x80000000, v >> 32) for v in at}
        left = [v for v in at if xz[v][0] not in FORCED_X or xz[v][1] not in FORCED_Z]
        print(f'  принудительные чанки (forceload): было {len(at)}, снято у спавна {len(at) - len(left)}, осталось {[xz[v] for v in left]}')
        d['Forced'] = [12, struct.pack('>i', len(left)) + b''.join(struct.pack('>q', v) for v in left)]

    def reputation(root):
        d = root['data'][1]
        d['players'], d['gifts'], d['homes'], d['moving'] = empty, empty, [10, {}], empty
        d['placed'] = empty  # блоки, поставленные при строительстве деревни: теперь просто деревня

    def level(root):
        d = root['Data'][1]
        d.pop('Player', None)
        d['DayTime'] = [4, struct.pack('>q', 0)]

    def scores(root):
        d = root['data'][1]
        if 'PlayerScores' in d:
            d['PlayerScores'][1][1] = [x for x in d['PlayerScores'][1][1] if x['Name'][1].decode() not in names]
        for team in d['Teams'][1][1] if 'Teams' in d else []:
            team['Players'][1][1] = [x for x in team['Players'][1][1] if x.decode() not in names]

    edit(dst / 'data/scoreboard.dat', scores)
    edit(dst / 'data/vivacore_village.dat', village)
    edit(dst / 'data/vivacore_reputation.dat', reputation)
    edit(dst / 'data/vivacore_residents.dat', residents)
    for name, change in (('vivacore_shop', shop), ('chunks', forced)):
        if (dst / f'data/{name}.dat').exists():
            edit(dst / f'data/{name}.dat', change)
    edit(dst / 'level.dat', level)
    print('Оставлено из Viva Core:')
    for k, why in VIVA_KEEP.items():
        print('  ', k, '—', why if (dst / f'data/{k}.dat').exists() else 'ФАЙЛА НЕТ')
    unknown = [f.relative_to(dst).as_posix() for f in dst.rglob('*') if f.is_file()]
    unknown = [f for f in unknown if not any(f.startswith(k) for k in KNOWN) and Path(f).stem not in VIVA_KEEP]
    print('Не узнал, оставил как есть — посмотри сам:' if unknown else 'Незнакомых файлов нет.')
    for f in unknown[:60]:
        print('  ?', f)
    print('Проверка: игроков было', len(ids), names)
    scan(dst, ids, names)


main()
