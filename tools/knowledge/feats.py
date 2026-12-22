# Часть Б: 32 подвига (docs/knowledge/part-b.md, раздел 3). Данные и тексты (тексты — писатель, 22.12; название до 13 букв).
#
#   python -I tools/knowledge/feats.py [папка mods полной сборки]   — проверить и собрать feats.json + docs/knowledge/feats.md
#   python -I tools/knowledge/feats.py --install                    — положить в ресурсы мода (файлы знаний и ключи lang)
#
# --install откажется работать, пока движок не знает kind = feat: нынешний загрузчик принял бы подвиг за обычное знание
# и засчитал бы его в испытание стадии. Подвиг ничего не запирает и в испытание не идёт.
#
# Поле feat: type — что мерить; goal — сколько; scale — на что делить для счётчика (см → блоки);
# mode: sum — копится, best — лучший раз, set — набор разных (счётчик «3 из 6»), once — сделал или нет;
# credit: player — сам игрок, damagers — все, кто ранил, near — кто рядом с местом ивента, online — все на сервере;
# shared: счёт один на сервер.
import json
import os
import re
import sys
import zipfile

sys.stdout.reconfigure(encoding="utf-8")
HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.abspath(os.path.join(HERE, "..", ".."))
RES = os.path.join(ROOT, "src", "main", "resources")
JAVA = os.path.join(ROOT, "src", "main", "java", "dev", "rezus", "vivacore")
STAGES = ["rozhdenie", "pervye_shagi", "samosoznanie", "ponimanie", "ozarenie"]
MODES = {"sum", "best", "set", "once"}
CREDITS = {"player", "damagers", "near", "online"}
# простые — общая система (статистика, смерть моба, событие); машины — свой замер у каждого, после простых (Батыр 22.12)
SIMPLE = {"stat", "kill", "dimension", "biome", "orders", "event", "implants", "journal", "ride"}
MACHINE = {"ship_distance", "ship_altitude", "train_distance", "passenger_distance", "depth", "cannon_range", "stress"}

FEATS = {}


def feat(id_, stage, icon, spec, ru, en):
    if id_ in FEATS:
        raise SystemExit(f"подвиг {id_} уже есть")
    FEATS[id_] = dict(stage=stage, icon=icon if ":" in icon else "minecraft:" + icon, feat=spec, ru=ru, en=en)


def stat(name, blocks):
    return {"type": "stat", "stat": "minecraft:" + name, "goal": blocks * 100, "scale": 100, "mode": "sum", "credit": "player"}


def kill(*entities, goal=1, **more):
    return {"type": "kill", "entities": list(entities), "goal": goal, "mode": "sum" if goal > 1 else "once", "credit": "damagers", **more}


def kill_all(*entities):
    return {"type": "kill", "entities": list(entities), "goal": len(entities), "mode": "set", "credit": "damagers"}


def orders(n):
    return {"type": "orders", "goal": n, "mode": "sum", "credit": "player"}


def machine(type_, goal, mode="sum", credit="player", **more):
    return {"type": type_, "goal": goal, "mode": mode, "credit": credit, **more}


# ---- стадия 1
feat("feat_boat", 1, "oak_boat", stat("boat_one_cm", 3000),
     ("Своим веслом", "Берег давно пропал из виду, а лодка всё держит. Весло уже само знает, куда грести.", "Проплыви на лодке 3000 блоков."),
     ("Steady Oar", "The shore is long out of sight, and the boat still holds. The oar knows the way by itself now.", "Travel 3000 blocks by boat."))
feat("feat_ten_days", 1, "clock",
     {"type": "stat", "stat": "minecraft:play_time", "goal": 240000, "scale": 24000, "mode": "sum", "credit": "player"},
     ("10 рассветов", "Десять дней в мире, где всё впервые. Ночь по-прежнему тёмная, но уже знакомая.",
      "Проведи в этом мире 10 полных дней. Проспанные ночи не в счёт."),
     ("Ten Dawns", "Ten days in a world where everything is new. The night is still dark, but you know it now.",
      "Spend 10 full days in this world. Nights you sleep through don't count."))

