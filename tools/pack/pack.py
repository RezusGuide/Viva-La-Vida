"""Архивы к запуску: клиент для друзей (импорт в Prism) и «сервер» для хостинга. Инстанс только читает.

  python -I -X utf8 tools/pack/pack.py [client] [server] [--out ПАПКА] [--world ПАПКА | --no-world] [--check]

Без client/server — оба. --world — взять мир не из «сервера», а из этой папки (чистая копия); в архиве он всё равно world/.
--check — только проверить готовые архивы в --out, с тем же --world. Подробно: docs/launch-archives.md.
"""
import argparse, fnmatch, hashlib, os, re, shutil, socket, struct, sys, time, zipfile
from pathlib import Path

HERE = Path(__file__).resolve().parent
INST = Path(os.environ['APPDATA']) / 'PrismLauncher/instances/Viva La Vida'
CLIENT, SERVER = INST / 'minecraft', INST / 'сервер'
ADDRESS = 'd2pt.ru:25565'
OPERATORS = {'Rezus_MC'}
# с чем «сервер» уходит на хостинг; поменяли настройку намеренно — поменять и здесь
PROPERTIES = {'server-ip': '0.0.0.0', 'server-port': '25565', 'view-distance': '8', 'simulation-distance': '10', 'online-mode': 'false',
              'white-list': 'false', 'difficulty': 'normal', 'pvp': 'true', 'allow-flight': 'true', 'spawn-protection': '0',
              'max-tick-time': '-1', 'max-players': '10'}
VOICE = {'port': '24454', 'bind_address': ''}
PTT = 'key.keyboard.caps.lock'
CLIENT_ZIP, SERVER_ZIP = 'Viva La Vida - клиент.zip', 'Viva La Vida - сервер.zip'
README = HERE.parent.parent / 'docs/friends.md'

# Что берём: всё, чего здесь нет, в архив не попадает (белый список).
CLIENT_TAKE = ['mods', 'config', 'defaultconfigs', 'kubejs', 'resourcepacks', 'shaderpacks', 'datapacks', 'schematics', 'data',
               'ESM/soundsMuffled.dat', 'icon.png', 'options.txt', 'servers.dat']
SERVER_TAKE = ['mods', 'config', 'defaultconfigs', 'kubejs', 'libraries', 'datapacks', 'patchouli_books', 'schematics',
               'moonlight-global-datapacks', 'ldlib2', 'ntgl', 'server.properties', 'user_jvm_args.txt', 'start.sh', 'start.bat', 'run.sh', 'run.bat',
               'ops.json', 'whitelist.json', 'banned-ips.json', 'banned-players.json', 'eula.txt']
# Что из взятого выбрасываем в обоих архивах.
DROP = ['*.bak', '*.bak.*', '*.bak-*', '*.old', '*.log', '*.log.gz', '*.tmp', '*/session.lock', '*/crash-reports/*', '*/logs/*', '*/screenshots/*']
PERSONAL = ['config/quickskin_preferences.json', 'config/quickskin-client.json', 'config/gadgetsngizmos/versioned_popups.json', 'config/quickskin-skins/*', 'config/sounds/chat.json', 'config/jei/world/*', 'config/sodium-fingerprint.json',
            'config/voicechat/username-cache.json', 'config/voicechat/player-volumes.properties', 'config/plasmovoice/client.toml', 'config/spark/tmp*',
            'config/plasmovoice/server/voice_mutes.json']
# Настройки мира Viva Core у клиента старые и нужны только в одиночной игре: без файла мод впишет новые числа сам.
CLIENT_DROP = ['config/vivacore-server.toml', 'config/vivacore-village-server.toml']
STORED = {'.jar', '.zip', '.png', '.apng', '.ogg', '.mca', '.sst', '.db', '.gz', '.disabled'}
# Убраны решением Батыра: ragdoll ронял игру (29.12). Сами jar из инстанса убирают руками.
GONE = ['ragdoll']
WORLD = SERVER / 'world'  # --world подменяет
problems = []


def bad(text):
    problems.append(text)
    print('  ПЛОХО:', text)


# Правки текста в архиве клиента (файл в инстансе не меняется).
EDITS = {'options.txt': (r'(?m)^lastServer:.*$', 'lastServer:' + ADDRESS),
         'config/crash_assistant/config.toml': (r'(?m)^(\s*modpack_creators = ).*$', r'\1["VivaLaVida"]')}

