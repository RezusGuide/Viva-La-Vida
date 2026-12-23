# Генератор знаний Viva Core (задача 18). Данные — в stage1.py … stage5.py, здесь только сборка.
#
#   python -I tools/knowledge/gen.py [путь к registry.json]
#
# registry.json — предметы и теги полной сборки «Viva La Vida» (лежит рядом, 19.12.2026; появились новые моды —
# обновляет кодер). Нужен для шаблонов «мод:*_knife» и для проверки id.
# Пишет: src/main/resources/data/vivacore/knowledge/<id>.json (свои файлы — только из списка, чужие не трогает,
# старые свои с пометкой в manifest.txt удаляет), ключи vivacore.knowledge.* в lang (ru_ru, en_us),
# docs/knowledge-table.md — таблица всех знаний по стадиям.
import fnmatch
import importlib.util
import json
import os
import sys

sys.stdout.reconfigure(encoding="utf-8")

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import kinds  # noqa: E402
OUT = os.path.join(ROOT, "src", "main", "resources", "data", "vivacore", "knowledge")
LANG = os.path.join(ROOT, "src", "main", "resources", "assets", "vivacore", "lang")
STAGES = ["rozhdenie", "pervye_shagi", "samosoznanie", "ponimanie", "ozarenie"]
TITLES = ["Рождение", "Первые шаги", "Самосознание", "Понимание", "Озарение"]

# способы изучения
CRAFT = [{"type": "ingredients"}, {"type": "look_player"}]               # крафтовый предмет
BLOCK = [{"type": "ingredients"}, {"type": "look"}]                      # крафтовый блок: ещё и увидеть поставленный
FIND = [{"type": "pickup"}, {"type": "look"}]                            # природное: подобрать или увидеть блок
ANY = [{"type": "ingredients"}, {"type": "pickup"}, {"type": "look_player"}]  # и крафт, и находка (сундуки, дроп)
ELDER = [{"type": "elder"}]                                                # только староста деревни (задача 24)
MOB = [{"type": "look"}, {"type": "pickup"}]                             # моб: увидеть его или взять его дроп


# как knowledge.naturalItems в VivaConfig — предметы без таблицы добычи (код моба, рамка, модификатор добычи)
NATURAL_ITEMS = {"minecraft:nether_star", "minecraft:dragon_egg", "minecraft:dragon_head", "minecraft:dragon_breath",
                 "minecraft:elytra", "minecraft:powder_snow_bucket", "farmersdelight:straw", "rusticdelight:calamari",
                 # задача 22: Jackpot — корень из золотой руды (код), фишки и контракты у Дилера; дикий виноград Vinery — с кустов
                 "jackpot:root_of_all_evil", "jackpot:chip", "jackpot:life_chip", "jackpot:contract", "jackpot:lucky_ticket", "jackpot:mulligan_ticket", "vinery:red_grape", "vinery:savanna_grapes_red", "vinery:savanna_grapes_white", "vinery:taiga_grapes_red", "vinery:taiga_grapes_white", "vinery:jungle_grapes_red", "vinery:jungle_grapes_white",
                 # задача 22, п. 5: дроп из кода мобов Ice and Fire, находки Эфира
                 "iceandfire:dragonscales_red", "iceandfire:dragonscales_green", "iceandfire:dragonscales_bronze", "iceandfire:dragonscales_gray", "iceandfire:dragonscales_blue", "iceandfire:dragonscales_white", "iceandfire:dragonscales_sapphire", "iceandfire:dragonscales_silver", "iceandfire:dragonscales_electric", "iceandfire:dragonscales_amethyst", "iceandfire:dragonscales_copper", "iceandfire:dragonscales_black", "iceandfire:fire_dragon_blood", "iceandfire:ice_dragon_blood", "iceandfire:lightning_dragon_blood", "iceandfire:sea_serpent_scales_blue", "iceandfire:sea_serpent_scales_bronze", "iceandfire:sea_serpent_scales_deepblue", "iceandfire:sea_serpent_scales_green", "iceandfire:sea_serpent_scales_purple", "iceandfire:sea_serpent_scales_red", "iceandfire:sea_serpent_scales_teal", "aether:black_moa_egg", "deep_aether:stratus_smithing_template", "deep_aether:stormforged_smithing_template"}