# ---- стадия 2
feat("feat_rider", 2, "saddle", stat("horse_one_cm", 3000),
     ("Шаг в шаг", "Сначала трясло. Теперь вы дышите в такт, и дорога сама ложится под копыта.", "Проезжай верхом на лошади 3000 блоков."),
     ("In Step", "It was a bumpy start. Now you breathe in time, and the road lays itself under the hooves.", "Ride 3000 blocks on horseback."))
feat("feat_minecart", 2, "minecart", stat("minecart_one_cm", 1000),
     ("Стук колёс", "Ветер в ушах, искры на поворотах. Рельсы короче, когда поёшь.", "Проедь в вагонетке 1000 блоков."),
     ("Rattling On", "Wind in your ears, sparks on the turns. The rails feel shorter when you sing.", "Travel 1000 blocks by minecart."))
feat("feat_yeti", 2, "block_factorys_bosses:ice_gauntlet", kill("block_factorys_bosses:yeti"),
     ("Тише, Скор", "Хозяин снегов больше не ревёт. В горах слышно, как падает снег.", "Победи йети Скора."),
     ("Hush, Skor", "The master of the snows roars no more. In the mountains you can hear the snow fall.", "Defeat Skor the yeti."))
feat("feat_orders_10", 2, "salmon", orders(10),
     ("Свои люди", "Фелины уже не прячут рыбу, когда ты входишь. Ну, почти не прячут.", "Выполни 10 заказов деревни."),
     ("One of Ours", "The Felynes no longer hide the fish when you walk in. Well, hardly ever.", "Complete 10 village orders."))

# ---- стадия 3
feat("feat_elytra", 3, "elytra", stat("aviate_one_cm", 5000),
     ("Чужие крылья", "Крылья чужие, с самого края света. А небо под ними уже своё.", "Пролети на элитрах 5000 блоков."),
     ("Lent Wings", "The wings are borrowed, from the very edge of the world. The sky beneath them is yours.", "Fly 5000 blocks on elytra."))
feat("feat_stress", 3, "create:stressometer", machine("stress", 4096, "best"),
     ("Гул завода", "Валы тянут весь груз и не стонут. Пол дрожит, и это приятно.",
      "Нагрузи сеть Create на 4096 SU без перегрузки и посмотри вблизи на любой её вал."),
     ("Factory Heart", "The shafts pull the whole load without a groan. The floor hums, and it feels good.",
      "Load a Create network to 4096 SU without overstressing it, then look at any of its shafts up close."))
feat("feat_dragon", 3, "iceandfire:dragonbone",
     kill("iceandfire:fire_dragon", "iceandfire:ice_dragon", "iceandfire:lightning_dragon", min_dragon_stage=4, wild=True),
     ("Тень упала", "Взрослый дракон лежит на своём золоте. Холмы снова видят солнце.", "Победи дикого дракона 4-й стадии роста или старше."),
     ("Shadow Fallen", "A grown dragon lies on its own gold. The hills can see the sun again.", "Defeat a wild dragon of growth stage 4 or older."))
feat("feat_dragon_rider", 3, "iceandfire:dragon_horn",
     {"type": "ride", "entities": ["iceandfire:fire_dragon", "iceandfire:ice_dragon", "iceandfire:lightning_dragon"], "owned": True, "goal": 1,
      "mode": "once", "credit": "player"},
     ("Он позволил", "Дракон вырос у тебя на руках, а теперь сам несёт тебя. Ещё вопрос, кто кого приручил.",
      "Вырасти своего дракона и сядь на него."),
     ("It Let You", "The dragon grew up in your arms, and now it carries you. Who tamed whom is still an open question.",
      "Raise a dragon of your own and ride it."))
feat("feat_aether", 3, "aether:zanite_gemstone", kill_all("aether:slider", "aether:valkyrie_queen", "aether:sun_spirit"),
     ("Три ключа", "Бронза, серебро, золото. На островах больше нет дверей, которые тебя не пускают.",
      "Победи хозяев трёх подземелий Эфира: бронзового, серебряного и золотого."),
     ("Three Keys", "Bronze, silver, gold. No door on the islands is closed to you anymore.",
      "Defeat the masters of the three Aether dungeons: bronze, silver and gold."))