# То же для «сервера»: run.sh и панель хостинга берут память из user_jvm_args.txt. В start.* этот файл идёт раньше -Xms/-Xmx:
# побеждает последний ключ, иначе MEMORY=10G не запускался бы (начальная память больше предела).
ORDER = r'(-Xms\S+ -Xmx\S+ .*?) @user_jvm_args\.txt'
SERVER_EDITS = {'user_jvm_args.txt': (r'\s*\Z', '\n-Xmx8G\n'), 'start.sh': (ORDER, r'@user_jvm_args.txt \1'), 'start.bat': (ORDER, r'@user_jvm_args.txt \1')}


def edited(root, rel, edits):
    """Текст файла инстанса с правкой для архива; концы строк прежние."""
    pattern, new = edits[rel]
    with open(root / rel, encoding='utf8', newline='') as f:
        text, n = re.subn(pattern, new, f.read(), count=1)
    if n != 1:
        bad(f'правка {rel}: место не найдено')
    return text


def dropped(rel, client):
    if rel.startswith('.voxy/'):  # база RocksDB: *.log там — данные, а LOG — журнал с путями этого компьютера
        return 'LOG*' if Path(rel).name.startswith('LOG') else None
    pats = DROP + PERSONAL + (CLIENT_DROP if client else [])
    return next((p for p in pats if fnmatch.fnmatchcase(rel, p) or fnmatch.fnmatchcase('/' + rel, p)), None)


def walk(root, takes, client):
    """(файл, путь внутри), выброшенные (путь, правило)."""
    keep, out = [], []
    for t in takes:
        p = root / t
        if not p.exists():
            print('  нет в инстансе:', t)
            continue
        for f in ([p] if p.is_file() else sorted(x for x in p.rglob('*') if x.is_file())):
            rel = f.relative_to(root).as_posix()
            why = dropped(rel, client)
            (out if why else keep).append((rel, why) if why else (f, rel))
    return keep, out


def server_walk(world):
    """Файлы «сервера»; мир — из WORLD, внутри архива он всегда world/."""
    keep, out = walk(SERVER, SERVER_TAKE, False)
    if world:
        n = len(WORLD.name)
        k, o = walk(WORLD.parent, [WORLD.name], False)
        keep += [(f, 'world' + r[n:]) for f, r in k]
        out += [('world' + r[n:], why) for r, why in o]
    return keep, out


def seed_of(world):
    import gzip
    b = gzip.decompress((world / 'level.dat').read_bytes())
    i = b.find(b'\x04\x00\x04seed')
    return struct.unpack('>q', b[i + 7:i + 15])[0] if i >= 0 else None


def lod(world):
    """Папки кеша дальней прорисовки ровно этого мира (формулы — tools/lod/lod-cache.ps1) или None."""
    seed = seed_of(world)
    zoom = struct.unpack('<q', hashlib.sha256(struct.pack('<q', seed)).digest()[:8])[0]
    wid = hashlib.sha256(f'{zoom}ResourceKey[minecraft:dimension / minecraft:overworld]'.encode()).hexdigest()[:32]
    key = ADDRESS.replace(':', '_')
    voxy = CLIENT / '.voxy/saves' / key
    vss = CLIENT / '.vss/cache' / f'{key}.world-{zoom & 0xffffffffffffffff:016x}'
    if (voxy / wid).is_dir() and vss.is_dir():
        extra = [d.name for d in voxy.iterdir() if d.is_dir() and d.name != wid]
        if extra:
            print('  в кеше есть другие миры, их не беру:', extra)
        return [f'.voxy/saves/{key}/config.json', f'.voxy/saves/{key}/{wid}', f'.vss/cache/{vss.name}']
    print(f'  кеша дальней прорисовки для мира (сид {seed}) нет — архив без него; набрать: docs/server-pack.md')
    return None


def write(zf, src, name, sums):
    info = zipfile.ZipInfo.from_file(src, name)
    info.compress_type = zipfile.ZIP_STORED if Path(name).suffix.lower() in STORED else zipfile.ZIP_DEFLATED
    if name.endswith('.sh'):
        info.create_system = 3  # Unix: иначе распаковщик на хостинге не смотрит на право запуска
        info.external_attr = 0o100755 << 16
    h = hashlib.sha256()
    with open(src, 'rb') as i, zf.open(info, 'w', force_zip64=True) as o:
        while chunk := i.read(1 << 20):
            h.update(chunk)
            o.write(chunk)
    sums[name] = h.hexdigest()


