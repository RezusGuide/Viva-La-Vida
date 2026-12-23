# Сверка текстов с игрой (23.12): предмет, который назван в подсказке, записи Летописи, заказе или реплике, должен существовать и быть
# достижимым на стадии этого текста; команда — быть в коде; место — существовать. Полную сборку не запускает.
#
#   python tools/launch/check_texts.py [--all] [--parts]
#
# Предметы и рецепты — как у tools/knowledge/reach.py (нужны run/tmp-task18/pack.json и дамп KubeJS), но рецепты из нашего репозитория
# заменяют рецепты дампа: проверяется то, что пойдёт в сборку. Названия ищутся по началам слов (русские падежи), поэтому находки
# читает человек: «цепь» может быть и предметом, и словом. --all — ещё и тексты без стадии (реплики), --parts — куда идут детали машин.
import collections
import glob
import json
import os
import re
import sys

sys.stdout.reconfigure(encoding="utf-8")
HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.abspath(os.path.join(HERE, "..", ".."))
sys.path.insert(0, os.path.join(ROOT, "tools", "knowledge"))
import derive  # noqa: E402
import reach  # noqa: E402

RES = os.path.join(ROOT, "src", "main", "resources")
JAVA = os.path.join(ROOT, "src", "main", "java")
PRISM = os.path.join(os.environ.get("APPDATA", ""), "PrismLauncher", "assets")
WORD = re.compile(r"[а-яёa-z0-9]+")
# слова, которые в наших текстах почти всегда не предмет
COMMON = {"доска", "доски", "кран", "крылья", "корни", "панцирь", "капсид", "замок", "рычаг", "ящик", "окно", "банка", "схема", "форма", "гвоздь", "поплавок",
          "табличка", "тело", "звонок", "утро", "звезда", "свет", "сердце", "память", "земля", "вода", "огонь", "воздух", "голова", "глаз", "камень", "ветер", "крюк", "мост"}

PARTS = {"vivacore:" + x for x in ("optical_sensor", "servo", "combat_chip", "nanite_suspension", "turbine_module", "power_actuator", "armor_plate",
                                    "orion_core", "servo_infected", "armor_plate_infected", "memory_module", "infected_diary", "seismic_sensor",
                                    "unexploded_warhead")}


def jload(p):
    with open(p, encoding="utf-8") as f:
        return json.load(f)


def vanilla_ru():
    for p in glob.glob(os.path.join(PRISM, "indexes", "*.json")):
        o = jload(p)["objects"].get("minecraft/lang/ru_ru.json")
        if o:
            return jload(os.path.join(PRISM, "objects", o["hash"][:2], o["hash"]))
    return {}


def stem(w):
    return w if len(w) < 4 else w[:max(3, len(w) - (1 if len(w) < 6 else 2))]


def stems(s):
    return [stem(w) for w in WORD.findall(s.lower().replace("ё", "е"))]


def world():
    """Мир reach.py с рецептами репозитория поверх дампа."""
    w = reach.World()
    ours = {}
    for p in glob.glob(os.path.join(RES, "data", "*", "recipe", "**", "*.json"), recursive=True):
        rel = os.path.relpath(p, os.path.join(RES, "data")).replace(os.sep, "/")[:-5]
        ns, rest = rel.split("/recipe/")
        ours[f"{ns}:{rest}"] = jload(p)
    w.recipes = [r for r in w.recipes if r[0] not in ours]
    for rid, r in ours.items():
        need = []
        derive.ids(r, need)
        got = derive.results(r)
        t = r["type"].replace("crafting_shaped", "crafting").replace("crafting_shapeless", "crafting")
        if t == "create:sequenced_assembly":
            inner = {x for s in r.get("sequence", ()) for x in derive.results(s)}
            need = [o for o in need if not set(o) <= inner]
            w.steps[rid] = [g for st in r.get("sequence", ()) for g in reach.MACHINE.get(st.get("type"), ())]
        need = [frozenset(o) for o in need if o and not o[0].startswith("#")]
        for res in got[:1]:
            w.recipes.append((rid, t, res, need, False, True))
    w.byres = collections.defaultdict(list)
    for r in w.recipes:
        w.byres[r[2]].append(r)
    w.index()
    return w


def config_list(key):
    """Строки списка из VivaConfig по имени ключа."""
    src = open(os.path.join(JAVA, "dev", "rezus", "vivacore", "VivaConfig.java"), encoding="utf-8").read()
    i = src.index(f'"{key}", ')
    return re.findall(r'"([a-z0-9_]+\|[^"\n]+)"', src[i:src.index("() -> \"", i)])