feat("feat_wither", 3, "nether_star", kill("minecraft:wither"),
     ("Тихая звезда", "Три головы замолчали. Осталась звезда, и она почему-то тёплая.", "Победи Визера."),
     ("A Warm Star", "Three heads fell silent. A star is all that's left, and for some reason it is warm.", "Defeat the Wither."))
feat("feat_bosses", 3, "block_factorys_bosses:dragon_skull",
     kill_all("block_factorys_bosses:yeti", "block_factorys_bosses:sandworm", "block_factorys_bosses:underworld_knight",
              "block_factorys_bosses:infernal_dragon", "block_factorys_bosses:kraken", "block_factorys_bosses:pirate_captain"),
     ("Шесть имён", "Снег, песок, лава, море. Шесть чудовищ, и о каждом есть что рассказать у костра.",
      "Победи йети, червя, рыцаря подземья, адского дракона, кракена и капитана пиратов."),
     ("Six Names", "Snow, sand, lava, sea. Six monsters, and a campfire story about each.",
      "Defeat the yeti, sandworm, underworld knight, infernal dragon, kraken and pirate captain."))
feat("feat_orders_30", 3, "cooked_salmon", orders(30),
     ("Тебя ждут", "В деревне для тебя держат место у огня. Котята греют его, пока тебя нет.", "Выполни 30 заказов деревни."),
     ("Waited For", "The village keeps a place by the fire for you. The kittens warm it while you're away.", "Complete 30 village orders."))

# ---- стадия 4
feat("feat_ship", 4, "aeronautics:wooden_propeller", machine("ship_distance", 3000, max_step=100),
     ("Полнеба", "Корабль построен, поднят и прошёл полнеба. Внизу всё стало маленьким, кроме дома.", "Пролети 3000 блоков на летающем корабле."),
     ("Half the Sky", "The ship was built, raised, and has crossed half the sky. Everything below is small now, except home.",
      "Fly 3000 blocks aboard an airship."))
feat("feat_altitude", 4, "aeronautics:aviators_goggles", machine("ship_altitude", 250, "best", land_speed=8),
     ("Выше облаков", "Подняться может каждый корабль. А вот сесть целым умеют немногие.", "Поднимись на корабле выше отметки 250 и мягко сядь."),
     ("Above Clouds", "Any ship can go up. Few know how to come down whole.", "Take a ship above height 250 and land it softly."))
feat("feat_train", 4, "create:schedule", machine("train_distance", 1000, credit="owner"),
     ("По часам", "Поезд идёт от станции к станции сам. Кто-то уже привык на него опаздывать.", "Пусть твой поезд пройдёт 1000 блоков по расписанию."),
     ("On Schedule", "The train runs from station to station by itself. Someone is already used to missing it.",
      "Have your train run 1000 blocks on a schedule."))
feat("feat_passenger", 4, "create:track", machine("passenger_distance", 3000),
     ("Место у окна", "Мир едет мимо, и спешить некуда. Оказывается, путешествовать можно и так.", "Проедь пассажиром поезда 3000 блоков."),
     ("Window Seat", "The world rolls by, and there is no hurry. It turns out you can travel like this, too.",
      "Ride 3000 blocks as a train passenger."))
feat("feat_depth", 4, "create_submarine:sonar", machine("depth", 40, "best"),
     ("Тёмная вода", "Сорок блоков воды над головой. Корпус скрипит, но держит.", "Опустись на подлодке на 40 блоков под воду."),
     ("Dark Water", "Forty blocks of water overhead. The hull creaks, but it holds.", "Take a submarine 40 blocks underwater."))
feat("feat_cannon", 4, "createbigcannons:solid_shot", machine("cannon_range", 100, "best", enemies_only=True),
     ("Точно в цель", "Выстрел, тишина, далёкий удар. Сто блоков, а легло как в упор.", "Попади из большой пушки во врага со 100 блоков."),
     ("Dead On", "A shot, a silence, a distant thud. A hundred blocks, and it landed as if point-blank.",
      "Hit an enemy with a big cannon from 100 blocks away."))
