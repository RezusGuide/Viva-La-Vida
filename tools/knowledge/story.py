# Когда на самом деле приходят сюжетные события (events.story.table): пороги — процент знаний стадии, а знания приходят рывками.
# Команды идут по маршруту routes.py в случайном порядке, ведут 1–4 дела сразу и часть необязательного пропускают; правила те же, что в coverage.py.
#
#   python -I tools/knowledge/story.py [прогонов, по умолчанию 300]
#
# Нужен run/tmp-task18/pack.json, как и coverage.py. Это модель: время в часах она не знает, только порядок дел.
# Стадию 3 и 4 здесь открывают, когда сдано испытание и сделаны нужные дела; в игре это решает оператор.
import collections
import importlib.util
import os
import random
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
spec = importlib.util.spec_from_file_location("coverage", os.path.join(HERE, "coverage.py"))
cov = importlib.util.module_from_spec(spec)
spec.loader.exec_module(cov)

sys.path.insert(0, HERE)
import kinds  # noqa: E402

# было — доля всех знаний стадии (пороги Г2, 21.12); стало — доля умений, без встреч (часть Б, Батыр 22.12)
TRIAL_WAS = {1: 80, 2: 50, 3: 60, 4: 60}
TRIAL_NEW = {1: 80, 2: 65, 3: 65, 4: 60}
WAS = [(1, 50, "fullmoon"), (2, 37, "zombie"), (2, 48, "boss:yeti"), (3, 50, "meteor"), (3, 60, "marauders"),
       (4, 40, "noticed"), (4, 49, "outbreak"), (4, 57, "army")]
NEW = [(1, 50, "fullmoon"), (2, 50, "zombie"), (2, 63, "boss:yeti"), (3, 20, "boss:sandworm"), (3, 35, "boss:underworld_knight"),
       (3, 50, "boss:infernal_dragon"), (3, 58, "meteor"), (3, 64, "marauders"), (4, 28, "noticed"), (4, 44, "outbreak"), (4, 50, "army"),
       (4, 55, "boss:mech_titan")]
HOME = "приятный дом"
# шаг → после каких шагов он возможен
AFTER = {"дерево": ["очнулись в отсеке, дорога за котом"], "инструменты, камень, уголь": ["дерево"], "шахта без железа": ["инструменты, камень, уголь"],
         "глубина, алмазы": ["железо"], "чары": ["глубина, алмазы"], "Незер": ["глубина, алмазы"], HOME: ["железо"], "быт": ["Незер"],
         "красный камень и рельсы": ["глубина, алмазы"], "рюкзаки и склад": ["железо"], "обработка": ["андезит и вращение"], "автодобыча": ["обработка"],
         "трубы, склад, посылки": ["андезит и вращение"], "ветряк и отделка": ["андезит и вращение"], "ружья и малый щит": ["обработка"],
         "глубокие пещеры": ["железо"], "Край": ["Незер"], "Незер всерьёз": ["Незер"], "двадцать стержней Всполоха": ["Незер"], "корабль": ["латунь"], "оборона": ["латунь"],
         "пусковой комплекс": ["латунь"], "поезда": ["латунь"], "нефть и ток": ["латунь", "дробилка"], "дробилка": ["латунь"], "импланты": ["латунь"], "ранец мастера": ["латунь"], "компьютер на базе": ["латунь"],
         "кухня с горелкой": ["латунь"], "колёса и руль": ["корабль"]}
# эти дела начинаются с самих событий; что событие показывает — GIVES
SKIP = {"йети (сюжетное событие)", "армия ОРИОНа и заражение", "атом и ракета"}
GIVES = {"noticed": "!vivacore:scout_drone !vivacore:infantry_light", "outbreak": "!spore:inf_human !spore:knight spore:mutated_fiber"}
HAVE = {2: {"меч": "minecraft:iron_sword", "щит": "minecraft:shield", "нагрудник": "minecraft:iron_chestplate", "алмаз": "minecraft:diamond"},
        3: {"пресс": "create:mechanical_press", "бур": "create:mechanical_drill"}, 4: {"латунь": "create:brass_ingot", "точный механизм": "create:precision_mechanism", "физический сборщик": "simulated:physics_assembler",
        "чугун": "createbigcannons:cast_iron_ingot", "средний щит": "vivacore:shield_medium"}}


