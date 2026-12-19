# Стадия 2 «Первые шаги»: ванильный Minecraft целиком (железо, алмазы, Незер) и простые моды еды, стройки,
# уюта и хранения (решение 15.12: ~8 часов, испытание «Приятный дом»). Строки модов — itemStages (pervye_shagi).
import sys

g = sys.modules["__main__"]
CRAFT, BLOCK, FIND, ANY, MOB = g.CRAFT, g.BLOCK, g.FIND, g.ANY, g.MOB
LOOK = [{"type": "look"}]


def build(b, S):
    k = b.k
    # ===== металл =====
    k("iron_tools", S, ["iron_pickaxe", "iron_axe", "iron_shovel", "iron_hoe", "iron_sword"], CRAFT,
      ("Железные инструменты", "Железо режет и копает почти всё, что есть под землёй: золото, красный камень, алмазы.",
       "Слиток и пара палок. Что, если сделать как из камня?"),
      ("Iron Tools", "Iron cuts and digs almost everything under the ground: gold, redstone, diamonds.",
       "An ingot and a couple of sticks. What if you shape it like stone?"))
    k("iron_armor", S, ["iron_helmet", "iron_chestplate", "iron_leggings", "iron_boots"], CRAFT,
      ("Железная броня", "Тяжело носить, зато стрела уже не страшна.", "Железо можно носить на себе."),
      ("Iron Armor", "Heavy to wear, but an arrow is no longer scary.", "Iron can be worn."))
    k("shield", S, ["shield"], CRAFT,
      ("Щит", "Доски и железо: держит удар и стрелу, если успел поднять.", "Одной брони мало, нужно чем-то закрыться."),
      ("Shield", "Planks and iron: it stops a blow or an arrow if you raise it in time.", "Armor alone is not enough, you need cover."))
    k("bucket", S, ["bucket", "water_bucket", "lava_bucket", "milk_bucket", "powder_snow_bucket", "cod_bucket", "salmon_bucket",
                    "pufferfish_bucket", "tropical_fish_bucket", "axolotl_bucket", "tadpole_bucket"], CRAFT,
      ("Ведро", "Три слитка — и вода, лава или молоко едут с тобой.", "Как унести воду, если в ладонях она утекает?"),
      ("Bucket", "Three ingots, and water, lava or milk travel with you.", "How do you carry water if it runs through your fingers?"))
    k("shears", S, ["shears"], CRAFT,
      ("Ножницы", "Шерсть без вреда овце, листва и паутина — одним движением.", "Как взять шерсть, не обидев овцу?"),
      ("Shears", "Wool without harming the sheep, leaves and cobwebs in a single snip.", "How do you take wool without hurting the sheep?"))
    k("flint_and_steel", S, ["flint_and_steel"], CRAFT,
      ("Огниво", "Железо и кремень высекают искру. Обращаться осторожно.", "Кремень и железо. Что будет, если ударить одним о другое?"),
      ("Flint and Steel", "Iron and flint strike a spark. Handle with care.", "Flint and iron. What happens if you strike one against the other?"))
    k("iron_building", S, ["iron_bars", "iron_door", "iron_trapdoor", "chain", "lantern", "heavy_weighted_pressure_plate",
                           "~minecraft:hanging_signs", "supplementaries:iron_gate", "suppsquared:metal_*", "suppsquared:iron_plaque"], CRAFT,
      ("Железо в стройке", "Решётки, цепи, фонари, железные двери: прочно и не горит.", "Деревянная дверь горит и ломается. Чем её заменить?"),
      ("Iron in Building", "Bars, chains, lanterns, iron doors: sturdy and fireproof.", "A wooden door burns and breaks. What can replace it?"))
    k("golden_gear", S, ["golden_pickaxe", "golden_axe", "golden_shovel", "golden_hoe", "golden_sword", "golden_helmet",
                         "golden_chestplate", "golden_leggings", "golden_boots", "light_weighted_pressure_plate", "clock"], CRAFT,
      ("Золото", "Мягкий металл: быстро копает, красиво блестит и показывает время, но недолговечен.", "Золото блестит. Годится ли оно в дело?"),
      ("Gold", "A soft metal: it digs fast, shines and tells the time, but does not last.", "Gold shines. Is it good for work?"))
    k("golden_food", S, ["golden_apple", "golden_carrot", "glistering_melon_slice"], CRAFT,
      ("Золотая еда", "Золото в еде: лечит, насыщает и нужно для зелий.", "Золото не съешь. Или всё-таки можно?"),
      ("Golden Food", "Gold in food: it heals, fills you up and is needed for potions.", "You cannot eat gold. Or can you?"))
    k("diamond_tools", S, ["diamond_pickaxe", "diamond_axe", "diamond_shovel", "diamond_hoe", "diamond_sword"], CRAFT,
      ("Алмазные инструменты", "Самая твёрдая кромка на Земле. Только она берёт обсидиан.", "Прозрачный камень из глубины твёрже железа."),
      ("Diamond Tools", "The hardest edge on Earth. Only it can take obsidian.", "The clear stone from the depths is harder than iron."))
    k("diamond_armor", S, ["diamond_helmet", "diamond_chestplate", "diamond_leggings", "diamond_boots"], CRAFT,
      ("Алмазная броня", "Лучшая защита, какую даёт Земля.", "Если алмаз не берёт кирка, возьмёт ли его меч?"),
      ("Diamond Armor", "The best protection the Earth can give.", "If a pickaxe cannot break a diamond, can a sword?"))
    k("anvil", S, ["anvil", "chipped_anvil", "damaged_anvil", "smithing_table", "grindstone"], BLOCK,
      ("Наковальня и кузница", "Чинить, точить, переименовывать, соединять чары и улучшать снаряжение.", "Инструмент сломался. Неужели выбрасывать?"),
      ("Anvil and Smithing", "Repair, grind, rename, combine enchantments and upgrade your gear.", "Your tool is broken. Must you throw it away?"))
    k("stonecutter", S, ["stonecutter"], BLOCK,
      ("Камнерез", "Железное лезвие режет камень на ступени и плиты без потерь.", "Камня много, а ровных плит мало."),
      ("Stonecutter", "An iron blade cuts stone into stairs and slabs without waste.", "Plenty of stone, few even slabs."))
    k("blast_furnace", S, ["blast_furnace"], BLOCK,
      ("Плавильная печь", "Гладкий камень и железо: руда плавится вдвое быстрее.", "Руды много, а печь медленная."),
      ("Blast Furnace", "Smooth stone and iron: ore smelts twice as fast.", "Lots of ore, and the furnace is slow."))
    k("crossbow", S, ["crossbow"], CRAFT,
      ("Арбалет", "Бьёт дальше и сильнее лука, а заряжается заранее.", "Лук хорош, но натягивать его в бою некогда."),
      ("Crossbow", "It hits farther and harder than a bow and is loaded in advance.", "A bow is good, but there is no time to draw it in a fight."))
    k("paxels", S, ["simplest_paxels:*_paxel"], CRAFT,
      ("Паксель", "Кирка, топор и лопата на одной рукояти: меньше возни в шахте.", "Три инструмента в руках — неудобно. А если соединить?"),
      ("Paxel", "A pickaxe, an axe and a shovel on one handle: less fuss in the mine.", "Three tools at once is awkward. What if you join them?"),
      exclude=("simplest_paxels:netherite_paxel",))
    # ===== красный камень и механизмы =====
    k("redstone_basics", S, ["redstone_torch", "repeater", "comparator", "redstone_lamp", "note_block", "daylight_detector",
                             "target", "lever", "redstone_block", "copper_bulb", "exposed_copper_bulb", "weathered_copper_bulb",
                             "oxidized_copper_bulb", "waxed_*copper_bulb"], CRAFT,
      ("Красный камень", "Пыль, которая несёт сигнал: факелы, повторители, лампы, датчики.", "Красная пыль из глубины слегка светится. Что она передаёт?"),
      ("Redstone", "A dust that carries a signal: torches, repeaters, lamps, sensors.", "The red dust from the depths glows faintly. What does it carry?"))
    k("mechanisms", S, ["piston", "sticky_piston", "observer", "dispenser", "dropper", "hopper", "tripwire_hook", "trapped_chest", "crafter"], CRAFT,
      ("Механизмы", "Поршни, раздатчики, воронки и наблюдатели: дом работает сам.", "Сигнал есть. Что он может толкнуть?"),
      ("Mechanisms", "Pistons, dispensers, hoppers and observers: the house works by itself.", "You have a signal. What could it push?"))
    k("rails", S, ["minecart", "rail", "powered_rail", "detector_rail", "activator_rail", "chest_minecart", "hopper_minecart",
                   "furnace_minecart", "supplementaries:dispenser_minecart"], CRAFT,
      ("Рельсы и вагонетки", "Железная дорога: люди и грузы едут сами.", "Шахта длинная, а руда тяжёлая. Как её возить?"),
      ("Rails and Minecarts", "An iron road: people and cargo ride on their own.", "The mine is long and ore is heavy. How do you haul it?"))
    k("explosives", S, ["tnt", "tnt_minecart"], CRAFT,
      ("Взрывчатка", "Порох и песок: камень и всё рядом разлетается в стороны.", "Порох шипит в огне. А если его много?"),
      ("Explosives", "Gunpowder and sand: stone and everything near it flies apart.", "Gunpowder hisses in fire. What if there is a lot of it?"))
    k("tiny_redstone", S, ["tinyredstone:*"], CRAFT,
      ("Малый красный камень", "Целая схема на одной панели: крошечные повторители, поршни и лампы.",
       "Схема заняла полкомнаты. Нельзя ли её сжать?"),
      ("Tiny Redstone", "A whole circuit on one panel: tiny repeaters, pistons and lamps.", "The circuit takes half a room. Can it be made smaller?"))
    # ===== путь и знание мира =====
    k("navigation", S, ["compass", "map", "filled_map"], CRAFT,
      ("Компас и карта", "Стрелка всегда помнит, где ты впервые встал на ноги. Карта рисует, что ты видел.",
       "Как найти дорогу назад, если солнце скрылось?"),
      ("Compass and Map", "The needle always remembers where you first stood up. The map draws what you have seen.",
       "How do you find your way back if the sun is hidden?"))
    k("explorer_compasses", S, ["explorerscompass:explorerscompass", "naturescompass:naturescompass"], CRAFT,
      ("Компасы искателя", "Один показывает на постройки, другой — на нужный край мира.", "Обычный компас знает только дом. А если научить его искать?"),
      ("Seeker's Compasses", "One points to structures, the other to the land you want.", "A plain compass knows only home. What if it could search?"))
    k("sup_navigation", S, ["supplementaries:altimeter", "supplementaries:globe", "supplementaries:globe_sepia",
                            "supplementaries:slice_map", "supplementaries:way_sign_*"], CRAFT,
      ("Указатели и глобус", "Дорожные указатели, высотомер, глобус и срез карты: ни шагу вслепую.", "Дорога разветвилась. Куда идти?"),
      ("Signposts and Globe", "Signposts, an altimeter, a globe and a map slice: not a step blind.", "The road forks. Which way?"))
    k("fireworks", S, ["firework_rocket", "firework_star"], CRAFT,
      ("Фейерверк", "Порох и бумага в небо. На празднике — огни, в полёте — толчок.", "Порох в бумажной трубке. Куда он полетит?"),
      ("Fireworks", "Gunpowder and paper into the sky. Lights at a party, a push in flight.", "Gunpowder in a paper tube. Where will it go?"))
    k("horses", S, ["leather_horse_armor", "iron_horse_armor", "golden_horse_armor", "diamond_horse_armor", "saddle"], ANY,
      ("Лошади", "Лошадь быстрее ног, осёл несёт сундук. Седло и попона — из сундуков старых построек.",
       "Табун на равнине. Можно ли на них ездить?"),
      ("Horses", "A horse is faster than legs, a donkey carries a chest. Saddles and barding come from old chests.",
       "A herd on the plain. Can you ride them?"), entities=["horse", "donkey", "mule", "camel", "llama"])
    k("music", S, ["jukebox", "music_disc_*", "disc_fragment_5"], ANY,
      ("Музыка", "Пластинки из старых сундуков и проигрыватель: дом звучит.", "Круглая пластинка в сундуке. Как её услышать?"),
      ("Music", "Records from old chests and a jukebox: the house plays music.", "A round disc in a chest. How do you hear it?"))
    # ===== чары и зелья =====
    k("enchanting", S, ["enchanting_table"], BLOCK,
      ("Чары", "Алмазы, обсидиан и книга: слова, вложенные в вещь, делают её сильнее. Полки вокруг стола дают силы больше.",
       "В книгах сила. А если вложить её в меч?"),
      ("Enchanting", "Diamonds, obsidian and a book: words put into a thing make it stronger. Shelves around the table give more.",
       "There is power in books. What if you put it into a sword?"))
    k("brewing", S, ["brewing_stand", "cauldron"], BLOCK,
      ("Зельеварение", "Котёл и стойка: огненный порошок, адская бородавка и вода становятся зельями.", "Колбы и огонь. Что сварится, если смешать странное?"),
      ("Brewing", "A cauldron and a stand: blaze powder, nether wart and water become potions.", "Bottles and fire. What brews when you mix strange things?"))
    # ===== дом и хозяйство =====
    k("cake", S, ["cake", "farmersdelight:cake_slice"], CRAFT,
      ("Торт", "Молоко, сахар, яйцо и пшеница: праздник на всех.", "Сахар, молоко и яйца. Для кого-то сегодня праздник?"),
      ("Cake", "Milk, sugar, an egg and wheat: a party for everyone.", "Sugar, milk and eggs. Is it someone's party today?"))
    k("beekeeping", S, ["beehive", "honey_bottle", "honeycomb", "honey_block", "honeycomb_block", "candle", "*_candle"], ANY,
      ("Пчеловодство", "Улей рядом с цветами: мёд лечит, соты дают воск для свечей.", "Пчёлы гудят над цветами. Можно ли взять их мёд и не пострадать?"),
      ("Beekeeping", "A hive near flowers: honey heals, combs give wax for candles.", "Bees buzz over the flowers. Can you take their honey unharmed?"),
      entities=["bee"])
    # Torchmaster убран из сборки (Батыр 15.12: мегафакел глушит спавн, «у нас война»)
    k("simply_light", S, ["simplylight:*"], BLOCK,
      ("Ровный свет", "Лампы-полосы и световые блоки: светло без огня.", "Факел коптит. Нет ли света чище?"),
      ("Clean Light", "Strip lamps and light blocks: bright without fire.", "A torch smokes. Is there a cleaner light?"))
    k("connected_glass", S, ["connectedglass:*"], BLOCK,
      ("Цельное стекло", "Стекло без рам: большие окна как одно целое.", "Окно из многих стёкол — в клетку. Можно ли без швов?"),
      ("Seamless Glass", "Glass without frames: large windows as one piece.", "A window of many panes is a grid. Can it be seamless?"))
    k("chipped_workbenches", S, ["chipped:alchemy_bench", "chipped:botanist_workbench", "chipped:carpenters_table",
                                 "chipped:glassblower", "chipped:loom_table", "chipped:mason_table", "chipped:tinkering_table"], BLOCK,
      ("Мастерские", "Столы мастеров: из обычного блока — десятки узоров камня, дерева, стекла и ткани.",
       "Камень всюду одинаковый. Как его украсить?"),
      ("Workshops", "Master benches: dozens of patterns of stone, wood, glass and cloth from a plain block.", "All the stone looks the same. How do you decorate it?"))
    k("immersive_paintings", S, ["immersive_paintings:*"], CRAFT,
      ("Свои картины", "Холст, на котором можно нарисовать что угодно, и граффити на стене.", "Картины только чужие. А если нарисовать свою?"),
      ("Your Own Paintings", "A canvas you can paint anything on, and graffiti on the wall.", "The paintings are all someone else's. What if you paint your own?"))
    k("target_dummy", S, ["dummmmmmy:target_dummy"], CRAFT,
      ("Манекен", "Соломенное чучело показывает, сколько урона ты нанёс.", "Как узнать, насколько силён удар, никого не раня?"),
      ("Target Dummy", "A straw dummy shows how much damage you dealt.", "How do you know how hard you hit without hurting anyone?"))
    k("builder_tools", S, ["constructionwand:stone_wand", "constructionwand:iron_wand", "constructionwand:diamond_wand",
                           "constructionwand:core_angel", "constructionwand:core_destruction", "simple_trowel:trowel",
                           "measurements:tape_measure"], CRAFT,
      ("Инструменты строителя", "Палочка ставит ряд блоков разом, мастерок кладёт случайный блок из пояса, рулетка меряет.",
       "Ставить блоки по одному долго. Можно ли сразу ряд?"),
      ("Builder's Tools", "A wand places a row of blocks at once, a trowel lays a random block from your hotbar, a tape measures.",
       "Placing blocks one at a time is slow. Can you place a whole row?"))
    k("trash_cans", S, ["trashcans:item_trash_can", "trashcans:liquid_trash_can"], BLOCK,
      ("Урна", "Лишнее исчезает навсегда. Осторожно, вернуть нельзя.", "Сундуки забиты ненужным булыжником. Куда его деть?"),
      ("Trash Can", "What you do not need disappears forever. Careful: it cannot be returned.", "Chests are full of useless cobblestone. Where can it go?"))
    # ===== удобный ночлег =====
    k("sleeping_bags", S, ["comforts:sleeping_bag_*"], CRAFT,
      ("Спальный мешок", "Переночевать в походе, не сдвигая точку возрождения.", "До дома далеко, а ночь близко."),
      ("Sleeping Bag", "Spend the night on the road without moving your respawn point.", "Home is far and night is near."))
    k("hammocks", S, ["comforts:hammock_*", "comforts:rope_and_nail"], CRAFT,
      ("Гамак", "Отдохнуть днём и проспать до ночи.", "Ночью не спится, а днём глаза слипаются."),
      ("Hammock", "Rest in the daytime and sleep until night.", "You cannot sleep at night, and in the day your eyes close."))
    # ===== рюкзаки и хранилища =====
    k("backpack", S, ["sophisticatedbackpacks:backpack"], CRAFT,
      ("Рюкзак", "Кожа и сундук за спиной: вещи всегда с тобой.", "Сундук не унесёшь. А если пришить к нему лямки?"),
      ("Backpack", "Leather and a chest on your back: your things are always with you.", "You cannot carry a chest. What if you sew straps on it?"))
    k("backpack_tiers", S, ["sophisticatedbackpacks:copper_backpack", "sophisticatedbackpacks:iron_backpack",
                            "sophisticatedbackpacks:gold_backpack", "sophisticatedbackpacks:diamond_backpack"], CRAFT,
      ("Большие рюкзаки", "Медь, железо, золото, алмаз: каждый рюкзак вмещает больше и держит больше улучшений.",
       "Рюкзак тесноват. Можно ли его укрепить?"),
      ("Larger Backpacks", "Copper, iron, gold, diamond: each backpack holds more and takes more upgrades.", "The backpack is cramped. Can you reinforce it?"))
    k("backpack_upgrades", S, ["sophisticatedbackpacks:upgrade_base", "sophisticatedbackpacks:pickup_upgrade",
                               "sophisticatedbackpacks:filter_upgrade", "sophisticatedbackpacks:magnet_upgrade",
                               "sophisticatedbackpacks:feeding_upgrade", "sophisticatedbackpacks:compacting_upgrade",
                               "sophisticatedbackpacks:void_upgrade", "sophisticatedbackpacks:restock_upgrade",
                               "sophisticatedbackpacks:deposit_upgrade", "sophisticatedbackpacks:refill_upgrade",
                               "sophisticatedbackpacks:crafting_upgrade", "sophisticatedbackpacks:stonecutter_upgrade",
                               "sophisticatedbackpacks:smelting_upgrade", "sophisticatedbackpacks:smoking_upgrade",
                               "sophisticatedbackpacks:blasting_upgrade", "sophisticatedbackpacks:jukebox_upgrade",
                               "sophisticatedbackpacks:tool_swapper_upgrade", "sophisticatedbackpacks:tank_upgrade",
                               "sophisticatedbackpacks:alchemy_upgrade", "sophisticatedbackpacks:anvil_upgrade",
                               "sophisticatedbackpacks:smithing_upgrade", "sophisticatedbackpacks:stack_upgrade_starter_tier",
                               "sophisticatedbackpacks:stack_upgrade_tier_1", "sophisticatedbackpacks:stack_downgrade_tier_*"], CRAFT,
      ("Улучшения рюкзака", "Рюкзак сам подбирает, сортирует, кормит хозяина и даже плавит руду.",
       "Рюкзак просто носит. А мог бы помогать?"),
      ("Backpack Upgrades", "The backpack picks up, sorts, feeds its owner and even smelts ore.", "The backpack just carries. Could it help?"))
    k("backpack_upgrades_advanced", S, ["sophisticatedbackpacks:advanced_*", "sophisticatedbackpacks:auto_*",
                                        "sophisticatedbackpacks:stack_upgrade_tier_2", "sophisticatedbackpacks:pump_upgrade",
                                        "sophisticatedbackpacks:battery_upgrade",
                                        "sophisticatedbackpacks:mob_catcher_upgrade", "sophisticatedbackpacks:stack_upgrade_*_conversion"], CRAFT,
      ("Сложные улучшения", "Улучшения с настройками: что брать, что выбрасывать, что плавить на ходу.",
       "Улучшение работает, но слишком просто. Нельзя ли его настроить?"),
      ("Advanced Upgrades", "Upgrades with settings: what to take, what to discard, what to smelt on the go.",
       "The upgrade works, but too simply. Can it be tuned?"),
      exclude=("sophisticatedbackpacks:stack_upgrade_tier_3*", "sophisticatedbackpacks:stack_upgrade_tier_4*",
               "sophisticatedbackpacks:stack_upgrade_*_to_tier_3_conversion", "sophisticatedbackpacks:stack_upgrade_*_to_tier_4_conversion",
               "sophisticatedbackpacks:advanced_mob_catcher_upgrade"))
    k("storage_basic", S, ["sophisticatedstorage:chest", "sophisticatedstorage:barrel", "sophisticatedstorage:limited_barrel_*",
                           "sophisticatedstorage:copper_*", "sophisticatedstorage:iron_*", "sophisticatedstorage:gold_*",
                           "sophisticatedstorage:diamond_*", "sophisticatedstorage:limited_*", "sophisticatedstorage:packing_tape",
                           "sophisticatedstorage:paintbrush", "sophisticatedstorage:storage_tool", "sophisticatedstorage:decoration_table"], BLOCK,
      ("Умные хранилища", "Сундуки и бочки, которые можно укреплять, красить и переносить с вещами внутри.",
       "Сундуков много, и всё равно тесно. Нельзя ли их сделать больше?"),
      ("Smart Storage", "Chests and barrels you can reinforce, paint and move with the things inside.",
       "Many chests, and still cramped. Can they be made bigger?"),
      exclude=("sophisticatedstorage:*shulker_box", "sophisticatedstorage:*_to_netherite_tier_upgrade", "sophisticatedstorage:limited_netherite_*",
               "sophisticatedstorage:*_to_*_tier_upgrade"))
    k("storage_tiers", S, ["sophisticatedstorage:basic_tier_upgrade", "sophisticatedstorage:*_to_*_tier_upgrade"], CRAFT,
      ("Ступени хранилищ", "Улучшение превращает деревянный сундук в медный, железный, золотой или алмазный без перекладки вещей.",
       "Сундук полон. Неужели всё перекладывать?"),
      ("Storage Tiers", "An upgrade turns a wooden chest into copper, iron, gold or diamond without moving the contents.",
       "The chest is full. Must you move everything?"),
      exclude=("sophisticatedstorage:*_to_netherite_tier_upgrade",))
    k("storage_network", S, ["sophisticatedstorage:controller", "sophisticatedstorage:*_storage_connector", "sophisticatedstorage:storage_link",
                             "sophisticatedstorage:storage_input", "sophisticatedstorage:storage_output", "sophisticatedstorage:storage_io"], BLOCK,
      ("Сеть хранилищ", "Контроллер связывает сундуки рядом: всё видно и кладётся в одном месте.", "Двадцать сундуков. В каком лежит нужное?"),
      ("Storage Network", "A controller links nearby chests: everything is seen and put away in one place.", "Twenty chests. Which one has what you need?"))
    k("storage_upgrades", S, ["sophisticatedstorage:*_upgrade"], CRAFT,
      ("Улучшения хранилищ", "Хранилище само сортирует, сжимает, плавит и выкидывает лишнее.", "Сундук только хранит. А мог бы работать?"),
      ("Storage Upgrades", "Storage that sorts, compacts, smelts and throws out what is not needed.", "A chest only stores. Could it work?"),
      exclude=("sophisticatedstorage:*tier_upgrade", "sophisticatedstorage:infinity_upgrade",
               "sophisticatedstorage:stack_upgrade_tier_3*", "sophisticatedstorage:stack_upgrade_tier_4*",
               "sophisticatedstorage:stack_upgrade_tier_5*", "sophisticatedstorage:stack_upgrade_omega_tier"))
    # ===== Farmer's Delight =====
    k("fd_knives", S, ["farmersdelight:flint_knife", "farmersdelight:iron_knife", "farmersdelight:golden_knife", "farmersdelight:diamond_knife"], CRAFT,
      ("Ножи", "Нож режет траву на солому, мясо на кусочки и снимает с соломы верёвку.", "Топор слишком груб для кухни."),
      ("Knives", "A knife cuts grass into straw, meat into pieces, and rope from straw.", "An axe is too crude for the kitchen."))
    k("cutting_board", S, ["farmersdelight:cutting_board"], BLOCK,
      ("Разделочная доска", "Положи продукт на доску и ударь ножом — получишь больше и аккуратнее.",
       "Резать на весу неудобно. На чём бы?"),
      ("Cutting Board", "Put food on the board and strike it with a knife — you get more and neater pieces.",
       "Cutting in mid-air is awkward. On what, then?"))
    k("cooking_pot", S, ["farmersdelight:cooking_pot"], BLOCK,
      ("Котелок", "Над огнём варятся супы, рагу и паста — сытнее любой жарки.", "Сварить бы что-то сразу из пяти продуктов."),
      ("Cooking Pot", "Over a fire it makes soups, stews and pasta — more filling than any roast.", "If only you could cook five ingredients at once."))
    k("skillet", S, ["farmersdelight:skillet"], CRAFT,
      ("Сковорода", "Жарит прямо в руке или на огне. И бьёт неплохо.", "Жарить на костре по куску — долго."),
      ("Skillet", "It fries in your hand or over a fire. And it hits quite hard.", "Roasting one piece at a time on a fire takes long."))
    k("stove", S, ["farmersdelight:stove"], BLOCK,
      ("Плита", "Огонь в кирпиче: жарит сверху и греет котелок.", "Котелок на костре коптится. Где огонь почище?"),
      ("Stove", "Fire in brick: it fries on top and heats the pot.", "The pot over a campfire gets sooty. Where is a cleaner fire?"))
    k("fd_crops", S, ["farmersdelight:cabbage", "farmersdelight:cabbage_seeds", "farmersdelight:cabbage_leaf", "farmersdelight:tomato",
                      "farmersdelight:tomato_seeds", "farmersdelight:onion", "farmersdelight:rice", "farmersdelight:rice_panicle",
                      "farmersdelight:wild_*", "farmersdelight:*_colony", "farmersdelight:sandy_shrub"], FIND,
      ("Огород", "Дикая капуста, помидоры, лук и рис растут по миру — их можно посадить у дома.",
       "В траве растёт что-то съедобное, но не пшеница."),
      ("Vegetable Garden", "Wild cabbage, tomatoes, onions and rice grow around the world — you can plant them by your house.",
       "Something edible grows in the grass, and it is not wheat."))
    k("rich_soil", S, ["farmersdelight:organic_compost", "farmersdelight:rich_soil", "farmersdelight:rich_soil_farmland"], BLOCK,
      ("Перегной", "Компост дозревает в богатую землю: на ней всё растёт быстрее, а грибы — колониями.",
       "Земля устала. Чем её накормить?"),
      ("Rich Soil", "Compost matures into rich soil: everything grows faster on it, and mushrooms form colonies.", "The soil is tired. What can feed it?"))
    k("rope_and_canvas", S, ["farmersdelight:straw", "farmersdelight:straw_bale", "farmersdelight:rope", "farmersdelight:canvas",
                             "farmersdelight:canvas_rug", "farmersdelight:safety_net", "farmersdelight:*canvas*sign",
                             "farmersdelight:tatami", "farmersdelight:*tatami_mat"], CRAFT,
      ("Солома, верёвка, холст", "Солома скручивается в верёвку и ткётся в холст: сети, коврики, вывески.",
       "Сухая трава после ножа — неужели только мусор?"),
      ("Straw, Rope, Canvas", "Straw twists into rope and weaves into canvas: nets, rugs, signs.", "Dry grass after the knife — is it only rubbish?"))
    k("fd_storage", S, ["farmersdelight:*_crate", "farmersdelight:rice_bag", "farmersdelight:rice_bale", "farmersdelight:*_cabinet",
                        "farmersdelight:wooden_basket", "farmersdelight:bamboo_basket"], BLOCK,
      ("Кладовая", "Ящики для овощей, мешки, шкафчики и корзины: урожай в порядке.", "Овощи раскатились по всему сундуку."),
      ("Pantry", "Crates for vegetables, sacks, cabinets and baskets: the harvest in order.", "Vegetables rolled all over the chest."))
    k("fd_feasts", S, ["farmersdelight:*_block", "farmersdelight:pie_crust", "farmersdelight:apple_pie", "farmersdelight:chocolate_pie",
                       "farmersdelight:sweet_berry_cheesecake"], CRAFT,
      ("Застолье", "Жареная курица, фаршированная тыква, ветчина в мёде и пироги — на всех за одним столом.",
       "Готовить на одного скучно. Позови соседей."),
      ("Feasts", "Roast chicken, stuffed pumpkin, honey-glazed ham and pies — for everyone at one table.",
       "Cooking for one is dull. Call the neighbours."))
    # ===== Rustic Delight =====
    k("coffee", S, ["rusticdelight:coffee", "rusticdelight:coffee_beans", "rusticdelight:coffee_beans_bag", "rusticdelight:*_coffee",
                    "rusticdelight:golden_coffee_beans"], ANY,
      ("Кофе", "Зёрна с дикого куста, обжаренные и сваренные, гонят сон.", "Красные ягоды на кусте пахнут горько. Что с ними сделать?"),
      ("Coffee", "Beans from a wild bush, roasted and brewed, drive away sleep.", "Red berries on a bush smell bitter. What do you do with them?"))
    k("bell_peppers", S, ["rusticdelight:bell_pepper*", "rusticdelight:*bell_pepper*", "rusticdelight:roasted_bell_pepper*"], ANY,
      ("Перцы", "Сладкий перец всех цветов: в салат, в рулет, на огонь.", "Яркие плоды на кусте — какие на вкус?"),
      ("Bell Peppers", "Sweet peppers of every color: in salads, in rolls, on the fire.", "Bright fruit on a bush — what do they taste like?"))
    k("cotton", S, ["rusticdelight:cotton*"], ANY,
      ("Хлопок", "Белые коробочки растения — нить мягче паутины.", "На кусте белые пушистые комки."),
      ("Cotton", "The plant's white bolls — thread softer than cobweb.", "White fluffy balls on a bush."))
    k("frying", S, ["rusticdelight:cooking_oil", "rusticdelight:batter", "rusticdelight:fried_*", "rusticdelight:calamari*",
                    "rusticdelight:cooked_calamari*", "rusticdelight:potato_slices", "rusticdelight:baked_potato_slices", "rusticdelight:potato_salad"], CRAFT,
      ("Во фритюре", "Масло на сковороде: жареная курица, кальмары, пончики.", "А если не варить, а жарить в масле?"),
      ("Deep Frying", "Oil in a skillet: fried chicken, calamari, doughnuts.", "What if you fry in oil instead of boiling?"))
    k("pancakes", S, ["rusticdelight:*pancake*"], CRAFT,
      ("Блины", "Тесто на сковороде: с мёдом, шоколадом, тыквой — по вкусу.", "Тесто растеклось по сковороде. Так и задумано?"),
      ("Pancakes", "Batter in a skillet: with honey, chocolate, pumpkin — as you like.", "The batter spread across the skillet. Is that how it should be?"))
    # ===== Supplementaries =====
    k("sup_containers", S, ["supplementaries:sack", "supplementaries:safe", "supplementaries:jar", "supplementaries:lunch_basket",
                            "supplementaries:item_shelf", "suppsquared:sack_*"], BLOCK,
      ("Мешки, банки, сейф", "Мешок с мелочью, банка для светлячков и рыбок, сейф с ключом, корзинка с обедом.",
       "Сундук велик для мелочей. А что поменьше?"),
      ("Sacks, Jars, Safe", "A sack for small things, a jar for fireflies and fish, a locked safe, a lunch basket.",
       "A chest is too big for small things. Anything smaller?"))
    k("sup_redstone", S, ["supplementaries:bellows", "supplementaries:pulley_block", "supplementaries:spring_launcher",
                          "supplementaries:crank", "supplementaries:cog_block", "supplementaries:relayer", "supplementaries:turn_table",
                          "supplementaries:faucet", "supplementaries:redstone_illuminator", "supplementaries:speaker_block",
                          "supplementaries:crystal_display", "supplementaries:hourglass", "supplementaries:clock_block",
                          "supplementaries:sconce_lever", "supplementaries:slidy_block",
                          "supplementaries:wind_vane", "supplementaries:dispenser_minecart"], CRAFT,
      ("Домашние машины", "Мехи, ворот, поворотный стол, кран, динамик и часы: дом оживает от сигнала.",
       "Поршень толкает. А что ещё можно двигать сигналом?"),
      ("Household Machines", "Bellows, a crank, a turntable, a faucet, a speaker and a clock: the house comes alive on a signal.",
       "A piston pushes. What else can a signal move?"),
      exclude=("supplementaries:dispenser_minecart",))
    k("sup_cannon", S, ["supplementaries:cannon", "supplementaries:cannonball", "supplementaries:cannon_boat_*",
                        "supplementaries:cannon_raft_bamboo"], CRAFT,
      ("Пушка", "Бронзовый ствол стреляет ядрами, порохом и всем, что влезет. На лодке — тоже.",
       "Порох толкает сильно. А если направить его в трубу?"),
      ("Cannon", "A bronze barrel fires cannonballs, gunpowder and anything that fits. On a boat too.",
       "Gunpowder pushes hard. What if you aim it down a tube?"))
    k("sup_throwables", S, ["supplementaries:slingshot", "supplementaries:bomb", "supplementaries:bomb_blue",
                            "supplementaries:rope_arrow", "supplementaries:confetti_popper", "supplementaries:quiver"], CRAFT,
      ("Рогатка, бомбы, колчан", "Рогатка бросает что угодно, бомба рвётся при ударе, колчан носит много стрел.",
       "Кидать камни рукой — недалеко."),
      ("Slingshot, Bombs, Quiver", "A slingshot throws anything, a bomb bursts on impact, a quiver carries many arrows.",
       "Throwing stones by hand does not go far."))
    k("sup_lights", S, ["supplementaries:sconce*", "supplementaries:candle_holder*",
                        "supplementaries:redstone_lantern", "supplementaries:*_lamp", "suppsquared:*lantern",
                        "suppsquared:gold_candle_holder*"], CRAFT,
      ("Подсвечники и бра", "Свеча на подставке, бра на стене, фонари из меди и камня.", "Факел на стене — грубовато. А покрасивее?"),
      ("Candle Holders and Sconces", "A candle on a stand, a sconce on the wall, lamps of copper and stone.",
       "A torch on the wall is crude. Something prettier?"),
      exclude=("supplementaries:sconce_lever", "suppsquared:brass_lantern", "supplementaries:end_stone_lamp"))
    k("sup_decor", S, ["supplementaries:notice_board", "supplementaries:blackboard", "supplementaries:doormat",
                       "supplementaries:flower_box", "supplementaries:planter",
                       "supplementaries:pedestal", "supplementaries:statue", "supplementaries:hat_stand",
                       "supplementaries:awning*", "supplementaries:bunting_*", "supplementaries:goblet",
                       "suppsquared:copper_plaque", "suppsquared:gold_plaque"], CRAFT,
      ("Мелочи для дома", "Доска объявлений, грифельная доска, коврик, ящик с цветами, навес и флажки.",
       "Дом готов, но пустоват."),
      ("Little Things for the House", "A notice board, a blackboard, a doormat, a flower box, an awning and buntings.",
       "The house is finished, but a bit empty."))
    k("timber_frames", S, ["supplementaries:timber_*", "supplementaries:daub*", "suppsquared:daub*"], CRAFT,
      ("Фахверк", "Каркас из брусьев и обмазка из глины: дом как в старом городе.", "Стены из досок и камня. А если сложить каркас?"),
      ("Timber Framing", "A frame of beams filled with clay: a house like in an old town.", "Walls of planks and stone. What if you build a frame?"))
    k("locks", S, ["supplementaries:key", "supplementaries:lock_block"], CRAFT,
      ("Ключ и замок", "Дверь откроет только тот, у кого ключ с тем же именем.", "Сундук открыт каждому. Как запереть?"),
      ("Key and Lock", "Only someone holding a key with the same name opens the door.", "Anyone can open the chest. How do you lock it?"))
    k("gold_building", S, ["supplementaries:gold_door", "supplementaries:gold_trapdoor", "supplementaries:gold_bars", "supplementaries:gold_gate"], CRAFT,
      ("Золото в стройке", "Золотые двери и решётки открываются только сигналом.", "Железная дверь тяжёлая. Есть ли легче и богаче?"),
      ("Gold in Building", "Golden doors and bars open only on a signal.", "An iron door is heavy. Is there a lighter, richer one?"))
    k("soap", S, ["supplementaries:soap", "supplementaries:soap_block", "supplementaries:bubble_blower", "supplementaries:bubble_block"], CRAFT,
      ("Мыло", "Смывает краску, чары с книжек и грязь. А из пузырей можно строить.", "Всё в краске. Чем отмыть?"),
      ("Soap", "It washes off dye, enchantments from books and dirt. And you can build from bubbles.", "Everything is covered in dye. How do you wash it off?"))
    k("flax", S, ["supplementaries:flax", "supplementaries:flax_seeds", "supplementaries:flax_block", "supplementaries:rope"], ANY,
      ("Лён", "Дикий лён даёт волокно для верёвки: по ней можно спуститься и на ней поднять.",
       "Высокая трава с голубыми цветами. Стебли крепкие."),
      ("Flax", "Wild flax gives fibre for rope: you can climb down it and haul things up.",
       "Tall grass with blue flowers. The stems are strong."))
    k("cage", S, ["supplementaries:cage"], CRAFT,
      ("Клетка", "В клетке можно унести небольшого зверя.", "Как унести домой маленького зверя?"),
      ("Cage", "A cage carries a small animal.", "How do you take a small animal home?"))
    k("spikes", S, ["supplementaries:bamboo_spikes", "supplementaries:bamboo_spikes_tipped"], CRAFT,
      ("Колья", "Заточенный бамбук ранит тех, кто на него наступит. Отравленный — ещё и травит.",
       "Как не пустить чудовищ к стене?"),
      ("Spikes", "Sharpened bamboo hurts whoever steps on it. Poisoned spikes poison too.", "How do you keep monsters away from the wall?"))
    # ===== Handcrafted =====
    k("hc_seating", S, ["handcrafted:*_chair", "handcrafted:*_bench", "handcrafted:*_couch", "handcrafted:*_cushion", "handcrafted:hammer"], CRAFT,
      ("Стулья и диваны", "Сесть по-человечески: стулья, скамьи, диваны и подушки. Молоток меняет их вид.",
       "Сидеть на ступеньке неудобно."),
      ("Chairs and Couches", "Sit like a person: chairs, benches, couches and cushions. A hammer changes their look.",
       "Sitting on a stair is uncomfortable."))
    k("hc_tables", S, ["handcrafted:*_table", "handcrafted:*_desk", "handcrafted:*_nightstand"], CRAFT,
      ("Столы", "Обеденный, письменный, прикроватный: всё на своём месте.", "Еду ставить некуда."),
      ("Tables", "For dinner, for writing, by the bed: everything in its place.", "There is nowhere to put the food."))
    k("hc_storage", S, ["handcrafted:*_cupboard", "handcrafted:*_drawer", "handcrafted:*_shelf"], CRAFT,
      ("Шкафы и полки", "Шкафы, комоды и полки: вещи хранятся и видны.", "Сундуки по всему дому. Есть ли что-то аккуратнее?"),
      ("Cupboards and Shelves", "Cupboards, drawers and shelves: things are stored and on show.", "Chests all over the house. Anything neater?"))
    k("hc_kitchen", S, ["handcrafted:*_counter", "handcrafted:oven", "handcrafted:kitchen_hood*", "handcrafted:*_plate",
                        "handcrafted:*_cup", "handcrafted:*_bowl", "handcrafted:berry_jam_jar"], CRAFT,
      ("Кухня", "Столешницы, печь, вытяжка, тарелки и чашки.", "Готовить на полу у костра надоело."),
      ("Kitchen", "Counters, an oven, a hood, plates and cups.", "You are tired of cooking on the floor by the fire."))
    k("hc_bedroom", S, ["handcrafted:*_fancy_bed", "handcrafted:*_sheet", "handcrafted:fancy_painting", "handcrafted:stackable_book"], CRAFT,
      ("Спальня", "Резная кровать с бельём, картины и стопки книг.", "Кровать есть, а спальни нет."),
      ("Bedroom", "A carved bed with sheets, paintings and stacks of books.", "You have a bed, but not a bedroom."))
    k("hc_pottery", S, ["handcrafted:*_pot", "handcrafted:*_trim"], CRAFT,
      ("Вазы и отделка", "Большие вазы и каменная отделка углов и колонн.", "Углы дома голые."),
      ("Vases and Trim", "Large vases and stone trim for corners and pillars.", "The corners of the house are bare."))
    k("trophies", S, ["handcrafted:*_trophy"], CRAFT,
      ("Трофеи", "Голова побеждённого на стене — память о бое.", "Ты победил. Как это запомнить?"),
      ("Trophies", "The head of a beaten foe on the wall — a memory of the fight.", "You won. How do you remember it?"))
    # ===== звери и находки =====
    k("trident", S, ["trident"], ANY,
      ("Трезубец", "Оружие утопленников: бьёт и летит, а с чарами возвращается в руку.", "У утопленника в руке блеснуло что-то острое."),
      ("Trident", "The drowned's weapon: it strikes and flies, and with enchantments returns to your hand.",
       "Something sharp glinted in a drowned's hand."))
    k("turtle", S, ["turtle_scute", "turtle_helmet", "turtle_egg"], MOB,
      ("Черепаха", "Черепахи возвращаются на свой пляж. Их щитки — шлем для долгого дыхания.", "На пляже кто-то медленно ползёт к воде."),
      ("Turtle", "Turtles return to their beach. Their scutes make a helmet for long breaths.", "Something crawls slowly to the water on the beach."),
      entities=["turtle"])
    k("armadillo", S, ["armadillo_scute", "wolf_armor"], MOB,
      ("Броненосец", "Сворачивается в шар от страха. Его щитки — броня для собаки.", "В саванне кто-то в панцире."),
      ("Armadillo", "It rolls into a ball when scared. Its scutes make armor for your dog.", "Someone in a shell in the savanna."),
      entities=["armadillo"])
    k("sniffer", S, ["sniffer_egg", "torchflower_seeds", "torchflower", "pitcher_pod", "pitcher_plant"], ANY,
      ("Нюхач", "Древний зверь из яйца с морского дна: выкапывает семена исчезнувших цветов.", "Странное яйцо в руинах под водой."),
      ("Sniffer", "An ancient beast from an egg on the seabed: it digs up seeds of vanished flowers.", "A strange egg in ruins under the water."),
      entities=["sniffer"])
    k("enderman_kin", S, ["endermanoverhaul:*_pearl", "endermanoverhaul:*_hood", "endermanoverhaul:enderman_tooth",
                          "endermanoverhaul:corrupted_blade", "endermanoverhaul:corrupted_shield", "endermanoverhaul:tiny_skull"], ANY,
      ("Родня эндерменов", "В каждом краю свой эндермен, и жемчуг у них разный: ледяной, пузырчатый, адский.",
       "Этот эндермен не похож на прочих."),
      ("Enderman Kin", "Every land has its own enderman, and their pearls differ: icy, bubbly, hellish.", "This enderman is unlike the others."))
    # ===== глубины и испытания =====
    k("deep_dark", S, ["sculk_sensor", "calibrated_sculk_sensor", "sculk_catalyst", "sculk_shrieker", "echo_shard", "recovery_compass"], ANY,
      ("Глубокая тьма", "Скалк слышит шаги и зовёт Хранителя. Осколок эха ведёт туда, где ты умер.",
       "Внизу всё синее и тихое. Почему так страшно шуметь?"),
      ("The Deep Dark", "Sculk hears steps and calls the Warden. An echo shard leads to where you died.",
       "Down below everything is blue and quiet. Why is it so frightening to make a noise?"),
      entities=["warden"])
    k("trials", S, ["trial_key", "ominous_trial_key", "breeze_rod", "wind_charge", "heavy_core", "mace", "ominous_bottle"], ANY,
      ("Испытания", "Медные залы под землёй: вихри, ключи, сокровищницы. Из тяжёлого ядра — булава.",
       "Под землёй медные коридоры и чей-то свист."),
      ("Trials", "Copper halls underground: breezes, keys, vaults. A heavy core makes a mace.",
       "Copper corridors underground and someone whistling."),
      entities=["breeze"])
    # ===== Незер =====
    k("nether_portal", S, [], LOOK,
      ("Портал в Незер", "Рамка из обсидиана и искра: проход в мир огня. Восемь шагов там — один шаг здесь.",
       "Чёрный камень из воды и лавы. А если сложить из него рамку?"),
      ("Nether Portal", "An obsidian frame and a spark: a passage to the world of fire. Eight steps there are one step here.",
       "Black stone from water and lava. What if you build a frame of it?"),
      blocks=["nether_portal"])
    k("blaze", S, ["blaze_rod", "blaze_powder", "fire_charge"], MOB,
      ("Ифрит", "Живой огонь в крепостях Незера. Его стержень горит вечно — для зелий и не только.",
       "В адской крепости кружит что-то огненное."),
      ("Blaze", "Living fire in Nether fortresses. Its rod burns forever — for potions and more.", "Something fiery circles in a Nether fortress."),
      entities=["blaze"])
    k("ghast", S, ["ghast_tear"], MOB,
      ("Гаст", "Огромная плачущая медуза плюётся огнём. Её слеза лечит.", "Кто-то плачет высоко над лавой."),
      ("Ghast", "A huge weeping jellyfish that spits fire. Its tear heals.", "Someone is crying high above the lava."), entities=["ghast"])
    k("magma_cube", S, ["magma_cream", "magma_block"], MOB,
      ("Магмовый куб", "Слизень из лавы. Его сливки защищают от огня.", "Что-то горячее скачет по камню Незера."),
      ("Magma Cube", "A slime made of lava. Its cream protects from fire.", "Something hot bounces on the Nether stone."), entities=["magma_cube"])
    k("wither_skeleton", S, ["wither_skeleton_skull", "wither_rose"], MOB,
      ("Скелет-иссушитель", "Чёрный скелет крепости. Его удар иссушает. Три черепа — и можно разбудить Иссушителя.",
       "В крепости ходит высокий чёрный скелет с мечом."),
      ("Wither Skeleton", "The fortress's black skeleton. Its blow withers. Three skulls — and the Wither can be woken.",
       "A tall black skeleton with a sword walks the fortress."), entities=["wither_skeleton"])
    k("piglins", S, [], MOB,
      ("Пиглины", "Любят золото и меняют вещи на слитки. Без золотой брони — нападут.", "Кто-то в Незере жадно смотрит на твоё золото."),
      ("Piglins", "They love gold and trade things for ingots. Without golden armor, they attack.", "Someone in the Nether eyes your gold greedily."),
      entities=["piglin", "piglin_brute", "zombified_piglin", "hoglin", "zoglin"])
    k("strider", S, ["warped_fungus_on_a_stick"], MOB,
      ("Лавомерка", "Ходит по лаве. С седлом и удочкой с грибом — везёт тебя через огненное море.",
       "По лаве кто-то шагает, будто по воде."),
      ("Strider", "It walks on lava. With a saddle and a fungus on a stick, it carries you across the sea of fire.",
       "Someone walks on lava as if it were water."), entities=["strider"])
    k("nether_quartz", S, ["quartz", "quartz_block", "quartz_bricks", "quartz_pillar", "quartz_slab", "quartz_stairs",
                           "chiseled_quartz_block", "smooth_quartz", "smooth_quartz_slab", "smooth_quartz_stairs"], ANY,
      ("Кварц", "Белый камень из Незера: для датчиков, компараторов и светлых стен.", "Белые прожилки в красном камне Незера."),
      ("Quartz", "A white stone from the Nether: for sensors, comparators and bright walls.", "White veins in the Nether's red stone."))
    k("glowstone", S, ["glowstone_dust", "glowstone"], ANY,
      ("Светокамень", "Светящиеся гроздья на потолке Незера: свет и усиление зелий.", "На потолке Незера что-то светится."),
      ("Glowstone", "Glowing clusters on the Nether ceiling: light and stronger potions.", "Something glows on the Nether ceiling."))
    k("nether_wart", S, ["nether_wart", "nether_wart_block", "nether_brick", "nether_bricks", "nether_brick_*", "chiseled_nether_bricks",
                         "cracked_nether_bricks", "red_nether_brick*"], ANY,
      ("Адский нарост и кирпич", "Нарост растёт только на песке душ — без него не сварить ни одного зелья. Из адского кирпича строят крепости.",
       "У стен крепости растёт что-то красное."),
      ("Nether Wart and Brick", "Wart grows only on soul sand — no potion without it. Fortresses are built of nether brick.",
       "Something red grows by the fortress walls."))
    k("soul_fire", S, ["soul_torch", "soul_lantern", "soul_campfire", "supplementaries:sconce_soul"], CRAFT,
      ("Огонь душ", "Синее пламя на песке душ: холоднее и пугает пиглинов.", "Огонь на песке душ горит синим. Почему?"),
      ("Soul Fire", "Blue flame on soul sand: cooler, and it scares piglins.", "Fire on soul sand burns blue. Why?"),
      exclude=("supplementaries:sconce_soul",))
    k("respawn_anchor", S, ["respawn_anchor"], BLOCK,
      ("Якорь возрождения", "Вернуться к жизни прямо в Незере, где кровать взрывается.", "В Незере кровать взрывается. Как здесь вернуться к жизни?"),
      ("Respawn Anchor", "Come back to life right in the Nether, where a bed explodes.", "In the Nether a bed explodes. How do you come back to life here?"))

    # ===== задача 19: новые моды стадии 2 =====
    # --- Bosses'Rise: боссы и их свита ---
    BF = "block_factorys_bosses:"
    k("bf_pirates", S, [BF + "pirate_saber", BF + "ship_lantern", BF + "ship_steering_wheel", BF + "rope_roll", BF + "cannonball",
                        BF + "coin_pile", BF + "net"], MOB,
      ("Пираты", "Капитан, арбалетчики и громила — команда разбитого корабля. Саблю капитана стоит забрать.",
       "На берегу кричат и стреляют из арбалетов. Это не разбойники."),
      ("Pirates", "A captain, crossbowmen and a brute — the crew of a wrecked ship. The captain's saber is worth taking.",
       "Someone on the shore shouts and fires crossbows. These are not raiders."),
      entities=[BF + "pirate_captain", BF + "crossbow_pirate", BF + "pirate_rook"])
    k("bf_kraken", S, [BF + "kraken_tooth", BF + "kraken_trident", BF + "undying_tentacle", BF + "kraken_cannon_item"], MOB,
      ("Неракисс, кракен", "Щупальца из глубины топят лодки. Его зуб и трезубец бьют сильнее любой стали.",
       "Вода под лодкой вдруг потемнела."),
      ("Nerakyss, the Kraken", "Tentacles from the deep sink boats. Its tooth and trident hit harder than any steel.",
       "The water under the boat suddenly went dark."),
      entities=[BF + "kraken", BF + "kraken_tentacle", BF + "kraken_cannon"])
    k("bf_sandworm", S, [BF + "sandworm_gauntlet"], MOB,
      ("Сирок, песчаный червь", "Огромный червь под барханами: слушает шаги и выныривает под ногами.",
       "Песок в пустыне дрожит, хотя ветра нет."),
      ("Sirok, the Sandworm", "A huge worm under the dunes: it listens for footsteps and bursts out under your feet.",
       "The desert sand trembles, though there is no wind."),
      entities=[BF + "sandworm", BF + "sand_column"])
    k("bf_yeti", S, [BF + "ice_gauntlet"], MOB,
      ("Скор, йети", "Хозяин ледяных пещер: швыряет глыбы льда, а его кулак замораживает.", "В снегу следы шире человеческих."),
      ("Skor, the Yeti", "The master of the ice caves: it hurls blocks of ice, and its fist freezes.", "Footprints in the snow, wider than a man's."),
      entities=[BF + "yeti", BF + "frozen_skeleton", BF + "ice_spike", BF + "glacial_shove"])
    k("bf_ashlord", S, [BF + "dragon_bone", BF + "dragon_bones_*", BF + "dragon_skull", BF + "dragon_shank", BF + "dragon_guard_shield",
                        BF + "dragon_banner", BF + "enhanced_shield"], MOB,
      ("Эшлорд, адский дракон", "Дракон из пепла и его горящая стража. Из его костей выходит броня, которую не берёт огонь.",
       "Над лавой кружит тень с огненными крыльями."),
      ("Ashlord, the Infernal Dragon", "A dragon of ash and its burning guard. Its bones make armor that fire cannot touch.",
       "A shadow with fiery wings circles over the lava."),
      entities=[BF + "infernal_dragon", BF + "dragon_guard_sword", BF + "flaming_skeleton_guard_sword",
                BF + "flaming_skeleton_guard_fireball"])
    k("bf_helvar", S, [BF + "knight_helmet", BF + "knight_chestplate", BF + "knight_leggings", BF + "knight_boots", BF + "knight_sword",
                       BF + "underworld_arena_key", BF + "warrior_sword", BF + "large_sword"], MOB,
      ("Хельвар, рыцарь подземья", "Рыцарь, открывающий разломы. С ним — иссушенные рыцари и души скелетов.",
       "За ржавой решёткой арены горят синие свечи."),
      ("Helvar, the Underworld Knight", "A knight who opens rifts. With him — wither knights and skeleton souls.",
       "Behind the rusty arena bars, blue candles burn."),
      entities=[BF + "underworld_knight", BF + "soul_knight_wither_skeleton", BF + "soul_skeleton", BF + "ghost_tentacle", BF + "rift"])
    # --- LUMINOUS: NETHER — культисты, палачи, печи, грибы, призраки ---
    LN = "luminous_nether:"
    k("ln_cultists", S, [LN + "gold_cultist_axe", LN + "ritual_table", LN + "ritual_tome", LN + "gilded_bundle", LN + "cultist_armor_trim",
                         LN + "gilded_piglin_trophy"], MOB,
      ("Культ пиглинов", "Пиглины в золоте молятся у алтарей и ездят верхом. Их вожак сильнее любого брута.",
       "В Незере пиглины поют у костра. Это не похоже на торговлю."),
      ("Piglin Cult", "Gilded piglins pray at altars and ride mounts. Their leader is stronger than any brute.",
       "In the Nether, piglins chant by a fire. It does not look like trade."),
      entities=[LN + "piglin_cultist", LN + "piglin_cultist_leader", LN + "cultist_rider", LN + "gilded_cultist", LN + "zombie_piglin_cultist",
                LN + "zombie_piglin_cultist_leader", LN + "zombie_cultist_rider"])
    k("ln_executioners", S, [LN + "executioner_hood_helmet", LN + "executioner_trophy", LN + "basalt_exectioner_trophy"], MOB,
      ("Палачи", "Пиглин с топором и базальтовый великан. Бьют редко, но насмерть.", "Где-то в дельтах базальта стучит топор."),
      ("Executioners", "A piglin with an axe and a basalt giant. They hit rarely, but to kill.", "Somewhere in the basalt deltas an axe is knocking."),
      entities=[LN + "piglin_executioner", LN + "basalt_executioner"])
    k("ln_furnace", S, [LN + "furnace_trophy", LN + "soul_furnace_trophy", LN + "molten_coal"], MOB,
      ("Живые печи", "Печь из камня и огня, а за ней — синяя печь душ. Вокруг них пляшут угольки.",
       "В пустоши кто-то раздувает огромный горн."),
      ("Living Furnaces", "A furnace of stone and fire, and after it — a blue soul furnace. Embers dance around them.",
       "In the wastes someone is fanning a huge forge."),
      entities=[LN + "the_furnace", LN + "soul_furnace", LN + "ember", LN + "soul_ember"])
    k("ln_mushlins", S, [LN + "mushlin_king_trophy", LN + "warped_mushlin_king_trophy", LN + "golden_mushroom", LN + "golden_stew",
                         LN + "popshroom", LN + "popshroom_juice", LN + "raw_mushroom_protein", LN + "cooked_mushroom_protein"], MOB,
      ("Грибной народ", "Грибники Незера и их короли — багряный и искажённый. Прыгуны отбрасывают далеко.",
       "Грибы в лесу Незера шевелятся сами."),
      ("Mushlins", "The mushroom folk of the Nether and their kings — crimson and warped. Bumpers throw you far.",
       "The mushrooms in the Nether forest move on their own."),
      entities=[LN + "mushlin_king", LN + "warped_mushlin_king", LN + "mushlin_bumper"])
    k("ln_ghosts", S, [LN + "ectoplasm_ball", LN + "ghostly_essence", LN + "soul_bone", LN + "soul_bone_block", LN + "ghost_lantern",
                       LN + "torn_rag"], MOB,
      ("Призраки Незера", "Духи пиглинов, обжора-призрак, полтергейст в горшках, ходячие багряные туши и мёртвые всадники.",
       "Горшок сам упал с полки. Тут кто-то есть."),
      ("Nether Ghosts", "Piglin spirits, a greedy ghost, a poltergeist in pots, walking crimson carcasses and revenants.",
       "A pot fell off the shelf by itself. Someone is here."),
      entities=[LN + "piglin_ghost", LN + "guzzleghast", LN + "spirit", LN + "pottergeist", LN + "revenant_skeleton", LN + "glider",
                LN + "crimson_walker"])
    # --- Alex's Mobs Continued: звери и хищники ---
    AM = "alexsmobs:"
    k("am_predators", S, [AM + "bear_fur", AM + "bear_dust", AM + "crocodile_scute", AM + "crocodile_chestplate", AM + "rattlesnake_rattle",
                          AM + "komodo_spit", AM + "komodo_spit_bottle", AM + "shed_snake_skin", AM + "dropbear_claw"], MOB,
      ("Хищники дальних земель", "Медведь, тигр, комодский варан, гремучник, анаконда, крокодилы — и сумчатый дьявол.",
       "В высокой траве что-то крупное смотрит на тебя."),
      ("Predators of Far Lands", "Bear, tiger, Komodo dragon, rattlesnake, anaconda, crocodiles — and a Tasmanian devil.",
       "Something big in the tall grass is watching you."),
      entities=[AM + "grizzly_bear", AM + "tiger", AM + "komodo_dragon", AM + "rattlesnake", AM + "anaconda", AM + "crocodile", AM + "caiman",
                AM + "snow_leopard", AM + "gorilla", AM + "rhinoceros", AM + "tasmanian_devil", AM + "dropbear", AM + "froststalker"])
    k("am_sea", S, [AM + "shark_tooth", AM + "serrated_shark_tooth", AM + "shark_tooth_arrow", AM + "ambergris", AM + "cachalot_whale_tooth",
                    AM + "lost_tentacle", AM + "squid_grapple", AM + "skelewag_sword", AM + "echolocator"], MOB,
      ("Хищники моря", "Акулы, косатка, гигантский кальмар, кашалот, рак-богомол — и скелеты-пираты на рыбьих костях.",
       "Над водой мелькнул плавник."),
      ("Sea Hunters", "Sharks, an orca, the giant squid, a sperm whale, a mantis shrimp — and skeletal fish pirates.",
       "A fin flashed above the water."),
      entities=[AM + "hammerhead_shark", AM + "frilled_shark", AM + "orca", AM + "giant_squid", AM + "cachalot_whale", AM + "mantis_shrimp",
                AM + "alligator_snapping_turtle", AM + "skelewag"])
    k("am_caves", S, [AM + "centipede_leg", AM + "centipede_leggings", AM + "cockroach_wing", AM + "cockroach_ootheca", AM + "skreecher_soul",
                      AM + "elastic_tendon", AM + "tendon_whip", AM + "ghostly_pickaxe", AM + "sculk_boomer"], MOB,
      ("Твари подземелий", "Пещерная сороконожка, тараканы, призрак-шахтёр, крикун у скалка и многоглавый Мурмур.",
       "В темноте кто-то ползёт на сотне ног."),
      ("Cave Horrors", "The cave centipede, cockroaches, a ghostly miner, a sculk screecher and the Murmur.",
       "Something crawls in the dark on a hundred legs."),
      entities=[AM + "centipede_head", AM + "cockroach", AM + "underminer", AM + "murmur", AM + "skreecher"])
    k("am_nether", S, [AM + "blood_sac", AM + "mosquito_proboscis", AM + "blood_sprayer", AM + "soul_heart", AM + "straddlite",
                       AM + "straddlite_block", AM + "straddle_helmet", AM + "straddle_saddle", AM + "bone_serpent_tooth",
                       AM + "warped_muscle", AM + "warped_mixture", AM + "hemolymph_sac", AM + "hemolymph_blaster"], MOB,
      ("Звери Незера", "Кровавый комар, гриф душ, лавовый левиафан, костяной змей, ходулочник и тусклин.",
       "Над лавой звенит огромный комар."),
      ("Nether Beasts", "A crimson mosquito, a soul vulture, the laviathan, a bone serpent, the straddler and the tusklin.",
       "A huge mosquito whines above the lava."),
      entities=[AM + "crimson_mosquito", AM + "warped_mosco", AM + "soul_vulture", AM + "straddler", AM + "stradpole", AM + "laviathan",
                AM + "bone_serpent", AM + "warped_toad", AM + "tusklin"])
    k("am_sky", S, [AM + "guster_eye", AM + "gustmaker", AM + "pocket_sand", AM + "tarantula_hawk_wing",
                    AM + "farseer_arm", AM + "falconry_glove", AM + "falconry_hood"], MOB,
      ("Ветра и небо", "Песчаный вихрь, оса-охотница на тарантулов, белоголовый орлан и чужак-провидец из другого мира.",
       "Песок вдруг закрутился столбом и пошёл на тебя."),
      ("Winds and Sky", "A sand whirlwind, a tarantula hawk, a bald eagle and the Farseer from another world.",
       "The sand suddenly twisted into a pillar and came at you."),
      entities=[AM + "guster", AM + "tarantula_hawk", AM + "bald_eagle", AM + "farseer"])
    k("am_animals", S, [AM + "moose_antler", AM + "moose_ribs", AM + "cooked_moose_ribs", AM + "bison_fur", AM + "kangaroo_meat",
                        AM + "cooked_kangaroo_meat", AM + "kangaroo_hide", AM + "emu_egg", AM + "emu_feather", AM + "banana",
                        AM + "gazelle_horn", AM + "roadrunner_feather", AM + "lobster_tail", AM + "cooked_lobster_tail",
                        AM + "raw_catfish", AM + "cooked_catfish", AM + "animal_dictionary"], ANY,
      ("Звери дальних земель", "Лось, бизон, слон, кенгуру, эму, обезьяны и сотни других. Словарь зверей расскажет о каждом.",
       "Это не корова. Что это за зверь?"),
      ("Animals of Far Lands", "Moose, bison, elephant, kangaroo, emu, monkeys and many more. The animal dictionary tells about each.",
       "That is not a cow. What animal is it?"),
      entities=[AM + "moose", AM + "bison", AM + "elephant", AM + "kangaroo", AM + "emu", AM + "gazelle", AM + "capuchin_monkey",
                AM + "gelada_monkey", AM + "raccoon", AM + "seal", AM + "lobster", AM + "catfish", AM + "roadrunner"])
    # --- Copper Overthrow: медная мастерская ---
    CO = "copperoverthrow:"
    k("co_tools", S, [CO + "copper_hammer", CO + "copper_chisel", CO + "copper_crowbar", CO + "copper_handsaw", CO + "copper_trowel",
                      CO + "copper_double_pickaxes", CO + "copper_long_ruler", CO + "copper_sextant", CO + "copper_fill_bucket",
                      CO + "copper_nugget"], CRAFT,
      ("Медные инструменты", "Молоток, зубило, лом, ножовка, мастерок и двойная кирка — медь в деле.",
       "Меди много, а инструментов из неё нет. Почему?"),
      ("Copper Tools", "Hammer, chisel, crowbar, handsaw, trowel and a double pickaxe — copper at work.",
       "There is plenty of copper and no tools from it. Why?"))
    k("co_gear", S, [CO + "copper_exoskeleton", CO + "copper_stepper_boots", CO + "copper_stepper_leggings", CO + "copper_glowing_goggles",
                     CO + "crash_helmet", CO + "bee_catcher"], CRAFT,
      ("Медное снаряжение", "Экзоскелет, шагоходы, светящиеся очки и каска — медь, которую носят.", "Медь можно носить на себе?"),
      ("Copper Gear", "An exoskeleton, steppers, glowing goggles and a crash helmet — copper you wear.", "Can copper be worn?"))
    k("co_workshop", S, [CO + "*"], BLOCK,
      ("Медная мастерская", "Медные цепи, фонари, леса, барабаны дождя, гонг, колокольчики ветра и голограммы.",
       "Медь зеленеет под дождём. Что из неё ещё сделать?"),
      ("Copper Workshop", "Copper chains, lanterns, scaffolding, rain drums, a gong, wind chimes and holograms.",
       "Copper turns green in the rain. What else can be made of it?"))
    # ===== моды уюта Батыра (17.12, задача 22 п. 4): еда, вино, праздники, зима =====
    k("vinery", S, ["vinery:*"], ANY,
      ("Виноделие", "Дикий виноград, лозы на шпалерах, давильня и бочки: вино зреет, пока ты занят другим.",
       "У дороги растёт кислый виноград. Что, если дать ему постоять?"),
      ("Winemaking", "Wild grapes, vines on trellises, a press and barrels: wine ripens while you are busy with other things.",
       "Sour grapes grow by the road. What if you let them sit?"),
      exclude=("vinery:chorus_wine",))
    k("vinery_chorus", "samosoznanie", ["vinery:chorus_wine"], CRAFT,
      ("Вино из хоруса", "Плоды Края в бочке: вино, от которого шаг уводит в сторону.", "Хорус тоже можно забродить?"),
      ("Chorus Wine", "Fruit of the End in a barrel: a wine that makes your step slip aside.", "Can chorus ferment too?"))
    k("herbal_brews", S, ["herbalbrews:*"], ANY,
      ("Травяные отвары", "Чай, кофе и настои: сушить, заваривать, пить — у каждого свой эффект.",
       "В поле растут травы с сильным запахом. Их можно заварить?"),
      ("Herbal Brews", "Tea, coffee and infusions: dry, brew, drink — each has its own effect.",
       "Herbs with a strong smell grow in the field. Can they be brewed?"))
    k("pantry", S, ["pantry:*"], ANY,
      ("Кладовая", "Закуски и напитки на каждый день: из того, что уже лежит в сундуке.",
       "Опять хлеб и печёная картошка. Есть ли что-то повкуснее?"),
      ("Pantry", "Snacks and drinks for every day, from what is already in the chest.",
       "Bread and baked potatoes again. Is there anything tastier?"))
    k("holiday_decor", S, ["mcwholidays:*", "fairylights:*"], BLOCK,
      ("Праздничный дом", "Гирлянды, фонарики, ёлочные игрушки и подарки: дом, в который хочется вернуться.",
       "Стены есть, крыша есть. Чего-то не хватает для праздника."),
      ("A Festive Home", "Garlands, fairy lights, ornaments and presents: a home you want to come back to.",
       "There are walls and a roof. Something is missing for a celebration."))
    k("winter_fun", S, ["snowyspirit:*", "winteroverhaul:*"], ANY,
      ("Зимние забавы", "Сани, имбирные пряники, шарфы, шапки и коньки: зима не только для того, чтобы мёрзнуть.",
       "Снега по колено. Можно ли из него сделать что-то весёлое?"),
      ("Winter Fun", "Sleds, gingerbread, scarves, hats and skates: winter is not only for freezing.",
       "The snow is knee-deep. Can you make something fun of it?"),
      exclude=("snowyspirit:createdieselgenerators/*", "snowyspirit:spore/*", "snowyspirit:aether/*", "snowyspirit:deep_aether/*",
               "snowyspirit:iceandfire/*", "snowyspirit:northstar/*"))
    k("jackpot", S, ["jackpot:*"], BLOCK,
      ("Казино", "Игровые автоматы, плинко, бильярд и карты: фишки приходят и уходят.",
       "Монеты есть, а потратить негде. Может, рискнуть?"),
      ("Casino", "Slot machines, plinko, pool and cards: chips come and go.",
       "You have coins and nowhere to spend them. Maybe take a chance?"),
      # корень (из золотой руды), фишки, контракты и билеты даёт мир и Дилер — без знания, открыты стадией 2 (itemStages);
      # иначе бревно «avarice» (корень + брёвна) не изучить: его ингредиент закрыт тем же знанием
      exclude=tuple("jackpot:" + i for i in ("root_of_all_evil", "chip", "bit", "life_chip", "contract", "contract_egg",
                                             "lucky_ticket", "mulligan_ticket", "dealer_spawn_egg")))
    LS = "dragnlivestock:"
    k("livestock_tools", S, [LS + t for t in ("gender_test_strip", "male_gender_test_strip", "female_gender_test_strip", "utility_knife",
                                              "spindle", "mount_key", "mount_registry", "coat_oscillator", "marking_oscillator",
                                              "breed_oscillator", "vara", "animal_crate", "mane_scissors", "tail_scissors",
                                              "magnifying_glass", "light_horse_armor_smithing_template")]
      + [LS + "*_horse_armor", LS + "*saddle*"], CRAFT,
      ("Скотный двор", "Тесты пола, лупа, ножницы для гривы, сёдла и конская броня: стадо растёт, если за ним смотреть.",
       "Коровы разные: одна даёт больше молока, другая быстрее растёт. Как их различить?"),
      ("Livestock Yard", "Gender tests, a magnifying glass, mane scissors, saddles and horse armor: a herd grows if you look after it.",
       "The cows are different: one gives more milk, another grows faster. How do you tell them apart?"),
      exclude=(LS + "*netherite_horse_armor",))  # незерит — стадия 3 по рецепту
    # ===== магия: учит только староста деревни (задача 24) — ни рецепт, ни страница, ни кристалл =====
    k("druzhba_eto_magiya", S, ["glyphcast:spell_tome"], g.ELDER,
      ("Дружба — это магия", "Знаки, нарисованные в воздухе, отзываются тому, кому доверяют. Рука сама находит линию, а книга подскажет остальное.",
       "Староста деревни фелинов что-то знает об огнях в воздухе. Сначала помоги его деревне."),
      ("Friendship Is Magic", "Signs drawn in the air answer those who are trusted. The hand finds the line by itself, and the book will tell you the rest.",
       "The elder of the Felyne village knows something about the lights in the air. Help his village first."))