feat("feat_marauders", 4, "hostile_skies:captains_orders", {"type": "event", "event": "marauders", "result": "won", "goal": 1, "mode": "once", "credit": "near"},
     ("Не в этот раз", "Мародёры пришли за сундуками и ушли ни с чем. Те, кто ушёл.", "Отбей все волны налёта мародёров."),
     ("Not This Time", "The marauders came for the chests and left with nothing. Those who left.", "Fight off every wave of a marauder raid."))
feat("feat_machines", 4, "vivacore:orion_core",
     kill("vivacore:scout_drone", "vivacore:infantry_light", "vivacore:infantry_heavy", "vivacore:sniper", "vivacore:tank", "vivacore:helicopter",
          "vivacore:mech_walker", "vivacore:swarm_unit", "vivacore:spotter_drone", "vivacore:gunship", "vivacore:core_guardian", "vivacore:mech_titan",
          "vivacore:scout_drone_infected", "vivacore:infantry_light_infected", "vivacore:infantry_heavy_infected", "vivacore:mech_walker_infected",
          goal=100, shared=True),
     ("Сотня", "Сто машин на всех. Фабрика соберёт новые, но теперь она вас запомнила.", "Уничтожьте вместе 100 машин ОРИОНа."),
     ("One Hundred", "A hundred machines between you all. The factory will build more, but now it remembers you.",
      "Destroy 100 ORION machines together."))
feat("feat_titan", 4, "vivacore:power_actuator", kill("vivacore:mech_titan"),
     ("Джауза упал", "Тридцать блоков брони лежат в поле. Земля ещё долго звенела.", "Победи мех-титана «Джауза»."),
     ("Jauza Is Down", "Thirty blocks of armour lie in the field. The ground rang for a long time.", "Defeat the mech titan \"Jauza\"."))
feat("feat_proto", 4, "spore:cerebrum", kill("spore:proto"),
     ("Разум погас", "Грибница больше ни о чём не думает. На минуту стало слышно один ветер.", "Победи Прото-Разум заражения."),
     ("Lights Out", "The mycelium has no thoughts left. For a minute there was only the wind.", "Defeat the Proto-Hivemind of the infection."))
feat("feat_outbreak", 4, "spore:biomass", {"type": "kill", "namespaces": ["spore"], "during": "outbreak", "goal": 20, "mode": "sum", "credit": "damagers"},
     ("Ни шагу ближе", "Заражение подошло к самому порогу. Порог остался за тобой.", "Уничтожь 20 заражённых, пока идёт вспышка заражения."),
     ("No Closer", "The infection came right to the doorstep. The doorstep is still yours.", "Destroy 20 infected while an outbreak is under way."))
feat("feat_implants", 4, "chromeware:cyber_arm", {"type": "implants", "goal": 4, "mode": "best", "credit": "player"},
     ("Всё ещё ты", "Руки быстрее, глаза острее. Лицо в зеркале знакомое, но ты смотришь дважды.", "Носи 4 импланта одновременно."),
     ("Still You", "Faster hands, sharper eyes. The face in the mirror is familiar, yet you look twice.", "Have 4 implants installed at once."))
feat("feat_caves", 4, "alexscaves:cave_tablet",
     {"type": "biome", "ids": ["alexscaves:" + b for b in ("magnetic_caves", "primordial_caves", "toxic_caves", "abyssal_chasm", "forlorn_hollows", "candy_cavity")],
      "goal": 6, "mode": "set", "credit": "player"},
     ("Шесть глубин", "Магниты, ящеры, яд, бездна, тьма и сахар. И всё это было прямо под домом.",
      "Побывай в 6 пещерах: магнитной, первобытной, токсичной, сахарной, забытой и в бездне."),
     ("Six Depths", "Magnets, dinosaurs, poison, abyss, darkness and sugar. All of it right under the house.",
      "Visit 6 caves: magnetic, primordial, toxic, candy, forlorn and the abyssal chasm."))
feat("feat_orders_60", 4, "tropical_fish", orders(60),
     ("Главная роль", "Котята играют в тебя и ссорятся, кому быть тобой. Староста делает вид, что спит.", "Выполни 60 заказов деревни."),
     ("Leading Role", "The kittens play at being you and squabble over who gets to be you. The elder pretends to sleep.",
      "Complete 60 village orders."))

