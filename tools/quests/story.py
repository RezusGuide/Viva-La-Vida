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


# номер, веха или предмет, значок, зависимости, x, y, размер, прятать до выполнения прошлых, (ru), (en). Ряды — стадии 1–4, слева — порог стадии.
# Номера не менять: по ним FTB хранит прогресс. Зависеть от квестов-галочек («Ты очнулся», «Летопись», «Кот», записка) нельзя:
# галочку игрок может не нажать, и тогда за ней не засчитывается ничего.
QUESTS = [
    # стадия 1
    (1, "elder", "minecraft:cod", [], 0, 5, 1.5, False,
     ("Деревня", "Кот доведёт. Отстанешь — напиши &e/viva village&r.\\n\\nСтароста в красной шапке. Поговори с ним до темноты: он ждал десять зим."),
     ("The village", "The cat will lead the way. If you fall behind, type &e/viva village&r.\\n\\nThe elder wears a red hat. Talk to him before dark: he has waited ten winters.")),
    (14, "bed", "minecraft:red_bed", [q(1)], -2.5, 7, 1, False,
     ("Своя кровать", "Кровать подарит староста. Поставь её до темноты и ляг: что бы ни случилось, проснёшься у неё."),
     ("A bed of your own", "The elder will give you a bed. Place it before dark and lie down: whatever happens, you will wake up beside it.")),
    (2, "order", "vivacore:parcel", [q(1)], 0, 7, 1, False,
     ("Кому нужна помощь?", "У старосты есть доска с просьбами, одна на всех: кто сдал первым, тому и шпоры. Их берут в лавке.\\n\\nВозьми любую. Деревня помнит, кто помогал."),
     ("Who needs help?", "The elder keeps a board of requests, one for everybody: whoever delivers first gets the spurs. The shop takes them.\\n\\nPick any. The village remembers who helped.")),
    (3, "home", "minecraft:oak_door", [q(1)], 2.5, 7, 1, False,
     ("Дом с печатью", "Построй дом, поспи в нём и попроси старосту позвать строителя. Строитель посмотрит и поставит печать.\\n\\nБез домов с печатью вторую стадию не пройти."),
     ("A stamped home", "Build a home, sleep in it and ask the elder to call the builder. The builder will look around and leave a stamp.\\n\\nThe second stage will not end without stamped homes.")),
    (15, "cottage", "minecraft:light_gray_bed", [q(2)], 0, 9, 1, False,
     ("Домик для соседа", "Когда деревня назовёт тебя другом, спроси старосту о домике. Нужны стены, крыша, свет и светло-серая кровать.\\n\\nДомик один на всех, строить можно вместе."),
     ("A cottage for a neighbour", "Once the village calls you a friend, ask the elder about a cottage. It needs walls, a roof, light and a light gray bed.\\n\\nThe cottage counts for everybody, so build it together.")),
    (4, "neighbour", "minecraft:bell", [q(15)], 2.5, 9, 1, False,
     ("Новый сосед", "Домик готов. Сосед придёт на рассвете, если деревне хватает места.\\n\\nПоздоровайся с ним первым."),
     ("A new neighbour", "The cottage is ready. The neighbour will come at dawn, if the village has room.\\n\\nBe the first to say hello.")),
    (5, "stage_2", "minecraft:stone_pickaxe", [], -5, 7, 1.5, False,
     ("Всем вместе", "Стадию открывают вместе: считаются умения всех.\\n\\nСколько осталось, видно в Летописи (&eO&r), на вкладке «Испытание»."),
     ("All together", "You open a stage together: everyone's skills count.\\n\\nThe Chronicle (&eO&r) shows how many are left, on the Trial tab.")),
    # стадия 2
    (16, "iron", "minecraft:iron_pickaxe", [q(5)], -2.5, 12, 1, True,
     ("Железо в руках", "Каменной кирки больше мало. Изучи железные инструменты: с них начинается почти всё на этой стадии."),
     ("Iron in hand", "A stone pickaxe is no longer enough. Learn iron tools: almost everything on this stage starts with them.")),
    (17, "nether", "minecraft:obsidian", [q(16)], -0.5, 12, 1, True,
     ("По ту сторону", "Собери портал и загляни в Незер. Ненадолго и не с пустыми руками.\\n\\nЗапомни дорогу к крепости: она ещё пригодится."),
     ("The other side", "Build a portal and look into the Nether. Not for long, and not empty-handed.\\n\\nRemember the way to the fortress: you will need it.")),
    (18, "building", "minecraft:bricks", [q(5)], 1.5, 12, 1, True,
     ("Стройка для всех", "Спроси старосту, чем помочь деревне. Он покажет место и скажет, что строить.\\n\\nГотово, когда строитель поставит печать."),
     ("A build for everybody", "Ask the elder how to help the village. He will show the place and say what to build.\\n\\nIt is done when the builder leaves his stamp.")),
    (19, "night", "minecraft:clock", [q(5)], 3.5, 12, 1, True,
     ("Беспокойная ночь", "Бывают ночи, когда врагов приходит много. Не прячься: когда врагов побеждено достаточно, об этом скажет строка над хотбаром.\\n\\nУтром зайди к старосте, он ждёт."),
     ("A restless night", "Some nights bring many enemies. Do not hide: a line above the hotbar will say when you have beaten enough of them.\\n\\nSee the elder in the morning, he will be waiting.")),
    (6, "stage_3", "create:cogwheel", [q(5)], -5, 12, 1.5, True,
     ("Крыша для каждого", "Дальше нужны две вещи: умения этой стадии и дом с печатью у каждого.\\n\\nСчёт — в Летописи, вкладка «Испытание»."),
     ("A roof for everyone", "Two things are needed now: the skills of this stage and a stamped home for everyone.\\n\\nThe count is in the Chronicle, on the Trial tab.")),
    # стадия 3
    (20, "cogs", "create:shaft", [q(6)], -2.5, 15, 1, True,
     ("Первые шестерни", "Изучи валы и шестерни. Начни с андезитового сплава.\\n\\nДальше машины будут работать за тебя."),
     ("First cogs", "Learn shafts and cogwheels. Start with andesite alloy.\\n\\nFrom here on, machines will work for you.")),
    (21, "press", "create:mechanical_press", [q(20)], -0.5, 15, 1, True,
     ("Пресс и чаша", "Изучи пресс и чашу. Листы и сплавы понадобятся почти для каждой машины."),
     ("Press and basin", "Learn the press and the basin. Almost every machine needs sheets and alloys.")),
    (22, "rod", "minecraft:blaze_powder", [q(6)], 1.5, 15, 1, True,
     ("Первый стержень", "Отсек, где открылись капсулы, просит тепла. Принеси хотя бы один огненный стержень в терминал у места крушения.\\n\\nСтержни ищут в крепости Незера."),
     ("The first rod", "The bay where you woke asks for warmth. Bring at least one blaze rod to the terminal at the crash site.\\n\\nLook for the rods in a Nether fortress.")),
    (7, "stage_4", "minecraft:blaze_rod", [q(6)], -5, 15, 1.5, True,
     ("Тепло для отсека", "Терминалу у места крушения нужно 20 огненных стержней на всех.\\n\\nИ ещё умения этой стадии. Тогда отсек проснётся и вспомнит, куда упали остальные части."),
     ("Warmth for the bay", "The terminal at the crash site needs 20 blaze rods from all of you.\\n\\nThe skills of this stage are needed too. Then the bay will wake and remember where the other parts fell.")),
    # стадия 4
    (8, "item:vivacore:brass_key", "vivacore:brass_key", [q(7)], -2.5, 18, 1, True,
     ("Латунный ключ", "Дверь лаборатории ни рукой, ни рычагом не открыть.\\n\\nНужны слиток латуни, два латунных самородка и боевой чип. Чип носят железные солдаты. Сделай ключ дома: до двери далеко."),
     ("The brass key", "Neither hand nor lever opens the laboratory door.\\n\\nIt takes a brass ingot, two brass nuggets and a combat chip. Iron soldiers carry the chip. Make the key at home: the door is far away.")),
    (23, "road", "minecraft:spyglass", [q(7)], -2.5, 20, 1, True,
     ("Дальняя дорога", "До меток из Летописи около 30 000 блоков. Дорог две.\\n\\n&eВоздушный корабль&r. Нужен сборщик физики, а его не изучить без левитита. Левитит делают из камня Края. Хватит небольшого аэростата, пропеллера на 32 паруса и пары стаков угля. Лететь около получаса.\\n\\n&eНезер&r. Там дорога в восемь раз короче: раздели x и z метки на 8. Возьми обсидиан и огниво на обратный портал."),
     ("The long road", "The marks in the Chronicle are about 30,000 blocks away. There are two roads.\\n\\n&eAn airship&r. You need the physics assembler, and you cannot learn it without levitite. Levitite is made from end stone. A small balloon, a 32-sail propeller and a couple of stacks of coal will do. The flight takes about half an hour.\\n\\n&eThe Nether&r. The road is eight times shorter there: divide the x and z of the mark by 8. Bring obsidian and a flint and steel for the portal back.")),
    (9, "orion", "vivacore:code_note", [q(8), q(23)], -0.5, 18, 1.5, True,
     ("Код в кармане", "Метка «Лаборатория» — в Летописи. Внутри охрана, идите вместе.\\n\\nТерминал за латунной дверью ждёт код. Он в записке, что лежит у тебя с первого дня. Потеряется — спроси старосту.\\n\\nКод остановит машины ОРИОНа. Больные его не послушают. Сначала собери с них чипы и сервоприводы для большой стройки."),
     ("The code in your pocket", "The Laboratory mark is in the Chronicle. There are guards inside, so go together.\\n\\nThe terminal behind the brass door wants a code. It is in the note you have carried since the first day. If you lose it, see the elder.\\n\\nThe code stops ORION's machines. The sick ones will not listen. Collect their chips and servos for the great build first.")),
    (10, "nexus", "minecraft:crimson_fungus", [q(23)], -0.5, 20, 1.5, True,
     ("Третий трюм", "Этот трюм упал в другой стороне, дорога такая же долгая. Метка — в Летописи.\\n\\nОттуда идёт заражение. То, что сидит в середине, одному не победить."),
     ("Hold Three", "This hold fell on the other side, and the road is just as long. The mark is in the Chronicle.\\n\\nThe infection comes from there. What sits in the middle is too much for one.")),
    (11, "earth", "minecraft:lantern", [q(9), q(10)], 1.75, 19, 2, True,
     ("Тишина", "Машины стоят, болезнь осталась без корня, лес молчит. Вернись в деревню и поговори со старостой."),
     ("Silence", "The machines stand still, the sickness has lost its root, the forest is quiet. Go back to the village and talk to the elder.")),
    (12, "launch", "minecraft:firework_rocket", [q(7)], -5, 18, 1.5, True,
     ("Пусковой комплекс", "Терминал у места крушения теперь показывает большую стройку, одну на всех. Четыре фазы, потом кнопка. Чипы и сервоприводы для неё носят машины.\\n\\nНажимать лучше вместе."),
     ("The launch complex", "The terminal at the crash site now shows a great build, one for everybody. Four phases, then a button. The machines carry the chips and servos it needs.\\n\\nBetter to press it together.")),
    (13, "stage_5", "minecraft:end_crystal", [q(12)], -5, 20, 1.5, True,
     ("Последнее усилие", "Комплекс запущен. Осталось вместе добрать умения этой стадии, и небо больше не потолок."),
     ("One last push", "The complex is running. Learn the last skills of this stage together, and the sky is no longer a ceiling.")),
]

