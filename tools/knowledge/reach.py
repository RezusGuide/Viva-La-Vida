# Строгая проверка стадий на тупики (Г2): строже аудита мода. Учитывает станки (чаша, пресс, дробилка, механический верстак…),
# горелку для нагрева, знания на ингредиенты и станки, рецепты, которых мод не видит (кузнечный стол, сборка по шагам).
# Наименьшая неподвижная точка: если А нужно для Б, а Б для А, оба останутся недостижимыми.
#
#   python -I tools/knowledge/reach.py [стадии] [--instant] [--lost]   (в конце — сверка рецептов-ключей знаний с сервером)
#
# Нужны run/tmp-task18/pack.json и viva_dump.json — рецепты, какими их видит мод на сервере полной сборки (снимает скрипт
# KubeJS tools/knowledge/dump.js; в git данных нет). --instant: что откроется само в минуту открытия стадии.
import collections
import json
import os
import re
import sys

sys.stdout.reconfigure(encoding="utf-8")
HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.abspath(os.path.join(HERE, "..", ".."))
sys.path.insert(0, HERE)
import derive  # noqa: E402
import item_stages as cfg  # noqa: E402

DATA = os.path.join(ROOT, "src", "main", "resources", "data", "vivacore", "knowledge")
DUMP = os.path.join(ROOT, "run", "tmp-g1", "srv", "kubejs", "viva_dump.json")
NUM = {"rozhdenie": 1, "pervye_shagi": 2, "samosoznanie": 3, "ponimanie": 4, "ozarenie": 5}
# станок типа рецепта: любой из группы, все группы
MACHINE = {
    "create:mixing": [["create:mechanical_mixer"], ["create:basin"]], "create:compacting": [["create:mechanical_press"], ["create:basin"]],
    "create:pressing": [["create:mechanical_press"]], "create:crushing": [["create:crushing_wheel"]],
    "create:milling": [["create:millstone", "create:crushing_wheel"]], "create:splashing": [["create:encased_fan"]],
    "create:haunting": [["create:encased_fan"]], "create:cutting": [["create:mechanical_saw"]], "create:deploying": [["create:deployer"]],
    "create:filling": [["create:spout"]], "create:emptying": [["create:item_drain"]],
    "create:mechanical_crafting": [["create:mechanical_crafter"]],
    "create:sandpaper_polishing": [["create:sand_paper", "create:red_sand_paper"]],
    "minecraft:smelting": [["minecraft:furnace"]], "minecraft:blasting": [["minecraft:blast_furnace"]],
    "minecraft:smithing": [["minecraft:smithing_table"]],
    "farmersdelight:cooking": [["farmersdelight:cooking_pot"]], "farmersdelight:cutting": [["farmersdelight:cutting_board"]],
    "iceandfire:dragonforge": [["iceandfire:dragonforge_fire_core_disabled", "iceandfire:dragonforge_ice_core_disabled",
                                "iceandfire:dragonforge_lightning_core_disabled"]],
    "createaddition:rolling": [["createaddition:rolling_mill"]], "createdieselgenerators:distillation": [["createdieselgenerators:distillation_controller"]],
}
BLIND = {"create:sequenced_assembly", "minecraft:smithing_transform", "iceandfire:dragonforge"}


