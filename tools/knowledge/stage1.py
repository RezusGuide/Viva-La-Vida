# Стадия 1 «Рождение»: обычное начало без железа и алмазов (решение 15.12: старт с кремнём отменён).
# Открыто без знаний: всё ванильное, что не ниже, — отделка и мебель тоже (Г1, 20.12). Знание закрывает первые дела —
# по ним видно, как игрок учится жить после крушения. Железо и алмазы — стадия 2 (itemStages), Незер — стадия 2 (dimensionStages).
import sys

g = sys.modules["__main__"]
CRAFT, BLOCK, FIND, ANY, MOB = g.CRAFT, g.BLOCK, g.FIND, g.ANY, g.MOB

WOODS = ["oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "mangrove", "cherry", "bamboo", "crimson", "warped"]


def recipe(*ids):  # узнаётся по ингредиентам именно этих рецептов — ключ группы, а не любая мелочь из неё
    return [{"type": "ingredients", "recipe": r} for r in ids]


def take(*ids):  # подобрать именно эти предметы
    return [{"type": "pickup", "item": i} for i in ids]


def build(b, S):
    k = b.k
    # --- первые инструменты и огонь ---
    k("crafting_table", S, ["crafting_table"], BLOCK,
      ("Верстак", "Ровный стол с инструментами: на нём получается то, что не собрать в руках.",
       "Доски уже есть. Что из них собрать, чтобы работать было удобнее?"),
      ("Crafting Table", "A flat bench with tools: it makes things you cannot put together by hand.",
       "You have planks. What would make working with them easier?"))
    k("wooden_tools", S, ["wooden_pickaxe", "wooden_axe", "wooden_shovel", "wooden_hoe", "wooden_sword"],
      recipe("minecraft:wooden_pickaxe") + [{"type": "look_player"}],
      ("Деревянные инструменты", "Первые инструменты: слабые, но с ними руки целы, а камень поддаётся.",
       "Палка в руке — уже рычаг. А если приделать к ней доску?"),
      ("Wooden Tools", "Your first tools: weak, but your hands stay whole and stone gives way.",
       "A stick in your hand is already a lever. What if you fix a plank to it?"))
    k("stone_tools", S, ["stone_pickaxe", "stone_axe", "stone_shovel", "stone_hoe", "stone_sword"],
      recipe("minecraft:stone_pickaxe") + [{"type": "look_player"}],
      ("Каменные инструменты", "Камень прочнее дерева и тупится медленнее.", "Деревянная кирка быстро тупится. Что твёрже?"),
      ("Stone Tools", "Stone is tougher than wood and dulls more slowly.", "A wooden pickaxe wears out fast. What is harder?"))
    k("furnace", S, ["furnace"],
      recipe("minecraft:furnace") + [{"type": "look"}],
      ("Печь", "Камень держит жар. Внутри плавится руда и готовится еда.", "Чем сложить очаг, чтобы он не сгорел сам?"),
      ("Furnace", "Stone keeps the heat. Ore melts inside and food gets cooked.",
       "What can you build a hearth from so that it does not burn down?"))
    k("smoker", S, ["smoker"], BLOCK,
      ("Коптильня", "Печь, обложенная брёвнами: мясо и рыба готовятся вдвое быстрее.",
       "Печь хороша, но мясо в ней готовится долго. Чем её обложить?"),
      ("Smoker", "A furnace wrapped in logs: meat and fish cook twice as fast.",
       "A furnace is good, but meat takes long in it. What could you wrap it in?"))
    k("campfire", S, ["campfire"], BLOCK,
      ("Костёр", "Греет, светит и жарит четыре куска мяса сразу. Дым над ним виден издалека.", "Брёвна, палки и немного угля."),
      ("Campfire", "It warms, gives light and cooks four pieces of meat at once. Its smoke is seen from afar.",
       "Logs, sticks and a bit of coal."))
    k("torch", S, ["torch"],
      recipe("minecraft:torch") + [{"type": "look"}],
      ("Факел", "Палка и уголь дают свет на всю ночь. В темноте рождаются чудовища — свет их не пускает.",
       "Уголь хорошо горит, но держать его в руке больно."),
      ("Torch", "A stick and some coal give light for the whole night. Monsters are born in darkness; light keeps them out.",
       "Coal burns well, but holding it hurts."))
    # --- дом ---
    k("chest", S, ["chest", "barrel"],
      recipe("minecraft:chest") + [{"type": "look"}],
      ("Сундук и бочка", "Ящик с крышкой: вещи целы, а руки свободны.", "Карманы полные, а доски ещё остались."),
      ("Chest and Barrel", "A box with a lid: your things are safe and your hands are free.",
       "Your pockets are full and there are planks left."))
    k("bed", S, ["~minecraft:beds"],
      recipe("minecraft:white_bed", "minecraft:black_bed", "minecraft:gray_bed", "minecraft:light_gray_bed", "minecraft:brown_bed") + [{"type": "look"}],
      ("Кровать", "Мягкое место, где проходит ночь и куда ты вернёшься после смерти.", "Шерсть и доски: спать на земле холодно."),
      ("Bed", "A soft place to pass the night and to return to after death.", "Wool and planks: the ground is cold to sleep on."))
    # --- стройка ---
    k("glass", S, ["glass", "glass_pane", "*_stained_glass", "*_stained_glass_pane", "glass_bottle", "tinted_glass"],
      recipe("minecraft:glass") + [{"type": "look"}],
      ("Стекло", "Песок в огне становится прозрачным: окна, бутылки, цветное стекло.",
       "Песок в печи плавится. Что выйдет, если подождать?"),
      ("Glass", "Sand in fire turns clear: windows, bottles, stained glass.", "Sand melts in the furnace. What comes out if you wait?"))
    k("copper_craft", S, ["copper_block", "cut_copper", "cut_copper_stairs", "cut_copper_slab", "chiseled_copper",
                          "copper_door", "copper_trapdoor", "copper_grate", "lightning_rod"],
      [{"type": "pickup"}, {"type": "look"}, {"type": "ingredients"}],
      ("Медь", "Мягкий рыжий металл: со временем зеленеет. Громоотвод уводит молнию в землю.",
       "Рыжие крапинки в камне. Что из них выплавить?"),
      ("Copper", "A soft orange metal that turns green with time. A lightning rod leads lightning into the ground.",
       "Orange specks in the stone. What can you smelt from them?"))
    k("optics", S, ["spyglass", "brush"], CRAFT,
      ("Подзорная труба и кисть", "Аметист и медь приближают дальнее, перо и медь бережно счищают песок с находок.",
       "Аметист пропускает свет странно. Можно ли сквозь него смотреть?"),
      ("Spyglass and Brush", "Amethyst and copper bring far things close; feather and copper gently sweep sand off finds.",
       "Amethyst bends light strangely. Can you look through it?"))
    # --- в путь ---
    k("boats", S, ["~minecraft:boats", "~minecraft:chest_boats", "midgard:*_boat"], CRAFT,
      ("Лодки", "Доски, выгнутые чашей, держатся на воде. С сундуком — везут груз.", "Дерево плавает. А если лечь на него целиком?"),
      ("Boats", "Planks bent into a bowl float. With a chest, they carry cargo.", "Wood floats. What if all of you lay on it?"))
    k("leather_armor", S, ["leather_helmet", "leather_chestplate", "leather_leggings", "leather_boots"],
      recipe("minecraft:leather_chestplate") + take("minecraft:leather_helmet", "minecraft:leather_chestplate", "minecraft:leather_leggings", "minecraft:leather_boots") + [{"type": "look_player"}],
      ("Кожаная броня", "Немного защищает и красится в любой цвет.", "Кожа защищала корову. Защитит и тебя?"),
      ("Leather Armor", "It protects a little and can be dyed any colour.", "Leather protected the cow. Will it protect you?"))
    k("archery", S, ["bow", "arrow"],
      recipe("minecraft:bow") + take("minecraft:bow") + [{"type": "look_player"}],
      ("Лук и стрелы", "Нить, палка, кремень и перо. Теперь страшное может и не дойти до тебя.",
       "Зачем подпускать врага, если можно ударить издалека?"),
      ("Bow and Arrows", "String, a stick, flint and a feather. Now the frightening thing may never reach you.",
       "Why let the enemy close in if you can strike from afar?"))
    k("fishing", S, ["fishing_rod"],
      recipe("minecraft:fishing_rod") + take("minecraft:fishing_rod") + [{"type": "look_player"}],
      ("Удочка", "Палки и нить: рыба, а иногда и что-то со дна.", "В воде плещется еда. Чем её достать?"),
      ("Fishing Rod", "Sticks and string: fish, and sometimes something from the bottom.", "There is food splashing in the water. How do you reach it?"))
    k("writing", S, ["paper", "book", "writable_book"]
      + ["bookshelf", "chiseled_bookshelf", "lectern"],
      recipe("minecraft:paper") + take("minecraft:paper", "minecraft:book", "minecraft:writable_book") + [{"type": "look_player"}],
      ("Письмо", "Бумага, перо, чернила. Что узнал один, прочтут остальные. А полка помнит и то, что забудете вы.",
       "Тростник у воды тонкий и ровный. Что выйдет, если его разгладить?"),
      ("Writing", "Paper, a quill, ink. What one of you learns, the rest can read. And a shelf remembers what you forget.",
       "The cane by the water is thin and even. What comes of it if you press it flat?"))
    k("lead", S, ["lead"], ANY,
      ("Поводок", "Нить и слизь: зверь пойдёт за тобой куда угодно.", "Как привести овцу домой, если она не хочет идти?"),
      ("Lead", "String and slime: an animal will follow you anywhere.", "How do you bring a sheep home if it does not want to come?"))
    k("village_crafts", S, ["loom", "fletching_table", "cartography_table"],
      recipe("minecraft:loom", "minecraft:cartography_table") + [{"type": "look"}],
      ("Ремёсла деревни", "Ткацкий станок, стол лучника, стол картографа. Посмотри, кто за каким стоит, и поймёшь деревню.",
       "В деревнях у каждого своё дело. Чем они работают?"),
      ("Village Crafts", "A loom, a fletching table, a cartography table. See who stands at which, and you will understand the village.",
       "In villages everyone has a trade. What do they work with?"))
    # --- еда ---
    k("bread", S, ["bread", "cookie", "pumpkin_pie"],
      recipe("minecraft:bread") + take("minecraft:bread") + [{"type": "look_player"}],
      ("Выпечка", "Хлеб, печенье и тыквенный пирог: зерно и сахар кормят лучше сырых колосьев.", "Пшеницу можно есть не только коровам."),
      ("Baking", "Bread, cookies and pumpkin pie: grain and sugar feed you better than raw ears.", "Wheat is not just for cows."))
    k("composter", S, ["composter"], BLOCK,
      ("Компостер", "Лишние семена и листья превращаются в костную муку для грядок.", "Сколько семян пропадает зря! Куда их деть?"),
      ("Composter", "Spare seeds and leaves turn into bone meal for your crops.", "So many seeds go to waste! Where could they go?"))
    # --- звери: узнать, увидев зверя или взяв его добычу ---
    k("cow", S, ["beef", "cooked_beef"], MOB,
      ("Корова", "Спокойный зверь: мясо, кожа и молоко.", "Кто это мычит на лугу?"),
      ("Cow", "A calm animal: meat, leather and milk.", "Who is mooing in the meadow?"), entities=["cow", "mooshroom"])
    k("pig", S, ["porkchop", "cooked_porkchop"], MOB,
      ("Свинья", "Ест что дадут и сама становится едой. На морковке за ней можно ехать.", "Кто хрюкает в кустах?"),
      ("Pig", "It eats whatever it is given and becomes food itself. A carrot on a stick can steer it.", "Who is oinking in the bushes?"),
      entities=["pig"])
    k("sheep", S, ["mutton", "cooked_mutton"], MOB,
      ("Овца", "Шерсть отрастает снова, а мясо — один раз.", "Кто там пасётся в белой шубе?"),
      ("Sheep", "Its wool grows back; its meat only comes once.", "Who is grazing out there in a white coat?"), entities=["sheep"])
    k("chicken", S, ["chicken", "cooked_chicken"], MOB,
      ("Курица", "Яйца, перья и мясо. Сырую курицу лучше не есть.", "Кто кудахчет у деревни?"),
      ("Chicken", "Eggs, feathers and meat. Better not eat it raw.", "Who is clucking by the village?"), entities=["chicken"])
    # --- ночь: мобы и их добыча ---
    k("zombie", S, ["rotten_flesh"], MOB,
      ("Зомби", "Мертвец, который не лежит. Боится солнца, но не воды.", "Ночью кто-то стонет и шаркает за стеной."),
      ("Zombie", "A dead man who will not lie down. Afraid of the sun, not of water.", "At night something groans and shuffles past the wall."),
      entities=["zombie", "zombie_villager", "husk", "drowned"])
    k("skeleton", S, ["bone", "bone_block"], MOB,
      ("Скелет", "Стреляет без промаха из темноты. Из костей выходит мука для грядок.",
       "Ночью кто-то стучит костями и стреляет."),
      ("Skeleton", "It shoots true from the darkness. Its bones make meal for your crops.", "At night something rattles its bones and shoots."),
      entities=["skeleton", "stray", "bogged"])
    k("spider", S, ["string", "spider_eye", "fermented_spider_eye"], MOB,
      ("Паук", "Лезет по стенам и видит в темноте. Нить — для луков и удочек.", "Кто-то шуршит на стене, а глаза светятся."),
      ("Spider", "It climbs walls and sees in the dark. Its thread is for bows and rods.", "Something rustles on the wall, eyes glowing."),
      entities=["spider", "cave_spider"])
    k("creeper", S, ["gunpowder"], MOB,
      ("Крипер", "Подходит тихо, уходит громко. После него остаётся порох.",
       "Шипение за спиной. Беги."),
      ("Creeper", "It comes quietly and leaves loudly. What it leaves behind is gunpowder.",
       "A hiss behind you. Run."), entities=["creeper"])
    k("enderman", S, ["ender_pearl"], MOB,
      ("Эндермен", "Высокий, тёмный, переносит блоки. Не смотри ему в глаза. Жемчужина переносит того, кто её бросил.",
       "Высокая тень на краю леса. Почему так тревожно на неё смотреть?"),
      ("Enderman", "Tall, dark, carries blocks. Do not look it in the eye. Its pearl carries whoever throws it.",
       "A tall shadow at the edge of the forest. Why is it so unsettling to look at?"), entities=["enderman"])
    k("slime", S, ["slime_ball", "slime_block"], MOB,
      ("Слизень", "Прыгучий куб из болот и глубоких пещер. Слизь клеит и пружинит.", "Что-то зелёное прыгает в низине."),
      ("Slime", "A bouncing cube from swamps and deep caves. Its slime glues and springs.", "Something green bounces in the lowland."),
      entities=["slime"])
    # --- ты здесь не случайно ---
    k("crash_site", S, ["vivacore:cryo_capsule", "vivacore:dead_console", "vivacore:hull_panel", "vivacore:cable_bundle",
                        "vivacore:emergency_light", "vivacore:emergency_light_red"], FIND,
      ("Отсек", "Обломки, в которых открылись капсулы. На каждой панели один и тот же знак: семь точек, как созвездие. Снаружи тихо.",
       "Вокруг обломки. Осмотрись, прежде чем уйти."),
      ("The Bay", "The wreckage where the capsules opened. Every panel bears the same sign: seven dots, like a constellation. It is quiet outside.",
       "There is wreckage all around. Look about before you leave."))