STAGES = {"handy_stuff": 2, "sophisticated_systems": 2, "farmers_delight": 2, "create_58fd0ddd46ef0a83": 3, "connected": 3, "confectionary": 3,
          "enchantment_industry": 3, "create_deep_seas": 3, "cc_tweaked": 4, "aeronautics": 4, "aeroworks": 4, "gadgets_and_gizmos": 4, "synaxis": 4,
          "flight_control": 4, "propulsion": 4, "create_stuff_and_additions": 4, "crafts_and_additions": 4, "mob_spawners": 4,
          "create_diesel_generators": 4, "create_big_cannons": 4}


# Квесты модов, у которых не было русского названия (ID: (название, описание — своими словами, коротко)).
RU = {
    "1F8C7E4FF3FCF23B": ("Кто тут пряничный человечек?!", "Не догонишь!"),
    "53BC23A56A1080A0": ("&cКоннекторы&r", "Соединяют машины проводом и передают энергию (FE). Медная катушка подходит к коннекторам слабого тока."),
    "125C1B72258B20FE": ("&cЭлектромотор и генератор&r", "Мотор крутит валы за счёт энергии (FE), генератор делает энергию из вращения."),
    "4C476592AA64996B": ("&cКатушка Теслы&r", "Заряжает электрические предметы, а ещё бьёт током игроков и мобов."),
    "54F19B1B03509CEE": ("Пушка", None),
    "4C6346743A45D50A": ("Автопушка", None),
    "6EF2FEEA043BF642": ("Пушки посложнее", None),
    "0C89A5F227C52FA5": ("Спаренная автопушка", None),
    "3895AD704107325F": ("Тяжёлая автопушка", None),
    "18160A3FFCD85FD5": ("Ракетный блок", None),
    "468F6E0151E77E71": ("Пустой ловец душ", None),
    "167C5A3841D3B89F": ("Ловля душ", "Ослабь моба зельем слабости и лови. Чем меньше моб, тем быстрее он попадётся. Боссов поймать нельзя."),
    "35AE07F6A0F11A4D": ("Механический спавнер", "Создаёт мобов из ловца душ. Нужны вращение от 128 об/мин и жидкость по трубам. Чем живучее моб, тем больше нагрузка. Область меняют ключом или пустой рукой."),
    "401990422501F5A3": ("Первый моб", "Вставь ловец душ, подай жидкость (какую — смотри в JEI) и вращение от 128 об/мин. Если рядом уже 6 таких мобов, спавнер ждёт."),
}


