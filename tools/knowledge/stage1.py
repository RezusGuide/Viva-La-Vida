# Стадия 1 «Рождение»: обычное начало без железа и алмазов (решение 15.12: старт с кремнём отменён).
# Открыто без знаний: всё ванильное, что не ниже. Знание закрывает первые «изобретения» — по ним видно, как
# игрок учится жить после крушения. Железо и алмазы — стадия 2 (itemStages), Незер — стадия 2 (dimensionStages).
import sys

g = sys.modules["__main__"]
CRAFT, BLOCK, FIND, ANY, MOB = g.CRAFT, g.BLOCK, g.FIND, g.ANY, g.MOB

WOODS = ["oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "mangrove", "cherry", "bamboo", "crimson", "warped"]


def build(b, S):
    k = b.k
    # --- первые инструменты и огонь ---
    k("crafting_table", S, ["crafting_table"], BLOCK,
      ("Верстак", "Ровный стол с инструментами: на нём получается то, что не собрать в руках.",
       "Доски уже есть. Что из них собрать, чтобы работать было удобнее?"),
      ("Crafting Table", "A flat bench with tools: it makes things you cannot put together by hand.",
       "You have planks. What would make working with them easier?"))
    k("wooden_tools", S, ["wooden_pickaxe", "wooden_axe", "wooden_shovel", "wooden_hoe", "wooden_sword"], CRAFT,
      ("Деревянные инструменты", "Первые инструменты: слабые, но с ними руки целы, а камень поддаётся.",
       "Палка в руке — уже рычаг. А если приделать к ней доску?"),
      ("Wooden Tools", "Your first tools: weak, but your hands stay whole and stone gives way.",
       "A stick in your hand is already a lever. What if you fix a plank to it?"))
    k("stone_tools", S, ["stone_pickaxe", "stone_axe", "stone_shovel", "stone_hoe", "stone_sword"], CRAFT,
      ("Каменные инструменты", "Камень прочнее дерева и тупится медленнее.", "Деревянная кирка быстро тупится. Что твёрже?"),
      ("Stone Tools", "Stone is tougher than wood and dulls more slowly.", "A wooden pickaxe wears out fast. What is harder?"))
    k("furnace", S, ["furnace"], BLOCK,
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
    k("torch", S, ["torch"], BLOCK,
      ("Факел", "Палка и уголь дают свет на всю ночь. В темноте рождаются чудовища — свет их не пускает.",
       "Уголь хорошо горит, но держать его в руке больно."),
      ("Torch", "A stick and some coal give light for the whole night. Monsters are born in darkness; light keeps them out.",
       "Coal burns well, but holding it hurts."))
    # --- дом ---
    k("chest", S, ["chest", "barrel"], BLOCK,
      ("Сундук и бочка", "Ящик с крышкой: вещи целы, а руки свободны.", "Карманы полные, а доски ещё остались."),
      ("Chest and Barrel", "A box with a lid: your things are safe and your hands are free.",
       "Your pockets are full and there are planks left."))
    k("bed", S, ["~minecraft:beds"], BLOCK,
      ("Кровать", "Мягкое место, где проходит ночь и куда ты вернёшься после смерти.", "Шерсть и доски: спать на земле холодно."),
      ("Bed", "A soft place to pass the night and to return to after death.", "Wool and planks: the ground is cold to sleep on."))
    k("carpentry", S, ["~minecraft:wooden_doors", "~minecraft:wooden_trapdoors", "~minecraft:fence_gates",
                       "~minecraft:wooden_fences", "ladder", "~minecraft:signs", "scaffolding",
                       "midgard:*_door", "midgard:*_trapdoor", "midgard:*_fence", "midgard:*_fence_gate", "midgard:*_sign"],
      CRAFT,
      ("Плотницкое дело", "Двери, люки, заборы, калитки, лестницы, таблички и леса — дом становится домом.",
       "Стены есть. Как войти и не впустить ночь?"),
      ("Carpentry", "Doors, trapdoors, fences, gates, ladders, signs and scaffolding — a house becomes a home.",
       "You have walls. How do you get in and keep the night out?"),
      exclude=("midgard:*_hanging_sign", "midgard:*_wall_sign"))
    k("library", S, ["bookshelf", "chiseled_bookshelf", "lectern"], BLOCK,
      ("Книжные полки", "Полки и аналой: книги стоят на виду, и их легко найти.", "Книг стало много. Где им стоять?"),
      ("Bookshelves", "Shelves and a lectern: books stand in sight and are easy to find.", "You have many books now. Where should they stand?"))
    k("home_decor", S, ["item_frame", "painting", "armor_stand", "flower_pot"], CRAFT,
      ("Уют", "Рамки, картины, стойка для брони и горшок с цветком: дом, а не нора.",
       "Стены голые. Чем сделать дом своим?"),
      ("Comfort", "Frames, paintings, an armor stand and a flower pot: a home, not a burrow.",
       "The walls are bare. How do you make the house your own?"))
    k("textiles", S, ["*_carpet", "*_banner", "~minecraft:wool"], CRAFT,
      ("Ткани", "Цветная шерсть, ковры и знамёна: тепло под ногами и свой знак над домом.",
       "Шерсть мягкая. Можно ли её покрасить и постелить?"),
      ("Textiles", "Colored wool, carpets and banners: warmth underfoot and your sign above the house.",
       "Wool is soft. Can you dye it and spread it out?"),
      exclude=("minecraft:white_wool", "minecraft:moss_carpet", "minecraft:pink_petals"))
    k("dyes", S, ["*_dye"], CRAFT,
      ("Красители", "Цветы, ягоды и уголь дают краску для шерсти, стекла и глины.",
       "Цветок оставил на пальцах цвет. Можно ли его сохранить?"),
      ("Dyes", "Flowers, berries and coal give paint for wool, glass and clay.",
       "A flower left color on your fingers. Can you keep it?"))
    # --- стройка ---
    k("glass", S, ["glass", "glass_pane", "*_stained_glass", "*_stained_glass_pane", "glass_bottle", "tinted_glass"], BLOCK,
      ("Стекло", "Песок в огне становится прозрачным: окна, бутылки, цветное стекло.",
       "Песок в печи плавится. Что выйдет, если подождать?"),
      ("Glass", "Sand in fire turns clear: windows, bottles, stained glass.", "Sand melts in the furnace. What comes out if you wait?"))
    k("pottery", S, ["brick", "bricks", "brick_stairs", "brick_slab", "brick_wall", "decorated_pot", "terracotta", "*_terracotta"], BLOCK,
      ("Глина и кирпич", "Глина из реки, обожжённая в печи: кирпич, терракота и горшки.",
       "Серая глина на дне реки мягкая. А если её обжечь?"),
      ("Clay and Brick", "River clay fired in a kiln: bricks, terracotta and pots.", "The grey clay on the riverbed is soft. What if you fire it?"),
      exclude=("minecraft:*_glazed_terracotta",))
    k("glazed_terracotta", S, ["*_glazed_terracotta"], BLOCK,
      ("Глазурь", "Цветная терракота во второй раз в печи покрывается узором.", "Цветная глина обожжена. А если обжечь ещё раз?"),
      ("Glaze", "Colored terracotta fired a second time gets a pattern.", "The colored clay is fired. What if you fire it again?"))
    k("masonry", S, ["stone_bricks", "stone_brick_*", "mossy_stone_brick*", "cracked_stone_bricks", "chiseled_stone_bricks",
                     "smooth_stone", "smooth_stone_slab", "stone_stairs", "stone_slab"], BLOCK,
      ("Каменная кладка", "Обожжённый и тёсаный камень: ровные стены, которые не сгорят.",
       "Булыжник неровный. Как сложить из камня ровную стену?"),
      ("Masonry", "Fired and dressed stone: even walls that will not burn.", "Cobblestone is rough. How do you build an even stone wall?"))
    k("rural_building", S, ["hay_block", "dried_kelp", "dried_kelp_block", "packed_mud", "mud_bricks", "mud_brick_*"], BLOCK,
      ("Деревенская стройка", "Сено в тюках, сушёная ламинария, кирпич из грязи с соломой.",
       "Грязь у болота липкая. А если смешать её с пшеницей?"),
      ("Rural Building", "Bales of hay, dried kelp, bricks of mud and straw.", "Swamp mud is sticky. What if you mix it with wheat?"))
    k("copper_craft", S, ["copper_block", "cut_copper", "cut_copper_stairs", "cut_copper_slab", "chiseled_copper",
                          "copper_door", "copper_trapdoor", "copper_grate", "lightning_rod"], BLOCK,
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
    k("leather_armor", S, ["leather_helmet", "leather_chestplate", "leather_leggings", "leather_boots"], CRAFT,
      ("Кожаная броня", "Немного защищает и красится в любой цвет.", "Кожа защищала корову. Защитит и тебя?"),
      ("Leather Armor", "It protects a little and can be dyed any color.", "Leather protected the cow. Will it protect you?"))
    k("archery", S, ["bow", "arrow"], CRAFT,
      ("Лук и стрелы", "Нить, палки, кремень и перо: бить издалека, пока враг не подошёл.",
       "Зачем подпускать врага, если можно ударить издалека?"),
      ("Bow and Arrows", "String, sticks, flint and a feather: strike from afar before the enemy comes close.",
       "Why let the enemy close in if you can strike from afar?"))
    k("fishing", S, ["fishing_rod"], CRAFT,
      ("Удочка", "Палки и нить: рыба, а иногда и что-то со дна.", "В воде плещется еда. Чем её достать?"),
      ("Fishing Rod", "Sticks and string: fish, and sometimes something from the bottom.", "There is food splashing in the water. How do you reach it?"))
    k("writing", S, ["paper", "book", "writable_book"], CRAFT,
      ("Письмо", "Бумага из тростника, книга в кожаном переплёте, перо и чернила — память, которая не забывает.",
       "Тростник у воды тонкий и ровный. Что из него можно разгладить?"),
      ("Writing", "Paper from sugar cane, a book bound in leather, a quill and ink — a memory that does not forget.",
       "The cane by the water is thin and even. What could you flatten from it?"))
    k("lead", S, ["lead"], ANY,
      ("Поводок", "Нить и слизь: зверь пойдёт за тобой куда угодно.", "Как привести овцу домой, если она не хочет идти?"),
      ("Lead", "String and slime: an animal will follow you anywhere.", "How do you bring a sheep home if it does not want to come?"))
    k("village_crafts", S, ["loom", "fletching_table", "cartography_table"], BLOCK,
      ("Ремёсла деревни", "Ткацкий станок, стол лучника и стол картографа: так работают жители.",
       "В деревнях у каждого своё дело. Чем они работают?"),
      ("Village Crafts", "The loom, fletching table and cartography table: this is how villagers work.",
       "In villages everyone has a trade. What do they work with?"))
    # --- еда ---
    k("bread", S, ["bread", "cookie", "pumpkin_pie"], ANY,
      ("Выпечка", "Хлеб, печенье и тыквенный пирог: зерно и сахар кормят лучше сырых колосьев.", "Пшеницу можно есть не только коровам."),
      ("Baking", "Bread, cookies and pumpkin pie: grain and sugar feed you better than raw ears.", "Wheat is not just for cows."))
    k("stews", S, ["bowl", "mushroom_stew", "rabbit_stew", "beetroot_soup", "suspicious_stew"], CRAFT,
      ("Похлёбки", "Миска горячего: грибы, свёкла или кролик — сытно и согревает.",
       "Грибы и коренья по отдельности — так себе. А в одной миске?"),
      ("Stews", "A hot bowl: mushrooms, beetroot or rabbit — filling and warming.",
       "Mushrooms and roots alone are not much. What about in one bowl?"))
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
      ("Крипер", "Тихо подходит и взрывается. Из него — порох.", "Шипение за спиной. Беги."),
      ("Creeper", "It sneaks up and explodes. Gunpowder comes from it.", "A hiss behind you. Run."), entities=["creeper"])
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
      ("Отсек", "Обломки корабля, в котором ты очнулся. На панелях — знак ОРИОНа. Капсула держала тебя во сне, пока корабль падал.",
       "Ты очнулся среди обломков. Осмотрись внимательнее."),
      ("The Compartment", "The wreck of the ship you woke up in. ORION's sign is on every panel. The capsule kept you asleep while the ship fell.",
       "You woke up among the wreckage. Look around more carefully."))