class World:
    def __init__(self):
        derive.load(os.path.join(ROOT, "run", "tmp-task18", "pack.json"))
        with open(DUMP, encoding="utf-8") as f:
            d = json.load(f)
        with open(os.path.join(HERE, "registry.json"), encoding="utf-8") as f:
            reg = json.load(f)
        self.items = {f"{ns}:{p}" for ns, v in reg["items"].items() for p in v}
        self.tags = reg["tags"]
        self.ex, self.pre = cfg.parse()
        self.entities, self.blocks = set(d["entities"]), set(d["blocks"])
        self.natural = set(d["natural"])
        self.loot = self.natural
        opts = [frozenset(o.split("|")) for o in d["options"]]
        heat = {r["_id"] for r in derive.d["recipes"]
                if str(r.get("heat_requirement", r.get("heatRequirement", ""))).lower() in ("heated", "superheated")}
        # (id, тип, результат, [наборы], нагрев, видит ли мод)
        self.recipes = []
        self.steps = {}  # сборка по шагам: станки всех шагов
        seen = set()
        for rid, t, res, need in d["recipes"]:
            seen.add(rid)
            ns = [opts[int(n)] for n in need if n >= 0]
            if any("minecraft:barrier" in o for o in ns):
                continue
            blind = t in BLIND or t == "minecraft:smithing" or not ns
            if blind:
                continue
            self.recipes.append((rid, t, res, ns, rid in heat, True))
        visible = {r[0] for r in self.recipes}
        for r in derive.d["recipes"]:
            t = r.get("type", "")
            if r["_id"] in visible or (r["_id"] not in seen and t not in BLIND):
                continue
            need = []
            derive.ids(r, need)
            if t == "iceandfire:dragonforge":
                need = [[r["input"]["item"]] if "item" in r["input"] else sorted(derive.members(r["input"]["tag"])), [r["blood"]["item"]]]
            got = derive.results(r)
            if t == "create:sequenced_assembly":
                self.steps[r["_id"]] = [g for st in r.get("sequence", ()) for g in MACHINE.get(st.get("type"), ())]
                inner = {x for s in r.get("sequence", ()) for x in derive.results(s)}
                need = [o for o in need if not set(o) <= inner]
            need = [frozenset(o) for o in need if o and not o[0].startswith("#")]
            for res in got[:1]:
                self.recipes.append((r["_id"], "minecraft:smithing" if t == "minecraft:smithing_transform" else t, res, need,
                                     r["_id"] in heat, False))
        self.byres = collections.defaultdict(list)
        for r in self.recipes:
            self.byres[r[2]].append(r)
        # машину или пластину можно найти в сундуке чужой мастерской, но стадию на это не строят: есть рецепт — нужен рецепт
        self.natural = {i for i in self.natural if not i.startswith("create") or re.search(r"_ore$|:raw_|:zinc_", i)
                        or not any(r[1] in ("minecraft:crafting", "create:mechanical_crafting", "create:crushing", "create:item_application")
                                   for r in self.byres.get(i, ()))}
        self.know = {}
        for f in sorted(os.listdir(DATA)):
            if f.endswith(".json"):
                with open(os.path.join(DATA, f), encoding="utf-8") as h:
                    self.add(f[:-5], json.load(h))
        self.index()

    def members(self, tag):
        return {x for x in derive.members(tag) if x in self.items}

    def add(self, id_, j):
        if j.get("kind") == "feat":
            return  # подвиг не учат: его совершают, ничего не запирает и в испытание не идёт
        items = set()
        for x in j.get("items", ()):
            items |= self.members(x[1:]) if x.startswith("#") else {x}
        self.know[id_] = dict(id=id_, stage=NUM[j["stage"]], items=items, blocks=set(j.get("blocks", ())), entities=set(j.get("entities", ())),
                              rules=j.get("learn", [{"type": t} for t in ("ingredients", "pickup", "look", "look_player")]),
                              kind=j.get("kind", "skill"), requires=set(j.get("requires", ())))

    def index(self):
        self.idx = collections.defaultdict(list)
        self.keys = {}
        for k in self.know.values():
            if k["kind"] == "encounter":
                continue  # встреча ничего не запирает: её предметы открыты со стадией (Батыр 22.12)
            for i in k["items"]:
                self.idx[i].append(k["id"])
            rs = [r.get("recipe") for r in k["rules"] if r["type"] == "ingredients"]
            got = []
            if rs:
                for i in k["items"]:
                    for rid, t, res, need, heat, vis in self.byres.get(i, ()):
                        if vis and (None in rs or rid in rs) and not any(o <= k["items"] for o in need):
                            got.append((rid, need))
            self.keys[k["id"]] = got

    def stage(self, i):
        return cfg.stage_of(i, self.ex, self.pre)

    def solve(self, S):
        have = {"create:blaze_burner"} if S >= 4 else set()
        known = set()
        stage = {i: self.stage(i) for i in self.items}

        def usable(i):
            if i not in have:
                return False
            ks = self.idx.get(i)
            return any(k in known for k in ks) if ks else stage.get(i, 9) <= S
        for i in self.items:
            if stage[i] <= S and (i in self.natural or i not in self.byres):
                have.add(i)
        todo = [r for r in self.recipes if cfg.stage_of(r[1], self.ex, self.pre) <= S]
        while True:
            ch = False
            use = {i for i in have if usable(i)}
            rest = []
            for r in todo:
                rid, t, res, need, heat, vis = r
                if res in have:
                    continue
                grid = t in ("minecraft:crafting", "minecraft:smithing", "minecraft:stonecutting")
                pool = use if grid else have
                ok = all(o & pool for o in need)
                if ok:
                    ok = all(any(m in use for m in g) for g in self.steps.get(rid, MACHINE.get(t, ())))
                if ok and heat:
                    ok = "create:blaze_burner" in use
                if ok and grid:
                    ks = self.idx.get(res)
                    ok = any(k in known for k in ks) if ks else stage.get(res, 9) <= S
                if ok:
                    have.add(res)
                    ch = True
                else:
                    rest.append(r)
            todo = rest
            for k in self.know.values():
                if k["stage"] <= S and k["id"] not in known and k["requires"] <= known and self.learn(k, have, use):
                    known.add(k["id"])
                    ch = True
            if not ch:
                return have, known, {i for i in have if usable(i)}

    def learn(self, k, have, use, looks=True):
        for r in k["rules"]:
            t = r["type"]
            if t == "ingredients":
                rid = r.get("recipe")
                for n, need in self.keys[k["id"]]:
                    if rid in (None, n) and all(o & have for o in need):
                        return "рецепт " + n
            elif t == "pickup":
                for i in sorted(k["items"]):
                    if r.get("item", i) == i and i in have:
                        return "подобрать " + i
            elif t == "look" and looks:
                for e in sorted(k["entities"]):
                    if r.get("entity", r.get("block", e)) == e:
                        return "увидеть " + e
                for b in sorted(k["items"] | k["blocks"]):
                    if b in self.blocks and (b in self.natural or b in k["blocks"] or b in use) and r.get("block", r.get("entity", b)) == b:
                        return "увидеть " + b
            elif t == "elder":
                return "староста"
        return None


