# Сколько знаний игрок получит сам, просто играя (задача Г1). Прогоняет маршрут из routes.py через те же правила, что и мод
# (Learning, KnowledgeRecipes): «все ингредиенты одного рецепта побывали в инвентаре», «подобрал», «увидел блок или моба».
#
#   python -I tools/knowledge/coverage.py [--steps] [--md docs/knowledge/coverage.md]
#
# Нужен run/tmp-task18/pack.json — рецепты и теги полной сборки (в git нет: 17 МБ чужих файлов).
# Что считается грубее, чем в игре: рецепты берутся из файлов модов (правки KubeJS не видны); взгляд на игрока не считается вовсе
# (значит, в команде знаний будет не меньше, чем здесь).
import collections
import importlib.util
import json
import os
import re
import sys

sys.stdout.reconfigure(encoding="utf-8")
HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.abspath(os.path.join(HERE, "..", ".."))
DATA = os.path.join(ROOT, "src", "main", "resources", "data", "vivacore", "knowledge")
PACK = os.path.join(ROOT, "run", "tmp-task18", "pack.json")
NUM = {"rozhdenie": 1, "pervye_shagi": 2, "samosoznanie": 3, "ponimanie": 4, "ozarenie": 5}
# у этих рецептов мод не видит ингредиентов: getIngredients() пуст (проверено по классам Create 6.0.10 и ванили 1.21.1)
BLIND = {"create:sequenced_assembly", "minecraft:smithing_transform", "minecraft:smithing_trim"}
NOT_RECIPES = ("justenoughbreeding:", "immersiveengineering:", "aether:", "deep_aether:")


def rid(x):
    return x if ":" in x else "minecraft:" + x


class Pack:
    def __init__(self):
        with open(PACK, encoding="utf-8") as f:
            d = json.load(f)
        with open(os.path.join(HERE, "registry.json"), encoding="utf-8") as f:
            reg = json.load(f)
        self.items = {f"{ns}:{p}" for ns, v in reg["items"].items() for p in v}
        self.mods = set(reg["items"])
        self.tags = reg["tags"]
        self.cache = {}
        self.byres = collections.defaultdict(list)
        for r in d["recipes"]:
            self._add(r)

    def members(self, tag):
        if tag not in self.cache:
            self.cache[tag] = set()
            out = set()
            for x in self.tags.get(tag, ()):
                out |= self.members(x[1:]) if x.startswith("#") else {x}
            self.cache[tag] = out & self.items
        return self.cache[tag]

    def options(self, ing):
        """Ingredient → набор предметов; None — не предмет (жидкость) или непонятная запись."""
        if isinstance(ing, list):
            got = [self.options(x) for x in ing]
            return frozenset().union(*[g for g in got if g]) if any(got) else None
        if isinstance(ing, str):
            return frozenset(self.members(ing[1:])) if ing.startswith("#") else frozenset({ing})
        if not isinstance(ing, dict) or "fluid" in ing or "fluid_tag" in ing:
            return None
        if isinstance(ing.get("ingredient"), (dict, list)):
            return self.options(ing["ingredient"])
        if "item" in ing and isinstance(ing["item"], str):
            return frozenset({ing["item"]})
        if "tag" in ing and isinstance(ing["tag"], str):
            return frozenset(self.members(ing["tag"]))
        if "children" in ing:
            return self.options(ing["children"])
        if "items" in ing:
            return self.options(ing["items"])
        return None

    def _add(self, r):
        t = r.get("type", "")
        if t in BLIND or t.startswith(NOT_RECIPES):
            return
        for c in r.get("neoforge:conditions", ()) or ():
            if c.get("type") == "neoforge:mod_loaded" and c.get("modid") not in self.mods:
                return
        if "key" in r:
            used = set("".join(x if isinstance(x, str) else "".join(x) for x in r.get("pattern", ())))
            raw = [v for k, v in r["key"].items() if k in used]
        else:
            raw = []
            for k in ("ingredients", "ingredient", "base", "addition"):
                v = r.get(k)
                if v is not None:
                    raw += v if isinstance(v, list) and k == "ingredients" else [v]
        needs = set()
        for x in raw:
            o = self.options(x)
            if o is None:
                continue
            if not o:
                return  # пустой тег — рецепт невыполним
            needs.add(o)
        if not needs:
            return
        res = r.get("result", r.get("results", r.get("output")))
        # мод берёт getResultItem — первый результат
        if isinstance(res, list):
            res = res[0] if res else None
        if isinstance(res, dict) and isinstance(res.get("item"), dict):
            res = res["item"]
        got = res if isinstance(res, str) else (res.get("id") or res.get("item")) if isinstance(res, dict) else None
        if isinstance(got, str) and got in self.items:
            self.byres[got].append((frozenset(needs), t, r.get("_id", "")))