# Замены в уже стоящих квестах: язык -> [(строка, было, стало)]. Меняется, только если там ровно прежний текст.
# «Ты очнулся»: имя голоса убрано, Жива представится сама (vivacore.zhiva.first.name). «Тепло для отсека»: свет в отсеке не загорается.
# Названия стадий до их открытия не выдаём (Батыр, 23.12): квесты стадий названы по делу.
REPLACE = {
    "ru_ru": [(f"quest.{WAKE}.quest_desc",
               "Отсек разбитого корабля, открытая капсула, ни одного воспоминания. И тихий голос в голове.\\n\\nЕё зовут Жива. Она не скажет всего, но плохого не посоветует.\\n\\nСнаружи ждёт кот. Иди за ним.",
               "Отсек разбитого корабля, открытая капсула, ни одного воспоминания. И тихий голос в голове.\\n\\nОн не скажет всего, но плохого не посоветует.\\n\\nСнаружи ждёт кот. Иди за ним."),
              (f"quest.{q(7)}.quest_desc",
               "Терминалу у места крушения нужно 20 огненных стержней на всех.\\n\\nИ ещё умения этой стадии. Тогда в отсеке загорится свет.",
               "Терминалу у места крушения нужно 20 огненных стержней на всех.\\n\\nИ ещё умения этой стадии. Тогда отсек проснётся и вспомнит, куда упали остальные части."),
              (f"quest.{q(5)}.title", "Первые шаги", "Всем вместе"),
              (f"quest.{q(6)}.title", "Самосознание", "Крыша для каждого"),
              (f"quest.{q(13)}.title", "Озарение", "Последнее усилие")],
    "en_us": [(f"quest.{WAKE}.quest_desc",
               "The bay of a wrecked ship, an open capsule, not a single memory. And a quiet voice in your head.\\n\\nHer name is Zhiva. She will not tell you everything, but she will not lead you wrong.\\n\\nA cat is waiting outside. Follow it.",
               "The bay of a wrecked ship, an open capsule, not a single memory. And a quiet voice in your head.\\n\\nIt will not tell you everything, but it will not lead you wrong.\\n\\nA cat is waiting outside. Follow him."),
              (f"quest.{q(7)}.quest_desc",
               "The terminal at the crash site needs 20 blaze rods from all of you.\\n\\nThe skills of this stage are needed too. Then the bay will light up.",
               "The terminal at the crash site needs 20 blaze rods from all of you.\\n\\nThe skills of this stage are needed too. Then the bay will wake and remember where the other parts fell."),
              (f"quest.{q(5)}.title", "First steps", "All together"),
              (f"quest.{q(6)}.title", "Self-awareness", "A roof for everyone"),
              (f"quest.{q(13)}.title", "Insight", "One last push")],
}