# ---- стадия 5
feat("feat_nuke", 5, "vivacore:interceptor_round", {"type": "event", "event": "nuke", "result": "won", "goal": 1, "mode": "once", "credit": "online"},
     ("Целое небо", "Ракета не долетела. Утро наступило как обычно, и лучше его ещё не было.", "Перехватите ядерную ракету."),
     ("Whole Sky", "The missile never arrived. Morning came as usual, and there has never been a better one.", "Intercept a nuclear missile."))
feat("feat_moon", 5, "northstar:moon_stone", {"type": "dimension", "ids": ["northstar:moon"], "goal": 1, "mode": "once", "credit": "player"},
     ("Первый след", "Серая пыль, чёрное небо и дом размером с ноготь.", "Ступи на Луну."),
     ("First Step", "Grey dust, a black sky, and home the size of a fingernail.", "Set foot on the Moon."))
feat("feat_planets", 5, "northstar:chiseled_mars_stone",
     {"type": "dimension", "ids": ["northstar:moon", "northstar:mars", "northstar:venus", "northstar:mercury"], "goal": 4, "mode": "set", "credit": "player"},
     ("Четыре неба", "Луна, Марс, Венера, Меркурий. Везде непривычно, и везде скучаешь по траве.", "Побывай на Луне, Марсе, Венере и Меркурии."),
     ("Four Skies", "The Moon, Mars, Venus, Mercury. Strange everywhere, and everywhere you miss the grass.",
      "Visit the Moon, Mars, Venus and Mercury."))
feat("feat_tales", 5, "campfire", {"type": "journal", "ids": [f"tale_{i}" for i in range(1, 6)], "goal": 5, "mode": "set", "credit": "player"},
     ("Кто помнит", "Все пять сказаний старосты. Теперь их помнит не он один.", "Услышь все 5 сказаний старосты."),
     ("Tale Keeper", "All five of the elder's tales. Now he is not the only one who remembers.", "Hear all 5 of the elder's tales."))


def check(mods):
    """Цель каждого подвига есть в сборке. Чего проверить нечем — сказать, а не промолчать."""
    bad, skipped = [], []
    with open(os.path.join(HERE, "registry.json"), encoding="utf-8") as f:
        items = json.load(f)["items"]
    dump = os.path.join(ROOT, "run", "tmp-g1", "srv", "kubejs", "viva_dump.json")
    entities = None
    if os.path.exists(dump):
        with open(dump, encoding="utf-8") as f:
            entities = set(json.load(f)["entities"])
    else:
        skipped.append("сущности (нет viva_dump.json)")
    data = None
    if mods and os.path.isdir(mods):
        data = set()
        for name in os.listdir(mods):
            if name.endswith(".jar"):
                with zipfile.ZipFile(os.path.join(mods, name)) as z:
                    data.update(n for n in z.namelist() if n.startswith("data/") and ("/worldgen/biome/" in n or "/dimension/" in n))
    else:
        skipped.append("биомы и измерения (папка mods не указана)")
    with open(os.path.join(JAVA, "events", "EventKind.java"), encoding="utf-8") as f:
        events = set(re.findall(r'^\s+[A-Z]+\("(\w+)"', f.read(), re.M))
    for id_, k in FEATS.items():
        f = k["feat"]
        t = f["type"]
        ns, p = k["icon"].split(":")
        if p not in items.get(ns, ()):
            bad.append(f"{id_}: нет предмета-иконки {k['icon']}")
        if t not in SIMPLE | MACHINE or f["mode"] not in MODES or f["credit"] not in CREDITS | {"owner"} or f["goal"] < 1:
            bad.append(f"{id_}: неверный вид, mode, credit или goal")
        if f["mode"] == "set" and f["goal"] != len(f.get("entities") or f["ids"]):
            bad.append(f"{id_}: goal не равен длине списка")
        if entities is not None:
            bad += [f"{id_}: нет сущности {e}" for e in f.get("entities", ()) if e not in entities]
            bad += [f"{id_}: нет сущностей мода {n}" for n in f.get("namespaces", ()) if not any(e.startswith(n + ":") for e in entities)]
        if data is not None and t in ("biome", "dimension"):
            sub = "worldgen/biome" if t == "biome" else "dimension"
            bad += [f"{id_}: нет {i}" for i in f["ids"] if "data/{}/{}/{}.json".format(i.split(":")[0], sub, i.split(":")[1]) not in data]
        if t == "journal":
            bad += [f"{id_}: нет записи {i}" for i in f["ids"] if not os.path.exists(os.path.join(RES, "data", "vivacore", "journal", i + ".json"))]
        for e in (f.get("event"), f.get("during")):
            if e and e not in events:
                bad.append(f"{id_}: нет ивента {e}")
        for lang in ("ru", "en"):
            name, text, hint = k[lang]
            if len(name) > 30 or lang == "ru" and (len(text) > 160 or len(hint) > 90):
                bad.append(f"{id_}: {lang} длиннее нормы style.md ({len(name)}/{len(text)}/{len(hint)})")
    return bad, skipped