class Know:
    def __init__(self, pack, id_, d):
        self.id, self.stage = id_, NUM[d["stage"]]
        self.kind, self.requires = d.get("kind", "skill"), set(d.get("requires", ()))
        self.items = set()
        for x in d.get("items", ()):
            self.items |= pack.members(x[1:]) if x.startswith("#") else {x}
        self.entities = set(d.get("entities", ()))
        self.blocks = set(d.get("blocks", ()))
        self.rules = d.get("learn", [{"type": t} for t in ("ingredients", "pickup", "look", "look_player")])
        self.recipes = []
        for i in self.items:
            for needs, t, n in pack.byres.get(i, ()):
                if any(o <= self.items for o in needs):
                    continue
                if any(r["type"] == "ingredients" and r.get("recipe") in (None, n) for r in self.rules):
                    self.recipes.append((needs, n))

    def how(self, seen, looked):
        for r in self.rules:
            t = r["type"]
            if t == "ingredients":
                for needs, n in self.recipes:
                    if all(o & seen for o in needs):
                        return "ingredients", n
            elif t == "pickup":
                hit = {i for i in (self.items | self.blocks) & seen if r.get("item", r.get("block", i)) == i}
                if hit:
                    return "pickup", min(hit)
            elif t == "look":
                hit = {i for i in (self.items | self.blocks | self.entities) & looked if r.get("block", r.get("entity", i)) == i}
                if hit:
                    return "look", min(hit)
        return None

    def missing(self, seen):
        """Чего не хватает до лучшего рецепта."""
        best = None
        for needs, n in self.recipes:
            m = [min(o) for o in needs if not o & seen]
            if best is None or len(m) < len(best):
                best = m
        return best


def load(pack):
    out = {}
    for f in sorted(os.listdir(DATA)):
        if f.endswith(".json"):
            with open(os.path.join(DATA, f), encoding="utf-8") as h:
                d = json.load(h)
                if d.get("kind") != "feat":  # подвиг не учат и в испытание не идёт
                    out[f[:-5]] = Know(pack, f[:-5], d)
    return out


def routes():
    spec = importlib.util.spec_from_file_location("routes", os.path.join(HERE, "routes.py"))
    m = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(m)
    return m.ROUTES


def parse(text, pack, problems):
    """Строка шага: предметы через пробел; «!x» — только увидел (блок, моб), без знака — был в инвентаре."""
    seen, looked = set(), set()
    for w in text.split():
        look = w.startswith("!")
        x = rid(w.lstrip("!"))
        if x.startswith("minecraft:#") or x.startswith("#"):
            x = x.replace("minecraft:#", "#")
            seen |= pack.members(x[1:])
            continue
        if not look and x not in pack.items:
            problems.append(f"нет предмета {x}")
        (looked if look else seen).add(x)
        if not look:
            looked.add(x)
    return seen, looked


def run(know, pack, tiers):
    """tiers — какие уровни маршрута берём («must», «usual»). Возвращает по стадиям: список (шаг, уровень, [новые знания])."""
    seen, looked, learned, out, problems = set(), set(), {}, {}, []
    for stage, steps in routes().items():
        log = []

        def sweep(title, tier):
            new = []
            for k in know.values():
                if k.stage <= stage and k.id not in learned:
                    h = k.how(seen, looked)
                    if h:
                        learned[k.id] = (stage, title, h)
                        new.append(k.id)
            log.append((title, tier, new))

        sweep("стадия открылась", "must")
        for tier, title, text in steps:
            if tier not in tiers:
                continue
            s, l = parse(text, pack, problems)
            seen |= s
            looked |= l
            sweep(title, tier)
        out[stage] = log
    return out, learned, seen, problems


def main():
    pack = Pack()
    know = load(pack)
    res = {}
    for name, tiers in (("must", ("must",)), ("usual", ("must", "usual"))):
        res[name] = run(know, pack, tiers)
    for p in sorted(set(res["usual"][3])):
        print("ВНИМАНИЕ:", p)
    print("стадия | знаний | 60 % | сразу при открытии | нужный путь | обычная игра | не открылось")
    for s in range(1, 6):
        ids = [k.id for k in know.values() if k.stage == s]
        a = [i for i in ids if i in res["must"][1] and res["must"][1][i][0] == s]
        b = [i for i in ids if i in res["usual"][1] and res["usual"][1][i][0] == s]
        first = res["usual"][0].get(s, [("", "", [])])[0][2]
        print(f"{s} | {len(ids)} | {len(ids) * 60 // 100} | {len([i for i in first if know[i].stage == s])} | {len(a)} | {len(b)} | {len(ids) - len(b)}")
    if "--steps" in sys.argv:
        log, learned, seen, _ = res["usual"]
        for s, steps in log.items():
            print(f"\n== стадия {s}")
            for title, tier, new in steps:
                print(f"  [{tier}] {title}: +{len(new)} {' '.join(new)}")
            for k in know.values():
                if k.stage == s and k.id not in learned:
                    m = k.missing(seen)
                    print(f"   – {k.id}: {'нет рецепта для знания' if m is None else 'не хватает ' + ', '.join(m)}; {','.join(r['type'] for r in k.rules)}")


if __name__ == "__main__":
    main()