def staged_texts(lang):
    """(стадия, ключ, текст)"""
    out = []
    for p in glob.glob(os.path.join(RES, "data", "vivacore", "knowledge", "*.json")):
        k = jload(p)
        for f in ("name", "hint", "text"):
            if k.get(f) in lang:
                out.append((reach.NUM[k["stage"]], k[f], lang[k[f]]))
    for p in glob.glob(os.path.join(RES, "data", "vivacore", "journal", "*.json")):
        e, id_ = jload(p), os.path.basename(p)[:-5]
        for key in lang:
            if key.startswith(f"vivacore.journal.entry.{id_}") and key[len(f"vivacore.journal.entry.{id_}"):][:1] in ("", "."):
                out.append((int(e.get("stage", 1)), key, lang[key]))
    for line in config_list("pool"):
        id_, _, st = line.split("|")[:3]
        for key in (f"vivacore.orders.{id_}", f"vivacore.orders.{id_}.text"):
            if key in lang:
                out.append((int(st), key, lang[key]))
    return out


def main():
    lang = jload(os.path.join(RES, "assets", "vivacore", "lang", "ru_ru.json"))
    pack = jload(os.path.join(ROOT, "run", "tmp-task18", "pack.json"))
    w = world()
    have = {s: w.solve(s)[0] for s in range(1, 6)}
    for s in (1, 2, 3):  # детали машин падают с машин, а машины ходят по миру со стадии 4
        have[s] -= PARTS
    if "--parts" in sys.argv:
        for i in sorted(x for x in w.items if x.startswith("vivacore:")):
            into = sorted({r[2] for r in w.recipes if any(i in o for o in r[3])})
            made = sorted({r[0] for r in w.byres.get(i, ())})
            first = next((s for s in have if i in have[s]), None)
            print(f"{i}: стадия {first}; рецепты: {', '.join(made) or '—'}; идёт в: {', '.join(into) or '—'}")
        return
    names = collections.defaultdict(set)
    for src in (vanilla_ru(), pack["ru"], lang):
        for k, v in src.items():
            m = re.fullmatch(r"(?:item|block)\.([a-z0-9_]+)\.([a-z0-9_]+)", k)
            if m and f"{m[1]}:{m[2]}" in w.items and isinstance(v, str) and "spawn" not in m[2]:
                s = tuple(stems(v))
                if s and not (len(s) == 1 and (len(v) < 4 or v.lower() in COMMON)):
                    names[s].add(f"{m[1]}:{m[2]}")
    longest = max(map(len, names))

    def found(text):
        s, i = stems(text), 0
        while i < len(s):
            for n in range(min(longest, len(s) - i), 0, -1):
                t = tuple(s[i:i + n])
                if t in names:
                    yield " ".join(t), names[t]
                    i += n - 1
                    break
            i += 1

    texts = staged_texts(lang)
    bad = 0
    for st, key, text in sorted(texts):
        for word, ids in found(text):
            if ids & have[st]:
                continue
            later = min((s for s in have if ids & have[s]), default=None)
            bad += 1
            print(f"[{st}] {key}: «{word}» = {', '.join(sorted(ids)[:3])} — {'с ' + str(later) if later else 'НИКОГДА'} | {text[:160]}")
    print(f"== тексты со стадией: {len(texts)}, находок {bad}")
    if "--all" in sys.argv:
        staged = {k for _, k, _ in texts}
        n = 0
        for key, text in lang.items():
            if key in staged or not key.startswith("vivacore.") or ".command" in key:
                continue
            for word, ids in found(text):
                later = min((s for s in have if ids & have[s]), default=None)
                if later is None or later >= 3:
                    n += 1
                    print(f"[?] {key}: «{word}» = {', '.join(sorted(ids)[:3])} — {'с ' + str(later) if later else 'НИКОГДА'} | {text[:160]}")
        print(f"== тексты без стадии: находок {n}")
    # команды: каждое слово после /viva должно быть литералом в коде
    code = "".join(open(p, encoding="utf-8").read() for p in glob.glob(os.path.join(JAVA, "**", "*.java"), recursive=True))
    literals = set(re.findall(r'(?:literal|Words)\(\s*"([a-z_]+)"', code))
    for m in re.findall(r'new Words\(([^)]*)\)', code):
        literals |= set(re.findall(r'"([a-z_]+)"', m))
    for key, text in lang.items():
        for m in re.findall(r"/viva((?: [a-z_]+)*)", text):
            miss = [x for x in m.split() if x not in literals]
            print(f"команда /viva{m} — {'НЕТ: ' + ', '.join(miss) if miss else 'есть'} | {key}")


if __name__ == "__main__":
    main()