def check_keys():
    """Рецепт-ключ знания есть на сервере и делает предмет этого знания (иначе мод пишет «рецепт не найден»)."""
    with open(DUMP, encoding="utf-8") as f:
        made = collections.defaultdict(set)
        for r in json.load(f)["recipes"]:
            made[r[0]].add(r[2])
    bad = 0
    for name in sorted(os.listdir(DATA)):
        with open(os.path.join(DATA, name), encoding="utf-8") as f:
            k = json.load(f)
        for rule in k.get("learn", ()):
            rid = rule.get("recipe") if rule.get("type") == "ingredients" else None
            if rid and not made.get(rid, set()) & set(k.get("items", ())):
                bad += 1
                print(f"   ключ {name[:-5]}: рецепт {rid} " + ("не найден" if rid not in made else f"делает {', '.join(sorted(made[rid]))}"))
    print(f"== рецепты-ключи: ошибок {bad}")


def main():
    w = World()
    stages = [int(a) for a in sys.argv[1:] if a.isdigit()] or [1, 2, 3, 4, 5]
    done = {}
    for S in sorted({s for x in stages for s in (x - 1, x) if s}):
        done[S] = w.solve(S)
    for S in stages:
        have, known, use = done[S]
        ids = [k for k in w.know.values() if k["stage"] == S]
        dead = [k["id"] for k in ids if k["id"] not in known]
        print(f"== стадия {S}: знаний {len(ids)}, тупиков {len(dead)} {dead}")
        for k in ids:
            lost = sorted(i for i in k["items"] if i not in have)
            if lost:
                print(f"   не достать {k['id']}: {len(lost)} из {len(k['items'])} — {', '.join(lost[:60 if '--lost' in sys.argv else 8])}")
        if "--instant" in sys.argv and S > 1:
            h, _, u = done[S - 1]
            now = [(k["id"], w.learn(k, h, u, looks=False)) for k in ids]
            now = [x for x in now if x[1]]
            print(f"   хватит запасов прошлой стадии ({len(now)}):")
            for a, b in now:
                print("     ", a, "—", b)
    check_keys()


if __name__ == "__main__":
    main()
