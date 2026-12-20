# Стадия 3 «Самосознание»: Create до латуни (андезит, медь, цинк), его простые дополнения и позднее ванильное —
# незерит, Энд, маяк (решение открыто: Батыр может перенести их на стадию 2). Латунь, горелка ифрита, паровой
# двигатель — стадия 4: испытание этой стадии — 20 стержней ифрита (заметка «03 Этап 1 — Земля»).
import sys

g = sys.modules["__main__"]
CRAFT, BLOCK, FIND, ANY, MOB = g.CRAFT, g.BLOCK, g.FIND, g.ANY, g.MOB
LOOK = [{"type": "look"}]
COLORS = ["white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray", "light_gray", "cyan", "purple",
          "blue", "brown", "green", "red", "black"]


def recipe(*ids):  # узнаётся по ингредиентам именно этих рецептов — ключ группы, а не любая мелочь из неё
    return [{"type": "ingredients", "recipe": r} for r in ids]


def take(*ids):  # подобрать именно эти предметы
    return [{"type": "pickup", "item": i} for i in ids]


def build(b, S):
    k = b.k
    # ===== Create: основа =====
    k("andesite_alloy", S, ["create:andesite_alloy", "create:andesite_alloy_block", "create:andesite_casing", "create:copper_casing"],
      recipe("create:crafting/materials/andesite_alloy", "create:mixing/andesite_alloy")
      + [{"type": "look_player"}],
      ("Андезитовый сплав", "Андезит, скреплённый железом или цинком, — материал первых механизмов. Им же обшивают дерево: выходит корпус для машин.",
       "Серый андезит и немного металла. Что, если смешать?"),
      ("Andesite Alloy", "Andesite bound with iron or zinc is the material of the first machines. Plate wood with it and you get a casing.",
       "Grey andesite and a little metal. What if you mix them?"))
    k("shafts_and_cogs", S, ["create:shaft", "create:cogwheel", "create:large_cogwheel", "create:hand_crank", "create:*_valve_handle", "create_connected:crank_wheel",
        "create_connected:large_crank_wheel", "dndesires:cog_crank", "dndesires:large_cog_crank", "bits_n_bobs:small_flanged_cogwheel",
        "bits_n_bobs:large_flanged_cogwheel"],
      recipe("create:crafting/kinetics/shaft", "create:cutting/andesite_alloy")
      + [{"type": "look_player"}],
      ("Валы и шестерни", "Вал несёт вращение по прямой, шестерня — в сторону, большая и малая меняют скорость. Нет реки и ветра — крути ворот сам.",
       "Колесо крутится. Как донести это вращение до другой стены?"),
      ("Shafts and Cogs", "A shaft carries rotation straight, a cog passes it sideways, large and small change the speed. No river, no wind? Turn the crank yourself.",
       "The wheel turns. How do you bring that turning to the other wall?"))
    k("water_wheel", S, ["create:water_wheel", "create:large_water_wheel"],
      recipe("create:crafting/kinetics/water_wheel")
      + [{"type": "look"}],
      ("Водяное колесо", "Течение крутит колесо — первая сила, которая работает без тебя.", "Река течёт сама. Нельзя ли заставить её работать?"),
      ("Water Wheel", "The current turns the wheel — the first power that works without you.", "The river flows by itself. Can it be made to work?"))
    k("windmill", S, ["create:windmill_bearing", "create:sail_frame", "create:white_sail", "create:*_sail"],
      recipe("create:crafting/kinetics/windmill_bearing")
      + [{"type": "look"}],
      ("Ветряк", "Паруса на подшипнике ловят ветер: чем больше парусов, тем больше силы.", "Ветер гнёт деревья. Можно ли взять его силу?"),
      ("Windmill", "Sails on a bearing catch the wind: the more sails, the more power.", "The wind bends the trees. Can you take its strength?"))
    k("gearbox", S, ["create:gearbox", "create:vertical_gearbox", "create:clutch", "create:gearshift", "create:encased_chain_drive", "create_connected:brake",
        "create_connected:centrifugal_clutch", "create_connected:freewheel_clutch", "create_connected:inverted_clutch",
        "create_connected:inverted_gearshift", "create_connected:shear_pin", "create_connected:cross_connector",
        "create_connected:encased_chain_cogwheel", "create_connected:parallel_gearbox", "create_connected:vertical_parallel_gearbox",
        "create_connected:six_way_gearbox", "create_connected:vertical_six_way_gearbox", "dndesires:inverse_gearshift"],
      recipe("create:crafting/kinetics/gearbox", "create:crafting/kinetics/clutch", "create:crafting/kinetics/encased_chain_drive",
             "create:crafting/kinetics/encased_chain_drive_from_zinc")
      + [{"type": "look_player"}],
      ("Коробка передач", "Повернуть вращение за угол, разомкнуть, обратить, раздать на шесть сторон: муфты, переключатели, цепи.",
       "Вращение нужно в трёх местах сразу и в разные стороны."),
      ("Gearbox", "Turn rotation round a corner, disconnect it, reverse it, send it six ways: clutches, gearshifts, chains.",
       "You need rotation in three places at once and in different directions."))
    k("engineering_tools", S, ["create:goggles", "create:wrench", "create:speedometer", "create:stressometer", "dndesires:multimeter"],
      recipe("create:crafting/kinetics/goggles", "create:crafting/kinetics/wrench")
      + [{"type": "look_player"}],
      ("Очки и ключ инженера", "Очки показывают нагрузку и скорость, ключ крутит и разбирает механизмы.",
       "Почему механизм встал? Увидеть бы, что у него внутри."),
      ("Engineer's Goggles and Wrench", "Goggles show stress and speed, the wrench turns and takes machines apart.",
       "Why did the machine stop? If only you could see inside it."))
    k("zinc", S, ["create:zinc_ingot", "create:zinc_nugget", "create:zinc_block", "create:raw_zinc", "create:raw_zinc_block",
                  "create:zinc_ore", "create:deepslate_zinc_ore"],
      take("create:raw_zinc", "create:zinc_ingot", "create:zinc_ore", "create:deepslate_zinc_ore"),
      ("Цинк", "Голубоватый металл из глубины. Без него нет латуни.", "Под камнем блеснула голубоватая руда."),
      ("Zinc", "A bluish metal from the depths. No brass without it.", "A bluish ore glinted under the stone."))
    # ===== Create: переработка =====
    k("millstone", S, ["create:millstone", "create:wheat_flour", "create:dough"],
      recipe("create:crafting/kinetics/millstone")
      + [{"type": "look"}],
      ("Жернов", "Мелет зерно в муку, гравий — в кремень, цветы — в краску. Мука с водой — уже тесто.",
       "Растереть бы зерно не руками."),
      ("Millstone", "Grinds grain into flour, gravel into flint, flowers into dye. Flour with water is already dough.",
       "If only you could grind grain without your hands."))
    k("press_and_basin", S, ["create:mechanical_press", "create:basin", "create:iron_sheet", "create:copper_sheet", "create:golden_sheet",
                             "dndesires:hydraulic_press"],
      recipe("create:crafting/kinetics/mechanical_press")
      + [{"type": "look"}],
      ("Пресс и чаша", "Пресс раскатывает слитки в листы, а над чашей сжимает и спекает.", "Нужна тонкая пластина, а молота нет."),
      ("Press and Basin", "The press rolls ingots into sheets, and over a basin it compacts and bakes.", "You need a thin plate and have no hammer."))
    k("mixer", S, ["create:mechanical_mixer", "dndesires:gold_whisk"],
      recipe("create:crafting/kinetics/mechanical_mixer")
      + [{"type": "look"}],
      ("Смеситель", "Мешает в чаше: тесто, сплавы, краски, бетон.", "В чаше лежит всё нужное. Кто будет мешать?"),
      ("Mixer", "It stirs the basin: dough, alloys, paints, concrete.", "Everything needed is in the basin. Who will stir?"))
    k("encased_fan", S, ["create:encased_fan", "dndesires:industrial_fan", "dndesires:*_sail"],
      recipe("create:crafting/kinetics/encased_fan")
      + [{"type": "look"}],
      ("Вентилятор", "Поток воздуха через воду промывает, через огонь коптит и плавит, через лаву — сжигает.",
       "Ветер несёт дым костра. А если направить его?"),
      ("Encased Fan", "Air through water washes, through fire smokes and smelts, through lava — burns.",
       "The wind carries the campfire's smoke. What if you aim it?"),
      exclude=["dndesires:seething_sail"])
    k("mechanical_saw", S, ["create:mechanical_saw", "dndesires:handheld_saw"],
      recipe("create:crafting/kinetics/mechanical_saw")
      + [{"type": "look"}],
      ("Механическая пила", "Пилит брёвна на доски, валит деревья перед собой.", "Рубить лес топором долго."),
      ("Mechanical Saw", "It cuts logs into planks and fells trees ahead of it.", "Chopping a forest with an axe takes long."))
    k("mechanical_drill", S, ["create:mechanical_drill"],
      recipe("create:crafting/kinetics/mechanical_drill")
      + [{"type": "look"}],
      ("Механический бур", "Вращается — и камень перед ним крошится сам.", "Кирка устаёт раньше руки."),
      ("Mechanical Drill", "It spins, and the stone before it crumbles by itself.", "The pickaxe tires before the hand does."))
    k("farm_machines", S, ["create:mechanical_harvester", "create:mechanical_plough", "sliceanddice:slicer", "sliceanddice:sprinkler",
                           "create:tree_fertilizer"],
      recipe("create:crafting/kinetics/mechanical_harvester", "create:crafting/kinetics/mechanical_plough")
      + [{"type": "look"}],
      ("Машины для поля", "Жатка собирает урожай, плуг вспахивает, разбрызгиватель поливает, нарезчик режет на кухне.",
       "Поле огромное, а рук две."),
      ("Field Machines", "The harvester reaps, the plough tills, the sprinkler waters, the slicer cuts in the kitchen.",
       "The field is huge and you have two hands."))
    # ===== Create: движение =====
    k("belts", S, ["create:belt_connector", "create:andesite_funnel", "create:andesite_tunnel", "create:chute", "create:depot",
                   "create:weighted_ejector", "create:chain_conveyor"],
      recipe("create:crafting/logistics/andesite_funnel", "create:crafting/kinetics/chute")
      + [{"type": "look"}],
      ("Ленты и воронки", "Лента везёт, воронка снимает и кладёт, жёлоб опускает, катапульта бросает.",
       "Таскать камень из шахты в печь надоело."),
      ("Belts and Funnels", "A belt carries, a funnel takes and puts, a chute lowers, an ejector throws.",
       "You are tired of hauling stone from the mine to the furnace."))
    k("bearings_and_pistons", S, ["create:mechanical_bearing", "create:mechanical_piston", "create:sticky_mechanical_piston", "create:piston_extension_pole",
        "create:linear_chassis", "create:secondary_linear_chassis", "create:radial_chassis", "create:super_glue", "create:sticker",
        "creatorsword:supreme_glue"],
      recipe("create:crafting/kinetics/mechanical_bearing", "create:crafting/kinetics/super_glue")
      + [{"type": "look"}],
      ("Подшипник, поршень и клей", "Клей и рама собирают блоки в одно целое, подшипник его поворачивает, поршень двигает: двери, мосты, мельницы.",
       "Стену можно сдвинуть, если очень захотеть."),
      ("Bearing, Piston and Glue", "Glue and chassis join blocks into one, a bearing turns it, a piston moves it: doors, bridges, mills.",
       "A wall can be moved if you really want to."))
    k("pulleys_and_gantries", S, ["create:rope_pulley", "create:gantry_carriage", "create:gantry_shaft", "bits_n_bobs:chain_pulley",
                                  "bits_n_bobs:cogwheel_chain_carriage"],
      recipe("create:crafting/kinetics/rope_pulley", "create:crafting/kinetics/gantry_shaft")
      + [{"type": "look"}],
      ("Ворот на канате и портал", "Канат опускает постройку в шахту, портальный кран носит её вдоль вала.",
       "Шахта глубокая. Как опустить в неё целую площадку?"),
      ("Rope Pulley and Gantry", "A rope lowers a structure down a shaft, a gantry carries it along a rail.",
       "The shaft is deep. How do you lower a whole platform into it?"))
    k("minecart_contraptions", S, ["create:cart_assembler", "create:minecart_coupling", "create:portable_storage_interface", "create:portable_fluid_interface"],
      recipe("create:crafting/kinetics/cart_assembler", "create:crafting/kinetics/portable_storage_interface")
      + [{"type": "look"}],
      ("Механизмы на колёсах", "Сборщик ставит постройку на вагонетку, сцепка связывает вагоны, переносной интерфейс разгружает их на ходу.",
       "Бур уехал, а сундук на нём полон."),
      ("Machines on Wheels", "An assembler puts a build on a minecart, a coupling links carts, a portable interface unloads them on the go.",
       "The drill rolled away, and its chest is full."))
    # ===== Create: жидкости =====
    k("pipes_and_pumps", S, ["create:fluid_pipe", "create:mechanical_pump", "create:fluid_valve", "dndesires:fluid_gauge", "dndesires:fluid_hatch",
        "create_dragons_plus:fluid_hatch"],
      recipe("create:crafting/kinetics/fluid_pipe", "create:crafting/kinetics/fluid_pipe_vertical")
      + [{"type": "look"}],
      ("Трубы и насос", "Насос гонит воду, лаву и мёд по трубам куда надо.", "Вёдрами всю лаву не перетаскать."),
      ("Pipes and Pump", "A pump drives water, lava and honey through pipes wherever needed.", "You cannot carry all the lava in buckets."))
    k("fluid_tanks", S, ["create:fluid_tank", "create:item_drain", "create:spout", "create:hose_pulley", "create:nozzle", "create_connected:fluid_vessel",
        "create_dragons_plus:fragile_fluid_tank"],
      recipe("create:crafting/kinetics/fluid_tank", "create:crafting/kinetics/spout")
      + [{"type": "look"}],
      ("Цистерна, слив и дозатор", "Бак хранит жидкость, слив выливает её из вёдер, дозатор наливает в бутылки и на детали.",
       "Жидкость есть, а налить её некуда."),
      ("Tank, Drain and Spout", "A tank stores fluid, a drain empties buckets, a spout fills bottles and parts.",
       "You have fluid and nowhere to pour it."))
    # ===== Create: красный камень и упаковка =====
    k("create_redstone", S, ["create:redstone_link", "create:analog_lever", "create:powered_latch", "create:powered_toggle_latch", "create:redstone_contact",
        "create:rose_quartz", "create:polished_rose_quartz", "create_connected:linked_transmitter", "extra_gauges:integer_selector",
        "extra_gauges:linked_button", "extra_gauges:linked_lever", "extra_gauges:redstone_port", "extra_gauges:rose_quartz_port"],
      recipe("create:crafting/logistics/redstone_link", "create:crafting/kinetics/analog_lever", "create:crafting/logistics/redstone_contact")
      + [{"type": "look"}],
      ("Сигнал без проводов", "Розовый кварц ловит красную пыль, и сигнал летит по воздуху. А ещё рычаг с силой от 0 до 15, защёлки и контакты.",
       "Провести красную пыль через всю базу?"),
      ("Signal Without Wires", "Rose quartz holds red dust, and a signal flies through the air. There is also a lever with strength from 0 to 15, latches and contacts.",
       "Run red dust across the whole base?"))
    k("packaging", S, ["create:packager", "create:package_frogport", "create:stock_link", "create:stock_ticker", "create:redstone_requester", "create:repackager",
        "create:cardboard", "create:cardboard_block", "create:bound_cardboard_block", "create:package_filter", "create:shopping_list",
        "create:cardboard_helmet", "create:cardboard_chestplate", "create:cardboard_leggings", "create:cardboard_boots", "create:cardboard_sword",
        "create:*_postbox"],
      recipe("create:pressing/cardboard")
      + [{"type": "look"}],
      ("Посылки", "Растения с водой смеситель месит в кашу, пресс делает из неё картон. Упаковщик собирает коробку, лягушка-почтальон носит её по цепи, табло заказывает.",
       "Вещи нужны на другом конце базы. Упаковать бы и отправить."),
      ("Packages", "A mixer turns plants and water into pulp, a press makes it cardboard. A packager fills the box, a frogport carries it along a chain, a ticker places orders.",
       "You need things at the other end of the base. Pack and send them?"))
    k("item_vault", S, ["create:item_vault", "create:item_hatch", "create_connected:item_silo"],
      recipe("create:crafting/kinetics/item_vault", "create_sa:vault_recipe")
      + [{"type": "look"}],
      ("Хранилище", "Огромный металлический склад: растёт, если поставить блоки рядом.", "Сундуков уже не хватает на всё."),
      ("Item Vault", "A huge metal store that grows when you place blocks next to it.", "Chests are no longer enough for everything."))
    k("schematics", S, ["create:schematic_table", "create:schematicannon", "create:empty_schematic", "create:schematic_and_quill",
                        "create:schematic", "create:clipboard", "create:crafting_blueprint"],
      recipe("create:crafting/appliances/clipboard")
      + [{"type": "look"}],
      ("Чертежи", "Запиши постройку пером, загрузи в пушку — она построит её из твоих блоков.",
       "Построил один дом. А если нужен второй такой же?"),
      ("Schematics", "Record a build with a quill, load it into the cannon, and it builds it from your blocks.",
       "You built one house. What if you need another just like it?"))
    # ===== Create: снаряжение и быт =====
    k("diving_gear", S, ["create:copper_backtank", "create:copper_diving_helmet", "create:copper_diving_boots"],
      recipe("create:crafting/appliances/copper_backtank")
      + take("create:copper_backtank")
      + [{"type": "look_player"}],
      ("Водолазный костюм", "Медный баллон с воздухом, шлем и тяжёлые ботинки: долго под водой.",
       "Под водой воздух кончается слишком быстро."),
      ("Diving Gear", "A copper air tank, a helmet and heavy boots: a long time underwater.", "Underwater the air runs out too fast."))
    k("toolbox", S, ["create:*_toolbox"],
      recipe("create:crafting/curiosities/brown_toolbox")
      + [{"type": "look"}],
      ("Ящик с инструментами", "Носит инструменты для всей мастерской и сам подаёт нужное в руку, пока стоит рядом.",
       "Инструменты разбросаны по мастерской."),
      ("Toolbox", "Carries tools for the whole workshop and hands you the right one while it stands nearby.",
       "Tools are scattered all over the workshop."))
    # шоколад, чай строителя и кондитерская — смешивание с нагревом (горелка ифрита): стадия 4
    k("liquid_xp", S, ["create_enchantment_industry:mechanical_grindstone", "create_enchantment_industry:grindstone_drain",
        "create_enchantment_industry:enchanting_template", "create_enchantment_industry:experience_hatch",
        "create_enchantment_industry:experience_lantern", "create_enchantment_industry:experience_bucket", "create:experience_nugget",
        "create:experience_block"],
      recipe("create_enchantment_industry:crafting/mechanical_grindstone")
      + [{"type": "look"}],
      ("Жидкий опыт", "Точильный камень снимает чары с вещей и даёт опыт, который можно налить в бак.",
       "Старые чары пропадают зря. Нельзя ли их собрать?"),
      ("Liquid Experience", "A grindstone strips enchantments and gives experience you can pour into a tank.",
       "Old enchantments go to waste. Can they be collected?"))
    k("rubber", S, ["rubberworks:*"],
      recipe("rubberworks:crafting/sapper", "rubberworks:crafting/compressor")
      + take("rubberworks:rubber")
      + [{"type": "look"}],
      ("Резина", "Надрежь дерево: потечёт смола, а из неё под прессом выходит резина. Она нужна лентам, воронкам и дозатору.",
       "Из надреза на стволе течёт что-то липкое."),
      ("Rubber", "Cut a tree and resin will flow, and a press turns it into rubber. Belts, funnels and spouts need it.",
       "Something sticky is oozing from a cut in the trunk."))
    k("potato_weapons", S, ["creatorsword:cogwheel_shield", "creatorsword:capture_box", "creatorsword:frogport_grapple"],
      [{"type": "ingredients"}, {"type": "look_player"}],
      ("Оружие инженера", "Щит из шестерни, крюк-кошка из лягушки-почтальона, коробка-ловушка.",
       "Детали машин лежат повсюду. Нельзя ли ими драться?"),
      ("Engineer's Weapons", "A cogwheel shield, a frogport grapple, a capture box.", "Machine parts lie everywhere. Can you fight with them?"))
    # ===== декор Create =====
    # ===== поздняя ваниль =====
    k("netherite", S, ["ancient_debris", "netherite_scrap", "netherite_ingot", "netherite_block", "netherite_upgrade_smithing_template", "netherite_pickaxe",
        "netherite_axe", "netherite_shovel", "netherite_hoe", "netherite_sword", "netherite_helmet", "netherite_chestplate", "netherite_leggings",
        "netherite_boots", "lodestone", "farmersdelight:netherite_knife", "simplest_paxels:netherite_paxel",
        "sophisticatedbackpacks:netherite_backpack", "constructionwand:netherite_wand", "sophisticatedstorage:netherite_*",
        "sophisticatedstorage:limited_netherite_*", "sophisticatedstorage:*_to_netherite_tier_upgrade", "create:netherite_backtank",
        "create:netherite_diving_helmet", "create:netherite_diving_boots"],
      take("minecraft:ancient_debris", "minecraft:netherite_scrap", "minecraft:netherite_ingot"),
      ("Незерит", "Древние обломки из Незера: прочнее алмаза и не горят в лаве. Из них — броня, инструмент, рюкзак и костюм, в котором ныряют в лаву.",
       "Что-то в глубине Незера не плавится даже в лаве."),
      ("Netherite", "Ancient debris from the Nether: tougher than diamond and safe in lava. It makes armor, tools, a backpack and a suit for diving into lava.",
       "Something deep in the Nether does not melt even in lava."))
    k("end_portal", S, ["ender_eye"], ANY,
      ("Око Края", "Жемчужина и огненный порошок: глаз летит к крепости, где спит портал.", "Жемчужина тянется куда-то. Куда?"),
      ("Eye of Ender", "A pearl and blaze powder: the eye flies to the stronghold where the portal sleeps.", "The pearl pulls somewhere. Where?"),
      blocks=["end_portal"])
    k("ender_chest", S, ["ender_chest"], BLOCK,
      ("Сундук Края", "Один сундук во всех местах сразу — но у каждого свой.", "Вещи нужны и дома, и в шахте."),
      ("Ender Chest", "One chest in every place at once — but each person has their own.", "You need your things both at home and in the mine."),
      exclude=())
    k("shulker", S, ["shulker_shell", "shulker_box", "*_shulker_box", "sophisticatedstorage:shulker_box", "sophisticatedstorage:*_shulker_box"],
      take("minecraft:shulker_shell")
      + [{"type": "look", "entity": "minecraft:shulker"}],
      ("Шалкер", "Прячется в панцире и бьёт снарядом, от которого взлетаешь. Из панциря — ящик, который хранит вещи и после разлома.",
       "В городе Края коробка открылась и выстрелила."),
      ("Shulker", "It hides in its shell and shoots a bolt that lifts you up. The shell makes a box that keeps things even when broken.",
       "In the End city a box opened and fired."),
      entities=["shulker"],
      exclude=("sophisticatedstorage:netherite_shulker_box",))
    k("elytra", S, ["elytra"],
      take("minecraft:elytra"),
      ("Элитры", "Крылья из корабля Края: прыгнуть с высоты и лететь. С фейерверком — дальше.", "В городе Края висит корабль. Что в нём?"),
      ("Elytra", "Wings from an End ship: jump from a height and glide. With fireworks — farther.", "A ship hangs by the End city. What is in it?"))
    k("ender_dragon", S, ["dragon_breath", "dragon_head", "dragon_egg", "end_crystal", "create_dragons_plus:dragon_breath_bucket"],
      take("minecraft:dragon_breath", "minecraft:dragon_egg", "minecraft:dragon_head")
      + [{"type": "look"}],
      ("Дракон Края", "Хозяйка Края, которую питают кристаллы на башнях. Её дыхание закупоривают в бутылки.",
       "Над островом кружит огромная тень."),
      ("The Ender Dragon", "The mistress of the End, fed by crystals on the towers. Her breath is bottled.", "A huge shadow circles over the island."),
      entities=["ender_dragon"])
    k("wither", S, ["nether_star"],
      take("minecraft:nether_star")
      + [{"type": "look"}],
      ("Визер", "Три черепа на песке душ будят чудовище, которое ломает всё вокруг. Его звезда горит вечно.",
       "Три чёрных черепа. Что будет, если их сложить?"),
      ("The Wither", "Three skulls on soul sand wake a monster that breaks everything around. Its star burns forever.",
       "Three black skulls. What happens if you put them together?"),
      entities=["wither"])
    k("beacon", S, ["beacon"], BLOCK,
      ("Маяк", "Звезда Незера над пирамидой из металла: сила для всех рядом.", "Звезда Незера ещё светится. Что она может?"),
      ("Beacon", "A Nether star above a metal pyramid: power for everyone nearby.", "The Nether star still glows. What can it do?"))
    k("conduit", S, ["conduit", "heart_of_the_sea"],
      take("minecraft:heart_of_the_sea")
      + [{"type": "look"}],
      ("Морской проводник", "Сердце моря в раковинах: под водой дышится и видится, а стражи слабеют.",
       "В сундуке на дне — сердце, которое бьётся."),
      ("Conduit", "A heart of the sea in shells: underwater you breathe and see, and guardians weaken.",
       "In a chest on the seabed — a heart that beats."),
      entities=["elder_guardian", "guardian"])

    # ===== задача 19: новые моды стадии 3 =====
    # --- Iron's Arms 'n Artifice: порох и пружины ---
    IA = "irons_artifice:"
    k("ia_firearms", S, ["irons_artifice:flintlock", "irons_artifice:musket", "irons_artifice:arquebus", "irons_artifice:blunderbuss",
        "irons_artifice:blackpowder_revolver", "irons_artifice:six_shooter", "irons_artifice:clockwork_rifle", "irons_artifice:bullet",
        "irons_artifice:bullet_box", "irons_artifice:*_modifier"],
      recipe("irons_artifice:flintlock", "irons_artifice:musket", "irons_artifice:blunderbuss")
      + take("irons_artifice:flintlock", "irons_artifice:blunderbuss")
      + [{"type": "look_player"}],
      ("Пороховое оружие", "Кремнёвый пистолет, мушкет, револьверы, заводная винтовка и прицелы к ним. Громко: враги слышат издалека.",
       "Порох взрывается сам. А если запереть его в трубе?"),
      ("Gunpowder Weapons", "A flintlock, a musket, revolvers, a clockwork rifle and scopes for them. Loud: enemies hear it from afar.",
       "Gunpowder explodes by itself. What if you lock it in a pipe?"))
    k("ia_gunslingers", S, [IA + "cowboy_hat", IA + "tricorne"], MOB,
      ("Стрелки", "Иллагер-оружейник и стрелок в шляпе: стреляют первыми.", "Из-за угла хлопнул выстрел. Это не скелет."),
      ("Gunslingers", "An illager gunsmith and a gunslinger in a hat: they shoot first.", "A shot cracked from around the corner. That is no skeleton."),
      entities=[IA + "gunslinger", IA + "illificer"])
    # --- Alex's Mobs: Край ---
    AM = "alexsmobs:"
    k("am_void_worm", S, [AM + "void_worm_beak", AM + "void_worm_eye", AM + "void_worm_mandible", AM + "void_worm_effigy",
                          AM + "dimensional_carver", AM + "shattered_dimensional_carver", AM + "mysterious_worm"], MOB,
      ("Червь пустоты", "Змей длиной в остров: ныряет в порталы и выныривает за спиной. Его клюв режет само пространство.",
       "Под островами Края что-то длинное прорезало пустоту."),
      ("The Void Worm", "A serpent as long as an island: it dives into portals and comes out behind you. Its beak cuts space itself.",
       "Below the End islands something long cut through the void."),
      entities=[AM + "void_worm", AM + "void_portal"])
    k("am_end", S, [AM + "enderiophage_rocket", AM + "ender_residue", AM + "cosmic_cod", AM + "endolocator",
                    AM + "chorus_on_a_stick"], MOB,
      ("Жизнь Края", "Здесь тоже живут: прозрачный скат, космическая треска, космозев. А мимикуб покажет тебе твоё же оружие.",
       "Над островами Края проплыл прозрачный скат."),
      ("Life of the End", "Something lives here too: a see-through ray, cosmic cod, the cosmaw. And the mimicube will show you your own weapon.",
       "A transparent ray swam over the End islands."),
      entities=[AM + "spectre", AM + "enderiophage", AM + "cosmic_cod", AM + "cosmaw", AM + "endergrade", AM + "mimicube"])
    # --- Alex's Caves: пять подземных миров (токсичные пещеры — стадия 4) ---
    AC = "alexscaves:"
    k("ac_magnetic", S, ["alexscaves:galena", "alexscaves:galena_gauntlet", "alexscaves:raw_azure_neodymium", "alexscaves:raw_scarlet_neodymium",
        "alexscaves:azure_neodymium_ingot", "alexscaves:scarlet_neodymium_ingot", "alexscaves:azure_neodymium_node",
        "alexscaves:scarlet_neodymium_node", "alexscaves:azure_magnet", "alexscaves:scarlet_magnet", "alexscaves:magnetic_*",
        "alexscaves:ferrouslime_ball", "alexscaves:notor_gizmo", "alexscaves:quarry", "alexscaves:quarry_smasher", "alexscaves:holocoder",
        "alexscaves:hologram_projector", "alexscaves:heart_of_iron", "alexscaves:resistor_shield", "alexscaves:telecore", "alexscaves:tesla_bulb",
        "alexscaves:seeking_arrow", "alexscaves:polarity_armor_trim_smithing_template"],
      take("alexscaves:raw_azure_neodymium", "alexscaves:raw_scarlet_neodymium", "alexscaves:ferrouslime_ball")
      + [{"type": "look"}],
      ("Магнитные пещеры", "Галенит, неодим двух полюсов и машины, что сами летают на магнитах. Телетор кидается металлом.",
       "Компас здесь крутится без остановки."),
      ("Magnetic Caves", "Galena, neodymium of two poles and machines that fly on magnets. The teletor throws metal.",
       "The compass here spins without stopping."),
      entities=[AC + "teletor", AC + "magnetron", AC + "boundroid", AC + "ferrouslime", AC + "notor"])
    k("ac_primordial", S, ["alexscaves:limestone", "alexscaves:amber", "alexscaves:amber_curiosity", "alexscaves:ambersol", "alexscaves:dinosaur_chop",
        "alexscaves:cooked_dinosaur_chop", "alexscaves:dinosaur_nugget", "alexscaves:limestone_spear", "alexscaves:primitive_club",
        "alexscaves:primordial_*", "alexscaves:extinction_spear", "alexscaves:tough_hide", "alexscaves:heavy_bone", "alexscaves:flytrap",
        "alexscaves:serene_salad", "alexscaves:seething_stew", "alexscaves:*_egg"],
      take("alexscaves:amber", "alexscaves:dinosaur_chop", "alexscaves:tough_hide", "alexscaves:heavy_bone")
      + [{"type": "look"}],
      ("Первобытные пещеры", "Под землёй живут ящеры: травоядные великаны, быстрые хищники и летуны. Янтарь хранит их тайны.",
       "Под землёй светит солнце, а на стене — рисунок огромного зверя."),
      ("Primordial Caves", "Lizards live underground: plant-eating giants, fast predators and fliers. Amber keeps their secrets.",
       "The sun shines underground, and on the wall there is a drawing of a huge beast."),
      entities=[AC + "subterranodon", AC + "vallumraptor", AC + "grottoceratops", AC + "trilocaris", AC + "tremorsaurus", AC + "relicheirus",
                AC + "atlatitan"],
      exclude=["alexscaves:tremorzilla_egg"])
    k("ac_luxtructosaurus", S, [AC + "primal_magma"], MOB,
      ("Люкструктозавр", "Ящер из магмы ростом с башню: топчет, бросает вулканические бомбы. Вокруг него горит камень.",
       "В глубине первобытных пещер дрожит земля, и пахнет лавой."),
      ("Luxtructosaurus", "A magma lizard as tall as a tower: it stomps and throws volcanic bombs. The stone burns around it.",
       "Deep in the primordial caves the ground shakes, and it smells of lava."),
      entities=[AC + "luxtructosaurus", AC + "tephra"])
    k("ac_abyssal", S, ["alexscaves:abyssmarine", "alexscaves:abyssal_altar", "alexscaves:diving_*", "alexscaves:depth_charge", "alexscaves:depth_glass",
        "alexscaves:ink_bomb", "alexscaves:glow_ink_bomb", "alexscaves:mussel", "alexscaves:cooked_mussel", "alexscaves:pearl",
        "alexscaves:lanternfish", "alexscaves:cooked_lanternfish", "alexscaves:tripodfish", "alexscaves:cooked_tripodfish", "alexscaves:submarine",
        "alexscaves:deep_sea_sushi_roll", "alexscaves:ortholance", "alexscaves:magic_conch", "alexscaves:sea_staff", "alexscaves:marine_snow",
        "alexscaves:copper_valve", "alexscaves:drain"],
      take("alexscaves:marine_snow", "alexscaves:pearl", "alexscaves:lanternfish", "alexscaves:tripodfish")
      + [{"type": "look"}],
      ("Бездна", "Под океаном — тёмная пропасть. Там рыбы светят, а глубоководные служат кому-то в глубине.",
       "Дно океана уходит вниз, и туда не доходит свет."),
      ("The Abyssal Chasm", "Under the ocean is a dark chasm. Fish glow there, and the Deep Ones serve something below.",
       "The ocean floor drops away, and no light reaches down there."),
      entities=[AC + "deep_one", AC + "deep_one_knight", AC + "deep_one_mage", AC + "mine_guardian", AC + "lanternfish", AC + "sea_pig",
                AC + "tripodfish", AC + "gossamer_worm"])
    k("ac_hullbreaker", S, [AC + "immortal_embryo"], MOB,
      ("Пожиратель кораблей", "Тварь бездны, что ломает подводные лодки. Свет её только злит.", "В темноте бездны загорелись два огромных глаза."),
      ("The Hullbreaker", "A creature of the abyss that breaks submarines. Light only makes it angry.", "Two huge eyes lit up in the dark of the chasm."),
      entities=[AC + "hullbreaker"])
    k("ac_forlorn", S, ["alexscaves:guanostone", "alexscaves:guano", "alexscaves:dark_tatters", "alexscaves:dreadbow", "alexscaves:burrowing_arrow",
        "alexscaves:desolate_dagger", "alexscaves:pure_darkness", "alexscaves:occult_gem", "alexscaves:forsaken_idol",
        "alexscaves:hood_of_darkness", "alexscaves:cloak_of_darkness", "alexscaves:beholder", "alexscaves:moth_dust", "alexscaves:moth_ball",
        "alexscaves:gazing_pearl", "alexscaves:totem_of_possession", "alexscaves:corrodent_teeth", "alexscaves:vesper_wing",
        "alexscaves:vesper_stew", "alexscaves:shadow_silk"],
      take("alexscaves:guano", "alexscaves:dark_tatters", "alexscaves:moth_dust", "alexscaves:vesper_wing", "alexscaves:corrodent_teeth")
      + [{"type": "look"}],
      ("Забытые пустоты", "Тьма, в которой молятся зелоты, а смотритель вселяется в чужие тела. В самом низу спит Покинутый.",
       "Факел здесь светит вполовину, а из темноты шепчут."),
      ("Forlorn Hollows", "A darkness where zealots pray and the watcher takes over bodies. At the very bottom sleeps the Forsaken.",
       "A torch here shines at half strength, and someone whispers from the dark."),
      entities=[AC + "underzealot", AC + "watcher", AC + "corrodent", AC + "vesper", AC + "gloomoth", AC + "forsaken"])
    k("ac_candy", S, ["alexscaves:block_of_chocolate", "alexscaves:caramel", "alexscaves:caramel_apple", "alexscaves:candy_cane_hook",
        "alexscaves:sharpened_candy_cane", "alexscaves:gummy_ring_*", "alexscaves:gelatin_*", "alexscaves:jelly_bean", "alexscaves:sugar_staff",
        "alexscaves:frostmint_spear", "alexscaves:hot_chocolate_bottle", "alexscaves:purple_soda_bottle", "alexscaves:purple_soda_bottle_rocket",
        "alexscaves:shot_gum", "alexscaves:rainbounce_boots", "alexscaves:sack_of_sating", "alexscaves:licowitch_radiant_essence",
        "alexscaves:confection_oven", "alexscaves:conversion_crucible", "alexscaves:gingerbread_helmet", "alexscaves:gingerbread_chestplate",
        "alexscaves:gingerbread_leggings", "alexscaves:gingerbread_boots", "alexscaves:*ice_cream*"],
      take("alexscaves:caramel", "alexscaves:jelly_bean", "alexscaves:gelatin_blue", "alexscaves:gelatin_green", "alexscaves:gelatin_pink",
           "alexscaves:gelatin_red", "alexscaves:gelatin_yellow")
      + [{"type": "look"}],
      ("Сахарная полость", "Пещера из пряника и карамели. Сладко — пока не встретишь ведьму из лакрицы и мармеладного медведя.",
       "Из трещины в скале пахнет ванилью."),
      ("Candy Cavity", "A cave of gingerbread and caramel. Sweet — until you meet the licowitch and the gummy bear.",
       "A crack in the rock smells of vanilla."),
      entities=[AC + "caniac", AC + "gumbeeper", AC + "candicorn", AC + "gum_worm", AC + "caramel_cube", AC + "gummy_bear", AC + "licowitch",
                AC + "gingerbread_man"])
    # --- Viva Core: малый щит (задача 19) ---
    k("viva_shield", S, ["vivacore:shield_small"], BLOCK,
      ("Щит", "Вал от мельницы, кристалл в корпусе — и над домом встаёт луч до неба. Земля вокруг, от облаков до самого низа, "
       "под защитой: не рвутся блоки, не ползёт грибница, гаснут вражеские стрелы.",
       "Война идёт и к нашему дому. Можно ли его накрыть?"),
      ("Shield", "A shaft from the mill, a crystal in a casing — and a beam rises over the home into the sky. The land around it, "
       "from the clouds to the very bottom, is protected: blocks do not blow up, the mycelium does not creep, enemy arrows go out.",
       "The war is coming to our home too. Can we cover it?"))
    # ===== задача 22, п. 5: драконы (Ice and Fire CE, Dragonworks), Эфир (The Aether, Deep Aether) — стадия 3 =====
    I = "iceandfire:"
    k("iaf_silver", S, ["iceandfire:silver_ingot", "iceandfire:silver_nugget", "iceandfire:raw_silver", "iceandfire:silver_ore", "iceandfire:deepslate_silver_ore",
        "iceandfire:silver_block", "iceandfire:raw_silver_block", "iceandfire:silver_sword", "iceandfire:silver_shovel",
        "iceandfire:silver_pickaxe", "iceandfire:silver_axe", "iceandfire:silver_hoe", "iceandfire:armor_silver_metal_*",
        "iceandfire:sapphire_gem", "iceandfire:sapphire_ore", "iceandfire:sapphire_block"],
      take("iceandfire:raw_silver", "iceandfire:silver_ore", "iceandfire:deepslate_silver_ore", "iceandfire:silver_ingot", "iceandfire:sapphire_gem"),
      ("Серебро и сапфир", "Серебро светлое и мягкое, но нежить боится его клинка. Синий сапфир растёт в холодных горах, рядом с ледяными драконами.",
       "В камне блестит не железо и не золото. Что это?"),
      ("Silver and Sapphire", "Silver is pale and soft, yet the undead fear its blade. Blue sapphire grows in cold mountains, close to ice dragons.",
       "Something in the stone glints, neither iron nor gold. What is it?"))
    k("iaf_bestiary", S, ["iceandfire:bestiary", "iceandfire:manuscript", "iceandfire:lectern", "iceandfire:dragon_seeker", "iceandfire:epic_dragon_seeker",
        "iceandfire:legendary_dragon_seeker", "iceandfire:godly_dragon_seeker"],
      take("iceandfire:manuscript", "iceandfire:bestiary"),
      ("Бестиарий", "Книга о чудовищах старого мира: где живут, чем опасны, чем их взять. Страницы добавляются рукописями.",
       "Кто-то уже встречал этих тварей и записал. Где эти записи?"),
      ("Bestiary", "A book of the old world's monsters: where they live, how they hurt, how to take them. Manuscripts add pages.",
       "Someone has met these creatures before and wrote it down. Where are those notes?"))
    k("iaf_dragons", S, ["iceandfire:dragonscales_*", "iceandfire:dragonbone", "iceandfire:dragon_skull_*", "iceandfire:*_dragon_flesh", "iceandfire:*_dragon_heart",
        "iceandfire:*_dragon_blood", "iceandfire:dragonegg_*", "iceandfire:dragon_horn"],
      [{"type": "pickup"}, {"type": "look"}],
      ("Драконы", "Огненные, ледяные и грозовые. Старый дракон сжигает лес за минуту и не помещается под крышу. "
       "Его чешуя, кости и кровь — лучший материал на свете, если выживешь.",
       "Тень над холмами больше любого облака. Что это летит?"),
      ("Dragons", "Fire, ice and lightning. An old dragon burns a forest in a minute and does not fit under a roof. "
       "Its scales, bones and blood are the finest material in the world — if you live.",
       "A shadow over the hills, bigger than any cloud. What is flying there?"),
      entities=[I + "fire_dragon", I + "ice_dragon", I + "lightning_dragon"])
    k("iaf_scale_armor", S, [I + "armor_red_*", I + "armor_green_*", I + "armor_bronze_*", I + "armor_gray_*", I + "armor_blue_*",
                             I + "armor_white_*", I + "armor_sapphire_*", I + "armor_silver_*", I + "armor_electric_*",
                             I + "armor_amethyst_*", I + "armor_copper_*", I + "armor_black_*", I + "dragonscale_*"], CRAFT,
      ("Чешуйчатая броня", "Доспех из драконьей чешуи держит удар не хуже алмаза и не горит в огне своего дракона.",
       "Чешуя выдержала пламя. Выдержит ли она меч?"),
      ("Scale Armor", "Armour of dragon scales holds a blow as well as diamond and does not burn in its own dragon's fire.",
       "The scales survived the flame. Will they survive a sword?"),
      exclude=(I + "armor_silver_metal_*", I + "armor_copper_metal_*"))
    k("iaf_dragonbone", S, ["iceandfire:dragonbone_*"],
      recipe("iceandfire:dragonbone_sword", "iceandfire:dragonbone_bow", "iceandfire:dragonbone_pickaxe")
      + [{"type": "look_player"}],
      ("Драконья кость", "Кость легче железа и прочнее его. Из неё — меч, лук и стрелы; меч, закалённый в крови, несёт стихию дракона.",
       "От дракона остался скелет. Неужели пропадёт?"),
      ("Dragonbone", "Bone lighter than iron and stronger. A sword, a bow and arrows; a sword tempered in blood carries the dragon's element.",
       "The dragon left a skeleton. Will it go to waste?"))
    k("iaf_dragon_taming", S, ["iceandfire:dragon_meal", "iceandfire:sickly_dragon_meal", "iceandfire:dragon_stick", "iceandfire:dragon_flute", "iceandfire:summoning_crystal_*",
        "iceandfire:dragonarmor_iron_*", "iceandfire:dragonarmor_copper_*", "iceandfire:dragonarmor_silver_*", "iceandfire:dragonarmor_gold_*",
        "iceandfire:dragonarmor_diamond_*", "iceandfire:dragonarmor_netherite_*"],
      recipe("iceandfire:dragon_flute", "iceandfire:dragon_stick", "iceandfire:summoning_crystal_fire", "iceandfire:summoning_crystal_ice",
             "iceandfire:summoning_crystal_lightning")
      + [{"type": "look_player"}],
      ("Свой дракон", "Яйцо в огне, во льду или под грозой — и через три дня у тебя дракончик. Растить его — годы: корм, жезл, "
       "флейта, броня для шеи и хвоста.", "Яйцо тёплое. Что будет, если его не съесть?"),
      ("Your Own Dragon", "An egg in fire, in ice or under a storm — and in three days you have a hatchling. Raising it takes years: food, "
       "a staff, a flute, armour for neck and tail.", "The egg is warm. What happens if you do not eat it?"))
    k("iaf_dragonforge", S, ["iceandfire:dragonforge_*", "iceandfire:dragonsteel_*", "iceandfire:dragonarmor_dragon_steel_*"],
      recipe("iceandfire:dragonforge_fire_brick", "iceandfire:dragonforge_ice_brick", "iceandfire:dragonforge_lightning_brick")
      + [{"type": "look"}],
      ("Драконья сталь", "Кирпичи из чешуи, ядро и дракон, который дышит в кузню. Из неё выходит сталь, в каждом ударе которой стихия.",
       "Обычная печь этот металл не берёт. Чьё дыхание горячее?"),
      ("Dragonsteel", "Bricks of scale, a core and a dragon breathing into the forge. Out comes a steel with an element in every blow.",
       "An ordinary furnace cannot melt this metal. Whose breath is hotter?"),
      exclude=["iceandfire:dragonforge_*_core_disabled"])
    k("iaf_creatures", S, [I + "hippogryph_egg", I + "hippogryph_talon", I + "pixie_dust", I + "pixie_wings", I + "siren_tear",
                           I + "hippocampus_fin", I + "shiny_scales", I + "deathworm_chitin_*", I + "deathworm_egg*", I + "deathworm_tounge",
                           I + "rotten_egg", I + "cockatrice_eye", I + "stymphalian_bird_feather", I + "troll_tusk", I + "troll_leather_*",
                           I + "amphithere_feather", I + "sea_serpent_fang", I + "sea_serpent_scales_*", I + "hydra_fang", I + "hydra_heart",
                           I + "ectoplasm", I + "ghost_ingot", I + "*_skull", I + "cyclops_eye", I + "gorgon_head"], MOB,
      ("Чудовища старых легенд", "Гиппогрифы, феи, сирены, тролли, змеи песков и морей, горгона и гидра. "
       "Каждое опасно по-своему, и из каждого можно что-то взять.",
       "Следы у реки слишком большие для медведя."),
      ("Monsters of Old Legends", "Hippogryphs, pixies, sirens, trolls, serpents of sand and sea, the gorgon and the hydra. "
       "Each is dangerous in its own way, and each has something to give.", "The tracks by the river are too big for a bear."),
      entities=[I + "hippogryph", I + "pixie", I + "siren", I + "troll", I + "deathworm", I + "sea_serpent", I + "gorgon", I + "hydra",
                I + "cyclops", I + "cockatrice", I + "stymphalian_bird", I + "amphithere", I + "hippocampus", I + "ghost"])
    k("iaf_creature_gear", S, ["iceandfire:deathworm_gauntlet_*", "iceandfire:deathworm_*_helmet", "iceandfire:deathworm_*_chestplate", "iceandfire:deathworm_*_leggings",
        "iceandfire:deathworm_*_boots", "iceandfire:*troll_leather_*", "iceandfire:troll_weapon_*", "iceandfire:tide_*",
        "iceandfire:amphithere_arrow", "iceandfire:amphithere_macuahuitl", "iceandfire:sea_serpent_arrow", "iceandfire:hydra_arrow",
        "iceandfire:stymphalian_*", "iceandfire:cockatrice_scepter", "iceandfire:siren_flute", "iceandfire:hippocampus_slapper",
        "iceandfire:pixie_wand", "iceandfire:ghost_sword", "iceandfire:hippogryph_sword"],
      [{"type": "ingredients"}, {"type": "look_player"}],
      ("Трофеи охотника", "Броня из панциря червя и шкуры тролля, трезубец морского змея, жезл кокатрикса, флейта сирены.",
       "Чудовище повержено. Что сделать из того, что от него осталось?"),
      ("Hunter's Trophies", "Armor of worm chitin and troll hide, a sea serpent trident, a cockatrice scepter, a siren flute.",
       "The monster is down. What can be made from what is left?"),
      exclude=["iceandfire:deathworm_chitin_*", "iceandfire:troll_leather_*", "iceandfire:stymphalian_bird_feather", "iceandfire:tide_trident_inventory", "iceandfire:stymphalian_skull"])
    k("iaf_dread", S, [I + "dread_*", I + "dreadwood_*", I + "lich_staff", I + "dread_queen_*", I + "dread_knight_sword", "snowyspirit:iceandfire/*"], MOB,
      ("Мёртвые земли", "Во льдах стоят мавзолеи. Там ходят мертвецы в доспехах и лич, который их поднимает.",
       "Из-под снега торчит чёрный шпиль."),
      ("The Dread Lands", "Mausoleums stand in the ice. Armoured dead walk there, and the lich who raises them.",
       "A black spire sticks out of the snow."),
      entities=[I + "dread_thrall", I + "dread_ghoul", I + "dread_beast", I + "dread_scuttler", I + "dread_lich", I + "dread_knight", I + "dread_horse"],
      exclude=(I + "dread_spawner", I + "dreadwood_planks_lock"))
    A = "aether:"
    DA = "deep_aether:"
    k("aether_portal", S, ["aether:aether_portal_frame", "aether:book_of_lore", "aether:holystone", "aether:aether_grass_block", "aether:quicksoil", "aether:skyroot_log",
        "aether:skyroot_planks", "aether:golden_oak_log", "aether:ambrosium_shard", "aether:ambrosium_torch", "aether:ambrosium_block",
        "aether:ambrosium_ore", "aether:icestone", "aether:golden_amber", "aether:blue_berry", "aether:skyroot_pickaxe", "aether:skyroot_axe",
        "aether:skyroot_shovel", "aether:skyroot_hoe", "aether:skyroot_sword", "aether:holystone_pickaxe", "aether:holystone_axe",
        "aether:holystone_shovel", "aether:holystone_hoe", "aether:holystone_sword"],
      take("aether:holystone", "aether:skyroot_log", "aether:ambrosium_shard")
      + [{"type": "look"}],
      ("Эфир", "Рамка из светокамня и вода — и над миром открываются острова в облаках. Там светлый камень, деревья с "
       "золотой корой и свет, который не гаснет.", "Светокамень гудит, если сложить его кругом. Что за ним?"),
      ("The Aether", "A frame of glowstone and water — and islands in the clouds open above the world. Pale stone there, trees with "
       "golden bark and a light that never goes out.", "Glowstone hums when laid in a ring. What lies beyond?"))
    k("aether_zanite", S, ["aether:zanite_*", "aether:enchanted_gravitite", "aether:gravitite_*", "aether:altar", "aether:freezer", "aether:incubator",
        "aether:skyroot_bucket", "aether:skyroot_*_bucket"],
      take("aether:zanite_gemstone", "aether:enchanted_gravitite"),
      ("Занит и гравитит", "Занит крепнет, пока изнашивается. Гравитит тянет к небу: из него инструмент, который поднимает "
       "блоки, и доспех для высоких прыжков.", "Синий камень на острове светится изнутри."),
      ("Zanite and Gravitite", "Zanite grows stronger as it wears. Gravitite pulls toward the sky: a tool that lifts blocks and "
       "armour for high jumps.", "A blue stone on the island glows from inside."))
    k("aether_dungeons", S, ["aether:*_dungeon_key", "aether:valkyrie_*", "aether:neptune_*", "aether:phoenix_*", "aether:obsidian_*", "aether:sentry_boots",
        "aether:flaming_sword", "aether:lightning_sword", "aether:holy_sword", "aether:vampire_blade", "aether:pig_slayer",
        "aether:candy_cane_sword", "aether:hammer_of_kingbdogz", "aether:lightning_knife", "aether:*_dart*", "aether:ice_ring",
        "aether:ice_pendant", "aether:*_cape", "aether:invisibility_cloak", "aether:golden_feather", "aether:regeneration_stone",
        "aether:iron_bubble", "aether:shield_of_repulsion", "aether:victory_medal", "aether:nature_staff", "aether:cloud_staff",
        "aether:life_shard", "aether:*_parachute", "aether:healing_stone"],
      take("aether:bronze_dungeon_key", "aether:silver_dungeon_key", "aether:gold_dungeon_key", "aether:victory_medal")
      + [{"type": "look"}],
      ("Подземелья Эфира", "Бронзовое, серебряное и золотое: страж-голем, валькирии и их королева, Солнечный дух. "
       "Ключ от каждого — с хозяина предыдущего. В сундуках — оружие и обереги, которых внизу не сделать.",
       "Камень острова в одном месте выложен руками."),
      ("Aether Dungeons", "Bronze, silver and gold: the sentry golem, the valkyries and their queen, the Sun Spirit. "
       "Each key comes from the master of the one before. The chests hold weapons and charms no one can make below.",
       "In one place the island's stone has been laid by hands."),
      entities=[A + "slider", A + "valkyrie_queen", A + "sun_spirit", A + "valkyrie", A + "sentry"])
    k("aether_creatures", S, [A + "*_moa_egg", A + "swet_ball", A + "aechor_petal", A + "*_gummy_swet", A + "enchanted_berry",
                              A + "white_apple", A + "candy_cane", A + "gingerbread_man"],
      [{"type": "pickup"}, {"type": "look"}],
      ("Жители облаков", "Птицы-моа, на которых летают, летучие коровы и свиньи, облачные овцы, желейные свиты, зефиры.",
       "В облаке кто-то хрюкает."),
      ("Dwellers of the Clouds", "Moas you can ride, flying cows and pigs, cloud sheep, jelly swets, zephyrs.",
       "Something is grunting in the cloud."),
      entities=[A + "moa", A + "flying_cow", A + "phyg", A + "sheepuff", A + "aerbunny", A + "aerwhale", A + "blue_swet", A + "golden_swet",
                A + "zephyr", A + "cockatrice", A + "whirlwind"])
    k("deep_aether", S, ["deep_aether:aseterite", "deep_aether:clorite", "deep_aether:raw_clorite", "deep_aether:aether_mud", "deep_aether:skyjade*",
        "deep_aether:stratus_*", "deep_aether:*quail*", "deep_aether:*aerglow_fish*", "deep_aether:*squash*", "deep_aether:goldenleaf_berries",
        "deep_aether:frozen_goldenleaf_berries", "deep_aether:antidote", "deep_aether:enchanted_antidote", "deep_aether:moa_fodder",
        "deep_aether:bio_crystal"],
      take("deep_aether:skyjade", "deep_aether:aseterite", "deep_aether:clorite")
      + [{"type": "look"}],
      ("Глубины Эфира", "Нижние острова: розовый корень, яшмовый камень скайджейд, болота и золотые луга. "
       "Отсюда страт — металл, что крепче занита.", "Под островом виден ещё один, ниже."),
      ("The Deep Aether", "The lower islands: roseroot, skyjade, swamps and golden meadows. "
       "Stratus comes from here — a metal tougher than zanite.", "Beneath the island another one is visible, lower down."),
      entities=["deep_aether:windfly", "deep_aether:venomite", "deep_aether:quail"],
      exclude=["deep_aether:*_spawn_egg", "deep_aether:carved_*_squash"])
    k("deep_aether_storm", S, [DA + "stormforged_*", DA + "storm_*", DA + "blade_of_luck", DA + "aercloud_necklace", DA + "cloud_cape",
                               DA + "wind_shield", DA + "floaty_scarf", DA + "squall_*", DA + "sun_core", DA + "afterburner",
                               DA + "magnetic_*", DA + "medal_of_honor", DA + "slider_eye", DA + "spooky_ring", DA + "gravitite_ring",
                               DA + "brass_dungeon_key", DA + "combiner", DA + "chaos_emerald"],
      take("deep_aether:brass_dungeon_key", "deep_aether:sun_core", "deep_aether:medal_of_honor")
      + [{"type": "look"}],
      ("Буревые подземелья", "Латунное подземелье и логово Эотида, повелителя бурь. Его кузня даёт буревую броню "
       "и меч, в котором гремит гроза.", "Над нижними островами всегда гремит. Почему?"),
      ("Storm Dungeons", "The brass dungeon and the lair of Eots, lord of storms. His forge gives stormforged armour "
       "and a sword with thunder inside.", "Thunder always rumbles over the lower islands. Why?"),
      entities=["deep_aether:eots_controller", "deep_aether:eots_segment"])