def need(total, percent):
    return max(1, total * percent // 100)


def play(rng, table, skip, know, steps, gives, total, TRIAL, counts, chains):
    todo = [t for t in steps if steps[t][1] == "must" or rng.random() > skip]
    must = {s: {t for t in steps if steps[t][0] == s and steps[t][1] == "must"} for s in total}
    done, pos, cur = set(), {}, []
    seen, looked, learned, count = set(), set(), set(), collections.Counter()
    stage, events, marks, when, width = 1, {}, {}, {}, rng.choice([1, 2, 3, 4])

    def sweep():
        nonlocal stage
        while True:
            for k in know.values():
                if k.stage <= stage and k.id not in learned and k.how(seen, looked) and (not chains or k.requires <= learned):
                    learned.add(k.id)
                    if counts(k):
                        count[k.stage] += 1
            marks.setdefault(f"открылась стадия {stage}", count[stage])
            fired = [e for s, pc, e in table if e not in events and stage >= s and count[s] >= need(total[s], pc)]
            for e in fired:
                events[e] = (stage, frozenset(seen))
                when[e] = count[stage]
                seen.update(gives.get(e, (set(), set()))[0])
                looked.update(gives.get(e, (set(), set()))[1])
            if fired:
                continue
            if stage < 4 and count[stage] >= need(total[stage], TRIAL[stage]) and (stage == 1 or (HOME in done if stage == 2 else must[3] <= done)):
                stage += 1
                continue
            return

    while True:
        while len(cur) < width:
            free = [t for t in todo if t not in done and t not in cur and steps[t][0] <= stage and all(a in done for a in AFTER.get(t, ()))]
            if not free:
                break
            cur.append(rng.choices(free, [3 if steps[t][1] == "must" else 1 for t in free])[0])
        if not cur:
            # знаний на испытание не хватило — команда берётся за пропущенное
            rest = [t for t in steps if t not in todo and steps[t][0] <= stage]
            if not rest or stage == 4 and count[4] >= need(total[4], TRIAL[4]):
                return stage, events, marks, when
            todo.append(rng.choice(rest))
            continue
        t = rng.choice(cur)
        if t == "железо" and t not in pos:
            marks["перед железом"] = count[2]
        i = pos.get(t, 0)
        a, b = steps[t][2][i]
        pos[t] = i + 1
        if pos[t] == len(steps[t][2]):
            cur.remove(t)
            done.add(t)
        if not (a <= seen and b <= looked) or t in done:
            seen |= a
            looked |= b
            sweep()


def main():
    n = int(sys.argv[1]) if len(sys.argv) > 1 else 300
    pack = cov.Pack()
    know = cov.load(pack)
    every = {s: sum(k.stage == s for k in know.values()) for s in range(1, 6)}
    skills = {s: sum(k.stage == s and k.id not in kinds.ENCOUNTERS for k in know.values()) for s in range(1, 6)}
    steps = {t: (s, tier, [cov.parse(w, pack, []) for w in x.split()]) for s, l in cov.routes().items() for tier, t, x in l if t not in SKIP}
    gives = {e: cov.parse(x, pack, []) for e, x in GIVES.items()}
    for title, table, total, trial, counts in (("было: все знания", WAS, every, TRIAL_WAS, lambda k: True),
                                               ("стало: только умения", NEW, skills, TRIAL_NEW, lambda k: k.id not in kinds.ENCOUNTERS)):
        rng = random.Random(11)
        runs = [play(rng, table, rng.choice([0, .3, .6, .9]), know, steps, gives, total, trial, counts, title.startswith("стало")) for _ in range(n)]
        print(f"\n== {title}; прогонов {n}, до стадии 4 дошли {100 * sum(r[0] == 4 for r in runs) // n} %")
        for s, pc, e in table:
            got = [r[1][e] for r in runs if e in r[1]]
            if not got:
                print(f"{s}|{pc} ({need(total[s], pc)} из {total[s]}) {e}: НЕ ПРИХОДИТ")
                continue
            have = ", ".join(f"{k} {100 * sum(i in g[1] for g in got) // len(got)} %" for k, i in HAVE.get(s, {}).items())
            late = 100 * sum(g[0] > s for g in got) // len(got)
            print(f"{s}|{pc} ({need(total[s], pc)} из {total[s]}) {e}: приходит {100 * len(got) // n} %; к этому времени есть: {have or '—'}; уже на следующей стадии {late} %")
            at = sorted(r[3][e] for r in runs if e in r[3])
            print(f"      знаний стадии в этот миг: {at[0]}–{at[-1]}, обычно {at[len(at) // 2]}")
        if title.startswith("стало"):
            for m, s in (("открылась стадия 2", 2), ("перед железом", 2), ("открылась стадия 3", 3), ("открылась стадия 4", 4)):
                v = sorted(r[2][m] for r in runs if m in r[2])
                print(f"{m}: знаний стадии {s} уже {v[0]}–{v[-1]}, обычно {v[len(v) // 2]} ({100 * v[len(v) // 2] // total[s]} %)")


if __name__ == "__main__":
    main()