def files():
    return {i: {"name": f"vivacore.knowledge.{i}", "stage": STAGES[k["stage"] - 1], "kind": "feat", "icon": k["icon"], "feat": k["feat"],
                "hint": f"vivacore.knowledge.{i}.hint", "text": f"vivacore.knowledge.{i}.text"} for i, k in FEATS.items()}


def dump(path, value):
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        json.dump(value, f, ensure_ascii=False, indent=2)
        f.write("\n")


def install():
    engine = ""
    for name in ("KnowledgeLoader.java", "Knowledge.java"):
        p = os.path.join(JAVA, "knowledge", name)
        if os.path.exists(p):
            with open(p, encoding="utf-8") as f:
                engine += f.read()
    if '"feat"' not in engine:
        raise SystemExit("движок ещё не знает kind = feat — подвиги попали бы в испытание как обычные знания. Ничего не записано.")
    for i, d in files().items():
        dump(os.path.join(RES, "data", "vivacore", "knowledge", i + ".json"), d)
    for name, idx in (("ru_ru", "ru"), ("en_us", "en")):
        p = os.path.join(RES, "assets", "vivacore", "lang", name + ".json")
        with open(p, encoding="utf-8") as f:
            lang = json.load(f)
        for i, k in FEATS.items():
            for suffix, text in zip(("", ".text", ".hint"), k[idx]):
                lang.setdefault(f"vivacore.knowledge.{i}{suffix}", text)  # правку писателя не затираем
        dump(p, lang)
    print(f"в ресурсы записано подвигов: {len(FEATS)}")


def main():
    args = sys.argv[1:]
    bad, skipped = check(next((a for a in args if a != "--install"), None))
    for b in bad:
        print("ОШИБКА:", b)
    for s in skipped:
        print("не проверено:", s)
    if bad:
        raise SystemExit(1)
    if "--install" in args:
        install()
        return
    dump(os.path.join(HERE, "feats.json"), files())
    with open(os.path.join(ROOT, "docs", "knowledge", "feats.md"), "w", encoding="utf-8", newline="\n") as f:
        f.write("# Подвиги\n\nФайл собирает `tools/knowledge/feats.py` — руками не править. Тексты — писатель, 22.12.\n"
                "«Машина» — свой замер, делается после простых. В игре с 22.12; в ресурсы их кладёт `feats.py --install`.\n")
        for n in range(1, 6):
            rows = [(i, k) for i, k in FEATS.items() if k["stage"] == n]
            f.write(f"\n## Стадия {n} — {len(rows)}\n\n| id | Название | Как получить | Запись | Мерить | Система |\n|---|---|---|---|---|---|\n")
            for i, k in rows:
                t = k["feat"]["type"]
                f.write(f"| {i} | {k['ru'][0]} | {k['ru'][2]} | {k['ru'][1]} | `{t}` {k['feat']['goal'] // k['feat'].get('scale', 1)} | "
                        f"{'машина' if t in MACHINE else 'простая'} |\n")
    simple = sum(1 for k in FEATS.values() if k["feat"]["type"] in SIMPLE)
    print(f"подвигов: {len(FEATS)} ({' / '.join(str(sum(1 for k in FEATS.values() if k['stage'] == n)) for n in range(1, 6))}), "
          f"простых {simple}, машинами {len(FEATS) - simple}")


if __name__ == "__main__":
    main()