def deps_line(deps):
    return "\t\t\tdependencies: [" + ", ".join(f'"{d}"' for d in deps) + "]\n" if deps else ""


def relink(s, n, deps):
    """Зависимости уже стоящего квеста — как в QUESTS; остальное в нём не трогаем."""
    at = s.find(f'\t\t\tid: "{q(n)}"\n')
    if at < 0:
        return s
    start = s.rindex("\n\t\t{\n", 0, at) + len("\n\t\t{\n")
    head = s[start:at]
    m = re.search(r"\t\t\tdependencies: \[([^\]]*)\]\n", head)
    if re.findall(r"[0-9A-F]{16}", m[1] if m else "") == deps:
        return s
    return s[:start] + deps_line(deps) + (head.replace(m[0], "", 1) if m else head) + s[at:]


def quest(n, goal, icon, deps, x, y, size, hide):
    task = ID % (n + 0x80)
    if goal.startswith("item:"):
        body = f'\t\t\t\tid: "{task}"\n\t\t\t\titem: {{ count: 1, id: "{goal[5:]}" }}\n\t\t\t\ttype: "item"\n'
    else:
        body = f'\t\t\t\tadvancement: "vivacore:story/{goal}"\n\t\t\t\tcriterion: ""\n\t\t\t\tid: "{task}"\n\t\t\t\ttype: "advancement"\n'
    return ("\t\t{\n" + deps_line(deps)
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
    for x in QUESTS:
        s = relink(s, x[0], x[3])
    changed = write(p, was, s.replace("\n", "\r\n") if "\r\n" in was else s)
    langs = {x: read(os.path.join(base, "lang", x + ".snbt")) for x in ("ru_ru", "en_us")}
    for n, (code, word) in enumerate((("ru_ru", "стадия"), ("en_us", "stage"))):
        s = langs[code]
        for key, old, new in REPLACE[code]:
            form = '\t%s: "%s"' if key.endswith(".title") else '\t%s: ["%s"]'
            s = s.replace(form % (key, old), form % (key, new))
        nl = "\r\n" if "\r\n" in s else "\n"
        add = []
        for x in QUESTS:
            if f"quest.{q(x[0])}.title:" not in s:
                title, text = x[8 + n]
                add += [f'\tquest.{q(x[0])}.title: "{title}"', f'\tquest.{q(x[0])}.quest_desc: ["{text}"]']
        for id_, (title, text) in RU.items() if code == "ru_ru" else ():
            if f"quest.{id_}.title:" not in s and f"quest.{id_}.title:" in langs["en_us"]:
                add.append(f'\tquest.{id_}.title: "{title}"')
                if text and f"quest.{id_}.quest_desc:" not in s:
                    add.append(f'\tquest.{id_}.quest_desc: ["{text}"]')
                if text and f"quest.{id_}.quest_subtitle:" in langs["en_us"] and f"quest.{id_}.quest_subtitle:" not in s:
                    add.append(f'\tquest.{id_}.quest_subtitle: ""')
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
