# Стадия 2 «Первые шаги»: ванильный Minecraft целиком (железо, алмазы, Незер) и простые моды еды, стройки,
# уюта и хранения (решение 15.12: ~8 часов, испытание «Приятный дом»). Строки модов — itemStages (pervye_shagi).
# Г1 (20.12): одно знание — одно новое дело. Мебель, свет, краска и мелочи открыты вместе со стадией, без знания.
import sys

g = sys.modules["__main__"]
CRAFT, BLOCK, FIND, ANY, MOB = g.CRAFT, g.BLOCK, g.FIND, g.ANY, g.MOB
LOOK = [{"type": "look"}]


def recipe(*ids):  # узнаётся по ингредиентам именно этих рецептов — ключ группы, а не любая мелочь из неё
    return [{"type": "ingredients", "recipe": r} for r in ids]


def take(*ids):  # подобрать именно эти предметы
    return [{"type": "pickup", "item": i} for i in ids]


def build(b, S):
    k = b.k
    # ===== металл =====
    k("iron_tools", S, ["iron_pickaxe", "iron_axe", "iron_shovel", "iron_hoe", "iron_sword"]
      + ["shears"]
      + ["iron_bars", "iron_door", "iron_trapdoor", "chain", "lantern", "heavy_weighted_pressure_plate",
                           "~minecraft:hanging_signs", "supplementaries:iron_gate", "suppsquared:metal_*", "suppsquared:iron_plaque"]
      + ["simplest_paxels:*_paxel"],
      recipe("minecraft:iron_pickaxe") + take("minecraft:iron_pickaxe", "minecraft:iron_axe", "minecraft:iron_shovel", "minecraft:iron_hoe", "minecraft:iron_sword") + [{"type": "look_player"}],
      ("Железо", "С этого дня первым сдаётся камень: кирка берёт золото и алмаз. Ножницы стригут овцу без крови, а решётки и цепи не горят.",
       "Слиток и пара палок. Форму ты уже знаешь по камню."),
      ("Iron", "From today the stone gives in first: the pickaxe takes gold and diamond. Shears spare the sheep, and bars and chains never burn.",
       "An ingot and a couple of sticks. You already know the shape from stone."),
      exclude=("simplest_paxels:netherite_paxel",))
    k("iron_armor", S, ["iron_helmet", "iron_chestplate", "iron_leggings", "iron_boots"]
      + ["shield"],
      recipe("minecraft:iron_chestplate", "minecraft:shield") + take("minecraft:iron_helmet", "minecraft:iron_chestplate", "minecraft:iron_leggings", "minecraft:iron_boots", "minecraft:shield") + [{"type": "look_player"}],
      ("Железная броня и щит", "Тяжело, зато от стрелы остаётся вмятина, а не дыра. Щит держит удар, если успеть его поднять.",
       "Железо рубит и копает. А если спрятаться за ним?"),
      ("Iron Armor and Shield", "Heavy, but an arrow leaves a dent instead of a hole. A shield stops a blow if you raise it in time.",
       "Iron cuts and digs. What if you hide behind it?"))
    k("bucket", S, ["bucket", "water_bucket", "lava_bucket", "milk_bucket", "powder_snow_bucket", "cod_bucket", "salmon_bucket",
                    "pufferfish_bucket", "tropical_fish_bucket", "axolotl_bucket", "tadpole_bucket"],
      recipe("minecraft:bucket") + take("minecraft:bucket", "minecraft:water_bucket", "minecraft:lava_bucket") + [{"type": "look_player"}],
      ("Ведро", "Три слитка — и вода, лава или молоко едут с тобой.", "Как унести воду, если в ладонях она утекает?"),
      ("Bucket", "Three ingots, and water, lava or milk travel with you.", "How do you carry water if it runs through your fingers?"))
    k("flint_and_steel", S, ["flint_and_steel"], CRAFT,
      ("Огниво", "Железо и кремень высекают искру. Огонь теперь в кармане, и отвечаешь за него ты.",
       "Кремень и железо. Что будет, если ударить одним о другое?"),
      ("Flint and Steel", "Iron and flint strike a spark. Now the fire is in your pocket, and you answer for it.",
       "Flint and iron. What happens if you strike one against the other?"))
    k("golden_gear", S, ["golden_pickaxe", "golden_axe", "golden_shovel", "golden_hoe", "golden_sword", "golden_helmet",
                         "golden_chestplate", "golden_leggings", "golden_boots", "light_weighted_pressure_plate", "clock"]
      + ["supplementaries:gold_door", "supplementaries:gold_trapdoor", "supplementaries:gold_bars", "supplementaries:gold_gate"],
      recipe("minecraft:golden_pickaxe") + take("minecraft:golden_pickaxe", "minecraft:golden_axe", "minecraft:golden_shovel", "minecraft:golden_hoe", "minecraft:golden_sword", "minecraft:golden_helmet", "minecraft:golden_chestplate", "minecraft:golden_leggings", "minecraft:golden_boots") + [{"type": "look_player"}],
      ("Золото", "Копает быстрее всех и стирается раньше всех. Зато его уважают пиглины, по нему сверяют время, а золотая дверь слушает только сигнал.",
       "Мягкое, яркое, тяжёлое. Годится ли оно в дело?"),
      ("Gold", "It digs the fastest and wears out the first. But piglins respect it, clocks are made of it, and a golden door obeys only a signal.",
       "Soft, bright, heavy. Is it any good for work?"))
    k("golden_food", S, ["golden_apple", "golden_carrot", "glistering_melon_slice"], CRAFT,
      ("Золотая еда", "Золото в еде: лечит, насыщает и нужно для зелий.", "Золото не съешь. Или всё-таки можно?"),
      ("Golden Food", "Gold in food: it heals, fills you up and is needed for potions.", "You cannot eat gold. Or can you?"))
    k("diamond_tools", S, ["diamond_pickaxe", "diamond_axe", "diamond_shovel", "diamond_hoe", "diamond_sword"]
      + ["diamond_helmet", "diamond_chestplate", "diamond_leggings", "diamond_boots"],
      recipe("minecraft:diamond_pickaxe") + take("minecraft:diamond_pickaxe", "minecraft:diamond_axe", "minecraft:diamond_shovel", "minecraft:diamond_hoe", "minecraft:diamond_sword", "minecraft:diamond_helmet", "minecraft:diamond_chestplate", "minecraft:diamond_leggings", "minecraft:diamond_boots") + [{"type": "look_player"}],
      ("Алмаз", "Самая твёрдая кромка под этим небом. Обсидиан сдаётся только ей, а в такой броне страшное становится просто неприятным.",
       "Прозрачный камень из глубины оставляет на железе царапину."),
      ("Diamond", "The hardest edge under this sky. Obsidian gives in only to it, and in such armor the frightening becomes merely unpleasant.",
       "The clear stone from the depths leaves a scratch on iron."))
    k("anvil", S, ["anvil", "chipped_anvil", "damaged_anvil", "smithing_table", "grindstone"], BLOCK,
      ("Наковальня и кузница", "Чинить, точить, давать имена. Вещь, которая тебя выручила, можно не менять, а сделать лучше.",
       "Инструмент сломался. Неужели выбрасывать?"),
      ("Anvil and Smithing", "Repair, sharpen, give names. A thing that saved you need not be replaced: it can be made better.",
       "Your tool is broken. Must you throw it away?"))
    k("blast_furnace", S, ["blast_furnace"]
      + ["stonecutter"],
      recipe("minecraft:blast_furnace") + [{"type": "look"}],
      ("Плавильная печь и камнерез", "Жар вдвое сильнее, и руда больше не ждёт очереди. А камнерез делает из блока ступень или плиту без обломков.",
       "Руды целая гора, а печь одна и никуда не торопится."),
      ("Blast Furnace and Stonecutter", "Twice the heat, and ore no longer waits in line. A stonecutter turns a block into stairs or slabs with nothing wasted.",
       "A mountain of ore, one furnace, and it is in no hurry."))
    k("crossbow", S, ["crossbow"],
      recipe("minecraft:crossbow") + take("minecraft:crossbow") + [{"type": "look_player"}],
      ("Арбалет", "Бьёт дальше и сильнее лука, а заряжается заранее.", "Лук хорош, но натягивать его в бою некогда."),
      ("Crossbow", "It hits farther and harder than a bow and is loaded in advance.", "A bow is good, but there is no time to draw it in a fight."))
    # ===== красный камень и механизмы =====
    k("redstone_basics", S, ["redstone_torch", "repeater", "comparator", "redstone_lamp", "note_block", "daylight_detector",
                             "target", "lever", "redstone_block", "copper_bulb", "exposed_copper_bulb", "weathered_copper_bulb",
                             "oxidized_copper_bulb", "waxed_*copper_bulb"],
      recipe("minecraft:redstone_torch") + [{"type": "look_player"}],
      ("Редстоун", "Красная пыль передаёт сигнал. Факелы, повторители и датчики учат дом понимать тебя без рук.",
       "Красная пыль из глубины слегка светится. Что она передаёт?"),
      ("Redstone", "Red dust carries a signal. Torches, repeaters and sensors teach the house to understand you without hands.",
       "The red dust from the depths glows faintly. What does it carry?"))
    k("mechanisms", S, ["piston", "sticky_piston", "observer", "dispenser", "dropper", "hopper", "tripwire_hook", "trapped_chest", "crafter"]
      + ["supplementaries:bellows", "supplementaries:pulley_block", "supplementaries:spring_launcher",
                          "supplementaries:crank", "supplementaries:cog_block", "supplementaries:relayer", "supplementaries:turn_table",
                          "supplementaries:faucet", "supplementaries:redstone_illuminator", "supplementaries:speaker_block",
                          "supplementaries:crystal_display", "supplementaries:hourglass", "supplementaries:clock_block",
                          "supplementaries:sconce_lever", "supplementaries:slidy_block",
                          "supplementaries:wind_vane", "supplementaries:dispenser_minecart"],
      recipe("minecraft:piston", "minecraft:dispenser", "minecraft:hopper") + [{"type": "look_player"}],
      ("Механизмы", "Поршень толкает, воронка носит, раздатчик бросает. Подай сигнал, и дом возьмётся за дела сам.",
       "Сигнал есть. Что он может толкнуть?"),
      ("Mechanisms", "A piston pushes, a hopper carries, a dispenser throws. Give a signal, and the house gets to work by itself.",
       "You have a signal. What could it push?"),
      exclude=("supplementaries:dispenser_minecart",))
    k("rails", S, ["minecart", "rail", "powered_rail", "detector_rail", "activator_rail", "chest_minecart", "hopper_minecart",
                   "furnace_minecart", "supplementaries:dispenser_minecart"],
      recipe("minecraft:rail", "minecraft:powered_rail") + [{"type": "look_player"}],
      ("Рельсы и вагонетки", "Железная дорога: руда и люди едут сами, а ноги отдыхают.",
       "Шахта длинная, а руда тяжёлая. Как её возить?"),
      ("Rails and Minecarts", "An iron road: ore and people ride by themselves while your legs rest.",
       "The mine is long and ore is heavy. How do you haul it?"))
    k("explosives", S, ["tnt", "tnt_minecart"]
      + ["supplementaries:slingshot", "supplementaries:bomb", "supplementaries:bomb_blue",
                            "supplementaries:rope_arrow", "supplementaries:confetti_popper", "supplementaries:quiver"]
      + ["supplementaries:bamboo_spikes", "supplementaries:bamboo_spikes_tipped"],
      recipe("minecraft:tnt") + [{"type": "look_player"}],
      ("Взрывчатка и ловушки", "Порох открывает гору быстрее кирки. Бомбу бросают, колья ставят у стены, а фитиль проверяют дважды.",
       "Порох шипит в огне. А если его много?"),
      ("Explosives and Traps", "Gunpowder opens a mountain faster than a pickaxe. Bombs are thrown, spikes are set by the wall, and a fuse is checked twice.",
       "Gunpowder hisses in fire. What if there is a lot of it?"))
    k("tiny_redstone", S, ["tinyredstone:*"], CRAFT,
      ("Малый редстоун", "Целая схема на одной панели: крошечные повторители, поршни и лампы.",
       "Схема заняла полкомнаты. Нельзя ли её сжать?"),
      ("Tiny Redstone", "A whole circuit on one panel: tiny repeaters, pistons and lamps.", "The circuit takes half a room. Can it be made smaller?"))
    # ===== путь и знание мира =====
    k("navigation", S, ["compass", "map", "filled_map"]
      + ["explorerscompass:explorerscompass", "naturescompass:naturescompass"]
      + ["supplementaries:altimeter", "supplementaries:globe", "supplementaries:globe_sepia",
                            "supplementaries:slice_map", "supplementaries:way_sign_*"],
      recipe("minecraft:compass") + take("minecraft:compass", "minecraft:map", "minecraft:filled_map") + [{"type": "look_player"}],
      ("Компас и карта", "Стрелка помнит место, где всё началось, карта рисует пройденное. А есть компасы, которые ищут то, чего ещё никто из вас не видел.",
       "Как найти дорогу назад, если солнце скрылось?"),
      ("Compass and Map", "The needle remembers the place where it all began, the map draws the road behind you. And some compasses look for what none of you has seen yet.",
       "How do you find your way back if the sun is hidden?"))
    k("fireworks", S, ["firework_rocket", "firework_star"], CRAFT,
      ("Фейерверк", "Порох и бумага в небо. На празднике — огни, в полёте — толчок.", "Порох в бумажной трубке. Куда он полетит?"),
      ("Fireworks", "Gunpowder and paper into the sky. Lights at a party, a push in flight.", "Gunpowder in a paper tube. Where will it go?"))
    k("horses", S, ["leather_horse_armor", "iron_horse_armor", "golden_horse_armor", "diamond_horse_armor", "saddle"],
      [{"type": "look"}, {"type": "pickup"}],
      ("Лошади", "Лошадь быстрее ног, осёл несёт сундук. Седло и попона — из сундуков старых построек.",
       "Табун на равнине. Можно ли на них ездить?"),
      ("Horses", "A horse is faster than legs, a donkey carries a chest. Saddles and barding come from old chests.",
       "A herd on the plain. Can you ride them?"),
      entities=["horse", "donkey", "mule", "camel", "llama"])
    k("music", S, ["jukebox", "music_disc_*", "disc_fragment_5"],
      recipe("minecraft:jukebox") + [{"type": "pickup"}],
      ("Музыка", "Старая пластинка и проигрыватель. В доме впервые звучит что-то, кроме шагов и печки.",
       "Круглая пластинка в сундуке. Как её услышать?"),
      ("Music", "An old record and a jukebox. For the first time the house hears something besides footsteps and the furnace.",
       "A round disc in a chest. How do you hear it?"))
    # ===== чары и зелья =====
    k("enchanting", S, ["enchanting_table"], BLOCK,
      ("Чары", "Алмазы, обсидиан и книга: слова, вложенные в вещь, делают её сильнее. Полки вокруг стола дают силы больше.",
       "В книгах сила. А если вложить её в меч?"),
      ("Enchanting", "Diamonds, obsidian and a book: words put into a thing make it stronger. Shelves around the table give more.",
       "There is power in books. What if you put it into a sword?"))
    k("brewing", S, ["brewing_stand", "cauldron"],
      recipe("minecraft:brewing_stand") + [{"type": "look"}],
      ("Зельеварение", "Огненный порошок, незерский нарост и вода. Варится долго, а спасает за секунду.",
       "Колбы и огонь. Что сварится, если смешать странное?"),
      ("Brewing", "Blaze powder, nether wart and water. It brews for a long time and saves you in a second.",
       "Bottles and fire. What brews when you mix strange things?"))
    # ===== дом и хозяйство =====
    k("beekeeping", S, ["beehive", "honey_bottle", "honeycomb", "honey_block", "honeycomb_block", "candle", "*_candle"],
      take("minecraft:honeycomb", "minecraft:honey_bottle") + [{"type": "look", "entity": "minecraft:bee"}, {"type": "look", "block": "minecraft:beehive"}],
      ("Пчеловодство", "Улей рядом с цветами: мёд лечит, соты дают воск для свечей.", "Пчёлы гудят над цветами. Можно ли взять их мёд и не пострадать?"),
      ("Beekeeping", "A hive near flowers: honey heals, combs give wax for candles.", "Bees buzz over the flowers. Can you take their honey unharmed?"),
      entities=["bee"])
    # Torchmaster убран из сборки (Батыр 15.12: мегафакел глушит спавн, «у нас война»)
    k("chipped_workbenches", S, ["chipped:alchemy_bench", "chipped:botanist_workbench", "chipped:carpenters_table",
                                 "chipped:glassblower", "chipped:loom_table", "chipped:mason_table", "chipped:tinkering_table"], BLOCK,
      ("Мастерские", "Столы мастеров: из обычного блока — десятки узоров камня, дерева, стекла и ткани.",
       "Камень всюду одинаковый. Как его украсить?"),
      ("Workshops", "Master benches: dozens of patterns of stone, wood, glass and cloth from a plain block.", "All the stone looks the same. How do you decorate it?"))
    k("builder_tools", S, ["constructionwand:stone_wand", "constructionwand:iron_wand", "constructionwand:diamond_wand",
                           "constructionwand:core_angel", "constructionwand:core_destruction", "simple_trowel:trowel",
                           "measurements:tape_measure"],
      recipe("constructionwand:iron_wand") + [{"type": "look_player"}],
      ("Инструменты строителя", "Палочка ставит целый ряд, мастерок кладёт блоки вразнобой, рулетка меряет. Стена за минуту, а не за вечер.",
       "Ставить блоки по одному долго. Можно ли сразу ряд?"),
      ("Builder's Tools", "A wand places a whole row, a trowel mixes the blocks, a tape measures. A wall in a minute instead of an evening.",
       "Placing blocks one at a time is slow. Can you place a whole row?"))
    # ===== удобный ночлег =====
    k("sleeping_bags", S, ["comforts:sleeping_bag_*"]
      + ["comforts:hammock_*", "comforts:rope_and_nail"],
      [{"type": "ingredients"}, {"type": "look_player"}],
      ("Спальник и гамак", "Спальник спасает в дороге: ночь пройдёт, а кровать дома по-прежнему ждёт тебя. В гамаке спят днём, до самой темноты.",
       "До дома далеко, а ночь близко."),
      ("Sleeping Bag and Hammock", "A sleeping bag saves you on the road: the night passes, and your bed at home still waits for you. A hammock is for sleeping through the day.",
       "Home is far and night is near."))
    # ===== рюкзаки и хранилища =====
    k("backpack", S, ["sophisticatedbackpacks:backpack"]
      + ["sophisticatedbackpacks:copper_backpack", "sophisticatedbackpacks:iron_backpack",
                            "sophisticatedbackpacks:gold_backpack", "sophisticatedbackpacks:diamond_backpack"],
      recipe("sophisticatedbackpacks:backpack") + take("sophisticatedbackpacks:backpack") + [{"type": "look_player"}],
      ("Рюкзак", "Кусочек дома, который идёт с тобой. Медь, железо, золото и алмаз делают его просторнее, а вещи внутри остаются на местах.",
       "Сундук не унесёшь. А если пришить к нему лямки?"),
      ("Backpack", "A small piece of home that walks with you. Copper, iron, gold and diamond make it roomier, and everything inside stays put.",
       "You cannot carry a chest. What if you sew straps on it?"))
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
                               "sophisticatedbackpacks:stack_upgrade_tier_1", "sophisticatedbackpacks:stack_downgrade_tier_*"]
      + ["sophisticatedbackpacks:advanced_*", "sophisticatedbackpacks:auto_*",
                                        "sophisticatedbackpacks:stack_upgrade_tier_2", "sophisticatedbackpacks:pump_upgrade",
                                        "sophisticatedbackpacks:battery_upgrade",
                                        "sophisticatedbackpacks:mob_catcher_upgrade", "sophisticatedbackpacks:stack_upgrade_*_conversion"],
      recipe("sophisticatedbackpacks:upgrade_base") + [{"type": "look_player"}],
      ("Улучшения рюкзака", "Рюкзак учится: сам подбирает, раскладывает, плавит руду и кормит тебя в дороге. Самым умным можно задать правила.",
       "Рюкзак просто носит. А мог бы помогать?"),
      ("Backpack Upgrades", "The backpack learns: it picks things up, sorts them, smelts ore and feeds you on the road. The smartest ones follow your rules.",
       "The backpack just carries. Could it help?"),
      exclude=("sophisticatedbackpacks:stack_upgrade_tier_3*", "sophisticatedbackpacks:stack_upgrade_tier_4*",
               "sophisticatedbackpacks:stack_upgrade_*_to_tier_3_conversion", "sophisticatedbackpacks:stack_upgrade_*_to_tier_4_conversion",
               "sophisticatedbackpacks:advanced_mob_catcher_upgrade"))
    k("storage_basic", S, ["sophisticatedstorage:chest", "sophisticatedstorage:barrel", "sophisticatedstorage:limited_barrel_*",
                           "sophisticatedstorage:copper_*", "sophisticatedstorage:iron_*", "sophisticatedstorage:gold_*",
                           "sophisticatedstorage:diamond_*", "sophisticatedstorage:limited_*", "sophisticatedstorage:packing_tape",
                           "sophisticatedstorage:paintbrush", "sophisticatedstorage:storage_tool", "sophisticatedstorage:decoration_table"]
      + ["trashcans:item_trash_can", "trashcans:liquid_trash_can"],
      recipe("sophisticatedstorage:oak_chest") + [{"type": "look"}],
      ("Умные хранилища", "Сундук, который можно укрепить, покрасить и унести вместе с вещами. Лишнее забирает урна, и забирает навсегда.",
       "Сундуков уже целый ряд, а места всё нет."),
      ("Smart Storage", "A chest you can reinforce, paint and carry off with everything inside. The trash can takes the rest, and takes it for good.",
       "A whole row of chests, and still no room."),
      exclude=("sophisticatedstorage:*shulker_box", "sophisticatedstorage:*_to_netherite_tier_upgrade", "sophisticatedstorage:limited_netherite_*",
               "sophisticatedstorage:*_to_*_tier_upgrade"))
    k("storage_network", S, ["sophisticatedstorage:controller", "sophisticatedstorage:*_storage_connector", "sophisticatedstorage:storage_link",
                             "sophisticatedstorage:storage_input", "sophisticatedstorage:storage_output", "sophisticatedstorage:storage_io"],
      recipe("sophisticatedstorage:controller") + [{"type": "look"}],
      ("Сеть хранилищ", "Контроллер связывает сундуки рядом: всё видно и кладётся в одном месте.", "Двадцать сундуков. В каком лежит нужное?"),
      ("Storage Network", "A controller links nearby chests: everything is seen and put away in one place.", "Twenty chests. Which one has what you need?"))
    k("storage_upgrades", S, ["sophisticatedstorage:*_upgrade"]
      + ["sophisticatedstorage:basic_tier_upgrade", "sophisticatedstorage:*_to_*_tier_upgrade"],
      [{"type": "ingredients"}, {"type": "look_player"}],
      ("Улучшения хранилищ", "Сундук растёт вместе с домом: медный, железный, алмазный, и вещи всё это время лежат внутри. Потом он учится сортировать и плавить.",
       "Сундук полон. Неужели всё перекладывать?"),
      ("Storage Upgrades", "A chest grows with the house: copper, iron, diamond, and your things stay inside all the while. Later it learns to sort and smelt.",
       "The chest is full. Must you move everything?"),
      exclude=("sophisticatedstorage:*_to_netherite_tier_upgrade", "sophisticatedstorage:infinity_upgrade",
               "sophisticatedstorage:stack_upgrade_tier_3*", "sophisticatedstorage:stack_upgrade_tier_4*",
               "sophisticatedstorage:stack_upgrade_tier_5*", "sophisticatedstorage:stack_upgrade_omega_tier"))
    # ===== Farmer's Delight =====
    k("cutting_board", S, ["farmersdelight:cutting_board"]
      + ["farmersdelight:flint_knife", "farmersdelight:iron_knife", "farmersdelight:golden_knife", "farmersdelight:diamond_knife"],
      recipe("farmersdelight:cutting_board", "farmersdelight:iron_knife") + [{"type": "look"}],
      ("Нож и доска", "Нож снимает с травы солому, а на доске из одного куска часто выходит два. Кухня начинается с аккуратности.",
       "Топор слишком груб для кухни. Нужно лезвие потоньше и ровная доска."),
      ("Knife and Board", "A knife turns grass into straw, and on a board one piece often becomes two. A kitchen begins with neatness.",
       "An axe is too crude for a kitchen. You need a thinner blade and a flat board."))
    k("cooking_pot", S, ["farmersdelight:cooking_pot"]
      + ["farmersdelight:*_block", "farmersdelight:pie_crust", "farmersdelight:apple_pie", "farmersdelight:chocolate_pie",
                       "farmersdelight:sweet_berry_cheesecake"]
      + ["cake", "farmersdelight:cake_slice"]
      + ["pantry:*"],
      recipe("farmersdelight:cooking_pot") + [{"type": "look"}],
      ("Котелок и застолье", "Суп из котелка сытнее любой жарки. Пироги и торт ставят на стол целиком: пусть спорят, кому последний кусок.",
       "Пять продуктов порознь просто лежат. А если вместе и на огонь?"),
      ("Cooking Pot and Feasts", "Soup from the pot fills you better than any roast. Pies and cake go on the table whole: let them argue over the last piece.",
       "Five ingredients apart just lie there. What if you put them together, over a fire?"))
    k("skillet", S, ["farmersdelight:skillet"]
      + ["farmersdelight:stove"]
      + ["rusticdelight:cooking_oil", "rusticdelight:batter", "rusticdelight:fried_*", "rusticdelight:calamari*",
                    "rusticdelight:cooked_calamari*", "rusticdelight:potato_slices", "rusticdelight:baked_potato_slices", "rusticdelight:potato_salad"]
      + ["rusticdelight:*pancake*"],
      recipe("farmersdelight:skillet") + [{"type": "look_player"}],
      ("Сковорода и плита", "Жарит прямо в руке, а в беде сойдёт за оружие. На плите просторнее: блины, кальмары, картошка в масле.",
       "На костре мясо то сырое, то уголь. Нужно железо с ручкой."),
      ("Skillet and Stove", "It fries right in your hand, and passes for a weapon in trouble. A stove has more room: pancakes, calamari, potatoes in oil.",
       "On a campfire meat is either raw or charcoal. You need iron with a handle."))
    k("fd_crops", S, ["farmersdelight:cabbage", "farmersdelight:cabbage_seeds", "farmersdelight:cabbage_leaf", "farmersdelight:tomato",
                      "farmersdelight:tomato_seeds", "farmersdelight:onion", "farmersdelight:rice", "farmersdelight:rice_panicle",
                      "farmersdelight:wild_*", "farmersdelight:*_colony", "farmersdelight:sandy_shrub"]
      + ["rusticdelight:bell_pepper*", "rusticdelight:*bell_pepper*", "rusticdelight:roasted_bell_pepper*"]
      + ["rusticdelight:coffee", "rusticdelight:coffee_beans", "rusticdelight:coffee_beans_bag", "rusticdelight:*_coffee",
                    "rusticdelight:golden_coffee_beans"]
      + ["rusticdelight:cotton*"]
      + ["farmersdelight:organic_compost", "farmersdelight:rich_soil", "farmersdelight:rich_soil_farmland"]
      + ["supplementaries:flax", "supplementaries:flax_seeds", "supplementaries:flax_block", "supplementaries:rope"],
      [{"type": "pickup"}, {"type": "look"}],
      ("Огород", "Капуста, рис, помидоры, кофе, хлопок, лён. Всё это росло здесь и без вас. Посади у дома, а жирная земля поторопит.",
       "В траве растёт что-то съедобное, но не пшеница."),
      ("Vegetable Garden", "Cabbage, rice, tomatoes, coffee, cotton, flax. It all grew here without you. Plant it by the house, and rich soil will hurry it along.",
       "Something edible grows in the grass, and it is not wheat."))
    # ===== Supplementaries =====
    k("sup_containers", S, ["supplementaries:sack", "supplementaries:safe", "supplementaries:jar", "supplementaries:lunch_basket",
                            "supplementaries:item_shelf", "suppsquared:sack_*"]
      + ["supplementaries:key", "supplementaries:lock_block"],
      [{"type": "ingredients"}, {"type": "look"}],
      ("Мешки, банки, сейф", "У каждой мелочи своё место: мешок, банка со светлячком, корзинка с обедом. А сейф откроет только тот, у кого ключ.",
       "Сундук велик для мелочей. А что поменьше?"),
      ("Sacks, Jars, Safe", "Every small thing gets its place: a sack, a jar with a firefly, a lunch basket. And a safe opens only for whoever holds the key.",
       "A chest is too big for small things. Anything smaller?"))
    k("sup_cannon", S, ["supplementaries:cannon", "supplementaries:cannonball", "supplementaries:cannon_boat_*",
                        "supplementaries:cannon_raft_bamboo"],
      recipe("supplementaries:cannon") + [{"type": "look_player"}],
      ("Пушка", "Бронзовый ствол стреляет ядрами, порохом и всем, что влезет. На лодке — тоже.",
       "Порох толкает сильно. А если направить его в трубу?"),
      ("Cannon", "A bronze barrel fires cannonballs, gunpowder and anything that fits. On a boat too.",
       "Gunpowder pushes hard. What if you aim it down a tube?"))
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
    k("sniffer", S, ["sniffer_egg", "torchflower_seeds", "torchflower", "pitcher_pod", "pitcher_plant"],
      [{"type": "look"}, {"type": "pickup"}],
      ("Нюхач", "Древний зверь из яйца с морского дна: выкапывает семена исчезнувших цветов.", "Странное яйцо в руинах под водой."),
      ("Sniffer", "An ancient beast from an egg on the seabed: it digs up seeds of vanished flowers.", "A strange egg in ruins under the water."),
      entities=["sniffer"])
    k("enderman_kin", S, ["endermanoverhaul:*_pearl", "endermanoverhaul:*_hood", "endermanoverhaul:enderman_tooth",
                          "endermanoverhaul:corrupted_blade", "endermanoverhaul:corrupted_shield", "endermanoverhaul:tiny_skull"], ANY,
      ("Родня эндерменов", "В каждом краю свой эндермен, и жемчуг у них разный: ледяной, пузырчатый, незерский.",
       "Этот эндермен не похож на прочих."),
      ("Enderman Kin", "Every land has its own enderman, and their pearls differ: icy, bubbly, Nether-born.",
       "This enderman is unlike the others."))
    # ===== глубины и испытания =====
    k("deep_dark", S, ["sculk_sensor", "calibrated_sculk_sensor", "sculk_catalyst", "sculk_shrieker", "echo_shard", "recovery_compass"],
      [{"type": "look"}, {"type": "pickup"}],
      ("Глубокая тьма", "Скалк слышит шаги и зовёт Хранителя. Осколок эха ведёт туда, где ты умер.",
       "Внизу всё синее и тихое. Почему так страшно шуметь?"),
      ("The Deep Dark", "Sculk hears steps and calls the Warden. An echo shard leads to where you died.",
       "Down below everything is blue and quiet. Why is it so frightening to make a noise?"),
      entities=["warden"])
    k("trials", S, ["trial_key", "ominous_trial_key", "breeze_rod", "wind_charge", "heavy_core", "mace", "ominous_bottle"],
      [{"type": "look"}, {"type": "pickup"}],
      ("Испытания", "Медные залы под землёй: вихри, ключи, сокровищницы. Дойдёшь до последней, и найдётся навершие для булавы.",
       "Под землёй медные коридоры и чей-то свист."),
      ("Trials", "Copper halls underground: breezes, keys, vaults. Reach the last one, and there may be a heavy core for a mace.",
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
      ("Всполох", "Живой огонь незерских крепостей. Его стержень пригодится и в зелье, и в горне.",
       "В незерской крепости кружит что-то огненное."),
      ("Blaze", "The living fire of Nether fortresses. Its rod is useful in a potion and in a forge.",
       "Something fiery circles in a Nether fortress."),
      entities=["blaze"])
    k("ghast", S, ["ghast_tear"], MOB,
      ("Гаст", "Огромная плачущая медуза плюётся огнём. Её слеза лечит.", "Кто-то плачет высоко над лавой."),
      ("Ghast", "A huge weeping jellyfish that spits fire. Its tear heals.", "Someone is crying high above the lava."), entities=["ghast"])
    k("magma_cube", S, ["magma_cream", "magma_block"], MOB,
      ("Магмовый куб", "Слизень из лавы. Его сливки защищают от огня.", "Что-то горячее скачет по камню Незера."),
      ("Magma Cube", "A slime made of lava. Its cream protects from fire.", "Something hot bounces on the Nether stone."), entities=["magma_cube"])
    k("wither_skeleton", S, ["wither_skeleton_skull", "wither_rose"], MOB,
      ("Визер-скелет", "Чёрный страж крепости. От его меча жизнь чернеет и уходит. Три черепа, и можно разбудить Визера.",
       "В крепости ходит высокий чёрный скелет с мечом."),
      ("Wither Skeleton", "The black guard of the fortress. Under its sword life darkens and drains away. Three skulls, and the Wither can be woken.",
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
                           "chiseled_quartz_block", "smooth_quartz", "smooth_quartz_slab", "smooth_quartz_stairs"]
      + ["glowstone_dust", "glowstone"]
      + ["soul_torch", "soul_lantern", "soul_campfire", "supplementaries:sconce_soul"],
      take("minecraft:quartz", "minecraft:glowstone_dust", "minecraft:glowstone"),
      ("Камни и огонь Незера", "Кварц чувствует свет, светокамень его хранит. А синего огня душ боятся даже пиглины.",
       "Белые прожилки в красном камне, жёлтый свет под потолком."),
      ("Stones and Fire of the Nether", "Quartz feels the light, glowstone keeps it. And blue soul fire scares even piglins.",
       "White veins in the red stone, yellow light under the ceiling."),
      exclude=("supplementaries:sconce_soul",))
    k("nether_wart", S, ["nether_wart", "nether_wart_block", "nether_brick", "nether_bricks", "nether_brick_*", "chiseled_nether_bricks",
                         "cracked_nether_bricks", "red_nether_brick*"], ANY,
      ("Незерский нарост и кирпич", "Растёт только на песке душ, и без него зелья остаются водой. А из незерского кирпича сложены сами крепости.",
       "У стен крепости растёт что-то красное."),
      ("Nether Wart and Brick", "It grows only on soul sand, and without it potions stay water. The fortresses themselves are built of nether brick.",
       "Something red grows by the fortress walls."))
    k("respawn_anchor", S, ["respawn_anchor"], BLOCK,
      ("Якорь возрождения", "Вернуться к жизни прямо в Незере, где кровать взрывается.", "В Незере кровать взрывается. Как здесь вернуться к жизни?"),
      ("Respawn Anchor", "Come back to life right in the Nether, where a bed explodes.", "In the Nether a bed explodes. How do you come back to life here?"))

    # ===== задача 19: новые моды стадии 2 =====
    # --- Bosses'Rise: боссы и их свита ---
    BF = "block_factorys_bosses:"
    k("bf_pirates", S, [BF + "pirate_saber", BF + "ship_lantern", BF + "ship_steering_wheel", BF + "rope_roll", BF + "cannonball",
                        BF + "coin_pile", BF + "net"], MOB,
      ("Пираты", "Капитан, арбалетчики и громила. Их корабль разбился, а привычка брать чужое осталась. Сабля у капитана хорошая.",
       "На берегу кричат и стреляют из арбалетов. Это не разбойники."),
      ("Pirates", "A captain, crossbowmen and a brute. Their ship is wrecked, but the habit of taking what is not theirs remains. The captain has a good saber.",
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
      ("Эшлорд, огненный дракон", "Дракон из пепла и его горящая стража. Из его костей выходит броня, которую не берёт огонь.",
       "Над лавой кружит тень с огненными крыльями."),
      ("Ashlord, the Infernal Dragon", "A dragon of ash and its burning guard. Its bones make armor that fire cannot touch.",
       "A shadow with fiery wings circles over the lava."),
      entities=[BF + "infernal_dragon", BF + "dragon_guard_sword", BF + "flaming_skeleton_guard_sword",
                BF + "flaming_skeleton_guard_fireball"])
    k("bf_helvar", S, [BF + "knight_helmet", BF + "knight_chestplate", BF + "knight_leggings", BF + "knight_boots", BF + "knight_sword",
                       BF + "underworld_arena_key", BF + "warrior_sword", BF + "large_sword"], MOB,
      ("Хельвар, рыцарь подземья", "Рыцарь, который открывает разломы. Оттуда к нему выходят иссушенные рыцари и души скелетов.",
       "За ржавой решёткой арены горят синие свечи."),
      ("Helvar, the Underworld Knight", "A knight who opens rifts. Withered knights and skeleton souls come to him from beyond.",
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
      ("Призраки Незера", "Здесь умирают не до конца. Духи пиглинов, призрак-обжора, полтергейст в горшке, всадники, забывшие дорогу.",
       "Горшок сам упал с полки. Тут кто-то есть."),
      ("Nether Ghosts", "Here no one dies all the way. Piglin spirits, a greedy ghost, a poltergeist in a pot, riders who forgot the road.",
       "A pot fell off the shelf by itself. Someone is here."),
      entities=[LN + "piglin_ghost", LN + "guzzleghast", LN + "spirit", LN + "pottergeist", LN + "revenant_skeleton", LN + "glider",
                LN + "crimson_walker"])
    # --- Alex's Mobs Continued: звери и хищники ---
    AM = "alexsmobs:"
    k("am_predators", S, [AM + "bear_fur", AM + "bear_dust", AM + "crocodile_scute", AM + "crocodile_chestplate", AM + "rattlesnake_rattle",
                          AM + "komodo_spit", AM + "komodo_spit_bottle", AM + "shed_snake_skin", AM + "dropbear_claw"], MOB,
      ("Хищники дальних земель", "Медведь, тигр, анаконда, крокодил. Они не злые, они голодные. Издалека на них смотреть приятнее.",
       "В высокой траве что-то крупное смотрит на тебя."),
      ("Predators of Far Lands", "Bear, tiger, anaconda, crocodile. They are not evil, they are hungry. They look nicer from a distance.",
       "Something big in the tall grass is watching you."),
      entities=[AM + "grizzly_bear", AM + "tiger", AM + "komodo_dragon", AM + "rattlesnake", AM + "anaconda", AM + "crocodile", AM + "caiman",
                AM + "snow_leopard", AM + "gorilla", AM + "rhinoceros", AM + "tasmanian_devil", AM + "dropbear", AM + "froststalker"])
    k("am_sea", S, [AM + "shark_tooth", AM + "serrated_shark_tooth", AM + "shark_tooth_arrow", AM + "ambergris", AM + "cachalot_whale_tooth",
                    AM + "lost_tentacle", AM + "squid_grapple", AM + "skelewag_sword", AM + "echolocator"], MOB,
      ("Хищники моря", "Акула, косатка, кашалот, гигантский кальмар. В море ты не хозяин, а гость, и гостя заметили.",
       "Над водой мелькнул плавник."),
      ("Sea Hunters", "Shark, orca, sperm whale, giant squid. At sea you are not the master but a guest, and the guest has been noticed.",
       "A fin flashed above the water."),
      entities=[AM + "hammerhead_shark", AM + "frilled_shark", AM + "orca", AM + "giant_squid", AM + "cachalot_whale", AM + "mantis_shrimp",
                AM + "alligator_snapping_turtle", AM + "skelewag"])
    k("am_caves", S, [AM + "centipede_leg", AM + "centipede_leggings", AM + "cockroach_wing", AM + "cockroach_ootheca", AM + "skreecher_soul",
                      AM + "elastic_tendon", AM + "tendon_whip", AM + "ghostly_pickaxe", AM + "sculk_boomer"], MOB,
      ("Твари подземелий", "У пещер своя жизнь: сороконожка длиннее тебя, мёртвый шахтёр всё копает, а шея Мурмура достанет и из-за угла.",
       "В темноте кто-то ползёт на сотне ног."),
      ("Cave Horrors", "Caves have a life of their own: a centipede longer than you, a dead miner still digging, and a Murmur whose neck reaches around corners.",
       "Something crawls in the dark on a hundred legs."),
      entities=[AM + "centipede_head", AM + "cockroach", AM + "underminer", AM + "murmur", AM + "skreecher"])
    k("am_nether", S, [AM + "blood_sac", AM + "mosquito_proboscis", AM + "blood_sprayer", AM + "soul_heart", AM + "straddlite",
                       AM + "straddlite_block", AM + "straddle_helmet", AM + "straddle_saddle", AM + "bone_serpent_tooth",
                       AM + "warped_muscle", AM + "warped_mixture", AM + "hemolymph_sac", AM + "hemolymph_blaster"], MOB,
      ("Звери Незера", "Комар размером с собаку, костяной змей, левиафан, который купается в лаве. Всё живое здесь привыкло к огню.",
       "Над лавой звенит огромный комар."),
      ("Nether Beasts", "A mosquito the size of a dog, a bone serpent, a leviathan bathing in lava. Everything alive here is used to fire.",
       "A huge mosquito whines above the lava."),
      entities=[AM + "crimson_mosquito", AM + "warped_mosco", AM + "soul_vulture", AM + "straddler", AM + "stradpole", AM + "laviathan",
                AM + "bone_serpent", AM + "warped_toad", AM + "tusklin"])
    k("am_sky", S, [AM + "guster_eye", AM + "gustmaker", AM + "pocket_sand", AM + "tarantula_hawk_wing",
                    AM + "farseer_arm", AM + "falconry_glove", AM + "falconry_hood"], MOB,
      ("Ветра и небо", "Вихрь поднимает песок и тебя вместе с ним, орла можно приучить к перчатке. А Провидец пришёл не отсюда.",
       "Песок вдруг закрутился столбом и пошёл на тебя."),
      ("Winds and Sky", "The whirlwind lifts the sand and you with it, and an eagle can be taught to take the glove. As for the Farseer, it is not from here.",
       "The sand suddenly twisted into a pillar and came at you."),
      entities=[AM + "guster", AM + "tarantula_hawk", AM + "bald_eagle", AM + "farseer"])
    k("am_animals", S, [AM + "moose_antler", AM + "moose_ribs", AM + "cooked_moose_ribs", AM + "bison_fur", AM + "kangaroo_meat",
                        AM + "cooked_kangaroo_meat", AM + "kangaroo_hide", AM + "emu_egg", AM + "emu_feather", AM + "banana",
                        AM + "gazelle_horn", AM + "roadrunner_feather", AM + "lobster_tail", AM + "cooked_lobster_tail",
                        AM + "raw_catfish", AM + "cooked_catfish", AM + "animal_dictionary"],
      [{"type": "look"}, {"type": "pickup"}],
      ("Звери дальних земель", "Лось, слон, кенгуру, эму, и это только те, кто не спрятался. Словарь зверей расскажет о каждом.",
       "Это не корова. Что это за зверь?"),
      ("Animals of Far Lands", "Moose, elephant, kangaroo, emu, and those are only the ones that did not hide. The animal dictionary tells about each.",
       "That is not a cow. What animal is it?"),
      entities=[AM + "moose", AM + "bison", AM + "elephant", AM + "kangaroo", AM + "emu", AM + "gazelle", AM + "capuchin_monkey",
                AM + "gelada_monkey", AM + "raccoon", AM + "seal", AM + "lobster", AM + "catfish", AM + "roadrunner"])
    # --- Copper Overthrow: медная мастерская ---
    CO = "copperoverthrow:"
    k("co_gear", S, [CO + "copper_exoskeleton", CO + "copper_stepper_boots", CO + "copper_stepper_leggings", CO + "copper_glowing_goggles",
                     CO + "crash_helmet", CO + "bee_catcher"]
      + [CO + "copper_hammer", CO + "copper_chisel", CO + "copper_crowbar", CO + "copper_handsaw", CO + "copper_trowel",
                      CO + "copper_double_pickaxes", CO + "copper_long_ruler", CO + "copper_sextant", CO + "copper_fill_bucket",
                      CO + "copper_nugget"]
      + [CO + "*"],
      recipe("copperoverthrow:copper_chisel") + take("copperoverthrow:copper_chisel", "copperoverthrow:copper_exoskeleton") + [{"type": "look_player"}],
      ("Медная мастерская", "Зубило, молоток, ножовка, цепи, фонари: мастерская целиком из меди. А надень экзоскелет, и ты тоже немного механизм.",
       "Меди целый сундук, а в руках всё ещё камень."),
      ("Copper Workshop", "Chisel, hammer, handsaw, chains, lanterns: a whole workshop made of copper. Put on the exoskeleton, and you are a bit of a machine too.",
       "A whole chest of copper, and still stone in your hands."))
    # ===== моды уюта Батыра (17.12, задача 22 п. 4): еда, вино, праздники, зима =====
    k("vinery", S, ["vinery:*"],
      [{"type": "pickup"}, {"type": "look_player"}],
      ("Виноделие", "Дикий виноград, лозы на шпалерах, давильня и бочки. Вино зреет, пока вы заняты другим.",
       "У дороги растёт кислый виноград. Что, если дать ему постоять?"),
      ("Winemaking", "Wild grapes, vines on trellises, a press and barrels. The wine ripens while you are busy with other things.",
       "Sour grapes grow by the road. What if you let them sit?"),
      exclude=("vinery:chorus_wine",))
    k("vinery_chorus", "samosoznanie", ["vinery:chorus_wine"], CRAFT,
      ("Вино из хоруса", "Плоды Края в бочке: вино, от которого шаг уводит в сторону.", "Хорус тоже можно забродить?"),
      ("Chorus Wine", "Fruit of the End in a barrel: a wine that makes your step slip aside.", "Can chorus ferment too?"))
    k("herbal_brews", S, ["herbalbrews:*"],
      recipe("herbalbrews:tea_kettle") + [{"type": "look_player"}, {"type": "pickup"}],
      ("Травяные отвары", "Чай, кофе, настои. Травы сушат, заваривают и пьют не спеша: у каждой своё действие.",
       "В поле растут травы с сильным запахом. Их можно заварить?"),
      ("Herbal Brews", "Tea, coffee, infusions. Herbs are dried, brewed and drunk slowly: each has its own effect.",
       "Herbs with a strong smell grow in the field. Can they be brewed?"))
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
      + [LS + "*_horse_armor", LS + "*saddle*"]
      + ["supplementaries:cage"],
      recipe("dragnlivestock:spindle", "dragnlivestock:vara") + [{"type": "look_player"}],
      ("Скотный двор", "Под лупой видно, чем одна корова лучше другой. Малого зверя унесёшь в клетке, коню подберёшь броню по росту.",
       "Одна корова даёт больше молока, другая быстрее растёт. Как их различить?"),
      ("Livestock Yard", "Under a magnifying glass you see why one cow is better than another. Carry a small animal in a crate, fit a horse with armor.",
       "One cow gives more milk, another grows faster. How do you tell them apart?"),
      exclude=(LS + "*netherite_horse_armor",))
    # ===== магия: учит только староста деревни (задача 24) — ни рецепт, ни страница, ни кристалл =====
    k("druzhba_eto_magiya", S, ["glyphcast:spell_tome"], g.ELDER,
      ("Дружба — это магия", "Знаки, нарисованные в воздухе, отзываются тому, кому доверяют. Рука сама находит линию, а книга подскажет остальное.",
       "Староста деревни фелинов что-то знает об огнях в воздухе. Сначала помоги его деревне."),
      ("Friendship Is Magic", "Signs drawn in the air answer those who are trusted. The hand finds the line by itself, and the book will tell you the rest.",
       "The elder of the Felyne village knows something about the lights in the air. Help his village first."))