class Registry:
    def __init__(self, path):
        with open(path, encoding="utf-8") as f:
            d = json.load(f)
        # items — настоящий реестр предметов сервера полной сборки (/viva knowledge dump → run/tmp-task18/dump.csv).
        # Раньше брались ключи lang и модели — и в знания попадали предметы, которых в игре нет (Create: The Abyss
        # не грузится на сервере, у Steam 'n' Rails и Design n' Decor часть ключей без предметов)
        self.items = {ns: set(v) for ns, v in d["items"].items()}
        self.models = {}
        self.tags = d["tags"]

    def members(self, tag, seen=None):
        seen = seen if seen is not None else set()
        if tag in seen:
            return set()
        seen.add(tag)
        out = set()
        for x in self.tags.get(tag, ()):
            out |= self.members(x[1:], seen) if x.startswith("#") else {x}
        return out

    def has(self, rid):
        ns, p = rid.split(":", 1)
        return p in self.items.get(ns, ()) or (ns != "minecraft" and p in self.models.get(ns, ()))

    def expand(self, spec):
        """'x' → minecraft:x; 'мод:шаблон*' → все предметы мода по шаблону; '#тег' — как есть (с предметами модов,
        которые попадут в тег); '~тег' — только ванильные предметы тега списком (тег minecraft:signs в сборке тянет
        таблички модов поздних стадий — знание стадии 1 открыло бы их раньше их стадии)."""
        if spec.startswith("~"):
            got = sorted(x for x in self.members(spec[1:]) if x.startswith("minecraft:"))
            if not got:
                warn(f"тег {spec}: ванильных предметов нет")
            return got
        if spec.startswith("#"):
            if spec[1:] not in self.tags:
                warn(f"тег {spec} не найден в сборке")
            return [spec]
        rid = spec if ":" in spec else "minecraft:" + spec
        ns, p = rid.split(":", 1)
        if any(c in p for c in "*?["):
            got = sorted(f"{ns}:{x}" for x in self.items.get(ns, ()) if fnmatch.fnmatchcase(x, p))
            if not got and ns != "minecraft":
                got = sorted(f"{ns}:{x}" for x in self.models.get(ns, ()) if fnmatch.fnmatchcase(x, p))
            if not got:
                warn(f"шаблон {rid}: ничего не нашлось")
            return got
        if not self.has(rid):
            warn(f"нет предмета {rid}")
        return [rid]


WARNINGS = []


def warn(msg):
    WARNINGS.append(msg)


class Book:
    """Все знания по порядку: k(...) из файлов стадий."""

    # Livestock Overhaul не пускает этих ванильных животных в мир и ставит своих (кодер, 23.12): где назван ванильный, годится и его.
    LIVESTOCK = {f"minecraft:{a}": f"dragnlivestock:o_{a}" for a in (
        "cow", "mooshroom", "pig", "sheep", "chicken", "horse", "donkey", "mule", "llama", "camel", "goat", "rabbit", "bee", "frog", "cod", "salmon")}

    def __init__(self, reg):
        self.reg = reg
        self.all = {}
        self.owner = {}

    def k(self, id_, stage, items, learn, ru, en, entities=None, blocks=None, exclude=()):
        if id_ in self.all:
            raise SystemExit(f"знание {id_} уже есть")
        got = []
        for spec in items:
            pattern = spec.startswith(("~", "#")) or any(c in spec for c in "*?[")
            for rid in self.reg.expand(spec):
                if rid in got or rid in exclude or any(fnmatch.fnmatchcase(rid, e) for e in exclude):
                    continue
                if rid in self.owner:
                    # предмет уже в знании раньше по списку: по шаблону — молча мимо, названный прямо — ошибка данных
                    if not pattern:
                        warn(f"{rid} в двух знаниях: {self.owner[rid]} и {id_} — оставлен в {self.owner[rid]}")
                    continue
                got.append(rid)
        for rid in got:
            if not rid.startswith("#"):
                self.owner[rid] = id_
        ents = [e if ":" in e else "minecraft:" + e for e in (entities or [])]
        ents += [self.LIVESTOCK[e] for e in ents if e in self.LIVESTOCK]
        learn = learn + [{**r, "entity": self.LIVESTOCK[r["entity"]]} for r in learn if r.get("entity") in self.LIVESTOCK]
        blks = [b if ":" in b else "minecraft:" + b for b in (blocks or [])]
        if not got and not ents and not blks:
            raise SystemExit(f"знание {id_}: пусто")
        for t in (ru, en):
            if len(t) != 3 or not all(isinstance(s, str) and s.strip() for s in t):
                raise SystemExit(f"знание {id_}: нужны название, текст, подсказка")
        self.all[id_] = dict(stage=stage, items=got, learn=learn, ru=ru, en=en, entities=ents, blocks=blks)


