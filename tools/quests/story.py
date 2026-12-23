# Сюжетная цепочка квестов FTB: от деревни до финала Земли (23.12). Дописывает главу viva_welcome и строки lang ru/en, в названиях
# остальных глав ставит стадию. Чужих строк не трогает, повторный запуск ничего не меняет.
#
#   python tools/quests/story.py <папка config/ftbquests> [ещё папка…]      (клиент и «сервер»; игра и сервер закрыты)
#   python tools/launch/check_quests.py <папка>                             проверка после
#
# Шаг засчитывается сам: задача — скрытое достижение vivacore:story/<веха> (stage/Milestones.java). Тексты — черновики, правит писатель:
# здесь, если квесты ещё не в сборке, иначе прямо в lang сборки (готовую строку скрипт не перезаписывает).
import os
import re
import sys

sys.stdout.reconfigure(encoding="utf-8")
WAKE, CHRONICLE, CAT, NOTE = "0FFD9A886717930A", "3AFD604EF39F87D6", "3BA46687699449C7", "2C91A7E05B3D4F18"
CHAPTER = "5643BBCABC0964A5"
ID = "56495641000000%02X"  # «VIVA» + номер: квест N, его задача N + 0x80


def q(n):
    return ID % n


# номер, веха или предмет, значок, зависимости, x, y, размер, прятать до выполнения прошлых, (ru), (en)
QUESTS = [
    (1, "elder", "minecraft:cod", [CAT], 0, 5, 1.5, False,
     ("Деревня", "Кот доведёт. Отстанешь — напиши &e/viva village&r.\\n\\nСтароста в красной шапке. Поговори с ним до темноты: он ждал десять зим."),
     ("The village", "The cat will lead the way. If you fall behind, type &e/viva village&r.\\n\\nThe elder wears a red hat. Talk to him before dark: he has waited ten winters.")),
    (2, "order", "vivacore:parcel", [q(1)], 2.5, 5, 1, False,
     ("Кому нужна помощь?", "У старосты есть доска с просьбами, одна на всех: кто сдал первым, тому и шпоры. Их берут в лавке.\\n\\nВозьми любую. Деревня помнит, кто помогал."),
     ("Who needs help?", "The elder keeps a board of requests, one for everybody: whoever delivers first gets the spurs. The shop takes them.\\n\\nPick any. The village remembers who helped.")),
    (3, "home", "minecraft:red_bed", [q(1)], 2.5, 7, 1, False,
     ("Дом с печатью", "Построй дом, поспи в нём и попроси старосту позвать строителя. Строитель посмотрит и поставит печать.\\n\\nБез домов с печатью вторую стадию не пройти."),
     ("A stamped home", "Build a home, sleep in it and ask the elder to call the builder. The builder will look around and leave a stamp.\\n\\nThe second stage will not end without stamped homes.")),
    (4, "neighbour", "minecraft:light_gray_bed", [q(2), q(3)], 2.5, 9, 1, False,
     ("Новый сосед", "Когда деревня назовёт тебя другом, спроси старосту о домике для соседа: стены, крыша, свет и светло-серая кровать.\\n\\nСосед придёт на рассвете."),
     ("A new neighbour", "Once the village calls you a friend, ask the elder about a cottage: walls, a roof, light and a light gray bed.\\n\\nThe neighbour will come at dawn.")),
    (5, "stage_2", "minecraft:stone_pickaxe", [CHRONICLE], -2.5, 5, 1.5, False,
     ("Первые шаги", "Стадию открывают вместе: считаются умения всех.\\n\\nСколько осталось, видно в Летописи (&eO&r), на вкладке «Испытание»."),
     ("First steps", "You open a stage together: everyone's skills count.\\n\\nThe Chronicle (&eO&r) shows how many are left, on the Trial tab.")),
    (6, "stage_3", "create:cogwheel", [q(5)], -2.5, 7, 1.5, False,
     ("Самосознание", "Дальше нужны две вещи: умения этой стадии и дом с печатью у каждого.\\n\\nСчёт — в Летописи, вкладка «Испытание»."),
     ("Self-awareness", "Two things are needed now: the skills of this stage and a stamped home for everyone.\\n\\nThe count is in the Chronicle, on the Trial tab.")),
    (7, "stage_4", "minecraft:blaze_rod", [q(6)], -2.5, 9, 1.5, False,
     ("Тепло для отсека", "Отсек, где открылись капсулы, просит тепла: отнеси 20 огненных стержней к терминалу у места крушения. Стержни ищут в крепости Незера.\\n\\nИ ещё умения третьей стадии. Тогда в отсеке загорится свет."),
     ("Warmth for the bay", "The bay where you woke asks for warmth: bring 20 blaze rods to the terminal at the crash site. Look for the rods in a Nether fortress.\\n\\nThe skills of the third stage are needed too. Then the bay will light up.")),
    (8, "item:vivacore:brass_key", "vivacore:brass_key", [q(7)], -2.5, 11, 1, True,
     ("Латунный ключ", "Дверь лаборатории ни рукой, ни рычагом не открыть.\\n\\nНужны слиток латуни, два латунных самородка и боевой чип. Чип носят железные солдаты. Сделай ключ дома: до двери далеко."),
     ("The brass key", "Neither hand nor lever opens the laboratory door.\\n\\nIt takes a brass ingot, two brass nuggets and a combat chip. Iron soldiers carry the chip. Make the key at home: the door is far away.")),
    (9, "orion", "vivacore:code_note", [q(8), NOTE], -2.5, 13, 1.5, True,
     ("Код в кармане", "Метка «Лаборатория» теперь есть в Летописи. Дорога долгая, внутри охрана: собирайтесь вместе.\\n\\nТерминал за латунной дверью ждёт код. Он в записке, что лежит у тебя с первого дня.\\n\\nКод остановит машины навсегда. Сначала собери с них чипы и сервоприводы для большой стройки."),
     ("The code in your pocket", "The Chronicle now has a mark: Laboratory. The road is long and there are guards inside, so go together.\\n\\nThe terminal behind the brass door wants a code. It is in the note you have carried since the first day.\\n\\nThe code stops the machines for good. Collect their chips and servos for the great build first.")),
    (10, "nexus", "minecraft:crimson_fungus", [q(7)], 0, 13, 1.5, True,
     ("Третий трюм", "Этот трюм упал первым и далеко отсюда. Метка «Третий трюм» есть в Летописи, отправляйтесь вместе.\\n\\nБолезнь идёт оттуда, лес вокруг давно не лес. То, что сидит в середине, одному не победить."),
     ("Hold Three", "This hold fell first, and far from here. The Chronicle has a mark, Hold Three. Go together.\\n\\nThe sickness comes from there, and the forest around it stopped being a forest long ago. What sits in the middle is too much for one.")),
    (11, "earth", "minecraft:lantern", [q(9), q(10)], -1.25, 15, 2, True,
     ("Тишина", "Машины стоят, болезнь осталась без корня, лес молчит. Вернись в деревню и поговори со старостой."),
     ("Silence", "The machines stand still, the sickness has lost its root, the forest is quiet. Go back to the village and talk to the elder.")),
    (12, "launch", "minecraft:firework_rocket", [q(7)], 2.5, 11, 1.5, True,
     ("Пусковой комплекс", "Терминал у места крушения теперь показывает большую стройку, одну на всех. Четыре фазы, потом кнопка. Чипы и сервоприводы для неё носят машины.\\n\\nНажимать лучше вместе."),
     ("The launch complex", "The terminal at the crash site now shows a great build, one for everybody. Four phases, then a button. The machines carry the chips and servos it needs.\\n\\nBetter to press it together.")),
    (13, "stage_5", "minecraft:end_crystal", [q(12)], 2.5, 13, 1.5, True,
     ("Озарение", "Комплекс запущен. Осталось вместе добрать умения четвёртой стадии, и небо больше не потолок."),
     ("Insight", "The complex is running. Learn the last skills of the fourth stage together, and the sky is no longer a ceiling.")),
]