def build(out, name, files, texts):
    part = out / (name + '.part')
    sums, t = {}, time.time()
    with zipfile.ZipFile(part, 'w', zipfile.ZIP_DEFLATED, compresslevel=3) as z:
        for rel, text in texts.items():
            info = zipfile.ZipInfo(rel, time.localtime()[:6])
            info.compress_type = zipfile.ZIP_DEFLATED
            info.create_system, info.external_attr = 3, (0o100755 if rel.endswith('.sh') else 0o100644) << 16
            z.writestr(info, text)
        for f, rel in files:
            write(z, f, rel, sums)
    os.replace(part, out / name)
    print(f'  {name}: {len(files) + len(texts)} файлов, {(out / name).stat().st_size / 1e9:.2f} ГБ, {time.time() - t:.0f} с')
    return sums


def pack_client(out):
    print('Клиент')
    takes = CLIENT_TAKE + (lod(WORLD) or [])
    keep, gone = walk(CLIENT, takes, True)
    keep = [(f, 'minecraft/' + r) for f, r in keep if r not in EDITS]
    texts = {'instance.cfg': (HERE / 'instance.cfg').read_text(encoding='utf8'), 'mmc-pack.json': (INST / 'mmc-pack.json').read_text(encoding='utf8'),
             'ПРОЧТИ МЕНЯ.txt': README.read_text(encoding='utf8').replace('\n', '\r\n')}
    for rel, (pattern, new) in EDITS.items():
        text, n = re.subn(pattern, new, (CLIENT / rel).read_text(encoding='utf8'))
        if n != 1:
            bad(f'правка {rel}: совпадений {n}, а нужно одно')
        texts['minecraft/' + rel] = text
    if 'key_key.push_to_talk:' + PTT not in texts['minecraft/options.txt'].splitlines():
        bad('клавиша голосового чата не ' + PTT + ': друзья будут молчать')
    build(out, CLIENT_ZIP, keep, texts)
    report(gone, CLIENT, CLIENT_TAKE)


def world_busy():
    lock = WORLD / 'session.lock'
    if WORLD.parent == SERVER.resolve():
        with socket.socket() as s:
            s.settimeout(1)
            if s.connect_ex(('127.0.0.1', 25565)) == 0:
                return True
    try:
        with open(lock, 'rb') as f:  # запущенный сервер держит блокировку: чтение падает
            f.read(1)
        return False
    except FileNotFoundError:
        return False
    except OSError:
        return True


def pack_server(out, world):
    print('Сервер')
    if world and world_busy():
        sys.exit('Сервер запущен: мир сейчас меняется. Останови сервер (stop) и повтори, или --no-world.')
    keep, gone = server_walk(world)
    build(out, SERVER_ZIP, [(f, r) for f, r in keep if r not in SERVER_EDITS], {r: edited(SERVER, r, SERVER_EDITS) for r in SERVER_EDITS})
    report(gone, SERVER, SERVER_TAKE + ['world'])


def report(gone, root, takes):
    tops = {t.split('/')[0] for t in takes}
    print('  не вошли целиком:', ', '.join(sorted(p.name for p in root.iterdir() if p.name not in tops)))
    by = {}
    for rel, why in gone:
        by.setdefault(why, []).append(rel)
    for why, rels in sorted(by.items()):
        print(f'  выброшено {why}: {len(rels)}', rels if len(rels) < 4 else '')


# ---------------------------------------------------------------- проверка готовых архивов

def digest(stream):
    h = hashlib.sha256()
    while chunk := stream.read(1 << 20):
        h.update(chunk)
    return h.hexdigest()