def check_part_b(book):
    """Вид и цепочки (kinds.py): ссылки есть, не на будущую стадию, без кругов, в одной стадии не длиннее 4 знаний."""
    for i in kinds.ENCOUNTERS:
        if i not in book.all:
            raise SystemExit(f"kinds.py: встреча {i} — нет такого знания")
    for c, ps in kinds.REQUIRES.items():
        for p in [c] + ps:
            if p not in book.all:
                raise SystemExit(f"kinds.py: {p} — нет такого знания")
        for p in ps:
            if STAGES.index(book.all[p]["stage"]) > STAGES.index(book.all[c]["stage"]):
                raise SystemExit(f"kinds.py: {c} (стадия {book.all[c]['stage']}) ждёт {p} со стадии {book.all[p]['stage']}")
            if p in kinds.ENCOUNTERS or c in kinds.ENCOUNTERS:
                raise SystemExit(f"kinds.py: цепочка {p} → {c} через встречу")

    def depth(c, seen):
        if c in seen:
            raise SystemExit(f"kinds.py: круг {' → '.join(seen + [c])}")
        same = [p for p in kinds.REQUIRES.get(c, ()) if book.all[p]["stage"] == book.all[c]["stage"]]
        return 1 + max((depth(p, seen + [c]) for p in same), default=0)
    for c in kinds.REQUIRES:
        if depth(c, []) > 4:
            raise SystemExit(f"kinds.py: цепочка до {c} в одной стадии длиннее 4 знаний")


def load_stage(book, n):
    spec = importlib.util.spec_from_file_location(f"stage{n}", os.path.join(HERE, f"stage{n}.py"))
    mod = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(mod)
    mod.build(book, STAGES[n - 1])


def main():
    reg = Registry(sys.argv[1] if len(sys.argv) > 1 else os.path.join(HERE, "registry.json"))
    book = Book(reg)
    for n in range(1, 6):
        if os.path.exists(os.path.join(HERE, f"stage{n}.py")):
            load_stage(book, n)

    owner = book.owner
    check_part_b(book)

    # файлы: свои старые (manifest) убрать, новые записать
    os.makedirs(OUT, exist_ok=True)
    manifest = os.path.join(HERE, "manifest.txt")
    old = set()
    if os.path.exists(manifest):
        with open(manifest, encoding="utf-8") as f:
            old = {line.strip() for line in f if line.strip()}
    for id_ in old - set(book.all):
        p = os.path.join(OUT, id_ + ".json")
        if os.path.exists(p):
            os.remove(p)
    for id_, k in book.all.items():
        d = {"name": f"vivacore.knowledge.{id_}", "stage": k["stage"]}
        if k["items"]:
            d["items"] = k["items"]
        if k["blocks"]:
            d["blocks"] = k["blocks"]
        if k["entities"]:
            d["entities"] = k["entities"]
        d["learn"] = k["learn"]
        if id_ in kinds.ENCOUNTERS:
            d["kind"] = "encounter"
        if id_ in kinds.REQUIRES:
            d["requires"] = sorted(kinds.REQUIRES[id_])
        d["hint"] = f"vivacore.knowledge.{id_}.hint"
        d["text"] = f"vivacore.knowledge.{id_}.text"
        with open(os.path.join(OUT, id_ + ".json"), "w", encoding="utf-8", newline="\n") as f:
            json.dump(d, f, ensure_ascii=False, indent=2)
            f.write("\n")
    with open(manifest, "w", encoding="utf-8", newline="\n") as f:
        f.write("\n".join(sorted(book.all)) + "\n")

    # lang: ключи знаний заменяются целиком, остальные остаются как были
    for name, idx in (("ru_ru", "ru"), ("en_us", "en")):
        p = os.path.join(LANG, name + ".json")
        with open(p, encoding="utf-8") as f:
            lang = json.load(f)
        new = {}
        for id_, k in book.all.items():
            t = k[idx]
            new[f"vivacore.knowledge.{id_}"] = t[0]
            new[f"vivacore.knowledge.{id_}.text"] = t[1]
            new[f"vivacore.knowledge.{id_}.hint"] = t[2]
        drop = {f"vivacore.knowledge.{i}" for i in old | set(book.all)}
        # строки остаются на своих местах (иначе каждый прогон переставляет файл и мешает писателю), лишние уходят, новые — в конец
        lang = {key: new.get(key, v) for key, v in lang.items()
                if key in new or not (key in drop or key.rsplit(".", 1)[0] in drop and key.rsplit(".", 1)[1] in ("text", "hint"))}
        lang.update({key: v for key, v in new.items() if key not in lang})
        with open(p, "w", encoding="utf-8", newline="\n") as f:
            json.dump(lang, f, ensure_ascii=False, indent=2)
            f.write("\n")

    # таблица для людей
    with open(os.path.join(ROOT, "docs", "knowledge-table.md"), "w", encoding="utf-8", newline="\n") as f:
        f.write("# Все знания по стадиям\n\nФайл собирает `tools/knowledge/gen.py` — руками не править.\n")
        for n, st in enumerate(STAGES, 1):
            ids = [i for i, k in book.all.items() if k["stage"] == st]
            f.write(f"\n## Стадия {n} «{TITLES[n - 1]}» — {len(ids)}\n\n| id | Название | Предметов | Мобы | Как изучить | Подсказка |\n|---|---|---|---|---|---|\n")
            for i in ids:
                k = book.all[i]
                mobs = ", ".join(e.split(":")[1] for e in k["entities"])
                how = ", ".join(l["type"] for l in k["learn"])
                f.write(f"| {i} | {k['ru'][0]} | {len(k['items'])} | {mobs} | {how} | {k['ru'][2]} |\n")

    check_recipes(book)
    counts = [sum(1 for k in book.all.values() if k["stage"] == s) for s in STAGES]
    print(f"знаний: {len(book.all)} ({' / '.join(map(str, counts))}), предметов: {len(owner)}")
    for w in WARNINGS:
        print("ВНИМАНИЕ:", w)