STAGES = {"handy_stuff": 2, "sophisticated_systems": 2, "farmers_delight": 2, "create_58fd0ddd46ef0a83": 3, "connected": 3, "confectionary": 3,
          "enchantment_industry": 3, "create_deep_seas": 3, "cc_tweaked": 4, "aeronautics": 4, "aeroworks": 4, "gadgets_and_gizmos": 4, "synaxis": 4,
          "flight_control": 4, "propulsion": 4, "create_stuff_and_additions": 4, "crafts_and_additions": 4, "mob_spawners": 4,
          "create_diesel_generators": 4, "create_big_cannons": 4}


def quest(n, goal, icon, deps, x, y, size, hide):
    task = ID % (n + 0x80)
    if goal.startswith("item:"):
        body = f'\t\t\t\tid: "{task}"\n\t\t\t\titem: {{ count: 1, id: "{goal[5:]}" }}\n\t\t\t\ttype: "item"\n'
    else:
        body = f'\t\t\t\tadvancement: "vivacore:story/{goal}"\n\t\t\t\tcriterion: ""\n\t\t\t\tid: "{task}"\n\t\t\t\ttype: "advancement"\n'
    return ("\t\t{\n\t\t\tdependencies: [" + ", ".join(f'"{d}"' for d in deps) + "]\n"
            + ("\t\t\thide_until_deps_complete: true\n" if hide else "")
            + f'\t\t\ticon: {{\n\t\t\t\tid: "{icon}"\n\t\t\t}}\n\t\t\tid: "{q(n)}"\n\t\t\tsize: {float(size)}d\n\t\t\ttasks: [{{\n{body}\t\t\t}}]\n'
            f"\t\t\tx: {float(x)}d\n\t\t\ty: {float(y)}d\n\t\t}}\n")


