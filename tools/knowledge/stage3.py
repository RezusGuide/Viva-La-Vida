# Стадия 3 «Самосознание»: Create до латуни (андезит, медь, цинк), его простые дополнения и позднее ванильное —
# незерит, Энд, маяк (решение открыто: Батыр может перенести их на стадию 2). Латунь, горелка ифрита, паровой
# двигатель — стадия 4: испытание этой стадии — 20 стержней ифрита (заметка «03 Этап 1 — Земля»).
import sys

g = sys.modules["__main__"]
CRAFT, BLOCK, FIND, ANY, MOB = g.CRAFT, g.BLOCK, g.FIND, g.ANY, g.MOB
LOOK = [{"type": "look"}]
COLORS = ["white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray", "light_gray", "cyan", "purple",
          "blue", "brown", "green", "red", "black"]


def build(b, S):
    k = b.k
    # ===== Create: основа =====
    k("andesite_alloy", S, ["create:andesite_alloy", "create:andesite_alloy_block"], CRAFT,
      ("Андезитовый сплав", "Андезит, скреплённый железом или цинком, — материал всех первых механизмов.",
       "Серый андезит и немного металла. Что, если смешать?"),
      ("Andesite Alloy", "Andesite bound with iron or zinc — the material of every first machine.",
       "Grey andesite and a little metal. What if you mix them?"))
    k("shafts_and_cogs", S, ["create:shaft", "create:cogwheel", "create:large_cogwheel", "createcasing:*_shaft", "createcasing:*_cogwheel",
                             "createcasing:*_large_cogwheel", "copycats:copycat_shaft", "copycats:copycat_cogwheel",
                             "copycats:copycat_large_cogwheel"], CRAFT,
      ("Валы и шестерни", "Вал передаёт вращение по прямой, шестерня — в сторону, большая и малая меняют скорость.",
       "Колесо крутится. Как донести это вращение до другой стены?"),
      ("Shafts and Cogs", "A shaft carries rotation straight, a cog passes it sideways, large and small change the speed.",
       "The wheel turns. How do you bring that turning to the other wall?"),
      exclude=("createcasing:*encased*",))
    k("water_wheel", S, ["create:water_wheel", "create:large_water_wheel"], BLOCK,
      ("Водяное колесо", "Течение крутит колесо — первая сила, которая работает без тебя.", "Река течёт сама. Нельзя ли заставить её работать?"),
      ("Water Wheel", "The current turns the wheel — the first power that works without you.", "The river flows by itself. Can it be made to work?"))
    k("windmill", S, ["create:windmill_bearing", "create:sail_frame", "create:white_sail", "create:*_sail"], BLOCK,
      ("Ветряк", "Паруса на подшипнике ловят ветер: чем больше парусов, тем больше силы.", "Ветер гнёт деревья. Можно ли взять его силу?"),
      ("Windmill", "Sails on a bearing catch the wind: the more sails, the more power.", "The wind bends the trees. Can you take its strength?"))
    k("hand_crank", S, ["create:hand_crank", "create:*_valve_handle", "create:copper_valve_handle"], CRAFT,
      ("Ворот", "Крути сам: немного силы, пока нет ни реки, ни ветра.", "Механизм стоит. Не толкнуть ли его рукой?"),
      ("Hand Crank", "Turn it yourself: a little power while you have no river or wind.", "The machine stands still. Why not push it by hand?"))
    k("gearbox", S, ["create:gearbox", "create:vertical_gearbox", "create:clutch", "create:gearshift", "create:encased_chain_drive",
                     "createcasing:*_gearbox", "createcasing:*configurable_gearbox", "create_connected:brake",
                     "create_connected:centrifugal_clutch", "create_connected:cross_connector", "create_connected:encased_chain_cogwheel",
                     "create_connected:crank_wheel", "dndesires:inverse_gearshift", "dndesires:cog_crank", "dndesires:large_cog_crank"], CRAFT,
      ("Коробка передач", "Повернуть вращение за угол, разомкнуть, обратить: муфты, переключатели, цепи.",
       "Вращение нужно в трёх местах сразу и в разные стороны."),
      ("Gearbox", "Turn rotation round a corner, disconnect it, reverse it: clutches, gearshifts, chains.",
       "You need rotation in three places at once and in different directions."),
      exclude=("createcasing:*brass*",))
    k("casings", S, ["create:andesite_casing", "create:copper_casing", "create:andesite_encased_*", "createcasing:*encased*",
                     "createcasing:*_casing", "dndesires:industrial_casing", "dndesires:overburden_casing"], CRAFT,
      ("Корпуса", "Механизм в корпусе тише, крепче и аккуратнее. Андезит, медь — и десятки отделок.",
       "Шестерни торчат во все стороны. Как их спрятать?"),
      ("Casings", "A machine in a casing is quieter, sturdier and neater. Andesite, copper — and dozens of finishes.",
       "Cogs stick out everywhere. How do you hide them?"),
      exclude=("createcasing:brass_*", "create:brass_*", "createcasing:*brass*"))
    k("engineering_tools", S, ["create:goggles", "create:wrench", "create:speedometer", "create:stressometer", "dndesires:multimeter"], CRAFT,
      ("Очки и ключ инженера", "Очки показывают нагрузку и скорость, ключ крутит и разбирает механизмы.",
       "Почему механизм встал? Увидеть бы, что у него внутри."),
      ("Engineer's Goggles and Wrench", "Goggles show stress and speed, the wrench turns and takes machines apart.",
       "Why did the machine stop? If only you could see inside it."))
    k("zinc", S, ["create:zinc_ingot", "create:zinc_nugget", "create:zinc_block", "create:raw_zinc", "create:raw_zinc_block",
                  "create:zinc_ore", "create:deepslate_zinc_ore"], ANY,
      ("Цинк", "Голубоватый металл из глубины. Без него нет латуни.", "Под камнем блеснула голубоватая руда."),
      ("Zinc", "A bluish metal from the depths. No brass without it.", "A bluish ore glinted under the stone."))
    # ===== Create: переработка =====
    k("millstone", S, ["create:millstone"], BLOCK,
      ("Жернов", "Мелет зерно в муку, гравий — в кремень, цветы — в краску.", "Растереть бы зерно не руками."),
      ("Millstone", "It grinds grain into flour, gravel into flint, flowers into dye.", "If only you could grind grain without your hands."))
    k("crushing_wheels", S, ["create:crushing_wheel", "dndecor:*_crushing_wheel"], BLOCK,
      ("Дробильные колёса", "Пара колёс дробит руду вдвое выгоднее печи и отдаёт крошку металлов.",
       "Руду можно не только плавить. А если раздавить?"),
      ("Crushing Wheels", "A pair of wheels crushes ore twice as profitably as a furnace and gives metal grit.",
       "Ore need not only be smelted. What if you crush it?"),
      exclude=("dndecor:basalt_crushing_wheel",))
    k("ore_processing", S, ["create:crushed_raw_iron", "create:crushed_raw_gold", "create:crushed_raw_copper", "create:crushed_raw_zinc",
                            "create:crushed_raw_tin", "create:crushed_raw_silver", "create:crushed_raw_nickel",
                            "create:crushed_raw_aluminum", "create:cinder_flour", "create:powdered_obsidian", "create:experience_nugget",
                            "create:experience_block"], ANY,
      ("Дроблёная руда", "Крошка руды: промыть, переплавить — металла выходит больше.", "Из-под колёс сыплется блестящая крошка."),
      ("Crushed Ore", "Ore grit: wash it, smelt it — more metal comes out.", "Shiny grit pours from under the wheels."))
    k("press_and_basin", S, ["create:mechanical_press", "create:basin", "create:iron_sheet", "create:copper_sheet", "create:golden_sheet",
                             "dndesires:hydraulic_press"], BLOCK,
      ("Пресс и чаша", "Пресс раскатывает слитки в листы, а над чашей сжимает и спекает.", "Нужна тонкая пластина, а молота нет."),
      ("Press and Basin", "The press rolls ingots into sheets, and over a basin it compacts and bakes.", "You need a thin plate and have no hammer."))
    k("mixer", S, ["create:mechanical_mixer", "create:whisk", "dndesires:gold_whisk"], BLOCK,
      ("Смеситель", "Мешает в чаше: тесто, сплавы, краски, бетон.", "В чаше лежит всё нужное. Кто будет мешать?"),
      ("Mixer", "It stirs the basin: dough, alloys, paints, concrete.", "Everything needed is in the basin. Who will stir?"))
    k("encased_fan", S, ["create:encased_fan", "create:propeller", "dndesires:industrial_fan", "dndesires:*_sail", "dndecor:*large_fan"], BLOCK,
      ("Вентилятор", "Поток воздуха через воду промывает, через огонь коптит и плавит, через лаву — сжигает.",
       "Ветер несёт дым костра. А если направить его?"),
      ("Encased Fan", "Air through water washes, through fire smokes and smelts, through lava — burns.",
       "The wind carries the campfire's smoke. What if you aim it?"),
      exclude=("dndesires:seething_sail",))
    k("mechanical_saw", S, ["create:mechanical_saw", "dndesires:handheld_saw"], BLOCK,
      ("Механическая пила", "Пилит брёвна на доски, валит деревья перед собой.", "Рубить лес топором долго."),
      ("Mechanical Saw", "It cuts logs into planks and fells trees ahead of it.", "Chopping a forest with an axe takes long."))
    k("mechanical_drill", S, ["create:mechanical_drill"], BLOCK,
      ("Механический бур", "Вращается — и камень перед ним крошится сам.", "Кирка устаёт раньше руки."),
      ("Mechanical Drill", "It spins, and the stone before it crumbles by itself.", "The pickaxe tires before the hand does."))
    k("farm_machines", S, ["create:mechanical_harvester", "create:mechanical_plough", "sliceanddice:slicer", "sliceanddice:sprinkler",
                           "create:tree_fertilizer"], BLOCK,
      ("Машины для поля", "Жатка собирает урожай, плуг вспахивает, разбрызгиватель поливает, нарезчик режет на кухне.",
       "Поле огромное, а рук две."),
      ("Field Machines", "The harvester reaps, the plough tills, the sprinkler waters, the slicer cuts in the kitchen.",
       "The field is huge and you have two hands."))
    # ===== Create: движение =====
    k("belts", S, ["create:belt_connector", "create:andesite_funnel", "create:andesite_tunnel", "create:chute", "create:depot",
                   "create:weighted_ejector", "create:chain_conveyor"], CRAFT,
      ("Ленты и воронки", "Лента везёт, воронка снимает и кладёт, жёлоб опускает, катапульта бросает.",
       "Таскать камень из шахты в печь надоело."),
      ("Belts and Funnels", "A belt carries, a funnel takes and puts, a chute lowers, an ejector throws.",
       "You are tired of hauling stone from the mine to the furnace."))
    k("bearings_and_pistons", S, ["create:mechanical_bearing", "create:mechanical_piston", "create:sticky_mechanical_piston",
                                  "create:piston_extension_pole", "bits_n_bobs:*piston_extension_pole"], CRAFT,
      ("Подшипник и механический поршень", "Поворачивают и двигают целые постройки: двери, мосты, мельницы.",
       "Стену можно сдвинуть, если очень захотеть."),
      ("Bearing and Mechanical Piston", "They turn and move whole structures: doors, bridges, mills.", "A wall can be moved if you want it badly enough."))
    k("chassis_and_glue", S, ["create:linear_chassis", "create:secondary_linear_chassis", "create:radial_chassis", "create:super_glue",
                              "create:sticker", "creatorsword:supreme_glue"], CRAFT,
      ("Рама и клей", "Рама и суперклей собирают блоки в одно целое, которое двигается вместе.",
       "Поршень тянет только один блок. Как сдвинуть всё сразу?"),
      ("Chassis and Glue", "Chassis and super glue gather blocks into one piece that moves together.",
       "The piston pulls one block. How do you move everything at once?"))
    k("pulleys_and_gantries", S, ["create:rope_pulley", "create:gantry_carriage", "create:gantry_shaft", "bits_n_bobs:chain_pulley",
                                  "bits_n_bobs:cogwheel_chain_carriage"], CRAFT,
      ("Ворот на канате и портал", "Канат опускает постройку в шахту, портальный кран носит её вдоль вала.",
       "Шахта глубокая. Как опустить в неё целую площадку?"),
      ("Rope Pulley and Gantry", "A rope lowers a structure down a shaft, a gantry carries it along a rail.",
       "The shaft is deep. How do you lower a whole platform into it?"))
    k("minecart_contraptions", S, ["create:cart_assembler", "create:minecart_coupling", "create:controller_rail"], CRAFT,
      ("Вагонетки Create", "Сборщик ставит постройку на вагонетку, сцепка связывает вагоны.", "Механизм бы на колёса."),
      ("Create Minecarts", "The assembler puts a structure on a minecart, the coupling links the cars.", "If only the machine had wheels."),
      exclude=("create:controller_rail",))
    k("contraption_storage", S, ["create:portable_storage_interface", "create:portable_fluid_interface"], CRAFT,
      ("Переносной интерфейс", "Передаёт вещи и жидкости движущейся постройке на ходу.", "Бур уехал, а сундук на нём полон."),
      ("Portable Interface", "It passes items and fluids to a moving structure on the go.", "The drill drove off and its chest is full."))
    # ===== Create: жидкости =====
    k("pipes_and_pumps", S, ["create:fluid_pipe", "create:mechanical_pump", "create:fluid_valve", "copycats:copycat_fluid_pipe",
                             "dndesires:fluid_gauge", "dndesires:fluid_hatch", "create_dragons_plus:fluid_hatch"], CRAFT,
      ("Трубы и насос", "Насос гонит воду, лаву и мёд по трубам куда надо.", "Вёдрами всю лаву не перетаскать."),
      ("Pipes and Pump", "A pump drives water, lava and honey through pipes wherever needed.", "You cannot carry all the lava in buckets."))
    k("fluid_tanks", S, ["create:fluid_tank", "create:item_drain", "create:spout", "create:hose_pulley", "create:nozzle",
                         "create_dragons_plus:fragile_fluid_tank"], BLOCK,
      ("Цистерна, слив и дозатор", "Бак хранит жидкость, слив выливает её из вёдер, дозатор наливает в бутылки и на детали.",
       "Жидкость есть, а налить её некуда."),
      ("Tank, Drain and Spout", "A tank stores fluid, a drain empties buckets, a spout fills bottles and parts.",
       "You have fluid and nowhere to pour it."))
    # ===== Create: красный камень и упаковка =====
    k("rose_quartz", S, ["create:rose_quartz", "create:polished_rose_quartz", "create:rose_quartz_block", "create:rose_quartz_lamp",
                         "create:rose_quartz_tiles", "extra_gauges:rose_quartz_port"], CRAFT,
      ("Розовый кварц", "Кварц, пропитанный красным камнем: проводит сигнал без пыли.",
       "Кварц и много красной пыли. Что, если соединить?"),
      ("Rose Quartz", "Quartz soaked in redstone: it carries a signal without dust.", "Quartz and a lot of red dust. What if you combine them?"))
    k("create_redstone", S, ["create:redstone_link", "create:analog_lever", "create:powered_latch", "create:powered_toggle_latch",
                             "create:redstone_contact", "extra_gauges:integer_selector", "extra_gauges:linked_button",
                             "extra_gauges:linked_lever", "extra_gauges:redstone_port"], CRAFT,
      ("Сигналы Create", "Радиосвязь для сигнала, рычаг с силой 0–15, защёлки.", "Провести красную пыль через всю базу?"),
      ("Create Signals", "Wireless redstone, a lever with strength 0–15, latches.", "Run redstone dust across the whole base?"))
    k("packaging", S, ["create:packager", "create:package_frogport", "create:stock_link", "create:stock_ticker", "create:redstone_requester",
                       "create:repackager", "create:cardboard", "create:cardboard_block", "create:bound_cardboard_block",
                       "create:package_filter", "create:shopping_list", "create_vibrant_vaults:*_packager",
                       "create_vibrant_vaults:*_package_frogport", "create_vibrant_vaults:*_stock_link",
                       "create_vibrant_vaults:*_redstone_requester", "deployer:*_package"], BLOCK,
      ("Посылки", "Упаковщик собирает коробку, лягушка-почтальон носит её по цепи, табло заказывает.",
       "Вещи нужны на другом конце базы. Упаковать бы и отправить."),
      ("Packages", "The packager boxes things up, the frogport carries them along a chain, the ticker orders.",
       "Things are needed at the other end of the base. Pack and send them."))
    k("item_vault", S, ["create:item_vault", "create:item_hatch", "create_vibrant_vaults:*item_vault"], BLOCK,
      ("Хранилище", "Огромный металлический склад: растёт, если поставить блоки рядом.", "Сундуков уже не хватает на всё."),
      ("Item Vault", "A huge metal store that grows when you place blocks next to it.", "Chests are no longer enough for everything."))
    k("cardboard_gear", S, ["create:cardboard_helmet", "create:cardboard_chestplate", "create:cardboard_leggings", "create:cardboard_boots",
                            "create:cardboard_sword"], CRAFT,
      ("Картонные доспехи", "Броня из коробок: смешно, легко и почти бесполезно.", "Картона много. Может, надеть?"),
      ("Cardboard Armor", "Armor made of boxes: funny, light and nearly useless.", "Lots of cardboard. Maybe wear it?"))
    k("schematics", S, ["create:schematic_table", "create:schematicannon", "create:empty_schematic", "create:schematic_and_quill",
                        "create:schematic", "create:clipboard", "create:crafting_blueprint"], BLOCK,
      ("Чертежи", "Запиши постройку пером, загрузи в пушку — она построит её из твоих блоков.",
       "Построил один дом. А если нужен второй такой же?"),
      ("Schematics", "Record a build with a quill, load it into the cannon, and it builds it from your blocks.",
       "You built one house. What if you need another just like it?"))
    # ===== Create: снаряжение и быт =====
    k("diving_gear", S, ["create:copper_backtank", "create:copper_diving_helmet", "create:copper_diving_boots"], CRAFT,
      ("Водолазный костюм", "Медный баллон с воздухом, шлем и тяжёлые ботинки: долго под водой.",
       "Под водой воздух кончается слишком быстро."),
      ("Diving Gear", "A copper air tank, a helmet and heavy boots: a long time underwater.", "Underwater the air runs out too fast."))
    k("toolbox", S, ["create:*_toolbox", "create:*_seat", "create:*_postbox", "create:*_table_cloth", "create:desk_bell",
                     "create:cuckoo_clock", "create:mysterious_cuckoo_clock"], CRAFT,
      ("Ящик с инструментами и мелочи", "Ящик носит инструменты для всей мастерской, сиденья, скатерти, звонок, часы с кукушкой.",
       "Инструменты разбросаны по мастерской."),
      ("Toolbox and Odds", "A toolbox holds tools for the whole workshop; seats, tablecloths, a desk bell, a cuckoo clock.",
       "Tools are scattered all over the workshop."),
      exclude=("create:brass_table_cloth",))
    k("create_sweets", S, ["create:honeyed_apple", "create:sweet_roll", "create:wheat_flour", "create:dough", "create:honey_bucket"], CRAFT,
      ("Мука и мёд", "Жернов мелет муку, смеситель месит тесто, насос качает мёд из ульев — булочки и яблоки в мёду.",
       "В машинах можно растирать не только камень."),
      ("Flour and Honey", "The millstone grinds flour, the mixer kneads dough, the pump draws honey from hives — rolls and honeyed apples.",
       "Machines can grind more than stone."))
    # шоколад, чай строителя и кондитерская — смешивание с нагревом (горелка ифрита): стадия 4
    k("dessert_drinks", S, ["dndesires:*milkshake*", "dndesires:burner", "dndesires:coal_piece", "dndesires:diamond_shard",
                            "dndesires:lapis_lazuli_shard"], CRAFT,
      ("Мечты и желания", "Молочные коктейли, горелка на угле, осколки алмаза и лазурита из дробилки.",
       "Дробилка оставила странные осколки."),
      ("Dreams and Desires", "Milkshakes, a coal burner, diamond and lapis shards from the crusher.", "The crusher left strange shards."))
    k("liquid_xp", S, ["create_enchantment_industry:mechanical_grindstone", "create_enchantment_industry:experience_*",
                       "create_enchantment_industry:enchanting_template", "create:experience_block"], BLOCK,
      ("Жидкий опыт", "Точильный камень снимает чары с вещей и даёт опыт, который можно налить в бак.",
       "Старые чары пропадают зря. Нельзя ли их собрать?"),
      ("Liquid Experience", "A grindstone strips enchantments and gives experience you can pour into a tank.",
       "Old enchantments go to waste. Can they be collected?"),
      exclude=("create:experience_block",))
    k("potato_weapons", S, ["creatorsword:cogwheel_shield", "creatorsword:sword_pedestal", "creatorsword:capture_box",
                            "creatorsword:frogport_grapple", "creatorsword:*trial_key_die"], CRAFT,
      ("Оружие инженера", "Щит из шестерни, крюк-кошка из лягушки-почтальона, коробка-ловушка.",
       "Детали машин лежат повсюду. Нельзя ли ими драться?"),
      ("Engineer's Weapons", "A cogwheel shield, a frogport grapple, a capture box.", "Machine parts lie everywhere. Can you fight with them?"))
    # ===== декор Create =====
    k("create_metal_decor", S, ["create:andesite_bars", "create:copper_bars", "create:andesite_ladder", "create:copper_ladder",
                                "create:andesite_scaffolding", "create:copper_scaffolding", "create:andesite_door", "create:copper_door",
                                "create:metal_bracket", "create:metal_girder", "create:wooden_bracket", "create:industrial_iron_block",
                                "create:weathered_iron_block", "create:*_window", "create:*_window_pane", "create:framed_glass*",
                                "create:*framed_glass*", "create:tiled_glass*", "create:copper_shingle*", "create:copper_tile*",
                                "create:placard"], CRAFT,
      ("Металл в стройке Create", "Решётки, лестницы, леса, балки, окна в раме, медная черепица.", "Металлические листы ещё остались. Для стен?"),
      ("Create Metal Building", "Bars, ladders, scaffolding, girders, framed windows, copper shingles.", "Metal sheets left over. For walls?"),
      exclude=("create:placard",))
    k("create_deco", S, ["createdeco:*"], CRAFT,
      ("Отделка Create Deco", "Мостки, обшивка, сетка, двери и лампы из андезита, меди и железа; цветной кирпич.",
       "Голые механизмы смотрятся грубо. Как сделать мастерскую красивой?"),
      ("Create Deco Finishing", "Catwalks, hull plating, mesh, doors and lamps of andesite, copper and iron; colored bricks.",
       "Bare machines look crude. How do you make the workshop look good?"),
      exclude=("createdeco:*brass*", "createdeco:*_placard"))
    k("design_decor", S, ["dndecor:*"], CRAFT,
      ("Отделка Design n' Decor", "Котлы, болты, плитка, балки, контейнеры и цветные шестерни.", "Мастерская работает. А выглядит?"),
      ("Design n' Decor Finishing", "Boilers, bolts, tiles, girders, containers and colored cogs.", "The workshop works. But how does it look?"),
      exclude=("dndecor:*_display_board", "dndecor:*_flywheel", "dndecor:*_velvet_block", "dndecor:basalt_*", "dndecor:*crushing_wheel",
               "dndecor:*large_fan", "dndecor:*brass*", "dndecor:stepped_lever"))
    k("girders_and_trusses", S, ["createmoregirder:*", "bits_n_bobs:*girder_strut", "bits_n_bobs:industrial_*", "bits_n_bobs:*_tile*",
                                 "bits_n_bobs:*_tiles"], CRAFT,
      ("Фермы и плитка", "Балки, фермы и распорки держат длинные пролёты; каменная плитка любых пород.",
       "Пролёт длинный — провиснет."),
      ("Trusses and Tiles", "Beams, trusses and struts hold long spans; stone tiles of every rock.", "The span is long; it will sag."),
      exclude=("createmoregirder:brass_*", "bits_n_bobs:industrial_iron_encased_*"))
    k("copycats", S, ["copycats:*", "create:copycat_panel", "create:copycat_step", "create_connected:copycat_*"], CRAFT,
      ("Блоки-хамелеоны", "Ставишь и вкладываешь в них любой блок — они принимают его вид и форму.",
       "Нужна плита из меди, а такой не бывает."),
      ("Copycat Blocks", "Place one, put any block into it, and it takes on that block's look.", "You need a copper slab, and there is no such thing."),
      exclude=("copycats:copycat_shaft", "copycats:copycat_cogwheel", "copycats:copycat_large_cogwheel", "copycats:copycat_fluid_pipe"))
    k("connected_extras", S, ["create_connected:*"], CRAFT,
      ("Create: Connected", "Батарея вращения, тормоз, перекрёстный вал и мелкие механизмы, которых не хватало.",
       "Механизму не хватает одной детали."),
      ("Create: Connected", "A kinetic battery, a brake, a cross connector and small machines that were missing.", "The machine lacks one part."),
      exclude=("create_connected:*fan*catalyst", "create_connected:fan_*_catalyst*", "create_connected:brass_*", "create_connected:control_chip", "create_connected:dashboard",
               "create_connected:creative_*", "create_connected:inventory_access_port", "create_connected:kinetic_bridge",
               "create_connected:overstress_clutch", "create_connected:vertical_brass_gearbox", "create_connected:inventory_bridge", "create_connected:redstone_link_wildcard", "create_connected:sequenced_pulse_generator"))
    k("metro_decor", S, ["bellsandwhistles:*"], CRAFT,
      ("Перроны и вагоны", "Ступени, поручни, обшивка метро и платформы — для будущей дороги.", "Если будет дорога, нужен и перрон."),
      ("Platforms and Cars", "Steps, grab rails, metro panels and platforms — for a road to come.", "If there is to be a road, it needs a platform."),
      exclude=("bellsandwhistles:brass_*",))
    # ===== поздняя ваниль =====
    k("netherite", S, ["ancient_debris", "netherite_scrap", "netherite_ingot", "netherite_block", "netherite_upgrade_smithing_template",
                       "netherite_pickaxe", "netherite_axe", "netherite_shovel", "netherite_hoe", "netherite_sword", "netherite_helmet",
                       "netherite_chestplate", "netherite_leggings", "netherite_boots", "lodestone"], ANY,
      ("Незерит", "Древние обломки из Незера: прочнее алмаза и не горят в лаве. Из слитка — магнетит для компаса.",
       "Что-то в глубине Незера не плавится даже в лаве."),
      ("Netherite", "Ancient debris from the Nether: tougher than diamond and does not burn in lava. An ingot makes a lodestone for your compass.",
       "Something deep in the Nether does not melt even in lava."))
    k("netherite_gear", S, ["farmersdelight:netherite_knife", "simplest_paxels:netherite_paxel", "sophisticatedbackpacks:netherite_backpack",
                            "constructionwand:netherite_wand", "sophisticatedstorage:netherite_*", "sophisticatedstorage:limited_netherite_*",
                            "sophisticatedstorage:*_to_netherite_tier_upgrade", "supplementaries:netherite_door",
                            "supplementaries:netherite_trapdoor", "create:netherite_backtank", "create:netherite_diving_helmet",
                            "create:netherite_diving_boots"], CRAFT,
      ("Незерит в деле", "Незеритовый нож, паксель, рюкзак, палочка, хранилища, дверь и водолазный костюм для лавы.",
       "Незерит не горит. Что ещё сделать из него?"),
      ("Netherite at Work", "A netherite knife, paxel, backpack, wand, storage, door and a diving suit for lava.",
       "Netherite does not burn. What else can be made of it?"))
    k("end_portal", S, ["ender_eye"], ANY,
      ("Око Края", "Жемчужина и огненный порошок: глаз летит к крепости, где спит портал.", "Жемчужина тянется куда-то. Куда?"),
      ("Eye of Ender", "A pearl and blaze powder: the eye flies to the stronghold where the portal sleeps.", "The pearl pulls somewhere. Where?"),
      blocks=["end_portal"])
    k("ender_chest", S, ["ender_chest"], BLOCK,
      ("Сундук Края", "Один сундук во всех местах сразу — но у каждого свой.", "Вещи нужны и дома, и в шахте."),
      ("Ender Chest", "One chest in every place at once — but each person has their own.", "You need your things both at home and in the mine."),
      exclude=())
    k("shulker", S, ["shulker_shell", "shulker_box", "*_shulker_box", "sophisticatedstorage:shulker_box", "sophisticatedstorage:*_shulker_box"], MOB,
      ("Шалкер", "Прячется в панцире и бьёт снарядом, от которого взлетаешь. Из панциря — ящик, который хранит вещи и после разлома.",
       "В городе Края коробка открылась и выстрелила."),
      ("Shulker", "It hides in its shell and shoots a bolt that lifts you up. The shell makes a box that keeps things even when broken.",
       "In the End city a box opened and fired."),
      entities=["shulker"], exclude=("sophisticatedstorage:netherite_shulker_box",))
    k("elytra", S, ["elytra"], ANY,
      ("Элитры", "Крылья из корабля Края: прыгнуть с высоты и лететь. С фейерверком — дальше.", "В городе Края висит корабль. Что в нём?"),
      ("Elytra", "Wings from an End ship: jump from a height and glide. With fireworks — farther.", "A ship hangs by the End city. What is in it?"))
    k("end_city", S, ["purpur_block", "purpur_pillar", "purpur_slab", "purpur_stairs", "end_rod", "end_stone_bricks", "end_stone_brick_*",
                      "chorus_fruit", "popped_chorus_fruit", "chorus_flower", "supplementaries:end_stone_lamp"], ANY,
      ("Город Края", "Пурпур, стержни Края и плод хоруса, который телепортирует того, кто его съел.", "На острове Края растёт фиолетовое дерево."),
      ("The End City", "Purpur, end rods and chorus fruit that teleports whoever eats it.", "A purple tree grows on an End island."))
    k("ender_dragon", S, ["dragon_breath", "dragon_head", "dragon_egg", "end_crystal", "create_dragons_plus:dragon_breath_bucket"], ANY,
      ("Дракон Края", "Хозяйка Края, которую питают кристаллы на башнях. Её дыхание закупоривают в бутылки.",
       "Над островом кружит огромная тень."),
      ("The Ender Dragon", "The mistress of the End, fed by crystals on the towers. Her breath is bottled.", "A huge shadow circles over the island."),
      entities=["ender_dragon"])
    k("wither", S, ["nether_star"], ANY,
      ("Иссушитель", "Три черепа на песке душ будят чудовище, которое ломает всё вокруг. Его звезда горит вечно.",
       "Три чёрных черепа. Что будет, если их сложить?"),
      ("The Wither", "Three skulls on soul sand wake a monster that breaks everything around. Its star burns forever.",
       "Three black skulls. What happens if you put them together?"),
      entities=["wither"])
    k("beacon", S, ["beacon"], BLOCK,
      ("Маяк", "Звезда Незера над пирамидой из металла: сила для всех рядом.", "Звезда иссушителя ещё светится. Что она может?"),
      ("Beacon", "A Nether star above a metal pyramid: power for everyone nearby.", "The wither's star still glows. What can it do?"))
    k("conduit", S, ["conduit", "heart_of_the_sea", "nautilus_shell"], ANY,
      ("Морской проводник", "Сердце моря в раковинах: под водой дышится и видится, а стражи слабеют.",
       "В сундуке на дне — сердце, которое бьётся."),
      ("Conduit", "A heart of the sea in shells: underwater you breathe and see, and guardians weaken.",
       "In a chest on the seabed — a heart that beats."),
      entities=["elder_guardian", "guardian"])

    # ===== задача 19: новые моды стадии 3 =====
    # --- Iron's Arms 'n Artifice: порох и пружины ---
    IA = "irons_artifice:"
    k("ia_firearms", S, [IA + "flintlock", IA + "musket", IA + "arquebus", IA + "blunderbuss", IA + "blackpowder_revolver", IA + "six_shooter",
                         IA + "clockwork_rifle", IA + "bullet", IA + "bullet_box", IA + "blackpowder", IA + "clockwork_components",
                         IA + "mechanical_components", IA + "simple_mechanical_components"], CRAFT,
      ("Пороховое оружие", "Кремнёвый пистолет, мушкет, мушкетон, револьверы и заводная винтовка. Громко — враги слышат издалека.",
       "Порох взрывается сам. А если запереть его в трубе?"),
      ("Black Powder Firearms", "A flintlock, a musket, a blunderbuss, revolvers and a clockwork rifle. Loud — enemies hear from afar.",
       "Gunpowder bursts by itself. What if you lock it in a tube?"))
    k("ia_modifiers", S, [IA + "*_modifier"], CRAFT,
      ("Оружейные доработки", "Прицел, штык, глушитель, особые пули и пружины — каждое ружьё можно переделать под себя.",
       "Ружьё стреляет, но мажет. Что, если его доработать?"),
      ("Gun Modifications", "A scope, bayonet, suppressor, special rounds and springs — every gun can be made your own.",
       "The gun fires but misses. What if you improve it?"))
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
      ("Жизнь Края", "Призрачный скат, фаг Края, космический треска, космозев и мимикуб, копирующий твоё оружие.",
       "Над островами Края проплыл прозрачный скат."),
      ("Life of the End", "A spectre ray, the enderiophage, cosmic cod, the cosmaw and a mimicube that copies your weapon.",
       "A transparent ray swam over the End islands."),
      entities=[AM + "spectre", AM + "enderiophage", AM + "cosmic_cod", AM + "cosmaw", AM + "endergrade", AM + "mimicube"])
    # --- Alex's Caves: пять подземных миров (токсичные пещеры — стадия 4) ---
    AC = "alexscaves:"
    k("ac_magnetic", S, [AC + "galena*", AC + "*neodymium*", AC + "magnetic_*", AC + "ferrouslime_ball", AC + "notor_gizmo", AC + "quarry",
                         AC + "quarry_smasher", AC + "holocoder", AC + "hologram_projector", AC + "heart_of_iron", AC + "energized_galena_*",
                         AC + "packed_galena", AC + "metal_*", AC + "polarity_armor_trim_smithing_template"], ANY,
      ("Магнитные пещеры", "Галенит, неодим двух полюсов и машины, что сами летают на магнитах. Телетор кидается металлом.",
       "Компас здесь крутится без остановки."),
      ("Magnetic Caves", "Galena, neodymium of two poles and machines that fly on magnets. The teletor throws metal.",
       "The compass here spins without stopping."),
      entities=[AC + "teletor", AC + "magnetron", AC + "boundroid", AC + "ferrouslime", AC + "notor"])
    k("ac_primordial", S, [AC + "amber*", AC + "dinosaur_*", AC + "cooked_dinosaur_chop", AC + "limestone*", AC + "primitive_club",
                           AC + "primordial_*", AC + "cycad", AC + "pewen_*", AC + "ancient_*", AC + "archaic_vine", AC + "fern_thatch",
                           AC + "tough_*", AC + "*_egg", AC + "heavy_bone", AC + "bone_nodule", 
                           AC + "flytrap", AC + "curly_fern", AC + "fiddlehead", AC + "tree_star"], ANY,
      ("Первобытные пещеры", "Под землёй живут ящеры: травоядные великаны, быстрые хищники и летуны. Янтарь хранит их тайны.",
       "Под землёй светит солнце, а на стене — рисунок огромного зверя."),
      ("Primordial Caves", "Lizards live underground: plant-eating giants, fast predators and fliers. Amber keeps their secrets.",
       "The sun shines underground, and on the wall there is a drawing of a huge beast."),
      entities=[AC + "subterranodon", AC + "vallumraptor", AC + "grottoceratops", AC + "trilocaris", AC + "tremorsaurus", AC + "relicheirus",
                AC + "atlatitan"], exclude=("alexscaves:tremorzilla_egg",))
    k("ac_luxtructosaurus", S, [AC + "primal_magma"], MOB,
      ("Люкструктозавр", "Ящер из магмы ростом с башню: топчет, бросает вулканические бомбы. Вокруг него горит камень.",
       "В глубине первобытных пещер дрожит земля, и пахнет лавой."),
      ("Luxtructosaurus", "A magma lizard as tall as a tower: it stomps and throws volcanic bombs. The stone burns around it.",
       "Deep in the primordial caves the ground shakes, and it smells of lava."),
      entities=[AC + "luxtructosaurus", AC + "tephra"])
    k("ac_abyssal", S, [AC + "abyssmarine*", AC + "diving_*", AC + "depth_charge", AC + "ink_bomb", AC + "glow_ink_bomb", AC + "mussel",
                        AC + "cooked_mussel", AC + "pearl", AC + "block_of_pearl", AC + "lanternfish", AC + "cooked_lanternfish",
                        AC + "tripodfish", AC + "cooked_tripodfish", AC + "submarine", AC + "deep_sea_sushi_roll", AC + "ortholance",
                        AC + "magic_conch", AC + "sea_staff", AC + "marine_snow", AC + "copper_valve", AC + "drain"], ANY,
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
    k("ac_forlorn", S, [AC + "guano*", AC + "dark_tatters", AC + "dreadbow", AC + "desolate_dagger", AC + "pure_darkness", AC + "occult_gem",
                        AC + "forsaken_idol", AC + "hood_of_darkness", AC + "cloak_of_darkness", AC + "beholder", AC + "moth_*",
                        AC + "thornwood_*", AC + "peering_coprolith", AC + "gazing_pearl", AC + "totem_of_possession"], ANY,
      ("Забытые пустоты", "Тьма, в которой молятся зелоты, а смотритель вселяется в чужие тела. В самом низу спит Покинутый.",
       "Факел здесь светит вполовину, а из темноты шепчут."),
      ("Forlorn Hollows", "A darkness where zealots pray and the watcher takes over bodies. At the very bottom sleeps the Forsaken.",
       "A torch here shines at half strength, and someone whispers from the dark."),
      entities=[AC + "underzealot", AC + "watcher", AC + "corrodent", AC + "vesper", AC + "gloomoth", AC + "forsaken"])
    k("ac_candy", S, [AC + "gingerbread_*", AC + "frosted_gingerbread_*", AC + "candy_cane*", AC + "gummy_ring_*", AC + "gelatin_*",
                      AC + "block_of_*chocolate*", AC + "*frosting*", AC + "caramel*", AC + "licoroot*", AC + "purple_soda*", AC + "jelly_bean",
                      AC + "sugar_staff", AC + "frostmint*", AC + "hot_chocolate_bottle", AC + "*ice_cream*", AC + "gumball_pile",
                      AC + "confection_oven"], ANY,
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
    k("iaf_silver", S, [I + "silver_ingot", I + "silver_nugget", I + "raw_silver", I + "silver_ore", I + "deepslate_silver_ore",
                        I + "silver_block", I + "raw_silver_block", I + "silver_pile", I + "silver_sword", I + "silver_shovel",
                        I + "silver_pickaxe", I + "silver_axe", I + "silver_hoe", I + "armor_silver_metal_*"], ANY,
      ("Серебро", "Мягкий светлый металл. Нежить и призраки его боятся — клинок из серебра режет их, как бумагу.",
       "В камне блестит не железо и не золото. Что это?"),
      ("Silver", "A soft pale metal. The undead and ghosts fear it — a silver blade cuts them like paper.",
       "Something glints in the stone, neither iron nor gold. What is it?"))
    k("iaf_sapphire", S, [I + "sapphire_gem", I + "sapphire_ore", I + "sapphire_block"], ANY,
      ("Сапфир", "Синий камень из холодных гор. Ледяные драконы гнездятся там, где его много.",
       "В снегу под скалой — синий отблеск."),
      ("Sapphire", "A blue stone from cold mountains. Ice dragons nest where it is plentiful.", "A blue gleam under a cliff in the snow."))
    k("iaf_bestiary", S, [I + "bestiary", I + "manuscript", I + "lectern", I + "podium_*", I + "dragon_seeker", I + "epic_dragon_seeker",
                          I + "legendary_dragon_seeker", I + "godly_dragon_seeker"], CRAFT,
      ("Бестиарий", "Книга о чудовищах старого мира: где живут, чем опасны, чем их взять. Страницы добавляются рукописями.",
       "Кто-то уже встречал этих тварей и записал. Где эти записи?"),
      ("Bestiary", "A book of the old world's monsters: where they live, how they hurt, how to take them. Manuscripts add pages.",
       "Someone has met these creatures before and wrote it down. Where are those notes?"))
    k("iaf_dragons", S, [I + "dragonscales_*", I + "dragonbone", I + "dragon_skull_*", I + "*_dragon_flesh", I + "*_dragon_heart",
                         I + "*_dragon_blood", I + "dragonegg_*", I + "dragon_horn", I + "witherbone", I + "wither_shard"], MOB,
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
    k("iaf_dragonbone", S, [I + "dragonbone_*", I + "dragon_bone_block", I + "dragon_bone_wall"], CRAFT,
      ("Драконья кость", "Кость легче железа и прочнее его. Из неё — меч, лук и стрелы; меч, закалённый в крови, несёт стихию дракона.",
       "От дракона остался скелет. Неужели пропадёт?"),
      ("Dragonbone", "Bone lighter than iron and stronger. A sword, a bow and arrows; a sword tempered in blood carries the dragon's element.",
       "The dragon left a skeleton. Will it go to waste?"))
    k("iaf_dragon_taming", S, [I + "dragon_meal", I + "sickly_dragon_meal", I + "dragon_stick", I + "dragon_flute",
                               I + "summoning_crystal_*", I + "dragonarmor_iron_*", I + "dragonarmor_copper_*", I + "dragonarmor_silver_*",
                               I + "dragonarmor_gold_*", I + "dragonarmor_diamond_*", I + "dragonarmor_netherite_*"], CRAFT,
      ("Свой дракон", "Яйцо в огне, во льду или под грозой — и через три дня у тебя дракончик. Растить его — годы: корм, жезл, "
       "флейта, броня для шеи и хвоста.", "Яйцо тёплое. Что будет, если его не съесть?"),
      ("Your Own Dragon", "An egg in fire, in ice or under a storm — and in three days you have a hatchling. Raising it takes years: food, "
       "a staff, a flute, armour for neck and tail.", "The egg is warm. What happens if you do not eat it?"))
    k("iaf_dragonforge", S, [I + "dragonforge_*", I + "dragonsteel_*_ingot", I + "dragonsteel_*_block"], BLOCK,
      ("Драконья кузня", "Кирпичи из чешуи, ядро и дракон, который дышит в него, — так плавят драконью сталь.",
       "Обычная печь этот металл не берёт. Чьё дыхание горячее?"),
      ("Dragonforge", "Scale bricks, a core, and a dragon breathing into it — that is how dragonsteel is smelted.",
       "An ordinary furnace cannot melt this metal. Whose breath is hotter?"),
      exclude=(I + "dragonforge_*_core_disabled",))
    k("iaf_dragonsteel", S, [I + "dragonsteel_*", I + "dragonarmor_dragon_steel_*"], CRAFT,
      ("Драконья сталь", "Лучшее оружие и броня в мире: стихия в каждом ударе.", "Сталь из кузни ещё горячая. Что из неё выковать?"),
      ("Dragonsteel", "The finest weapons and armour in the world: an element in every blow.",
       "The steel from the forge is still hot. What will you forge from it?"))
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
    k("iaf_creature_gear", S, [I + "*_hippogryph_armor", I + "deathworm_*", I + "*troll_leather_*", I + "troll_weapon_*", I + "tide_*",
                               I + "sea_serpent_scale_block_*", I + "amphithere_arrow", I + "amphithere_macuahuitl", I + "sea_serpent_arrow",
                               I + "hydra_arrow", I + "stymphalian_*", I + "cockatrice_scepter", I + "siren_flute", I + "hippocampus_slapper",
                               I + "pixie_wand", I + "pixie_jar_empty", I + "earplugs", I + "blindfold", I + "chain", I + "chain_sticky",
                               I + "ghost_sword", I + "sheep_*", I + "hippogryph_sword", I + "fishing_spear"], CRAFT,
      ("Трофеи охотника", "Броня из панциря червя и шкуры тролля, трезубец морского змея, жезл кокатрикса, затычки от песни сирен.",
       "Чудовище повержено. Что сделать из того, что от него осталось?"),
      ("Hunter's Trophies", "Armour of worm chitin and troll hide, the sea serpent's trident, the cockatrice sceptre, plugs against the sirens' song.",
       "The monster is down. What can be made of what is left?"),
      exclude=(I + "deathworm_chitin_*", I + "deathworm_egg*", I + "deathworm_tounge", I + "troll_leather_*", I + "stymphalian_bird_feather",
               I + "tide_trident_inventory", I + "stymphalian_skull"))
    k("iaf_dread", S, [I + "dread_*", I + "dreadwood_*", I + "lich_staff", I + "dread_queen_*", I + "dread_knight_sword", "snowyspirit:iceandfire/*"], MOB,
      ("Мёртвые земли", "Во льдах стоят мавзолеи. Там ходят мертвецы в доспехах и лич, который их поднимает.",
       "Из-под снега торчит чёрный шпиль."),
      ("The Dread Lands", "Mausoleums stand in the ice. Armoured dead walk there, and the lich who raises them.",
       "A black spire sticks out of the snow."),
      entities=[I + "dread_thrall", I + "dread_ghoul", I + "dread_beast", I + "dread_scuttler", I + "dread_lich", I + "dread_knight", I + "dread_horse"],
      exclude=(I + "dread_spawner", I + "dreadwood_planks_lock"))
    k("iaf_food", S, [I + "fire_stew", I + "frost_stew", I + "lightning_stew", I + "cooked_rice_with_*", I + "cannoli", I + "ambrosia",
                      I + "ghost_cream", I + "pixie_dust_milky_tea"], CRAFT,
      ("Кухня драконьих земель", "Похлёбки из огненной, ледяной и грозовой лилии, рис с драконьим мясом, амброзия из пыльцы фей.",
       "Цветок на пепелище не сгорел. Съедобен?"),
      ("Cooking of the Dragon Lands", "Stews of fire, frost and lightning lilies, rice with dragon meat, ambrosia from pixie dust.",
       "A flower on the ashes did not burn. Is it edible?"))
    A = "aether:"
    DA = "deep_aether:"
    k("aether_portal", S, [A + "aether_portal_frame", A + "book_of_lore", A + "skyroot_*", A + "holystone*", A + "mossy_holystone*",
                           A + "aether_grass_block", A + "aether_dirt*", A + "quicksoil*", A + "*aercloud", A + "icestone*",
                           A + "golden_oak_*", A + "crystal_*leaves", A + "holiday_leaves", A + "decorated_holiday_leaves",
                           A + "ambrosium_*", A + "berry_bush*", A + "blue_berry", A + "purple_flower", A + "white_flower",
                           A + "aether_farmland", A + "stripped_skyroot_*", A + "golden_amber", "snowyspirit:aether/*"], ANY,
      ("Эфир", "Рамка из светокамня и вода — и над миром открываются острова в облаках. Там светлый камень, деревья с "
       "золотой корой и свет, который не гаснет.", "Светокамень гудит, если сложить его кругом. Что за ним?"),
      ("The Aether", "A frame of glowstone and water — and islands in the clouds open above the world. Pale stone there, trees with "
       "golden bark and a light that never goes out.", "Glowstone hums when laid in a ring. What lies beyond?"),
      exclude=(A + "skyroot_*_bucket", A + "skyroot_bucket"))
    k("aether_zanite", S, [A + "zanite_*", A + "enchanted_gravitite", A + "gravitite_*", A + "aerogel*", A + "altar", A + "freezer",
                           A + "incubator", A + "skyroot_bucket", A + "skyroot_*_bucket"], ANY,
      ("Занит и гравитит", "Занит крепнет, пока изнашивается. Гравитит тянет к небу: из него инструмент, который поднимает "
       "блоки, и доспех для высоких прыжков.", "Синий камень на острове светится изнутри."),
      ("Zanite and Gravitite", "Zanite grows stronger as it wears. Gravitite pulls toward the sky: a tool that lifts blocks and "
       "armour for high jumps.", "A blue stone on the island glows from inside."))
    k("aether_dungeons", S, [A + "*_dungeon_key", A + "valkyrie_*", A + "neptune_*", A + "phoenix_*", A + "obsidian_*", A + "sentry_boots",
                             A + "flaming_sword", A + "lightning_sword", A + "holy_sword", A + "vampire_blade", A + "pig_slayer",
                             A + "candy_cane_sword", A + "hammer_of_kingbdogz", A + "lightning_knife", A + "*_dart*", A + "*_ring",
                             A + "*_pendant", A + "*_gloves", A + "*_cape", A + "invisibility_cloak", A + "golden_feather",
                             A + "regeneration_stone", A + "iron_bubble", A + "shield_of_repulsion", A + "victory_medal", A + "nature_staff",
                             A + "cloud_staff", A + "life_shard", A + "*_parachute", A + "healing_stone"], ANY,
      ("Подземелья Эфира", "Бронзовое, серебряное и золотое: страж-голем, валькирии и их королева, Солнечный дух. "
       "Ключ от каждого — с хозяина предыдущего. В сундуках — оружие и обереги, которых внизу не сделать.",
       "Камень острова в одном месте выложен руками."),
      ("Aether Dungeons", "Bronze, silver and gold: the sentry golem, the valkyries and their queen, the Sun Spirit. "
       "Each key comes from the master of the one before. The chests hold weapons and charms no one can make below.",
       "In one place the island's stone has been laid by hands."),
      entities=[A + "slider", A + "valkyrie_queen", A + "sun_spirit", A + "valkyrie", A + "sentry"])
    k("aether_creatures", S, [A + "*_moa_egg", A + "swet_ball", A + "aechor_petal", A + "*_gummy_swet", A + "enchanted_berry",
                              A + "white_apple", A + "candy_cane", A + "gingerbread_man"], MOB,
      ("Жители облаков", "Птицы-моа, на которых летают, летучие коровы и свиньи, облачные овцы, желейные свиты, зефиры.",
       "В облаке кто-то хрюкает."),
      ("Dwellers of the Clouds", "Moas you can ride, flying cows and pigs, cloud sheep, jelly swets, zephyrs.",
       "Something is grunting in the cloud."),
      entities=[A + "moa", A + "flying_cow", A + "phyg", A + "sheepuff", A + "aerbunny", A + "aerwhale", A + "blue_swet", A + "golden_swet",
                A + "zephyr", A + "cockatrice", A + "whirlwind"])
    k("deep_aether", S, [DA + "skyjade*", DA + "stratus_*", DA + "roseroot_*", DA + "yagroot_*", DA + "cruderoot_*", DA + "conberry_*",
                         DA + "sunroot_*", DA + "*aseterite*", DA + "*clorite*", DA + "*quail*", DA + "*aerglow_fish*", DA + "*squash*",
                         DA + "goldenleaf_berries", DA + "frozen_goldenleaf_berries", DA + "antidote", DA + "enchanted_antidote",
                         DA + "moa_fodder", DA + "golden_grass_seeds", DA + "aether_mud*", DA + "packed_aether_mud", "snowyspirit:deep_aether/*"], ANY,
      ("Глубины Эфира", "Нижние острова: розовый корень, яшмовый камень скайджейд, болота и золотые луга. "
       "Отсюда страт — металл, что крепче занита.", "Под островом виден ещё один, ниже."),
      ("The Deep Aether", "The lower islands: roseroot, skyjade, swamps and golden meadows. "
       "Stratus comes from here — a metal tougher than zanite.", "Beneath the island another one is visible, lower down."),
      exclude=(DA + "*_spawn_egg",))
    k("deep_aether_storm", S, [DA + "stormforged_*", DA + "storm_*", DA + "blade_of_luck", DA + "aercloud_necklace", DA + "cloud_cape",
                               DA + "wind_shield", DA + "floaty_scarf", DA + "squall_*", DA + "sun_core", DA + "afterburner",
                               DA + "magnetic_*", DA + "medal_of_honor", DA + "slider_eye", DA + "spooky_ring", DA + "gravitite_ring",
                               DA + "brass_dungeon_key", DA + "combiner", DA + "chaos_emerald"], ANY,
      ("Буревые подземелья", "Латунное подземелье и логово Эотида, повелителя бурь. Его кузня даёт буревую броню "
       "и меч, в котором гремит гроза.", "Над нижними островами всегда гремит. Почему?"),
      ("Storm Dungeons", "The brass dungeon and the lair of Eots, lord of storms. His forge gives stormforged armour "
       "and a sword with thunder inside.", "Thunder always rumbles over the lower islands. Why?"))
    # ===== задача 22, продолжение, п. A: ракету ОРИОНа сбивает только перехватчик. Пушки и радары — стадия 4 =====
    k("interceptor", S, ["vivacore:interceptor_round"], CRAFT,
      ("Перехватчик", "Снаряд для автопушки с аметистом в носу: чует ракету и рвётся рядом с ней. Обычные снаряды её не остановят. "
       "Сбитая ракета не взрывается, а втыкается в землю — не подавай на неё сигнал.",
       "Ракета летит быстрее стрелы. Чем её достать?"),
      ("Interceptor", "An autocannon round with amethyst in its nose: it senses a missile and bursts beside it. Ordinary shells will not stop one. "
       "A downed missile does not explode, it sticks in the ground — do not power it.",
       "A missile flies faster than an arrow. What can reach it?"))