def check_recipes(book):
    """Тупик заранее: у знания только крафтовые способы, а все его предметы по рецептам — позже стадии знания.
    Предмет знания, который по рецепту позже знания, — в run/tmp-task18/late-items.txt (не тупик, но несостыковка)."""
    pack = os.path.join(ROOT, "run", "tmp-task18", "pack.json")
    if not os.path.exists(pack):
        warn("нет run/tmp-task18/pack.json — рецепты здесь не проверены, проверяет /viva admin knowledge audit")
        return
    sys.path.insert(0, HERE)
    import derive
    import item_stages as cfg
    derive.load(pack)
    ex, pr = cfg.parse()
    num = {s: i + 1 for i, s in enumerate(STAGES)}
    fixed = {rid: s for rid, s in ex.items() if ":" in rid}  # точная строка itemStages — как ItemStages.hasExact
    for k in book.all.values():
        for rid in k["items"]:
            if not rid.startswith("#"):
                fixed[rid] = min(fixed.get(rid, 9), num[k["stage"]])
    loot = os.path.join(ROOT, "run", "tmp-task18", "loot.json")
    natural = set()
    if os.path.exists(loot):
        with open(loot) as f:
            lj = json.load(f)
        # грубее, чем LootItems: генерации мира здесь нет, поэтому любой блок «из себя» — природный (решётка тоже);
        # точная проверка — /viva knowledge audit на сервере полной сборки
        natural = set(lj["drops"]) | set(lj["self"]) | NATURAL_ITEMS
    if not natural:
        warn("нет loot.json — природные предметы считаются крафтовыми")
    st, plans = derive.run(lambda i: cfg.stage_of(i, ex, pr), fixed, lambda ns: cfg.stage_of(ns + ":x", ex, pr), natural)

    def recipe_stage(rid):
        best = 99
        for ts, need, _ in plans.get(rid, ()):
            v = ts
            for opts in need:
                v = max(v, min((st.get(o, cfg.stage_of(o, ex, pr)) for o in opts if o != rid), default=99))
            best = min(best, v)
        return best

    late = []
    for id_, k in book.all.items():
        n = num[k["stage"]]
        crafted_only = all(l["type"] in ("ingredients", "look_player") for l in k["learn"])
        stages = {rid: recipe_stage(rid) for rid in k["items"] if not rid.startswith("#")}
        if crafted_only and stages and min(stages.values()) > n and not any(r in natural for r in stages):
            warn(f"тупик? {id_} (стадия {n}): ни один предмет не крафтится раньше стадии {min(stages.values())}")
        for rid, s in stages.items():
            if n < s < 99 and rid not in natural:
                late.append(f"{id_}\t{n}\t{rid}\t{s}")
    with open(os.path.join(ROOT, "run", "tmp-task18", "late-items.txt"), "w", encoding="utf-8") as f:
        f.write("\n".join(late) + "\n")
    print(f"предметов позже своего знания по рецепту: {len(late)} (run/tmp-task18/late-items.txt)")


if __name__ == "__main__":
    main()