def read(p):
    with open(p, encoding="utf-8", newline="") as f:
        return f.read()


def write(p, was, now):
    if was == now:
        return 0
    with open(p, "w", encoding="utf-8", newline="") as f:
        f.write(now)
    return 1


def apply(root):
    base = os.path.join(root, "quests")
    p = os.path.join(base, "chapters", "viva_welcome.snbt")
    was = read(p)
    s = was.replace("\r\n", "\n")
    for d in (WAKE, CHRONICLE, CAT, NOTE):
        if f'id: "{d}"' not in s:
            raise SystemExit(f"{p}: нет квеста {d} — глава другая, ничего не меняю")
    new = "".join(quest(*x[:8]) for x in QUESTS if f'\t\t\tid: "{q(x[0])}"\n' not in s)
    if new:
        assert s.rstrip().endswith("\t]\n}"), "конец главы не такой, как ожидалось"
        s = s.rstrip()[:-len("\t]\n}")] + new + "\t]\n}\n"
    changed = write(p, was, s.replace("\n", "\r\n") if "\r\n" in was else s)
    langs = {x: read(os.path.join(base, "lang", x + ".snbt")) for x in ("ru_ru", "en_us")}
    for n, (code, word) in enumerate((("ru_ru", "стадия"), ("en_us", "stage"))):
        s = langs[code]
        nl = "\r\n" if "\r\n" in s else "\n"
        add = []
        for x in QUESTS:
            if f"quest.{q(x[0])}.title:" not in s:
                title, text = x[8 + n]
                add += [f'\tquest.{q(x[0])}.title: "{title}"', f'\tquest.{q(x[0])}.quest_desc: ["{text}"]']
        for file, stage in STAGES.items():
            m = re.search(r'^\tid: "([0-9A-F]{16})"', read(os.path.join(base, "chapters", file + ".snbt")).replace("\r\n", "\n"), re.M)
            line = re.compile(rf'^(\tchapter\.{m[1]}\.title: ")(.*?)(")(?=\r?$)', re.M)
            own, other = line.search(s), line.search(langs["en_us"])
            title = (own or other)[2]
            if "·" in title and own:
                continue
            title = f"{title.split(' · ')[0]} · {word} {stage}"
            if own:
                s = s[:own.start(2)] + title + s[own.end(2):]
            else:
                add.append(f'\tchapter.{m[1]}.title: "{title}"')
        if add:
            s = s.rstrip()
            assert s.endswith("}")
            s = s[:-1].rstrip() + nl + nl.join(add) + nl + "}" + nl
        changed += write(os.path.join(base, "lang", code + ".snbt"), langs[code], s)
    print(f"{root}: изменено файлов {changed}")


if __name__ == "__main__":
    if len(sys.argv) < 2:
        raise SystemExit(__doc__ or "нужна папка config/ftbquests")
    for r in sys.argv[1:]:
        apply(r)