def compare(z, prefix, root, kept, client):
    """Каждый файл архива — из инстанса и с тем же хешем (заодно читает архив целиком, с CRC), и наоборот: ничего не пропало."""
    names = {n[len(prefix):] for n in z.namelist() if n.startswith(prefix) and not n.endswith('/')}
    want = {r: f for f, r in kept}
    if lost := want.keys() - names:
        bad(f'нет в архиве: {len(lost)}, например {sorted(lost)[:3]}')
    extra = names - want.keys() - {'instance.cfg', 'mmc-pack.json', 'ПРОЧТИ МЕНЯ.txt'}
    if extra:
        bad(f'лишнее в архиве: {len(extra)}, например {sorted(extra)[:3]}')
    sums = {}
    for r in sorted(names & want.keys()):
        with z.open(prefix + r) as a:
            sums[r] = digest(a)
        if client and r in EDITS:
            continue
        if not client and r in SERVER_EDITS:
            if z.read(prefix + r).decode('utf8') != edited(root, r, SERVER_EDITS):
                bad('правка для архива не та: ' + r)
            continue
        with open(want[r], 'rb') as b:
            if digest(b) != sums[r]:
                bad('другой хеш: ' + r)
    return sums


def mods(sums):
    return {r[5:]: h for r, h in sums.items() if r.startswith('mods/') and r.count('/') == 1 and r.endswith('.jar')}


def known_people():
    """Ники и идентификаторы, которые инстанс запомнил: их в архиве клиента быть не должно."""
    names, ids = set(), set()
    for f in [CLIENT / 'usercache.json', CLIENT / 'usernamecache.json', SERVER / 'usercache.json', SERVER / 'usernamecache.json', SERVER / 'ops.json',
              CLIENT / 'config/quickskin_preferences.json', CLIENT / 'config/sounds/chat.json']:
        if f.exists():
            s = f.read_text(encoding='utf8')
            ids |= set(re.findall(r'[0-9a-f]{8}-(?:[0-9a-f]{4}-){3}[0-9a-f]{12}', s))
            names |= set(re.findall(r'"name": ?"(\w+)"', s)) | set(re.findall(r'"@(\w+)"', s)) | set(re.findall(r'-[0-9a-f]{12}": ?"(\w+)"', s))
    return names, ids


def personal(z):
    names, ids = known_people()
    needles = {n.encode() for n in names | ids | {i.replace('-', '') for i in ids}} | {os.environ['USERNAME'].encode(), b':\\Users\\', b':/Users/', b':\\\\Users'}
    rx = re.compile(b'|'.join(re.escape(n) for n in needles), re.I)
    for n in z.namelist():
        if dropped(n.removeprefix('minecraft/'), True) or re.search(r'(^|/)(accounts\.json|usercache\.json|usernamecache\.json|command_history\.txt|saves/(?!d2pt))', n):
            bad('личное по имени: ' + n)
        if Path(n).suffix.lower() in STORED or n == 'ПРОЧТИ МЕНЯ.txt':
            continue
        if m := rx.search(z.read(n)):
            bad(f'личное внутри: {n} — {m[0].decode(errors="replace")}')
    return len(names), len(ids)


def settings(z):
    """Настройки внутри готового архива «сервера»: чтобы на хостинг не ушло тестовое."""
    names = set(z.namelist())

    def text(n):
        if n not in names:
            bad('в архиве нет ' + n)
            return ''
        return z.read(n).decode('utf8', 'replace')

    def pairs(n):
        return dict(re.findall(r'(?m)^[ \t]*([\w-]+)[ \t]*=[ \t]*(.*?)[ \t\r]*$', text(n)))

    before = len(problems)
    for n, want in (('server.properties', PROPERTIES), ('config/voicechat/voicechat-server.properties', VOICE)):
        have = pairs(n)
        for k, v in want.items():
            if have.get(k) != v:
                bad(f'{n}: {k}={have.get(k)}, а нужно {v or "пусто"}')
    if pairs('config/vivacore-server.toml').get('keepInventory') != 'true':
        bad('config/vivacore-server.toml: keepInventory не true')
    if 'world/level.dat' in names:
        import gzip
        if b'\x08\x00\x0dkeepInventory\x00\x04true' not in gzip.decompress(z.read('world/level.dat')):
            bad('world/level.dat: keepInventory не true')
    import json
    ops = {x['name'] for x in json.loads(text('ops.json') or '[]')}
    if ops != OPERATORS:
        bad(f'ops.json: операторы {sorted(ops)}, а нужно {sorted(OPERATORS)}')
    if 'usercache.json' in names:
        bad('usercache.json попал в архив: в нём ники')
    if len(problems) == before:
        print('  настройки «сервера»: адрес, порт, дальность, вход, вещи после смерти, голос, операторы — как нужно')


def check(out, client, server):
    print('Проверка')
    cs = ss = None
    if client:
        with zipfile.ZipFile(out / CLIENT_ZIP) as z:
            cs = compare(z, 'minecraft/', CLIENT, walk(CLIENT, CLIENT_TAKE + (lod(WORLD) or []), True)[0], True)
            if ADDRESS.encode() not in z.read('minecraft/servers.dat'):
                bad('в списке серверов клиента нет ' + ADDRESS)
            print('  личное: искал ников %d, идентификаторов %d' % personal(z))
        print(f'  клиент: модов {len(mods(cs))}, в инстансе {len(list((CLIENT / "mods").glob("*.jar")))}')
    if server:
        with zipfile.ZipFile(out / SERVER_ZIP) as z:
            has_world = any(n.startswith('world/') for n in z.namelist())
            ss = compare(z, '', SERVER, server_walk(has_world)[0], False)
            settings(z)
        print(f'  сервер: модов {len(mods(ss))}, в инстансе {len(list((SERVER / "mods").glob("*.jar")))}, мир {"есть" if has_world else "НЕТ"}')
    if cs and ss:
        c, s = mods(cs), mods(ss)
        only = [x for x in (HERE / 'client-only.txt').read_text(encoding='utf8').split() if x]
        for n in sorted(c.keys() - s.keys()):
            if not any(n.lower().startswith(o.lower()) for o in only):
                bad('мод только у клиента, а в client-only.txt его нет: ' + n)
        for n in sorted(s.keys() - c.keys()):
            if not n.startswith('servercore'):
                bad('мод только на сервере: ' + n)
        for n in sorted(c.keys() & s.keys()):
            if c[n] != s[n]:
                bad('у клиента и сервера разный jar: ' + n)
        for n in sorted(x for x in c.keys() | s.keys() if any(g in x.lower() for g in GONE)):
            bad('мод убран из сборки, а в архиве есть: ' + n)
        for key in ('vivacore-', 'cat-companion'):
            a, b = [{n: h for n, h in m.items() if n.startswith(key)} for m in (c, s)]
            if len(a) != 1 or a != b:
                bad(f'{key}: клиент {list(a)}, сервер {list(b)}')
            else:
                print('  одинаковый у обоих:', *a, next(iter(a.values()))[:12])
        for d in ('kubejs/', 'config/ftbquests/'):
            a, b = [{r: h for r, h in m.items() if r.startswith(d)} for m in (cs, ss)]
            diff = sorted(k for k in a.keys() | b.keys() if a.get(k) != b.get(k))
            if diff:
                bad(f'{d} у клиента и сервера расходится: {diff[:4]}')
    print('ИТОГ:', 'всё совпало' if not problems else f'проблем {len(problems)}')


def main():
    a = argparse.ArgumentParser()
    a.add_argument('what', nargs='*', choices=['client', 'server', []])
    a.add_argument('--out', type=Path, default=Path('C:/dev/viva-archives') / time.strftime('%Y-%m-%d'))
    a.add_argument('--no-world', action='store_true')
    a.add_argument('--world', type=Path, default=SERVER / 'world')
    a.add_argument('--check', action='store_true')
    o = a.parse_args()
    global WORLD
    WORLD = o.world.resolve()
    if not o.no_world and not (WORLD / 'level.dat').is_file():
        sys.exit(f'Это не мир, нет level.dat: {WORLD}')
    if WORLD.parent != SERVER.resolve() and (seen := [f.name for d in ('playerdata', 'stats', 'advancements') for f in (WORLD / d).glob('*.*')]):
        sys.exit(f'Мир не чистый: в нём следы {len(seen)} игроков, например {seen[0]}. Сначала tools/pack/clean_world.py')
    client, server = 'client' in o.what or not o.what, 'server' in o.what or not o.what
    if o.out.resolve().is_relative_to(INST.resolve()):
        sys.exit('Папка архивов не должна лежать в инстансе')
    o.out.mkdir(parents=True, exist_ok=True)
    if not o.check:
        free = shutil.disk_usage(o.out).free / 1e9
        print(f'Свободно {free:.0f} ГБ, папка {o.out}')
        if free < 20:
            sys.exit('Мало места: нужно от 20 ГБ')
        if client:
            pack_client(o.out)
        if server:
            pack_server(o.out, not o.no_world)
    check(o.out, client, server)
    sys.exit(1 if problems else 0)


main()
